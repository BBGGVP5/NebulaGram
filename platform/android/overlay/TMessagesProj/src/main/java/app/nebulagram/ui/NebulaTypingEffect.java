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

/** Transient visual effects. Never replace text, selection, formatting or IME composing spans. */
public final class NebulaTypingEffect extends Drawable {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final EditText field;
    private final ValueAnimator animation = ValueAnimator.ofFloat(0, 1);
    private float x, cy, halfHeight;
    private boolean deleting, trail, dust;
    private int count;
    private static final class Mask extends android.text.style.CharacterStyle implements android.text.NoCopySpan {
        @Override public void updateDrawState(android.text.TextPaint paint) { paint.setAlpha(0); }
    }
    private final Mask mask = new Mask();
    private android.text.Editable masked;
    private final android.text.TextPaint letter = new android.text.TextPaint();
    private String glyph;
    private int insertedEnd;
    private boolean grow, rotate, drop, soften;
    private float left, baseline, width;
    private void reset() {
        if (masked != null) {
            masked.removeSpan(mask);
            masked = null;
        }
        glyph = null;
    }
    private static boolean plain(char ch) {
        return ch >= 'A' && ch <= 'Z' || ch >= 'a' && ch <= 'z'
                || ch >= '0' && ch <= '9' || ch >= 'А' && ch <= 'я' || ch == 'ё' || ch == 'Ё';
    }


    private NebulaTypingEffect(EditText field) {
        this.field = field;
        animation.addUpdateListener(a -> invalidateSelf());
        animation.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator animator) {
                reset();
                field.getOverlay().remove(NebulaTypingEffect.this);
            }
        });
    }

    public static void attach(EditText field) {
        NebulaTypingEffect effect = new NebulaTypingEffect(field);
        field.addOnAttachStateChangeListener(new android.view.View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(android.view.View v) {}
            @Override public void onViewDetachedFromWindow(android.view.View v) {
                field.removeCallbacks(effect.start);
                effect.animation.cancel();
                effect.reset();
            }
        });
        field.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                field.removeCallbacks(effect.start);
                if (effect.animation.isStarted()) effect.animation.cancel();
                effect.reset();
                if (count == 1 && after == 0 && plain(s.charAt(start)) && field.hasFocus()
                        && !(field.getTransformationMethod() instanceof android.text.method.PasswordTransformationMethod)
                        && prefs().getBoolean("typing_fx", false) && prefs().getBoolean("typing_fade", true)) {
                    effect.glyph = String.valueOf(s.charAt(start));
                }
            }
            @Override public void afterTextChanged(android.text.Editable s) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (!field.hasFocus() || !field.isShown() || before + count > 12 || !prefs().getBoolean("typing_fx", false)
                        || NebulaShapeProgress.reducedMotion()) return;
                effect.insertedEnd = count == 1 && before == 0 ? start + count : -1;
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
        count = Math.max(1, Math.min(20, p.getInt("typing_count", 8)));
        drop = p.getBoolean("typing_drop", true);
        rotate = p.getBoolean("typing_rotate", false);
        grow = p.getBoolean("typing_grow", false);
        soften = p.getBoolean("typing_soft", true);
        if (!deleting && caret == insertedEnd && caret > 0 && p.getBoolean("typing_glyph", true)
                && (field.getTransformationMethod() == null || field.getTransformationMethod() instanceof android.text.method.SingleLineTransformationMethod)
                && layout.getLineForOffset(caret - 1) == line
                && plain(field.getText().charAt(caret - 1)) && !layout.isRtlCharAt(caret - 1)
                && field.getText().getSpans(caret - 1, caret, android.text.style.CharacterStyle.class).length == 0) {
            float advance = layout.getPrimaryHorizontal(caret) - layout.getPrimaryHorizontal(caret - 1);
            if (advance > 0 && advance < field.getTextSize() * 1.6f) {
                masked = field.getText();
                glyph = String.valueOf(masked.charAt(caret - 1));
                masked.setSpan(mask, caret - 1, caret, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                left = x - advance;
            }
        }
        if (glyph != null) {
            letter.set(field.getPaint());
            letter.setColor(field.getCurrentTextColor());
            if (deleting) left = x;
            width = letter.measureText(glyph);
            baseline = field.getTotalPaddingTop() + layout.getLineBaseline(line) - field.getScrollY();
        }
        paint.setColor(NebulaTheme.of(field.getContext()).primary());
        setBounds(0, 0, field.getWidth(), field.getHeight());
        field.getOverlay().add(this);
        animation.setDuration(Math.max(80, Math.min(600, p.getInt("typing_duration", 260))));
        animation.start();
    }

    @Override public void draw(Canvas canvas) {
        float t = (float) animation.getAnimatedValue();
        if (glyph != null) {
            float fade = deleting ? 1f - t : t;
            int save = canvas.save();
            float pivot = left + width * .5f;
            canvas.translate(0, -halfHeight * (deleting ? .6f * t : drop ? .84f * (1f - t) : 0f));
            if (rotate) canvas.rotate((1f - fade) * -19, pivot, cy);
            if (grow) canvas.scale(.4f + .6f * fade, .4f + .6f * fade, pivot, cy);
            letter.setAlpha(Math.round(255 * fade));
            if (soften && fade < .95f) letter.setShadowLayer(dpf2(3.5f * (1 - fade)), 0, 0, field.getCurrentTextColor());
            else letter.clearShadowLayer();
            canvas.drawText(glyph, left, baseline, letter);
            canvas.restoreToCount(save);
        }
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
        toggle(card, "typing_glyph", text("Появление букв", "Letter animation"), true);
        toggle(card, "typing_soft", text("Мягкое свечение букв", "Soft letter glow"), true);
        toggle(card, "typing_drop", text("Въезд сверху", "Slide from above"), true);
        toggle(card, "typing_grow", text("Рост из точки", "Grow from a point"), false);
        toggle(card, "typing_rotate", text("Доворот", "Rotate into place"), false);
        toggle(card, "typing_fade", text("Плавное исчезновение", "Fade on deletion"), true);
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
