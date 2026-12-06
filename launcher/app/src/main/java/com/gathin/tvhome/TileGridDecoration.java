package com.gathin.tvhome;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

/**
 * The engraved lines between TileTV's cells: a dark line with a faint light one beside it, on the right and bottom
 * edge of every cell, and of the empty cells after the last app, and one along the top of the first row. Drawn under the cells from their layout bounds, so a focused cell's zoom and lean never move
 * the grid, and the lines scroll with the rows.
 */
final class TileGridDecoration extends RecyclerView.ItemDecoration {
    private final Paint dark = new Paint();
    private final Paint light = new Paint();
    private final float width;
    private final int columns;

    TileGridDecoration(float density, int columns, boolean paper) {
        this.columns = Math.max(1, columns);
        width = Math.max(1f, Math.round(density * 0.75f));
        // On paper the lines are embossed rather than engraved: a soft brown shade and a bright lit edge.
        dark.setColor(paper ? 0x33503C1E : 0x38000000);
        dark.setStrokeWidth(width);
        light.setColor(paper ? 0xE6FFFFFF : 0x14FFFFFF);
        light.setStrokeWidth(width);
    }

    /** Every line of one frame, as x0 y0 x1 y1: two draw calls for the whole grid instead of four per cell. */
    private float[] darkLines = new float[0], lightLines = new float[0];
    private int used;

    @Override
    public void onDraw(@NonNull Canvas c, @NonNull RecyclerView parent, @NonNull RecyclerView.State state) {
        int count = parent.getChildCount();
        // Room for every cell on screen and the empty ones of a first page: two lines of four numbers per cell.
        int need = (count + columns * 8) * 8 + 4;   // and the one line along the top of the first row
        if (darkLines.length < need) {
            darkLines = new float[need];
            lightLines = new float[need];
        }
        used = 0;
        View last = null;
        boolean topDrawn = false;
        for (int i = 0; i < count; i++) {
            View child = parent.getChildAt(i);
            if (child.getId() != R.id.card) continue;   // the App library row has no cell lines
            // The first row is closed along its top too, from edge to edge, so its cells are whole cells like
            // the rest and not open toward the clock.
            if (!topDrawn && parent.getChildAdapterPosition(child) < columns && parent.getChildAdapterPosition(child) >= 0) {
                line(parent.getPaddingLeft(), child.getTop(), parent.getWidth() - parent.getPaddingRight());
                topDrawn = true;
            }
            cell(child.getLeft(), child.getTop(), child.getRight(), child.getBottom());
            if (last == null || child.getTop() > last.getTop()
                    || (child.getTop() == last.getTop() && child.getLeft() > last.getLeft())) last = child;
        }
        empty(parent, last);
        c.drawLines(darkLines, 0, used, dark);
        c.drawLines(lightLines, 0, used, light);
    }

    /**
     * Past the last app the wall goes on: the empty cells to the end of its row, and the empty rows down to the
     * bottom of the grid, keep their lines.
     */
    private void empty(RecyclerView parent, View last) {
        RecyclerView.Adapter<?> adapter = parent.getAdapter();
        if (last == null || adapter == null || parent.getChildAdapterPosition(last) != adapter.getItemCount() - 1) return;
        int inner = parent.getWidth() - parent.getPaddingLeft() - parent.getPaddingRight();
        float colW = (float) inner / columns;
        int left0 = parent.getPaddingLeft();
        int h = last.getHeight();
        if (h <= 0) return;
        int col = Math.round((last.getLeft() - left0) / colW) + 1;
        int limit = parent.getHeight() - parent.getPaddingBottom() + 1;
        for (int t = last.getTop(); t + h <= limit; t += h, col = 0) {
            for (; col < columns; col++) {
                cell(left0 + Math.round(col * colW), t, left0 + Math.round((col + 1) * colW), t + h);
            }
        }
    }

    /** A dark line with a faint light one under it, across from l to r at y. */
    private void line(float l, float y, float r) {
        if (used + 4 > darkLines.length) return;
        float half = width / 2f;
        int i = used;
        darkLines[i] = l; darkLines[i + 1] = y - half; darkLines[i + 2] = r; darkLines[i + 3] = y - half;
        lightLines[i] = l; lightLines[i + 1] = y + half; lightLines[i + 2] = r; lightLines[i + 3] = y + half;
        used += 4;
    }

    /** A dark line with a faint light one beside it, on the right and bottom edge of one cell. */
    private void cell(float l, float t, float r, float b) {
        if (used + 8 > darkLines.length) return;
        float half = width / 2f;
        int i = used;
        darkLines[i] = r - half; darkLines[i + 1] = t; darkLines[i + 2] = r - half; darkLines[i + 3] = b;
        darkLines[i + 4] = l; darkLines[i + 5] = b - half; darkLines[i + 6] = r; darkLines[i + 7] = b - half;
        lightLines[i] = r + half; lightLines[i + 1] = t; lightLines[i + 2] = r + half; lightLines[i + 3] = b;
        lightLines[i + 4] = l; lightLines[i + 5] = b + half; lightLines[i + 6] = r; lightLines[i + 7] = b + half;
        used += 8;
    }
}
