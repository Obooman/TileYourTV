package com.gathin.tvhome;

import android.util.LongSparseArray;
import android.view.View;
import android.view.ViewTreeObserver;

import androidx.dynamicanimation.animation.DynamicAnimation;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.recyclerview.widget.RecyclerView;

import java.util.WeakHashMap;

/**
 * Tiles changing places on TileTV's home, so that none of them jumps.
 *
 * Moving an app (Move in the tile menu, then the D-pad): the carried tile and the ones that make room for it
 * change places like cards being switched. The carried one, lifted and leaning the way it goes, passes over the
 * tile that slides back under it into the cell it left.
 *
 * An app uninstalled (or one coming back to its place): the tiles after it close the gap one after another, the
 * nearest first and each a moment behind the one before, instead of all stepping forward at once.
 *
 * Either way each tile is laid out in its new cell at once, drawn where it was, and let go on a spring. The
 * engraved grid stays still under them. Only view translations move, so a frame of it redraws nothing; a change
 * that comes before the last one has settled picks every tile up from where it is.
 */
final class TileMove {
    private TileMove() { }

    /** Stiff enough to be there in about a third of a second, loose enough to land with a small settle. */
    private static final float STIFFNESS = 520f, DAMPING = 0.78f;
    /** Closing a gap: how long each tile waits after the one before it, and the longest the last one waits. */
    private static final long STEP_MS = 45, LONGEST_WAIT_MS = 420;
    /** A tile coming into the gap the others open for it: how long it waits for them, and how long it takes to appear. */
    private static final long ARRIVE_AFTER_MS = 160, ARRIVE_MS = 220;
    private static final long NO_TILE = Long.MIN_VALUE;

    /** The springs carrying a tile to its cell, and the start of those still waiting their turn. */
    private static final WeakHashMap<View, SpringAnimation[]> RUNNING = new WeakHashMap<>();
    private static final WeakHashMap<View, Runnable> WAITING = new WeakHashMap<>();

    /**
     * Runs a change that moves a tile in the grid's adapter, and slides every tile on screen from where it was to
     * where the change puts it. carriedId is the item id of the tile being carried, key the D-pad key that moved it.
     */
    static void slide(RecyclerView grid, long carriedId, int key, Runnable change) {
        run(grid, carriedId, key, false, change);
    }

    /**
     * Runs a change that takes tiles out of the grid's adapter or puts some in (an app uninstalled or installed),
     * and has the tiles that are left close up one after another, the first of them first.
     */
    static void fill(RecyclerView grid, Runnable change) {
        run(grid, NO_TILE, 0, true, change);
    }

    private static void run(RecyclerView grid, long carriedId, int key, boolean oneByOne, Runnable change) {
        // Where every tile is drawn now, by item id (ids are stable: a tile keeps its view through the change).
        final LongSparseArray<float[]> was = new LongSparseArray<>();
        for (int i = 0; i < grid.getChildCount(); i++) {
            View child = grid.getChildAt(i);
            RecyclerView.ViewHolder holder = grid.getChildViewHolder(child);
            if (!(holder instanceof AppAdapter.TileHolder)) continue;
            was.put(holder.getItemId(), new float[]{child.getLeft() + child.getTranslationX(),
                    child.getTop() + child.getTranslationY()});
        }
        change.run();
        // The grid lays the tiles out in their new cells on the next frame; just before that frame is drawn,
        // put each one back where it was and let it go.
        grid.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            int frames;

            @Override
            public boolean onPreDraw() {
                if ((grid.hasPendingAdapterUpdates() || grid.isLayoutRequested()) && ++frames < 10) return true;
                ViewTreeObserver now = grid.getViewTreeObserver();
                if (now.isAlive()) now.removeOnPreDrawListener(this);
                // The tiles in the order they stand in, so that "one after another" starts at the gap.
                java.util.List<View> moved = new java.util.ArrayList<>(), arrived = new java.util.ArrayList<>();
                for (int i = 0; i < grid.getChildCount(); i++) {
                    View child = grid.getChildAt(i);
                    RecyclerView.ViewHolder holder = grid.getChildViewHolder(child);
                    if (!(holder instanceof AppAdapter.TileHolder)) continue;
                    float[] from = was.get(holder.getItemId());
                    if (from == null) {
                        arrived.add(child);   // it was not on screen before
                        continue;
                    }
                    stop(child);
                    float dx = from[0] - child.getLeft(), dy = from[1] - child.getTop();
                    child.setTranslationX(dx);
                    child.setTranslationY(dy);
                    if (dx == 0f && dy == 0f) continue;
                    moved.add(child);
                    if (holder.getItemId() == carriedId) TileHome.carry(((AppAdapter.TileHolder) holder).cell, key);
                }
                if (oneByOne) java.util.Collections.sort(moved, (a, b) ->
                        Integer.compare(grid.getChildLayoutPosition(a), grid.getChildLayoutPosition(b)));
                long step = moved.size() > 1 ? Math.min(STEP_MS, LONGEST_WAIT_MS / (moved.size() - 1)) : 0;
                for (int i = 0; i < moved.size(); i++) {
                    final View child = moved.get(i);
                    final SpringAnimation[] springs = {spring(child, DynamicAnimation.TRANSLATION_X),
                            spring(child, DynamicAnimation.TRANSLATION_Y)};
                    RUNNING.put(child, springs);
                    long wait = oneByOne ? i * step : 0;
                    if (wait == 0) {
                        for (SpringAnimation s : springs) s.start();
                        continue;
                    }
                    // It stays where it was until its turn: the translation holds it there.
                    Runnable go = () -> {
                        WAITING.remove(child);
                        for (SpringAnimation s : springs) s.start();
                    };
                    WAITING.put(child, go);
                    child.postDelayed(go, wait);
                }
                // A tile that has come into a cell another is still leaving (an app back in its place) waits for
                // them to make room, and then fades in, instead of lying over it.
                if (oneByOne && !moved.isEmpty()) {
                    for (View child : arrived) {
                        float alpha = child.getAlpha();
                        child.setAlpha(0f);
                        android.animation.ObjectAnimator in = android.animation.ObjectAnimator.ofFloat(child, View.ALPHA, 0f, alpha);
                        in.setStartDelay(ARRIVE_AFTER_MS);
                        in.setDuration(ARRIVE_MS);
                        in.start();
                    }
                }
                return true;
            }
        });
        grid.invalidate();
    }

    /** Takes a tile off whatever was moving it or about to. */
    private static void stop(View child) {
        Runnable waiting = WAITING.remove(child);
        if (waiting != null) child.removeCallbacks(waiting);
        SpringAnimation[] old = RUNNING.remove(child);
        if (old != null) for (SpringAnimation s : old) s.cancel();
    }

    private static SpringAnimation spring(View v, DynamicAnimation.ViewProperty property) {
        SpringAnimation s = new SpringAnimation(v, property, 0f);
        s.getSpring().setStiffness(STIFFNESS).setDampingRatio(DAMPING);
        return s;
    }
}
