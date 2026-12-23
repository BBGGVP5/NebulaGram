package app.nebulagram.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.widget.ImageView;

import androidx.core.graphics.ColorUtils;

import org.telegram.messenger.ApplicationLoader;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;

/**
 * Shared preferences and Material 3 Expressive / upgraded Liquid Glass renderers
 * for Telegram VoIP calls and the interactive call settings preview.
 */
public final class NebulaCallStyle {
    public static final int ANSWER_SLIDER = 0;
    public static final int ANSWER_BUTTONS = 1;

    private static final String PREFS = "nebulagram";
    private static final String KEY_ANSWER_MODE = "call_answer_mode";
    private static final String KEY_ANIMATED_AVATAR = "call_animated_avatar";
    private static final String KEY_MORPH_BUTTONS = "call_morph_buttons";
    private static final String KEY_GLASS_DOCK = "call_glass_dock";

    private NebulaCallStyle() { }

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences(PREFS, 0);
    }

    public static int answerMode() {
        int value = prefs().getInt(KEY_ANSWER_MODE, ANSWER_SLIDER);
        return value == ANSWER_BUTTONS ? ANSWER_BUTTONS : ANSWER_SLIDER;
    }

    public static void setAnswerMode(int mode) {
        prefs().edit().putInt(KEY_ANSWER_MODE, mode == ANSWER_BUTTONS ? ANSWER_BUTTONS : ANSWER_SLIDER).apply();
    }

    public static boolean useSlider() {
        return answerMode() == ANSWER_SLIDER;
    }

    public static boolean animatedAvatar() {
        return prefs().getBoolean(KEY_ANIMATED_AVATAR, true);
    }

    public static void setAnimatedAvatar(boolean enabled) {
        prefs().edit().putBoolean(KEY_ANIMATED_AVATAR, enabled).apply();
    }

    public static boolean morphButtons() {
        return prefs().getBoolean(KEY_MORPH_BUTTONS, true);
    }

    public static void setMorphButtons(boolean enabled) {
        prefs().edit().putBoolean(KEY_MORPH_BUTTONS, enabled).apply();
    }

    public static boolean glassDock() {
        return prefs().getBoolean(KEY_GLASS_DOCK, true);
    }

    public static void setGlassDock(boolean enabled) {
        prefs().edit().putBoolean(KEY_GLASS_DOCK, enabled).apply();
    }

    public static boolean isMaterial() {
        return NebulaExpressive.enabled();
    }

    public static boolean isLiquidGlass() {
        return !NebulaExpressive.enabled();
    }

    /** Pure radius interpolation: circle (0) -> expressive squircle (1). */
    public static float morphCornerRadius(float size, float morphProgress, boolean enabled, float squircleCapPx) {
        float circle = size * 0.5f;
        if (!enabled) {
            return circle;
        }
        float p = Math.max(0f, Math.min(1f, morphProgress));
        float squircle = Math.min(size * 0.30f, squircleCapPx);
        return circle + (squircle - circle) * p;
    }

    public static float morphCornerRadius(float size, float morphProgress) {
        return morphCornerRadius(size, morphProgress, morphButtons(), dp(15));
    }

    private static LinearGradient dockSheen;
    private static float dockSheenTop, dockSheenBottom;
    private static int dockSheenStart, dockSheenEnd;

    /** Draws the floating rounded dock behind VoIP call action buttons. */
    public static void drawDockBackground(Canvas canvas, RectF bounds, Context context,
                                          boolean hasVideo, Paint fillPaint, Paint strokePaint) {
        if (bounds.isEmpty()) {
            return;
        }
        float r = Math.min(dp(32), bounds.height() * 0.5f);
        strokePaint.setStyle(Paint.Style.STROKE);

        if (isMaterial()) {
            int base = NebulaExpressive.elevatedSurface(context);
            fillPaint.setShader(null);
            fillPaint.setColor(hasVideo ? ColorUtils.setAlphaComponent(base, 232) : (base | 0xFF000000));
            canvas.drawRoundRect(bounds, r, r, fillPaint);

            strokePaint.setShader(null);
            strokePaint.setStrokeWidth(Math.max(1f, dpf2(1f)));
            strokePaint.setColor(NebulaExpressive.hairline(context));
            canvas.drawRoundRect(bounds, r, r, strokePaint);
            return;
        }

        // Upgraded Liquid Glass floating dock: deep frost over video, luminous crystal glass over call gradient.
        int fillColor = hasVideo ? 0x8A121620 : 0x46FFFFFF;
        fillPaint.setShader(null);
        fillPaint.setColor(fillColor);
        canvas.drawRoundRect(bounds, r, r, fillPaint);

        int sheenTop = hasVideo ? 0x26FFFFFF : 0x38FFFFFF;
        int sheenBot = hasVideo ? 0x08FFFFFF : 0x0EFFFFFF;
        if (dockSheen == null || dockSheenTop != bounds.top || dockSheenBottom != bounds.bottom
                || dockSheenStart != sheenTop || dockSheenEnd != sheenBot) {
            dockSheenTop = bounds.top;
            dockSheenBottom = bounds.bottom;
            dockSheenStart = sheenTop;
            dockSheenEnd = sheenBot;
            dockSheen = new LinearGradient(0f, dockSheenTop, 0f, dockSheenBottom, sheenTop, sheenBot, Shader.TileMode.CLAMP);
        }
        fillPaint.setShader(dockSheen);
        fillPaint.setColor(Color.WHITE);
        canvas.drawRoundRect(bounds, r, r, fillPaint);
        fillPaint.setShader(null);

        strokePaint.setStrokeWidth(Math.max(1f, dpf2(1.15f)));
        strokePaint.setShader(new LinearGradient(0f, bounds.top, 0f, bounds.bottom,
                hasVideo ? 0x58FFFFFF : 0x72FFFFFF, 0x20FFFFFF, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(bounds, r, r, strokePaint);
        strokePaint.setShader(null);
    }

    private static final RectF btnRect = new RectF();

    /** Draws a morphing call control button (circle <-> squircle) in Material or Liquid Glass. */
    public static void drawMorphButton(Canvas canvas, float cx, float cy, float size, float morphProgress,
                                       boolean active, boolean danger, Context context,
                                       Paint fillPaint, Paint strokePaint) {
        float half = size * 0.5f;
        btnRect.set(cx - half, cy - half, cx + half, cy + half);
        float r = morphCornerRadius(size, morphProgress);
        strokePaint.setStyle(Paint.Style.STROKE);
        fillPaint.setShader(null);

        if (danger) {
            if (isMaterial()) {
                fillPaint.setColor(0xFFE53935);
                canvas.drawRoundRect(btnRect, r, r, fillPaint);
            } else {
                fillPaint.setColor(0xE6F01D2C);
                canvas.drawRoundRect(btnRect, r, r, fillPaint);
                strokePaint.setStrokeWidth(Math.max(1f, dpf2(1f)));
                strokePaint.setColor(0x66FFFFFF);
                canvas.drawRoundRect(btnRect, r, r, strokePaint);
            }
            return;
        }

        if (isMaterial()) {
            if (active) {
                fillPaint.setColor(NebulaExpressive.accent(context));
                canvas.drawRoundRect(btnRect, r, r, fillPaint);
            } else {
                fillPaint.setColor(ColorUtils.setAlphaComponent(NebulaExpressive.elevatedSurface(context), 224));
                canvas.drawRoundRect(btnRect, r, r, fillPaint);
                strokePaint.setStrokeWidth(Math.max(1f, dpf2(1f)));
                strokePaint.setColor(NebulaExpressive.hairline(context));
                canvas.drawRoundRect(btnRect, r, r, strokePaint);
            }
            return;
        }

        // Upgraded Liquid Glass toggle button.
        if (active) {
            fillPaint.setColor(0xEEFFFFFF);
            canvas.drawRoundRect(btnRect, r, r, fillPaint);
            strokePaint.setStrokeWidth(Math.max(1f, dpf2(1.1f)));
            strokePaint.setColor(0x90FFFFFF);
            canvas.drawRoundRect(btnRect, r, r, strokePaint);
        } else {
            fillPaint.setColor(0x38FFFFFF);
            canvas.drawRoundRect(btnRect, r, r, fillPaint);
            strokePaint.setStrokeWidth(Math.max(1f, dpf2(1f)));
            strokePaint.setColor(0x5EFFFFFF);
            canvas.drawRoundRect(btnRect, r, r, strokePaint);
        }
    }

    /** Styles top call header orbs (back / add participant / speaker shortcut). */
    public static void styleTopActionButton(ImageView button, Context context) {
        if (button == null || context == null) {
            return;
        }
        GradientDrawable orb = new GradientDrawable();
        orb.setShape(GradientDrawable.OVAL);
        if (isMaterial()) {
            orb.setColor(ColorUtils.setAlphaComponent(NebulaExpressive.elevatedSurface(context), 218));
            orb.setStroke(Math.max(1, dp(1)), NebulaExpressive.hairline(context));
        } else {
            orb.setColor(0x38FFFFFF);
            orb.setStroke(Math.max(1, dp(1)), 0x62FFFFFF);
        }
        GradientDrawable mask = new GradientDrawable();
        mask.setShape(GradientDrawable.OVAL);
        mask.setColor(Color.WHITE);
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(0x44FFFFFF), orb, mask));
    }

    /** Draws Material rotating 12-sided cookies or Liquid Glass luminous orbital rings behind caller avatar. */
    public static void drawAnimatedAvatarHalo(Canvas canvas, float cx, float cy, float avatarRadius,
                                              float phaseRad, float amplitude, boolean muted,
                                              Context context, Path workPath, Paint workPaint) {
        float amp = muted ? 0f : Math.max(0f, Math.min(1f, amplitude));
        float pulse = 1f + 0.045f * (float) Math.sin(phaseRad * 1.4f) + 0.14f * amp;

        if (isMaterial()) {
            int accent = NebulaExpressive.accent(context);
            float deg = phaseRad * 16f;

            canvas.save();
            canvas.rotate(deg, cx, cy);
            NebulaExpressive.cookie(workPath, cx, cy, avatarRadius * 1.24f * pulse);
            workPaint.setStyle(Paint.Style.FILL);
            workPaint.setColor(ColorUtils.setAlphaComponent(accent, 56));
            canvas.drawPath(workPath, workPaint);
            canvas.restore();

            canvas.save();
            canvas.rotate(-deg * 0.7f, cx, cy);
            NebulaExpressive.cookie(workPath, cx, cy, avatarRadius * 1.12f * (1f + 0.08f * amp));
            workPaint.setColor(ColorUtils.setAlphaComponent(accent, 112));
            canvas.drawPath(workPath, workPaint);
            canvas.restore();
            return;
        }

        // Upgraded Liquid Glass concentric frosted halo rings + orbiting specular arc.
        workPaint.setStyle(Paint.Style.STROKE);
        float outerR = avatarRadius * 1.26f * pulse;
        workPaint.setStrokeWidth(Math.max(1.5f, dpf2(1.4f)));
        workPaint.setColor(0x2EFFFFFF);
        canvas.drawCircle(cx, cy, outerR, workPaint);

        float innerR = avatarRadius * 1.12f * (1f + 0.06f * amp);
        workPaint.setStrokeWidth(Math.max(2f, dpf2(2.2f)));
        workPaint.setColor(0x4CFFFFFF);
        canvas.drawCircle(cx, cy, innerR, workPaint);

        float startDeg = (float) Math.toDegrees(phaseRad * 1.35f) % 360f;
        workPaint.setColor(0xCCFFFFFF);
        workPaint.setStrokeCap(Paint.Cap.ROUND);
        workPaint.setStrokeWidth(Math.max(2f, dpf2(2.5f)));
        btnRect.set(cx - innerR, cy - innerR, cx + innerR, cy + innerR);
        canvas.drawArc(btnRect, startDeg, 74f, false, workPaint);
        workPaint.setStyle(Paint.Style.FILL);
    }

    /** Clips the caller avatar inside a gently rotating 12-sided cookie when Material mode is active. */
    public static boolean clipMaterialAvatar(Canvas canvas, float cx, float cy, float radius,
                                             float rotationDeg, Path workPath) {
        if (!animatedAvatar() || !isMaterial()) {
            return false;
        }
        canvas.rotate(rotationDeg, cx, cy);
        NebulaExpressive.cookie(workPath, cx, cy, radius);
        canvas.clipPath(workPath);
        return true;
    }

    /** Icon foreground color matching a morphing call toggle button state. */
    public static int buttonIconColor(boolean active, Context context) {
        if (isMaterial()) {
            return active ? NebulaExpressive.ink(NebulaExpressive.accent(context)) : Color.WHITE;
        }
        return active ? 0xFF151923 : Color.WHITE;
    }
}
