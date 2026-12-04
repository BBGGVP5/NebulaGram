package app.nebulagram.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.View;

import androidx.core.graphics.ColorUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.Theme;

/**
 * Clean, calm surface and card styling for NebulaGram settings.
 *
 * <p>Follows the active Telegram theme directly (matching Cherrygram / native
 * Telegram Settings surfaces) while gently lifting pure #000000 AMOLED dark
 * backgrounds into the installed theme's tint so settings never look flat black.
 */
public final class NebulaSettingsStyle {
    private NebulaSettingsStyle() { }

    public static int accent(Context context) {
        return NebulaTheme.of(context).primary() | 0xFF000000;
    }

    /** Theme tint derived from the active Telegram header or accent. */
    private static int themeTint(Context context) {
        int primary = accent(context);
        if (Theme.getActiveTheme() != null) {
            int bar = Theme.getColor(Theme.key_actionBarDefault) | 0xFF000000;
            float[] barHsl = new float[3];
            ColorUtils.colorToHSL(bar, barHsl);
            if (barHsl[1] >= 0.16f && barHsl[2] >= 0.10f && barHsl[2] <= 0.78f) {
                return ColorUtils.blendARGB(primary, bar, 0.55f) | 0xFF000000;
            }
        }
        return primary;
    }

    /** Page background directly following the active Telegram theme (never flat pitch-black). */
    public static int basePageColor(Context context) {
        NebulaTheme theme = NebulaTheme.of(context);
        int surface = theme.surface() | 0xFF000000;
        int container = theme.surfaceContainer() | 0xFF000000;
        int tint = themeTint(context);
        if (theme.isDark()) {
            // If the installed dark theme already has a distinct colored/slate background
            // (like Telegram Dark Blue #151E27 or a custom purple theme), keep it authentic.
            if (ColorUtils.calculateLuminance(surface) >= 0.014) {
                return surface;
            }
            // Otherwise (pure #000000 AMOLED / Night), gently lift into the installed theme's slate/tint.
            int base = ColorUtils.calculateLuminance(container) >= 0.022
                    ? ColorUtils.blendARGB(surface, container, 0.58f)
                    : 0xFF151C24;
            return ColorUtils.blendARGB(base, tint, 0.08f) | 0xFF000000;
        }
        return surface;
    }

    /** ActionBar and top area background matching the page cleanly. */
    public static int topPageColor(Context context) {
        return basePageColor(context);
    }

    /** Bottom navigation bar colour matching the page cleanly. */
    public static int bottomPageColor(Context context) {
        return basePageColor(context);
    }

    /** Frosted top ActionBar backdrop colour when scrolling under the native bar. */
    public static int headerBackdropTint(Context context) {
        NebulaTheme theme = NebulaTheme.of(context);
        return ColorUtils.setAlphaComponent(topPageColor(context), theme.isDark() ? 204 : 216);
    }

    /** Clean elevated card fill matching the installed Telegram theme. */
    public static int cardFillColor(Context context) {
        NebulaTheme theme = NebulaTheme.of(context);
        int container = theme.surfaceContainer() | 0xFF000000;
        int page = basePageColor(context);
        int tint = themeTint(context);
        if (theme.isDark()) {
            // Ensure cards clearly separate from the page background.
            if (ColorUtils.calculateContrast(container, page) < 1.09) {
                int lifted = ColorUtils.blendARGB(page, Color.WHITE, 0.075f);
                return ColorUtils.blendARGB(lifted, tint, 0.05f) | 0xFF000000;
            }
            return container;
        }
        return container;
    }

    /** Subtle hairline border for cards on dark themes (none needed on crisp white light cards). */
    public static int cardStrokeColor(Context context) {
        NebulaTheme theme = NebulaTheme.of(context);
        if (theme.isDark()) {
            return ColorUtils.setAlphaComponent(theme.onSurface(), NebulaGlass.highlights() ? 18 : 10);
        }
        return ColorUtils.setAlphaComponent(theme.outline(), 16);
    }

    /** Rounded themed card background honoring NebulaShape. */
    public static GradientDrawable cardBackground(Context context, float radiusDp) {
        return cardBackgroundPx(context, NebulaShape.radius(radiusDp));
    }

    /** Rounded themed card background with an already-computed pixel radius. */
    public static GradientDrawable cardBackgroundPx(Context context, int radiusPx) {
        GradientDrawable background = new GradientDrawable();
        background.setCornerRadius(radiusPx);
        background.setColor(cardFillColor(context));
        int stroke = cardStrokeColor(context);
        if (Color.alpha(stroke) > 0) {
            background.setStroke(Math.max(1, AndroidUtilities.dp(0.5f)), stroke);
        }
        return background;
    }

    /** Clean rounded search field surface matching the active theme. */
    public static GradientDrawable searchBackground(Context context) {
        GradientDrawable background = new GradientDrawable();
        background.setCornerRadius(NebulaShape.radius(20));
        background.setColor(cardFillColor(context));
        int stroke = cardStrokeColor(context);
        if (Color.alpha(stroke) > 0) {
            background.setStroke(Math.max(1, AndroidUtilities.dp(0.5f)), stroke);
        }
        return background;
    }

    /** Readable section header colour tied to the installed theme accent. */
    public static int headerTextColor(Context context) {
        NebulaTheme theme = NebulaTheme.of(context);
        int primary = accent(context);
        if (ColorUtils.calculateContrast(primary, cardFillColor(context)) < 3.0) {
            return theme.onSurfaceVariant();
        }
        return primary;
    }

    /** Applies the live theme-matched page background to a settings page container. */
    public static void applyPageBackground(View view) {
        if (view == null) return;
        view.setBackgroundColor(basePageColor(view.getContext()));
    }

    /** Fingerprint of every visual preference that affects settings appearance. */
    public static long signature(Context context) {
        NebulaTheme theme = NebulaTheme.of(context);
        long h = 17L;
        h = h * 31 + theme.surface();
        h = h * 31 + theme.surfaceContainer();
        h = h * 31 + theme.primary();
        h = h * 31 + (theme.isDark() ? 1 : 0);
        if (Theme.getActiveTheme() != null) {
            h = h * 31 + Theme.getColor(Theme.key_actionBarDefault);
        }
        h = h * 31 + (NebulaShape.separateRows() ? 1 : 0);
        h = h * 31 + NebulaShape.roundness();
        h = h * 31 + (NebulaShape.uniform() ? 1 : 0);
        h = h * 31 + NebulaShape.sectionGap();
        h = h * 31 + (NebulaAppearance.hideDividers() ? 1 : 0);
        h = h * 31 + NebulaGlass.revision();
        h = h * 31 + NebulaBrandPalette.current().ordinal();
        return h;
    }
}
