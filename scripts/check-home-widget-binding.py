#!/usr/bin/env python3
"""Exercise the actual widget binding state machine in a disposable JVM.
Android/Telegram boundary doubles. Run launcher and real RemoteViews QA separately.
"""
from pathlib import Path
import shutil
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[1]
PACKAGE = 'org.telegram.messenger'
JAVA = ROOT / 'platform/android/overlay/TMessagesProj/src/main/java'
BINDING = JAVA / 'org/telegram/messenger/NebulaWidgetBinding.java'
assert shutil.which('javac') and shutil.which('java'), 'JDK required'

stubs = {
    'android.content.SharedPreferences': '''public class SharedPreferences {
        public final java.util.Map<String,Object> data = new java.util.HashMap<>();
        public java.util.Map<String,?> getAll() { return new java.util.HashMap<>(data); }
    }''',
    'android.content.Context': '''public class Context {
        public static final int MODE_PRIVATE=0;
        public SharedPreferences prefs=new SharedPreferences();
        public String getPackageName(){return "sample";}
        public SharedPreferences getSharedPreferences(String name, int flag){return prefs;}
    }''',
    'android.content.Intent': '''public class Intent {
        public static final String CATEGORY_LAUNCHER="home";
        public static final int FLAG_ACTIVITY_CLEAR_TOP=1;
        public android.net.Uri uri;
        public Class<?> target;
        public Intent(Context c,Class<?> t){target=t;}
        public void setData(android.net.Uri value){uri=value;}
        public void setAction(String action){}
        public void addFlags(int flags){}
        public void addCategory(String category){}
        public void putExtra(String key,int value){}
    }''',
    'android.app.PendingIntent': '''public class PendingIntent {
        public static final int FLAG_MUTABLE=1, FLAG_NO_CREATE=2, FLAG_UPDATE_CURRENT=4, FLAG_IMMUTABLE=8;
        private static final java.util.Map<String,PendingIntent> live=new java.util.HashMap<>();
        public boolean cancelled;
        public static PendingIntent getActivity(android.content.Context c,int id,android.content.Intent tap,int flags){
            String key=tap.target.getName()+":"+id;
            PendingIntent old=live.get(key);
            if(old!=null && !old.cancelled)return old;
            if((flags & FLAG_NO_CREATE)!=0)return null;
            PendingIntent created=new PendingIntent(); live.put(key,created);return created;
        }
        public void cancel(){cancelled=true;}
    }''',
    'android.appwidget.AppWidgetManager': '''public class AppWidgetManager {
        public static final String EXTRA_APPWIDGET_ID="widget";
        public android.widget.RemoteViews last;
        public void updateAppWidget(int id,android.widget.RemoteViews v){last=v;}
        public void notifyAppWidgetViewDataChanged(int id,int view){}
        public static AppWidgetManager getInstance(android.content.Context c){return new AppWidgetManager();}
    }''',
    'android.widget.RemoteViews': '''public class RemoteViews {
        public int layout,visibility;
        public android.app.PendingIntent tap;
        public RemoteViews(String name,int id){layout=id;}
        public void setViewVisibility(int id,int state){visibility=state;}
        public void setTextViewText(int id,String text){}
        public void setPendingIntentTemplate(int id,android.app.PendingIntent p){tap=p;}
        public void setOnClickPendingIntent(int id,android.app.PendingIntent p){tap=p;}
    }''',
    'android.net.Uri': 'public class Uri {public static Uri parse(String value){return new Uri();}}',
    'android.view.View': 'public class View {public static final int VISIBLE=0,GONE=8;}',
    'android.os.Looper': 'public class Looper {public static Looper getMainLooper(){return new Looper();}}',
    'android.os.Handler': 'public class Handler {public Handler(Looper l){}public void post(Runnable r){r.run();}}',
    'android.util.SparseArray': 'public class SparseArray<T> extends java.util.HashMap<Integer,T> {}',
    'org.telegram.ui.EditWidgetActivity': 'public class EditWidgetActivity {public static final int TYPE_CONTACTS=1;}',
}
for cls in ['LaunchActivity', 'ChatsWidgetConfigActivity', 'ContactsWidgetConfigActivity']:
    stubs['org.telegram.ui.' + cls] = 'public class ' + cls + ' {}'

stubs[PACKAGE + '.BindingTest'] = '''
import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;
class AccountInstance {static AccountInstance getInstance(int id){return new AccountInstance();}}
class AccountDirectory {static boolean contains(int id){return id==3 || id==17;}}
class UserConfig {
    int account;static int disabled=-1;static int userOffset=0;
    static UserConfig getInstance(int id){UserConfig u=new UserConfig();u.account=id;return u;}
    boolean isClientActivated(){return account!=disabled;}
    long getClientUserId(){return account+1000L+userOffset;}
}
class ChatsWidgetProvider {static void updateWidget(Context c,AppWidgetManager m,int id){}}
class ContactsWidgetProvider extends ChatsWidgetProvider {}
class LocaleController {static String getString(int n){return String.valueOf(n);}}
class R {
    static class id {static int widget_edititem=2,widget_deleted_text=3,list_view=4,widget_edititem_text=5;}
    static class layout {static int ngw_cover=1,ngw_setup=2;}
    static class string {static int WidgetLoggedOff=3,TapToEditWidgetShort=4,TapToEditWidget=5;}
}
public class BindingTest {
    public static void main(String[] args) {
        for(int type:new int[]{0,1}){
            int id=100+type;
            Context c=new Context(); AppWidgetManager host=new AppWidgetManager();
            Intent a=new Intent(c,BindingTest.class),b=new Intent(c,BindingTest.class);
            UserConfig.disabled=-1;
            assert NebulaWidgetBinding.begin(c,host,id,type,a)==null;
            assert host.last.layout==R.layout.ngw_setup && c.prefs.data.isEmpty();
            c.prefs.data.put("account"+id,3);
            NebulaWidgetBinding first=NebulaWidgetBinding.begin(c,host,id,type,a);
            assert first.valid(c);
            assert NebulaWidgetBinding.attach(c,id,a.uri,type==1)==first;
            first.publish(c,host,new RemoteViews("sample",8));
            RemoteViews old=host.last;
            c.prefs.data.put("account"+id,17);
            assert !first.valid(c);
            NebulaWidgetBinding second=NebulaWidgetBinding.begin(c,host,id,type,b);
            assert old.tap.cancelled && a.uri!=b.uri && host.last.tap==null;
            assert NebulaWidgetBinding.attach(c,id,a.uri,type==1)==null;
            second.publish(c,host,new RemoteViews("sample",9));
            RemoteViews next=host.last;
            first.publish(c,host,old); // delayed storage callback from the previous identity
            assert host.last==next && !next.tap.cancelled;
            c.prefs.data.put("deleted"+id,true);
            assert !second.valid(c);
            assert NebulaWidgetBinding.begin(c,host,id,type,b)==null;
            assert next.tap.cancelled && host.last.tap==null && host.last.visibility==0;
            second.publish(c,host,next);
            assert host.last.layout==R.layout.ngw_cover;
            c.prefs.data.put("deleted"+id,false);
            NebulaWidgetBinding third=NebulaWidgetBinding.begin(c,host,id,type,b);
            UserConfig.userOffset++;
            assert !third.valid(c);
            UserConfig.disabled=17;
            assert NebulaWidgetBinding.begin(c,host,id,type,b)==null;
            UserConfig.disabled=-1;
            for(Object value:new Object[]{8,-1,"3",false}){
                c.prefs.data.put("account"+id,value);
                assert NebulaWidgetBinding.begin(c,host,id,type,b)==null;
                assert host.last.layout==R.layout.ngw_cover && host.last.tap==null;
            }
        }
        System.out.println("Widget generation, logout, stale taps, sparse account and delayed publication OK");
    }
}
'''
with tempfile.TemporaryDirectory() as temporary:
    directory = Path(temporary)
    paths = []
    for fqcn, body in stubs.items():
        name, cls = fqcn.rsplit('.', 1)
        path = directory / (cls + '.java')
        path.write_text('package ' + name + ';\n' + body + '\n', encoding='utf-8')
        paths.append(str(path))
    subprocess.run(['javac', '-encoding', 'UTF-8', '-d', str(directory), *paths, str(BINDING)], check=True)
    subprocess.run(['java', '-ea', '-cp', str(directory), PACKAGE + '.BindingTest'], check=True)
