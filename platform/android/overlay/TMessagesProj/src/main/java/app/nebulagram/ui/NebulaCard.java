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
    private final boolean separate = NebulaShape.separateRows();
    private final boolean insetGroups = NebulaShape.iosSections();
    private ViewGroup.MarginLayoutParams insetParams;
    private LinearLayout.LayoutParams spacedParams;
    private int originalTop;
    private int appliedTop;

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (insetGroups && getLayoutParams() instanceof ViewGroup.MarginLayoutParams && getLayoutParams() != insetParams) {
            insetParams = (ViewGroup.MarginLayoutParams) getLayoutParams();
            insetParams.leftMargin += AndroidUtilities.dp(3);
            insetParams.rightMargin += AndroidUtilities.dp(3);
            setLayoutParams(insetParams);
        }
        updateGroupSpacing();
    }

    @Override protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (changedView == this && isAttachedToWindow()) updateGroupSpacing();
    }

    // Only the two joins next to this card can change when a section expands or collapses.
    private void updateGroupSpacing() {
        if (!(getParent() instanceof LinearLayout) || getParent() instanceof NebulaCard) return;
        LinearLayout column = (LinearLayout) getParent();
        if (column.getOrientation() != VERTICAL) return;
        int index = column.indexOfChild(this);
        if (index < 0) return;
        View previous = null;
        for (int i = index - 1; i >= 0; i--) {
            if (column.getChildAt(i).getVisibility() == GONE) continue;
            previous = column.getChildAt(i);
            break;
        }
        if (getVisibility() != GONE) {
            spaceAfter(previous);
            previous = this;
        }
        for (int i = index + 1; i < column.getChildCount(); i++) {
            View next = column.getChildAt(i);
            if (next.getVisibility() == GONE) continue;
            if (next instanceof NebulaCard) ((NebulaCard) next).spaceAfter(previous);
            break;
        }
    }

    private void spaceAfter(View previous) {
        if (!(getLayoutParams() instanceof LinearLayout.LayoutParams)) return;
        LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) getLayoutParams();
        if (spacedParams != params || params.topMargin != appliedTop) {
            spacedParams = params;
            originalTop = params.topMargin;
        }
        appliedTop = originalTop;
        if (previous instanceof NebulaCard && previous.getLayoutParams() instanceof LayoutParams) {
            int bottom = ((LayoutParams) previous.getLayoutParams()).bottomMargin;
            int gap = Math.max(AndroidUtilities.dp(6), NebulaShape.gap(12));
            appliedTop = Math.max(originalTop, gap - bottom);
        }
        if (params.topMargin != appliedTop) {
            params.topMargin = appliedTop;
            setLayoutParams(params);
        }
    }

    private boolean hasRows;
    private boolean suppressDividers;

    public NebulaCard(@NonNull Context context) {
        super(context);
        theme = NebulaTheme.of(context);
        setOrientation(VERTICAL);

        if (separate) {
            // Каждая строка со своей карточкой: у группы фона нет, иначе он
            // проступал бы в промежутках между ними.
            setClipToOutline(false);
        } else {
            int radius = insetGroups ? NebulaShape.radius(28) : NebulaShape.radius(20);
            setBackground(NebulaSettingsStyle.cardBackgroundPx(context, radius));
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
        row.setBackground(NebulaSettingsStyle.cardBackgroundPx(getContext(), radius));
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
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        view.setTextColor(NebulaSettingsStyle.headerTextColor(context));
        view.setTypeface(AndroidUtilities.bold());
        view.setAllCaps(false);
        view.setPadding(AndroidUtilities.dp(8), AndroidUtilities.dp(18),
                AndroidUtilities.dp(8), AndroidUtilities.dp(7));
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
            int side = AndroidUtilities.dp(getParent() instanceof NebulaCard ? 15 : NebulaShape.iosSections() ? 12 : 8);
            if (getPaddingTop() != top || getPaddingLeft() != side) {
                setPadding(side, top, side, getPaddingBottom());
            }
            super.onMeasure(width, height);
        }
    }
}
