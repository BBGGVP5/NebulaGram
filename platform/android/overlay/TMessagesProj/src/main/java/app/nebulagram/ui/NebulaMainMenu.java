package app.nebulagram.ui;

import android.os.Bundle;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.CallLogActivity;
import org.telegram.ui.ContactsActivity;
import org.telegram.ui.DialogsActivity;
import org.telegram.ui.Components.ItemOptions;

/** Main-screen destinations that remain reachable with hidden bottom tabs. */
public final class NebulaMainMenu {
    private NebulaMainMenu() { }

    public static void addChatActions(BaseFragment host, ItemOptions menu) {
        menu.add(R.drawable.msg_contacts, LocaleController.getString(R.string.Contacts), () ->
                host.presentFragment(new ContactsActivity(null)));
        menu.add(R.drawable.msg_calls, LocaleController.getString(R.string.Calls), () -> {
            Bundle args = new Bundle();
            args.putBoolean("needFinishFragment", false);
            args.putBoolean("hasMainTabs", false);
            host.presentFragment(new CallLogActivity(args));
        });
        NebulaMenuDivider.add(menu, host.getParentActivity(), host.getResourceProvider());
        menu.add(R.drawable.msg_archive, LocaleController.getString(R.string.ArchivedChats), () -> {
            Bundle args = new Bundle();
            args.putInt("folderId", 1);
            host.presentFragment(new DialogsActivity(args));
        });
    }

    public static void addNavigation(BaseFragment host, ItemOptions menu) {
        NebulaMenuDivider.add(menu, host.getParentActivity(), host.getResourceProvider());
        menu.add(R.drawable.msg_channel, NebulaText.text("Лента", "Feed"), () ->
                host.presentFragment(new NebulaFeedFragment(host.getCurrentAccount())));
    }
}
