package app.nebulagram.ui;

import org.telegram.tlgen.*;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.MediaDataController;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.Components.Reactions.ReactionsLayoutInBubble.VisibleReaction;

import java.util.ArrayList;
import java.util.List;

import static app.nebulagram.ui.NebulaText.text;
import static org.telegram.messenger.AndroidUtilities.dp;

/** Reorder the native list after Telegram applies chat restrictions. Never add unavailable reactions. */
public final class NebulaQuickReactions extends BaseFragment {
    private static final int LIMIT = 7;
    private LinearLayout content;
    private final ArrayList<String> chosen = new ArrayList<>();
    private SharedPreferences settings;

    private static SharedPreferences prefs(int account) {
        long user = UserConfig.getInstance(account).getClientUserId();
        return ApplicationLoader.applicationContext.getSharedPreferences("nebula_reactions_" + user, 0);
    }

    private static ArrayList<String> read(SharedPreferences prefs) {
        ArrayList<String> list = new ArrayList<>();
        for (String emoji : prefs.getString("order", "").split(" ")) {
            if (!emoji.isEmpty() && !list.contains(emoji)) list.add(emoji);
            if (list.size() == LIMIT) break;
        }
        return list;
    }

    static ArrayList<String> previewOrder(int account) {
        SharedPreferences store = prefs(account);
        return store.getBoolean("enabled", false) ? read(store) : new ArrayList<>();
    }

    public static boolean large(int account) {
        return prefs(account).getBoolean("large", false);
    }

    public static void prioritize(int account, List<VisibleReaction> allowed) {
        SharedPreferences settings = prefs(account);
        if (settings.getBoolean("enabled", false)) reorder(allowed, read(settings));
    }

    static void reorder(List<VisibleReaction> allowed, List<String> order) {
        int position = 0;
        for (String emoji : order) {
            while (position < allowed.size() && allowed.get(position).isStar) position++;
            for (int i = position; i < allowed.size(); i++) {
                VisibleReaction reaction = allowed.get(i);
                if (!reaction.isStar && reaction.documentId == 0 && emoji.equals(reaction.emojicon)) {
                    if (i != position) allowed.add(position, allowed.remove(i));
                    position++;
                    break;
                }
            }
        }
    }

    @Override public View createView(Context c) {
        settings = prefs(currentAccount);
        chosen.clear();
        chosen.addAll(read(settings));
        NebulaFormUi.bar(this, actionBar, c, text("Быстрые реакции", "Quick reactions"));
        content = NebulaFormUi.column(c);
        render();
        return fragmentView = NebulaSettingsLayout.wrap(c, actionBar, NebulaFormUi.scroll(c, content), -71);
    }

    private void saveOrder() {
        settings.edit().putString("order", android.text.TextUtils.join(" ", chosen))
                .putBoolean("enabled", !chosen.isEmpty()).apply();
        render();
    }

    private void render() {
        Context c = content.getContext();
        content.removeAllViews();
        content.addView(NebulaMenuPreview.reactions(c, this, emoji -> {
            String[] options = {text("На первое место", "Move to front"), text("Убрать", "Remove")};
            showDialog(new NebulaDialog.Builder(c).setTitle(emoji).setItems(options, (dialog, index) -> {
                chosen.remove(emoji);
                if (index == 0) chosen.add(0, emoji);
                saveOrder();
            }).create());
        }));
        NebulaCard card = new NebulaCard(c);
        boolean enabled = settings.getBoolean("enabled", false);
        card.add(new NebulaRow(c).title(text("Свои быстрые реакции", "Custom quick reactions"))
                .settingsLandingSize().trailing(NebulaRow.TRAIL_SWITCH).checked(enabled).withClick(v -> {
                    settings.edit().putBoolean("enabled", !enabled).apply();
                    render();
                }));
        boolean large = settings.getBoolean("large", false);
        card.add(new NebulaRow(c).title(text("Крупные реакции", "Larger reactions"))
                .subtitle(text("Увеличить эмодзи в меню сообщения", "Enlarge emoji in the message menu"), false)
                .settingsLandingSize().trailing(NebulaRow.TRAIL_SWITCH).checked(large).withClick(v -> {
                    settings.edit().putBoolean("large", !large).apply();
                    render();
                }));
        NebulaFormUi.group(content, text("Порядок реакций", "Reaction order"), card);
        content.addView(NebulaFormUi.note(c, text(
                "Выберите до семи реакций. Коснитесь эмодзи над сообщением, чтобы попробовать, или удерживайте выбранную реакцию для настройки.",
                "Choose up to seven reactions. Tap an emoji above the message to try it, or hold a chosen reaction to arrange it.")));
        NebulaCard grid = new NebulaCard(c);
        LinearLayout row = null;
        int n = 0;
        for (TLGen_AvailableReaction reaction : MediaDataController.getInstance(currentAccount).getEnabledReactionsList()) {
            String value = reaction.reaction;
            if (value == null || value.isEmpty()) continue;
            if (n++ % 5 == 0) {
                row = new LinearLayout(c);
                row.setWeightSum(5);
                grid.add(row);
            }
            boolean selected = chosen.contains(value);
            TextView button = emoji(c, value, selected);
            button.setEnabled(selected || chosen.size() < LIMIT);
            button.setAlpha(button.isEnabled() ? 1f : .4f);
            button.setOnClickListener(v -> {
                if (!chosen.remove(value) && chosen.size() < LIMIT) chosen.add(value);
                saveOrder();
            });
            row.addView(button, new LinearLayout.LayoutParams(0, dp(52), 1f));
        }
        if (n == 0) grid.add(NebulaFormUi.note(c, text("Реакции ещё не загружены. Откройте экран позже.", "Reactions are still loading. Reopen this screen later.")));
        NebulaFormUi.group(content, text("Доступные реакции", "Available reactions") + " · " + chosen.size() + "/" + LIMIT, grid);
    }

    private TextView emoji(Context c, String emoji, boolean selected) {
        TextView button = new TextView(c);
        button.setGravity(Gravity.CENTER);
        button.setTextSize(settings.getBoolean("large", false) ? 29 : 25);
        button.setText(org.telegram.messenger.Emoji.replaceEmoji(emoji, button.getPaint().getFontMetricsInt(), false));
        button.setSelected(selected);
        button.setContentDescription(emoji);
        if (selected) button.setBackgroundColor(NebulaTheme.stateLayer(NebulaTheme.of(c).primary(), .24f));
        return button;
    }
}
