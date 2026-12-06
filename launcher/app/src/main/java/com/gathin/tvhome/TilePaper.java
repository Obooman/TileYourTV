package com.gathin.tvhome;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

/**
 * The paper wallpaper (TileWallpaper "paper") carried onto the launcher's panels: the tile menu, the Inputs popup,
 * the Settings menu and the App library. They are built for the dark glass, with white text; on paper each becomes
 * a card of paper with ink on it, and the focused row is filled with ink instead of white. Every method does
 * nothing unless TileTV's home is on and its wallpaper is paper, so the dark looks are untouched.
 */
final class TilePaper {
    private TilePaper() { }

    static boolean on(Context ctx) {
        return TileHome.enabled(ctx) && TileWallpaper.look(ctx).paper;
    }

    /**
     * A popup's panel (popup_inputs, popup_cards, dialog_card_prompt, or one built in code with glass_panel): the
     * card itself, the text printed straight on it, and its buttons. Rows added to it later are row()'s.
     */
    static void panel(View panel) {
        if (!on(panel.getContext())) return;
        panel.setBackgroundResource(R.drawable.glass_panel_paper);
        ink(panel, true);
    }

    /** One row of a popup (item_input, item_card_row): its background, its lines of text and its icon. */
    static void row(View row) {
        if (!on(row.getContext())) return;
        row.setBackgroundResource(R.drawable.input_row_bg_paper);
        ink(row, false);
    }

    /** A pill outside the top bar (the App library pill under the grid, a prompt's buttons), as the top bar's are. */
    static void pill(TextView pill) {
        Context ctx = pill.getContext();
        if (!on(ctx)) return;
        ColorStateList ink = ctx.getColorStateList(R.color.pill_text_paper);
        pill.setBackgroundResource(R.drawable.pill_bg_paper);
        pill.setTextColor(ink);
        pill.setCompoundDrawableTintList(ink);
    }

    /**
     * Turns the white ink under a view into dark. Text that changes colour with focus (a row's) takes the paper
     * rows' colours, its main line or its dimmer one by how strong it was; plain text keeps its strength. With
     * pills, a text that takes focus itself is a button and gets the pill look.
     */
    private static void ink(View view, boolean pills) {
        Context ctx = view.getContext();
        if (view instanceof TextView) {
            TextView text = (TextView) view;
            ColorStateList colors = text.getTextColors();
            if (pills && text.isFocusable()) pill(text);
            else if (colors.isStateful()) text.setTextColor(ctx.getColorStateList(
                    (colors.getDefaultColor() >>> 24) > 0xC0 ? R.color.row_text_paper : R.color.row_text_mid_paper));
            else text.setTextColor(ink(ctx, colors.getDefaultColor()));
        } else if (view instanceof ImageView) {
            ImageView image = (ImageView) view;
            if (image.getImageTintList() != null) image.setImageTintList(ctx.getColorStateList(R.color.row_text_paper));
        } else if (view instanceof android.view.ViewGroup) {
            android.view.ViewGroup group = (android.view.ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) ink(group.getChildAt(i), pills);
        }
    }

    /**
     * A colour chosen for the dark glass, as it should be on paper: white at some strength becomes ink at that
     * strength; a colour of its own (a green tint, an accent) stays as it is.
     */
    static int ink(Context ctx, int argb) {
        return on(ctx) && (argb & 0x00FFFFFF) == 0x00FFFFFF ? (argb & 0xFF000000) | (TileWallpaper.INK & 0x00FFFFFF) : argb;
    }
}
