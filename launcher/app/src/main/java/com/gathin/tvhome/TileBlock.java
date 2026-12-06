package com.gathin.tvhome;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

/**
 * The focused TileTV cell drawn as a solid block standing out of the wall, in true perspective from an eye in
 * front of the screen's centre. The block's base is the cell. Its front face is nearer the eye, so it is the
 * base scaled up about the screen's centre (the vanishing point): larger, and pushed away from the centre.
 * Only the side faces that turn toward the centre can be seen, each the strip between a base edge and the
 * matching front edge: a cell left of the centre shows its right side, a cell above it shows its bottom, and a
 * cell in line with the centre shows no side on that axis at all. The sides are flat shaded, lit from the top
 * left. Nothing here allocates while drawing.
 */
public class TileBlock extends View {
    /** How much larger the front face is than the base at full extrusion: the block's depth, as perspective. */
    static final float FRONT_SCALE = 1.01f;

    /** The front face's projection, for the cell's content: scale it by k about (px, py), in cell pixels. */
    interface FaceListener {
        void onFace(float k, float px, float py);
    }

    private final Paint frontPaint = new Paint();
    private final Paint facePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edgePaint = new Paint();
    private final Paint glossPaint = new Paint();
    /** Thickness of the front face's bevel lines, in pixels. */
    private final float edge;
    /** The gloss covers this share of the front face, from its top. */
    private static final float GLOSS = 0.55f;
    private static final int EDGE_TOP = 0x8CFFFFFF, EDGE_SIDE = 0x29FFFFFF, EDGE_BOTTOM = 0x38000000;
    private final Path path = new Path();
    private final RectF face = new RectF();
    private int top = 0xFF4A7BB5, bottom = 0xFF2B548C;
    private int topSide, leftSide, rightSide, bottomSide;
    /** The vanishing point (the screen's centre) in this view's pixels. */
    private float vx, vy;
    private float extrude;
    private FaceListener listener;

    public TileBlock(Context context, AttributeSet attrs) {
        super(context, attrs);
        edge = Math.max(1f, Math.round(context.getResources().getDisplayMetrics().density * 0.75f));
        shade();
    }

    void setFaceListener(FaceListener l) {
        listener = l;
    }

    /** The wallpaper's colour behind the cell's top and bottom edges: every face is shaded from these. */
    void setColors(int wallTop, int wallBottom) {
        if (wallTop == top && wallBottom == bottom && frontPaint.getShader() != null) return;   // same row as before
        top = wallTop;
        bottom = wallBottom;
        shade();
        frontShader();
        invalidate();
    }

    /** Where the screen's centre is, in this view's pixels. */
    void setVanishingPoint(float x, float y) {
        vx = x;
        vy = y;
        update();
    }

    /** 0: flat in the wall, 1: fully out (front face FRONT_SCALE times the base). */
    void setExtrude(float e) {
        extrude = e;
        update();
    }

    float getExtrude() {
        return extrude;
    }

    private void shade() {
        int mid = TileWallpaper.mix(top, bottom, 0.5f);
        topSide = TileWallpaper.lighten(top, 0.34f);
        leftSide = TileWallpaper.lighten(mid, 0.18f);
        rightSide = TileWallpaper.darken(mid, 0.16f);
        bottomSide = TileWallpaper.darken(bottom, 0.28f);
    }

    private void frontShader() {
        int h = getHeight();
        if (h <= 0) return;
        frontPaint.setShader(new LinearGradient(0, 0, 0, h, TileWallpaper.lighten(top, 0.26f),
                TileWallpaper.lighten(bottom, 0.12f), Shader.TileMode.CLAMP));
        // A gloss over the upper part of the face, as on glazed tile. Made for the base; drawn scaled to the face.
        glossPaint.setShader(new LinearGradient(0, 0, 0, h * GLOSS, 0x29FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        frontShader();
        update();
    }

    private void update() {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        float k = 1f + (FRONT_SCALE - 1f) * Math.max(0f, extrude);   // a spring settling at 0 may dip below it
        // Every point of the front face is its base point scaled by k about the vanishing point.
        face.set(vx + (0 - vx) * k, vy + (0 - vy) * k, vx + (w - vx) * k, vy + (h - vy) * k);
        if (listener != null) listener.onFace(k, vx, vy);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        // A side shows only where the front face has moved inside the base on that edge: that side faces the eye.
        if (face.left > 0.5f) side(canvas, leftSide, 0, 0, face.left, face.top, face.left, face.bottom, 0, h);
        if (face.right < w - 0.5f) side(canvas, rightSide, w, 0, w, h, face.right, face.bottom, face.right, face.top);
        if (face.top > 0.5f) side(canvas, topSide, 0, 0, w, 0, face.right, face.top, face.left, face.top);
        if (face.bottom < h - 0.5f) side(canvas, bottomSide, 0, h, face.left, face.bottom, face.right, face.bottom, w, h);
        canvas.drawRect(face, frontPaint);
        canvas.save();
        canvas.translate(face.left, face.top);
        canvas.scale(face.width() / w, face.height() / h);
        canvas.drawRect(0, 0, w, h * GLOSS, glossPaint);
        canvas.restore();
        if (extrude <= 0.05f) return;
        // The bevel: the top edge catches the light, the sides a little of it, the bottom edge is in shade.
        edgePaint.setColor(EDGE_SIDE);
        canvas.drawRect(face.left, face.top, face.left + edge, face.bottom, edgePaint);
        canvas.drawRect(face.right - edge, face.top, face.right, face.bottom, edgePaint);
        edgePaint.setColor(EDGE_BOTTOM);
        canvas.drawRect(face.left, face.bottom - edge, face.right, face.bottom, edgePaint);
        edgePaint.setColor(EDGE_TOP);
        canvas.drawRect(face.left, face.top, face.right, face.top + edge, edgePaint);
    }

    private void side(Canvas canvas, int color, float x0, float y0, float x1, float y1, float x2, float y2,
                      float x3, float y3) {
        path.rewind();
        path.moveTo(x0, y0);
        path.lineTo(x1, y1);
        path.lineTo(x2, y2);
        path.lineTo(x3, y3);
        path.close();
        facePaint.setColor(color);
        canvas.drawPath(path, facePaint);
    }
}
