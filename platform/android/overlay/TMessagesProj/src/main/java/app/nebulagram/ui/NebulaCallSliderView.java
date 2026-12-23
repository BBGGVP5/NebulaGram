package app.nebulagram.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;

import org.telegram.messenger.R;
import org.telegram.ui.Components.voip.AcceptDeclineView;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;

/**
 * Draggable incoming call slider ("Ответить >>>") plus expressive Decline pill.
 * Renders in both Material 3 Expressive and upgraded Liquid Glass modes.
 */
@SuppressLint("ViewConstructor")
public class NebulaCallSliderView extends View {
    private static final float TRIGGER_RATIO = 0.76f;

    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arrowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF trackRect = new RectF();
    private final RectF thumbRect = new RectF();
    private final RectF declineRect = new RectF();
    private final Path arrowPath = new Path();

    private final Drawable answerIcon;
    private final Drawable videoIcon;
    private final Drawable declineIcon;

    private AcceptDeclineView.Listener listener;
    private boolean isVideo;
    private boolean retryMod;
    private boolean draggingThumb;
    private boolean pressingDecline;
    private boolean acceptedFired;
    private float dragStartX;
    private float dragProgress;
    private float shimmerPhase;
    private float declineScale = 1f;
    private ValueAnimator resetAnimator;
    private ValueAnimator shimmerAnimator;
    private ValueAnimator declineAnimator;

    public NebulaCallSliderView(@NonNull Context context) {
        super(context);
        strokePaint.setStyle(Paint.Style.STROKE);
        textPaint.setTextSize(dp(15));
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setFakeBoldText(true);
        arrowPaint.setStyle(Paint.Style.STROKE);
        arrowPaint.setStrokeCap(Paint.Cap.ROUND);
        arrowPaint.setStrokeJoin(Paint.Join.ROUND);
        arrowPaint.setStrokeWidth(dpf2(2.1f));

        answerIcon = ContextCompat.getDrawable(context, R.drawable.calls_decline).mutate();
        answerIcon.setColorFilter(new PorterDuffColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN));
        videoIcon = ContextCompat.getDrawable(context, R.drawable.calls_video).mutate();
        videoIcon.setColorFilter(new PorterDuffColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN));
        declineIcon = ContextCompat.getDrawable(context, R.drawable.calls_decline).mutate();
        declineIcon.setColorFilter(new PorterDuffColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN));

        startShimmer();
    }

    public void setListener(AcceptDeclineView.Listener listener) {
        this.listener = listener;
    }

    public void setIsVideo(boolean isVideo) {
        this.isVideo = isVideo;
        invalidate();
    }

    public void setRetryMod(boolean retryMod) {
        this.retryMod = retryMod;
        invalidate();
    }

    private void startShimmer() {
        if (shimmerAnimator != null || !NebulaNavigationAnimation.enabled()) {
            return;
        }
        shimmerAnimator = ValueAnimator.ofFloat(0f, 1f);
        shimmerAnimator.setDuration(1500);
        shimmerAnimator.setRepeatCount(ValueAnimator.INFINITE);
        shimmerAnimator.addUpdateListener(anim -> {
            shimmerPhase = (float) anim.getAnimatedValue();
            if (!draggingThumb) {
                invalidate();
            }
        });
        shimmerAnimator.start();
    }

    public void stopAnimations() {
        if (shimmerAnimator != null) {
            shimmerAnimator.cancel();
            shimmerAnimator = null;
        }
        if (resetAnimator != null) {
            resetAnimator.cancel();
            resetAnimator = null;
        }
        if (declineAnimator != null) {
            declineAnimator.cancel();
            declineAnimator = null;
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        acceptedFired = false;
        dragProgress = 0f;
        startShimmer();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        stopAnimations();
    }

    private void computeRects() {
        int w = getWidth();
        int h = getHeight();
        float trackMargin = dp(24);
        float trackH = dp(64);
        float trackTop = Math.max(dp(10), h - dp(150));
        trackRect.set(trackMargin, trackTop, w - trackMargin, trackTop + trackH);

        float thumbSize = trackH - dp(8);
        float maxTravel = Math.max(1f, trackRect.width() - thumbSize - dp(8));
        float thumbLeft = trackRect.left + dp(4) + maxTravel * dragProgress;
        float thumbTop = trackRect.top + dp(4);
        thumbRect.set(thumbLeft, thumbTop, thumbLeft + thumbSize, thumbTop + thumbSize);

        float decW = Math.min(dp(156), Math.max(dp(120), w * 0.44f));
        float decH = dp(48);
        float decTop = trackRect.bottom + dp(20);
        declineRect.set((w - decW) * 0.5f, decTop, (w + decW) * 0.5f, decTop + decH);
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        if (getWidth() <= 0 || getHeight() <= 0) {
            return;
        }
        computeRects();
        boolean material = NebulaCallStyle.isMaterial();
        float trackR = trackRect.height() * 0.5f;

        // 1. Track pill.
        fillPaint.setShader(null);
        if (material) {
            fillPaint.setColor(ColorUtils.setAlphaComponent(NebulaExpressive.elevatedSurface(getContext()), 236));
            canvas.drawRoundRect(trackRect, trackR, trackR, fillPaint);
            strokePaint.setStrokeWidth(Math.max(1f, dpf2(1f)));
            strokePaint.setColor(NebulaExpressive.hairline(getContext()));
            canvas.drawRoundRect(trackRect, trackR, trackR, strokePaint);
        } else {
            fillPaint.setColor(0x3AFFFFFF);
            canvas.drawRoundRect(trackRect, trackR, trackR, fillPaint);
            fillPaint.setShader(new LinearGradient(0f, trackRect.top, 0f, trackRect.bottom,
                    0x36FFFFFF, 0x0BFFFFFF, Shader.TileMode.CLAMP));
            fillPaint.setColor(Color.WHITE);
            canvas.drawRoundRect(trackRect, trackR, trackR, fillPaint);
            fillPaint.setShader(null);
            strokePaint.setStrokeWidth(Math.max(1f, dpf2(1.2f)));
            strokePaint.setColor(0x6EFFFFFF);
            canvas.drawRoundRect(trackRect, trackR, trackR, strokePaint);
        }

        // 2. Hint text + animated >>> chevrons.
        float textAlpha = Math.max(0f, 1f - dragProgress * 1.9f);
        if (textAlpha > 0.02f) {
            String label = retryMod
                    ? NebulaText.text("Повторить", "Retry")
                    : NebulaText.text("Ответить", "Answer");
            int baseInk = material ? NebulaTheme.of(getContext()).onSurface() : Color.WHITE;
            textPaint.setColor(ColorUtils.setAlphaComponent(baseInk, Math.round(235 * textAlpha)));
            float tx = trackRect.centerX() + dp(12);
            float ty = trackRect.centerY() - (textPaint.descent() + textPaint.ascent()) * 0.5f;
            canvas.drawText(label, tx, ty, textPaint);

            float chevronStart = tx + textPaint.measureText(label) * 0.5f + dp(10);
            float cy = trackRect.centerY();
            for (int i = 0; i < 3; i++) {
                float wave = (shimmerPhase * 3f - i * 0.35f) % 1f;
                if (wave < 0f) wave += 1f;
                float pulse = 0.25f + 0.75f * (float) Math.sin(wave * Math.PI);
                arrowPaint.setColor(ColorUtils.setAlphaComponent(baseInk, Math.round(220 * textAlpha * pulse)));
                float x = chevronStart + i * dp(8);
                arrowPath.rewind();
                arrowPath.moveTo(x, cy - dp(5));
                arrowPath.lineTo(x + dp(5), cy);
                arrowPath.lineTo(x, cy + dp(5));
                canvas.drawPath(arrowPath, arrowPaint);
            }
        }

        // 3. Draggable emerald thumb (morphs circle -> squircle while dragged).
        float thumbR = NebulaCallStyle.morphCornerRadius(thumbRect.width(), dragProgress);
        fillPaint.setShader(null);
        fillPaint.setColor(material ? 0xFF26C25A : 0xEB2ED158);
        canvas.drawRoundRect(thumbRect, thumbR, thumbR, fillPaint);
        if (!material) {
            strokePaint.setStrokeWidth(Math.max(1f, dpf2(1.1f)));
            strokePaint.setColor(0x88FFFFFF);
            canvas.drawRoundRect(thumbRect, thumbR, thumbR, strokePaint);
        }

        Drawable icon = isVideo ? videoIcon : answerIcon;
        int iconSize = dp(24);
        int icx = Math.round(thumbRect.centerX());
        int icy = Math.round(thumbRect.centerY());
        canvas.save();
        if (!isVideo) {
            canvas.rotate(-135f, icx, icy);
        }
        icon.setBounds(icx - iconSize / 2, icy - iconSize / 2, icx + iconSize / 2, icy + iconSize / 2);
        icon.draw(canvas);
        canvas.restore();

        // 4. Decline expressive pill below track.
        float dr = declineRect.height() * 0.5f;
        canvas.save();
        canvas.scale(declineScale, declineScale, declineRect.centerX(), declineRect.centerY());
        fillPaint.setColor(material ? 0xFFE53935 : 0xE6F01D2C);
        canvas.drawRoundRect(declineRect, dr, dr, fillPaint);
        if (!material) {
            strokePaint.setStrokeWidth(Math.max(1f, dpf2(1f)));
            strokePaint.setColor(0x66FFFFFF);
            canvas.drawRoundRect(declineRect, dr, dr, strokePaint);
        }
        String decText = NebulaText.text("Отклонить", "Decline");
        textPaint.setColor(Color.WHITE);
        float dty = declineRect.centerY() - (textPaint.descent() + textPaint.ascent()) * 0.5f;
        float textW = textPaint.measureText(decText);
        int dIconSz = dp(18);
        float groupStart = declineRect.centerX() - (dIconSz + dp(6) + textW) * 0.5f;
        int dix = Math.round(groupStart + dIconSz * 0.5f);
        int diy = Math.round(declineRect.centerY());
        declineIcon.setBounds(dix - dIconSz / 2, diy - dIconSz / 2, dix + dIconSz / 2, diy + dIconSz / 2);
        declineIcon.draw(canvas);
        canvas.drawText(decText, groupStart + dIconSz + dp(6) + textW * 0.5f, dty, textPaint);
        canvas.restore();
    }

    private void animateDeclineScale(float target) {
        if (declineAnimator != null) {
            declineAnimator.cancel();
        }
        declineAnimator = ValueAnimator.ofFloat(declineScale, target);
        declineAnimator.setDuration(NebulaTransitions.scaleDuration(130));
        declineAnimator.addUpdateListener(a -> {
            declineScale = (float) a.getAnimatedValue();
            invalidate();
        });
        declineAnimator.start();
    }

    private void springReset() {
        if (resetAnimator != null) {
            resetAnimator.cancel();
        }
        float from = dragProgress;
        resetAnimator = ValueAnimator.ofFloat(from, 0f);
        resetAnimator.setDuration(NebulaTransitions.scaleDuration(240));
        resetAnimator.setInterpolator(new DecelerateInterpolator(2f));
        resetAnimator.addUpdateListener(a -> {
            dragProgress = (float) a.getAnimatedValue();
            invalidate();
        });
        resetAnimator.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                resetAnimator = null;
            }
        });
        resetAnimator.start();
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!isEnabled()) {
            return false;
        }
        computeRects();
        float x = event.getX();
        float y = event.getY();
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (resetAnimator != null) {
                    resetAnimator.cancel();
                }
                if (trackRect.contains(x, y)) {
                    draggingThumb = true;
                    dragStartX = x;
                    getParent().requestDisallowInterceptTouchEvent(true);
                    invalidate();
                    return true;
                }
                if (declineRect.contains(x, y)) {
                    pressingDecline = true;
                    animateDeclineScale(0.93f);
                    return true;
                }
                return false;
            case MotionEvent.ACTION_MOVE:
                if (draggingThumb) {
                    float travel = Math.max(1f, trackRect.width() - thumbRect.width() - dp(8));
                    dragProgress = Math.max(0f, Math.min(1f, (x - dragStartX) / travel));
                    if (dragProgress >= TRIGGER_RATIO && !acceptedFired) {
                        acceptedFired = true;
                        draggingThumb = false;
                        NebulaHaptics.tick(this);
                        if (listener != null) {
                            listener.onAccept();
                        }
                    }
                    invalidate();
                    return true;
                }
                return pressingDecline;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (draggingThumb) {
                    draggingThumb = false;
                    getParent().requestDisallowInterceptTouchEvent(false);
                    if (event.getActionMasked() == MotionEvent.ACTION_UP && dragProgress >= TRIGGER_RATIO && !acceptedFired) {
                        acceptedFired = true;
                        NebulaHaptics.tick(this);
                        if (listener != null) {
                            listener.onAccept();
                        }
                    } else {
                        springReset();
                    }
                    return true;
                }
                if (pressingDecline) {
                    pressingDecline = false;
                    animateDeclineScale(1f);
                    if (event.getActionMasked() == MotionEvent.ACTION_UP && declineRect.contains(x, y) && listener != null) {
                        NebulaHaptics.tick(this);
                        listener.onDecline();
                    }
                    return true;
                }
                return false;
            default:
                return false;
        }
    }
}
