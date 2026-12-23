package app.nebulagram.ui;

import android.content.SharedPreferences;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.ui.MainTabsLayout;
import org.telegram.ui.Components.glass.GlassTabView;

import java.util.Arrays;

/** Preferences for Telegram's native tabs and overflow navigation. */
public final class NebulaBottomBar {
    private static final String KEY_ENABLED = "bottom_bar";
    private static final String KEY_TAB_ORDER = "bottom_bar_order";
    public static final String TAB_NEWS = "news";
    public static final String TAB_CHATS = "chats";
    public static final String TAB_CONTACTS = "contacts";
    public static final String TAB_SETTINGS = "settings";
    public static final String TAB_PROFILE = "profile";
    private static final String[] DEFAULT_TAB_ORDER = {
            TAB_NEWS, TAB_CHATS, TAB_CONTACTS, TAB_SETTINGS, TAB_PROFILE
    };
    private static final String[] LEGACY_TAB_ORDER = {
            TAB_CHATS, TAB_CONTACTS, TAB_SETTINGS, TAB_PROFILE
    };

    private NebulaBottomBar() { }

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences("nebulagram", 0);
    }

    public static boolean enabled() {
        return prefs().getBoolean(KEY_ENABLED, true);
    }

    public static void setEnabled(boolean value) {
        prefs().edit().putBoolean(KEY_ENABLED, value).apply();
    }

    /** Calls share the settings slot in Telegram. Keep settings reachable in every layout. */
    public static boolean settingsInOverflow(boolean callsTabVisible) {
        return !enabled() || !tabEnabled(TAB_SETTINGS) || callsTabVisible;
    }

    /** Keep the account photo on Settings only when there is no separate Profile tab. */
    public static boolean settingsUsesAvatar(boolean hasPhoto) {
        return hasPhoto && !tabEnabled(TAB_PROFILE);
    }

    public static boolean tabEnabled(String tab) {
        if (TAB_CHATS.equals(tab)) {
            return true;
        }
        return prefs().getBoolean("bottom_bar_" + tab, true);
    }

    public static void setTabEnabled(String tab, boolean value) {
        if (TAB_CHATS.equals(tab)) {
            return;
        }
        prefs().edit().putBoolean("bottom_bar_" + tab, value).apply();
    }

    /** Ordered logical tabs. News/Contacts and Settings/Calls share their pager slots. */
    public static String[] tabOrder() {
        String raw = prefs().getString(KEY_TAB_ORDER, "");
        String[] order = raw.isEmpty() ? new String[0] : raw.split(",");
        if (validOrder(order)) {
            return order;
        }
        // Migrate pre-13.4.3 4-tab orders by prepending News without losing the user's order.
        if (validOrderFor(order, LEGACY_TAB_ORDER)) {
            String[] migrated = new String[DEFAULT_TAB_ORDER.length];
            migrated[0] = TAB_NEWS;
            System.arraycopy(order, 0, migrated, 1, order.length);
            return migrated;
        }
        return DEFAULT_TAB_ORDER.clone();
    }

    public static void setTabOrder(String[] order) {
        if (!validOrder(order)) {
            return;
        }
        prefs().edit().putString(KEY_TAB_ORDER, android.text.TextUtils.join(",", order)).apply();
    }

    public static void moveTab(int from, int to) {
        String[] order = tabOrder();
        if (from < 0 || from >= order.length || to < 0 || to >= order.length || from == to) {
            return;
        }
        String moving = order[from];
        if (from < to) {
            System.arraycopy(order, from + 1, order, from, to - from);
        } else {
            System.arraycopy(order, to, order, to + 1, from - to);
        }
        order[to] = moving;
        setTabOrder(order);
    }

    private static boolean validOrder(String[] order) {
        return validOrderFor(order, DEFAULT_TAB_ORDER);
    }

    private static boolean validOrderFor(String[] order, String[] expectedOrder) {
        if (order == null || order.length != expectedOrder.length) {
            return false;
        }
        String[] sorted = order.clone();
        String[] expected = expectedOrder.clone();
        Arrays.sort(sorted);
        Arrays.sort(expected);
        return Arrays.equals(sorted, expected);
    }

    private static final String KEY_TAB_LABELS = "tab_labels";
    private static final String KEY_BAR_SCALE = "bottom_bar_scale";
    public static final int MIN_BAR_SCALE = 80;
    public static final int MAX_BAR_SCALE = 135;

    public static int barScalePercent() {
        return clampBarScale(prefs().getInt(KEY_BAR_SCALE, 100));
    }

    public static void setBarScalePercent(int percent) {
        prefs().edit().putInt(KEY_BAR_SCALE, clampBarScale(percent)).apply();
    }

    public static int clampBarScale(int percent) {
        return Math.max(MIN_BAR_SCALE, Math.min(MAX_BAR_SCALE, percent));
    }

    public static float barScale() {
        return barScalePercent() / 100f;
    }

    public static int barHeightDp(int percent) {
        return Math.round(56f * (clampBarScale(percent) / 100f));
    }

    public static int barHeightDp() {
        return barHeightDp(barScalePercent());
    }

    public static int barHeightWithMarginsDp() {
        return barHeightDp() + 16;
    }

    public static int barMaxWidthDp(int percent) {
        return Math.round(328f * (clampBarScale(percent) / 100f));
    }

    public static int barMaxWidthDp() {
        return barMaxWidthDp(barScalePercent());
    }

    /** Показывать ли подписи под значками вкладок. */
    public static boolean tabLabels() {
        try {
            return prefs().getBoolean(KEY_TAB_LABELS, true);
        } catch (Throwable e) {
            return true;
        }
    }

    public static void setTabLabels(boolean value) {
        prefs().edit().putBoolean(KEY_TAB_LABELS, value).apply();
    }

    public static boolean compact() {
        return prefs().getBoolean("compact_bottom_bar", false);
    }

    public static void setCompact(boolean value) {
        prefs().edit().putBoolean("compact_bottom_bar", value).apply();
    }

    /** Labels can grow beyond this minimum; touch targets stay at least 72 dp wide. */
    public static int minimumTabsWidth(int visibleCount) {
        return compact() ? Math.min(320, Math.max(1, visibleCount) * 72) : 320;
    }

    /**
     * Прячет подпись вкладки и ставит значок по центру.
     *
     * <p>Без подписи значок остаётся прижатым к верху и висит над пустотой:
     * место под текст в разметке никуда не девается. Поэтому мало скрыть
     * TextView — надо переопустить и сам значок.
     */
    public static void applyTabLabel(android.view.View icon, android.view.View label) {
        if (label == null) {
            return;
        }
        boolean show = tabLabels();
        label.setVisibility(show ? android.view.View.VISIBLE : android.view.View.GONE);
        if (icon != null && icon.getLayoutParams() instanceof android.widget.FrameLayout.LayoutParams) {
            android.widget.FrameLayout.LayoutParams params =
                    (android.widget.FrameLayout.LayoutParams) icon.getLayoutParams();
            // Без подписи значок встаёт по центру, с подписью — под верх, как
            // задумано в Telegram. Возврат важен не меньше скрытия: иначе
            // включить подписи обратно означало бы перезапуск.
            params.gravity = show
                    ? (android.view.Gravity.CENTER_HORIZONTAL | android.view.Gravity.TOP)
                    : android.view.Gravity.CENTER;
            params.topMargin = show ? AndroidUtilities.dp(4) : 0;
            icon.setLayoutParams(params);
        }
    }

    /** Последняя позиция, на которой мы законно остановились. */
    private static int lastPosition;

    /** Доступна ли страница пейджера: у скрытой вкладки нет кнопки. */
    public static boolean positionEnabled(int position) {
        return positionEnabled(position, false);
    }

    public static boolean positionEnabled(int position, boolean newsTabShown) {
        if (!enabled()) {
            return true; // без панели скрывать нечего
        }
        if (newsTabShown) {
            switch (position) {
                case 0:
                    return tabEnabled(TAB_NEWS);
                case 1:
                    return true; // Чаты
                case 2:
                    return tabEnabled(TAB_SETTINGS);
                case 3:
                    return tabEnabled(TAB_PROFILE);
                default:
                    return true;
            }
        }
        switch (position) {
            case 0:
                return true; // Чаты
            case 1:
                return tabEnabled(TAB_CONTACTS);
            case 2:
                return tabEnabled(TAB_SETTINGS);
            case 3:
                return tabEnabled(TAB_PROFILE);
            default:
                return true;
        }
    }

    /** Target for a swipe, skipping pages whose bottom tabs are hidden. */
    public static int nextEnabledPosition(int current, boolean forward) {
        return nextEnabledPosition(current, forward, false);
    }

    public static int nextEnabledPosition(int current, boolean forward, boolean newsTabShown) {
        int direction = forward ? 1 : -1;
        for (int position = current + direction; position >= 0 && position <= 3;
             position += direction) {
            if (positionEnabled(position, newsTabShown)) {
                return position;
            }
        }
        return forward ? 4 : -1;
    }

    /**
     * Куда доехать, если свайп остановился на скрытой вкладке.
     *
     * <p>Запрещать свайп нельзя: скрытые «Контакты» стоят посередине и
     * отрезали бы всё, что за ними. Поэтому пропускаем страницу — едем дальше
     * в ту же сторону до первой включённой, а если её нет, возвращаемся туда,
     * откуда пришли (или в Чаты, если прежняя позиция тоже скрыта).
     *
     * @return позиция, на которую нужно доехать, или -1, если всё в порядке
     */
    public static int redirectPosition(int landed) {
        return redirectPosition(landed, false);
    }

    public static int redirectPosition(int landed, boolean newsTabShown) {
        if (positionEnabled(landed, newsTabShown)) {
            lastPosition = landed;
            return -1;
        }
        int direction = landed >= lastPosition ? 1 : -1;
        for (int position = landed + direction; position >= 0 && position <= 3; position += direction) {
            if (positionEnabled(position, newsTabShown)) {
                lastPosition = position;
                return position;
            }
        }
        int fallback = positionEnabled(lastPosition, newsTabShown) ? lastPosition : (newsTabShown ? 1 : 0);
        lastPosition = fallback;
        return fallback;
    }

    // Ограничение свайпов убрано намеренно.
    //
    // Скрытая вкладка убирает кнопку, но страница остаётся в пейджере, а
    // перепрыгнуть через неё он не умеет. Пока запрет стоял, скрытые
    // «Контакты» на позиции 1 отрезали и всё, что за ними: свайпы пропадали
    // целиком. Свободный свайп с кнопкой-невидимкой честнее запрета,
    // который ломает жест до соседних экранов.

    /** Legacy 5-tab entry point; delegates to the 13.4.3 6-tab layout. */
    public static void applyTabs(MainTabsLayout layout, GlassTabView[] tabs,
                                 boolean callsVisible, boolean animated) {
        applyTabs(layout, tabs, false, callsVisible, animated);
    }

    /**
     * Native 13.4.3 indices:
     * 0 = INDEX_CHATS, 1 = INDEX_NEWS, 2 = INDEX_CONTACTS,
     * 3 = INDEX_SETTINGS, 4 = INDEX_CALLS, 5 = INDEX_PROFILE.
     */
    public static void applyTabs(MainTabsLayout layout, GlassTabView[] tabs,
                                 boolean newsTabShown, boolean callsVisible, boolean animated) {
        if (layout == null || tabs == null || tabs.length < 5) {
            return;
        }
        final boolean hasNewsSlot = tabs.length >= 6;
        final int idxChats = 0;
        final int idxNews = hasNewsSlot ? 1 : -1;
        final int idxContacts = hasNewsSlot ? 2 : 1;
        final int idxSettings = hasNewsSlot ? 3 : 2;
        final int idxCalls = hasNewsSlot ? 4 : 3;
        final int idxProfile = hasNewsSlot ? 5 : 4;

        // Reorder the real native views. Their click handlers keep the pager
        // destinations intact, while the bar follows the organizer.
        for (String tab : tabOrder()) {
            if (TAB_NEWS.equals(tab) && idxNews >= 0) {
                layout.bringChildToFront(tabs[idxNews]);
            } else if (TAB_CHATS.equals(tab)) {
                layout.bringChildToFront(tabs[idxChats]);
            } else if (TAB_CONTACTS.equals(tab)) {
                layout.bringChildToFront(tabs[idxContacts]);
            } else if (TAB_SETTINGS.equals(tab)) {
                layout.bringChildToFront(tabs[idxSettings]);
                layout.bringChildToFront(tabs[idxCalls]);
            } else if (TAB_PROFILE.equals(tab)) {
                layout.bringChildToFront(tabs[idxProfile]);
            }
        }
        // Подписи применяем здесь же: экран настроек вызывает обновление при
        // возврате в чаты, и перезапуск приложения не нужен.
        for (GlassTabView tab : tabs) {
            if (tab != null) {
                tab.nebulaApplyLabel();
            }
        }
        final boolean showNews = hasNewsSlot && newsTabShown && tabEnabled(TAB_NEWS);
        final boolean showContacts = !showNews && !newsTabShown && tabEnabled(TAB_CONTACTS);
        final boolean effectiveCalls = !newsTabShown && callsVisible;

        layout.setViewVisible(tabs[idxChats], true, animated);
        if (idxNews >= 0) {
            layout.setViewVisible(tabs[idxNews], showNews, animated);
        }
        layout.setViewVisible(tabs[idxContacts], showContacts, animated);
        layout.setViewVisible(tabs[idxSettings], tabEnabled(TAB_SETTINGS) && !effectiveCalls, animated);
        layout.setViewVisible(tabs[idxCalls], tabEnabled(TAB_SETTINGS) && effectiveCalls, animated);
        layout.setViewVisible(tabs[idxProfile], tabEnabled(TAB_PROFILE), animated);
        layout.requestLayout();
    }
}
