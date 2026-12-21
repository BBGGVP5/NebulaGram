package app.nebulagram.ui;

import org.telegram.messenger.MediaController;
import org.telegram.messenger.MessageObject;
import static app.nebulagram.ui.NebulaText.text;

/** Stable persisted ids. Labels are resolved on demand so changing language does not require a restart. */
enum NebulaPlayerOption {
    MINI("mini_style", 0, "Стиль мини-плеера|Капсула|Стандартный|Минимализм|Колода", "Mini player style|Capsule|Standard|Minimal|Deck"),
    BACK("mini_background", 1, "Фон мини-плеера|Стандартный|Цвет обложки|Сама обложка", "Mini player background|Default|Cover color|Artwork"),
    ART("mini_art", 0, "Форма обложки|Скруглённая|Круг|Скрыть", "Cover shape|Rounded|Circle|Hide"),
    EDGE("mini_edge", 3, "Скругление границ|Нет|Мягкое|Закруглённое|Круглое", "Corners|None|Soft|Rounded|Round"),
    PROGRESS("mini_progress", 2, "Индикатор прогресса|Нет|Линия внизу|Заливка фона|Кольцо на обложке", "Progress indicator|Off|Bottom line|Background fill|Cover ring"),
    COVER("full_art", 0, "Стиль обложки|Стандартный|Пластинка|Большой", "Artwork|Standard|Vinyl|Large"),
    WALL("player_background", 0, "Фон плеера|Оттенок|Обложка|Нет|Градиент", "Player background|Tint|Artwork|Plain|Gradient"),
    TITLE("full_title", 1, "Заголовок|Слева|По центру|Справа", "Title|Left|Center|Right"),
    QUEUE("full_queue", 0, "Очередь|Обычная|Расширенная", "Queue|Standard|Expanded"),
    PLAY("full_play", 2, "Кнопка воспроизведения|Круг|Квадрат|Чистый", "Play button|Circle|Square|Plain"),
    MINI_LEFT("mini_left", 0), MINI_RIGHT("mini_right", 1), FULL_LEFT("full_left", 0), FULL_RIGHT("full_right", 1), DOUBLE("art_double", 3);

    final String key;
    final int defaultValue;
    private final String ru, en;
    private final int count;
    NebulaPlayerOption(String key, int fallback, String ru, String en) {
        this.key = key; this.defaultValue = fallback; this.ru = ru; this.en = en; this.count = ru.split("[|]").length-1;
    }
    NebulaPlayerOption(String key, int fallback) {
        this(key, fallback, "Действие|Следующий|Предыдущий|Пауза или пуск|Лайк|Нет",
            "Action|Next|Previous|Pause or play|Like|None");
    }
    String title() { return text(ru, en).split("[|]", 2)[0]; }
    String[] choices() {
        String s = text(ru, en);
        return s.substring(s.indexOf('|') + 1).split("[|]");
    }
    int get() {
        if (this == WALL) return NebulaMediaPreferences.playerBackground();
        int i = NebulaMediaPreferences.prefs().getInt(key, defaultValue);
        return i < 0 || i >= count ? defaultValue : i;
    }
    void set(int i) {
        if (i >= 0 && i < count) NebulaMediaPreferences.prefs().edit().putInt(key, i).apply();
    }
    static boolean miniEnabled() { return NebulaMediaPreferences.prefs().getBoolean("mini_enabled", true); }
    static android.content.SharedPreferences favorites() {
        return org.telegram.messenger.ApplicationLoader.applicationContext.getSharedPreferences("nebula_music_likes",0);
    }
    static String favoriteKey(MessageObject track) {
        return "like_" + track.currentAccount + "_" + track.getDialogId() + "_" + track.getId();
    }
    static boolean liked(MessageObject track) {
        return track != null && favorites().getBoolean(favoriteKey(track), false);
    }
    static void action(int action) {
        MediaController media = MediaController.getInstance();
        MessageObject track = media.getPlayingMessageObject();
        if (track == null || !track.isMusic()) return;
        switch (action) {
            case 0: media.playNextMessage(); break;
            case 1: media.playPreviousMessage(); break;
            case 2:
                if (!media.isDownloadingCurrentMessage()) {
                    if (media.isMessagePaused()) media.playMessage(track); else media.pauseMessage(track);
                }
                break;
            case 3:
                android.content.SharedPreferences.Editor e = favorites().edit();
                if (liked(track)) e.remove(favoriteKey(track)); else e.putBoolean(favoriteKey(track), true);
                e.apply();
                break;
        }
    }
}
