"""Execute command scheduling and stale proxy cleanup."""
from pathlib import Path
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parent.parent
ui = ROOT / 'platform/android/overlay/TMessagesProj/src/main/java/app/nebulagram/ui'
link = ui.parent / 'nebulalink'

def method(source, signature):
    start = source.index(signature)
    end = source.index('{', start) + 1
    depth = 1
    while depth:
        depth += (source[end] == '{') - (source[end] == '}')
        end += 1
    return source[start:end]

queue_test = r'''
package app.nebulagram.nebulalink;
import java.util.*;import java.util.concurrent.*;import java.util.concurrent.atomic.*;
public class CommandQueueCheck {
 static void waitFor(CountDownLatch latch)throws Exception{if(!latch.await(5,TimeUnit.SECONDS))throw new AssertionError("Command blocked");}
 public static void main(String[] args)throws Exception{
  NebulaCommandQueue queue=new NebulaCommandQueue();
  CountDownLatch probeStarted=new CountDownLatch(1),releaseProbe=new CountDownLatch(1),done=new CountDownLatch(1),nextProbe=new CountDownLatch(1);
  AtomicBoolean ready=new AtomicBoolean(),invalid=new AtomicBoolean();
  List<String> order=Collections.synchronizedList(new ArrayList<>());
  try {
   queue.execute(()->ready.set(true));
   queue.execute("probe.servers",()->{if(!ready.get())invalid.set(true);probeStarted.countDown();try{releaseProbe.await();}catch(InterruptedException e){Thread.currentThread().interrupt();}});
   waitFor(probeStarted);
   queue.execute("probe.url",nextProbe::countDown);
   queue.execute("tunnel.stop",()->order.add("stop"));
   queue.execute("settings.set",()->order.add("settings"));
   queue.execute("subscription.refresh",()->order.add("subscription"));
   queue.execute("settings.get",()->{order.add("read");done.countDown();});
   waitFor(done);
   if(!order.equals(Arrays.asList("stop","settings","subscription","read"))||invalid.get()||nextProbe.getCount()!=1)throw new AssertionError(order.toString());
   releaseProbe.countDown();waitFor(nextProbe);
   System.out.println("PASS: blocked probe cannot delay stop/settings, mutations FIFO, probes serialized, init first");
  }finally{releaseProbe.countDown();queue.shutdownForTests();}
 }
}'''

bridge = (link / 'NebulaLink.java').read_text(encoding='utf-8')
proxy_helpers = '\n'.join(method(bridge, s) for s in [
    'private static boolean matchesTunnelEndpoint(', 'private static boolean isRecordedTunnelEndpoint(String',
    'private static boolean isRecordedTunnelEndpoint(ProxySettings', 'public static boolean isTunnelProxy(',
    'private static void disableStaleProxy(',
    'private static void clearPreviousProxy(', 'public static void setCallsThroughTunnel(',
    'public static boolean callsThroughTunnel(', 'public static boolean isRoutingThroughTunnel('])
proxy_test = r'''
import java.util.*;
class ProxyCleanupCheck {
 static final String PROXY_ADDRESS="127.0.0.1",PREFS="nebulagram",KEY_PROXY_PORT="tunnel_proxy_port",KEY_ROUTE_CALLS="tunnel_route_calls";
 static class SharedPreferences {
  Map<String,Object> data=new HashMap<>();
  boolean getBoolean(String k,boolean d){return (boolean)data.getOrDefault(k,d);}
  int getInt(String k,int d){return (int)data.getOrDefault(k,d);}
  String getString(String k,String d){return (String)data.getOrDefault(k,d);}
  SharedPreferences edit(){return this;}
  SharedPreferences putBoolean(String k,boolean v){data.put(k,v);return this;}
  SharedPreferences putInt(String k,int v){data.put(k,v);return this;}
  SharedPreferences putString(String k,String v){data.put(k,v);return this;}
  SharedPreferences remove(String k){data.remove(k);return this;}
  void apply(){} boolean commit(){return true;}
 }
 static class ApplicationLoader {
  static ApplicationLoader applicationContext=new ApplicationLoader();
  SharedPreferences getSharedPreferences(String p,int m){return saved;}
 }
 static SharedPreferences settings=new SharedPreferences(),saved=new SharedPreferences();
 static class MessagesController {static SharedPreferences getGlobalMainSettings(){return settings;}}
 static class ProxySettings {
  static final ProxySettings EMPTY=new ProxySettings("",0);
  private final String address;private final int port;
  ProxySettings(String a,int p){address=a;port=p;}
  String getAddress(){return address;} int getPort(){return port;}
  String getUser(){return "";} String getPassword(){return "";} String getSecret(){return "";}
 }
 static class ConnectionsManager {
  static int disconnects;
  static void setProxySettings(boolean enabled,ProxySettings settings){if(enabled)throw new AssertionError();disconnects++;}
 }
 static class SharedConfig {
  static class ProxyInfo {
   final ProxySettings settings;
   ProxyInfo(String a,int p){settings=new ProxySettings(a,p);}
  }
  static ArrayList<ProxyInfo> proxyList=new ArrayList<>();
  static ProxyInfo currentProxy;
  static void loadProxyList(){}
  static void deleteProxy(ProxyInfo p){
   proxyList.remove(p);
   if(p==currentProxy){currentProxy=null;settings.putBoolean("proxy_enabled",false).putBoolean("proxy_enabled_calls",false);}
  }
 }
 static SharedConfig.ProxyInfo installedProxy;
 HELPERS
 static void reset(int port){
  settings=new SharedPreferences();saved=new SharedPreferences();
  settings.putBoolean("proxy_enabled",true).putBoolean("proxy_enabled_calls",true).putString("proxy_ip","127.0.0.1").putInt("proxy_port",port);
  saved.putInt(KEY_PROXY_PORT,19080);SharedConfig.proxyList.clear();SharedConfig.currentProxy=null;
  installedProxy=null;ConnectionsManager.disconnects=0;
 }
 public static void main(String[] args){
  if(!matchesTunnelEndpoint(19080,"127.0.0.1",19080,"","",""))throw new AssertionError();
  for(int known:new int[]{0,19081})if(matchesTunnelEndpoint(known,"127.0.0.1",19080,"","",""))throw new AssertionError();
  if(matchesTunnelEndpoint(19080,"localhost",19080,"","",""))throw new AssertionError();
  for(int field=0;field<3;field++){
   String[] auth={"","",""};auth[field]="secret";
   if(matchesTunnelEndpoint(19080,"127.0.0.1",19080,auth[0],auth[1],auth[2]))throw new AssertionError();
  }
  // Native prefs can survive while the proxy-list object has gone missing.
  reset(19080);setCallsThroughTunnel(true);clearPreviousProxy(19080);
  if(settings.getBoolean("proxy_enabled",true)||ConnectionsManager.disconnects!=1||saved.getInt(KEY_PROXY_PORT,0)!=0||!callsThroughTunnel())throw new AssertionError("Stale endpoint survived");
  // Выбор сохранён у нас, но Telegram больше не считает, что звонки идут через прокси.
  if(settings.getBoolean("proxy_enabled_calls",false))throw new AssertionError("Calls still routed through a proxy that is gone");
  // A different local app's proxy must stay active and in the user's proxy list.
  reset(19081);
  SharedConfig.ProxyInfo foreign=new SharedConfig.ProxyInfo("127.0.0.1",19081);
  SharedConfig.proxyList.add(foreign);SharedConfig.currentProxy=foreign;
  clearPreviousProxy(19080);
  if(!settings.getBoolean("proxy_enabled",false)||ConnectionsManager.disconnects!=0||SharedConfig.currentProxy!=foreign||!SharedConfig.proxyList.contains(foreign))throw new AssertionError("Foreign proxy removed");
  reset(19080);settings.putString("proxy_user","user");clearPreviousProxy(19080);
  if(!settings.getBoolean("proxy_enabled",false))throw new AssertionError("Authenticated user proxy removed");
  reset(19080);setCallsThroughTunnel(true);SharedConfig.ProxyInfo ours=new SharedConfig.ProxyInfo("127.0.0.1",19080);
  SharedConfig.proxyList.add(ours);SharedConfig.currentProxy=ours;clearPreviousProxy(19080);
  if(SharedConfig.currentProxy!=null||SharedConfig.proxyList.contains(ours)||!callsThroughTunnel())throw new AssertionError("Delete/call preference mismatch");
  // Наполовину снятая запись: адрес наш, флаг уже выключен. Ядру всё равно
  // надо сказать, что прокси больше нет, иначе клиент стучится в мёртвый порт.
  reset(19080);settings.putBoolean("proxy_enabled",false);clearPreviousProxy(19080);
  if(ConnectionsManager.disconnects!=1||!settings.getString("proxy_ip","x").isEmpty())throw new AssertionError("Half-removed endpoint left in place");
  System.out.println("PASS: recorded proxy cleanup, missing list entry, foreign proxy/credentials preserved, call preference kept");
 }
}'''.replace('HELPERS', proxy_helpers)
with tempfile.TemporaryDirectory(prefix='nebula-sync-') as tmp:
    work = Path(tmp)
    q, proxy = work / 'CommandQueueCheck.java', work / 'ProxyCleanupCheck.java'
    q.write_text(queue_test, encoding='utf-8')
    proxy.write_text(proxy_test, encoding='utf-8')
    subprocess.run(['javac', '-encoding', 'UTF-8', '-d', str(work), str(q), str(proxy), str(link / 'NebulaCommandQueue.java')], check=True)
    for name in ['app.nebulagram.nebulalink.CommandQueueCheck', 'ProxyCleanupCheck']:
        subprocess.run(['java', '-cp', str(work), name], check=True)

bridge = (link / 'NebulaLink.java').read_text(encoding='utf-8')
init = method(bridge, 'public static void init(')
assert init.index('clearPreviousProxy(recordedPort)') < init.index('callBlocking("core.init"')
# A proxy kept for auto-start is dropped on every failure path and after a timeout.
assert 'KEPT_PROXY_TIMEOUT_MS' in init and init.count('clearPreviousProxy(keptPort)') == 3
assert 'settings.optInt("socks_port", keptPort) == keptPort' in init
assert 'EXECUTOR.execute(method,' in bridge
assert 'disableStaleProxy(port);' in method(bridge, 'private static void clearPreviousProxy(')
# Снятие туннеля проходит по списку всегда, а не только когда ссылки нет:
# Telegram мог пересобрать список, и тогда наш объект в нём уже не тот.
stop = method(bridge, 'public static void stopUsingTunnel(')
assert stop.count('isTunnelProxy(proxy)') == 1 and 'else {' not in stop
search = (ui / 'NebulaSettingsSearch.java').read_text(encoding='utf-8')
assert search.index('R.string.NebulaHideHomeCamera') > search.index('Истории в списке чатов')
assert 'new Entry(2, R.string.NebulaHideHomeCompose' in search
section = (ui / 'NebulaSectionFragment.java').read_text(encoding='utf-8')
assert 'Кнопки на экране чатов' in section
print('PASS: early stale-proxy cleanup, home settings discovery')
