package app.nebulagram.ui;

import android.content.Context;
import android.content.res.Configuration;
import org.telegram.messenger.LocaleController;
import org.telegram.ui.LauncherIconController;
import java.util.Locale;

/** Launcher labels live in Android resources, outside Telegram's language pack. */
public final class NebulaLauncherIconLabels {
    private NebulaLauncherIconLabels() { }

    public static String description(LauncherIconController.LauncherIcon icon) {
        switch (icon) {
            case DEFAULT: return NebulaText.text("Белый самолёт в голубом сиянии", "White plane in a blue glow");
            case SNOWFALL: return NebulaText.text("Белый самолёт и ледяные кристаллы в синем небе", "White plane and ice crystals in a blue sky");
            case NEWYEAR: return NebulaText.text("Снежинки и красный колпак на фоне зимнего неба", "Snowflakes and a red cap against a winter sky");
            case VINTAGE: return NebulaText.text("Белый самолёт на бирюзовом фоне", "White plane over ocean teal");
            case AQUA: return NebulaText.text("Мягкий переход от сиреневого к фиолетовому", "Soft lilac and violet gradient");
            case PREMIUM: return NebulaText.text("Тёплый градиент от персикового до розового", "Warm peach and pink gradient");
            case TURBO: return NebulaText.text("Светлый самолёт на тёмном графите", "Light plane on dark graphite");
            case NOX: return NebulaText.text("Тёмный самолёт на жемчужном фоне", "Dark plane on pearl");
            case INK: return NebulaText.text("Контрастный знак в чернильных тонах", "High contrast in ink tones");
            case PAPER: return NebulaText.text("Светлая бумажная палитра", "Light paper tones");
            case MINT: return NebulaText.text("Свежие мятные оттенки", "Cool mint tones");
            case LAVENDER: return NebulaText.text("Мягкая лавандовая палитра", "Soft lavender tones");
            case TANGERINE: return NebulaText.text("Яркая мандариновая палитра", "Bright tangerine tones");
            case ROSE: return NebulaText.text("Нежные розовые оттенки", "Soft rose tones");
            case ORBIT: return NebulaText.text("Космическая палитра и орбита", "Space tones and an orbit");
            case BLUEPRINT: return NebulaText.text("Синий фон в стиле чертежа", "Blueprint-inspired blue");
            case NOVA: return NebulaText.text("Звёздное сияние на тёмном фоне", "Starlight on a dark background");
            case MONOGRAM: return NebulaText.text("Буквенный знак NebulaGram", "NebulaGram monogram");
            default: return icon.name();
        }
    }

    public static String title(Context context, LauncherIconController.LauncherIcon icon) {
        try {
            Locale locale = LocaleController.getInstance().getCurrentLocale();
            Configuration configuration = new Configuration(context.getResources().getConfiguration());
            if (locale != null) configuration.setLocale(locale);
            return context.createConfigurationContext(configuration).getString(icon.title);
        } catch (Exception ignored) {
            return icon.name();
        }
    }
}
