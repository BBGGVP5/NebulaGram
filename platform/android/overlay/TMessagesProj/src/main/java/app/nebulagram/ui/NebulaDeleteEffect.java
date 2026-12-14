package app.nebulagram.ui;

import android.content.SharedPreferences;

import android.view.View;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.ui.Cells.ChatMessageCell;

/** Prefer Telegram's GPU dissolve; the lightweight fallback never samples message content. */
public final class NebulaDeleteEffect {
    private static final String PREFS = "nebulagram";
    private static final String KEY = "delete_effect";

    /** Сообщение просто пропадает. */
    public static final int NONE = 0;
    /** Рассыпается в пыль. */
    public static final int DUST = 1;

    private NebulaDeleteEffect() { }

    public static int style() {
        return prefs().getInt(KEY, DUST) == NONE ? NONE : DUST;
    }

    public static void setStyle(int value) {
        prefs().edit().putInt(KEY, value == NONE ? NONE : DUST).apply();
    }

    public static boolean enabled() {
        return style() == DUST && !NebulaShapeProgress.reducedMotion();
    }

    public static boolean dust(boolean liteModeAllows) {
        if (NebulaShapeProgress.reducedMotion()) return false;
        switch (style()) {
            case NONE: return false;
            case DUST: return true;
            default: return liteModeAllows;
        }
    }

    /** Called only for a removed holder Telegram marked for dissolve, not generic list changes. */
    public static boolean fallback(ChatMessageCell cell) {
        if (!enabled() || !(cell.getParent() instanceof View) || !cell.isShown() || !cell.isAttachedToWindow()) return false;
        View list = (View) cell.getParent();
        float x = cell.getX() - list.getScrollX();
        float y = cell.getY() - list.getScrollY();
        float left = Math.max(0, x + cell.getBackgroundDrawableLeft());
        float top = Math.max(0, y + cell.getBackgroundDrawableTop());
        float right = Math.min(list.getWidth(), x + cell.getBackgroundDrawableRight());
        float bottom = Math.min(list.getHeight(), y + cell.getBackgroundDrawableBottom());
        if (left >= right || top >= bottom) return false;
        return new NebulaParticleBurst(list).bubble(left, top, right, bottom, NebulaTheme.of(cell.getContext()).primary());
    }

    public static String title() {
        return style() == NONE ? NebulaText.text("Нет", "None")
                : NebulaText.text("Пыль", "Dust");
    }

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences(PREFS, 0);
    }
}
