package app.nebulagram.ui;

import android.content.SharedPreferences;

import org.telegram.messenger.R;

import java.util.ArrayList;

import static app.nebulagram.ui.NebulaText.text;

/** Stable stored action IDs, independent of the order of the sections on screen. */
final class NebulaMenuCatalog {
    static final int PRIVATE = 0x4e5052, SELECT = 0x4e5354, TOOLS = 7912, SOUND = -1;
    static final int[][] GROUPS = {{8, PRIVATE, 2}, {3, SELECT, 29, 30, 110},
            {4, 7, 10, SOUND}, {6, 22, 23, TOOLS}};

    private NebulaMenuCatalog() {}

    static String section(int group) {
        switch (group) {
            case 0: return text("Ответы и пересылка", "Replies & forwarding");
            case 1: return text("Текст", "Text");
            case 2: return text("Медиа", "Media");
            default: return text("Другие действия", "More actions");
        }
    }

    static String label(int id) {
        switch (id) {
            case 8: return text("Ответить", "Reply");
            case PRIVATE: return text("Ответить лично", "Reply privately");
            case 2: return text("Переслать", "Forward");
            case 3: return text("Копировать", "Copy");
            case SELECT: return text("Выделить текст", "Select text");
            case 29: return text("Перевести", "Translate");
            case 30: return text("Расшифровать", "Transcribe");
            case 110: return text("В список дел", "Add to checklist");
            case 4: return text("В галерею", "Save to gallery");
            case 7: return text("Сохранить медиа", "Save media");
            case 10: return text("В загрузки", "Save to downloads");
            case SOUND: return text("Звук для уведомлений", "Save notification sound");
            case 6: return text("Поделиться", "Share");
            case 22: return text("Копировать ссылку", "Copy link");
            case 23: return text("Пожаловаться", "Report");
            case TOOLS: return text("Инструменты Nebula", "Nebula tools");
            case 12: return text("Изменить", "Edit");
            case 1: return text("Удалить", "Delete");
            default: throw new IllegalArgumentException("Unknown menu action: " + id);
        }
    }

    static int icon(int id) {
        switch (id) {
            case 8: return R.drawable.menu_reply;
            case PRIVATE: return R.drawable.msg_message;
            case 2: return R.drawable.msg_forward;
            case 3: return R.drawable.msg_copy;
            case SELECT: return R.drawable.msg_select;
            case 29: return R.drawable.msg_translate;
            case 30: return R.drawable.msg_voicechat;
            case 110: return R.drawable.msg_list;
            case 4: return R.drawable.msg_gallery;
            case 7: return R.drawable.msg_photos;
            case 10: return R.drawable.msg_download;
            case SOUND: return R.drawable.msg_tone_add;
            case 6: return R.drawable.msg_share;
            case 22: return R.drawable.msg_link;
            case 23: return R.drawable.msg_report;
            case TOOLS: return R.drawable.nebula_ai_spark;
            case 12: return R.drawable.msg_edit;
            case 1: return R.drawable.msg_delete;
            default: throw new IllegalArgumentException("Unknown menu action: " + id);
        }
    }

    static String key(int id) {
        if (id == SOUND) return "sound";
        if (id == TOOLS) return "tools";
        return "action_" + id;
    }

    static boolean selected(int id) {
        return NebulaMessageMenuSettings.enabled(key(id), true);
    }

    static boolean available(int id) {
        if (id == PRIVATE) return selected(8) && selected(2);
        if (id == SELECT) return selected(3);
        return true;
    }

    static String counter() {
        int count = 0, total = 0;
        for (int[] section : GROUPS) {
            total += section.length;
            for (int id : section) if (selected(id) && available(id)) count++;
        }
        return count + text(" из ", " of ") + total;
    }

    /** Reset just the configurator. Layout, motion and forwarding are not its settings. */
    static void reset() {
        SharedPreferences.Editor editor = NebulaMessageMenuSettings.prefs().edit();
        for (int[] section : GROUPS) for (int id : section) editor.putBoolean(key(id), true);
        for (int id : NebulaMessageMenuSettings.ACTIONS) editor.remove("rank_" + id);
        editor.remove("reordered").apply();
    }

    /** A local example, never a set of permissions for a real message. */
    static final class Sample {
        final ArrayList<Integer> ids = new ArrayList<>();
        final ArrayList<Integer> icons = new ArrayList<>();
        final ArrayList<CharSequence> labels = new ArrayList<>();

        Sample(boolean catalog, boolean tutorial) {
            int[] base = catalog ? NebulaMessageMenuSettings.ACTIONS : new int[]{8, 2, 3, 29};
            for (int id : base) add(ids.size(), id);
            add(ids.size(), 12);
            add(ids.size(), 1);
            if (tutorial) return;
            NebulaMessageMenuSettings.filter(labels, icons, ids);
            if (catalog && ids.contains(8) && ids.contains(2) && selected(PRIVATE))
                add(ids.indexOf(8) + 1, PRIVATE);
            if (ids.contains(3) && selected(SELECT) && (catalog || NebulaMenuStyle.enabled()))
                add(ids.indexOf(3), SELECT);
            if (catalog && selected(SOUND)) add(ids.indexOf(10) < 0 ? 0 : ids.indexOf(10) + 1, SOUND);
            if (selected(TOOLS)) add(ids.size() - 2, TOOLS);
        }

        private void add(int index, int id) {
            ids.add(index, id);
            icons.add(index, icon(id));
            labels.add(index, label(id));
        }
    }
}
