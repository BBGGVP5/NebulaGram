package app.nebulagram.ui;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.graphics.ColorUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.Components.voip.AcceptDeclineView;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;

/**
 * Calls appearance settings screen with live interactive preview of incoming,
 * active and video calls in both Material 3 Expressive and upgraded Liquid Glass.
 */
public final class NebulaCallSettingsFragment extends BaseFragment {
    private LinearLayout content;
    private CallPreviewStage previewStage;
    private NebulaRow sliderOption;
    private NebulaRow buttonsOption;

    @Override
    public View createView(Context context) {
        NebulaFormUi.bar(this, actionBar, context, NebulaText.text("Звонки", "Calls"));
        content = NebulaFormUi.column(context);
        ScrollView scroll = NebulaFormUi.scroll(context, content);
        fragmentView = NebulaSettingsLayout.wrap(context, actionBar, scroll);
        build(context);
        return fragmentView;
    }

    private void build(Context context) {
        content.removeAllViews();

        previewStage = new CallPreviewStage(context, false);
        LinearLayout.LayoutParams previewLp = new LinearLayout.LayoutParams(-1, dp(312));
        previewLp.bottomMargin = dp(12);
        content.addView(previewStage, previewLp);

        // Segmented answer mode selector.
        NebulaCard answerCard = new NebulaCard(context);
        sliderOption = new NebulaRow(context)
                .icon(R.drawable.msg_calls)
                .title(NebulaText.text("Слайдер «Ответить >>>»", "Answer slider >>>"))
                .subtitle(NebulaText.text("Защита от случайного нажатия", "Protects against accidental taps"), false)
                .radio(NebulaCallStyle.useSlider());
        buttonsOption = new NebulaRow(context)
                .icon(R.drawable.msg_calls)
                .title(NebulaText.text("Кнопки", "Buttons"))
                .subtitle(NebulaText.text("Классическое принятие и отклонение", "Classic accept and decline buttons"), false)
                .radio(!NebulaCallStyle.useSlider());
        sliderOption.withClick(v -> selectAnswerMode(NebulaCallStyle.ANSWER_SLIDER));
        buttonsOption.withClick(v -> selectAnswerMode(NebulaCallStyle.ANSWER_BUTTONS));
        answerCard.add(sliderOption);
        answerCard.add(buttonsOption);
        NebulaFormUi.group(content, NebulaText.text("Ответ на звонок", "Answer style"), answerCard);

        NebulaCard options = new NebulaCard(context);
        options.add(NebulaExtras.toggle(context, R.drawable.msg_openprofile,
                NebulaText.text("Анимированный аватар", "Animated avatar"),
                NebulaText.text("12-гранное печенье в Material и световое кольцо в стекле",
                        "12-sided cookie in Material and glowing ring in Liquid Glass"),
                NebulaCallStyle.animatedAvatar(), enabled -> {
                    NebulaCallStyle.setAnimatedAvatar(enabled);
                    if (previewStage != null) previewStage.refreshStyle();
                }));
        options.add(NebulaExtras.toggle(context, R.drawable.msg_customize,
                NebulaText.text("Морфинг кнопок", "Button morphing"),
                NebulaText.text("Плавный переход круг ↔ сквиркл при нажатии и переключении",
                        "Smooth circle ↔ squircle morph on toggle and press"),
                NebulaCallStyle.morphButtons(), enabled -> {
                    NebulaCallStyle.setMorphButtons(enabled);
                    if (previewStage != null) previewStage.refreshStyle();
                }));
        options.add(NebulaExtras.toggle(context, R.drawable.msg_theme,
                NebulaText.text("Плавающая панель звонка", "Floating call dock"),
                NebulaText.text("Material-капсула или обновлённое жидкое стекло",
                        "Material pill or upgraded Liquid Glass dock"),
                NebulaCallStyle.glassDock(), enabled -> {
                    NebulaCallStyle.setGlassDock(enabled);
                    if (previewStage != null) previewStage.refreshStyle();
                }));
        NebulaFormUi.group(content, NebulaText.text("Оформление звонков", "Call appearance"), options);

        NebulaCard previewCard = new NebulaCard(context);
        previewCard.add(new NebulaRow(context)
                .icon(R.drawable.msg_videocall)
                .title(NebulaText.text("Предпросмотр звонка", "Call preview"))
                .subtitle(NebulaText.text("Открыть интерактивный полноэкранный тест",
                        "Open an interactive full-screen call test"), false)
                .trailing(NebulaRow.TRAIL_CHEVRON)
                .withClick(v -> showFullScreenPreview(context)));
        NebulaFormUi.group(content, NebulaText.text("Тестирование", "Testing"), previewCard);
    }

    private void selectAnswerMode(int mode) {
        NebulaCallStyle.setAnswerMode(mode);
        if (sliderOption != null) sliderOption.radio(mode == NebulaCallStyle.ANSWER_SLIDER);
        if (buttonsOption != null) buttonsOption.radio(mode == NebulaCallStyle.ANSWER_BUTTONS);
        if (previewStage != null) previewStage.refreshStyle();
    }

    private void showFullScreenPreview(Context context) {
        Dialog dialog = new Dialog(context, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.BLACK));
        }
        FrameLayout wrapper = new FrameLayout(context);
        CallPreviewStage stage = new CallPreviewStage(context, true);
        stage.setOnClose(dialog::dismiss);
        wrapper.addView(stage, new FrameLayout.LayoutParams(-1, -1));
        dialog.setContentView(wrapper);
        dialog.setOnDismissListener(d -> stage.stop());
        dialog.show();
    }

    @Override
    public void onFragmentDestroy() {
        if (previewStage != null) previewStage.stop();
        super.onFragmentDestroy();
    }

    /** Interactive call stage shared by the inline card and full-screen modal preview. */
    @SuppressLint("ViewConstructor")
    static final class CallPreviewStage extends FrameLayout {
        private static final int MODE_INCOMING = 0;
        private static final int MODE_ACTIVE = 1;
        private static final int MODE_VIDEO = 2;

        private int mode = MODE_INCOMING;
        private boolean muted;
        private boolean speaker = true;
        private boolean videoOn;
        private float animPhase;
        private ValueAnimator phaseAnimator;
        private Runnable onClose;

        private final TextView[] modeChips = new TextView[3];
        private final TextView statusLabel;
        private final CallAvatarCanvas avatarCanvas;
        private final FrameLayout controlsHost;
        private NebulaCallSliderView sliderView;
        private LinearLayout buttonsIncoming;
        private CallDockCanvas activeDock;

        CallPreviewStage(@NonNull Context context, boolean fullscreen) {
            super(context);
            GradientDrawable bg = new GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    NebulaCallStyle.isMaterial()
                            ? new int[]{NebulaExpressive.bar(context), ColorUtils.blendARGB(NebulaExpressive.bar(context), NebulaExpressive.accent(context), 0.24f)}
                            : new int[]{0xFF102438, 0xFF1E4968, 0xFF0E2336});
            if (!fullscreen) bg.setCornerRadius(dp(24));
            setBackground(bg);
            setClipToOutline(true);

            LinearLayout chipRow = new LinearLayout(context);
            chipRow.setOrientation(LinearLayout.HORIZONTAL);
            chipRow.setGravity(Gravity.CENTER);
            String[] labels = {
                    NebulaText.text("Входящий", "Incoming"),
                    NebulaText.text("Активный", "Active"),
                    NebulaText.text("Видео", "Video")
            };
            for (int i = 0; i < 3; i++) {
                final int idx = i;
                TextView chip = new TextView(context);
                chip.setText(labels[i]);
                chip.setTextSize(12);
                chip.setPadding(dp(12), dp(6), dp(12), dp(6));
                chip.setOnClickListener(v -> setMode(idx));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
                if (i > 0) lp.leftMargin = dp(6);
                chipRow.addView(chip, lp);
                modeChips[i] = chip;
            }
            addView(chipRow, new LayoutParams(-1, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL) {{
                topMargin = dp(fullscreen ? 42 : 12);
            }});

            if (fullscreen) {
                TextView close = new TextView(context);
                close.setText("×");
                close.setTextSize(22);
                close.setTextColor(Color.WHITE);
                close.setGravity(Gravity.CENTER);
                close.setOnClickListener(v -> { if (onClose != null) onClose.run(); });
                addView(close, new LayoutParams(dp(44), dp(44), Gravity.TOP | Gravity.END) {{
                    topMargin = dp(34);
                    rightMargin = dp(12);
                }});
            }

            LinearLayout center = new LinearLayout(context);
            center.setOrientation(LinearLayout.VERTICAL);
            center.setGravity(Gravity.CENTER_HORIZONTAL);
            avatarCanvas = new CallAvatarCanvas(context);
            center.addView(avatarCanvas, new LinearLayout.LayoutParams(dp(fullscreen ? 168 : 112), dp(fullscreen ? 168 : 112)));

            TextView name = new TextView(context);
            name.setText("Nebula Caller");
            name.setTextColor(Color.WHITE);
            name.setTextSize(fullscreen ? 24 : 18);
            name.setTypeface(AndroidUtilities.bold());
            name.setPadding(0, dp(6), 0, dp(2));
            center.addView(name);

            statusLabel = new TextView(context);
            statusLabel.setTextColor(0xCCFFFFFF);
            statusLabel.setTextSize(13);
            center.addView(statusLabel);

            addView(center, new LayoutParams(-1, -2, Gravity.CENTER) {{
                bottomMargin = dp(fullscreen ? 72 : 42);
            }});

            controlsHost = new FrameLayout(context);
            addView(controlsHost, new LayoutParams(-1, dp(fullscreen ? 196 : 156), Gravity.BOTTOM));

            startPhase();
            refreshStyle();
        }

        void setOnClose(Runnable close) {
            this.onClose = close;
        }

        void setMode(int newMode) {
            this.mode = newMode;
            this.videoOn = (newMode == MODE_VIDEO);
            refreshStyle();
        }

        void refreshStyle() {
            GradientDrawable bg = new GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    mode == MODE_VIDEO
                            ? new int[]{0xFF0A141E, 0xFF153447, 0xFF09131C}
                            : NebulaCallStyle.isMaterial()
                            ? new int[]{NebulaExpressive.bar(getContext()), ColorUtils.blendARGB(NebulaExpressive.bar(getContext()), NebulaExpressive.accent(getContext()), 0.24f)}
                            : new int[]{0xFF102438, 0xFF1E4968, 0xFF0E2336});
            if (onClose == null) bg.setCornerRadius(dp(24));
            setBackground(bg);

            for (int i = 0; i < 3; i++) {
                boolean selected = i == mode;
                GradientDrawable chipBg = new GradientDrawable();
                chipBg.setCornerRadius(dp(16));
                if (NebulaCallStyle.isMaterial()) {
                    chipBg.setColor(selected ? NebulaExpressive.accent(getContext()) : ColorUtils.setAlphaComponent(NebulaExpressive.elevatedSurface(getContext()), 180));
                    modeChips[i].setTextColor(selected ? NebulaExpressive.ink(NebulaExpressive.accent(getContext())) : Color.WHITE);
                } else {
                    chipBg.setColor(selected ? 0xEEFFFFFF : 0x33FFFFFF);
                    chipBg.setStroke(Math.max(1, dp(1)), selected ? 0xFFFFFFFF : 0x55FFFFFF);
                    modeChips[i].setTextColor(selected ? 0xFF151923 : Color.WHITE);
                }
                modeChips[i].setBackground(chipBg);
            }

            if (mode == MODE_INCOMING) {
                statusLabel.setText(NebulaText.text("Входящий звонок…", "Incoming call…"));
            } else if (mode == MODE_VIDEO) {
                statusLabel.setText(NebulaText.text("Видеозвонок · 02:14", "Video call · 02:14"));
            } else {
                statusLabel.setText("01:42");
            }

            avatarCanvas.setVideoOverlay(mode == MODE_VIDEO);
            avatarCanvas.invalidate();

            if (sliderView != null) {
                sliderView.stopAnimations();
                sliderView = null;
            }
            controlsHost.removeAllViews();

            if (mode == MODE_INCOMING) {
                if (NebulaCallStyle.useSlider()) {
                    sliderView = new NebulaCallSliderView(getContext());
                    sliderView.setListener(new AcceptDeclineView.Listener() {
                        @Override public void onAccept() { setMode(MODE_ACTIVE); }
                        @Override public void onDecline() { if (onClose != null) onClose.run(); else setMode(MODE_ACTIVE); }
                    });
                    controlsHost.addView(sliderView, new LayoutParams(-1, -1));
                } else {
                    buttonsIncoming = buildIncomingButtons(getContext());
                    controlsHost.addView(buttonsIncoming, new LayoutParams(-1, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL) {{
                        bottomMargin = dp(24);
                    }});
                }
            } else {
                activeDock = new CallDockCanvas(getContext());
                controlsHost.addView(activeDock, new LayoutParams(-1, dp(88), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL) {{
                    leftMargin = dp(16);
                    rightMargin = dp(16);
                    bottomMargin = dp(16);
                }});
            }
        }

        private LinearLayout buildIncomingButtons(Context context) {
            LinearLayout row = new LinearLayout(context);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER);
            row.addView(makeIncomingPill(context, NebulaText.text("Отклонить", "Decline"), false,
                    () -> { if (onClose != null) onClose.run(); else setMode(MODE_ACTIVE); }));
            View spacer = new View(context);
            row.addView(spacer, new LinearLayout.LayoutParams(dp(24), 1));
            row.addView(makeIncomingPill(context, NebulaText.text("Ответить", "Answer"), true,
                    () -> setMode(MODE_ACTIVE)));
            return row;
        }

        private View makeIncomingPill(Context context, String label, boolean accept, Runnable action) {
            TextView pill = new TextView(context);
            pill.setText(label);
            pill.setTextSize(14);
            pill.setTypeface(AndroidUtilities.bold());
            pill.setTextColor(Color.WHITE);
            pill.setGravity(Gravity.CENTER);
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dp(NebulaCallStyle.morphButtons() ? 20 : 28));
            bg.setColor(accept ? 0xFF26C25A : 0xFFE53935);
            if (!NebulaCallStyle.isMaterial()) {
                bg.setStroke(Math.max(1, dp(1)), 0x77FFFFFF);
            }
            pill.setBackground(bg);
            pill.setPadding(dp(20), dp(14), dp(20), dp(14));
            pill.setOnClickListener(v -> action.run());
            return pill;
        }

        private void startPhase() {
            if (phaseAnimator != null || !NebulaNavigationAnimation.enabled()) return;
            phaseAnimator = ValueAnimator.ofFloat(0f, (float) (Math.PI * 2.0));
            phaseAnimator.setDuration(4200);
            phaseAnimator.setRepeatCount(ValueAnimator.INFINITE);
            phaseAnimator.addUpdateListener(a -> {
                animPhase = (float) a.getAnimatedValue();
                avatarCanvas.invalidate();
            });
            phaseAnimator.start();
        }

        void stop() {
            if (phaseAnimator != null) {
                phaseAnimator.cancel();
                phaseAnimator = null;
            }
            if (sliderView != null) {
                sliderView.stopAnimations();
            }
        }

        @Override
        protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            stop();
        }

        private final class CallAvatarCanvas extends View {
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final Path path = new Path();
            private final RectF pip = new RectF();
            private boolean videoOverlay;

            CallAvatarCanvas(Context context) {
                super(context);
            }

            void setVideoOverlay(boolean v) { this.videoOverlay = v; }

            @Override protected void onDraw(@NonNull Canvas canvas) {
                float cx = getWidth() * 0.5f;
                float cy = getHeight() * 0.5f;
                float r = Math.min(getWidth(), getHeight()) * 0.34f;
                if (NebulaCallStyle.animatedAvatar()) {
                    float amp = 0.35f + 0.35f * (float) Math.abs(Math.sin(animPhase * 2f));
                    NebulaCallStyle.drawAnimatedAvatarHalo(canvas, cx, cy, r, animPhase, amp, false, getContext(), path, paint);
                }
                int save = canvas.save();
                NebulaCallStyle.clipMaterialAvatar(canvas, cx, cy, r, animPhase * 8f, path);
                paint.setStyle(Paint.Style.FILL);
                paint.setShader(new LinearGradient(cx - r, cy - r, cx + r, cy + r,
                        NebulaCallStyle.isMaterial() ? NebulaExpressive.accent(getContext()) : 0xFF39A9F6,
                        0xFF6B59F2, Shader.TileMode.CLAMP));
                canvas.drawCircle(cx, cy, r, paint);
                paint.setShader(null);
                canvas.restoreToCount(save);

                paint.setColor(Color.WHITE);
                paint.setTextAlign(Paint.Align.CENTER);
                paint.setTextSize(r * 0.65f);
                paint.setFakeBoldText(true);
                canvas.drawText("NC", cx, cy - (paint.descent() + paint.ascent()) * 0.5f, paint);

                if (videoOverlay) {
                    float pw = dp(34);
                    float ph = dp(46);
                    pip.set(getWidth() - pw - dp(2), dp(2), getWidth() - dp(2), dp(2) + ph);
                    paint.setColor(0x99111B24);
                    canvas.drawRoundRect(pip, dp(10), dp(10), paint);
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(Math.max(1f, dpf2(1f)));
                    paint.setColor(0x66FFFFFF);
                    canvas.drawRoundRect(pip, dp(10), dp(10), paint);
                    paint.setStyle(Paint.Style.FILL);
                }
            }
        }

        private final class CallDockCanvas extends View {
            private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final RectF dock = new RectF();
            private final float[] morphs = {0f, 0f, 0f, 0f};

            CallDockCanvas(Context context) {
                super(context);
                label.setTextAlign(Paint.Align.CENTER);
                label.setTextSize(dp(11));
                label.setFakeBoldText(true);
                setOnTouchListener((v, e) -> {
                    if (e.getActionMasked() == android.view.MotionEvent.ACTION_UP && getWidth() > 0) {
                        int idx = Math.max(0, Math.min(3, (int) (e.getX() * 4f / getWidth())));
                        if (idx == 0) speaker = !speaker;
                        else if (idx == 1) { videoOn = !videoOn; setMode(videoOn ? MODE_VIDEO : MODE_ACTIVE); }
                        else if (idx == 2) muted = !muted;
                        else if (idx == 3) setMode(MODE_INCOMING);
                        animateMorph(idx);
                        invalidate();
                    }
                    return true;
                });
            }

            private void animateMorph(int idx) {
                float target = (idx == 0 && speaker) || (idx == 1 && videoOn) || (idx == 2 && muted) ? 1f : 0f;
                ValueAnimator a = ValueAnimator.ofFloat(morphs[idx], target);
                a.setDuration(NebulaTransitions.scaleDuration(220));
                a.addUpdateListener(anim -> {
                    morphs[idx] = (float) anim.getAnimatedValue();
                    invalidate();
                });
                a.start();
            }

            @Override protected void onDraw(@NonNull Canvas canvas) {
                dock.set(dp(4), dp(8), getWidth() - dp(4), getHeight() - dp(8));
                if (NebulaCallStyle.glassDock()) {
                    NebulaCallStyle.drawDockBackground(canvas, dock, getContext(), mode == MODE_VIDEO, fill, stroke);
                }
                boolean[] states = {speaker, videoOn, muted, false};
                String[] shortNames = {"S", "V", "M", "×"};
                float cell = dock.width() / 4f;
                float size = Math.min(dp(50), dock.height() - dp(14));
                for (int i = 0; i < 4; i++) {
                    float cx = dock.left + cell * (i + 0.5f);
                    float cy = dock.centerY();
                    float m = states[i] ? Math.max(morphs[i], 0.9f) : morphs[i];
                    NebulaCallStyle.drawMorphButton(canvas, cx, cy, size, m, states[i], i == 3, getContext(), fill, stroke);
                    label.setColor(i == 3 ? Color.WHITE : NebulaCallStyle.buttonIconColor(states[i], getContext()));
                    canvas.drawText(shortNames[i], cx, cy - (label.descent() + label.ascent()) * 0.5f, label);
                }
            }
        }
    }
}
