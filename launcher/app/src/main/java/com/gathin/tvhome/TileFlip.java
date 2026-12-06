package com.gathin.tvhome;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Camera;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.Interpolator;
import android.view.animation.LinearInterpolator;
import android.view.animation.PathInterpolator;

/**
 * Opening an app from TileTV's home (tile_open_flip): the cell leaves the wall, turns over once about its upright
 * axis and grows until its plain dark back fills the screen. One view over the whole home, drawn only while this
 * runs: a dimmed backdrop, one face in perspective and, on the front, the icon's bitmap, so a frame is a handful
 * of draws and nothing is allocated while it plays.
 *
 * Coming back from the app runs it the other way (back): Home returns under a black screen, which turns over and
 * shrinks into the cell it came from.
 *
 * The app is started before the turn begins (AppAdapter.launchTile), and its window fades in over the second half
 * of the turn (tile_open_enter.xml), so the app is on screen as the turn ends. An app that is slower than that
 * finds a black screen, as at any start: the turn shows nothing of its own once it is over. The view goes away when Home is stopped or resumed,
 * and by itself a few seconds after the turn if neither happened.
 */
final class TileFlip extends View {
    private static final String TAG = "tileFlip";
    /** As long as tile_open_enter.xml takes to bring the app in, so the two end together. */
    private static final long DURATION_MS = 300;
    /** How long the black screen waits for the app's window before it gives the home back. */
    private static final long GIVE_UP_MS = 4000;
    /** The icon grows with the cell, up to this many times its size in the cell. */
    private static final float ICON_GROWTH = 1.7f;
    /** The back of a tile as it comes round; it is black by the time it is the whole screen. */
    private static final int BACK = 0xFF1A1D26;
    /** The backdrop's colour and strongest alpha, and how dark a face is when it is edge on. */
    private static final int BACKDROP = 0x000000, BACKDROP_ALPHA = 0x8C, EDGE_ON_SHADE = 0x59;

    /** True from the start of a turn until the view is gone: the cells ignore the D-pad meanwhile. */
    static boolean showing;

    private static final Interpolator EASE = new PathInterpolator(0.4f, 0f, 0.2f, 1f);

    private final Paint front = new Paint(), back = new Paint(), shade = new Paint(), edge = new Paint();
    private final Paint bitmapPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Camera camera = new Camera();
    private final Matrix matrix = new Matrix();
    private final RectF from = new RectF(), rect = new RectF(), iconRect = new RectF();
    private final float edgePx;
    private final int[] spot = new int[2];
    private final Runnable giveUp = this::fadeAway;
    private Bitmap icon;
    private float iconSide;
    private float progress;
    private ValueAnimator animator;
    private View cell;
    private float cellAlpha;

    private TileFlip(Activity activity) {
        super(activity);
        float density = getResources().getDisplayMetrics().density;
        edgePx = Math.max(1f, Math.round(density * 0.75f));
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        // Above everything on the home, the focused cell's lift included.
        setTranslationZ(64f * density);
    }

    /** Turns this cell over, for an app that has just been started. Does nothing while an earlier turn is on screen. */
    static void play(Activity activity, View cell, View iconView, Drawable iconDrawable) {
        if (showing) return;
        ViewGroup root = activity.findViewById(R.id.root);
        if (root == null || root.getWidth() <= 0 || !(cell.getParent() instanceof View)) return;
        TileFlip flip = root.findViewWithTag(TAG);
        if (flip == null) {
            flip = new TileFlip(activity);
            flip.setTag(TAG);
            root.addView(flip, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
        }
        flip.start(root, cell, iconView, iconDrawable);
    }

    /**
     * Home is in front again after the app this cell opened: the turn runs backwards, from the black screen (or
     * from wherever a turn that is still on screen has got to) into the cell.
     */
    static void back(Activity activity, View cell, View iconView, Drawable iconDrawable) {
        ViewGroup root = activity.findViewById(R.id.root);
        if (root == null || root.getWidth() <= 0 || !(cell.getParent() instanceof View)) {
            dismiss(activity);
            return;
        }
        TileFlip flip = root.findViewWithTag(TAG);
        if (flip == null) {
            flip = new TileFlip(activity);
            flip.setTag(TAG);
            root.addView(flip, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
        }
        flip.fold(root, cell, iconView, iconDrawable);
    }

    /** Takes the view off the home at once and gives the cell back (Home stopped or resumed). */
    static void dismiss(Activity activity) {
        if (!showing) return;
        ViewGroup root = activity.findViewById(R.id.root);
        TileFlip flip = root == null ? null : root.findViewWithTag(TAG);
        if (flip != null) flip.dismiss();
        else showing = false;
    }

    private void start(View root, View cell, View iconView, Drawable iconDrawable) {
        prepare(root, cell, iconView, iconDrawable);
        progress = 0f;
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(DURATION_MS);
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(a -> {
            progress = (float) a.getAnimatedValue();
            invalidate();
        });
        animator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (showing) postDelayed(giveUp, GIVE_UP_MS);
            }
        });
        animator.start();
    }

    private void fold(View root, View cell, View iconView, Drawable iconDrawable) {
        // A turn still on screen for this cell (the app was left at once) goes back from where it is.
        float startAt = showing && this.cell == cell ? progress : 1f;
        dismiss();
        prepare(root, cell, iconView, iconDrawable);
        progress = startAt;
        final ValueAnimator back = ValueAnimator.ofFloat(startAt, 0f);
        animator = back;
        back.setDuration(Math.max(120, Math.round(DURATION_MS * startAt)));
        back.setInterpolator(new LinearInterpolator());
        back.addUpdateListener(a -> {
            progress = (float) a.getAnimatedValue();
            invalidate();
        });
        back.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (animator == back) dismiss();   // not when another turn has taken over
            }
        });
        back.start();
    }

    /** Puts the view over Home for a turn of this cell, and hides the cell itself. */
    private void prepare(View root, View cell, View iconView, Drawable iconDrawable) {
        showing = true;
        this.cell = cell;
        // The cell's place from its layout position, not its drawn one: it is scaled while OK is held.
        View grid = (View) cell.getParent();
        grid.getLocationInWindow(spot);
        float x = spot[0] + cell.getLeft(), y = spot[1] + cell.getTop();
        root.getLocationInWindow(spot);
        x -= spot[0];
        y -= spot[1];
        from.set(x, y, x + cell.getWidth(), y + cell.getHeight());
        icon = iconDrawable instanceof BitmapDrawable ? ((BitmapDrawable) iconDrawable).getBitmap() : null;
        iconSide = iconView.getWidth();

        // The front is the lit block the cell showed, made for the cell's size and drawn stretched to the turning face.
        float rootW = Math.max(1, root.getWidth()), rootH = Math.max(1, root.getHeight());
        float fx = from.centerX() / rootW;
        front.setShader(new LinearGradient(0, 0, 0, from.height(),
                TileWallpaper.lighten(TileWallpaper.blockColor(getContext(), fx, from.top / rootH), 0.26f),
                TileWallpaper.lighten(TileWallpaper.blockColor(getContext(), fx, from.bottom / rootH), 0.12f),
                Shader.TileMode.CLAMP));

        // The cell itself is hidden while its copy flies: the wall shows the place it left.
        cellAlpha = cell.getAlpha();
        cell.setAlpha(0f);
        removeCallbacks(giveUp);
        animate().cancel();
        setAlpha(1f);
        setVisibility(VISIBLE);
        invalidate();
    }

    private void fadeAway() {
        animate().alpha(0f).setDuration(220).withEndAction(this::dismiss).start();
    }

    private void dismiss() {
        showing = false;
        removeCallbacks(giveUp);
        animate().cancel();
        ValueAnimator a = animator;
        animator = null;
        if (a != null) a.cancel();
        setVisibility(GONE);
        if (cell != null) cell.setAlpha(cellAlpha);
        cell = null;
        icon = null;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (!showing || from.isEmpty()) return;
        int w = getWidth(), h = getHeight();
        float e = EASE.getInterpolation(progress);
        canvas.drawColor(Color.argb(Math.round(BACKDROP_ALPHA * e), (BACKDROP >> 16) & 0xFF, (BACKDROP >> 8) & 0xFF,
                BACKDROP & 0xFF));
        rect.set(from.left + (0 - from.left) * e, from.top + (0 - from.top) * e,
                from.right + (w - from.right) * e, from.bottom + (h - from.bottom) * e);
        // Half a turn. Past edge-on the back is showing: it is drawn turning in from the other side, so what is
        // on it reads the right way round.
        float angle = 180f * e;
        boolean backFace = angle > 90f;
        float turn = backFace ? angle - 180f : angle;
        float cx = rect.centerX(), cy = rect.centerY();
        camera.save();
        // The eye stays three widths of the face away, so the perspective is the same gentle one at every size.
        camera.setLocation(0f, 0f, -Math.max(8f, rect.width() * 3f / 72f));
        camera.rotateY(turn);
        camera.getMatrix(matrix);
        camera.restore();
        matrix.preTranslate(-cx, -cy);
        matrix.postTranslate(cx, cy);
        canvas.save();
        canvas.concat(matrix);

        float kx = rect.width() / from.width(), ky = rect.height() / from.height();
        canvas.save();
        canvas.translate(rect.left, rect.top);
        canvas.scale(kx, ky);
        if (backFace) {
            // The second quarter turn takes the back from dark to black.
            back.setColor(TileWallpaper.darken(BACK, (angle - 90f) / 90f));
            canvas.drawRect(0, 0, from.width(), from.height(), back);
        } else {
            canvas.drawRect(0, 0, from.width(), from.height(), front);
        }
        canvas.restore();
        // The lit top edge of the block, gone by the time the face is the whole screen.
        edge.setColor(Color.argb(Math.round(0x8C * (1f - e)), 255, 255, 255));
        canvas.drawRect(rect.left, rect.top, rect.right, rect.top + edgePx, edge);

        if (!backFace && icon != null && !icon.isRecycled()) {
            float side = iconSide * Math.min(Math.min(kx, ky), ICON_GROWTH);
            // From its place in the cell, a little above the middle, to the middle of the screen.
            float iy = rect.top + rect.height() * (TileCell.ICON_CENTER_Y + (0.5f - TileCell.ICON_CENTER_Y) * e);
            iconRect.set(cx - side / 2f, iy - side / 2f, cx + side / 2f, iy + side / 2f);
            canvas.drawBitmap(icon, null, iconRect, bitmapPaint);
        }
        // The front darkens as it turns away from the light.
        int dark = backFace ? 0 : Math.round(EDGE_ON_SHADE * (float) Math.sin(Math.toRadians(turn)));
        if (dark > 0) {
            shade.setColor(Color.argb(dark, 0, 0, 0));
            canvas.drawRect(rect, shade);
        }
        canvas.restore();
    }
}
