package app.nebulagram.ui;

import android.content.SharedPreferences;
import org.telegram.messenger.ApplicationLoader;

/** Music player and document viewer choices. Network lookups stay off until the user enables them. */
public final class NebulaMediaPreferences {
    private NebulaMediaPreferences() { }
    public static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences("nebula_media_settings", 0);
    }
    public static boolean expressivePlayer() { return prefs().getBoolean("expressive_player", true); }
    public static boolean lyrics() { return prefs().getBoolean("player_lyrics", false); }
    public static boolean appleCovers() { return prefs().getBoolean("player_apple_covers", playerStyle() != STYLE_NOW); }
    /** Вид своего плеера: 0 — Material 3 Expressive, 1 — Apple Music, 2 — Студия. */
    public static final int STYLE_EXPRESSIVE = 0, STYLE_APPLE = 1, STYLE_LYRICS = 2, STYLE_NOW = 3;
    public static int playerStyle() { return Math.max(0, Math.min(STYLE_NOW, prefs().getInt("player_style", STYLE_NOW))); }
    public static void setPlayerStyle(int value) { prefs().edit().putInt("player_style", value).apply(); }
    /** Enhanced-LRC word highlight, background vocals and duet sides. */
    public static boolean wordSync() { return prefs().getBoolean("player_word_sync", false); }
    /** A Latin reading under lines in other scripts (Android 10+). */
    public static boolean transliteration() { return prefs().getBoolean("player_transliteration", false); }
    /** A translation under each line, through the web translator chosen for chats. */
    public static boolean lyricsTranslation() { return prefs().getBoolean("player_translation", false); }
    /** The moving blurred cover behind the Expressive player (the Apple style always has it). */
    public static boolean liveBackground() { return prefs().getBoolean("player_live_background", false); }
    public static int lyricsSource() { return prefs().getInt("player_lyrics_source", NebulaLyricsSources.LRCLIB); }
    public static void setLyricsSource(int value) { prefs().edit().putInt("player_lyrics_source", value).apply(); }
    public static int lyricMotion() { return Math.max(0, Math.min(3, prefs().getInt("lyric_motion", 1))); }
    public static boolean queueMotion() { return prefs().getBoolean("queue_motion", true); }
    // Preserve the older live-background preference until a specific backdrop is chosen.
    public static int playerBackground() {
        int fallback = playerStyle() == STYLE_LYRICS ? 1 : playerStyle() == STYLE_APPLE || liveBackground() ? 1 : 0;
        return Math.max(0, Math.min(3, prefs().getInt("player_background", fallback)));
    }
    public static boolean pdfViewer() { return prefs().getBoolean("pdf_viewer", true); }
    public static boolean svgViewer() { return prefs().getBoolean("svg_viewer", false); }
    public static void set(String key, boolean value) { prefs().edit().putBoolean(key, value).apply(); }
}
