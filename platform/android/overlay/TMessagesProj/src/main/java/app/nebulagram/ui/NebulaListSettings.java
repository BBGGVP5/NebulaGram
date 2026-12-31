package app.nebulagram.ui;

import android.content.SharedPreferences;

import org.telegram.messenger.ApplicationLoader;

/** Cache only visual switches read for every row or scroll frame. Account and
 * privacy decisions always read their current values from the preferences. */
final class NebulaListSettings implements SharedPreferences.OnSharedPreferenceChangeListener {
    static final String CARDS = "chat_cards", DIVIDERS = "hide_dividers",
            EDGE = "edge_compression", BOTTOM = "folder_tabs_bottom";

    private static volatile NebulaListSettings instance;
    final SharedPreferences prefs;
    volatile boolean cards, hideDividers, edge, bottom;

    static NebulaListSettings get() {
        NebulaListSettings current = instance;
        return current != null ? current : init();
    }

    private static synchronized NebulaListSettings init() {
        if (instance == null) instance = new NebulaListSettings();
        return instance;
    }

    private NebulaListSettings() {
        prefs = ApplicationLoader.applicationContext.getSharedPreferences("nebulagram", 0);
        prefs.registerOnSharedPreferenceChangeListener(this);
        onSharedPreferenceChanged(prefs, null);
    }

    @Override public void onSharedPreferenceChanged(SharedPreferences p, String key) {
        if (key == null || CARDS.equals(key)) cards = p.getBoolean(CARDS, false);
        if (key == null || DIVIDERS.equals(key)) hideDividers = NebulaAppearance.readHideDividers(p);
        if (key == null || EDGE.equals(key)) edge = p.getBoolean(EDGE, false);
        if (key == null || BOTTOM.equals(key)) bottom = p.getBoolean(BOTTOM, false);
    }
}
