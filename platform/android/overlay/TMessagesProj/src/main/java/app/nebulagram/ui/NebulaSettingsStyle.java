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
 * <p>Follows the user's actually installed Telegram theme directly
 * ({@link Theme#key_windowBackgroundGray}, {@link Theme#key_windowBackgroundWhite},
 * {@link Theme#key_windowBackgroundWhiteBlueHeader}) so NebulaGram settings
 * match native Telegram Settings screens under any light, dark, AMOLED, Monet,
 * or custom theme without overriding the user's palette.
 */
public final class NebulaSettingsStyle {
    private NebulaSettingsStyle() { }

    public static int accent(Context context) {
        return NebulaExpressive.accent(context) | 0xFF000000;
    }

    /** Page background directly following the active Telegram theme. */
    public static int basePageColor(Context context) {
        NebulaTheme theme = NebulaTheme.of(context);
        return theme.surface() | 0xFF000000;
    }

    /** ActionBar and top area background matching the page cleanly. */
    public static int topPageColor(Context context) {
        return NebulaExpressive.enabled() ? NebulaExpressive.bar(context) : basePageColor(context);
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

    /** Clean elevated card fill directly following the installed Telegram theme. */
    public static int cardFillColor(Context context) {
        NebulaTheme theme = NebulaTheme.of(context);
        int container = theme.surfaceContainer() | 0xFF000000;
        int page = basePageColor(context);
        if (NebulaExpressive.enabled()) {
            return NebulaExpressive.surface(context);
        }
        if (container == page) {
            // Only if a custom theme sets windowBackgroundWhite == windowBackgroundGray,
            // nudge cards neutrally toward the theme's own foreground so cards stay legible
            // without injecting any foreign hue.
            return ColorUtils.blendARGB(page, theme.onSurface() | 0xFF000000, theme.isDark() ? 0.055f : 0.035f) | 0xFF000000;
        }
        return container;
    }

    /** Subtle hairline border only when cards and page are very close in luminance. */
    public static int cardStrokeColor(Context context) {
        if (NebulaExpressive.enabled()) return ColorUtils.setAlphaComponent(NebulaTheme.of(context).onSurface(), 22);
        NebulaTheme theme = NebulaTheme.of(context);
        int page = basePageColor(context);
        int card = cardFillColor(context);
        boolean close = ColorUtils.calculateContrast(card, page) < 1.12;
        if (theme.isDark()) {
            return ColorUtils.setAlphaComponent(theme.onSurface(), close ? 20 : (NebulaGlass.highlights() ? 12 : 6));
        }
        return close ? ColorUtils.setAlphaComponent(theme.outline(), 22) : Color.TRANSPARENT;
    }

    /** Rounded themed card background honoring NebulaShape. */
    public static GradientDrawable cardBackground(Context context, float radiusDp) {
        return cardBackgroundPx(context, NebulaShape.radius(radiusDp));
    }

    /** Perfect circular header button background (40dp) centered inside non-square ActionBar slots. */
    public static android.graphics.drawable.Drawable headerCircleBackground(Context context) {
        int fill = cardFillColor(context);
        int rippleColor = NebulaTheme.stateLayer(NebulaTheme.of(context).onSurface(), .12f);
        GradientDrawable circle = NebulaLens.control(fill, 20);
        circle.setShape(GradientDrawable.OVAL);
        int diameter = AndroidUtilities.dp(40);
        int margin = AndroidUtilities.dp(4);
        android.graphics.drawable.RippleDrawable ripple = new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(rippleColor), circle, null);
        // RippleDrawable also reads getBounds() when rebuilding its mask. Insetting
        // only its onBoundsChange argument still lets it fill the rectangular slot.
        // Set real child bounds, keeping the whole 54dp action target clickable.
        return new android.graphics.drawable.InsetDrawable(ripple, 0) {
            @Override protected void onBoundsChange(android.graphics.Rect bounds) {
                int side = Math.min(diameter, Math.max(0, Math.min(bounds.width() - margin * 2, bounds.height() - margin * 2)));
                int cx = bounds.centerX();
                int cy = bounds.centerY();
                int half = side / 2;
                super.onBoundsChange(new android.graphics.Rect(cx - half, cy - half, cx - half + side, cy - half + side));
            }
        };
    }

    /** Rounded themed card background with an already-computed pixel radius. */
    public static GradientDrawable cardBackgroundPx(Context context, int radiusPx) {
        GradientDrawable background = new GradientDrawable();
        background.setCornerRadius(radiusPx);
        int fill = cardFillColor(context);
        if (NebulaSectionGlass.enabled()) {
            NebulaTheme theme = NebulaTheme.of(context);
            int tint = NebulaSectionGlass.sectionTint(basePageColor(context), fill, theme.isDark());
            int edge = ColorUtils.blendARGB(tint, theme.onSurface(), theme.isDark() ? .07f : .035f);
            background.setOrientation(GradientDrawable.Orientation.TOP_BOTTOM);
            background.setColors(new int[] {ColorUtils.setAlphaComponent(edge, 192), ColorUtils.setAlphaComponent(tint, 150)});
        } else {
            background.setColor(fill);
        }
        int stroke = cardStrokeColor(context);
        if (Color.alpha(stroke) > 0) {
            background.setStroke(Math.max(1, AndroidUtilities.dp(0.5f)), stroke);
        }
        return background;
    }

    /** Clean rounded search field surface matching the active theme, with optional focus highlight. */
    public static GradientDrawable searchBackground(Context context) {
        return searchBackground(context, false);
    }

    /** Clean rounded search field surface with an accent border when focused. */
    public static GradientDrawable searchBackground(Context context, boolean focused) {
        GradientDrawable background = NebulaLens.control(cardFillColor(context), 22);
        background.setCornerRadius(NebulaShape.radius(22));
        if (focused) {
            background.setStroke(Math.max(1, AndroidUtilities.dp(1.25f)),
                    ColorUtils.setAlphaComponent(accent(context), 150));
        } else {
            int stroke = cardStrokeColor(context);
            if (Color.alpha(stroke) > 0) {
                background.setStroke(Math.max(1, AndroidUtilities.dp(0.5f)), stroke);
            }
        }
        return background;
    }

    /** Section header colour directly matching native Telegram Settings section headers. */
    public static int headerTextColor(Context context) {
        NebulaTheme theme = NebulaTheme.of(context);
        int header = Theme.getActiveTheme() != null
                ? (Theme.getColor(Theme.key_windowBackgroundWhiteBlueHeader) | 0xFF000000)
                : accent(context);
        final int background = cardFillColor(context) | 0xFF000000;
        if (ColorUtils.calculateContrast(header, background) < 2.8) {
            int primary = accent(context);
            return ColorUtils.calculateContrast(primary, background) >= 2.8
                    ? primary : theme.onSurfaceVariant();
        }
        return header;
    }

    public static void applyPageBackground(View view) {
        if (view == null) return;
        if (view instanceof NebulaSettingsLayout) {
            ((NebulaSettingsLayout) view).refreshPageChrome();
        } else if (NebulaSectionGlass.enabled()) {
            NebulaSectionGlass.applyNebulaBackdrop(view);
        } else {
            view.setBackgroundColor(basePageColor(view.getContext()));
        }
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
        if (NebulaExpressive.enabled() && NebulaExpressive.vector()) {
            NebulaExpressive.badge(icon, startColor);
            return;
        }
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
        if (res == R.drawable.msg_customize || res == R.drawable.nebula_settings_appearance
                || res == R.drawable.msg_msgbubble || res == R.drawable.nebula_settings_messages
                || res == R.drawable.nebula_settings_chat_lock) {
            return new int[]{0xFF30D19B, 0xFF18A46D};
        }
        if (res == R.drawable.msg_theme) {
            return new int[]{0xFF36CBEF, 0xFF148FD6};
        }
        if (res == R.drawable.nebula_settings_app_icon) {
            return new int[]{0xFF4E9AF8, 0xFF2464E0};
        }
        if (res == R.drawable.nebula_cupertino_photo) {
            return new int[]{0xFFB06DFA, 0xFF7C42EC};
        }
        if (res == R.drawable.nebula_cupertino_person) {
            return new int[]{0xFFF56A89, 0xFFD43860};
        }
        if (res == R.drawable.msg_palette || res == R.drawable.msg_photo_settings) {
            return new int[]{0xFFFBA632, 0xFFE27314};
        }
        if (res == R.drawable.msg_discussion || res == R.drawable.msg_discuss || res == R.drawable.nebula_settings_chat) {
            return new int[]{0xFFFBC130, 0xFFEA8A10};
        }
        if (res == R.drawable.menu_reply || res == R.drawable.msg_instant) {
            return new int[]{0xFFFA8A3A, 0xFFDF5C18};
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
        if (res == R.drawable.msg_filled_data_music || res == R.drawable.msg_played || res == R.drawable.msg_link2) {
            return new int[]{0xFF29C2D4, 0xFF128EA8};
        }
        if (res == R.drawable.msg_fave) {
            return new int[]{0xFF30D19B, 0xFF18A46D};
        }
        if (res == R.drawable.msg_voicechat || res == R.drawable.msg_voice_unmuted || res == R.drawable.msg_pin) {
            return new int[]{0xFFD956B8, 0xFFA7328E};
        }
        if (res == R.drawable.msg_videocall || res == R.drawable.msg_camera || res == R.drawable.msg_gallery || res == R.drawable.msg_photos) {
            return new int[]{0xFFEC4D8E, 0xFFC62666};
        }
        if (res == R.drawable.msg_secret || res == R.drawable.msg_permissions || res == R.drawable.nebula_settings_privacy) {
            return new int[]{0xFF3BC2EB, 0xFF1992C9};
        }
        if (res == R.drawable.nebula_link_shield || res == R.drawable.msg_link || res == R.drawable.nebula_settings_link) {
            return new int[]{0xFF5594FA, 0xFF3264E2};
        }
        if (res == R.drawable.msg_openprofile || res == R.drawable.settings_account
                || res == R.drawable.msg_contacts || res == R.drawable.nebula_settings_profile
                || res == R.drawable.msg_speed) {
            return new int[]{0xFF7E82F9, 0xFF5559E2};
        }
        if (res == R.drawable.msg_bots || res == R.drawable.msg_retry) {
            return new int[]{0xFF29C2D4, 0xFF128EA8};
        }
        if (res == R.drawable.msg_recent || res == R.drawable.msg_calendar || res == R.drawable.nebula_settings_tasks) {
            return new int[]{0xFFF25C6E, 0xFFCF324A};
        }
        if (res == R.drawable.msg_saved || res == R.drawable.nebula_settings_saved) {
            return new int[]{0xFF4F8FF7, 0xFF2B62DE};
        }
        if (res == R.drawable.files_folder || res == R.drawable.nebula_settings_sync) {
            return new int[]{0xFFFA983A, 0xFFE06F1A};
        }
        if (res == R.drawable.msg_info || res == R.drawable.nebula_settings_about || res == R.drawable.nebula_settings_support) {
            return new int[]{0xFFD84171, 0xFFA82452};
        }
        if (res == R.drawable.msg_channel || res == R.drawable.msg_share || res == R.drawable.msg_forward) {
            return new int[]{0xFF42A8F5, 0xFF207DD6};
        }
        if (res == R.drawable.msg_stats) {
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
        h = h * 31 + (NebulaExpressive.enabled() ? 1 : 0);
        h = h * 31 + NebulaExpressive.palette();
        h = h * 31 + (NebulaExpressive.vector() ? 1 : 0);
        h = h * 31 + theme.surface();
        h = h * 31 + theme.surfaceContainer();
        h = h * 31 + theme.primary();
        h = h * 31 + (theme.isDark() ? 1 : 0);
        if (Theme.getActiveTheme() != null) {
            h = h * 31 + Theme.getColor(Theme.key_actionBarDefault);
            h = h * 31 + Theme.getColor(Theme.key_windowBackgroundWhiteBlueHeader);
            h = h * 31 + Theme.getColor(Theme.key_windowBackgroundWhiteBlackText);
        }
        h = h * 31 + (NebulaShape.separateRows() ? 1 : 0);
        h = h * 31 + NebulaShape.roundness();
        h = h * 31 + (NebulaShape.uniform() ? 1 : 0);
        h = h * 31 + NebulaShape.sectionGap();
        h = h * 31 + (NebulaShape.iosSections() ? 1 : 0);
        h = h * 31 + (NebulaAppearance.hideDividers() ? 1 : 0);
        h = h * 31 + NebulaGlass.revision();
        h = h * 31 + NebulaAppearance.switchStyle();
        h = h * 31 + (NebulaSectionGlass.enabled() ? 1 : 0);
        h = h * 31 + NebulaBrandPalette.current().ordinal();
        return h;
    }
}
