package app.nebulagram.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import org.telegram.messenger.ApplicationLoader;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.text.Layout;
import android.widget.EditText;
import android.widget.LinearLayout;

import static app.nebulagram.ui.NebulaText.text;
import static org.telegram.messenger.AndroidUtilities.dpf2;

/** Short-lived cursor and deletion effects, independent of the editable spans and IME. */
public final class NebulaTypingEffect extends Drawable {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final EditText field;
    private final ValueAnimator animation = ValueAnimator.ofFloat(0, 1);
    private float x, cy, halfHeight;
    private boolean deleting, trail, dust;
    private int count;

    private NebulaTypingEffect(EditText field) {
        this.field = field;
        animation.addUpdateListener(a -> invalidateSelf());
        animation.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator animator) {
                field.getOverlay().remove(NebulaTypingEffect.this);
            }
        });
    }

    public static void attach(EditText field) {
        field.addTextChangedListener(new android.text.TextWatcher() {
            private NebulaTypingEffect effect;
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void afterTextChanged(android.text.Editable s) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (!field.hasFocus() || !field.isShown() || before + count > 12 || !prefs().getBoolean("typing_fx", false)
                        || NebulaShapeProgress.reducedMotion()) return;
                if (effect == null) effect = new NebulaTypingEffect(field);
                effect.deleting = before > count;
                field.removeCallbacks(effect.start);
                field.postOnAnimation(effect.start);
            }
        });
    }

    private final Runnable start = this::play;

    private void play() {
        Layout layout = field.getLayout();
        int caret = field.getSelectionEnd();
        if (layout == null || caret < 0 || caret > layout.getText().length() || !field.isShown()) return;
        animation.cancel();
        int line = layout.getLineForOffset(caret);
        x = field.getCompoundPaddingLeft() + layout.getPrimaryHorizontal(caret) - field.getScrollX();
        halfHeight = (layout.getLineBottom(line) - layout.getLineTop(line)) * .42f;
        cy = field.getTotalPaddingTop() + (layout.getLineTop(line) + layout.getLineBottom(line)) / 2f - field.getScrollY();
        SharedPreferences p = prefs();
        trail = p.getBoolean("typing_trail", true);
        dust = p.getBoolean("typing_dust", true);
        count = p.getInt("typing_count", 8);
        paint.setColor(NebulaTheme.of(field.getContext()).primary());
        setBounds(0, 0, field.getWidth(), field.getHeight());
        field.getOverlay().add(this);
        animation.setDuration(p.getInt("typing_duration", 260));
        animation.start();
    }

    @Override public void draw(Canvas canvas) {
        float t = (float) animation.getAnimatedValue();
        if (deleting && dust) {
            paint.setAlpha(Math.round(180 * (1 - t)));
            for (int i = 0; i < count; i++) {
                float dx = dpf2(3 + 12 * t) * (float) Math.cos(i * 2.4);
                float dy = halfHeight * (float) Math.sin(i * 2.4) - dpf2(9 * t);
                canvas.drawCircle(x + dx, cy + dy, dpf2(1.7f - t), paint);
            }
        } else if (trail) {
            float radius = dpf2(1 + 3 * (1 - t));
            paint.setAlpha(Math.round(145 * (1 - t)));
            canvas.drawRoundRect(x - radius, cy - halfHeight, x + radius, cy + halfHeight, radius, radius, paint);
        }
    }

    @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
    @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }

    private static SharedPreferences prefs() { return ApplicationLoader.applicationContext.getSharedPreferences("nebulagram", 0); }

    static void controls(LinearLayout column) {
        Context c = column.getContext();
        NebulaCard card = new NebulaCard(c);
        EditText preview = NebulaFormUi.cardField(c, text("Попробуйте набрать и стереть текст", "Try typing and deleting text"), 1, 200);
        attach(preview);
        card.add(preview);
        toggle(card, "typing_fx", text("Анимация набора", "Typing animation"), false);
        toggle(card, "typing_trail", text("Свечение курсора", "Cursor glow"), true);
        toggle(card, "typing_dust", text("Частицы при удалении", "Deletion particles"), true);
        choice(card, "typing_duration", text("Скорость", "Speed"), new int[]{420, 260, 140},
                new String[]{text("Медленно", "Slow"), text("Обычно", "Normal"), text("Быстро", "Fast")});
        choice(card, "typing_count", text("Количество частиц", "Particle count"), new int[]{4, 8, 14},
                new String[]{"4", "8", "14"});
        NebulaFormUi.group(column, text("Анимация текста", "Text animation"), card);
    }

    private static void toggle(NebulaCard card, String key, String title, boolean fallback) {
        card.add(new NebulaRow(card.getContext()).title(title).trailing(NebulaRow.TRAIL_SWITCH)
                .checked(prefs().getBoolean(key, fallback))
                .withClick(v -> prefs().edit().putBoolean(key, ((NebulaRow) v).toggleChecked()).apply()));
    }

    private static void choice(NebulaCard card, String key, String title, int[] values, String[] labels) {
        Context c = card.getContext();
        int current = prefs().getInt(key, values[1]);
        NebulaRow row = new NebulaRow(c).title(title).trailing(NebulaRow.TRAIL_CHEVRON);
        for (int i = 0; i < values.length; i++) if (current == values[i]) row.value(labels[i]);
        row.withClick(v -> new NebulaDialog.Builder(c).setTitle(title).setItems(labels, (dialog, index) -> {
            prefs().edit().putInt(key, values[index]).apply();
            row.value(labels[index]);
        }).show());
        card.add(row);
    }
}
