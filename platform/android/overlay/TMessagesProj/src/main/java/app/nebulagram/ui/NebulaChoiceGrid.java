package app.nebulagram.ui;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import org.telegram.messenger.AndroidUtilities;
import static org.telegram.messenger.AndroidUtilities.dp;

/** Shared, width-aware settings choices. Tiles keep the real preview separate from the hit target. */
final class NebulaChoiceGrid extends LinearLayout {
    interface Factory { View build(int index); }
    interface Selection { void select(int index); }

    private final Tile[] tiles;
    private final int columns;

    NebulaChoiceGrid(Context c, String[] names, int selected, int columns, int height, Factory factory, Selection listener) {
        super(c);
        this.columns = columns;
        tiles = new Tile[names.length];
        setOrientation(VERTICAL);
        setPadding(dp(6), dp(4), dp(6), dp(8));
        for (int i = 0; i < names.length; i++) {
            final int index = i;
            Tile tile = new Tile(c, names[i], height, factory.build(i));
            tile.setOnClickListener(v -> {
                if (v.isSelected()) return;
                NebulaHaptics.tick(v);
                choose(index);
                listener.select(index);
            });
            tiles[i] = tile;
        }
        choose(selected);
    }

    private int count;
    @Override protected void onMeasure(int w, int h) {
        int available = MeasureSpec.getSize(w) - getPaddingLeft() - getPaddingRight();
        int cap = Math.max(1, available / dp((columns == 2 ? 128 : 76) * getResources().getConfiguration().fontScale));
        int next = Math.min(columns, cap);
        if (next == 3 && tiles.length == 4) next = 2;
        if (count != next) {
            count = next;
            for (int i = 0; i < getChildCount(); i++) ((LinearLayout) getChildAt(i)).removeAllViews();
            removeAllViews();
            LinearLayout row = null;
            for (int i = 0; i < tiles.length; i++) {
                if (i % count == 0) {
                    row = new LinearLayout(getContext());
                    row.setBaselineAligned(false);
                    addView(row, new LayoutParams(-1, -2));
                }
                LayoutParams params = new LayoutParams(0, -1, 1f);
                int gap = dp(columns == 2 ? 5 : 3);
                params.setMargins(gap, gap, gap, gap);
                row.addView(tiles[i], params);
            }
        }
        super.onMeasure(w, h);
    }

    private void choose(int index) {
        for (int i = 0; i < tiles.length; i++) tiles[i].select(i == index);
    }

    static GradientDrawable panel(Context c, boolean selected, int radius) {
        int base = NebulaSettingsStyle.cardFillColor(c);
        int color = NebulaSettingsStyle.accent(c);
        int ink = NebulaTheme.of(c).onSurface();
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(radius));
        bg.setColor(NebulaExpressive.blendOpaque(base, selected ? color : ink, selected ? .18f : .042f));
        bg.setStroke(selected ? dp(2) : Math.max(1, dp(.65f)), selected ? color : NebulaTheme.stateLayer(ink, .10f));
        return bg;
    }

    private static final class Tile extends LinearLayout {
        final TextView label;
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path check = new Path();
        Tile(Context c, String name, int height, View sample) {
            super(c);
            setOrientation(VERTICAL);
            setGravity(Gravity.CENTER_HORIZONTAL);
            setFocusable(true);
            setContentDescription(name);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
            setDescendantFocusability(FOCUS_BLOCK_DESCENDANTS);
            sample.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            addView(sample, new LayoutParams(-1, dp(height)));
            label = new TextView(c);
            label.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            label.setText(name);
            label.setTextSize(height >= 96 ? 14 : height >= 80 ? 12 : 11);
            label.setGravity(Gravity.CENTER);
            label.setMaxLines(2);
            label.setEllipsize(TextUtils.TruncateAt.END);
            label.setPadding(dp(3), 0, dp(3), dp(8));
            addView(label, new LayoutParams(-1, -2));
        }
        void select(boolean checked) {
            setSelected(checked);
            setBackground(panel(getContext(), checked, 15));
            NebulaTheme theme = NebulaTheme.of(getContext());
            label.setTextColor(checked ? theme.onSurface() : theme.onSurfaceVariant());
            label.setTypeface(checked ? AndroidUtilities.bold() : Typeface.DEFAULT);
        }
        @Override public boolean onInterceptTouchEvent(MotionEvent event) { return true; }
        @Override protected void dispatchDraw(Canvas canvas) {
            super.dispatchDraw(canvas);
            float x = getLayoutDirection() == LAYOUT_DIRECTION_RTL ? dp(15) : getWidth() - dp(15), y = dp(15);
            int color = NebulaSettingsStyle.accent(getContext());
            paint.setStyle(isSelected() ? Paint.Style.FILL : Paint.Style.STROKE);
            paint.setStrokeWidth(dp(1));
            paint.setColor(isSelected() ? color : NebulaTheme.stateLayer(NebulaTheme.of(getContext()).onSurface(), .15f));
            canvas.drawCircle(x,y,dp(8),paint);
            if (isSelected()) {
                paint.setColor(NebulaExpressive.ink(color));
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeCap(Paint.Cap.ROUND);
                paint.setStrokeWidth(dp(1.35f));
                check.rewind();
                check.moveTo(x-dp(3.5f),y); check.lineTo(x-dp(1),y+dp(2.5f)); check.lineTo(x+dp(4),y-dp(3));
                canvas.drawPath(check, paint);
            }
        }
    }
}
