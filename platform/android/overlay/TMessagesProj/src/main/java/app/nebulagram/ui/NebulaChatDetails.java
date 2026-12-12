package app.nebulagram.ui;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import org.telegram.ui.ActionBar.BaseFragment;

import static app.nebulagram.ui.NebulaText.text;

/** Settings for individual chat features, with a separate preview for typing. */
final class NebulaChatDetails extends BaseFragment {
    private final boolean quotes;

    NebulaChatDetails(boolean quotes) { this.quotes = quotes; }

    @Override public View createView(Context context) {
        NebulaFormUi.bar(this, actionBar, context, quotes ? text("Цитаты", "Quotes") : text("Анимация текста", "Text animation"));
        LinearLayout content = NebulaFormUi.column(context);
        if (quotes) {
            NebulaCard format = new NebulaCard(context);
            option(format, NebulaMessageImage.KEY, text("Поделиться картинкой", "Share as image"));
            option(format, "quote_wallpaper", text("Обои чата", "Chat wallpaper"));
            NebulaFormUi.group(content, text("Оформление", "Appearance"), format);
            content.addView(NebulaFormUi.note(context, text(
                    "В меню сообщения выберите «Поделиться картинкой». Перед отправкой проверьте, что видно на изображении, включая обои и текст.",
                    "Choose Share as image from the message menu. Check the preview, including its wallpaper and text, before sharing.")));
            NebulaCard hide = new NebulaCard(context);
            option(hide, "quote_time", text("Время", "Time"));
            option(hide, "quote_views", text("Просмотры и пересылки", "Views and forwards"));
            option(hide, "quote_reactions", text("Реакции", "Reactions"));
            option(hide, "quote_media", text("Медиа", "Media"));
            option(hide, "quote_author", text("Подпись автора и источник пересылки", "Author signature and forwarded source"));
            option(hide, "quote_text", text("Текст под спойлером", "Spoiler over text"));
            NebulaFormUi.group(content, text("Скрывать на картинке", "Hide in the image"), hide);
        } else {
            NebulaTypingEffect.controls(content);
        }
        return fragmentView = NebulaSettingsLayout.wrap(context, actionBar, NebulaFormUi.scroll(context, content), quotes ? -72 : -73);
    }

    private static void option(NebulaCard card, String key, String title) {
        card.add(new NebulaRow(card.getContext()).title(title).trailing(NebulaRow.TRAIL_SWITCH)
                .checked(NebulaMessagePreferences.enabled(key, false))
                .withClick(v -> NebulaMessagePreferences.set(key, ((NebulaRow) v).toggleChecked())));
    }
}
