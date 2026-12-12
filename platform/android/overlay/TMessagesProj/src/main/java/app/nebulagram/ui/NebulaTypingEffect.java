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
    private int count, particleStyle;
    private boolean sparks;
    private static boolean sensitive(EditText field) {
        if (field.getTransformationMethod() instanceof android.text.method.PasswordTransformationMethod) return true;
        int type = field.getInputType();
        int variation = type & android.text.InputType.TYPE_MASK_VARIATION;
        if ((type & android.text.InputType.TYPE_MASK_CLASS) == android.text.InputType.TYPE_CLASS_NUMBER) {
            return variation == android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD;
        }
        return variation == android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
                || variation == android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                || variation == android.text.InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD;
    }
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
        CursorLight cursor = new CursorLight(field);
        if (field.isAttachedToWindow()) cursor.attach();
        field.addOnAttachStateChangeListener(new android.view.View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(android.view.View v) { cursor.attach(); }
            @Override public void onViewDetachedFromWindow(android.view.View v) {
                cursor.detach();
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
                        && !sensitive(field) && !NebulaShapeProgress.reducedMotion()
                        && prefs().getBoolean("typing_fx", false) && prefs().getBoolean("typing_fade", true)) {
                    effect.glyph = String.valueOf(s.charAt(start));
                }
            }
            @Override public void afterTextChanged(android.text.Editable s) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (!field.hasFocus() || !field.isShown() || sensitive(field) || before + count > 12 || !prefs().getBoolean("typing_fx", false)
                        || NebulaShapeProgress.reducedMotion()) return;
                effect.insertedEnd = count == 1 && before == 0 ? start + count : -1;
                effect.deleting = before > count;
                if (before + count == 1 && prefs().getBoolean("typing_haptics", false)) {
                    field.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP);
                }
                field.removeCallbacks(effect.start);
                field.postOnAnimation(effect.start);
            }
        });
    }

    private final Runnable start = this::play;

    private void play() {
        Layout layout = field.getLayout();
        int caret = field.getSelectionEnd();
        if (layout == null || caret < 0 || caret > layout.getText().length() || caret > field.length()
                || !field.isShown() || !field.hasFocus() || sensitive(field) || NebulaShapeProgress.reducedMotion()) {
            reset();
            return;
        }
        animation.cancel();
        int line = layout.getLineForOffset(caret);
        x = field.getCompoundPaddingLeft() + layout.getPrimaryHorizontal(caret) - field.getScrollX();
        halfHeight = (layout.getLineBottom(line) - layout.getLineTop(line)) * .42f;
        cy = field.getTotalPaddingTop() + (layout.getLineTop(line) + layout.getLineBottom(line)) / 2f - field.getScrollY();
        SharedPreferences p = prefs();
        trail = p.getBoolean("typing_trail", true);
        dust = p.getBoolean("typing_dust", true);
        sparks = p.getBoolean("typing_sparks", false);
        particleStyle = p.getInt("typing_particle_style", 1);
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
        if (deleting ? dust : sparks) {
            float spread = deleting ? t : 1f - t;
            paint.setAlpha(Math.round((deleting ? 180 : 128) * (1 - t)));
            for (int i = 0; i < count; i++) {
                float dx = dpf2(3 + 12 * spread) * (float) Math.cos(i * 2.4);
                float dy = halfHeight * (float) Math.sin(i * 2.4) - dpf2(9 * spread);
                float size = dpf2(1.65f - t);
                if (particleStyle == 2) {
                    paint.setStrokeWidth(size);
                    canvas.drawLine(x + dx, cy + dy, x + dx * 1.24f, cy + dy * 1.18f, paint);
                } else if (particleStyle == 0) {
                    canvas.drawRoundRect(x + dx - size, cy + dy - size, x + dx + size, cy + dy + size, size * .25f, size * .25f, paint);
                } else canvas.drawCircle(x + dx, cy + dy, size, paint);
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

    /** A short, non-interactive highlight over the native caret or selection. No IME hooks or text copies. */
    private static final class CursorLight extends Drawable implements android.view.ViewTreeObserver.OnPreDrawListener {
        private final EditText field;
        private final Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Path selection = new android.graphics.Path();
        private final ValueAnimator animation = ValueAnimator.ofFloat(0, 1);
        private int lastA = -1, lastB = -1, style;
        private float lastX, lastY, dx, dy, half;
        private boolean range;
        CursorLight(EditText field) {
            this.field = field;
            animation.addUpdateListener(a -> invalidateSelf());
            animation.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(android.animation.Animator a) { field.getOverlay().remove(CursorLight.this); }
            });
        }
        void attach() { field.getViewTreeObserver().addOnPreDrawListener(this); }
        void detach() {
            if (field.getViewTreeObserver().isAlive()) field.getViewTreeObserver().removeOnPreDrawListener(this);
            animation.cancel();
            lastA = lastB = -1;
        }
        @Override public boolean onPreDraw() {
            int a = field.getSelectionStart(), b = field.getSelectionEnd();
            if (a == lastA && b == lastB) return true;
            float priorX = lastX, priorY = lastY;
            boolean prior = lastA == lastB && lastA >= 0;
            lastA = a; lastB = b;
            animation.cancel();
            Layout layout = field.getLayout();
            if (layout == null || a < 0 || b < 0 || Math.max(a, b) > layout.getText().length()
                    || !field.hasFocus() || sensitive(field) || !field.isShown()) return true;
            SharedPreferences p = prefs();
            if (!p.getBoolean("typing_fx", false) || NebulaShapeProgress.reducedMotion()) return true;
            range = a != b;
            int left = field.getCompoundPaddingLeft() - field.getScrollX();
            int top = field.getTotalPaddingTop() - field.getScrollY();
            int line = layout.getLineForOffset(b);
            lastX = left + layout.getPrimaryHorizontal(b);
            lastY = top + (layout.getLineTop(line) + layout.getLineBottom(line)) * .5f;
            half = (layout.getLineBottom(line) - layout.getLineTop(line)) * .42f;
            if (range) {
                if (!p.getBoolean("typing_selection", false) || Math.abs(a - b) > 1024) return true;
                selection.rewind();
                layout.getSelectionPath(Math.min(a, b), Math.max(a, b), selection);
                selection.offset(left, top);
            } else {
                if (!prior || !p.getBoolean("typing_cursor", false)) return true;
                dx = Math.max(-dpf2(42), Math.min(dpf2(42), priorX - lastX));
                dy = Math.max(-half, Math.min(half, priorY - lastY));
                if (Math.abs(dy) > .9f * half) dx = 0f;
            }
            style = p.getInt("typing_cursor_shape", 1);
            int color = p.getInt("typing_cursor_color", 1);
            brush.setColor(color == 0 ? field.getCurrentTextColor() : color == 2 ? field.getCurrentHintTextColor() :
                    NebulaTheme.of(field.getContext()).primary());
            setBounds(0, 0, field.getWidth(), field.getHeight());
            field.getOverlay().add(this);
            animation.setDuration(Math.max(80, Math.min(360, p.getInt("typing_cursor_duration", 190))));
            animation.start();
            return true;
        }
        @Override public void draw(Canvas canvas) {
            float t = (float) animation.getAnimatedValue();
            brush.setAlpha(Math.round((range ? 65 : 106) * (1f - t)));
            if (range) {
                canvas.drawPath(selection, brush);
                return;
            }
            float x = lastX + dx * (1 - t), y = lastY + dy * (1 - t);
            float r = dpf2(style == 0 ? 1f : style == 1 ? 2.2f : 4.5f);
            float h = style == 2 ? dpf2(1.2f) : half;
            if (style == 2) y += half;
            canvas.drawRoundRect(x - r, y - h, x + r, y + h, r, r, brush);
        }
        @Override public void setAlpha(int alpha) { brush.setAlpha(alpha); }
        @Override public void setColorFilter(ColorFilter filter) { brush.setColorFilter(filter); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    static void controls(LinearLayout column) {
        Context c = column.getContext();
        NebulaCard card = new NebulaCard(c);
        EditText preview = NebulaFormUi.cardField(c, text("Попробуйте набрать и стереть текст", "Try typing and deleting text"), 1, 200);
        attach(preview);
        card.add(preview);
        toggle(card, "typing_fx", text("Анимация набора", "Typing animation"), false);
        choice(card, "typing_duration", text("Скорость", "Speed"), new int[]{420, 260, 140},
                new String[]{text("Медленно", "Slow"), text("Обычно", "Normal"), text("Быстро", "Fast")});
        toggle(card, "typing_haptics", text("Виброотклик", "Haptics"), false);
        NebulaFormUi.group(column, text("Анимация текста", "Text animation"), card);
        card = new NebulaCard(c);
        toggle(card, "typing_glyph", text("Появление букв", "Letter animation"), true);
        toggle(card, "typing_soft", text("Мягкое свечение букв", "Soft letter glow"), true);
        toggle(card, "typing_drop", text("Въезд сверху", "Slide from above"), true);
        toggle(card, "typing_grow", text("Рост из точки", "Grow from a point"), false);
        toggle(card, "typing_rotate", text("Доворот", "Rotate into place"), false);
        toggle(card, "typing_sparks", text("Частицы при вводе", "Particles while typing"), false);
        NebulaFormUi.group(column, text("Появление", "Appearance"), card);
        card = new NebulaCard(c);
        toggle(card, "typing_fade", text("Плавное исчезновение", "Fade on deletion"), true);
        toggle(card, "typing_dust", text("Частицы при удалении", "Deletion particles"), true);
        choice(card, "typing_particle_style", text("Частицы", "Particles"), new int[]{0, 1, 2},
                new String[]{text("Крошки", "Chips"), text("Пыль", "Dust"), text("Искры", "Sparks")});
        choice(card, "typing_count", text("Количество частиц", "Particle count"), new int[]{4, 8, 14},
                new String[]{"4", "8", "14"});
        NebulaFormUi.group(column, text("Удаление и частицы", "Deletion and particles"), card);
        card = new NebulaCard(c);
        toggle(card, "typing_cursor", text("Плавный след курсора", "Smooth cursor trail"), false);
        choice(card, "typing_cursor_duration", text("Скорость следа", "Trail speed"), new int[]{300, 190, 110},
                new String[]{text("Медленно", "Slow"), text("Обычно", "Normal"), text("Быстро", "Fast")});
        choice(card, "typing_cursor_shape", text("Форма следа", "Trail shape"), new int[]{0, 1, 2},
                new String[]{text("Линия", "Line"), text("Капсула", "Capsule"), text("Черта снизу", "Underline")});
        choice(card, "typing_cursor_color", text("Цвет следа", "Trail color"), new int[]{0, 1, 2},
                new String[]{text("Текст", "Text"), text("Акцент темы", "Theme accent"), text("Приглушённый", "Muted")});
        toggle(card, "typing_trail", text("Свечение курсора", "Cursor glow"), true);
        toggle(card, "typing_selection", text("Жидкое выделение", "Liquid selection"), false);
        NebulaFormUi.group(column, text("Курсор", "Cursor"), card);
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
