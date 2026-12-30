package app.nebulagram.ui;

import org.telegram.tlgen.*;

import java.util.ArrayList;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.tgnet.TLRPC;

/** All forwarding routes must respect the original peer, even after editing a copy. */
public final class NebulaProtectedCopies {
    private NebulaProtectedCopies() { }

    public static boolean isProtected(int account, MessageObject object) {
        // A sender, its UI and its cached source must agree. Never use another
        // account's cached permissions, or assume an unloaded group is public.
        MessagesController controller = MessagesController.getInstance(account);
        while (object != null && object.currentAccount == account && object.messageOwner != null) {
            if (object.messageOwner.noforwards) return true;
            if (!(object instanceof NebulaForwardEditing.EditedMessage)) {
                long peer = object.getDialogId();
                if (peer == 0 || controller.isPeerNoForwards(peer)) return true;
                if (peer < 0) {
                    TLGen_Chat chat = controller.getChat(-peer);
                    if (chat == null || chat.noforwards) return true;
                    if (chat.migrated_to != null) {
                        TLGen_Chat migrated = controller.getChat(chat.migrated_to.channel_id);
                        if (migrated == null || migrated.noforwards) return true;
                    }
                }
                return false;
            }
            object = ((NebulaForwardEditing.EditedMessage) object).source;
        }
        return true;
    }

    public static boolean containsProtected(int account, ArrayList<MessageObject> messages) {
        if (messages == null) return true;
        for (MessageObject message : messages) if (isProtected(account, message)) return true;
        return false;
    }

    public static void error(String text) {
        AndroidUtilities.runOnUIThread(() -> android.widget.Toast.makeText(ApplicationLoader.applicationContext, text, android.widget.Toast.LENGTH_LONG).show());
    }
}
