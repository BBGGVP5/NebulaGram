package app.nebulagram.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.View;

import androidx.core.graphics.ColorUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.Theme;

/**
 * Adaptive surface, backdrop and card palette for NebulaGram settings.
 *
 * <p>Follows the active Telegram theme (light, dark, colored, Material You,
 * picture accent) together with NebulaGram's shape and glass settings instead
 * of leaving dark themes on a flat pitch-black background.
 */
public final class NebulaSettingsStyle {
    private NebulaSettingsStyle() { }

    public static int accent(Context context) {
        return NebulaTheme.of(context).primary() | 0xFF000000;
    }

    /** Hue source combining the theme accent and any colored Telegram header. */
    private static int themeTint(Context context) {
        int primary = accent(context);
        if (Theme.getActiveTheme() != null) {
            int bar = Theme.getColor(Theme.key_actionBarDefault) | 0xFF000000;
            float[] barHsl = new float[3];
            ColorUtils.colorToHSL(bar, barHsl);
            if (barHsl[1] >= 0.22f && barHsl[2] >= 0.14f && barHsl[2] <= 0.78f) {
                return ColorUtils.blendARGB(primary, bar, 0.35f) | 0xFF000000;
            }
        }
        return primary;
    }

    /** Lifted, theme-harmonious page base that avoids flat #000000 black on dark themes. */
    public static int basePageColor(Context context) {
        NebulaTheme theme = NebulaTheme.of(context);
        int surface = theme.surface() | 0xFF000000;
        int container = theme.surfaceContainer() | 0xFF000000;
        int tint = themeTint(context);
        if (theme.isDark()) {
            int lifted = surface;
            if (ColorUtils.calculateLuminance(lifted) < 0.018) {
                int floor = ColorUtils.calculateLuminance(container) > 0.025
                        ? ColorUtils.blendARGB(surface, container, 0.52f)
                        : 0xFF14161D;
                lifted = floor;
            }
            return ColorUtils.blendARGB(lifted, tint, 0.11f) | 0xFF000000;
        }
        return ColorUtils.blendARGB(surface, tint, 0.045f) | 0xFF000000;
    }

    /** Upper backdrop colour right behind the ActionBar and header. */
    public static int topPageColor(Context context) {
        NebulaTheme theme = NebulaTheme.of(context);
        int base = basePageColor(context);
        int tint = themeTint(context);
        return ColorUtils.blendARGB(base, tint, theme.isDark() ? 0.22f : 0.12f) | 0xFF000000;
    }

    /** Bottom floor colour (also used for the system navigation bar). */
    public static int bottomPageColor(Context context) {
        NebulaTheme theme = NebulaTheme.of(context);
        int base = basePageColor(context);
        if (theme.isDark()) {
            return ColorUtils.blendARGB(base, 0xFF0B0C10, 0.18f) | 0xFF000000;
        }
        return ColorUtils.blendARGB(base, theme.surface() | 0xFF000000, 0.35f) | 0xFF000000;
    }

    /** Translucent frosted tint for the scrolled settings ActionBar backdrop. */
    public static int headerBackdropTint(Context context) {
        NebulaTheme theme = NebulaTheme.of(context);
        int top = topPageColor(context);
        int alpha = theme.isDark() ? 188 : 206;
        return ColorUtils.setAlphaComponent(top, alpha);
    }

    /** Elevated, gently tinted card surface matching installed theme & glass preferences. */
    public static int cardFillColor(Context context) {
        NebulaTheme theme = NebulaTheme.of(context);
        int container = theme.surfaceContainer() | 0xFF000000;
        int tint = themeTint(context);
        boolean dark = theme.isDark();
        int fill;
        if (dark) {
            int lifted = ColorUtils.calculateLuminance(container) < 0.028
                    ? ColorUtils.blendARGB(container, Color.WHITE, 0.08f)
                    : container;
            fill = ColorUtils.blendARGB(lifted, tint, 0.10f);
        } else {
            fill = ColorUtils.blendARGB(container, Color.WHITE, 0.40f);
            fill = ColorUtils.blendARGB(fill, tint, 0.02f);
        }
        float opacity = NebulaGlass.custom()
                ? Math.max(dark ? 0.72f : 0.84f, Math.min(0.96f, NebulaGlass.opacity() + 0.16f))
                : (dark ? 0.84f : 0.94f);
        return ColorUtils.setAlphaComponent(fill, Math.round(255 * opacity));
    }

    /** Soft specular rim around cards & controls. */
    public static int cardStrokeColor(Context context) {
        NebulaTheme theme = NebulaTheme.of(context);
        int tint = themeTint(context);
        if (NebulaGlass.highlights()) {
            if (theme.isDark()) {
                int rim = ColorUtils.blendARGB(tint, Color.WHITE, 0.38f);
                return ColorUtils.setAlphaComponent(rim, 44);
            }
            return ColorUtils.setAlphaComponent(tint, 34);
        }
        return ColorUtils.setAlphaComponent(theme.outline(), theme.isDark() ? 32 : 24);
    }

    /** Rounded themed card background honoring NebulaShape and NebulaGlass. */
    public static GradientDrawable cardBackground(Context context, float radiusDp) {
        GradientDrawable background = new GradientDrawable();
        background.setCornerRadius(NebulaShape.radius(radiusDp));
        background.setColor(cardFillColor(context));
        background.setStroke(Math.max(1, AndroidUtilities.dp(1)), cardStrokeColor(context));
        return background;
    }

    /** Slightly accented hero/banner card at the top of NebulaGram settings. */
    public static GradientDrawable bannerBackground(Context context) {
        NebulaTheme theme = NebulaTheme.of(context);
        int tint = themeTint(context);
        boolean dark = theme.isDark();
        int start = ColorUtils.setAlphaComponent(
                ColorUtils.blendARGB(cardFillColor(context) | 0xFF000000, tint, dark ? 0.24f : 0.13f),
                dark ? 230 : 246);
        int end = cardFillColor(context);
        GradientDrawable background = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR, new int[]{start, end});
        background.setCornerRadius(NebulaShape.radius(24));
        int stroke = ColorUtils.setAlphaComponent(
                dark ? ColorUtils.blendARGB(tint, Color.WHITE, 0.32f) : tint,
                dark ? 68 : 48);
        background.setStroke(Math.max(1, AndroidUtilities.dp(1)), stroke);
        return background;
    }

    /** Pill search field surface matching the active theme. */
    public static GradientDrawable searchBackground(Context context) {
        NebulaTheme theme = NebulaTheme.of(context);
        int tint = themeTint(context);
        boolean dark = theme.isDark();
        GradientDrawable background = new GradientDrawable();
        background.setCornerRadius(NebulaShape.radius(24));
        int fill = ColorUtils.blendARGB(cardFillColor(context) | 0xFF000000, tint, dark ? 0.06f : 0.03f);
        background.setColor(ColorUtils.setAlphaComponent(fill, dark ? 216 : 242));
        background.setStroke(Math.max(1, AndroidUtilities.dp(1)),
                ColorUtils.setAlphaComponent(dark ? ColorUtils.blendARGB(tint, Color.WHITE, 0.28f) : tint, dark ? 52 : 40));
        return background;
    }

    /** Readable section header colour tied to the installed theme accent. */
    public static int headerTextColor(Context context) {
        NebulaTheme theme = NebulaTheme.of(context);
        int accent = accent(context);
        int blended = ColorUtils.blendARGB(accent, theme.onSurface(), theme.isDark() ? 0.16f : 0.10f);
        int bg = basePageColor(context);
        if (ColorUtils.calculateContrast(blended | 0xFF000000, bg) < 3.6) {
            return theme.onSurfaceVariant();
        }
        return blended | 0xFF000000;
    }

    /** Translucent pill chip colour for version / status labels. */
    public static GradientDrawable chipBackground(Context context) {
        NebulaTheme theme = NebulaTheme.of(context);
        int tint = themeTint(context);
        GradientDrawable drawable = new GradientDrawable();
        drawable.setCornerRadius(AndroidUtilities.dp(12));
        drawable.setColor(ColorUtils.setAlphaComponent(tint, theme.isDark() ? 54 : 30));
        return drawable;
    }

    /** Applies the live theme-matched atmospheric backdrop to a settings page container. */
    public static void applyPageBackground(View view) {
        if (view == null) return;
        view.setBackground(new BackdropDrawable(view.getContext()));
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

    /** Atmospheric vertical + upper-radial gradient following the active Telegram theme. */
    public static final class BackdropDrawable extends Drawable {
        private final Context context;
        private final Paint linearPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int lastW = -1, lastH = -1;
        private long lastSig = Long.MIN_VALUE;

        public BackdropDrawable(Context context) {
            this.context = context.getApplicationContext() != null ? context.getApplicationContext() : context;
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            int w = b.width(), h = b.height();
            if (w <= 0 || h <= 0) return;
            long sig = signature(context);
            if (w != lastW || h != lastH || sig != lastSig) {
                lastW = w;
                lastH = h;
                lastSig = sig;
                int top = topPageColor(context);
                int mid = basePageColor(context);
                int bottom = bottomPageColor(context);
                int tint = themeTint(context);
                boolean dark = NebulaTheme.of(context).isDark();
                linearPaint.setShader(new LinearGradient(
                        0, b.top, 0, b.top + Math.max(h, AndroidUtilities.dp(520)),
                        new int[]{top, mid, bottom},
                        new float[]{0f, 0.42f, 1f},
                        Shader.TileMode.CLAMP));
                float radius = Math.max(1f, Math.max(w, AndroidUtilities.dp(320)) * 0.92f);
                int glowCenter = ColorUtils.setAlphaComponent(tint, dark ? 56 : 36);
                int glowMid = ColorUtils.setAlphaComponent(tint, dark ? 18 : 12);
                int glowEdge = ColorUtils.setAlphaComponent(tint, 0);
                glowPaint.setShader(new RadialGradient(
                        b.left + w * 0.5f, b.top + AndroidUtilities.dp(44), radius,
                        new int[]{glowCenter, glowMid, glowEdge},
                        new float[]{0f, 0.52f, 1f},
                        Shader.TileMode.CLAMP));
            }
            canvas.drawRect(b, linearPaint);
            canvas.drawRect(b, glowPaint);
        }

        @Override public void setAlpha(int alpha) { linearPaint.setAlpha(alpha); glowPaint.setAlpha(alpha); invalidateSelf(); }
        @Override public void setColorFilter(ColorFilter filter) { }
        @Override public int getOpacity() { return PixelFormat.OPAQUE; }
    }
}
