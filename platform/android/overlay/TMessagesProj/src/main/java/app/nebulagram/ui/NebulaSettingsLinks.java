package app.nebulagram.ui;

import android.net.Uri;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.BaseFragment;

/** Share navigation only: links cannot change settings or carry credentials. */
public final class NebulaSettingsLinks {
    private NebulaSettingsLinks() { }
    private static final java.util.Map<String, String> resources = new java.util.HashMap<>();
    private static String language;

    private static String resourceName(String title) {
        String current = java.util.Locale.getDefault().toLanguageTag() + LocaleController.getString(R.string.NebulaSettings);
        if (!current.equals(language)) {
            resources.clear(); language = current;
            for (java.lang.reflect.Field f : R.string.class.getFields()) {
                if (!f.getName().startsWith("Nebula")) continue;
                try { resources.put(LocaleController.getString(f.getInt(null)), f.getName()); }
                catch (Exception ignored) { }
            }
        }
        return resources.get(title);
    }

    public static void bind(View view, int section) {
        bind(view, section, new int[]{0});
    }

    private static void bind(View view, int section, int[] rowIndex) {
        if (view instanceof NebulaRow) {
            NebulaRow row = (NebulaRow) view;
            int index = rowIndex[0]++;
            row.bindSettingsLinkLongClick(v -> {
                String title = row.linkTitle();
                int target = destination(section, title);
                Uri.Builder link = new Uri.Builder().scheme("tg").authority("settings").appendPath("nebula");
                // Section rows navigate to their destination. Individual settings
                // use a short row index instead of copying a long localized title.
                if (target == section && (section == 12 || section >= 0 && section <= 9)) {
                    link.appendQueryParameter("s", Integer.toString(section))
                            .appendQueryParameter("r", Integer.toString(index));
                } else {
                    link.appendQueryParameter("section", Integer.toString(target));
                    // Only the privacy screen consumes a title here. Other screens
                    // can contain private tag names, custom roles or service names.
                    if (target == -15 && title != null) {
                        String resource = resourceName(title);
                        if (resource != null) link.appendQueryParameter("key", resource);
                        else link.appendQueryParameter("focus", title);
                    }
                }
                AndroidUtilities.addToClipboard(link.build().toString());
                Toast.makeText(v.getContext(), NebulaText.text("Ссылка на настройку скопирована", "Setting link copied"), Toast.LENGTH_SHORT).show();
                return true;
            });
        } else if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) bind(group.getChildAt(i), section, rowIndex);
        }
    }

    private static int destination(int section, String title) {
        if (section == -1) {
            // The navigation cards use shorter labels than the searchable screens.
            if (NebulaText.text("Внешний вид", "Appearance").equals(title)) return NebulaSectionFragment.SECTION_APPEARANCE;
            if (NebulaText.text("Медиа", "Media").equals(title)) return -67;
            if (NebulaText.text("О приложении", "About").equals(title)) return -63;
            if (NebulaText.text("Переводчик", "Translator").equals(title)) return -23;
            if ("Nebula AI".equals(title)) return -12;
            if (NebulaText.text("Синхронизация", "Settings sync").equals(title)) return -18;
            if (NebulaText.text("Канал", "Channel").equals(title)) return -63;
            for (NebulaSettingsSearch.Entry entry : NebulaSettingsSearch.all())
                if (entry.title.equals(title)) return entry.section;
        }
        return section;
    }

    public static boolean isLink(String value) {
        if (value == null || value.length() > 2048) return false;
        Uri uri = Uri.parse(value);
        return "tg".equals(uri.getScheme()) && "settings".equals(uri.getHost()) && "/nebula".equals(uri.getPath());
    }

    public static boolean open(BaseFragment host, String value) {
        if (host == null || !isLink(value)) return false;
        try {
            Uri uri = Uri.parse(value);
            String shortSection = uri.getQueryParameter("s");
            int section = Integer.parseInt(shortSection != null ? shortSection : uri.getQueryParameter("section"));
            int row = -1;
            try { row = Integer.parseInt(uri.getQueryParameter("r")); } catch (Exception ignored) { }
            String focus = uri.getQueryParameter("focus");
            String key = uri.getQueryParameter("key");
            if (key != null && key.startsWith("Nebula") && key.length() < 120) {
                focus = LocaleController.getString(R.string.class.getField(key).getInt(null));
            }
            return NebulaSettingsSearch.openSection(host, section, focus, row);
        } catch (Exception ignored) { return false; }
    }
}
