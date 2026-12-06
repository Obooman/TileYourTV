package com.gathin.tvhome;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;

import java.io.File;
import java.io.FileOutputStream;

/**
 * TileTV's default wallpaper, in one of a few looks (tile_home.xml tile_wallpaper, or Launcher settings). Four are a
 * length of dark silk lying in long folds, lit from the top left; "paper" is a sheet of warm white paper in
 * daylight, for which everything drawn on the wall turns from white ink to dark (Look.paper).
 *
 * The silk: The cloth is a height field (a few sine folds that meander with
 * smooth noise), shaded per pixel: its colour in shade, lit and along the bright ridges of the folds, drifting
 * to a second colour toward the bottom right and darkening into the corners. A fine grain goes over it. A theme's wallpaper images
 * (WallpaperPlayer) draw over it.
 *
 * None of that is drawn per frame. The cloth is rendered once, on a worker thread, at half size (it has no
 * detail finer than that) and kept as raw pixels in the cache directory, so later starts only read it back. It is
 * then composed with the grain into one bitmap that lives on the GPU (by the GPU itself where Android can, API
 * 28): a frame costs one textured quad with no blending. Until that bitmap is ready the wall is one flat colour,
 * and the cloth fades in over it.
 */
final class TileWallpaper extends Drawable {

    /** One colourway: the cloth's colours as 0xRRGGBB, each with the colour it drifts to toward the bottom right. */
    static final class Look {
        final String name;
        /** In shade (the folds' valleys), the cloth itself, the cloth in the light, and the gleam along a ridge. */
        final int shadow, body, bodyFar, light, lightFar, sheen, sheenFar;
        /** Paper: the wall is light, so text, lines and shadows on it are dark. The colours above are not used. */
        final boolean paper;

        Look(String name, int shadow, int body, int bodyFar, int light, int lightFar, int sheen, int sheenFar) {
            this(name, shadow, body, bodyFar, light, lightFar, sheen, sheenFar, false);
        }

        private Look(String name, int shadow, int body, int bodyFar, int light, int lightFar, int sheen, int sheenFar,
                     boolean paper) {
            this.paper = paper;
            this.name = name;
            this.shadow = shadow;
            this.body = body;
            this.bodyFar = bodyFar;
            this.light = light;
            this.lightFar = lightFar;
            this.sheen = sheen;
            this.sheenFar = sheenFar;
        }

        /** The wall before the cloth has been rendered: its body colour, dimmed. */
        int flat() {
            return paper ? 0xFFE7E1D5 : mix(0xFF000000 | body, 0xFF000000 | shadow, 0.45f);
        }
    }

    /** The colourways, by name; the first is the default. */
    static final String[] LOOKS = {"midnight", "emerald", "oxblood", "gold", "paper"};
    /** On paper: the colour of text and icons drawn on the wall, and of the shadows things cast on it. */
    static final int INK = 0xFF24221F, PAPER_SHADOW = 0x3C280A;
    /** Launcher settings' choice of colourway (Config.SETTINGS_NAME), which wins over tile_wallpaper. */
    static final String LOOK_KEY = "tile_wallpaper";

    static Look named(String name) {
        switch (name == null ? "" : name) {
            case "emerald":   // deep green silk that turns to blue, a pale jade gleam
                return new Look("emerald", 0x020B0A, 0x0B3A36, 0x0A2748, 0x1F7A6C, 0x2A5AA0, 0xCFF5E4, 0xE8E2B8);
            case "oxblood":   // dark red silk that turns to violet, a peach gleam
                return new Look("oxblood", 0x0A0305, 0x4A0F1E, 0x1E1238, 0x8E2A35, 0x4B2F7A, 0xFFD9C2, 0xF3C9E0);
            case "paper":     // warm white paper in daylight; light and lightFar are only the dot in Launcher settings
                return new Look("paper", 0, 0, 0, 0xF7F3EB, 0xD8CFBD, 0, 0, true);
            case "gold":      // black silk that turns to bronze, a gold gleam
                return new Look("gold", 0x040507, 0x12161F, 0x1A1410, 0x2C3447, 0x4A3A22, 0xF2D8A0, 0xFFE2A8);
            default:          // midnight: indigo silk that turns to plum, a lavender gleam that warms to rose
                return new Look("midnight", 0x05060F, 0x141A4A, 0x3A1242, 0x3B3F9A, 0x8A3A6E, 0xD9C8FF, 0xFFD2B0);
        }
    }

    private static Look look;

    /** The colourway chosen in Launcher settings, or else the one tile_wallpaper names; an unknown name is "midnight". */
    static Look look(Context ctx) {
        if (look == null) {
            String chosen = ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE).getString(LOOK_KEY, null);
            look = named(chosen != null ? chosen : ctx.getResources().getString(R.string.tile_wallpaper));
        }
        return look;
    }

    /** Launcher settings changed the colourway: the next Home reads it again. */
    static void forgetLook() {
        look = null;
        samples = null;
    }

    // ---- the wall's colour at a point, for whatever is shaded from it ------------------------------

    /** A small copy of the rendered cloth, SAMPLE_W by SAMPLE_H; null until the cloth has been rendered. */
    private static volatile int[] samples;
    private static final int SAMPLE_W = 48, SAMPLE_H = 27;

    /**
     * The colour a block standing out of the wall has at this point (x and y as shares of the width and height):
     * the cloth behind it, moved toward the cloth's lit colour, so a block is clearly lit even where it stands in
     * the shade of a fold. The focused cell (TileBlock) and the opening tile (TileFlip) are shaded from this.
     */
    static int blockColor(Context ctx, float fx, float fy) {
        Look l = look(ctx);
        if (l.paper) return 0xFFF2EDE4;   // a card of the same paper, lifted into the light
        int[] s = samples;
        int wall = l.flat();
        if (s != null) {
            int x = Math.max(0, Math.min(SAMPLE_W - 1, (int) (fx * SAMPLE_W)));
            int y = Math.max(0, Math.min(SAMPLE_H - 1, (int) (fy * SAMPLE_H)));
            wall = s[y * SAMPLE_W + x];
        }
        float far = drift(fx, fy);
        return mix(wall, mix(0xFF000000 | l.light, 0xFF000000 | l.lightFar, far), 0.38f);
    }

    // ---- the drawable ------------------------------------------------------------------------------

    private final Context app;
    private final Look cloth;
    private final Paint flat = new Paint();
    private final Paint fadePaint = new Paint();
    /** Copies the baked bitmap to the screen as it is: no blending, whether or not it says it has alpha. */
    private final Paint blit = new Paint();
    private final Handler main = new Handler(Looper.getMainLooper());
    private Bitmap baked;
    /** 0 while the baked bitmap is not there, then up to 1 as it fades in. */
    private float shown;
    private ValueAnimator fade;
    /** Counts releases, so a bake that finishes late is thrown away. */
    private int generation;
    private boolean baking;
    /** The size the baked bitmap has, or the one being made will have. */
    private int bakeW, bakeH;

    TileWallpaper(Context context) {
        app = context.getApplicationContext();
        cloth = look(app);
        flat.setColor(cloth.flat());
        blit.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SRC));
        // The wallpaper fills the screen, so its size is known before the first layout: start on it now, while
        // the rest of Home is still being built, instead of at the first frame.
        android.util.DisplayMetrics screen = app.getResources().getDisplayMetrics();
        if (screen.widthPixels > 0 && screen.heightPixels > 0) bake(screen.widthPixels, screen.heightPixels);
    }

    @Override
    protected void onBoundsChange(@NonNull Rect r) {
        if (r.width() != bakeW || r.height() != bakeH) release();   // not the size that was guessed, or a new one
    }

    /** Lets go of the baked bitmap (memory is short, or the size changed); the next draw makes it again. */
    void release() {
        generation++;
        baking = false;
        if (fade != null) fade.cancel();
        fade = null;
        shown = 0f;
        bakeW = bakeH = 0;
        if (baked != null) {
            baked.recycle();
            baked = null;
        }
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        Rect r = getBounds();
        int w = r.width(), h = r.height();
        if (w <= 0 || h <= 0) return;
        if (baked != null && shown >= 1f) {
            canvas.drawBitmap(baked, r.left, r.top, blit);
            return;
        }
        canvas.drawRect(r, flat);
        if (baked != null) {
            fadePaint.setAlpha(Math.round(255 * shown));
            canvas.drawBitmap(baked, r.left, r.top, fadePaint);
        } else if (!baking) {
            bake(w, h);
        }
    }

    private void bake(int w, int h) {
        baking = true;
        bakeW = w;
        bakeH = h;
        final int started = generation;
        Thread worker = new Thread(() -> {
            Bitmap gpu = null;
            try {
                gpu = compose(w, h);
            } catch (RuntimeException | OutOfMemoryError ignored) {
                // No room for the bitmap: the wall stays its flat colour.
            }
            final Bitmap result = gpu;
            main.post(() -> {
                if (started != generation) {
                    if (result != null) result.recycle();
                    return;
                }
                if (result == null) return;   // baking stays true: one failed attempt is not repeated every frame
                baked = result;
                fade = ValueAnimator.ofFloat(0f, 1f);
                fade.setDuration(FADE_MS);
                fade.addUpdateListener(a -> {
                    shown = (float) a.getAnimatedValue();
                    invalidateSelf();
                });
                fade.start();
            });
        }, "tile-wallpaper");
        worker.start();
    }

    private static final long FADE_MS = 220;

    // ---- worker thread only below ------------------------------------------------------------------

    /** Changes with the rendering below, so a cloth cached by an older build is not used. */
    private static final int RENDER_VERSION = 3;

    /** The whole wallpaper at w by h, as a bitmap on the GPU. */
    private Bitmap compose(int w, int h) {
        int cw = (w + 1) / 2, ch = (h + 1) / 2;
        File cache = new File(app.getCacheDir(), "tile_wall_" + cloth.name + "_" + cw + "x" + ch + "_v" + RENDER_VERSION + ".raw");
        Bitmap small = load(cache, cw, ch);
        boolean fresh = small == null;
        if (fresh) small = cloth.paper ? renderPaper(cw, ch) : render(cloth, cw, ch);

        Bitmap tiny = Bitmap.createScaledBitmap(small, SAMPLE_W, SAMPLE_H, true);
        int[] s = new int[SAMPLE_W * SAMPLE_H];
        tiny.getPixels(s, 0, SAMPLE_W, 0, 0, SAMPLE_W, SAMPLE_H);
        if (tiny != small) tiny.recycle();
        samples = s;

        Bitmap gpu = null;
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            // The GPU scales the cloth up and lays the grain over it, straight into a bitmap of its own.
            try {
                android.graphics.Picture picture = new android.graphics.Picture();
                paint(picture.beginRecording(w, h), small, w, h, cloth.paper);
                picture.endRecording();
                gpu = Bitmap.createBitmap(picture, w, h, Bitmap.Config.HARDWARE);
            } catch (RuntimeException e) {
                gpu = null;   // this firmware will not: the same picture is made in memory below
            }
        }
        if (gpu == null) {
            Bitmap soft = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            paint(new Canvas(soft), small, w, h, cloth.paper);
            gpu = soft.copy(Bitmap.Config.HARDWARE, false);
            soft.recycle();
        }
        if (fresh) save(small, cache);
        small.recycle();
        return gpu;
    }

    /** The cloth scaled to the screen, under a fine grain: that gives the smooth cloth a surface, and hides the
     *  bands an 8-bit picture this dark would show. */
    private static void paint(Canvas c, Bitmap small, int w, int h, boolean paper) {
        c.drawBitmap(small, null, new Rect(0, 0, w, h), new Paint(Paint.FILTER_BITMAP_FLAG));
        Paint grain = new Paint();
        grain.setShader(new BitmapShader(paper ? paperTile() : grainTile(), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));
        c.drawRect(0, 0, w, h, grain);
    }

    /** The cloth kept by an earlier start, or null when there is none of this size. */
    private static Bitmap load(File cache, int w, int h) {
        if (cache.length() != (long) w * h * 4) return null;
        try (java.io.FileInputStream in = new java.io.FileInputStream(cache)) {
            java.nio.ByteBuffer pixels = java.nio.ByteBuffer.allocate(w * h * 4);
            java.nio.channels.FileChannel channel = in.getChannel();
            while (pixels.hasRemaining()) if (channel.read(pixels) < 0) return null;
            pixels.rewind();
            Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            b.copyPixelsFromBuffer(pixels);
            return b;
        } catch (java.io.IOException | RuntimeException e) {
            return null;
        }
    }

    /**
     * Keeps the rendered cloth for the next start, as its raw pixels (reading those back takes a few milliseconds;
     * decoding a PNG of them took a tenth of a second), and drops the ones kept for other sizes and builds.
     */
    private void save(Bitmap small, File cache) {
        // Every colourway keeps its own cloth, so changing back to one is as quick as a start.
        String suffix = "_" + small.getWidth() + "x" + small.getHeight() + "_v" + RENDER_VERSION + ".raw";
        File[] old = app.getCacheDir().listFiles((dir, name) -> name.startsWith("tile_wall_") && !name.endsWith(suffix));
        if (old != null) for (File f : old) f.delete();
        java.nio.ByteBuffer pixels = java.nio.ByteBuffer.allocate(small.getByteCount());
        small.copyPixelsToBuffer(pixels);
        pixels.rewind();
        try (FileOutputStream out = new FileOutputStream(cache)) {
            java.nio.channels.FileChannel channel = out.getChannel();
            while (pixels.hasRemaining()) channel.write(pixels);
        } catch (java.io.IOException | RuntimeException e) {
            cache.delete();   // half a file would be half a wall
        }
    }

    /** How far the colours have drifted to their second set at this point: 0 at the top left, 1 at the bottom right. */
    private static float drift(float fx, float fy) {
        return smooth((fx * 0.55f + fy * 0.65f - 0.25f) / 0.75f);
    }

    private static float smooth(float t) {
        t = Math.max(0f, Math.min(1f, t));
        return t * t * (3f - 2f * t);
    }

    /** The folds run across this direction, in radians from the horizontal. */
    private static final float GRAIN_ANGLE = -0.62f;
    /** How many radians of fold fit in one screen height, how far the folds meander, and how steep they are. */
    private static final float FOLDS = 9f, MEANDER = 0.6f, RELIEF = 0.30f;
    /** The gleam: how tight it is, and how strong. */
    private static final float GLEAM_POWER = 60f, GLEAM = 0.45f;

    /** The cloth's height at a point; u runs 0 to the aspect ratio across the screen, v 0 to 1 down it. */
    private static float height(float u, float v, float cos, float sin) {
        float px = u * cos - v * sin, py = u * sin + v * cos;
        // The fold lines drift sideways along their length, slowly.
        float m = fbm(px * 0.55f + 3.1f, py * 0.45f + 1.7f) - 0.5f, m2 = fbm(px * 0.5f + 8.3f, py * 0.4f + 2.8f) - 0.5f;
        float q = px + m * MEANDER * 1.6f + 0.10f * (float) Math.sin(py * 2.3f + m2 * 4.0f);
        float depth = 0.55f + 0.9f * fbm(px * 0.6f + 1.3f, py * 0.5f + 6.1f);   // some folds deep, some shallow
        float fold = (float) Math.sin(q * FOLDS + 2.2f * m2);
        float ripple = (float) Math.sin(q * FOLDS * 2.3f + py * 1.2f + 3.0f * m);
        return (fold * 0.5f + 0.5f) * depth * 0.78f + (ripple * 0.5f + 0.5f) * 0.12f * depth + fbm(px * 1.4f, py * 1.4f) * 0.10f;
    }

    /** The cloth, w by h pixels: its height field, then each pixel shaded from the slope there. */
    private static Bitmap render(Look l, int w, int h) {
        int hw = w + 2, hh = h + 2;
        float[] field = new float[hw * hh];
        float cos = (float) Math.cos(GRAIN_ANGLE), sin = (float) Math.sin(GRAIN_ANGLE);
        for (int y = 0; y < hh; y++) {
            for (int x = 0; x < hw; x++) field[y * hw + x] = height((x - 1f) / h, (y - 1f) / h, cos, sin);
        }
        // The light, from above the top left, and the direction halfway between it and the eye.
        float lx = -0.45f, ly = -0.60f, lz = 0.66f;
        float len = (float) Math.sqrt(lx * lx + ly * ly + lz * lz);
        lx /= len; ly /= len; lz /= len;
        float hx = lx, hy = ly, hz = lz + 1f;
        len = (float) Math.sqrt(hx * hx + hy * hy + hz * hz);
        hx /= len; hy /= len; hz /= len;
        float bump = h * RELIEF;
        // The corners fall away into the dark, which keeps the eye on the cells.
        float vcx = w / 2f, vcy = h * 0.46f, vr = (float) Math.sqrt((double) w * w + (double) h * h) * 0.62f;
        int[] px = new int[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int i = (y + 1) * hw + (x + 1);
                float nx = -(field[i + 1] - field[i - 1]) * 0.5f * bump, ny = -(field[i + hw] - field[i - hw]) * 0.5f * bump;
                float nl = (float) Math.sqrt(nx * nx + ny * ny + 1f);
                nx /= nl; ny /= nl;
                float nz = 1f / nl;
                float diffuse = Math.max(0f, nx * lx + ny * ly + nz * lz);
                float sp = Math.max(0f, nx * hx + ny * hy + nz * hz);
                float gleam = ((float) Math.pow(sp, GLEAM_POWER) * 0.75f + (float) Math.pow(sp, 7) * 0.12f) * GLEAM;
                float far = drift((float) x / w, (float) y / h);
                float lit = smooth((diffuse - 0.18f) / 0.72f), bright = smooth((diffuse - 0.62f) / 0.38f) * 0.85f;
                float valley = 0.72f + 0.28f * field[i];   // the bottom of a fold is a little darker
                float vd = (float) Math.sqrt((x - vcx) * (x - vcx) + (y - vcy) * (y - vcy)) / vr;
                float keep = 1f - 0.5f * Math.max(0f, Math.min(1f, (vd - 0.45f) / 0.55f));
                int out = 0xFF000000;
                for (int shift = 16; shift >= 0; shift -= 8) {
                    float body = channel(l.body, l.bodyFar, shift, far), light = channel(l.light, l.lightFar, shift, far);
                    float sheen = channel(l.sheen, l.sheenFar, shift, far);
                    float shade = ((l.shadow >> shift) & 0xFF) / 255f + body * 0.30f;
                    float v = shade + (body - shade) * lit;
                    v = ((v + (light - v) * bright) * valley + sheen * gleam) * keep;
                    out |= Math.max(0, Math.min(255, Math.round(v * 255f))) << shift;
                }
                px[y * w + x] = out;
            }
        }
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        b.setPixels(px, 0, w, 0, 0, w, h);
        return b;
    }

    /**
     * The sheet of paper, w by h pixels (half the screen's): its warm white, clouded a little the way pulp is, and
     * falling off gently away from where the daylight lands. Its tooth and fibres are finer than this and go over
     * it at full size (paperTile).
     */
    private static Bitmap renderPaper(int w, int h) {
        int[] px = new int[w * h];
        float sx = 1920f / (w * 2f);   // the clouding keeps its size on any screen
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                float X = x * 2f * sx, Y = y * 2f * sx;
                float cloud = fbm(X / 60f, Y / 140f) - 0.5f;
                float dx = (x - w * 0.45f) / h, dy = (y - h * 0.40f) / h;
                float l = 0.905f + cloud * 0.035f - 0.05f * (dx * dx + dy * dy);
                int r = Math.round(Math.min(1f, l) * 255f), g = Math.round(Math.min(1f, l * 0.975f) * 255f),
                        b = Math.round(Math.min(1f, l * 0.925f) * 255f);
                px[y * w + x] = 0xFF000000 | (r << 16) | (g << 8) | b;
            }
        }
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        b.setPixels(px, 0, w, 0, 0, w, h);
        return b;
    }

    /**
     * One repeat of the paper's surface, 256 pixels square: a fine tooth and long thin fibres lying nearly level,
     * each pixel a touch lighter or darker than the sheet. The noise wraps at the tile's edges, so no seam shows.
     */
    private static Bitmap paperTile() {
        int n = 256;
        int[] px = new int[n * n];
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                float tooth = wrapped(x / 4f, y / 4f, 64, 64) * 0.6f + wrapped(x / 2f + 31f, y / 2f + 17f, 128, 128) * 0.4f - 0.5f;
                float fibre = wrapped(x / 2f + y * 0.125f, y / 32f, 128, 8) - 0.5f;
                float v = tooth * 0.03f + fibre * 0.02f;
                int alpha = Math.min(255, Math.round(Math.abs(v) * 255f));
                px[y * n + x] = v > 0 ? (alpha << 24) | 0x00FFFFFF : alpha << 24;
            }
        }
        Bitmap b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
        b.setPixels(px, 0, n, 0, 0, n, n);
        return b;
    }

    /** noise(), on a lattice that repeats every px by py cells. */
    private static float wrapped(float x, float y, int px, int py) {
        int ix = (int) Math.floor(x), iy = (int) Math.floor(y);
        float fx = x - ix, fy = y - iy;
        fx = fx * fx * fx * (fx * (fx * 6f - 15f) + 10f);
        fy = fy * fy * fy * (fy * (fy * 6f - 15f) + 10f);
        int x0 = ((ix % px) + px) % px, x1 = (x0 + 1) % px, y0 = ((iy % py) + py) % py, y1 = (y0 + 1) % py;
        float a = hash(x0, y0), b = hash(x1, y0), c = hash(x0, y1), d = hash(x1, y1);
        return a + (b - a) * fx + (c - a) * fy + (a - b - c + d) * fx * fy;
    }

    /** One colour channel, 0 to 1, of a colour on its way to its second colour. */
    private static float channel(int near, int farColor, int shift, float far) {
        float a = ((near >> shift) & 0xFF) / 255f, b = ((farColor >> shift) & 0xFF) / 255f;
        return a + (b - a) * far;
    }

    /** A number from 0 to 1 for a point of the integer lattice, the same on every run. */
    private static float hash(int ix, int iy) {
        int h = ix * 374761393 + iy * 668265263;
        h = (h ^ (h >>> 13)) * 1274126177;
        h ^= h >>> 16;
        return (h >>> 8) / 16777216f;
    }

    /** Smooth noise: the lattice's numbers, blended so that nothing creases where the cells meet. */
    private static float noise(float x, float y) {
        int ix = (int) Math.floor(x), iy = (int) Math.floor(y);
        float fx = x - ix, fy = y - iy;
        fx = fx * fx * fx * (fx * (fx * 6f - 15f) + 10f);
        fy = fy * fy * fy * (fy * (fy * 6f - 15f) + 10f);
        float a = hash(ix, iy), b = hash(ix + 1, iy), c = hash(ix, iy + 1), d = hash(ix + 1, iy + 1);
        return a + (b - a) * fx + (c - a) * fy + (a - b - c + d) * fx * fy;
    }

    /** Three layers of noise, each finer and fainter than the last. */
    private static float fbm(float x, float y) {
        return noise(x, y) * 0.5f + noise(x * 2.03f + 11.7f, y * 2.03f + 4.1f) * 0.3f + noise(x * 4.1f + 3.3f, y * 4.1f + 9.2f) * 0.2f;
    }

    /**
     * One repeat of the grain, 128 pixels square: every pixel a little lighter or darker than the colour under it,
     * most of them hardly at all. From a fixed seed, so the wallpaper is the same on every start.
     */
    private static Bitmap grainTile() {
        int n = 128;
        int[] px = new int[n * n];
        int seed = 7;
        for (int i = 0; i < px.length; i++) {
            seed = seed * 1664525 + 1013904223;
            float a = (seed >>> 8) / 16777216f;
            seed = seed * 1664525 + 1013904223;
            float v = a + (seed >>> 8) / 16777216f - 1f;   // two draws: small values are the common ones
            int alpha = Math.round(Math.abs(v) * 8f);
            px[i] = v > 0 ? (alpha << 24) | 0x00FFFFFF : alpha << 24;
        }
        Bitmap b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
        b.setPixels(px, 0, n, 0, 0, n, n);
        return b;
    }

    /** This colour moved toward white by t. */
    static int lighten(int argb, float t) {
        return mix(argb, 0xFFFFFFFF, t);
    }

    /** This colour moved toward black by t. */
    static int darken(int argb, float t) {
        return mix(argb, 0xFF000000, t);
    }

    static int mix(int a, int b, float t) {
        int r = Math.round(((a >> 16) & 0xFF) * (1 - t) + ((b >> 16) & 0xFF) * t);
        int g = Math.round(((a >> 8) & 0xFF) * (1 - t) + ((b >> 8) & 0xFF) * t);
        int bl = Math.round((a & 0xFF) * (1 - t) + (b & 0xFF) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    @Override public void setAlpha(int alpha) { }
    @Override public void setColorFilter(ColorFilter colorFilter) { }
    @SuppressWarnings("deprecation")
    /** Opaque, so the window's own background under it can be dropped (MainActivity does). */
    @Override public int getOpacity() { return PixelFormat.OPAQUE; }
}
