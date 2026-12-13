package app.nebulagram.ui;

import java.util.ArrayList;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;

/** All forwarding routes must respect the original peer, even after editing a copy. */
public final class NebulaProtectedCopies {
    private NebulaProtectedCopies() { }

    public static boolean isProtected(int account, MessageObject object) {
        while (object instanceof NebulaForwardEditing.EditedMessage) {
            if (object.messageOwner == null || object.messageOwner.noforwards) return true;
            object = ((NebulaForwardEditing.EditedMessage) object).source;
        }
        if (object == null || object.messageOwner == null || object.messageOwner.noforwards) return true;
        MessagesController controller = MessagesController.getInstance(account);
        long peer = object.getDialogId();
        // An unknown source group cannot be assumed to allow copying.
        return (peer < 0 && controller.getChat(-peer) == null) || controller.isPeerNoForwards(peer);
    }

    public static boolean containsProtected(int account, ArrayList<MessageObject> messages) {
        for (MessageObject message : messages) if (isProtected(account, message)) return true;
        return false;
    }

    public static void error(String text) {
        AndroidUtilities.runOnUIThread(() -> android.widget.Toast.makeText(ApplicationLoader.applicationContext, text, android.widget.Toast.LENGTH_LONG).show());
    }
}
