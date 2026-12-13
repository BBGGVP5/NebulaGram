#!/usr/bin/env python3
"""Exercise the actual Android guards on synthetic peers, and verify native action wiring.
No device, account, network or Telegram messages are used. Not an iOS build or UI test.
"""
from pathlib import Path
import re
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[1]


def added(name):
    lines = (ROOT / 'patches' / name).read_text(encoding='utf-8').splitlines()
    return '\n'.join(line[1:] for line in lines if line.startswith('+') and not line.startswith('+++'))


android = added('android/0449-message-selection-and-private-reply.patch')
extra = added('android/0478-message-menu-optional-actions.patch')
for base, optional in [('OPTION_REPLY', 'NEBULA_REPLY_PRIVATE'), ('OPTION_COPY', 'NEBULA_SELECT_TEXT')]:
    check = '                || !app.nebulagram.ui.NebulaMessageMenuSettings.visible('
    guard = check + optional + ')'
    anchor = check + base + ')'
    assert guard in extra and android.count(anchor) == 1
    android = android.replace(anchor, anchor + '\n' + guard)
ios = added('ios/0161-message-selection-and-private-reply.patch')
swift = (ROOT / 'platform/ios/overlay/submodules/TelegramUI/Sources/Chat/NebulaMessageMenuSource.swift').read_text(encoding='utf-8')
for source, required in [
    (android, ('options.contains(OPTION_REPLY) && options.contains(OPTION_FORWARD)',
               'options.contains(OPTION_COPY)', 'onViewDetachedFromWindow',
               'view.removeOnAttachStateChangeListener(this)', 'postOnAnimation',
               'select(cell, 0, shown.length())', 'finishOneTouchSelection()',
               'checkCanOpenChat(args, this)', 'destination.showFieldPanelForReplyQuote(message, null)')),
    (ios, ('location == nil && updatedMessages.count == 1', '!data.messageActions.isCopyProtected',
           'data.messageActions.options.contains(.forward)', 'nebulaMenu?.selectAction()',
           'nebulaMenu?.privateAction(author: author)')),
    (swift, ('self.id == message.id', '!state.copyProtectionEnabled', '!state.myCopyProtectionEnabled',
             '!message.isCopyProtected()', '!message.containsSecretMedia', 'viewOnceTimeout',
             '!NebulaDeletedMessages.isRetained(message)', 'content.beginTextSelection(range: nil, displayMenu: true)',
             'message.flags.contains(.Incoming)', 'message.forwardInfo == nil', 'message.author as? TelegramUser',
             'case .Member = group.membership', 'case .member = group.participationStatus',
             'index != nil', 'case .known(false) = blocked', 'case let .personal(value)', '!requiresPremium',
             'stars == nil', 'self.groupAuthor(original._asMessage()) == author', 'permissions.options.contains(.forward)',
             'target.chatLocation.peerId == author', 'draft.synchronizeableInputState == nil',
             'draft.mediaDraftState == nil', 'ReplyMessageSubject(messageId: self.id, quote: nil',
             'chat.activateInput(type: .text)')),
]:
    for symbol in required:
        if symbol not in source:
            raise AssertionError('missing native menu guard: ' + symbol)
    if re.search(r'ClipboardManager|addToClipboard|UIPasteboard|SendMessagesHelper|\.sendMessage\(|\.enqueueMessages\(|\.forwardMessages\(', source):
        raise AssertionError('menu actions may neither copy nor send automatically')


def actual(name):
    match = re.search(r'^    private [\w]+ ' + name + r'\([^\n]*\) \{.*?^    \}', android, re.M | re.S)
    if match is None:
        raise AssertionError(name)
    return match.group()


# Lightweight doubles for the exact guard methods extracted from the Android patch.
fixture = """
import java.util.ArrayList;
public class ChatActivity {
    static final int OPTION_COPY = 3, OPTION_REPLY = 8, OPTION_FORWARD = 2;
    static final int NEBULA_REPLY_PRIVATE = 0x4e5052, NEBULA_SELECT_TEXT = 0x4e5354;
    static final class TLRPC {
        static class Peer { long user_id = 17; }
        static class TL_peerUser extends Peer {}
        static class User { boolean min, support, bot, restricted; long access_hash = 42, send_paid_messages_stars; }
        static class UserFull { boolean blocked, contact_require_premium; long send_paid_messages_stars; }
        static class Dialog { int top_message = 11; }
        static class DraftMessage {}
        static class TL_draftMessageEmpty extends DraftMessage {}
    }
    static class Message {
        Object action; boolean noforwards; TLRPC.Peer from_id = new TLRPC.TL_peerUser();
    }
    static class Layout {
        String text = "caption", joinedText = "rich";
        ArrayList<Integer> textBlocks = new ArrayList<>(java.util.List.of(1)), textLayoutBlocks = textBlocks;
    }
    static class MessageObject {
        static final int TYPE_TEXT = 0, TYPE_ARTICLE = 1, TYPE_PAID_MEDIA = 2;
        Message messageOwner = new Message(); int currentAccount, type;
        long group; boolean deleted, isRestrictedMessage, once, out, forwarded, ephemeral;
        long getDialogId(){ return -9; } int getId(){ return 12; } long getGroupIdForUse(){ return group; }
        boolean isSponsored(){return false;} boolean isEphemeral(){return ephemeral;}
        boolean isSecretMedia(){return false;} boolean isVoiceOnce(){return once;}
        boolean isRoundOnce(){return false;} boolean isHiddenSensitive(){return false;}
        boolean needDrawBluredPreview(){return false;} boolean hasExtendedMediaPreview(){return false;}
        boolean hasRevealedExtendedMedia(){return false;} boolean isInvoice(){return false;}
        boolean isExpiredStory(){return false;} boolean isPaidSuggestedPostProtected(){return false;}
        boolean isOut(){return out;} boolean isForwarded(){return forwarded;}
        String messageText = "body"; Layout richLayout; ArrayList<Integer> textLayoutBlocks = new Layout().textBlocks;
    }
    static class ChatObject {
        long id = 9; boolean left, broadcast;
        static boolean isNotInChat(ChatObject c){return c.left;}
        static boolean isChannelAndNotMegaGroup(ChatObject c){return c.broadcast;}
        static boolean isMonoForum(ChatObject c){return false;}
    }
    static class UserObject {
        static long VERIFY = 333;
        static boolean isService(long id){return id == 777000;}
        static boolean isDeleted(TLRPC.User u){return false;} static boolean isAnonymous(TLRPC.User u){return false;}
        static boolean isReplyUser(TLRPC.User u){return false;}
    }
    static class UserConfig {
        static int selectedAccount;
        boolean isPremium(){return false;} long getClientUserId(){return 5;}
    }
    static class MessagesController {
        TLRPC.User user = new TLRPC.User(); TLRPC.UserFull info = new TLRPC.UserFull();
        TLRPC.Dialog dialog = new TLRPC.Dialog();
        class Dict { TLRPC.Dialog get(long id){return dialog;} int indexOfKey(long id){return -1;} }
        Dict dialogs_dict = new Dict(), blockePeers = new Dict();
        TLRPC.User getUser(long id){return user;} TLRPC.UserFull getUserFull(long id){return info;}
        boolean frozen, noforwards, blocked, accessible = true;
        boolean isFrozen(){return frozen;} boolean isPeerNoForwards(long id){return noforwards;}
        Object isUserContactBlocked(long id, boolean cache){if(!cache) throw new AssertionError(); return blocked ? this : null;}
        long getSendPaidMessagesStars(long id){return 0;}
        boolean checkCanOpenChat(Bundle b, ChatActivity c){return accessible;}
    }
    static boolean ios, retained; static int hidden;
    static class app { static class nebulagram { static class ui {
        static class NebulaMenuStyle {static boolean enabled(){return ios;}}
        static class NebulaMessageMenuSettings {static boolean visible(int action){return action != hidden;}}
        static class NebulaDeletedArchive {static boolean isDeleted(int a,long d,int i){return retained;}}
        static class NebulaText {static String text(String ru,String en){return en;}}
    }}}
    static class TextUtils {static boolean isEmpty(String s){return s == null || s.isEmpty();}}
    static class BaseCell {}
    class ChatMessageCell extends BaseCell {
        MessageObject shown = msg; Layout caption;
        boolean isAttachedToWindow(){return true;} MessageObject getMessageObject(){return shown;}
        boolean hasCaptionLayout(){return caption != null;} Layout getCaptionLayout(){return caption;}
    }
    static class Bundle {void putLong(String key,long id){ if(!"user_id".equals(key) || id != 17) throw new AssertionError(); }}
    static class R {static class drawable {static int msg_message;}}
    static class BulletinFactory {
        static BulletinFactory of(ChatActivity c){return new BulletinFactory();}
        BulletinFactory createSimpleBulletin(int id,String text){return this;} void show(){}
    }
    ChatObject currentChat = new ChatObject(); Object currentEncryptedChat;
    long dialog_id = -9; int currentAccount, chatMode;
    MessagesController mc = new MessagesController(); MessageObject msg = new MessageObject();
    ChatMessageCell cell = new ChatMessageCell();
    TLRPC.DraftMessage draft; Object voice;
    ChatActivity getMediaDataController(){return this;}
    TLRPC.DraftMessage getDraft(long id,int topic){return draft;} Object getDraftVoice(long id,int topic){return voice;}
    MessagesController getMessagesController(){return mc;} UserConfig getUserConfig(){return new UserConfig();}
    boolean isReport(){return false;} boolean isPeerNoForwards(){return false;}
    BaseCell findMessageCell(int id,boolean visible){return cell;}
    ChatActivity(){} ChatActivity(Bundle args){} void setCurrentAccount(int account){}
    static int opened, subjects; static MessageObject source;
    boolean presentFragment(ChatActivity destination){opened++; return true;}
    void showFieldPanelForReplyQuote(MessageObject message, Object quote){
        if (message != source || quote != null) throw new AssertionError("altered reply subject");
        subjects++;
    }
""" + '\n'.join(actual(name) for name in ('nebulaCanUseMessage','nebulaCanSelect','nebulaPrivateReplyPeer','nebulaReplyToAuthor')) + """
    static int count;
    static void run(String name, java.util.function.Consumer<ChatActivity> change, boolean select, boolean reply) {
        ChatActivity c = new ChatActivity();
        source = c.msg; retained = false; hidden = 0; ios = true; opened = subjects = UserConfig.selectedAccount = 0;
        change.accept(c);
        boolean selectable = c.nebulaCanSelect(c.cell, c.msg);
        c.nebulaReplyToAuthor(c.msg);
        if (selectable != select || opened != (reply ? 1 : 0) || subjects != opened)
            throw new AssertionError(name + " selectable=" + selectable + ", destinations=" + opened + ", subjects=" + subjects);
        count++;
    }
    public static void main(String[] args) {
        run("eligible", c->{}, true, true);
        run("plain style", c->ios=false, false, true);
        run("caption", c->{ c.msg.type=4; c.cell.caption=new Layout(); }, true, true);
        run("rich", c->{ c.msg.type=1; c.msg.richLayout=new Layout(); }, true, true);
        run("unrendered", c->c.msg.textLayoutBlocks.clear(), false, true);
        run("recycled cell", c->c.cell.shown=new MessageObject(), false, false);
        run("text selection hidden", c->hidden=NEBULA_SELECT_TEXT, false, true);
        run("private reply hidden", c->hidden=NEBULA_REPLY_PRIVATE, true, false);
        run("copy hidden", c->hidden=OPTION_COPY, false, true);
        run("reply hidden", c->hidden=OPTION_REPLY, true, false);
        run("forward hidden", c->hidden=OPTION_FORWARD, true, false);
        run("peer protected", c->c.mc.noforwards=true, false, false);
        run("protected", c->c.msg.messageOwner.noforwards=true, false, false);
        run("secret", c->c.currentEncryptedChat=c, false, false);
        run("once", c->c.msg.once=true, false, false);
        run("ephemeral", c->c.msg.ephemeral=true, false, false);
        run("album", c->c.msg.group=9, false, false);
        run("restricted", c->c.msg.isRestrictedMessage=true, false, false);
        run("paid content", c->c.msg.type=2, false, false);
        run("retained", c->retained=true, false, false);
        run("wrong account", c->c.msg.currentAccount=1, false, false);
        run("outgoing", c->c.msg.out=true, true, false);
        run("forwarded", c->c.msg.forwarded=true, true, false);
        run("anonymous", c->c.msg.messageOwner.from_id=new TLRPC.Peer(), true, false);
        run("self", c->c.msg.messageOwner.from_id.user_id=5, true, false);
        run("bot", c->c.mc.user.bot=true, true, false);
        run("no hash", c->c.mc.user.access_hash=0, true, false);
        run("left group", c->c.currentChat.left=true, true, false);
        run("broadcast", c->c.currentChat.broadcast=true, true, false);
        run("missing chat", c->c.mc.dialog=null, true, false);
        run("empty chat", c->c.mc.dialog.top_message=0, true, false);
        run("unknown block state", c->c.mc.info=null, true, false);
        run("blocked", c->c.mc.info.blocked=true, true, false);
        run("frozen", c->c.mc.frozen=true, true, false);
        run("premium required", c->c.mc.info.contact_require_premium=true, true, false);
        run("paid recipient", c->c.mc.user.send_paid_messages_stars=2, true, false);
        run("contact denied", c->c.mc.blocked=true, true, false);
        run("navigation denied", c->c.mc.accessible=false, true, false);
        run("text draft", c->c.draft=new TLRPC.DraftMessage(), true, false);
        run("voice draft", c->c.voice=c, true, false);
        System.out.println("Android menu guards: " + count + " offline fixture scenarios passed");
    }
}
"""

with tempfile.TemporaryDirectory(prefix='nebula-message-policy-') as tmp:
    path = Path(tmp) / 'ChatActivity.java'
    path.write_text(fixture, encoding='utf-8')
    subprocess.run(['javac', '-proc:none', '--release', '17', '-encoding', 'UTF-8', str(path)], cwd=tmp, check=True)
    subprocess.run(['java', '-cp', tmp, 'ChatActivity'], cwd=tmp, check=True)
print('Android/iOS selection + private reply wiring: OK; native UI test still required')
