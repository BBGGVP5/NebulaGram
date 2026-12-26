package app.nebulagram.ui;

import android.content.Context;
import android.content.SharedPreferences;
import org.telegram.messenger.ApplicationLoader;

/** User-selectable fragment transition style. Preview transitions stay native. */
public final class NebulaTransitions {
    public static final int STANDARD = 0, AOSP = 1, SPRING = 2;
    public static final int MIN_SPEED = 50, MAX_SPEED = 200;
    private NebulaTransitions() { }

    public static int style() {
        Context context = ApplicationLoader.applicationContext;
        if (context == null) return STANDARD;
        SharedPreferences prefs = context.getSharedPreferences("nebulagram", Context.MODE_PRIVATE);
        // The transfer format uses 0 for Telegram. Only an unconfigured
        // Android client follows the active glass preset automatically.
        if (!prefs.contains("fragment_transition_style") && prefs.getBoolean("liquid_animations", true)
                && !prefs.getBoolean("expressive_design", false)) return SPRING;
        int value = prefs.getInt("fragment_transition_style", 0);
        return value < STANDARD || value > SPRING ? STANDARD : value;
    }

    // A shared, critically damped response with exact endpoints.
    public static float settle(float t) {
        if (t <= 0f || t >= 1f) return t <= 0f ? 0f : 1f;
        return (float) ((1 - (1 + 8.0 * t) * Math.exp(-8 * t)) / (1 - 9 * Math.exp(-8)));
    }

    public static float dismiss(float t) {
        return t * t * (3 - 2 * t);
    }

    public static float parallax(float width, float exposed) {
        return -.28f * Math.max(0, width - Math.max(0, exposed));
    }

    public static int clampSpeed(int percent) {
        return Math.max(MIN_SPEED, Math.min(MAX_SPEED, percent));
    }

    public static int speedPercent() {
        Context context = ApplicationLoader.applicationContext;
        if (context == null) return 100;
        SharedPreferences prefs = context.getSharedPreferences("nebulagram", Context.MODE_PRIVATE);
        return clampSpeed(prefs.getInt("animation_speed_percent", 100));
    }

    public static void setSpeedPercent(int percent) {
        Context context = ApplicationLoader.applicationContext;
        if (context == null) return;
        context.getSharedPreferences("nebulagram", Context.MODE_PRIVATE)
                .edit().putInt("animation_speed_percent", clampSpeed(percent)).apply();
    }

    public static float speedMultiplier() {
        return speedPercent() / 100f;
    }

    public static long scaleDuration(long baseMs, int percent) {
        return Math.max(40L, Math.round(baseMs * 100f / clampSpeed(percent)));
    }

    public static long scaleDuration(long baseMs) {
        return scaleDuration(baseMs, speedPercent());
    }
}
