"""Recipient-picker regression tests. Compile real patched methods with in-memory account/page fixtures."""
from pathlib import Path
import subprocess
import sys
import tempfile

root = Path(__file__).resolve().parents[1]
src = (Path(sys.argv[1]) if len(sys.argv) > 1 else root / 'vendor/telegram-android') / 'TMessagesProj/src/main/java/org/telegram'
activity = (src / 'ui/DialogsActivity.java').read_text(encoding='utf-8')
controller = (src / 'messenger/MessagesController.java').read_text(encoding='utf-8')
storage = (src / 'messenger/MessagesStorage.java').read_text(encoding='utf-8')


def method(text, signature):
    start = text.index(signature)
    pos = text.index('{', start) + 1
    depth = 1
    while depth:
        depth += (text[pos] == '{') - (text[pos] == '}')
        pos += 1
    return text[start:pos]


switch = method(activity, 'public void switchToCurrentSelectedMode(')
assert switch.index('selectDialogFilter(') < switch.index('loadForwardFolderMembers(filter)') < switch.index('checkListLoad(')
assert 'return dialogFilter.dialogsForward;' in method(activity, 'public ArrayList<TLRPC.Dialog> getDialogsArray(')
assert 'checkListLoad(viewPage);' in method(activity, 'private void reloadViewPageDialogs(')
assert 'getPageFilter(page) != filters.get(page.selectedType)' in activity
assert 'archivedDialogsCount' not in controller
assert 'loadFilterCachedDialogsInternal(null, ids);' in storage
assert 'WHERE d.did IN (%s)' in storage
sort = method(controller, 'public void sortDialogs(LongSparseArray<TLRPC.Chat> chatsDict)')
a = sort.index('if (canAddToForward(d) && d.folder_id == 0)')
b = sort.index('ArrayList<MessageObject> messageObjects = dialogMessage.get(d.id);', a)
assert b < sort.index('if (maxDate < dialogsLoadedTillDate)')
assert 'sortingDialogFilter.includesDialog(' in sort and 'if (canAddToForward(d, sortingDialogFilter))' in sort[:a]
update = method(controller, 'public void updateFilterDialogs(DialogFilter filter)')
assert update.index('filter.includesDialog(') < update.index('if (canAddToForward(d, filter))') < update.index('dialogsForward.add(d);')
assert sort.index('dialogsForward.addAll(nebulaArchivedForward);') < sort.index('if (!selfAdded)')
flags = controller[controller.index('public static int DIALOG_FILTER_FLAG_CONTACTS'):controller.index('public static class DialogFilter {')]

java = r"""
import java.util.*;
class ForwardFixture {
    static final int DIALOGS_TYPE_FORWARD = 3, DIALOGS_TYPE_FOLDER1 = 7, DIALOGS_TYPE_FOLDER2 = 8;
    static final class TLRPC {
        static class Dialog {
            long id; int folder_id, unread_mentions_count;
            Dialog(long id, int folder) { this.id = id; folder_id = folder; }
        }
        static class User {boolean contact, bot, self;}
        static class Chat {boolean megagroup, gigagroup, canPost, admin, collapsed;}
    }
    static class ChatObject {
        static boolean hasAdminRights(TLRPC.Chat c){return c.admin;}
        static boolean canPost(TLRPC.Chat c){return c.canPost;}
        static boolean isChannel(TLRPC.Chat c){return true;}
        static boolean isCommunity(TLRPC.Chat c){return false;}
        static boolean isChatCollapsedInCommunity(int a, TLRPC.Chat c){return c.collapsed;}
        static boolean isUserCollapsedInCommunity(int a, TLRPC.User u){return false;}
    }
    static class DialogObject {
        static boolean isEncryptedDialog(long did){return false;}
        static boolean isChannel(TLRPC.Dialog d){return d.id<0;}
    }
    static class ContactsController {boolean isContact(long id){return false;}}
    static class AccountInstance {
        final MessagesController mc = new MessagesController();
        MessagesController getMessagesController(){return mc;}
        int getCurrentAccount(){return 1;}
        ContactsController getContactsController(){return new ContactsController();}
    }
    static class MessagesController {
        FLAGS
        static class DialogFilter {
            boolean locked; int flags;
            ArrayList<Long> alwaysShow = new ArrayList<>(), neverShow = new ArrayList<>();
            boolean isDefault(){return false;}
            boolean isReadForFilter(MessagesController mc, TLRPC.Dialog d){return false;}
            INCLUDES
        }
        int currentAccount=1;
        Map<Long,TLRPC.Chat> chats = new HashMap<>();
        Map<Long,TLRPC.Dialog> loaded = new HashMap<>();
        DialogFilter[] selectedDialogFilter = new DialogFilter[2];
        TLRPC.Dialog getDialog(long id){return loaded.get(id);}
        TLRPC.User getUser(long id){return new TLRPC.User();}
        TLRPC.Chat getChat(long id){return chats.computeIfAbsent(id,k->new TLRPC.Chat());}
        boolean isDialogMuted(long id, int x){return false;}
        boolean isNewsOnlyDialog(long id){return false;}
        ELIGIBLE
        List<Long> forward(List<TLRPC.Dialog> allDialogs) {
            ArrayList<TLRPC.Dialog> dialogsForward=new ArrayList<>(), nebulaArchivedForward=new ArrayList<>();
            long selfId=10; boolean selfAdded=false;
            for (TLRPC.Dialog d: allDialogs) { PROJECT }
            dialogsForward.addAll(nebulaArchivedForward);
            return dialogsForward.stream().map(d -> d.id).toList();
        }
        List<String> pages = new ArrayList<>();
        boolean[] cacheEnd = {false,false}, remoteEnd = {false,false}, loading = {false,false};
        boolean isDialogsEndReached(int id){return cacheEnd[id];}
        boolean isServerDialogsEndReached(int id){return remoteEnd[id];}
        boolean isLoadingDialogs(int id){return loading[id];}
        void loadDialogs(int id,int offset,int size,boolean cache){
            if (loading[id]) return;
            loading[id]=true;
            pages.add(id+":"+size+":"+cache);
        }
    }
    static class Queue {
        Deque<Runnable> calls = new ArrayDeque<>();
        void postRunnable(Runnable r){calls.add(r);}
        void run(){while(!calls.isEmpty())calls.removeFirst().run();}
    }
    static class Storage {
        long owner=11;
        Queue storageQueue=new Queue();
        LinkedHashSet<Long> ids;
        Storage getUserConfig(){return this;}
        long getClientUserId(){return owner;}
        void loadFilterCachedDialogsInternal(HashSet<Long> exclude, LinkedHashSet<Long> ids){
            if (exclude!=null) throw new AssertionError();
            this.ids=ids;
        }
        LOAD_IDS
    }
    static class AndroidUtilities {
        static Queue queue=new Queue();
        static void runOnUIThread(Runnable r){queue.postRunnable(r);}
    }
    static class View {static final int VISIBLE=0;}
    static class Tabs {int getVisibility(){return 0;} boolean isAnimatingIndicator(){return false;}}
    static class RecyclerView {
        static final int NO_POSITION = -1;
        static class ViewHolder {int getItemViewType(){return 0;}}
        ViewHolder findViewHolderForAdapterPosition(int pos){return null;}
    }
    static class ViewPage {int dialogsType=3; RecyclerView listView=new RecyclerView();}
    Tabs filterTabsView;
    boolean tabsAnimationInProgress, startedTracking, floatingForceVisible, isPaused, dialogsListFrozen;
    int initialDialogsType=3, folderId, communityId, currentAccount=1, count;
    final ViewPage page=new ViewPage();
    ViewPage[] viewPages={page,new ViewPage()};
    final AccountInstance account=new AccountInstance();
    final MessagesController mc=account.mc;
    final Storage store=new Storage();
    MessagesController getMessagesController(){return mc;}
    Storage getMessagesStorage(){return store;}
    void hideFloatingButton(boolean hidden){}
    boolean isPageUnreadOnly(ViewPage p){return false;}
    List<Integer> getDialogsArray(int account,int type,int folder,boolean frozen){return Collections.nCopies(count,0);}
    PAGE_FILTER
    MISSING
    LOAD_MEMBERS
    CHECK_LOAD
    void pages(int last, String... expected) {
        mc.pages.clear();
        checkListLoad(page, Math.min(0,last), last);
        AndroidUtilities.queue.run();
        if (!mc.pages.equals(Arrays.asList(expected))) throw new AssertionError(mc.pages+" expected "+Arrays.toString(expected));
        Arrays.fill(mc.loading,false);
    }
    void test() {
        // Cold, partially cached, exhausted, in-flight, offscreen and stale requests.
        pages(-1,"0:100:true","1:100:true");
        mc.cacheEnd[0]=mc.remoteEnd[0]=true;
        count=41; pages(8); pages(31,"1:100:true");
        mc.cacheEnd[1]=true; pages(40,"1:100:false");
        mc.loading[1]=true; pages(40);
        mc.remoteEnd[1]=true; pages(40);
        mc.remoteEnd[1]=false; isPaused=true; pages(40); isPaused=false;
        checkListLoad(page,0,40); currentAccount=2; AndroidUtilities.queue.run();
        assert mc.pages.isEmpty(); currentAccount=1;
        initialDialogsType=0; page.dialogsType=0; pages(40); // ordinary home must not page archive
        initialDialogsType=3; page.dialogsType=7; count=0; pages(-1); // unbound slot
        MessagesController.DialogFilter f = new MessagesController.DialogFilter();
        mc.selectedDialogFilter[0]=f;
        f.locked=true; pages(-1); f.locked=false;
        mc.cacheEnd[0]=mc.remoteEnd[0]=false;
        pages(-1,"0:500:true","1:100:false");
        f.flags=MessagesController.DIALOG_FILTER_FLAG_EXCLUDE_ARCHIVED;
        pages(-1,"0:500:true");
        f.alwaysShow.addAll(List.of(15L,16L,16L,-7L,-8L));
        f.neverShow.add(15L);
        mc.loaded.put(16L,new TLRPC.Dialog(16,0));
        pages(-1,"0:500:true","1:100:false");
        loadForwardFolderMembers(f); store.owner=12; store.storageQueue.run(); assert store.ids==null;
        loadForwardFolderMembers(f); store.storageQueue.run(); assert store.ids.equals(Set.of(-7L,-8L));
        mc.loaded.put(-7L,new TLRPC.Dialog(-7,1)); mc.loaded.put(-8L,new TLRPC.Dialog(-8,1));
        pages(-1,"0:500:true");
        page.dialogsType=8; mc.selectedDialogFilter[1]=new MessagesController.DialogFilter();
        pages(-1,"0:500:true","1:100:false");
        checkListLoad(page,0,0); mc.selectedDialogFilter[1]=null; mc.pages.clear();
        AndroidUtilities.queue.run(); assert mc.pages.isEmpty();
        // Non-member, excluded, broadcast without rights, restricted gigagroup and collapsed peers.
        mc.getChat(7).megagroup=true;
        mc.getChat(9).megagroup=mc.getChat(9).gigagroup=true;
        mc.getChat(12).megagroup=mc.getChat(12).collapsed=true;
        assert !f.includesDialog(account,15,new TLRPC.Dialog(15,0),false);
        assert !f.includesDialog(account,18,new TLRPC.Dialog(18,1),false);
        assert f.includesDialog(account,-7,mc.getDialog(-7),false) && mc.canAddToForward(mc.getDialog(-7));
        assert f.includesDialog(account,-8,mc.getDialog(-8),false) && !mc.canAddToForward(mc.getDialog(-8));
        assert mc.forward(List.of(mc.getDialog(-7),mc.getDialog(-8),new TLRPC.Dialog(-9,0),
            mc.getDialog(16),new TLRPC.Dialog(10,0),new TLRPC.Dialog(-12,1))).equals(List.of(10L,16L,-7L));
        // The same collapsed community has two writable children and a read-only
        // channel. Only the explicit folder shows writable children, never Home.
        TLRPC.Dialog group=new TLRPC.Dialog(-12,1), channel=new TLRPC.Dialog(-13,0);
        f.alwaysShow.addAll(List.of(-12L,-13L,-9L));
        mc.getChat(13).collapsed=mc.getChat(8).collapsed=mc.getChat(9).collapsed=true;
        mc.getChat(13).admin=mc.getChat(13).canPost=true;
        assert f.includesDialog(account,group.id,group,false) && mc.canAddToForward(group,f);
        assert f.includesDialog(account,channel.id,channel,false) && mc.canAddToForward(channel,f);
        assert !mc.canAddToForward(group) && !mc.canAddToForward(channel);
        assert !mc.canAddToForward(group,new MessagesController.DialogFilter());
        assert !mc.canAddToForward(mc.getDialog(-8),f) && !mc.canAddToForward(new TLRPC.Dialog(-9,0),f);
        mc.getChat(13).canPost=false; assert !mc.canAddToForward(channel,f);
        f.locked=true; assert !mc.canAddToForward(group,f); f.locked=false;
        f.neverShow.add(group.id); assert !f.includesDialog(account,group.id,group,false) && !mc.canAddToForward(group,f);
        System.out.println("Forward picker: explicit community members, native projection, cache hydration, account isolation, two folder slots, pagination and denied peers passed");
    }
    public static void main(String[] args){new ForwardFixture().test();}
}
"""
for marker, part in (
    ('FLAGS', flags),
    ('INCLUDES', method(controller, 'public boolean includesDialog(AccountInstance accountInstance, long dialogId, TLRPC.Dialog d, boolean ignoreRead)')),
    ('ELIGIBLE', method(controller, 'public boolean canAddToForward(') + '\n' +
                 method(controller, 'private boolean visibleForwardMember(') + '\n' +
                 method(controller, 'private boolean canAddToForward(TLRPC.Dialog d, DialogFilter folder)')),
    ('PROJECT', sort[a:b]),
    ('LOAD_IDS', method(storage, 'public void loadForwardFolderDialogs(')),
    ('PAGE_FILTER', method(activity, 'private MessagesController.DialogFilter getPageFilter(')),
    ('MISSING', method(activity, 'private java.util.LinkedHashSet<Long> missingForwardMembers(')),
    ('LOAD_MEMBERS', method(activity, 'private void loadForwardFolderMembers(')),
    ('CHECK_LOAD', method(activity, 'private void checkListLoad(ViewPage viewPage, int firstVisibleItem,')),
):
    java = java.replace(marker, part)
with tempfile.TemporaryDirectory() as tmp:
    path = Path(tmp) / 'ForwardFixture.java'
    path.write_text(java, encoding='utf-8')
    subprocess.run(['javac', '-encoding', 'UTF-8', '--release', '17', str(path)], check=True)
    subprocess.run(['java', '-ea', '-cp', tmp, 'ForwardFixture'], check=True)
