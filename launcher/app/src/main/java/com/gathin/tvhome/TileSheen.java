package com.gathin.tvhome;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/**
 * The light band that sweeps once across a TileTV cell when it gains focus. It draws only inside its own bounds
 * (the cell), so it needs no clipping from the cell, which lets the cell's shadow reach outside it.
 */
public class TileSheen extends View {
    /** The band's width as a share of the cell's. */
    private static final float BAND = 0.6f;
    private final Paint paint = new Paint();
    private float progress = -1f;   // -1: not drawn
    private ValueAnimator sweep;

    public TileSheen(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        float band = w * BAND;
        paint.setShader(new LinearGradient(0, 0, band, 0, new int[]{0x00FFFFFF, 0x2EFFFFFF, 0x00FFFFFF},
                null, Shader.TileMode.CLAMP));
    }

    /** One sweep from beyond the left edge to beyond the right edge. */
    void play(long durationMs) {
        stop();
        sweep = ValueAnimator.ofFloat(0f, 1f);
        sweep.setDuration(durationMs);
        sweep.setInterpolator(new DecelerateInterpolator(1.4f));
        sweep.addUpdateListener(a -> {
            progress = (float) a.getAnimatedValue();
            invalidate();
        });
        sweep.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                progress = -1f;
                invalidate();
            }
        });
        sweep.start();
    }

    void stop() {
        if (sweep != null) sweep.cancel();
        sweep = null;
        if (progress >= 0f) {
            progress = -1f;
            invalidate();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (progress < 0f) return;
        int w = getWidth();
        float band = w * BAND;
        float x = -band + progress * (w + band);
        canvas.save();
        canvas.translate(x, 0);
        // The rect is the band; the canvas's own bounds (the cell) clip what lies past the edges.
        canvas.drawRect(Math.max(0, -x), 0, Math.min(band, w - x), getHeight(), paint);
        canvas.restore();
    }
}
