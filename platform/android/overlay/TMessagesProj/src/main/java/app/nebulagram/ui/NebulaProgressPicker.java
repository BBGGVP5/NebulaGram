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

    private final class Preview extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF bounds = new RectF();
        private long started = SystemClock.uptimeMillis();

        Preview(Context context, int color) {
            super(context);
            paint.setColor(color);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(3));
            paint.setStrokeCap(Paint.Cap.ROUND);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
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
            NebulaShapeProgress.drawPreview(canvas, bounds, paint, selected,
                    SystemClock.uptimeMillis() - started, calm);
            if (!calm && isShown() && getWindowVisibility() == VISIBLE) {
                postInvalidateOnAnimation();
            }
        }
    }
}
