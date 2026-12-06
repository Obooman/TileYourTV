package com.gathin.tvhome;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.SpannableString;
import android.text.Spanned;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Newly installed apps on TileTV's home: they take the last places, oldest install first, so nothing the owner has
 * arranged moves, and each carries a small dot before its name until it has been opened once.
 *
 * "New" needs no list of its own: the tiles' order is saved (Order) the first time Home is built and again each
 * time an app arrives, so an app the saved order has no place for is one that was not there before. An app that
 * only went away for a while (its storage not mounted yet at boot, a disabled package) still has its place, and
 * comes back to it unmarked. Only the keys still waiting for their first opening are kept here.
 */
final class TileNew {
    private TileNew() { }

    private static final String PREFS = "tile_home", KEY = "new";

    /**
     * The keys, of those on Home in this order, that the saved order has no place for: the apps that have arrived
     * since it was saved. None when there is no saved order yet (the first time Home is built every app would be).
     */
    static List<String> arrived(Map<String, Integer> ranks, List<String> keys) {
        if (ranks.isEmpty()) return Collections.emptyList();
        List<String> out = new ArrayList<>();
        for (String key : keys) if (!ranks.containsKey(key)) out.add(key);
        return out;
    }

    /**
     * The keys to mark as new: those marked before that are still on Home, and the ones that have just arrived.
     * Saved when that is a different set from the one kept.
     */
    static Set<String> marked(Context ctx, List<String> present, List<String> arrived) {
        SharedPreferences prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        Set<String> kept = prefs.getStringSet(KEY, Collections.emptySet());
        Set<String> now = new HashSet<>(kept);
        now.retainAll(present);
        now.addAll(arrived);
        if (!now.equals(kept)) prefs.edit().putStringSet(KEY, new HashSet<>(now)).apply();
        return now;
    }

    /** The app has been opened: it is not new any more. */
    static void opened(Context ctx, String key) {
        SharedPreferences prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        Set<String> now = new HashSet<>(prefs.getStringSet(KEY, Collections.emptySet()));
        if (now.remove(key)) prefs.edit().putStringSet(KEY, now).apply();
    }

    /** The dot's colour on the dark silk and on paper. */
    private static final int DOT = 0xFF5BB0FF, DOT_ON_PAPER = 0xFF1E6FD9;

    /** A new app's name as its cell shows it: a small coloured dot, then the name. */
    static CharSequence name(Context ctx, String name) {
        SpannableString s = new SpannableString("\u25CF" + name);
        s.setSpan(new Dot(TileWallpaper.look(ctx).paper ? DOT_ON_PAPER : DOT), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return s;
    }

    /**
     * The dot, drawn rather than taken from a font: a filled circle a little over a third of the text's height,
     * level with the middle of the lower-case letters, with a gap after it.
     */
    private static final class Dot extends android.text.style.ReplacementSpan {
        private final int color;

        Dot(int color) {
            this.color = color;
        }

        @Override
        public int getSize(android.graphics.Paint paint, CharSequence text, int start, int end,
                           android.graphics.Paint.FontMetricsInt fm) {
            return Math.round(paint.getTextSize() * 0.70f);   // the dot and the gap to the name
        }

        @Override
        public void draw(android.graphics.Canvas canvas, CharSequence text, int start, int end, float x, int top,
                         int y, int bottom, android.graphics.Paint paint) {
            float radius = paint.getTextSize() * 0.19f;
            int was = paint.getColor();
            boolean antiAlias = paint.isAntiAlias();
            paint.setColor(color);
            paint.setAntiAlias(true);
            // Level with the middle of an x: about a quarter of the text size above the baseline.
            canvas.drawCircle(x + radius, y - paint.getTextSize() * 0.27f, radius, paint);
            paint.setColor(was);
            paint.setAntiAlias(antiAlias);
        }
    }
}
