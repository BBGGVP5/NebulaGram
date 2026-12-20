#!/usr/bin/env python3
"""Exercise the actual archive controller callbacks with a fake dispatcher and no Telegram account."""
import subprocess
import sys
import tempfile
from pathlib import Path

tree = Path(sys.argv[1]) / 'TMessagesProj/src/main/java/org/telegram'
source = (tree / 'ui/DialogsActivity.java').read_text(encoding='utf-8')
code = source[source.index('    private boolean nebulaCanRemoveArchived'):source.index('    private void showArchiveHelp()')]
code = code.replace('app.nebulagram.ui.', '').replace('android.widget.', '').replace('android.os.', '')
assert 'NebulaFeatureSettings.visibleDialogs' not in source
assert 'true, this::nebulaLoadArchive' in source
assert 'nebulaFolderAction(() -> presentFragment(new FilterCreateActivity()))' in source
search = (tree / 'ui/Adapters/DialogsSearchAdapter.java').read_text(encoding='utf-8')
assert '"архив".startsWith(q)' in search and '"archive".startsWith(q)' in search
config = (tree / 'messenger/SharedConfig.java').read_text(encoding='utf-8')
assert 'nebulaPrefs.edit().remove("hide_archive").apply()' in config

harness = r"""
import java.util.*;
public class ArchiveTest {
    static int currentAccount, delete = 3, communityId;
    static long owner = 42;
    static boolean onlySelect, archive = true, requireAuth;
    static Runnable confirm, commit, task, authenticate;
    static AlertDialog progress;
    static class SystemClock {static long now; static long uptimeMillis(){return now;}}
    static class AndroidUtilities {
        static void runOnUIThread(Runnable r){ r.run(); }
        static void runOnUIThread(Runnable r,long delay){ task = r; }
    }
    static class R {static class string {static int Delete;}}
    static String getString(int n){return "Delete";}
    static class TLRPC {
        static class Chat {}
        static class Dialog {long id; int folder_id=1; Dialog(long id){this.id=id;}}
    }
    static class DialogObject {
        static boolean isUserDialog(long id){return id > 0;}
        static boolean isEncryptedDialog(long id){return false;}
        static boolean isChatDialog(long id){return id < 0;}
        static boolean isFolderDialogId(long id){return id==17;}
        static int getEncryptedChatId(long id){return 0;}
    }
    static class NebulaChatLocks {
        static long locked = 13;
        static boolean protectedChat(int account,long id){return id==locked;}
    }
    static class NebulaText {static String text(String ru,String en){return en;}}
    static class Toast {
        static int LENGTH_LONG, LENGTH_SHORT;
        static Toast makeText(Object context,String text,int length){return new Toast();}
        void show(){}
    }
    static class MessagesController {
        Map<Long,TLRPC.Dialog> dialogs_dict=new LinkedHashMap<>();
        boolean ready=true, transaction, loading;
        int pages;
        boolean isPromoDialog(long id, boolean b){return id==14;}
        Object getUser(long id){return id==16 ? null : new Object();}
        Object getEncryptedChat(int n){return null;}
        TLRPC.Chat getChat(long id){return new TLRPC.Chat();}
        boolean isDialogsEndReached(int folder){return ready;}
        boolean isServerDialogsEndReached(int folder){return ready;}
        boolean isLoadingDialogs(int folder){return loading;}
        void loadDialogs(int folder,int offset,int size,boolean cached){check(folder==1);pages++;}
        Collection<TLRPC.Dialog> getDialogs(int id){check(id==1);return dialogs_dict.values();}
        void setDialogsInTransaction(boolean t){transaction=t;}
        void checkIfFolderEmpty(int folder){check(folder==1);}
    }
    static class NebulaDeleteAuthentication {
        static boolean guard(ArchiveTest host, Runnable r){if(requireAuth)authenticate=r;return requireAuth;}
    }
    static class AlertsCreator {
        static void showSimpleConfirmAlert(ArchiveTest a,String title,String message,String button,boolean red,Runnable r){
            check(red && message.contains("delete — 3.")); confirm=r;
        }
    }
    static class AlertDialog {
        static int ALERT_TYPE_SPINNER;
        boolean visible;
        AlertDialog(Object activity,int mode){}
        void setCancelable(boolean v){check(v);}
        void dismiss(){visible=false;}
        boolean isShowing(){return visible;}
    }
    static class UndoView {
        static int ACTION_DELETE_FEW;
        void showWithAction(ArrayList<Long> ids,int action,Object a,Object b,Runnable apply,Runnable cancel){
            check(ids.equals(Arrays.asList(1L,-2L,3L))); commit=apply;
        }
    }
    static MessagesController mc=new MessagesController();
    static ArrayList<Long> removed = new ArrayList<>();
    Object getContext(){return this;}
    Object getParentActivity(){return this;}
    ArchiveTest getUserConfig(){return this;}
    long getClientUserId(){return owner;}
    MessagesController getMessagesController(){return mc;}
    boolean isArchive(){return archive;}
    boolean isFinishing(){return false;}
    boolean isPaused(){return false;}
    void showDialog(AlertDialog d){progress=d; d.visible=true;}
    UndoView getUndoView(){return new UndoView();}
    void performDeleteOrClearDialogAction(int type,long id,TLRPC.Chat chat,boolean bot,boolean revoke){
        check(mc.transaction && type==delete && !bot && !revoke && (chat!=null)==(id<0));
        removed.add(id);
    }
    static void check(boolean value){if(!value)throw new AssertionError();}
    public static void main(String[] args) {
        ArchiveTest host=new ArchiveTest();
        for(long id:new long[]{1,-2,3,13,14,15,16,17,42}) mc.dialogs_dict.put(id,new TLRPC.Dialog(id));
        mc.dialogs_dict.get(15L).folder_id=0;
        archive=false; host.nebulaLoadArchive();check(progress==null);
        archive=true; onlySelect=true; host.nebulaLoadArchive();check(progress==null);
        onlySelect=false; mc.ready=false; host.nebulaLoadArchive();check(mc.pages==1 && confirm==null);
        progress.dismiss();task.run();check(confirm==null);
        host.nebulaLoadArchive();SystemClock.now=46000;task.run();check(!progress.visible && confirm==null);
        mc.ready=true;requireAuth=true;host.nebulaLoadArchive();check(confirm==null && authenticate!=null);
        requireAuth=false;authenticate.run();check(confirm!=null && commit==null && removed.isEmpty());
        confirm.run();check(commit!=null && removed.isEmpty());
        owner=43;commit.run();check(removed.isEmpty());
        owner=42;host.nebulaLoadArchive();confirm.run();
        mc.dialogs_dict.get(1L).folder_id=0;
        mc.dialogs_dict.put(5L,new TLRPC.Dialog(5));
        NebulaChatLocks.locked=3;
        commit.run();check(!mc.transaction && removed.equals(Arrays.asList(-2L)));
    }
"""
with tempfile.TemporaryDirectory() as tmp:
    path = Path(tmp, 'ArchiveTest.java')
    path.write_text(harness + code + '}\n', encoding='utf-8')
    subprocess.run(['javac', '-encoding', 'UTF-8', str(path)], check=True)
    subprocess.run(['java', '-cp', tmp, 'ArchiveTest'], check=True)
print('Archive loading, cancellation, timeout, auth, confirmation, undo and scope checks passed')
