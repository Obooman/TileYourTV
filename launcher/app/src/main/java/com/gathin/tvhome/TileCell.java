package com.gathin.tvhome;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;

/**
 * One cell of TileTV's grid (item_tile.xml): as wide as its column and a tile_rows share of the grid's height,
 * so the rows exactly fill the screen under the top bar. Lays out its four children itself: the focus panel and
 * the sheen fill the cell, the icon is a square centred a little above the middle, the name sits near the bottom.
 */
public class TileCell extends ViewGroup {
    /** Icon side as a share of the cell's shorter side, and its centre as a share of the cell's height. */
    static final float ICON_SHARE = 0.60f, ICON_CENTER_Y = 0.43f;

    private final int rows;
    private View shadow, sheen, icon, name;
    private TileBlock panel;
    private final int reach;
    private final int[] location = new int[2];
    private PressListener pressListener;

    /** OK went down (true) or came up (false) on this cell. */
    interface PressListener {
        void onPress(boolean pressed);
    }

    void setPressListener(PressListener l) {
        pressListener = l;
    }

    private boolean settingIcon;

    /**
     * Shows this drawable as the cell's icon. The icon view has the size onMeasure gives it whatever it shows,
     * so the layout pass an ImageView asks for when its drawable changes size is not run.
     */
    void setIcon(android.graphics.drawable.Drawable drawable) {
        settingIcon = true;
        ((android.widget.ImageView) icon).setImageDrawable(drawable);
        settingIcon = false;
    }

    @Override
    public void requestLayout() {
        if (!settingIcon) super.requestLayout();
    }

    @Override
    public void setPressed(boolean pressed) {
        boolean was = isPressed();
        super.setPressed(pressed);
        if (was != pressed && pressListener != null) pressListener.onPress(pressed);
    }

    public TileCell(Context context, AttributeSet attrs) {
        super(context, attrs);
        rows = TileHome.rows(context);
        float density = context.getResources().getDisplayMetrics().density;
        reach = Math.round(TileHome.SHADOW_REACH_DP * density);
        // No system shadow: Android draws it under the whole outline, so it showed through the translucent
        // focus panel. TileHome bakes one that lies only outside the cell; translationZ still draws the focused
        // cell above its neighbours.
        setOutlineProvider(null);
        // The shadow reaches past the cell's edges.
        setClipChildren(false);
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();
        shadow = findViewById(R.id.tileShadow);
        panel = findViewById(R.id.tilePanel);
        sheen = findViewById(R.id.tileSheen);
        icon = findViewById(R.id.icon);
        name = findViewById(R.id.name);
        // The icon, the name and the light sweep lie on the block's front face: they take the same projection,
        // a scale about the vanishing point.
        panel.setFaceListener((k, px, py) -> {
            project(icon, k, px, py);
            project(name, k, px, py);
            project(sheen, k, px, py);
        });
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec);
        int h = 0;
        if (getParent() instanceof View) {
            View grid = (View) getParent();
            h = (grid.getHeight() - grid.getPaddingTop() - grid.getPaddingBottom()) / rows;
        }
        if (h <= 0) h = Math.round(w * 0.9f);   // before the grid has a height: close to the final cell
        setMeasuredDimension(w, h);
        int exactW = MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY);
        int exactH = MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY);
        panel.measure(exactW, exactH);
        sheen.measure(exactW, exactH);
        shadow.measure(MeasureSpec.makeMeasureSpec(w + 2 * reach, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(h + 2 * reach, MeasureSpec.EXACTLY));
        int side = Math.round(Math.min(w, h) * ICON_SHARE);
        icon.measure(MeasureSpec.makeMeasureSpec(side, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(side, MeasureSpec.EXACTLY));
        name.measure(exactW, MeasureSpec.makeMeasureSpec(h, MeasureSpec.AT_MOST));
    }

    private static void project(View v, float k, float px, float py) {
        v.setPivotX(px - v.getLeft());
        v.setPivotY(py - v.getTop());
        v.setScaleX(k);
        v.setScaleY(k);
    }

    /**
     * Shades the block from the wallpaper behind this cell and tells it where the cell sits against the screen's
     * centre, which decides the sides it shows. Called when the cell gains focus, so a scrolled grid is right.
     */
    void lightPanel() {
        View root = getRootView();
        int rootW = root == null ? 0 : root.getWidth(), rootH = root == null ? 0 : root.getHeight();
        if (rootW <= 0 || rootH <= 0 || getHeight() <= 0) return;
        getLocationInWindow(location);
        float top = (float) location[1] / rootH, bottom = (float) (location[1] + getHeight()) / rootH;
        float x = (location[0] + getWidth() / 2f) / rootW;
        panel.setColors(TileWallpaper.blockColor(getContext(), x, top), TileWallpaper.blockColor(getContext(), x, bottom));
        panel.setVanishingPoint(rootW / 2f - location[0], rootH / 2f - location[1]);
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        if (w > 0 && h > 0) shadow.setBackground(TileHome.shadow(getContext(), w, h));
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int w = r - l, h = b - t;
        // The baked shadow already falls below the cell by its drop.
        shadow.layout(-reach, -reach, w + reach, h + reach);
        panel.layout(0, 0, w, h);
        sheen.layout(0, 0, w, h);
        int side = icon.getMeasuredWidth();
        int cy = Math.round(h * ICON_CENTER_Y);
        icon.layout((w - side) / 2, cy - side / 2, (w + side) / 2, cy + side / 2);
        // Name between the icon and the bottom edge, nearer the bottom.
        int nh = name.getMeasuredHeight();
        int nameTop = Math.min(h - nh - Math.round(h * 0.06f), cy + side / 2 + Math.round(h * 0.06f));
        name.layout(0, nameTop, w, nameTop + nh);
    }
}
