package app.nebulagram.ui;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import org.telegram.ui.ActionBar.BaseFragment;

import static app.nebulagram.ui.NebulaText.text;

/** Settings for individual chat features, with a separate preview for typing. */
final class NebulaChatDetails extends BaseFragment {
    private final boolean quotes;
    private NebulaQuotePreview preview;

    NebulaChatDetails(boolean quotes) { this.quotes = quotes; }

    @Override public View createView(Context context) {
        NebulaFormUi.bar(this, actionBar, context, quotes ? text("Цитаты", "Quotes") : text("Анимация текста", "Text animation"));
        LinearLayout content = NebulaFormUi.column(context);
        if (quotes) {
            preview = new NebulaQuotePreview(context);
            content.addView(preview);
            NebulaCard format = new NebulaCard(context);
            option(format, NebulaMessageImage.KEY, text("Поделиться картинкой", "Share as image"));
            option(format, "quote_header", text("Кнопка при выделении", "Selection toolbar button"));
            option(format, "quote_wallpaper", text("Обои чата", "Chat wallpaper"));
            NebulaFormUi.group(content, text("Оформление", "Appearance"), format);
            content.addView(NebulaFormUi.note(context, text(
                    "Выберите «Поделиться картинкой» в меню или выделите до десяти сообщений и нажмите на значок фото. Проверьте текст, вложения и обои перед отправкой.",
                    "Choose Share as image from the menu, or select up to ten messages and tap the photo icon. Check the text, media and wallpaper before sending.")));
            NebulaCard privacy = new NebulaCard(context);
            option(privacy, "quote_sender", text("Подписи отправителей", "Sender headers"));
            option(privacy, "quote_names", text("Скрывать имена", "Hide names"));
            option(privacy, "quote_avatars", text("Скрывать аватары", "Hide avatars"));
            option(privacy, "quote_soft_mask", text("Мягкая маска вместо плашки", "Soft mask instead of a solid bar"));
            NebulaFormUi.group(content, text("Анонимизация", "Anonymization"), privacy);
            content.addView(NebulaFormUi.note(context, text(
                    "Вместо скрытых данных рисуется маска. Имена в самом тексте и на фото не меняются.",
                    "Hidden sender details are replaced by a mask. Names inside text and photos are not edited.")));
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

    private void option(NebulaCard card, String key, String title) {
        card.add(new NebulaRow(card.getContext()).title(title).settingsLandingSize().trailing(NebulaRow.TRAIL_SWITCH)
                .checked(NebulaMessagePreferences.enabled(key, false)).withClick(v -> {
                    NebulaMessagePreferences.set(key, ((NebulaRow) v).toggleChecked());
                    preview.refresh();
                }));
    }
}
