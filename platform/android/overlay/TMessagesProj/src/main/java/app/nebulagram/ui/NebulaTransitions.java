package app.nebulagram.ui;

import android.content.Context;
import android.content.SharedPreferences;
import org.telegram.messenger.ApplicationLoader;

/** User-selectable fragment transition style. Preview and swipe-back transitions stay native. */
public final class NebulaTransitions {
    public static final int STANDARD = 0, AOSP = 1, SPRING = 2;
    public static final int MIN_SPEED = 50, MAX_SPEED = 200;
    private NebulaTransitions() { }

    public static int style() {
        Context context = ApplicationLoader.applicationContext;
        if (context == null) return STANDARD;
        SharedPreferences prefs = context.getSharedPreferences("nebulagram", Context.MODE_PRIVATE);
        int value = prefs.getInt("fragment_transition_style", 0);
        return value < STANDARD || value > SPRING ? STANDARD : value;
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
