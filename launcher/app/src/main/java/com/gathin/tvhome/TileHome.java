package com.gathin.tvhome;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.view.KeyEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

import androidx.dynamicanimation.animation.DynamicAnimation;
import androidx.dynamicanimation.animation.FloatPropertyCompat;
import androidx.dynamicanimation.animation.SpringAnimation;

/**
 * TileTV's home: every app is a full cell of an engraved grid on one wallpaper, drawn as a skeuomorphic icon with
 * no plate of its own. The focused cell lights up edge to edge and lifts toward the viewer, leaning briefly the
 * way focus arrived. Everything here is a view property (scale, rotation, translation, alpha) or a bitmap made
 * once, so a focus move costs the GPU a few transforms and the CPU nothing per frame.
 */
final class TileHome {
    private TileHome() { }

    static boolean enabled(Context ctx) {
        return ctx.getResources().getBoolean(R.bool.tile_home);
    }

    static int columns(Context ctx) {
        return Math.max(1, ctx.getResources().getInteger(R.integer.tile_columns));
    }

    static int rows(Context ctx) {
        return Math.max(1, ctx.getResources().getInteger(R.integer.tile_rows));
    }

    /** Alpha of an app's name while its cell is not focused: tile_names shows it, a little dimmed. */
    static float restNameAlpha(Context ctx) {
        return ctx.getResources().getBoolean(R.bool.tile_names) ? 0.78f : 0f;
    }

    // ---- focus motion ----------------------------------------------------------------------------

    /**
     * Scale of the focused cell. The cell itself keeps its size: the block drawn in it (TileBlock) brings its
     * front face, icon and name nearer in perspective, and scales them with it.
     */
    static final float CELL_SCALE = 1f;
    /** translationZ of the focused cell, in dp: only so it draws over its neighbours (it casts no system shadow). */
    static final float CELL_LIFT_DP = 14f;
    /** Start velocity of the lean, in degrees per second: with the spring below it peaks near 6 degrees. */
    private static final float LEAN_VELOCITY = 170f;

    /** Scale of a focused cell while OK is held down: the block is pushed back toward the wall. */
    private static final float PRESSED_SCALE = 0.965f;
    private static final DecelerateInterpolator DECELERATE = new DecelerateInterpolator();
    private static final OvershootInterpolator OVERSHOOT = new OvershootInterpolator(1.2f);
    private static final OvershootInterpolator RELEASE = new OvershootInterpolator(2.5f);

    /** The D-pad key that moved focus last, so the cell it lands on leans that way (set by the cell's key listener). */
    static int lastDirectionKey;
    static void noteKey(int keyCode) {
        if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT
                || keyCode == KeyEvent.KEYCODE_DPAD_UP || keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
            lastDirectionKey = keyCode;
        }
    }

    /** The views of one cell that focus moves. */
    static final class Cell {
        final View cell, shadow, icon, name;
        final TileBlock panel;
        final TileSheen sheen;
        final SpringAnimation leanX, leanY, extrude;
        /** Alpha of the name while the cell is not focused. */
        final float restName;

        Cell(View cell, View shadow, TileBlock panel, View icon, View name, TileSheen sheen) {
            this.cell = cell;
            this.shadow = shadow;
            this.panel = panel;
            this.icon = icon;
            this.name = name;
            this.sheen = sheen;
            restName = restNameAlpha(cell.getContext());
            float density = cell.getResources().getDisplayMetrics().density;
            // A long camera distance keeps the perspective gentle: a lean, not a fold.
            cell.setCameraDistance(9000f * density);
            leanX = spring(cell, DynamicAnimation.ROTATION_X);
            leanY = spring(cell, DynamicAnimation.ROTATION_Y);
            // The block comes out of the wall with a small overshoot, like something pushed from behind.
            extrude = new SpringAnimation(panel, EXTRUDE, 0f);
            extrude.getSpring().setStiffness(420f).setDampingRatio(0.55f);
            extrude.setMinimumVisibleChange(0.002f);
            // The panel and sheen are single flat layers: alpha is applied while drawing them, no offscreen pass.
            panel.forceHasOverlappingRendering(false);
            shadow.forceHasOverlappingRendering(false);
        }

        private static SpringAnimation spring(View v, DynamicAnimation.ViewProperty property) {
            SpringAnimation s = new SpringAnimation(v, property, 0f);
            s.getSpring().setStiffness(260f).setDampingRatio(0.5f);
            return s;
        }
    }

    private static final FloatPropertyCompat<TileBlock> EXTRUDE = new FloatPropertyCompat<TileBlock>("extrude") {
        @Override
        public float getValue(TileBlock b) {
            return b.getExtrude();
        }

        @Override
        public void setValue(TileBlock b, float value) {
            b.setExtrude(value);
        }
    };

    /**
     * Moves one cell into its focused or resting state. With animations off the state is set at once; with
     * reduced motion it is a short zoom with no lean, no sheen and no hardware layer.
     */
    static void focus(Cell c, boolean focused, boolean animations, boolean reducedMotion) {
        float density = c.cell.getResources().getDisplayMetrics().density;
        c.cell.animate().cancel();
        c.panel.animate().cancel();
        c.name.animate().cancel();
        c.shadow.animate().cancel();
        c.sheen.stop();
        c.leanX.cancel();
        c.leanY.cancel();
        c.extrude.cancel();
        float scale = focused ? CELL_SCALE : 1f;
        float z = focused ? CELL_LIFT_DP * density : 0f;
        float alpha = focused ? 1f : 0f;
        float nameAlpha = focused ? 1f : c.restName;
        if (focused && c.cell instanceof TileCell) ((TileCell) c.cell).lightPanel();
        if (!animations) {
            c.cell.setScaleX(scale);
            c.cell.setScaleY(scale);
            c.cell.setTranslationZ(z);
            c.cell.setRotationX(0f);
            c.cell.setRotationY(0f);
            c.panel.setAlpha(alpha);
            c.shadow.setAlpha(alpha);
            c.panel.setExtrude(alpha);
            c.name.setAlpha(nameAlpha);
            return;
        }
        if (reducedMotion) {
            c.cell.setRotationX(0f);
            c.cell.setRotationY(0f);
            c.cell.animate().scaleX(scale).scaleY(scale).translationZ(z)
                    .setDuration(focused ? Motion.REDUCED_MS : 60).setInterpolator(DECELERATE).start();
            c.panel.setAlpha(alpha);
            c.shadow.setAlpha(alpha);
            c.panel.setExtrude(alpha);
            c.name.setAlpha(nameAlpha);
            return;
        }
        c.cell.animate().scaleX(scale).scaleY(scale).translationZ(z)
                .setDuration(focused ? 260 : 180)
                .setInterpolator(focused ? OVERSHOOT : DECELERATE)
                .start();
        c.panel.animate().alpha(alpha).setDuration(focused ? 140 : 200).start();
        c.shadow.animate().alpha(alpha).setDuration(focused ? 220 : 160).start();
        c.name.animate().alpha(nameAlpha).setDuration(focused ? 220 : 120).start();
        if (focused) c.panel.setExtrude(0f);
        c.extrude.animateToFinalPosition(alpha);
        if (!focused) {
            c.leanX.animateToFinalPosition(0f);
            c.leanY.animateToFinalPosition(0f);
            return;
        }
        // Lean the way focus travelled, then settle: a spring from rest with a push, no keyframes to tune.
        lean(c, lastDirectionKey);
        // One light sweep across the slab.
        c.sheen.play(700);
    }

    /** Scale of a carried cell as it sets off for the next cell; it is back to its own size when it lands. */
    private static final float CARRIED_SCALE = 1.07f;

    /**
     * The focused cell is being carried one step to another place (TileMove): it is lifted a little toward the
     * viewer, leans the way it goes, and settles as it arrives.
     */
    static void carry(Cell c, int key) {
        lean(c, key);
        c.cell.setScaleX(CARRIED_SCALE);
        c.cell.setScaleY(CARRIED_SCALE);
        c.cell.animate().scaleX(CELL_SCALE).scaleY(CELL_SCALE).setDuration(320).setInterpolator(DECELERATE).start();
    }

    /** Tips the cell the way this D-pad key travels and lets it settle. */
    private static void lean(Cell c, int key) {
        c.cell.setRotationX(0f);
        c.cell.setRotationY(0f);
        switch (key) {
            case KeyEvent.KEYCODE_DPAD_RIGHT: c.leanY.setStartVelocity(-LEAN_VELOCITY).start(); break;
            case KeyEvent.KEYCODE_DPAD_LEFT: c.leanY.setStartVelocity(LEAN_VELOCITY).start(); break;
            case KeyEvent.KEYCODE_DPAD_DOWN: c.leanX.setStartVelocity(-LEAN_VELOCITY).start(); break;
            case KeyEvent.KEYCODE_DPAD_UP: c.leanX.setStartVelocity(LEAN_VELOCITY).start(); break;
            default: break;
        }
    }

    /**
     * OK went down or came up on a focused cell: the block sinks a little while the key is held and springs back
     * when it is let go, so a press is felt before the app opens. Nothing moves with animations off.
     */
    static void press(Cell c, boolean pressed, boolean animations, boolean reducedMotion) {
        if (!animations || !c.cell.isFocused()) return;
        float scale = pressed ? PRESSED_SCALE : CELL_SCALE;
        c.cell.animate().scaleX(scale).scaleY(scale)
                .setDuration(reducedMotion ? Motion.REDUCED_MS : pressed ? 90 : 260)
                .setInterpolator(pressed || reducedMotion ? DECELERATE : RELEASE).start();
    }

    // ---- shadow ----------------------------------------------------------------------------------

    /** How far the focused cell's shadow reaches past its edges, and how far it falls below, in dp. */
    static final float SHADOW_REACH_DP = 22f, SHADOW_DROP_DP = 8f;
    private static Bitmap shadow;
    private static int shadowW, shadowH, shadowColor;

    /**
     * The soft shadow under a lifted cell of this size: a blurred rect with the cell's own area cut out, so it
     * never shows through the translucent focus panel. Drawn once (every cell has the same size) on a software
     * canvas, where a blur is free at run time: a focus move only fades this bitmap in.
     */
    static Drawable shadow(Context ctx, int w, int h) {
        float density = ctx.getResources().getDisplayMetrics().density;
        int reach = Math.round(SHADOW_REACH_DP * density), drop = Math.round(SHADOW_DROP_DP * density);
        // On paper a shadow is the paper's own colour in shade, and lighter; on the dark silk it is black.
        int color = TileWallpaper.look(ctx).paper ? 0x52000000 | TileWallpaper.PAPER_SHADOW : 0x99000000;
        if (shadow == null || shadowW != w || shadowH != h || shadowColor != color) {
            Bitmap b = Bitmap.createBitmap(w + 2 * reach, h + 2 * reach, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(color);
            p.setMaskFilter(new android.graphics.BlurMaskFilter(reach * 0.55f, android.graphics.BlurMaskFilter.Blur.NORMAL));
            // Light from the top left: the block's shadow falls down and a little to the right.
            c.drawRect(reach + drop * 0.5f, reach + drop, reach + w + drop * 0.5f, reach + h + drop, p);
            Paint clear = new Paint();
            clear.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.CLEAR));
            c.drawRect(reach, reach, reach + w, reach + h, clear);
            shadow = b;
            shadowW = w;
            shadowH = h;
            shadowColor = color;
        }
        return new BitmapDrawable(ctx.getResources(), shadow);
    }
}
