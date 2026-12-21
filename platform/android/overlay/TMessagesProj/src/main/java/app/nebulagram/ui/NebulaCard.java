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
    private final boolean separate = NebulaShape.separateRows();
    private final boolean insetGroups = NebulaShape.iosSections();
    private ViewGroup.MarginLayoutParams insetParams;

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (insetGroups && getLayoutParams() instanceof ViewGroup.MarginLayoutParams && getLayoutParams() != insetParams) {
            insetParams = (ViewGroup.MarginLayoutParams) getLayoutParams();
            insetParams.leftMargin += AndroidUtilities.dp(3);
            insetParams.rightMargin += AndroidUtilities.dp(3);
            setLayoutParams(insetParams);
        }
    }
    private final android.graphics.RectF bounds = new android.graphics.RectF();

    @Override protected void onDraw(android.graphics.Canvas canvas) {
        super.onDraw(canvas);
        if (glass == null || getBackground() != null) return;
        int page = NebulaSettingsStyle.basePageColor(getContext());
        int fill = NebulaSettingsStyle.cardFillColor(getContext());
        if (separate) {
            int radius = insetGroups ? NebulaShape.radius(26) : NebulaShape.radius(18);
            for (int i = 0; i < getChildCount(); i++) {
                View row = getChildAt(i);
                if (row.getVisibility() != VISIBLE || row.getAlpha() == 0f || row.getBackground() != null) continue;
                bounds.set(row.getX(), row.getY(), row.getX() + row.getWidth(), row.getY() + row.getHeight());
                if (canvas.quickReject(bounds, android.graphics.Canvas.EdgeType.AA)) continue;
                glass.draw(canvas, bounds, radius, radius, row.getAlpha(), page, fill, theme.isDark());
            }
        } else {
            bounds.set(0, 0, getWidth(), getHeight());
            int radius = insetGroups ? NebulaShape.radius(28) : NebulaShape.radius(20);
            glass.draw(canvas, bounds, radius, radius, 1f, page, fill, theme.isDark());
        }
    }

    private boolean hasRows;
    private boolean suppressDividers;

    public NebulaCard(@NonNull Context context) {
        super(context);
        theme = NebulaTheme.of(context);
        setOrientation(VERTICAL);

        if (separate) {
            if (NebulaSectionGlass.enabled()) {
                setWillNotDraw(false);
                glass = new NebulaSectionGlass(this);
            }
            // Каждая строка со своей карточкой: у группы фона нет, иначе он
            // проступал бы в промежутках между ними.
            setClipToOutline(false);
        } else {
            int radius = insetGroups ? NebulaShape.radius(28) : NebulaShape.radius(20);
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
            dividerParams.setMarginEnd(AndroidUtilities.dp(14));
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
        int radius = insetGroups ? NebulaShape.radius(26) : NebulaShape.radius(18);
        if (glass != null) {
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
        if (hasRows) params.topMargin = AndroidUtilities.dp(6);
        addView(row, params);
        hasRows = true;
        return this;
    }

    public boolean isEmpty() {
        return !hasRows;
    }

    /** Heading for groups that own a shared surface. */
    public NebulaCard sectionTitle(CharSequence text) {
        TextView view = new TextView(getContext());
        view.setText(text);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        view.setTextColor(theme.onSurface());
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

    public static View header(Context context, CharSequence text) {
        TextView view = new Header(context);
        view.setText(text);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        view.setTextColor(NebulaTheme.of(context).onSurface());
        view.setTypeface(AndroidUtilities.bold());
        view.setAllCaps(false);
        view.setPadding(AndroidUtilities.dp(3), AndroidUtilities.dp(18),
                AndroidUtilities.dp(3), AndroidUtilities.dp(9));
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
            int side = AndroidUtilities.dp(getParent() instanceof NebulaCard ? 15 : NebulaShape.iosSections() ? 6 : 3);
            if (getPaddingTop() != top || getPaddingLeft() != side) {
                setPadding(side, top, side, getPaddingBottom());
            }
            super.onMeasure(width, height);
        }
    }
}
