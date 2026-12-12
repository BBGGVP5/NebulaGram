package app.nebulagram.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.Utilities;

import static org.telegram.messenger.AndroidUtilities.dp;

final class NebulaProgressPicker extends LinearLayout {
    private final NebulaShapeProgress.Style[] styles = NebulaShapeProgress.Style.values();
    private final NebulaRow[] rows = new NebulaRow[styles.length];
    private final Preview preview;
    private NebulaShapeProgress.Style selected = NebulaShapeProgress.selected();

    static void show(Context context, Utilities.Callback<NebulaShapeProgress.Style> onApplied) {
        NebulaProgressPicker picker = new NebulaProgressPicker(context);
        new NebulaDialog.Builder(context)
                .setTitle(NebulaText.text("Анимация загрузки", "Loading animation"))
                .setView(picker)
                .setNegativeButton(NebulaText.text("Отмена", "Cancel"), null)
                .setPositiveButton(NebulaText.text("Применить", "Apply"), (dialog, which) -> {
                    NebulaShapeProgress.select(picker.selected);
                    onApplied.run(picker.selected);
                }).show();
    }

    private NebulaProgressPicker(Context context) {
        super(context);
        setOrientation(VERTICAL);
        NebulaTheme theme = NebulaTheme.of(context);
        LinearLayout stage = new LinearLayout(context);
        stage.setGravity(Gravity.CENTER_VERTICAL);
        stage.setPaddingRelative(dp(8), dp(8), dp(14), dp(8));
        GradientDrawable surface = new GradientDrawable();
        surface.setCornerRadius(dp(18));
        surface.setColor(theme.surfaceContainer());
        stage.setBackground(surface);
        LayoutParams stageParams = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        stageParams.bottomMargin = dp(8);
        addView(stage, stageParams);

        preview = new Preview(context, theme.primary());
        stage.addView(preview, new LayoutParams(dp(62), dp(60)));
        LinearLayout captions = new LinearLayout(context);
        captions.setOrientation(VERTICAL);
        captions.addView(label(context, NebulaText.text("Предпросмотр", "Preview"), 12, theme.onSurfaceVariant()));
        captions.addView(label(context, NebulaText.text("Загрузка медиа", "Media download"), 16, theme.onSurface()));
        stage.addView(captions, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        for (int i = 0; i < styles.length; i++) {
            NebulaShapeProgress.Style style = styles[i];
            rows[i] = new NebulaRow(context).title(style.label()).radio(style == selected)
                    .withClick(v -> select(style));
            addView(rows[i], new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        }
    }

    private void select(NebulaShapeProgress.Style style) {
        selected = style;
        preview.override = style;
        preview.restart();
        for (int i = 0; i < styles.length; i++) {
            rows[i].radio(styles[i] == style);
        }
    }

    private static TextView label(Context context, String text, int size, int color) {
        TextView view = new TextView(context);
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(color);
        return view;
    }

    static void addControls(LinearLayout content) {
        Context context = content.getContext();
        NebulaCard card = new NebulaCard(context);
        NebulaTheme theme = NebulaTheme.of(context);
        LinearLayout choices = new LinearLayout(context);
        choices.setPadding(dp(6), dp(6), dp(6), dp(6));
        card.add(choices);
        NebulaRow row = new NebulaRow(context).title(NebulaText.text("Индикатор", "Indicator"))
                .value(NebulaShapeProgress.selected().label()).trailing(NebulaRow.TRAIL_CHEVRON);
        LinearLayout tuning = new LinearLayout(context);
        tuning.setOrientation(VERTICAL);
        Runnable refresh = () -> {
            NebulaShapeProgress.Style current = NebulaShapeProgress.selected();
            row.value(current.label());
            for (int i = 0; i < choices.getChildCount(); i++) {
                View item = choices.getChildAt(i);
                boolean on = current.ordinal() == i;
                item.setSelected(on);
                item.setAlpha(on ? 1f : .65f);
                item.setBackground(on ? NebulaLens.control(NebulaTheme.of(context).primaryContainer(), 16) : null);
            }
            View preview = choices.getChildAt(current.ordinal());
            ((Preview) preview).restart();
            tuning.removeAllViews();
            if (current == NebulaShapeProgress.Style.TELEGRAM) return;
            slider(tuning, preview, NebulaText.text("Толщина", "Thickness"), "width", 1, 6, 3);
            slider(tuning, preview, NebulaText.text("Скорость, %", "Speed, %"), "speed", 25, 200, 100);
            android.content.SharedPreferences prefs = context.getSharedPreferences("nebulagram", 0);
            tuning.addView(new NebulaRow(context).title(NebulaText.text("Точка в центре", "Center dot"))
                    .trailing(NebulaRow.TRAIL_SWITCH).checked(prefs.getBoolean("progress_dot", false))
                    .withClick(v -> {
                        prefs.edit().putBoolean("progress_dot", ((NebulaRow) v).toggleChecked()).apply();
                        NebulaShapeProgress.resetTuning();
                        preview.invalidate();
                    }));
            if (current == NebulaShapeProgress.Style.WAVE) {
                slider(tuning, preview, NebulaText.text("Высота волны", "Wave height"), "depth", 0, 20, 7);
                slider(tuning, preview, NebulaText.text("Число волн", "Wave count"), "waves", 3, 12, 9);
            }
            if (current == NebulaShapeProgress.Style.SEGMENTS) {
                slider(tuning, preview, NebulaText.text("Зазор", "Gap"), "gap", 2, 22, 13);
            }
        };
        for (NebulaShapeProgress.Style style : NebulaShapeProgress.Style.values()) {
            Preview sample = new Preview(context, theme.primary());
            sample.override = style;
            sample.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
            sample.setContentDescription(style.label());
            sample.setOnClickListener(v -> {
                NebulaShapeProgress.select(style);
                NebulaHaptics.tick(v);
                refresh.run();
            });
            choices.addView(sample, new LayoutParams(0, dp(68), 1f));
        }
        row.withClick(v -> show(context, applied -> refresh.run()));
        card.add(row);
        card.add(tuning);
        refresh.run();
        NebulaFormUi.group(content, NebulaText.text("Загрузка", "Downloads"), card);
    }

    private static void slider(LinearLayout column, View preview, String title, String key, int min, int max, int fallback) {
        Context c = column.getContext();
        android.content.SharedPreferences prefs = c.getSharedPreferences("nebulagram", 0);
        String setting = "progress_" + key;
        int value = Math.max(min, Math.min(max, prefs.getInt(setting, fallback)));
        TextView caption = label(c, title + " · " + value, 14, NebulaTheme.of(c).onSurface());
        caption.setPadding(dp(16), dp(10), dp(16), 0);
        column.addView(caption);
        android.widget.SeekBar bar = new android.widget.SeekBar(c);
        bar.setContentDescription(title);
        bar.setMinHeight(dp(44));
        bar.setMax(max - min);
        bar.setProgress(value - min);
        bar.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(android.widget.SeekBar bar, int progress, boolean fromUser) {
                if (!fromUser) return;
                int next = min + progress;
                prefs.edit().putInt(setting, next).apply();
                caption.setText(title + " · " + next);
                NebulaShapeProgress.resetTuning();
                preview.invalidate();
            }
            @Override public void onStartTrackingTouch(android.widget.SeekBar bar) {}
            @Override public void onStopTrackingTouch(android.widget.SeekBar bar) {}
        });
        column.addView(bar);
    }

    static final class Preview extends View {
        NebulaShapeProgress.Style override;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF bounds = new RectF();
        private final android.graphics.Rect visible = new android.graphics.Rect();
        private long started = SystemClock.uptimeMillis();

        Preview(Context context, int color) {
            super(context);
            paint.setColor(color);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(3));
            paint.setStrokeCap(Paint.Cap.ROUND);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override protected void onMeasure(int width, int height) {
            setMeasuredDimension(resolveSize(dp(62), width), resolveSize(Math.max(dp(60), getSuggestedMinimumHeight()), height));
        }

        void restart() {
            started = SystemClock.uptimeMillis();
            invalidate();
        }

        @Override protected void onDraw(Canvas canvas) {
            float cx = getWidth() / 2f, cy = getHeight() / 2f;
            float radius = Math.min(dp(19), Math.min(cx, cy) - dp(2));
            if (radius <= 0f) return;
            bounds.set(cx - radius, cy - radius, cx + radius, cy + radius);
            boolean calm = NebulaShapeProgress.reducedMotion();
            NebulaShapeProgress.Style selected = override == null ? NebulaShapeProgress.selected() : override;
            NebulaShapeProgress.drawPreview(canvas, bounds, paint, selected,
                    SystemClock.uptimeMillis() - started, calm);
            if (!calm && isShown() && getWindowVisibility() == VISIBLE && getLocalVisibleRect(visible)) {
                postInvalidateOnAnimation();
            }
        }
    }
}
