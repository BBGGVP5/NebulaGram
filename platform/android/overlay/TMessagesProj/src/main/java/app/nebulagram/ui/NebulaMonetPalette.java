package app.nebulagram.ui;

import android.content.Context;
import org.telegram.messenger.ApplicationLoader;

public final class NebulaMonetPalette {
    private NebulaMonetPalette() { }
    public static int selected() { return Math.max(0, Math.min(3, ApplicationLoader.applicationContext.getSharedPreferences("nebulagram", 0).getInt("monet_palette", 0))); }
    public static void select(int value) { ApplicationLoader.applicationContext.getSharedPreferences("nebulagram", 0).edit().putInt("monet_palette", Math.max(0, Math.min(3, value))).apply(); }
    private static final String BRIGHTNESS = "monet_dark_brightness";
    private static volatile int offset;

    static int brightness() {
        int value = ApplicationLoader.applicationContext.getSharedPreferences("nebulagram", 0).getInt(BRIGHTNESS, 100);
        return Math.max(50, Math.min(150, value));
    }

    static void setBrightness(int value) {
        ApplicationLoader.applicationContext.getSharedPreferences("nebulagram", 0)
                .edit().putInt(BRIGHTNESS, Math.max(50, Math.min(150, value))).apply();
        refreshBrightness();
    }

    static void refreshBrightness() {
        offset = NebulaTheme.supportsDynamic() && NebulaTheme.materialYouEnabled() ? brightness() - 100 : 0;
    }

    // Only opaque surface keys call this. No allocation or preference reads during draw.
    public static int surface(int color) {
        int change = offset;
        if (change == 0 || (color >>> 24) != 255 || org.telegram.ui.ActionBar.Theme.getActiveTheme() == null
                || !org.telegram.ui.ActionBar.Theme.isCurrentThemeDark()) return color;
        return tint(color, change);
    }

    static int tint(int color, int change) {
        int r = (color >> 16) & 255, g = (color >> 8) & 255, b = color & 255;
        if (Math.max(r, Math.max(g, b)) > 108) return color;
        // Bound the lift to keep light text readable, even on a pure black background.
        int gain = Math.min(100, 100 + change), lift = Math.max(0, change * 2 / 5);
        return 0xff000000 | (r * gain / 100 + lift) << 16 | (g * gain / 100 + lift) << 8 | (b * gain / 100 + lift);
    }

    public static String[] names() { return new String[]{NebulaText.text("Основная", "Primary"), NebulaText.text("Мягкая", "Secondary"), NebulaText.text("Дополнительная", "Tertiary"), NebulaText.text("Нейтральная", "Neutral")}; }
    public static int resource(Context context, int original) {
        if (android.os.Build.VERSION.SDK_INT < 31 || selected() == 0) return original;
        String name = context.getResources().getResourceEntryName(original);
        if (!name.startsWith("system_accent1_")) return original;
        String family = selected() == 1 ? "system_accent2_" : selected() == 2 ? "system_accent3_" : "system_neutral1_";
        int mapped = context.getResources().getIdentifier(family + name.substring("system_accent1_".length()), "color", "android");
        return mapped == 0 ? original : mapped;
    }
}
