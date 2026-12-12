package app.nebulagram.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.widget.Toast;
import org.json.JSONObject;
import org.telegram.messenger.ApplicationLoader;
import java.util.ArrayList;
import java.util.Iterator;

import static app.nebulagram.ui.NebulaText.text;

/** Declarative appearance presets and text commands. Only known, typed keys can be installed. */
final class NebulaAddons {
    private NebulaAddons() {}

    static final String SCHEMA = "NebulaGram for Android. To create an add-on, reply with only a JSON object "
            + "with name (1-48 chars), optional prompt (text tool, 1-1200 chars) and optional settings object. "
            + "Allowed booleans: shape_uniform, message_tails, glass_highlights, liquid_animations, centered_chat_header, profile_photo_banner. "
            + "Allowed integers: shape_roundness 0..100, section_gap 0..6, switch_style 0..4, avatar_shape 0..5. "
            + "Include at least one setting or a prompt. The user reviews and applies it in the app.";

    static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences("nebulagram", 0);
    }

    static JSONObject parse(String raw) throws Exception {
        String value = raw.trim();
        if (value.startsWith("```") && value.endsWith("```") && value.indexOf('\n') > 0) {
            value = value.substring(value.indexOf('\n') + 1, value.length() - 3).trim();
        }
        if (!value.startsWith("{") || !value.endsWith("}") || value.length() > 4096) throw new IllegalArgumentException();
        JSONObject addon = new JSONObject(value);
        for (Iterator<String> it = addon.keys(); it.hasNext();) {
            String key = it.next();
            if (!key.equals("name") && !key.equals("settings") && !key.equals("prompt")) throw new IllegalArgumentException();
        }
        if (!(addon.get("name") instanceof String) || addon.getString("name").trim().isEmpty()
                || addon.getString("name").length() > 48) throw new IllegalArgumentException();
        if (addon.has("prompt") && (!(addon.get("prompt") instanceof String)
                || addon.getString("prompt").trim().isEmpty() || addon.getString("prompt").length() > 1200)) throw new IllegalArgumentException();
        JSONObject settings = addon.has("settings") ? addon.getJSONObject("settings") : new JSONObject();
        if (settings.length() == 0 && !addon.has("prompt")) throw new IllegalArgumentException();
        for (Iterator<String> it = settings.keys(); it.hasNext();) {
            String key = it.next();
            Object v = settings.get(key);
            int max;
            switch (key) {
                case "shape_uniform": case "message_tails": case "glass_highlights":
                case "liquid_animations": case "centered_chat_header": case "profile_photo_banner":
                    if (!(v instanceof Boolean)) throw new IllegalArgumentException();
                    continue;
                case "shape_roundness": max = 100; break;
                case "section_gap": max = 6; break;
                case "avatar_shape": max = 5; break;
                case "switch_style": max = 4; break;
                default: throw new IllegalArgumentException();
            }
            if (!(v instanceof Integer) || (int) v < 0 || (int) v > max) throw new IllegalArgumentException();
        }
        return addon;
    }

    static ArrayList<JSONObject> installed() {
        ArrayList<JSONObject> list = new ArrayList<>();
        try {
            org.json.JSONArray items = new org.json.JSONArray(prefs().getString("local_addons", "[]"));
            for (int i = 0; i < items.length(); i++) list.add(parse(items.getJSONObject(i).toString()));
        } catch (Exception ignored) {}
        return list;
    }

    static void remove(String name) {
        ArrayList<JSONObject> list = installed();
        list.removeIf(item -> name.equals(item.optString("name")));
        prefs().edit().putString("local_addons", new org.json.JSONArray(list).toString()).apply();
    }

    private static void write(SharedPreferences.Editor editor, JSONObject settings) throws Exception {
        for (Iterator<String> it = settings.keys(); it.hasNext();) {
            String key = it.next();
            Object value = settings.get(key);
            if (value == JSONObject.NULL) editor.remove(key);
            else if (value instanceof Boolean) editor.putBoolean(key, (Boolean) value);
            else editor.putInt(key, (Integer) value);
        }
    }

    static void undo() throws Exception {
        JSONObject previous = new JSONObject(prefs().getString("addon_undo", "{}"));
        SharedPreferences.Editor editor = prefs().edit().remove("addon_undo");
        write(editor, previous);
        editor.apply();
    }

    static void review(Context c, JSONObject addon, Runnable refresh) {
        new NebulaDialog.Builder(c).setTitle(text("Применить дополнение?", "Apply add-on?"))
                .setMessage(addon.toString() + text("\nОдинаковые названия заменяются. Откройте изменённый экран заново.", "\nThe same name replaces an existing preset. Reopen affected screens."))
                .setNegativeButton(text("Отмена", "Cancel"), null)
                .setPositiveButton(text("Применить", "Apply"), (dialog, which) -> {
                    try {
                        JSONObject checked = parse(addon.toString());
                        ArrayList<JSONObject> list = installed();
                        list.removeIf(item -> checked.optString("name").equals(item.optString("name")));
                        if (list.size() >= 24) throw new IllegalArgumentException();
                        list.add(checked);
                        SharedPreferences.Editor editor = prefs().edit();
                        JSONObject settings = checked.optJSONObject("settings");
                        if (settings != null && settings.length() > 0) {
                            JSONObject previous = new JSONObject();
                            java.util.Map<String, ?> current = prefs().getAll();
                            for (Iterator<String> it = settings.keys(); it.hasNext();) {
                                String key = it.next();
                                previous.put(key, current.containsKey(key) ? current.get(key) : JSONObject.NULL);
                            }
                            editor.putString("addon_undo", previous.toString());
                            write(editor, settings);
                        }
                        editor.putString("local_addons", new org.json.JSONArray(list).toString()).apply();
                        Toast.makeText(c, text("Дополнение сохранено", "Add-on saved"), Toast.LENGTH_SHORT).show();
                        refresh.run();
                    } catch (Exception e) {
                        Toast.makeText(c, text("Ошибка дополнения. Максимум 24.", "Invalid add-on or limit of 24 reached."), Toast.LENGTH_LONG).show();
                    }
                }).show();
    }
}
