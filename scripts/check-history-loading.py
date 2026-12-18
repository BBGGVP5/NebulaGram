"""Exercise the actual cache and peer decisions and opt-in timer with a fake clock."""
from pathlib import Path
import subprocess
import sys
import tempfile

repo = Path(__file__).resolve().parents[1]
src = Path(sys.argv[1]) / 'TMessagesProj/src/main/java/org/telegram'
ui = repo / 'platform/android/overlay/TMessagesProj/src/main/java/app/nebulagram/ui'
controller = (src / 'messenger/MessagesController.java').read_text(encoding='utf-8')
chat = (src / 'ui/ChatActivity.java').read_text(encoding='utf-8')
storage = (src / 'messenger/MessagesStorage.java').read_text(encoding='utf-8')
start = chat.index('public boolean onFragmentCreate()')
first = chat.index('firstLoadMessages();', start)
for lookup in ('getMessagesStorage().loadChatInfo(currentChat.id', 'loadChannelAdmins(currentChat.id'):
    assert first < chat.index(lookup, start)
assert 'Integer.valueOf(1).equals(args[3])' in chat and 'waitingForLoad.contains(1)' in chat
assert 'bindRequestToGuid(peerRequest, classGuid)' in controller
assert 'if (size == 0 && isInitialLoading && nebulaFirstPage(' in controller
assert 'classGuid, req, error, firstPage ? loadIndex : -1' in controller
assert 'load_type == LOAD_FROM_UNREAD && queryFromServer ? first_unread : max_id' in controller
assert 'if (ephemeralMessage != null) {\n                                    ephemeralMessage.via_bot_id' in storage

def extract(begin, stop):
    i = controller.index(begin)
    return controller[i:controller.index(stop, i)]

guard = extract('private static boolean nebulaFirstPage(', 'private void loadMessagesInternal(')
reload = extract('final boolean firstPage = nebulaFirstPage(mode, threadMessageId, isTopic, load_type, loadIndex, needProcess);',
                 '\n        }')
known = extract('if (firstPage && chat != null && !ChatObject.isNotInChat(chat)', 'if (firstPage) app.nebulagram.ui.NebulaHistoryProbe.peer(')
empty = extract('} else if (firstPage) {\n                                loadMessagesInternal(dialogId', '\n                            }').split('{', 1)[1]

stubs = {
    'android.content.Context': 'public class Context {}',
    'android.os.SystemClock': 'public class SystemClock { public static long time; public static long elapsedRealtime(){return time;} }',
    'org.telegram.messenger.AndroidUtilities': 'public class AndroidUtilities {public static void addToClipboard(String s){}}',
    'org.telegram.messenger.MessagesController': '''public class MessagesController {
        public static MessagesController getGlobalMainSettings(){return new MessagesController();}
        public boolean getBoolean(String k,boolean d){return d;}
    }''',
    'org.telegram.tgnet.ConnectionsManager': '''public class ConnectionsManager {
        public static final int ConnectionStateConnected=3, ConnectionStateWaitingForNetwork=2, ConnectionStateUpdating=5;
        public static ConnectionsManager getInstance(int a){return new ConnectionsManager();}
        public int getConnectionState(){return 3;}
    }''',
    'app.nebulagram.nebulalink.NebulaLink': '''public class NebulaLink {
        public static boolean tunnel;
        public static boolean isRoutingThroughTunnel(){return tunnel;}
    }''',
    'app.nebulagram.ui.NebulaText': 'class NebulaText {static String text(String ru, String en){return en;}}',
    'app.nebulagram.ui.NebulaDialog': '''class NebulaDialog {
        interface Click { void run(Object d, int w); }
        static class Builder {
            Builder(android.content.Context c){}
            Builder setTitle(String s){return this;}
            Builder setMessage(String s){return this;}
            Builder setNegativeButton(String s, Click c){return this;}
            Builder setPositiveButton(String s, Click c){return this;}
            Builder setNeutralButton(String s, Click c){return this;}
            void show(){}
        }
    }''',
}
test = '''package app.nebulagram.ui;
import android.os.SystemClock;
import java.util.*;
import static app.nebulagram.ui.NebulaHistoryProbe.*;
class HistoryTest {
    static final int LOAD_FROM_UNREAD = 2;
    static class ChatActivity { static final int MODE_DEFAULT = 0; }
    static class Page {List<Integer> messages = new ArrayList<>();}
    static class Times {long value; long get(long id, long fallback){return value==0 ? fallback : value;}}
    static class ChatObject {static boolean isNotInChat(boolean absent){return absent;}}
    static class TLRPC {static class Dialog {int top_message=123, unread_count=8, unread_mentions_count=2;}}
    static TLRPC.Dialog dialog;
    static TLRPC.Dialog getDialog(long id){return dialog;}
    static class Looper {static int myLooper(){return 0;} static int getMainLooper(){return 0;}}
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    GUARD
    static boolean shouldLoad(int resCount, int size, int first_unread, boolean queryFromServer, long last, int loadIndex) {
        long dialogId = -1, threadMessageId=0;
        int load_type=2,mode=0;
        boolean isTopic=false,isCache=true,isInitialLoading=true,needProcess=true;
        Page messagesRes=new Page(); while(size-->0) messagesRes.messages.add(1);
        Times lastServerQueryTime=new Times();lastServerQueryTime.value=last;
        final boolean reload;
        RELOAD
        return reload;
    }
    static int top;
    static void loadMessagesInternal(long id,long merge,boolean info,int count,int anchor,int date,boolean cache,
            int min,int guid,int type,int last,int mode,long thread,int index,int unread,int pending,int time,
            boolean query,int mentions,boolean lookup,boolean process,boolean topic,Object logger,long hash){
        check(!lookup && !cache && anchor==77 && guid==91 && index==1 && process && !topic && query);
        check(last==0 || last==123 && pending==8 && mentions==2);
        top=last;
    }
    static void route(Boolean chat, long mergeDialogId, boolean firstPage, boolean empty) {
        top=-1;
        long dialogId=-7,threadMessageId=0,hash=0;
        int count=15,max_id=77,offset_date=0,minDate=0,classGuid=91,load_type=2,mode=0,loadIndex=1,
            first_unread=77,unread_count=4,last_date=0,mentionsCount=1;
        boolean loadInfo=false,queryFromServer=true,processMessages=true,isTopic=false;
        Object loaderLogger=null;
        KNOWN
        if(empty && firstPage){ EMPTY }
    }
    public static void main(String[] args) throws Exception {
        SystemClock.time=2500;
        check(shouldLoad(0,0,0,false,0,1));
        check(!shouldLoad(0,0,0,false,2000,1));
        check(!shouldLoad(7,7,9,true,0,1));
        check(shouldLoad(7,0,9,true,2000,1));
        check(!shouldLoad(7,0,9,true,0,2));
        check(!shouldLoad(7,0,0,false,0,1));
        check(!nebulaFirstPage(0,1,false,2,1,true) && !nebulaFirstPage(1,0,false,2,1,true));
        check(!nebulaFirstPage(0,0,true,2,1,true) && !nebulaFirstPage(0,0,false,3,1,true));
        check(!nebulaFirstPage(0,0,false,2,1,false));
        route(false,0,true,false); check(top==-1);
        dialog=new TLRPC.Dialog();
        route(false,0,true,false); check(top==123);
        route(true,0,true,false); check(top==-1);
        route(false,1,true,false); check(top==-1);
        dialog.top_message=44;route(false,0,true,false);check(top==-1);
        route(false,0,true,true);check(top==0);
        var report=NebulaHistoryProbe.class.getDeclaredMethod("report",int.class);report.setAccessible(true);
        var reset=NebulaHistoryProbe.class.getDeclaredMethod("reset",int.class);reset.setAccessible(true);
        open(0,3);check(report.invoke(null,0).equals(""));
        reset.invoke(null,1);open(0,2);check(report.invoke(null,1).equals(""));
        open(1,5);queued(5);SystemClock.time+=35;reading(5);SystemClock.time+=6;read(5);
        peer(5);SystemClock.time+=80;history(5);SystemClock.time+=500;response(5,true);
        SystemClock.time+=5;delivered(5,false,10);close(5);
        String s=(String)report.invoke(null,1);
        for(String part:new String[]{"626 ms","server","queue 35 ms","database 6 ms","peer 80 ms","history 500 ms","after response 5 ms"})check(s.contains(part));
        check(report.invoke(null,0).equals(""));
        app.nebulagram.nebulalink.NebulaLink.tunnel=true;
        open(1,6);history(6);response(6,false);open(1,6);delivered(6,true,2);
        open(1,8);close(8);open(1,9);delivered(9,false,0);
        s=(String)report.invoke(null,1);check(s.contains("NebulaLink")&&s.contains("cache")&&s.contains("error")&&s.contains("closed before loading"));
        open(1,10);check(report.invoke(null,1).equals(s));
        reset.invoke(null,1);open(1,11);queued(11);
        var stop=NebulaHistoryProbe.class.getDeclaredMethod("stop",int.class);stop.setAccessible(true);
        stop.invoke(null,1);s=(String)report.invoke(null,1);SystemClock.time+=1000;
        check(s.contains("stopped")&&s.equals(report.invoke(null,1)));
        System.out.println("First page, unread anchor, empty dialog, early boot, cache cooldown, timing stages and isolation passed");
    }
}'''.replace('GUARD',guard).replace('RELOAD',reload).replace('KNOWN',known).replace('EMPTY',empty)

with tempfile.TemporaryDirectory(prefix='nebula-history-') as folder:
    work = Path(folder)
    for name, body in stubs.items():
        path = work / (name.rsplit('.', 1)[1] + '.java')
        path.write_text('package ' + name.rsplit('.', 1)[0] + '; ' + body, encoding='utf-8')
    (work / 'HistoryTest.java').write_text(test, encoding='utf-8')
    subprocess.run(['javac', '-encoding', 'UTF-8', '-d', str(work), str(ui / 'NebulaHistoryProbe.java'),
                    *map(str, work.glob('*.java'))], check=True)
    subprocess.run(['java', '-cp', str(work), 'app.nebulagram.ui.HistoryTest'], check=True)
