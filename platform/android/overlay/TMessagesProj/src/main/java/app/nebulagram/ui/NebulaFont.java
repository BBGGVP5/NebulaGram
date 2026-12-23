package app.nebulagram.ui;

import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.os.Build;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

import org.telegram.messenger.ApplicationLoader;

/**
 * Чей шрифт у приложения: собственный Telegram или системный.
 *
 * <p>Подмена делается в одном месте — {@code AndroidUtilities.getTypeface},
 * через которое Telegram берёт все начертания. Поэтому настройка охватывает
 * весь интерфейс сразу, а не те экраны, до которых дошли руки.
 *
 * <p>Начертание восстанавливается по имени файла: его же читает и сам
 * Telegram, когда собирает свой шрифт. Моноширинные остаются моноширинными —
 * ими набран код в сообщениях, и подставить туда обычный шрифт значит сломать
 * выравнивание, ради которого их и выбирают.
 */
public final class NebulaFont {
    private static final String PREFS = "nebulagram";
    private static final String KEY = "font_system";
    private static final String SELECTED = "active";
    private static final String SELECTED_MSG = "active_msg";
    private static final String KEY_MSG_MODE = "font_msg_mode";
    public static final int MSG_SAME = 0, MSG_BUILTIN = 1, MSG_SYSTEM = 2, MSG_CUSTOM = 3;
    private static final String LEGACY = "legacy";
    private static final HashMap<String, Typeface> cache = new HashMap<>();
    private static Map<String, Family> library;

    static final class Family {
        final String name;
        final ArrayList<Face> faces = new ArrayList<>();
        Family(String name) { this.name = name; }
        Typeface sample() { return resolve(this, 400, false); }
        String id() { return faces.get(0).id; }
        int count() { return faces.size(); }
    }

    private static final class Face {
        final String id;
        final int weight;
        final boolean italic;
        Face(String id, int weight, boolean italic) {
            this.id = id;
            this.weight = weight;
            this.italic = italic;
        }
    }

    private static File fontFile(String id) {
        File base = ApplicationLoader.applicationContext.getFilesDir();
        return LEGACY.equals(id) ? new File(base, "nebula-custom-font.sfnt")
                : new File(base, "nebula-font-" + id + ".sfnt");
    }

    private static SharedPreferences index() {
        return ApplicationLoader.applicationContext.getSharedPreferences("nebula_font_library", 0);
    }

    public static boolean customEnabled() { return prefs().getBoolean("font_custom", false); }
    public static boolean hasCustom() { return selected() != null; }

    private static synchronized Map<String, Family> library() {
        if (library != null) return library;
        Map<String, Family> result = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        if (fontFile(LEGACY).exists()) {
            Family old = new Family(NebulaText.text("Свой шрифт", "Custom font"));
            old.faces.add(new Face(LEGACY, 400, false));
            result.put(old.name, old);
        }
        for (Map.Entry<String, ?> item : index().getAll().entrySet()) {
            String id = item.getKey();
            if (!(item.getValue() instanceof String) || !id.matches("[0-9a-f]{64}") || !fontFile(id).isFile()) continue;
            String[] parts = ((String) item.getValue()).split(" ", 3);
            if (parts.length != 3 || !parts[0].matches("[0-9]{1,4}")) continue;
            Family family = result.get(parts[2]);
            if (family == null) result.put(parts[2], family = new Family(parts[2]));
            family.faces.add(new Face(id, Integer.parseInt(parts[0]), parts[1].equals("i")));
        }
        return library = result;
    }

    static synchronized ArrayList<Family> families() { return new ArrayList<>(library().values()); }

    static synchronized Family selected() {
        return findFamily(index().getString(SELECTED, LEGACY));
    }

    static synchronized Family selectedMessage() {
        return findFamily(index().getString(SELECTED_MSG, ""));
    }

    private static Family findFamily(String id) {
        if (id == null || id.isEmpty()) return null;
        for (Family family : library().values()) {
            for (Face face : family.faces) if (face.id.equals(id)) return family;
        }
        return null;
    }

    static void select(String id) {
        index().edit().putString(SELECTED, id).apply();
        choose(2);
    }

    static void selectMessage(String id) {
        index().edit().putString(SELECTED_MSG, id).apply();
        setMessageMode(MSG_CUSTOM);
    }

    public static int messageMode() {
        int v = prefs().getInt(KEY_MSG_MODE, MSG_SAME);
        return v < MSG_SAME || v > MSG_CUSTOM ? MSG_SAME : v;
    }

    public static void setMessageMode(int mode) {
        int clamped = mode == MSG_CUSTOM && selectedMessage() == null ? MSG_SAME : Math.max(MSG_SAME, Math.min(MSG_CUSTOM, mode));
        prefs().edit().putInt(KEY_MSG_MODE, clamped).apply();
    }

    private static String identifier(byte[] data) {
        try {
            byte[] digest = java.security.MessageDigest.getInstance("SHA-256").digest(data);
            StringBuilder id = new StringBuilder(64);
            for (byte b : digest) id.append(Character.forDigit((b >> 4) & 15, 16)).append(Character.forDigit(b & 15, 16));
            return id.toString();
        } catch (java.security.NoSuchAlgorithmException impossible) {
            throw new AssertionError(impossible);
        }
    }

    /** Validate in a temporary file before replacing the last working font. Run off UI. */
    public static String install(java.io.InputStream input) throws java.io.IOException {
        byte[] data = NebulaFontFile.read(input);
        String id = identifier(data);
        if (index().contains(id) && fontFile(id).isFile()) return id;
        java.io.File temporary = java.io.File.createTempFile("nebula-font-", ".sfnt", ApplicationLoader.applicationContext.getCacheDir());
        final Typeface checked;
        try {
            try (java.io.FileOutputStream out = new java.io.FileOutputStream(temporary)) { out.write(data); }
            try { checked = Typeface.createFromFile(temporary); }
            catch (RuntimeException error) { throw new java.io.IOException("Unreadable font", error); }
            android.util.AtomicFile store = new android.util.AtomicFile(fontFile(id));
            java.io.FileOutputStream out = null;
            try { out = store.startWrite(); out.write(data); store.finishWrite(out); }
            catch (java.io.IOException error) { if (out != null) store.failWrite(out); throw error; }
            try (java.io.InputStream stored = store.openRead()) {
                if (!java.util.Arrays.equals(data, NebulaFontFile.read(stored))) throw new java.io.IOException("Font installation did not complete");
            }
            String family = NebulaFontFile.family(data);
            if (family == null) family = "Font " + id.substring(0, 8);
            int weight = Build.VERSION.SDK_INT >= 28 ? checked.getWeight() : checked.isBold() ? 700 : 400;
            String info = weight + (checked.isItalic() ? " i " : " n ") + family;
            if (!index().edit().putString(id, info).commit()) throw new IOException("Font index write failed");
            synchronized (NebulaFont.class) {
                cache.put(id, checked);
                library = null;
            }
            return id;
        } finally { temporary.delete(); }
    }
    public static void choose(int mode) {
        prefs().edit().putBoolean(KEY, mode == 1).putBoolean("font_custom", mode == 2 && hasCustom()).apply();
    }
    private static synchronized Typeface resolve(Family family, int weight, boolean italic) {
        if (family == null) return null;
        Face best = null;
        int distance = Integer.MAX_VALUE;
        for (Face face : family.faces) {
            int diff = Math.abs(weight - face.weight) + (face.italic == italic ? 0 : 1000);
            if (diff < distance) {
                best = face;
                distance = diff;
            }
        }
        if (best == null) return null;
        Typeface type = cache.get(best.id);
        if (type == null) {
            try {
                type = Typeface.createFromFile(fontFile(best.id));
                cache.put(best.id, type);
            } catch (RuntimeException error) { return null; }
        }
        if (distance == 0) return type;
        if (Build.VERSION.SDK_INT >= 28) return Typeface.create(type, weight, italic);
        return Typeface.create(type, (weight >= 600 ? Typeface.BOLD : 0) | (italic ? Typeface.ITALIC : 0));
    }

    private NebulaFont() { }

    public static boolean system() {
        return prefs().getBoolean(KEY, false);
    }

    public static void setSystem(boolean value) {
        choose(value ? 1 : 0);
    }

    public static String title() {
        Family active = customEnabled() ? selected() : null;
        if (active != null) return active.name;
        return system() ? NebulaText.text("Системный", "System")
                : NebulaText.text("Telegram", "Telegram");
    }

    /**
     * Чем заменить начертание из ресурсов, либо {@code null}, если заменять не
     * нужно и Telegram должен взять своё.
     */
    public static Typeface substitute(String assetPath) {
        if (assetPath == null || (!system() && !customEnabled())) return null;
        return substituteFor(assetPath, customEnabled() ? selected() : null, !customEnabled() && system());
    }

    /** Independent message-body font; falls back to the UI font when set to MSG_SAME. */
    public static Typeface substituteMessage(String assetPath) {
        if (assetPath == null) return null;
        int mode = messageMode();
        if (mode == MSG_SAME) return substitute(assetPath);
        if (mode == MSG_BUILTIN) return null;
        if (mode == MSG_SYSTEM) return substituteFor(assetPath, null, true);
        Family family = selectedMessage();
        return family != null ? substituteFor(assetPath, family, false) : substitute(assetPath);
    }

    private static Typeface substituteFor(String assetPath, Family customFamily, boolean useSystem) {
        try {
            final boolean italic = assetPath.contains("italic");
            if (assetPath.contains("mono")) {
                return Typeface.create(Typeface.MONOSPACE, italic ? Typeface.ITALIC : Typeface.NORMAL);
            }
            final int weight = assetPath.contains("rextrabold") ? 800
                    : assetPath.contains("medium") || assetPath.contains("rbold") ? 700 : 400;
            if (customFamily != null) return resolve(customFamily, weight, italic);
            if (!useSystem) return null;
            Typeface base = Typeface.DEFAULT;
            if (Build.VERSION.SDK_INT >= 28) {
                return Typeface.create(base, weight, italic);
            }
            final boolean bold = weight >= 700;
            return Typeface.create(base,
                    bold && italic ? Typeface.BOLD_ITALIC
                            : bold ? Typeface.BOLD : italic ? Typeface.ITALIC : Typeface.NORMAL);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences(PREFS, 0);
    }
}
