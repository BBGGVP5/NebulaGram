package app.nebulagram.ui;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.ActionBarMenuItem;
import org.telegram.ui.Components.AvatarDrawable;

/** Geometry and layout selection for conversation headers. */
public final class NebulaChatStyle {
    private NebulaChatStyle() { }

    /** Share the search/action-mode animation instead of appearing on its final frame. */
    public static int avatarBackdropAlpha(float search, float actionMode, float avatarAlpha) {
        float visibility = 1f - Math.max(0f, Math.min(1f, Math.max(search, actionMode)));
        return Math.round(255f * visibility * Math.max(0f, Math.min(1f, avatarAlpha)));
    }

    /** Outer blur bounds; 6dp of drawable padding surrounds each visible surface. */
    public static int headerWidth(int barWidth, int textWidth) {
        if (!NebulaAppearance.chatHeader()) return Math.max(0, barWidth - NebulaHeaderCounter.backWidth() - AndroidUtilities.dp(58));
        if (!NebulaAppearance.adaptiveHeader()) return Math.max(0, barWidth - NebulaHeaderCounter.backWidth() - AndroidUtilities.dp(70));
        // The text viewport subtracts 40dp. Leave room for subpixel glyph
        // rounding and keep a comfortable tap target for short names.
        int shortTitle = Math.max(AndroidUtilities.dp(136), AndroidUtilities.dp(116) + textWidth / 2);
        return Math.max(0, Math.min(Math.max(shortTitle, textWidth + AndroidUtilities.dp(44)),
                barWidth - NebulaHeaderCounter.backWidth() - AndroidUtilities.dp(70)));
    }

    public static int headerLeft(int barWidth, int headerWidth) {
        return NebulaAppearance.chatHeader() && NebulaAppearance.centeredHeader()
                ? Math.max(NebulaHeaderCounter.backWidth(), (barWidth - headerWidth) / 2) : NebulaHeaderCounter.backWidth();
    }

    public static int headerTextLeft(int containerWidth, int capsuleWidth, int textWidth) {
        if (!NebulaAppearance.chatHeader()) return NebulaHeaderCounter.backWidth() + AndroidUtilities.dp(54);
        return headerLeft(containerWidth + AndroidUtilities.dp(12), capsuleWidth)
                - AndroidUtilities.dp(12) / 2 + (capsuleWidth - textWidth) / 2;
    }

    /** Material always uses a leading avatar. NebulaGram also supports a floating title. */
    public static void header(ActionBar bar, boolean normalChat, boolean savedMessages) {
        if (bar != null) {
            // The native leading layout already keeps the unread badge and overflow
            // separate from the avatar. Never send avatar taps to overflow in Material.
            boolean material = normalChat && NebulaExpressive.enabled();
            boolean adaptive = normalChat && !material && NebulaAppearance.chatHeader();
            bar.setNebulaClassicSavedHeader(material || (normalChat && savedMessages && !adaptive));
            boolean enabled = normalChat && !material && (!savedMessages || adaptive);
            bar.setNebulaFloatingChatHeader(enabled, adaptive, false);
        }
    }

    /**
     * Saved Messages keeps its search and menu behaviour, but the menu's
     * visible affordance is the familiar bookmark mark rather than dots.
     */
    public static void savedMessagesMenuIcon(ActionBarMenuItem item, boolean savedMessages) {
        // Saved Messages uses Telegram's native header and overflow icon.
    }

    private static final class SizedDrawable extends Drawable {
        private final Drawable drawable;
        private final int size;

        SizedDrawable(Drawable drawable, int size) {
            this.drawable = drawable;
            this.size = size;
        }

        @Override
        public void draw(Canvas canvas) {
            drawable.setBounds(getBounds());
            drawable.draw(canvas);
        }

        @Override public void setAlpha(int alpha) { drawable.setAlpha(alpha); }
        @Override public void setColorFilter(ColorFilter colorFilter) { drawable.setColorFilter(colorFilter); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        @Override public int getIntrinsicWidth() { return size; }
        @Override public int getIntrinsicHeight() { return size; }
    }
}
