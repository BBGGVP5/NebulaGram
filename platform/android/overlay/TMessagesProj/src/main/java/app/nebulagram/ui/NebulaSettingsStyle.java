package app.nebulagram.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.ImageView;

import androidx.core.graphics.ColorUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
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
        int tint = themeTint(context);
        if (theme.isDark()) {
            // Keep rich dark themes (e.g. Telegram Dark Blue #151E27 or custom purple/slate) as-is.
            if (ColorUtils.calculateLuminance(surface) >= 0.014) {
                return surface;
            }
            // Pure black / near-black AMOLED themes get a calm Cherrygram-like slate tinted by the theme.
            return ColorUtils.blendARGB(0xFF151E27, tint, 0.14f) | 0xFF000000;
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
        return ColorUtils.setAlphaComponent(topPageColor(context), theme.isDark() ? 214 : 220);
    }

    /** Clean elevated card fill matching the installed Telegram theme (never flat black). */
    public static int cardFillColor(Context context) {
        NebulaTheme theme = NebulaTheme.of(context);
        int container = theme.surfaceContainer() | 0xFF000000;
        int page = basePageColor(context);
        int tint = themeTint(context);
        if (theme.isDark()) {
            double pageLum = ColorUtils.calculateLuminance(page);
            double cardLum = ColorUtils.calculateLuminance(container);
            // Guarantee cards are visibly elevated above the page background (like Cherrygram #1D2733 over #151E27)
            // and never stay near-black charcoal when the user's dark theme has a pitch-black surfaceContainer.
            if (cardLum < Math.max(0.022, pageLum + 0.008) || ColorUtils.calculateContrast(container, page) < 1.16) {
                int lifted = ColorUtils.blendARGB(page, Color.WHITE, 0.085f);
                return ColorUtils.blendARGB(lifted, tint, 0.08f) | 0xFF000000;
            }
            return container;
        }
        return container;
    }

    /** Subtle hairline border for cards on dark themes (minimal and calm, like Cherrygram). */
    public static int cardStrokeColor(Context context) {
        NebulaTheme theme = NebulaTheme.of(context);
        if (theme.isDark()) {
            return ColorUtils.setAlphaComponent(theme.onSurface(), NebulaGlass.highlights() ? 14 : 8);
        }
        return ColorUtils.setAlphaComponent(theme.outline(), 14);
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

    /** Styles any settings row icon as a clean Cherrygram-like gradient squircle with a crisp white glyph. */
    public static void styleRowIcon(ImageView icon, int originalResource) {
        if (icon == null || originalResource == 0) return;
        int[] pair = iconPalette(originalResource);
        tintRowIcon(icon, pair[0], pair[1]);
    }

    /** Applies a specific 2-stop Cherrygram squircle gradient and crisp white glyph tint to a row icon. */
    public static void tintRowIcon(ImageView icon, int startColor, int endColor) {
        if (icon == null) return;
        GradientDrawable badge = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR, new int[]{startColor, endColor});
        badge.setCornerRadius(NebulaShape.radius(12));
        icon.setBackground(badge);
        icon.setColorFilter(0xFFFFFFFF, PorterDuff.Mode.SRC_IN);
        int pad = AndroidUtilities.dp(7);
        icon.setPadding(pad, pad, pad, pad);
    }

    private static int[] iconPalette(int res) {
        if (res == R.drawable.msg_settings || res == R.drawable.msg_settings_old || res == R.drawable.nebula_settings_general) {
            return new int[]{0xFFF45E4E, 0xFFDA3A2C};
        }
        if (res == R.drawable.msg_customize || res == R.drawable.msg_palette || res == R.drawable.msg_photo_settings
                || res == R.drawable.nebula_settings_appearance || res == R.drawable.nebula_settings_app_icon) {
            return new int[]{0xFF30D19B, 0xFF18A46D};
        }
        if (res == R.drawable.msg_discussion || res == R.drawable.msg_discuss || res == R.drawable.msg_msgbubble
                || res == R.drawable.menu_reply || res == R.drawable.nebula_settings_chat || res == R.drawable.nebula_settings_messages) {
            return new int[]{0xFFFBC130, 0xFFEA8A10};
        }
        if (res == R.drawable.msg_list || res == R.drawable.msg_folders
                || res == R.drawable.nebula_settings_navigation || res == R.drawable.nebula_settings_folder) {
            return new int[]{0xFF3EB8F6, 0xFF1D81E5};
        }
        if (res == R.drawable.nebula_ai_spark || res == R.drawable.msg_emoji_smiles || res == R.drawable.msg_copy
                || res == R.drawable.nebula_settings_ai || res == R.drawable.nebula_settings_text_tools) {
            return new int[]{0xFFAD6FFA, 0xFF7A45EE};
        }
        if (res == R.drawable.msg_translate || res == R.drawable.msg_language || res == R.drawable.nebula_cupertino_globe) {
            return new int[]{0xFF4F8FF7, 0xFF2D65DE};
        }
        if (res == R.drawable.msg_voicechat || res == R.drawable.msg_voice_unmuted
                || res == R.drawable.msg_filled_data_music || res == R.drawable.msg_played) {
            return new int[]{0xFFD956B8, 0xFFA7328E};
        }
        if (res == R.drawable.msg_videocall || res == R.drawable.msg_camera || res == R.drawable.msg_gallery || res == R.drawable.msg_photos) {
            return new int[]{0xFFEC4D8E, 0xFFC62666};
        }
        if (res == R.drawable.msg_secret || res == R.drawable.msg_permissions
                || res == R.drawable.nebula_settings_privacy || res == R.drawable.nebula_settings_chat_lock) {
            return new int[]{0xFF3BC2EB, 0xFF1992C9};
        }
        if (res == R.drawable.nebula_link_shield || res == R.drawable.msg_link || res == R.drawable.nebula_settings_link) {
            return new int[]{0xFF5594FA, 0xFF3264E2};
        }
        if (res == R.drawable.msg_openprofile || res == R.drawable.settings_account
                || res == R.drawable.msg_contacts || res == R.drawable.nebula_settings_profile) {
            return new int[]{0xFF7E82F9, 0xFF5559E2};
        }
        if (res == R.drawable.msg_bots || res == R.drawable.msg_retry) {
            return new int[]{0xFF29C2D4, 0xFF128EA8};
        }
        if (res == R.drawable.msg_recent || res == R.drawable.msg_calendar || res == R.drawable.nebula_settings_tasks) {
            return new int[]{0xFFF26386, 0xFFD23862};
        }
        if (res == R.drawable.msg_saved || res == R.drawable.msg_pin || res == R.drawable.files_folder
                || res == R.drawable.nebula_settings_sync || res == R.drawable.nebula_settings_saved) {
            return new int[]{0xFFFA983A, 0xFFE06F1A};
        }
        if (res == R.drawable.msg_info || res == R.drawable.nebula_settings_about || res == R.drawable.nebula_settings_support) {
            return new int[]{0xFFD84171, 0xFFA82452};
        }
        if (res == R.drawable.msg_channel || res == R.drawable.msg_share || res == R.drawable.msg_forward) {
            return new int[]{0xFF42A8F5, 0xFF207DD6};
        }
        if (res == R.drawable.msg_speed || res == R.drawable.msg_stats) {
            return new int[]{0xFF30D19B, 0xFF18A46D};
        }
        if (res == R.drawable.msg_notifications) {
            return new int[]{0xFFF5A623, 0xFFDF7C12};
        }
        if (res == R.drawable.msg_delete || res == R.drawable.delete || res == R.drawable.msg_clearcache || res == R.drawable.msg_report) {
            return new int[]{0xFFEF5350, 0xFFC62828};
        }
        if (res == R.drawable.msg_calls) {
            return new int[]{0xFF34C759, 0xFF1E9B42};
        }
        return new int[]{0xFF5A8CF6, 0xFF3864DC};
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
