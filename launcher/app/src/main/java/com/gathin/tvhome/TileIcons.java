package com.gathin.tvhome;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * The icons of TileTV's cells, each made once as a bitmap of exactly the size it is drawn at: the hand-drawn icon
 * bundled for the app, or the app's own icon set into the ceramic badge, over one soft shadow that is the same
 * for every icon. All of it (finding the resource, decoding, scaling, the blur) runs on a worker thread that
 * ends when it has nothing left to do; the main thread only receives the finished bitmap. A cell then draws one
 * unscaled texture.
 */
final class TileIcons {
    private TileIcons() { }

    interface Ready {
        /** On the main thread. */
        void onReady(Drawable icon);
    }

    /** One thread, started when there is work and gone three seconds after the last icon. */
    private static final ThreadPoolExecutor WORKER = new ThreadPoolExecutor(1, 1, 3, TimeUnit.SECONDS,
            new LinkedBlockingQueue<>(), r -> {
                Thread t = new Thread(r, "tile-icons");
                t.setPriority(Thread.NORM_PRIORITY - 1);
                return t;
            });

    static {
        WORKER.allowCoreThreadTimeOut(true);
    }

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    /** The icon for this package at this size in pixels; appIcon is used when no hand-drawn one is bundled. */
    static void load(Context context, String pkg, Drawable appIcon, int side, Ready ready) {
        final Context app = context.getApplicationContext();
        WORKER.execute(() -> {
            Bitmap bitmap = null;
            try {
                bitmap = render(app, pkg, appIcon, side);
            } catch (RuntimeException | OutOfMemoryError ignored) {
                // A drawable that will not draw, or no memory for it: the cell stays without an icon.
            }
            if (bitmap == null) return;
            final Drawable icon = new BitmapDrawable(app.getResources(), bitmap);
            MAIN.post(() -> ready.onReady(icon));
        });
    }

    // ---- worker thread only below ------------------------------------------------------------------

    /** tile_icon_map as package to drawable id, read once. */
    private static Map<String, Integer> mapped;
    /** The empty badge at the last size asked for. */
    private static Bitmap plate;

    private static Bitmap render(Context ctx, String pkg, Drawable appIcon, int side) {
        Resources res = ctx.getResources();
        int id = bundledId(ctx, pkg);
        Bitmap art = id != 0 ? decode(res, id, side) : null;
        if (art == null) art = badge(res, appIcon, side);
        return art == null ? null : onShadow(art, side,
                TileWallpaper.look(ctx).paper ? 0x66000000 | TileWallpaper.PAPER_SHADOW : SHADOW_COLOR);
    }

    /**
     * The hand-drawn icon bundled for a package, or 0: drawable "tile_" plus the package name with dots as
     * underscores (res/drawable-nodpi/tile_com_google_android_youtube_tv.webp), else the tile_icon_<icon> that
     * tile_icon_map gives the package.
     */
    private static int bundledId(Context ctx, String pkg) {
        Resources res = ctx.getResources();
        if (mapped == null) {
            Map<String, Integer> m = new HashMap<>();
            for (String entry : res.getStringArray(R.array.tile_icon_map)) {
                int bar = entry.indexOf('|');
                if (bar <= 0) continue;
                int id = res.getIdentifier("tile_icon_" + entry.substring(bar + 1).trim(), "drawable", ctx.getPackageName());
                if (id != 0) m.put(entry.substring(0, bar).trim(), id);
            }
            mapped = m;
        }
        int id = res.getIdentifier("tile_" + pkg.replace('.', '_').toLowerCase(Locale.ROOT), "drawable",
                ctx.getPackageName());
        if (id != 0) return id;
        Integer byMap = mapped.get(pkg);
        return byMap == null ? 0 : byMap;
    }

    /** A bundled drawable as a square bitmap of this side. */
    private static Bitmap decode(Resources res, int id, int side) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inScaled = false;
        Bitmap src = BitmapFactory.decodeResource(res, id, o);
        return src == null ? null : scaled(src, side);
    }

    /**
     * Scales down in halves and then to the exact side: each step averages four pixels into one, so the fine
     * detail of a hand-drawn icon is kept instead of skipped over. Recycles the bitmap it was given.
     */
    private static Bitmap scaled(Bitmap src, int side) {
        while (src.getWidth() >= side * 2 && src.getHeight() >= side * 2) {
            Bitmap half = Bitmap.createScaledBitmap(src, src.getWidth() / 2, src.getHeight() / 2, true);
            if (half != src) src.recycle();
            src = half;
        }
        if (src.getWidth() == side && src.getHeight() == side) return src;
        Bitmap out = Bitmap.createScaledBitmap(src, side, side, true);
        if (out != src) src.recycle();
        return out;
    }

    /** How far the app's icon is inset in the badge, and its corner radius, as shares of the badge's side. */
    private static final float BADGE_INSET = 0.27f, BADGE_CORNER = 0.085f;

    /**
     * An app with no hand-drawn icon: its own icon set into the recessed centre of the hand-drawn ceramic badge
     * (tile_icon_badge). The icon's corners are rounded to the recess, and a thin rim, dark above and light
     * below, sinks it into the glaze, so it sits among the skeuomorphic icons instead of looking pasted on.
     */
    private static Bitmap badge(Resources res, Drawable appIcon, int side) {
        if (plate == null || plate.getWidth() != side) plate = decode(res, R.drawable.tile_icon_badge, side);
        Bitmap out = plate != null ? plate.copy(Bitmap.Config.ARGB_8888, true)
                : Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
        if (appIcon == null) return out;
        // A copy of the drawable of this thread's own: the one in the app list may be drawn on the main thread.
        Drawable.ConstantState state = appIcon.getConstantState();
        Drawable icon = state != null ? state.newDrawable(res).mutate() : appIcon;
        int pad = Math.round(side * BADGE_INSET), inner = side - 2 * pad;
        if (inner <= 0) return out;
        Bitmap own = Bitmap.createBitmap(inner, inner, Bitmap.Config.ARGB_8888);
        icon.setBounds(0, 0, inner, inner);
        icon.draw(new Canvas(own));
        Canvas c = new Canvas(out);
        float radius = side * BADGE_CORNER;
        RectF well = new RectF(pad, pad, pad + inner, pad + inner);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        BitmapShader shader = new BitmapShader(own, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        android.graphics.Matrix m = new android.graphics.Matrix();
        m.setTranslate(pad, pad);
        shader.setLocalMatrix(m);
        p.setShader(shader);
        c.drawRoundRect(well, radius, radius, p);
        Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeWidth(Math.max(1f, side / 90f));
        rim.setShader(new LinearGradient(0, well.top, 0, well.bottom, new int[]{0x59000000, 0x14000000, 0x40FFFFFF},
                new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        c.drawRoundRect(well, radius, radius, rim);
        own.recycle();
        return out;
    }

    /** The shadow's blur, fall and drift to the right as shares of the icon's side, and its colour. */
    private static final float SHADOW_BLUR = 0.055f, SHADOW_DROP = 0.035f, SHADOW_DRIFT = 0.012f;
    private static final int SHADOW_COLOR = 0x80000000;

    /**
     * The icon over its shadow, in one bitmap: the icon's own outline, blurred, a little below and to the right
     * (the light is at the top left). The hand-drawn icons leave a margin around the object, which is where the
     * shadow falls. Recycles the bitmap it was given.
     */
    private static Bitmap onShadow(Bitmap art, int side, int color) {
        Paint blur = new Paint();
        blur.setMaskFilter(new BlurMaskFilter(Math.max(1f, side * SHADOW_BLUR), BlurMaskFilter.Blur.NORMAL));
        int[] offset = new int[2];
        Bitmap outline = art.extractAlpha(blur, offset);
        Bitmap out = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Paint tint = new Paint();
        tint.setColor(color);
        c.drawBitmap(outline, offset[0] + side * SHADOW_DRIFT, offset[1] + side * SHADOW_DROP, tint);
        c.drawBitmap(art, 0, 0, null);
        outline.recycle();
        art.recycle();
        return out;
    }
}
