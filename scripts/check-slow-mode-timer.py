"""Exercise the patched composer countdown against a controllable server clock."""
from pathlib import Path
import subprocess
import sys
import tempfile

native = (Path(sys.argv[1]) / 'TMessagesProj/src/main/java/org/telegram/ui/Components/ChatActivityEnterView.java').read_text(encoding='utf-8')
timer = native[native.index('    public void setSlowModeTimer('):native.index('    public void addTopView(')]
start = native.index('    public void setChatInfo(')
set_info = native[start:native.index('    public void checkRoundVideo()', start)]
source = r'''
class SlowModeTimerCheck {
    static class TLRPC {
        static class Chat { boolean slowmode_enabled = true, admin; }
        static class ChatFull { long id = 3; int slowmode_seconds = 30, slowmode_next_send_date = 130; boolean boosted; }
    }
    static class ChatObject {
        static boolean hasAdminRights(TLRPC.Chat c) { return c != null && c.admin; }
        static boolean isIgnoredChatRestrictionsForBoosters(TLRPC.ChatFull f) { return f != null && f.boosted; }
        static boolean isPossibleRemoveChatRestrictionsByBoosts(TLRPC.ChatFull f) { return f != null && f.boosted; }
    }
    static class ConnectionsManager {
        static int now = 100;
        static ConnectionsManager getInstance(int account) { return new ConnectionsManager(); }
        int getCurrentTime() { return now; }
    }
    static class AndroidUtilities {
        static Runnable pending;
        static void runOnUIThread(Runnable r, int delay) { pending = r; }
        static void cancelRunOnUIThread(Runnable r) { if (pending == r) pending = null; }
        static String formatDurationNoHours(int seconds, boolean unused) { return Integer.toString(seconds); }
    }
    static class SendMessagesHelper {
        static boolean uploading;
        static SendMessagesHelper getInstance(int account) { return new SendMessagesHelper(); }
        boolean isUploadingMessageIdDialog(long dialog) { return uploading; }
        boolean isSendingMessageIdDialog(long dialog) { return false; }
    }
    static class Account {
        TLRPC.Chat chat = new TLRPC.Chat();
        Account getMessagesController() { return this; }
        TLRPC.Chat getChat(long id) { return chat; }
        void loadFullChat(long id, int guid, boolean force) { }
    }
    static class Button {
        String text;
        void setText(String t) { text = t; }
        String getText() { return text; }
        void setPremiumMode(boolean value) { }
    }
    interface Delegate { void onUpdateSlowModeButton(Button b, boolean show, CharSequence t); }
    interface Emoji { void setChatInfo(TLRPC.ChatFull info); }
    final Account accountInstance = new Account();
    final Button slowModeButton = new Button();
    Delegate delegate;
    Emoji emojiView;
    int currentAccount, slowModeTimer;
    long dialog_id = -3;
    TLRPC.ChatFull info;
    Runnable updateSlowModeRunnable;
    boolean showsTimer;
    boolean isInScheduleMode() { return false; }
    void checkSendButton(boolean animated) { showsTimer = slowModeTimer > 0; }
    void expect(String expected) {
        if (!java.util.Objects.equals(expected, getSlowModeTimer()) || showsTimer != (expected != null)
                || (AndroidUtilities.pending != null) != (expected != null)) {
            throw new AssertionError("expected " + expected + ", got " + getSlowModeTimer());
        }
    }
    public static void main(String[] args) {
        var composer = new SlowModeTimerCheck();
        var chatInfo = new TLRPC.ChatFull();
        composer.setChatInfo(chatInfo); composer.expect("30");
        ConnectionsManager.now = 112;
        AndroidUtilities.pending.run(); composer.expect("18");
        chatInfo.boosted = true;
        composer.setChatInfo(chatInfo); composer.expect(null);
        chatInfo.boosted = false;
        composer.setChatInfo(chatInfo); composer.expect("18");
        composer.accountInstance.chat.admin = true;
        AndroidUtilities.pending.run(); composer.expect(null);
        composer.accountInstance.chat.admin = false;
        composer.setChatInfo(chatInfo); composer.expect("18");
        composer.accountInstance.chat.slowmode_enabled = false;
        AndroidUtilities.pending.run(); composer.expect(null);
        composer.accountInstance.chat.slowmode_enabled = true;
        composer.setChatInfo(chatInfo); composer.expect("18");
        composer.setChatInfo(null); composer.expect(null);
        composer.setChatInfo(chatInfo); composer.expect("18");
        ConnectionsManager.now = 130;
        AndroidUtilities.pending.run(); composer.expect(null);
        SendMessagesHelper.uploading = true;
        composer.updateSlowModeText(); composer.expect("30");
        SendMessagesHelper.uploading = false;
        AndroidUtilities.pending.run(); composer.expect(null);
        System.out.println("Slow-mode timer: countdown, expiry, upload completion and exemption resets passed");
    }
''' + timer + set_info + '\n}\n'

with tempfile.TemporaryDirectory(prefix='nebula-slow-mode-') as directory:
    file = Path(directory) / 'SlowModeTimerCheck.java'
    file.write_text(source, encoding='utf-8')
    subprocess.run(['java', str(file)], check=True)
