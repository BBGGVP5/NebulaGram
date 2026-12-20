package app.nebulagram.ui;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;

import org.telegram.messenger.AndroidUtilities;

/**
 * Telegram-style inset group, shared by every Nebula settings route.
 *
 * <p>An optional header sits above the card rather than inside it, which is
 * what keeps a screen of several cards readable at a glance.
 */
public class NebulaCard extends LinearLayout {

    private final NebulaTheme theme;
    private NebulaSectionGlass glass;
    private final boolean linked = NebulaExpressive.enabled() && !NebulaShape.separateRows();
    private final boolean separate = linked || NebulaShape.separateRows();
    private final android.graphics.Paint panelPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
    private final android.graphics.Path panelPath = new android.graphics.Path();
    private final float[] corners = new float[8];
    private final android.graphics.RectF bounds = new android.graphics.RectF();

    @Override protected void onDraw(android.graphics.Canvas canvas) {
        super.onDraw(canvas);
        if ((!linked && glass == null) || getBackground() != null) return;
        int page = NebulaSettingsStyle.basePageColor(getContext());
        int fill = NebulaSettingsStyle.cardFillColor(getContext());
        if (separate) {
            int radius = NebulaShape.radius(18);
            for (int i = 0; i < getChildCount(); i++) {
                View row = getChildAt(i);
                if (row.getVisibility() != VISIBLE || row.getAlpha() == 0f || row.getBackground() != null) continue;
                bounds.set(row.getX(), row.getY(), row.getX() + row.getWidth(), row.getY() + row.getHeight());
                if (canvas.quickReject(bounds, android.graphics.Canvas.EdgeType.AA)) continue;
                int top = linked && i>0 ? AndroidUtilities.dp(5) : radius;
                int bottom = linked && i+1<getChildCount() ? AndroidUtilities.dp(5) : radius;
                if (glass != null) {
                    glass.draw(canvas, bounds, top, bottom, row.getAlpha(), page, fill, theme.isDark());
                } else {
                    for (int j=0;j<8;j++) corners[j]=j<4 ? top : bottom;
                    panelPath.rewind();
                    panelPath.addRoundRect(bounds,corners,android.graphics.Path.Direction.CW);
                    panelPaint.setColor(fill);
                    panelPaint.setAlpha(Math.round(row.getAlpha()*255));
                    canvas.drawPath(panelPath,panelPaint);
                }
            }
        } else {
            bounds.set(0, 0, getWidth(), getHeight());
            int radius = NebulaShape.radius(20);
            glass.draw(canvas, bounds, radius, radius, 1f, page, fill, theme.isDark());
        }
    }

    private boolean hasRows;
    private boolean suppressDividers;

    public NebulaCard(@NonNull Context context) {
        super(context);
        theme = NebulaTheme.of(context);
        setOrientation(VERTICAL);
        if (linked) setWillNotDraw(false);

        if (separate) {
            if (NebulaSectionGlass.enabled()) {
                setWillNotDraw(false);
                glass = new NebulaSectionGlass(this);
            }
            // Каждая строка со своей карточкой: у группы фона нет, иначе он
            // проступал бы в промежутках между ними.
            setClipToOutline(false);
        } else {
            int radius = NebulaShape.radius(20);
            if (NebulaSectionGlass.enabled()) {
                setWillNotDraw(false);
                setOutlineProvider(new android.view.ViewOutlineProvider() {
                    @Override public void getOutline(View view, android.graphics.Outline outline) {
                        outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radius);
                    }
                });
                glass = new NebulaSectionGlass(this);
            } else {
                setBackground(NebulaSettingsStyle.cardBackgroundPx(context, radius));
            }
            // Rows draw ripples that must be clipped to the rounded shape.
            setClipToOutline(true);
        }
    }

    /** Adds a row, with a divider between neighbours. */
    public NebulaCard add(View row) {
        if (separate) return addSeparate(row);
        if (hasRows) {
            View divider = NebulaRow.divider(getContext());
            LayoutParams dividerParams = (LayoutParams) divider.getLayoutParams();
            int insetDp = row instanceof NebulaRow ? ((NebulaRow) row).dividerInsetDp() : 16;
            dividerParams.setMarginStart(AndroidUtilities.dp(insetDp));
            dividerParams.setMarginEnd(0);
            divider.setLayoutParams(dividerParams);
            divider.setTag("nebula-divider");
            addView(divider);
        }
        LayoutParams rowParams = new LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        if (row instanceof NebulaConnectionCard) {
            // Keep the connection card's outline clear of this group's clipping edge
            // and the following divider/server row.
            int inset = AndroidUtilities.dp(2);
            rowParams.setMargins(inset, inset, inset, AndroidUtilities.dp(8));
        }
        addView(row, rowParams);
        hasRows = true;
        return this;
    }

    /**
     * Строка со своей карточкой. Разделители не нужны: их работу делает
     * промежуток, а рисовать и то и другое значит разделять дважды.
     */
    private NebulaCard addSeparate(View row) {
        int radius = NebulaShape.radius(18);
        if (glass != null || linked) {
            row.setBackground(null);
            row.setOutlineProvider(new android.view.ViewOutlineProvider() {
                @Override public void getOutline(View view, android.graphics.Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radius);
                }
            });
        } else {
            row.setBackground(NebulaSettingsStyle.cardBackgroundPx(getContext(), radius));
        }
        row.setClipToOutline(true);
        LayoutParams params = new LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        if (hasRows) params.topMargin = AndroidUtilities.dp(linked ? 2 : 6);
        addView(row, params);
        hasRows = true;
        return this;
    }

    public boolean isEmpty() {
        return !hasRows;
    }

    /** Cherrygram-style accented section label rendered cleanly inside the top of a card. */
    public NebulaCard sectionTitle(CharSequence text) {
        suppressDividers = true;
        TextView view = new TextView(getContext());
        view.setText(text);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        view.setTextColor(NebulaSettingsStyle.headerTextColor(getContext()));
        view.setTypeface(AndroidUtilities.bold());
        view.setAllCaps(false);
        view.setPadding(AndroidUtilities.dp(18), AndroidUtilities.dp(14),
                AndroidUtilities.dp(18), AndroidUtilities.dp(6));
        addView(view, new LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return this;
    }

    /** Hides hairline dividers inside this card so rows breathe with whitespace like Cherrygram. */
    public NebulaCard noDividers() {
        suppressDividers = true;
        return this;
    }

    @Override
    protected void onMeasure(int width, int height) {
        boolean hasVisibleRow = false;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if ("nebula-divider".equals(child.getTag())) {
                boolean nextVisible = i + 1 < getChildCount() && getChildAt(i + 1).getVisibility() != GONE;
                child.setVisibility(!suppressDividers && hasVisibleRow && nextVisible && !NebulaAppearance.hideDividers() ? VISIBLE : GONE);
            } else if (child.getVisibility() != GONE) hasVisibleRow = true;
        }
        super.onMeasure(width, height);
    }

    /**
     * The label above a card. Material 3 sets section headers in the accent
     * colour at label-small size, which is also how they read in the mockup.
     */
    public static View header(Context context, CharSequence text) {
        TextView view = new Header(context);
        view.setText(text);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        view.setTextColor(NebulaSettingsStyle.headerTextColor(context));
        view.setTypeface(AndroidUtilities.bold());
        view.setAllCaps(false);
        view.setPadding(AndroidUtilities.dp(18), AndroidUtilities.dp(18),
                AndroidUtilities.dp(18), AndroidUtilities.dp(8));
        return view;
    }

    private static final class Header extends TextView {
        Header(Context context) { super(context); }

        @Override protected void onMeasure(int width, int height) {
            boolean afterIntroduction = false;
            if (getParent() instanceof ViewGroup) {
                ViewGroup parent = (ViewGroup) getParent();
                for (int i = parent.indexOfChild(this) - 1; i >= 0; i--) {
                    View previous = parent.getChildAt(i);
                    if (previous.getVisibility() == GONE) continue;
                    afterIntroduction = previous instanceof NebulaSettingsHero;
                    break;
                }
            }
            // The introduction already owns the gap to the first setting.
            // Later group headers retain their separation from the last card.
            int top = afterIntroduction ? 0 : NebulaShape.gap(18);
            if (getPaddingTop() != top) {
                setPadding(getPaddingLeft(), top, getPaddingRight(), getPaddingBottom());
            }
            super.onMeasure(width, height);
        }
    }
}
