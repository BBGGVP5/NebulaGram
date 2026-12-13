package app.nebulagram.ui;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.BaseFragment;

import static app.nebulagram.ui.NebulaText.text;

public final class NebulaMessageMenuFragment extends BaseFragment {
    private NebulaRow configure;

    @Override public View createView(Context c) {
        NebulaFormUi.bar(this, actionBar, c, text("Меню сообщения", "Message menu"));
        LinearLayout content = NebulaFormUi.column(c);
        content.addView(NebulaMenuPreview.entry(c, this));
        NebulaCard actions = new NebulaCard(c);
        actions.add(new NebulaRow(c).icon(R.drawable.msg_info)
                .title(text("Как это работает", "How it works"))
                .subtitle(text("Стиль iOS, жесты и быстрые действия", "iOS style, gestures and quick actions"), false)
                .settingsLandingSize().trailing(NebulaRow.TRAIL_CHEVRON)
                .withClick(v -> NebulaMenuPreview.open(this, true)));
        configure = new NebulaRow(c).icon(R.drawable.msg_list)
                .title(text("Пункты меню", "Menu items")).subtitle(NebulaMenuCatalog.counter(), true)
                .settingsLandingSize().trailing(NebulaRow.TRAIL_CHEVRON)
                .withClick(v -> presentFragment(new NebulaMessageItemsFragment()));
        actions.add(configure);
        content.addView(actions);

        NebulaCard layout = new NebulaCard(c);
        layout.add(toggle(c, "split", true, "Быстрые действия", "Quick actions")
                .subtitle(text("Частые действия в ряд под меню", "Frequent actions in a row below the menu"), false));
        layout.add(toggle(c, "compact", false, "Компактный вид", "Compact appearance"));
        layout.add(toggle(c, "cherry_motion", true, "Пружинная анимация", "Spring animation"));
        layout.add(new NebulaRow(c).title(text("Размытие фона", "Background blur")).settingsLandingSize()
                .trailing(NebulaRow.TRAIL_SWITCH).checked(NebulaAppearance.messageMenuBlur())
                .withClick(v -> NebulaAppearance.setMessageMenuBlur(((NebulaRow) v).toggleChecked())));
        layout.add(new NebulaRow(c).title(text("Меню под сообщением", "Menu below the message")).settingsLandingSize()
                .trailing(NebulaRow.TRAIL_SWITCH).checked(NebulaAppearance.messageMenuBelow())
                .withClick(v -> NebulaAppearance.setMessageMenuBelow(((NebulaRow) v).toggleChecked())));
        layout.add(new NebulaRow(c).title(text("Высота меню", "Menu height"))
                .subtitle(NebulaMessageMenuSettings.heightPercent() + "%", true).settingsLandingSize()
                .trailing(NebulaRow.TRAIL_CHEVRON).withClick(v -> {
                    String[] labels = {"35%", "45%", "55%", "65%", "80%"};
                    int[] values = {35, 45, 55, 65, 80};
                    showDialog(new NebulaDialog.Builder(c, getResourceProvider()).setTitle(text("Высота меню", "Menu height"))
                            .setSelectedIndex(java.util.Arrays.binarySearch(values, NebulaMessageMenuSettings.heightPercent()))
                            .setItems(labels, (dialog, i) -> {
                                NebulaMessageMenuSettings.heightPercent(values[i]);
                                ((NebulaRow) v).subtitle(labels[i], true);
                            }).create());
                }));
        NebulaFormUi.group(content, text("Оформление", "Appearance"), layout);

        NebulaCard forwarding = new NebulaCard(c);
        forwarding.add(new NebulaRow(c).title(text("Правка перед пересылкой", "Edit before forwarding"))
                .subtitle(text("Изменить текст или подпись, сохранив вложения", "Edit text or captions and keep attachments"), false)
                .settingsLandingSize().trailing(NebulaRow.TRAIL_SWITCH).checked(NebulaForwardEditing.enabled())
                .withClick(v -> NebulaForwardEditing.setEnabled(((NebulaRow) v).toggleChecked())));
        NebulaFormUi.group(content, text("Пересылка", "Forwarding"), forwarding);
        return fragmentView = NebulaSettingsLayout.wrap(c, actionBar, NebulaFormUi.scroll(c, content), -28);
    }

    @Override public void onResume() {
        super.onResume();
        if (configure != null) configure.subtitle(NebulaMenuCatalog.counter(), true);
    }

    private NebulaRow toggle(Context c, String key, boolean fallback, String ru, String en) {
        return new NebulaRow(c).title(text(ru, en)).settingsLandingSize().trailing(NebulaRow.TRAIL_SWITCH)
                .checked(NebulaMessageMenuSettings.enabled(key, fallback))
                .withClick(v -> NebulaMessageMenuSettings.set(key, ((NebulaRow) v).toggleChecked()));
    }
}
