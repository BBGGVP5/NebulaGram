package app.nebulagram.ui;

import android.content.SharedPreferences;

import android.view.View;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.ui.Cells.ChatMessageCell;

/** Stable preferences; only the original dust option requests the native GPU path. */
public final class NebulaDeleteEffect {
    private static final String PREFS = "nebulagram";
    private static final String KEY = "delete_effect";

    /** Сообщение просто пропадает. */
    public static final int NONE = 0;
    /** Рассыпается в пыль. */
    public static final int DUST = 1;
    public static final int DISSOLVE = 2;
    public static final int COLLAPSE = 3;
    public static final int BIN = 4;

    private NebulaDeleteEffect() { }

    static int normalize(int value) {
        return value >= NONE && value <= BIN ? value : DUST;
    }

    public static int style() {
        return normalize(prefs().getInt(KEY, DUST));
    }

    public static void setStyle(int value) {
        prefs().edit().putInt(KEY, normalize(value)).apply();
    }

    public static boolean enabled() {
        return style() != NONE && !NebulaShapeProgress.reducedMotion();
    }

    public static boolean dust(boolean liteModeAllows) {
        if (NebulaShapeProgress.reducedMotion()) return false;
        switch (style()) {
            case NONE: case DISSOLVE: case COLLAPSE: case BIN: return false;
            case DUST: return true;
            default: return liteModeAllows;
        }
    }

    /** Called only for a removed holder Telegram marked for dissolve, not generic list changes. */
    public static boolean fallback(ChatMessageCell cell) {
        if (style() != DUST || !enabled() || !(cell.getParent() instanceof View) || !cell.isShown() || !cell.isAttachedToWindow()) return false;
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

    public static String title() { return label(style()); }

    static String label(int style) {
        switch (style) {
            case NONE: return NebulaText.text("Нет", "None");
            case DISSOLVE: return NebulaText.text("Растворение", "Dissolve");
            case BIN: return NebulaText.text("В корзину", "Into the bin");
            case COLLAPSE: return NebulaText.text("Схлопывание", "Collapse");
            default: return NebulaText.text("Пыль", "Dust");
        }
    }

    static String[] options() {
        return new String[]{label(NONE), label(DUST), label(DISSOLVE), label(COLLAPSE), label(BIN)};
    }

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences(PREFS, 0);
    }
}
