package app.nebulagram.ui;

import org.telegram.messenger.LocaleController;

public final class NebulaText {
    private NebulaText() { }
    public static String text(String ru, String en) {
        return LocaleController.getInstance().getCurrentLocale().getLanguage().equals("ru") ? ru : en;
    }

    public static String text(String ru, String uk, String en) {
        String lang = LocaleController.getInstance().getCurrentLocale().getLanguage();
        if ("ru".equals(lang)) return ru;
        if ("uk".equals(lang)) return uk;
        return en;
    }
}
