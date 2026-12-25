package app.nebulagram.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.List;
import java.util.function.Consumer;
import static org.telegram.messenger.AndroidUtilities.dp;

/** Recording controls only. Never part of the encoded GL surface. */
public final class NebulaLensBar extends FrameLayout {
    private final LinearLayout row;
    private final TextView minus, plus;
    private final Consumer<String> select;
    private List<NebulaRoundLens> items;

    public NebulaLensBar(Context context, Consumer<String> select, Runnable decrease, Runnable increase) {
        super(context);
        this.select = select;
        setVisibility(GONE);
        setLayoutDirection(LAYOUT_DIRECTION_LTR);
        HorizontalScrollView strip = new HorizontalScrollView(context);
        strip.setHorizontalScrollBarEnabled(false);
        strip.setOverScrollMode(OVER_SCROLL_NEVER);
        strip.setBackground(pill(0xcc0e1925));
        strip.setClipToOutline(true);
        row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(3), dp(3), dp(3), dp(3));
        strip.addView(row, new LayoutParams(LayoutParams.WRAP_CONTENT, dp(42)));
        addView(strip, new LayoutParams(LayoutParams.WRAP_CONTENT, dp(42), Gravity.TOP | Gravity.CENTER_HORIZONTAL));
        minus = step("−", NebulaText.text("Отдалить", "Zoom out"), Gravity.LEFT, decrease);
        plus = step("+", NebulaText.text("Приблизить", "Zoom in"), Gravity.RIGHT, increase);
    }

    private static GradientDrawable pill(int color) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(24));
        return bg;
    }

    private TextView label(String name, int size) {
        TextView v = new TextView(getContext());
        v.setText(name);
        v.setGravity(Gravity.CENTER);
        v.setSingleLine();
        v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setTextColor(Color.WHITE);
        v.setTextSize(TypedValue.COMPLEX_UNIT_DIP, size);
        return v;
    }

    private TextView step(String name, String description, int gravity, Runnable action) {
        TextView v = label(name, 22);
        v.setContentDescription(description);
        v.setBackground(pill(0xba19232c));
        v.setOnClickListener(button -> { NebulaHaptics.tick(button); action.run(); });
        LayoutParams lp = new LayoutParams(dp(40), dp(40), Gravity.BOTTOM | gravity);
        lp.setMargins(dp(6), 0, dp(6), dp(4));
        addView(v, lp);
        return v;
    }

    private void addLens(String id, String name, String description) {
        TextView v = label(name, 13);
        v.setContentDescription(description);
        v.setPadding(dp(10), 0, dp(10), 0);
        v.setMinWidth(dp(44));
        v.setOnClickListener(button -> {
            if (button.isSelected()) return;
            NebulaHaptics.tick(button);
            select.accept(id);
        });
        row.addView(v, new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, dp(36)));
    }

    public void update(List<NebulaRoundLens> lenses, String id, boolean enabled, boolean zoom) {
        if (lenses == null || lenses.isEmpty()) {
            setVisibility(GONE);
            return;
        }
        if (items != lenses) {
            items = lenses;
            row.removeAllViews();
            addLens(null, "AUTO", NebulaText.text("Автовыбор объектива", "Automatic lens"));
            for (NebulaRoundLens lens : lenses) {
                String description = "UW".equals(lens.label) ? NebulaText.text("Сверхширокоугольный", "Ultrawide")
                        : "W".equals(lens.label) ? NebulaText.text("Основной", "Wide")
                        : NebulaText.text("Телеобъектив ", "Telephoto ") + lens.label.substring(2);
                addLens(lens.id, lens.label, description);
            }
        }
        for (int i = 0; i < row.getChildCount(); i++) {
            TextView v = (TextView) row.getChildAt(i);
            boolean selected = i == 0 ? id == null : items.get(i - 1).id.equals(id);
            v.setEnabled(enabled);
            if (selected == v.isSelected()) continue;
            v.setSelected(selected);
            v.setBackground(selected ? pill(Color.WHITE) : null);
            v.setTextColor(selected ? 0xff10151b : Color.WHITE);
            if (selected && isShown()) {
                v.setScaleX(.9f);
                v.setScaleY(.9f);
                v.animate().scaleX(1).scaleY(1).setDuration(160).start();
            }
        }
        minus.setEnabled(enabled);
        plus.setEnabled(enabled);
        minus.setVisibility(zoom ? VISIBLE : GONE);
        plus.setVisibility(zoom ? VISIBLE : GONE);
        setVisibility(VISIBLE);
    }
}
