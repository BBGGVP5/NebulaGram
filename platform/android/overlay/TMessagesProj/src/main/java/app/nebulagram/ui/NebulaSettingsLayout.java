package app.nebulagram.ui;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import org.telegram.ui.ActionBar.ActionBar;

/** One native bar. Scrolling forms reserve its inset and sample only the content beneath it. */
public final class NebulaSettingsLayout extends FrameLayout {
    private int linkSection = -100;
    private boolean keepTitle;
    private final ActionBar bar;
    private final View body;
    private final NebulaMiniPlayer dock;
    private final boolean overlayHeader;
    private final android.widget.ScrollView scroll;
    private final int initialTopPadding;
    private final android.view.ViewTreeObserver.OnScrollChangedListener scrollListener = this::updateTitle;
    private NebulaSettingsBackdrop backdrop;
    private final android.graphics.Paint fallbackPaint = new android.graphics.Paint();

    public static View wrap(Context context, ActionBar bar, View body) {
        return new NebulaSettingsLayout(context, bar, body);
    }

    public static View wrap(Context context, ActionBar bar, View body, int section) {
        NebulaSettingsLayout layout = new NebulaSettingsLayout(context, bar, body);
        layout.linkSection = section;
        return layout;
    }

    public static View wrapWithVisibleTitle(Context context, ActionBar bar, View body, int section) {
        NebulaSettingsLayout layout = new NebulaSettingsLayout(context, bar, body);
        layout.linkSection = section;
        layout.keepTitle = true;
        return layout;
    }

    private NebulaSettingsLayout(Context context, ActionBar bar, View body) {
        super(context);
        this.bar = bar;
        this.body = body;
        scroll = findScroll(body);
        // The page wash must continue behind the bar, even without hardware blur.
        overlayHeader = scroll != null;
        initialTopPadding = scroll == null ? 0 : scroll.getPaddingTop();
        if (scroll != null) scroll.setClipToPadding(false);
        refreshPageChrome();
        setClipChildren(true);
        // Telegram must not add a second sibling bar or reserve its height twice.
        bar.setAddToContainer(false);
        if (bar.getParent() instanceof ViewGroup) ((ViewGroup) bar.getParent()).removeView(bar);
        if (body.getParent() instanceof ViewGroup) ((ViewGroup) body.getParent()).removeView(body);
        addView(body);
        addView(bar);
        dock = scroll == null ? null : new NebulaMiniPlayer(context, true);
        if (dock != null) addView(dock);
        android.widget.ImageView back = bar.getBackButton();
        if (back != null) {
            back.setBackground(NebulaSettingsStyle.headerCircleBackground(context));
        }
    }

    void refreshPageChrome() {
        setBackgroundColor(NebulaSettingsStyle.basePageColor(getContext()));
        if (overlayHeader) bar.setBackgroundColor(android.graphics.Color.TRANSPARENT);
    }

    /** The section page owns a full-size wrapper around its only scrolling child. */
    private static android.widget.ScrollView findScroll(View view) {
        if (view instanceof android.widget.ScrollView) return (android.widget.ScrollView) view;
        if (view instanceof ViewGroup && ((ViewGroup) view).getChildCount() == 1)
            return findScroll(((ViewGroup) view).getChildAt(0));
        return null;
    }
    private void updateTitle() {
        float alpha = 1f;
        if (!keepTitle && scroll != null && scroll.getChildCount() == 1 && scroll.getChildAt(0) instanceof ViewGroup) {
            ViewGroup column = (ViewGroup) scroll.getChildAt(0);
            if (column.getChildCount() > 0 && column.getChildAt(0) instanceof NebulaSettingsHero) {
                int anchor = ((NebulaSettingsHero) column.getChildAt(0)).titleScrollAnchor();
                float range = org.telegram.messenger.AndroidUtilities.dp(24);
                // Do not cross-fade the navigation title over the hero artwork.
                alpha = Math.max(0, Math.min(1, (scroll.getScrollY() - anchor) / range));
            }
        }
        if (bar.getTitleTextView() != null) bar.getTitleTextView().setAlpha(alpha);
        if (bar.getTitleTextView2() != null) bar.getTitleTextView2().setAlpha(alpha);
    }
    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (scroll != null) scroll.getViewTreeObserver().addOnScrollChangedListener(scrollListener);
    }
    @Override protected void onDetachedFromWindow() {
        if (scroll != null && scroll.getViewTreeObserver().isAlive()) scroll.getViewTreeObserver().removeOnScrollChangedListener(scrollListener);
        super.onDetachedFromWindow();
    }

    @Override protected void dispatchDraw(android.graphics.Canvas canvas) {
        if (!overlayHeader) { super.dispatchDraw(canvas); return; }
        drawChild(canvas, body, getDrawingTime());
        int height = bar.getMeasuredHeight();
        if (bar.getVisibility() == VISIBLE && height > 0) {
            // At rest the body already contains the correct pixels. A second tinted
            // capture here created a black band even when nothing had scrolled under it.
            int distance = scroll.getScrollY();
            if (NebulaExpressive.enabled()) {
                fallbackPaint.setColor(NebulaSettingsStyle.topPageColor(getContext()));
                canvas.drawRect(0, 0, getWidth(), height, fallbackPaint);
            } else if (distance > 0 && getWidth() > 0) {
                if (canvas.isHardwareAccelerated() && NebulaProfileGlass.supported()) {
                    if (backdrop == null) backdrop = new NebulaSettingsBackdrop(NebulaSettingsStyle.topPageColor(getContext()));
                    int ramp = Math.max(1, org.telegram.messenger.AndroidUtilities.dp(16));
                    int alpha = Math.round(255f * Math.min(1f, distance / (float) ramp));
                    backdrop.draw(canvas, body, getWidth(), height, alpha);
                } else if (!NebulaSectionGlass.drawSettingsHeader(canvas, body, height)) {
                    fallbackPaint.setColor(NebulaSettingsStyle.topPageColor(getContext()) | 0xFF000000);
                    canvas.drawRect(0, 0, getWidth(), height, fallbackPaint);
                }
            }
            drawChild(canvas, bar, getDrawingTime());
        }
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child != body && child != bar && child.getVisibility() != GONE) {
                drawChild(canvas, child, getDrawingTime());
            }
        }
    }
    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        int height = MeasureSpec.getSize(heightSpec);
        bar.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(height, MeasureSpec.AT_MOST));
        int top = bar.getVisibility() == GONE ? 0 : bar.getMeasuredHeight();
        if (overlayHeader) scroll.setPadding(scroll.getPaddingLeft(), initialTopPadding + top, scroll.getPaddingRight(), scroll.getPaddingBottom());
        int playerHeight = dock != null && dock.getVisibility() == VISIBLE ? org.telegram.messenger.AndroidUtilities.dp(62) : 0;
        if (playerHeight != 0) dock.measure(MeasureSpec.makeMeasureSpec(Math.max(0, width - org.telegram.messenger.AndroidUtilities.dp(16)), MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(org.telegram.messenger.AndroidUtilities.dp(56), MeasureSpec.EXACTLY));
        body.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(Math.max(0, height - playerHeight - (overlayHeader ? 0 : top)), MeasureSpec.EXACTLY));
        int fullWidth = MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY);
        int fullHeight = MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY);
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child != body && child != bar && child != dock && child.getVisibility() != GONE) {
                child.measure(fullWidth, fullHeight);
            }
        }
        setMeasuredDimension(width, height);
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int top = bar.getVisibility() == GONE ? 0 : bar.getMeasuredHeight();
        bar.layout(0, 0, getMeasuredWidth(), top);
        int bodyTop = overlayHeader ? 0 : top;
        body.layout(0, bodyTop, getMeasuredWidth(), bodyTop + body.getMeasuredHeight());
        if (dock != null && dock.getVisibility() == VISIBLE) {
            int x = (getMeasuredWidth() - dock.getMeasuredWidth()) / 2;
            int y = bodyTop + body.getMeasuredHeight();
            dock.layout(x, y, x + dock.getMeasuredWidth(), y + dock.getMeasuredHeight());
        }
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child != body && child != bar && child != dock && child.getVisibility() != GONE) {
                child.layout(0, 0, getMeasuredWidth(), getMeasuredHeight());
            }
        }
        updateTitle();
        if (linkSection != -100) NebulaSettingsLinks.bind(body, linkSection);
    }
}
