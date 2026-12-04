package app.nebulagram.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.Build;
import android.os.SystemClock;
import android.text.Editable;
import android.text.Layout;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.style.CharacterStyle;
import android.text.style.ForegroundColorSpan;
import android.text.style.UpdateAppearance;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.EditText;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LiteMode;

import java.util.ArrayList;
import java.util.List;

/**
 * Голосовое → текст: стеклянное поле транскрибации с акцентным свечением контура,
 * плавным затуханием верхнего края, подсветкой последних распознанных слов и курсором;
 * готовый текст проявляется в поле ввода слово за словом.
 */
public final class NebulaVoiceReveal {
    private NebulaVoiceReveal() {}

    /** Слово i из n при общем прогрессе t: каждое проявляется за {@link #FADE} «слотов». */
    static final float FADE = 3f;

    static float wordProgress(float t, int index, int count) {
        float x = t * (count + FADE) - index;
        return x <= 0 ? 0 : x >= FADE ? 1 : x / FADE;
    }

    static long duration(int words) {
        return Math.max(600, Math.min(2200, 350 + 55L * words));
    }

    /** Границы слов: пары [начало, конец) по непробельным отрезкам. */
    static List<int[]> words(CharSequence text) {
        List<int[]> out = new ArrayList<>();
        int i = 0, n = text.length();
        while (i < n) {
            while (i < n && Character.isWhitespace(text.charAt(i))) i++;
            int start = i;
            while (i < n && !Character.isWhitespace(text.charAt(i))) i++;
            if (i > start) out.add(new int[]{start, i});
        }
        return out;
    }

    /** Проигрывает проявление, если в поле стоит ровно {@code expected}. */
    public static void play(EditText field, String expected, int accent) {
        if (field == null || expected == null || LiteMode.isPowerSaverApplied()) return;
        Editable text = field.getText();
        if (text == null || !TextUtils.equals(text.toString(), expected)) return;
        List<int[]> ranges = words(text);
        if (ranges.isEmpty()) return;
        final WordSpan[] spans = new WordSpan[ranges.size()];
        for (int i = 0; i < spans.length; i++) {
            spans[i] = new WordSpan(accent);
            text.setSpan(spans[i], ranges.get(i)[0], ranges.get(i)[1], Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        final ValueAnimator animator = ValueAnimator.ofFloat(0, 1);
        final TextWatcher[] watcher = new TextWatcher[1];
        final Runnable clear = () -> {
            Editable current = field.getText();
            if (current != null) for (WordSpan span : spans) current.removeSpan(span);
            if (watcher[0] != null) field.removeTextChangedListener(watcher[0]);
            watcher[0] = null;
            field.invalidate();
        };
        // Пользователь начал править — анимация не должна мешать набору.
        watcher[0] = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { animator.cancel(); }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {}
        };
        field.addTextChangedListener(watcher[0]);
        animator.setDuration(duration(spans.length));
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(a -> {
            float t = (float) a.getAnimatedValue();
            for (int i = 0; i < spans.length; i++) spans[i].progress = wordProgress(t, i, spans.length);
            field.invalidate();
        });
        animator.addListener(new AnimatorListenerAdapter() {
            private boolean done;
            private void finish() {
                if (done) return;
                done = true;
                clear.run();
            }
            @Override public void onAnimationEnd(Animator animation) { finish(); }
            @Override public void onAnimationCancel(Animator animation) { finish(); }
        });
        animator.start();
    }

    static final class WordSpan extends CharacterStyle implements UpdateAppearance {
        private static final BlurMaskFilter[] blurs = new BlurMaskFilter[8];
        final int accent;
        float progress;

        WordSpan(int accent) {
            this.accent = accent;
        }

        @Override
        public void updateDrawState(TextPaint paint) {
            float p = progress;
            if (p >= 1) return;
            int base = paint.getColor();
            float ease = p * p * (3 - 2 * p);
            int color = blend(accent, base, ease);
            int alpha = Math.round(Color.alpha(color) * Math.min(1f, p * 1.7f));
            paint.setColor((color & 0x00FFFFFF) | (alpha << 24));
            // Размытие текста аппаратным рендером поддерживается с Android 9.
            if (Build.VERSION.SDK_INT >= 28) {
                int level = Math.round((1 - ease) * (blurs.length - 1));
                if (level > 0) paint.setMaskFilter(blur(level));
            }
        }

        private static BlurMaskFilter blur(int level) {
            if (blurs[level] == null) {
                blurs[level] = new BlurMaskFilter(AndroidUtilities.dp(.75f * level), BlurMaskFilter.Blur.NORMAL);
            }
            return blurs[level];
        }
    }

    static int blend(int from, int to, float t) {
        float u = 1 - t;
        return Color.argb(
                Math.round(Color.alpha(from) * u + Color.alpha(to) * t),
                Math.round(Color.red(from) * u + Color.red(to) * t),
                Math.round(Color.green(from) * u + Color.green(to) * t),
                Math.round(Color.blue(from) * u + Color.blue(to) * t));
    }

    /**
     * Стеклянная карточка транскрибации над панелью записи:
     * свечение и градиентная обводка по краю, плавное затухание верхних строк,
     * белый основной текст + лавандово-акцентный хвост последних слов и курсор «|».
     */
    public static final class Pill extends View {
        private static final int MAX_VISIBLE_LINES = 6;
        private final TextPaint paint = new TextPaint(TextPaint.ANTI_ALIAS_FLAG);
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint caretPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fadePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF cardRect = new RectF();
        private final Matrix fadeMatrix = new Matrix();
        private final Matrix shimmerMatrix = new Matrix();
        private final String placeholder;
        private final int textColor;
        private final int accentColor;
        private final int trailingColor;
        private final boolean dark;
        private CharSequence text = "";
        private StaticLayout layout;
        private LinearGradient shimmerShader;
        private LinearGradient borderShader;
        private LinearGradient fadeShader;
        private int shimmerWidth;
        private int borderW, borderH;
        private final long start = SystemClock.uptimeMillis();

        public Pill(Context context, int base, int highlight) {
            this(context, base, highlight, 0xFFB87BFF, true);
        }

        public Pill(Context context, int base, int highlight, int accent, boolean dark) {
            super(context);
            this.dark = dark;
            this.accentColor = accent | 0xFF000000;
            this.textColor = dark ? 0xFFF5F2FA : highlight;
            this.trailingColor = dark ? blend(this.accentColor, 0xFFE6D6FF, 0.35f) : this.accentColor;
            this.placeholder = NebulaText.text("Распознаём речь…", "Transcribing…");
            paint.setTextSize(AndroidUtilities.dp(17));
            paint.setColor(textColor);

            int tintFill = dark ? blend(0xFF17131E, this.accentColor, 0.14f) : blend(0xFFF6F4FA, this.accentColor, 0.06f);
            fillPaint.setStyle(Paint.Style.FILL);
            fillPaint.setColor((tintFill & 0x00FFFFFF) | ((dark ? 0xCC : 0xEB) << 24));

            glowPaint.setStyle(Paint.Style.STROKE);
            glowPaint.setStrokeWidth(AndroidUtilities.dp(4));
            glowPaint.setColor((this.accentColor & 0x00FFFFFF) | ((dark ? 0x99 : 0x55) << 24));
            glowPaint.setMaskFilter(new BlurMaskFilter(AndroidUtilities.dp(10), BlurMaskFilter.Blur.NORMAL));

            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setStrokeWidth(AndroidUtilities.dp(1.25f));

            caretPaint.setStyle(Paint.Style.FILL);
            caretPaint.setColor(trailingColor);

            fadeShader = new LinearGradient(0, 0, 0, 1,
                    new int[]{0xE8000000, 0xB8000000, 0x60000000, 0x00000000},
                    new float[]{0f, 0.28f, 0.65f, 1f}, Shader.TileMode.CLAMP);
            fadePaint.setShader(fadeShader);
            fadePaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));

            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
            setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
            setContentDescription(placeholder);
        }

        public void setText(CharSequence value) {
            CharSequence next = value == null ? "" : value;
            if (TextUtils.equals(text, next)) return;
            text = next;
            setContentDescription(next.length() == 0 ? placeholder : next);
            layout = null;
            requestLayout();
            invalidate();
        }

        public CharSequence getText() {
            return text;
        }

        private int glowInset() {
            return AndroidUtilities.dp(8);
        }

        private int padH() {
            return AndroidUtilities.dp(16);
        }

        private int padV() {
            return AndroidUtilities.dp(14);
        }

        private CharSequence styledContent() {
            if (text.length() == 0) return placeholder;
            SpannableStringBuilder sb = new SpannableStringBuilder(text);
            List<int[]> ranges = words(sb);
            if (!ranges.isEmpty()) {
                int tailWords = ranges.size() <= 2 ? ranges.size() : 2;
                int tailStart = ranges.get(ranges.size() - tailWords)[0];
                int tailEnd = ranges.get(ranges.size() - 1)[1];
                sb.setSpan(new ForegroundColorSpan(trailingColor), tailStart, tailEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            return sb;
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            int width = MeasureSpec.getSize(widthSpec);
            int inset = glowInset();
            int inner = Math.max(1, width - inset * 2 - padH() * 2 - AndroidUtilities.dp(6));
            CharSequence shown = styledContent();
            layout = StaticLayout.Builder.obtain(shown, 0, shown.length(), paint, inner)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(0f, 1.18f)
                    .setIncludePad(false)
                    .build();
            int lineCount = layout.getLineCount();
            int visibleLines = Math.min(MAX_VISIBLE_LINES, lineCount);
            int first = Math.max(0, lineCount - visibleLines);
            int textHeight = layout.getLineBottom(lineCount - 1) - layout.getLineTop(first);
            int cardHeight = Math.max(AndroidUtilities.dp(56), textHeight + padV() * 2);
            setMeasuredDimension(width, resolveSize(cardHeight + inset * 2, heightSpec));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (layout == null) return;
            int w = getWidth();
            int h = getHeight();
            int inset = glowInset();
            float radius = AndroidUtilities.dp(22);
            cardRect.set(inset, inset, w - inset, h - inset);

            long elapsed = SystemClock.uptimeMillis() - start;
            float breath = 0.78f + 0.22f * (float) Math.sin(elapsed * 0.0032);

            // Outer accent glow
            glowPaint.setAlpha(Math.round((dark ? 155 : 85) * breath));
            canvas.drawRoundRect(cardRect, radius, radius, glowPaint);

            // Frosted dark/light tinted glass fill
            canvas.drawRoundRect(cardRect, radius, radius, fillPaint);

            // Luminous gradient border
            if (borderShader == null || borderW != w || borderH != h) {
                borderW = w;
                borderH = h;
                int hi = blend(accentColor, 0xFFFFFFFF, dark ? 0.45f : 0.25f);
                int lo = blend(accentColor, dark ? 0xFF3E2460 : 0xFFD0C4F0, 0.45f);
                borderShader = new LinearGradient(cardRect.left, cardRect.top, cardRect.right, cardRect.bottom,
                        new int[]{(hi & 0x00FFFFFF) | 0xCC000000, (lo & 0x00FFFFFF) | 0x88000000, (hi & 0x00FFFFFF) | 0xDD000000},
                        new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP);
                strokePaint.setShader(borderShader);
            }
            strokePaint.setAlpha(Math.round((dark ? 235 : 190) * breath));
            canvas.drawRoundRect(cardRect, radius, radius, strokePaint);

            // Text area with optional top fade when scrolling
            int lineCount = layout.getLineCount();
            boolean overflow = lineCount > MAX_VISIBLE_LINES;
            int first = Math.max(0, lineCount - MAX_VISIBLE_LINES);
            int textTop = layout.getLineTop(first);
            int visibleH = layout.getLineBottom(lineCount - 1) - textTop;
            float contentLeft = cardRect.left + padH();
            float contentTop = cardRect.top + padV();
            float contentRight = cardRect.right - padH();
            float contentBottom = cardRect.bottom - padV();

            int layer = overflow ? canvas.saveLayer(cardRect.left, cardRect.top, cardRect.right, cardRect.bottom, null) : canvas.save();
            canvas.clipRect(cardRect.left, cardRect.top + AndroidUtilities.dp(4), cardRect.right, cardRect.bottom - AndroidUtilities.dp(4));

            boolean empty = text.length() == 0;
            if (empty) {
                int band = Math.max(1, Math.round(cardRect.width() * 0.45f));
                if (shimmerShader == null || shimmerWidth != band) {
                    shimmerWidth = band;
                    int dim = (trailingColor & 0x00FFFFFF) | 0x88000000;
                    int bright = dark ? 0xFFFFFFFF : textColor;
                    shimmerShader = new LinearGradient(0, 0, band, 0,
                            new int[]{dim, bright, dim}, new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP);
                }
                float cycle = (elapsed % 1500L) / 1500f;
                shimmerMatrix.setTranslate(-band + (cardRect.width() + band) * cycle, 0);
                shimmerShader.setLocalMatrix(shimmerMatrix);
                paint.setShader(shimmerShader);
            } else {
                paint.setShader(null);
                paint.setColor(textColor);
            }

            float dy = overflow
                    ? contentBottom - visibleH - textTop
                    : contentTop + Math.max(0f, (contentBottom - contentTop - visibleH) * 0.5f) - textTop;
            canvas.save();
            canvas.translate(contentLeft, dy);
            layout.draw(canvas);

            // Vertical accent caret '|' after the last character while transcribing
            if (!empty) {
                int lastLine = lineCount - 1;
                float endX = layout.getLineRight(lastLine) + AndroidUtilities.dp(2.5f);
                float lineTop = layout.getLineTop(lastLine) + AndroidUtilities.dp(1.5f);
                float lineBot = layout.getLineBottom(lastLine) - AndroidUtilities.dp(2.5f);
                float pulse = 0.55f + 0.45f * (float) Math.sin(elapsed * 0.006);
                caretPaint.setAlpha(Math.round(255 * pulse));
                float caretW = AndroidUtilities.dp(2);
                canvas.drawRoundRect(endX, lineTop, endX + caretW, Math.max(lineTop + AndroidUtilities.dp(12), lineBot),
                        caretW * 0.5f, caretW * 0.5f, caretPaint);
            }
            canvas.restore();
            paint.setShader(null);

            if (overflow) {
                float fadeH = AndroidUtilities.dp(34);
                fadeMatrix.setScale(1f, fadeH);
                fadeMatrix.postTranslate(0f, cardRect.top);
                fadeShader.setLocalMatrix(fadeMatrix);
                canvas.drawRect(cardRect.left, cardRect.top, cardRect.right, cardRect.top + fadeH, fadePaint);
            }
            canvas.restoreToCount(layer);

            if (!LiteMode.isPowerSaverApplied()) postInvalidateOnAnimation();
        }
    }
}
