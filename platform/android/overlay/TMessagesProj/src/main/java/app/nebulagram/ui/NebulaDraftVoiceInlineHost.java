package app.nebulagram.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewTreeObserver;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.Locale;
import java.util.function.IntConsumer;
import java.util.function.Supplier;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.ChatActivityEnterView;

/**
 * Поле распознавания над записью в стиле стеклянной карточки со свечением контура
 * и верхним рядом пилюль: (⚙) (🌐 Язык ⌃) (💬 Отправить).
 * Голосовoe удаляется только после явного подтверждения/успешного применения текста.
 */
public final class NebulaDraftVoiceInlineHost implements NebulaDraftVoiceTranscription.FieldHost {
    private final View anchor;
    private final FrameLayout parent;
    private final Supplier<Integer> controlsTop;
    private final Runnable closed;
    private final int[] parentPosition = new int[2], anchorPosition = new int[2];
    private FrameLayout panel;
    private NebulaVoiceReveal.Pill pill;
    private View sendPill;
    private TextView languageText;
    private ViewTreeObserver.OnPreDrawListener listener;
    private int availableHeight;
    private Runnable dismiss, settingsAction, languageAction, sendAction;
    private String languageLabel;
    private IntConsumer viewport;

    public int availableHeight() { return availableHeight; }
    public void onHeightChanged(IntConsumer viewport) { this.viewport = viewport; }

    public NebulaDraftVoiceInlineHost(View anchor, FrameLayout parent, Supplier<Integer> controlsTop, Runnable closed) {
        this.anchor = anchor;
        this.parent = parent;
        this.controlsTop = controlsTop;
        this.closed = closed;
    }

    public void onDismiss(Runnable dismiss) { this.dismiss = dismiss; }
    public void onSettings(Runnable action) { this.settingsAction = action; }
    public void onLanguage(Runnable action) { this.languageAction = action; }
    public void onSend(Runnable action) { this.sendAction = action; }

    public void setLanguageLabel(String label) {
        this.languageLabel = label;
        if (languageText != null && !TextUtils.isEmpty(label)) {
            languageText.setText(label);
        }
    }

    private String resolveLanguageLabel() {
        if (!TextUtils.isEmpty(languageLabel)) return languageLabel;
        String tag = NebulaAudioPreferences.localLocale();
        if (!TextUtils.isEmpty(tag)) {
            Locale loc = Locale.forLanguageTag(tag);
            String name = loc.getDisplayLanguage(Locale.getDefault());
            if (!TextUtils.isEmpty(name)) {
                return Character.toUpperCase(name.charAt(0)) + name.substring(1);
            }
        }
        return NebulaText.text("Русский", "English");
    }

    private static GradientDrawable pillBackground(boolean dark, int accent) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setCornerRadius(AndroidUtilities.dp(19));
        int fill = dark ? NebulaVoiceReveal.blend(0xFF1A1522, accent | 0xFF000000, 0.12f)
                : NebulaVoiceReveal.blend(0xFFF3F1F8, accent | 0xFF000000, 0.06f);
        d.setColor((fill & 0x00FFFFFF) | ((dark ? 0xD0 : 0xEC) << 24));
        int stroke = dark ? 0x2EFFFFFF : 0x1F000000;
        d.setStroke(Math.max(1, AndroidUtilities.dp(0.8f)), stroke);
        return d;
    }

    private View buildActionRow(Context context, boolean dark, int accent) {
        int fg = dark ? 0xFFF5F2FA : 0xFF1B1922;
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setClipChildren(false);
        row.setClipToPadding(false);
        int pillH = AndroidUtilities.dp(38);

        // (⚙) Settings circle button
        FrameLayout gearBtn = new FrameLayout(context);
        gearBtn.setBackground(pillBackground(dark, accent));
        gearBtn.setContentDescription(NebulaText.text("Настройки распознавания", "Speech settings"));
        gearBtn.setOnClickListener(v -> { if (settingsAction != null) settingsAction.run(); });
        GlyphView gearIcon = new GlyphView(context, GlyphView.GEAR, fg);
        FrameLayout.LayoutParams gearLp = new FrameLayout.LayoutParams(AndroidUtilities.dp(18), AndroidUtilities.dp(18), Gravity.CENTER);
        gearBtn.addView(gearIcon, gearLp);
        row.addView(gearBtn, new LinearLayout.LayoutParams(pillH, pillH));

        // (🌐 Russian ⌃) Language pill
        LinearLayout langBtn = new LinearLayout(context);
        langBtn.setOrientation(LinearLayout.HORIZONTAL);
        langBtn.setGravity(Gravity.CENTER_VERTICAL);
        langBtn.setBackground(pillBackground(dark, accent));
        langBtn.setPadding(AndroidUtilities.dp(11), 0, AndroidUtilities.dp(11), 0);
        langBtn.setContentDescription(NebulaText.text("Язык распознавания", "Recognition language"));
        langBtn.setOnClickListener(v -> {
            if (languageAction != null) languageAction.run();
            else if (settingsAction != null) settingsAction.run();
        });
        langBtn.addView(new GlyphView(context, GlyphView.GLOBE, fg),
                new LinearLayout.LayoutParams(AndroidUtilities.dp(17), AndroidUtilities.dp(17)));
        languageText = new TextView(context);
        languageText.setText(resolveLanguageLabel());
        languageText.setTextColor(fg);
        languageText.setTextSize(14);
        languageText.setTypeface(AndroidUtilities.bold());
        languageText.setSingleLine(true);
        languageText.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams langTextLp = new LinearLayout.LayoutParams(-2, -2);
        langTextLp.leftMargin = AndroidUtilities.dp(7);
        langTextLp.rightMargin = AndroidUtilities.dp(6);
        langBtn.addView(languageText, langTextLp);
        langBtn.addView(new GlyphView(context, GlyphView.CHEVRON_UP, fg),
                new LinearLayout.LayoutParams(AndroidUtilities.dp(11), AndroidUtilities.dp(11)));
        LinearLayout.LayoutParams langLp = new LinearLayout.LayoutParams(-2, pillH);
        langLp.leftMargin = AndroidUtilities.dp(8);
        row.addView(langBtn, langLp);

        // (💬 Send) Send-as-text pill
        LinearLayout sendBtn = new LinearLayout(context);
        sendBtn.setOrientation(LinearLayout.HORIZONTAL);
        sendBtn.setGravity(Gravity.CENTER_VERTICAL);
        sendBtn.setBackground(pillBackground(dark, accent));
        sendBtn.setPadding(AndroidUtilities.dp(12), 0, AndroidUtilities.dp(13), 0);
        sendBtn.setContentDescription(NebulaText.text("Отправить текстом", "Send as text"));
        sendBtn.setOnClickListener(v -> { if (sendAction != null) sendAction.run(); });
        sendBtn.addView(new GlyphView(context, GlyphView.CHAT, fg),
                new LinearLayout.LayoutParams(AndroidUtilities.dp(17), AndroidUtilities.dp(17)));
        TextView sendLabel = new TextView(context);
        sendLabel.setText(NebulaText.text("Отправить", "Send"));
        sendLabel.setTextColor(fg);
        sendLabel.setTextSize(14);
        sendLabel.setTypeface(AndroidUtilities.bold());
        sendLabel.setSingleLine(true);
        LinearLayout.LayoutParams sendTextLp = new LinearLayout.LayoutParams(-2, -2);
        sendTextLp.leftMargin = AndroidUtilities.dp(7);
        sendBtn.addView(sendLabel, sendTextLp);
        sendBtn.setAlpha(0.55f);
        sendPill = sendBtn;
        LinearLayout.LayoutParams sendLp = new LinearLayout.LayoutParams(-2, pillH);
        sendLp.leftMargin = AndroidUtilities.dp(8);
        row.addView(sendBtn, sendLp);

        return row;
    }

    @Override public void show(View content) {
        if (panel != null) hide();
        Context context = anchor.getContext();
        NebulaTheme theme = NebulaTheme.of(context);
        int accent = Theme.getColor(Theme.key_chat_messagePanelSend);
        boolean dark = theme.isDark();
        boolean pillMode = content == null;

        panel = new FrameLayout(context) {
            @Override protected void onMeasure(int width, int height) {
                int max = availableHeight > 0 ? availableHeight : AndroidUtilities.dp(340);
                super.onMeasure(width, MeasureSpec.makeMeasureSpec(max, MeasureSpec.AT_MOST));
            }
            @Override public boolean dispatchKeyEvent(KeyEvent event) {
                if (event.getKeyCode() == KeyEvent.KEYCODE_BACK && event.getAction() == KeyEvent.ACTION_UP && dismiss != null) {
                    dismiss.run();
                    return true;
                }
                return super.dispatchKeyEvent(event);
            }
        };
        panel.setFocusableInTouchMode(true);

        if (pillMode) {
            panel.setClipChildren(false);
            panel.setClipToPadding(false);
            LinearLayout stack = new LinearLayout(context);
            stack.setOrientation(LinearLayout.VERTICAL);
            stack.setClipChildren(false);
            stack.setClipToPadding(false);

            View actionRow = buildActionRow(context, dark, accent);
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(-2, -2);
            rowLp.leftMargin = AndroidUtilities.dp(8);
            rowLp.bottomMargin = AndroidUtilities.dp(2);
            stack.addView(actionRow, rowLp);

            pill = new NebulaVoiceReveal.Pill(context, theme.onSurfaceVariant(), theme.onSurface(), accent, dark);
            // Тап по карточке распознавания отменяет его, голосовое остаётся.
            pill.setOnClickListener(v -> { if (dismiss != null) dismiss.run(); });
            stack.addView(pill, new LinearLayout.LayoutParams(-1, -2));
            panel.addView(stack, new FrameLayout.LayoutParams(-1, -2));
        } else {
            panel.setElevation(AndroidUtilities.dp(4));
            panel.setBackground(NebulaAiPanelUi.shape(theme.modalSurface(), 24));
            panel.setClipToOutline(true);
            panel.addView(content, new FrameLayout.LayoutParams(-1, -2));
        }

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        lp.leftMargin = lp.rightMargin = AndroidUtilities.dp(pillMode ? 4 : 12);
        parent.addView(panel, lp);

        listener = () -> {
            if (panel == null) return true;
            parent.getLocationOnScreen(parentPosition);
            anchor.getLocationOnScreen(anchorPosition);
            Integer control = controlsTop.get();
            int top = Math.min(anchorPosition[1], control == null ? anchorPosition[1] : control) - parentPosition[1];
            int height = Math.max(AndroidUtilities.dp(96), Math.min(AndroidUtilities.dp(340), top - AndroidUtilities.dp(64)));
            FrameLayout.LayoutParams layout = (FrameLayout.LayoutParams) panel.getLayoutParams();
            int bottom = Math.max(0, parent.getHeight() - top + AndroidUtilities.dp(pillMode ? 2 : 8));
            if (layout.bottomMargin != bottom || availableHeight != height) {
                availableHeight = height;
                layout.bottomMargin = bottom;
                panel.setLayoutParams(layout);
                if (viewport != null) viewport.accept(height);
            }
            return true;
        };
        parent.getViewTreeObserver().addOnPreDrawListener(listener);
        listener.onPreDraw();
        if (!pillMode) panel.requestFocus();
        if (!NebulaGlass.reduced()) {
            panel.setAlpha(0);
            panel.setTranslationY(AndroidUtilities.dp(10));
            panel.animate().alpha(1).translationY(0).setDuration(200).start();
        }
    }

    @Override public void progress(CharSequence text) {
        if (pill != null) pill.setText(text);
        if (sendPill != null) {
            boolean hasText = text != null && text.toString().trim().length() > 0;
            sendPill.setAlpha(hasText ? 1f : 0.55f);
        }
    }

    @Override public void failed(String message) {
        if (message == null || message.isEmpty()) return;
        try { BulletinFactory.of(parent, null).createErrorBulletin(message).show(); } catch (Throwable ignore) {}
    }

    @Override public void applied(String text) {
        EditText field = anchor instanceof ChatActivityEnterView ? ((ChatActivityEnterView) anchor).getEditField() : null;
        if (field == null) return;
        int accent = Theme.getColor(Theme.key_chat_messagePanelSend);
        // Поле только что получило текст и фокус; проявляем после раскладки.
        field.post(() -> NebulaVoiceReveal.play(field, text, accent));
    }

    @Override public void hide() {
        if (listener != null && parent.getViewTreeObserver().isAlive()) {
            parent.getViewTreeObserver().removeOnPreDrawListener(listener);
        }
        listener = null;
        viewport = null;
        pill = null;
        sendPill = null;
        languageText = null;
        if (panel != null) {
            View focused = panel.findFocus();
            if (focused != null) AndroidUtilities.hideKeyboard(focused);
            panel.animate().cancel();
            parent.removeView(panel);
            panel = null;
        }
        closed.run();
    }

    /** Crisp vector icons drawn directly so the top pill row matches the reference without extra drawables. */
    private static final class GlyphView extends View {
        static final int GEAR = 0, GLOBE = 1, CHEVRON_UP = 2, CHAT = 3;
        private final int kind;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final RectF oval = new RectF();

        GlyphView(Context context, int kind, int color) {
            super(context);
            this.kind = kind;
            paint.setColor(color);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
        }

        @Override protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight();
            float cx = w * 0.5f, cy = h * 0.5f;
            float r = Math.min(w, h) * 0.42f;
            paint.setStrokeWidth(Math.max(1.5f, Math.min(w, h) * 0.105f));

            if (kind == GEAR) {
                canvas.drawCircle(cx, cy, r * 0.42f, paint);
                canvas.drawCircle(cx, cy, r * 0.80f, paint);
                for (int i = 0; i < 8; i++) {
                    double a = i * Math.PI / 4.0;
                    float x1 = cx + (float) Math.cos(a) * r * 0.82f;
                    float y1 = cy + (float) Math.sin(a) * r * 0.82f;
                    float x2 = cx + (float) Math.cos(a) * r * 1.08f;
                    float y2 = cy + (float) Math.sin(a) * r * 1.08f;
                    canvas.drawLine(x1, y1, x2, y2, paint);
                }
            } else if (kind == GLOBE) {
                canvas.drawCircle(cx, cy, r, paint);
                oval.set(cx - r * 0.46f, cy - r, cx + r * 0.46f, cy + r);
                canvas.drawOval(oval, paint);
                canvas.drawLine(cx - r, cy, cx + r, cy, paint);
            } else if (kind == CHEVRON_UP) {
                path.reset();
                path.moveTo(cx - r * 0.85f, cy + r * 0.35f);
                path.lineTo(cx, cy - r * 0.45f);
                path.lineTo(cx + r * 0.85f, cy + r * 0.35f);
                canvas.drawPath(path, paint);
            } else if (kind == CHAT) {
                oval.set(cx - r, cy - r * 0.85f, cx + r, cy + r * 0.72f);
                path.reset();
                path.addRoundRect(oval, r * 0.45f, r * 0.45f, Path.Direction.CW);
                canvas.drawPath(path, paint);
                // Tail notch & two short text lines inside bubble
                canvas.drawLine(cx - r * 0.42f, cy - r * 0.22f, cx + r * 0.42f, cy - r * 0.22f, paint);
                canvas.drawLine(cx - r * 0.42f, cy + r * 0.16f, cx + r * 0.18f, cy + r * 0.16f, paint);
            }
        }
    }
}
