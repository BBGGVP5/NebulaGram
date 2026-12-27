"""Compile and execute the shared search/deep-link destination dispatcher."""
from pathlib import Path
import json,os,re,shutil,subprocess,tempfile
import xml.etree.ElementTree as ET
root=Path(__file__).resolve().parents[1];ui=root/'platform/android/overlay/TMessagesProj/src/main/java/app/nebulagram/ui'
source=(ui/'NebulaSettingsSearch.java').read_text(encoding='utf-8');start=source.index('    public static boolean openSection(');brace=source.index('{',start);depth=1;end=brace+1
while depth:depth+=(source[end]=='{')-(source[end]=='}');end+=1
method=source[start:end]
names=sorted(set(re.findall(r'new (Nebula\w+)\(',method)))
java_home=Path(os.environ.get('JAVA_HOME','C:/Program Files/Java/jdk-26.0.2'))
with tempfile.TemporaryDirectory(prefix='nebula-settings-routes-') as work:
 work=Path(work);base=work/'org/telegram/ui/ActionBar/BaseFragment.java';base.parent.mkdir(parents=True);base.write_text('''package org.telegram.ui.ActionBar; public class BaseFragment {public Object last;public int getCurrentAccount(){return 127;}public void presentFragment(Object value){last=value;}}''',encoding='utf-8')
 package=work/'app/nebulagram/ui';package.mkdir(parents=True)
 # Compile the complete search index against the app's RU/EN overlay resources.
 # Keep the Android-only views out of this JVM test; use the actual destination resolver.
 shutil.copy(ui/'NebulaSettingsSearch.java',package)
 shutil.copy(ui/'NebulaText.java',package)
 links=(ui/'NebulaSettingsLinks.java').read_text(encoding='utf-8')
 resolver=links[links.index('    private static int destination('):links.index('    public static boolean isLink(')]
 (package/'NebulaSettingsLinks.java').write_text('package app.nebulagram.ui; final class NebulaSettingsLinks {'+resolver.replace('private static int destination','static int destination')+'}',encoding='utf-8')
 resources=ui.parents[3]/'res'
 def strings(language):
  texts={}
  for path in (resources/language).glob('strings_nebula*.xml'):
   texts.update({node.attrib['name']:node.text for node in ET.parse(path).getroot().findall('string')})
  return texts
 en,ru=strings('values'),strings('values-ru')
 def fixture(path,text):
  file=work/path
  file.parent.mkdir(parents=True,exist_ok=True)
  file.write_text(text,encoding='utf-8')
 names_of_strings=sorted(set(re.findall(r'R\.string\.(\w+)',source)))
 icons=sorted(set(re.findall(r'R\.drawable\.(\w+)',source)))
 def constants(entries):
  return ''.join(f'public static final int {key}={idx};' for idx,key in enumerate(entries))
 fixture('org/telegram/messenger/R.java','package org.telegram.messenger; public class R {public static class drawable {'+constants(icons)+'}public static class string {'+constants(names_of_strings)+'}}')
 # Lookup in both maps so an absent translation fails even when only one language is selected.
 cases=''.join(f'case {idx}: return russian ? {json.dumps(ru[key])} : {json.dumps(en[key])};' for idx,key in enumerate(names_of_strings))
 fixture('org/telegram/messenger/LocaleController.java','''package org.telegram.messenger;
 public class LocaleController {
  public static boolean russian;
  public static LocaleController getInstance(){return new LocaleController();}
  public java.util.Locale getCurrentLocale(){return java.util.Locale.forLanguageTag(russian?"ru":"en");}
  public static String getString(int id) {switch(id){'''+cases+'''default:throw new AssertionError(id);}}}''')
 fixture('android/os/Build.java','package android.os; public class Build {public static class VERSION {public static int SDK_INT;}}')
 fixture('org/telegram/ui/ProfileActivity.java','''package org.telegram.ui;
 public class ProfileActivity { public static class SearchAdapter { public static class SearchResult {
  public int guid; public String title; public Runnable open;
  public SearchResult(int id,String name,String tag,int icon,Runnable action){guid=id;title=name;open=action;}
 }}}''')
 definitions='''package app.nebulagram.ui;class Target {Object[]args;String focus;int row=-1;Target(Object...args){this.args=args;}Target focus(String s){focus=s;return this;}Target focusRowIndex(int r){row=r;return this;}}\n'''
 for name in names:definitions+='class '+name+' extends Target {static final int SECTION_APPEARANCE=0,SECTION_CHATS=1,SECTION_GENERAL=4,SECTION_FOLDERS=5,SECTION_MESSAGES=6,SECTION_PROFILE=7,SECTION_GLASS=12,TOOLS=4,CHATS=2,MEDIA=5,NAVIGATION=3,MINI_PAGE=0,FULL_PAGE=1,GESTURES=2;static final String SCREEN_ADVANCED="advanced";'+name+'(Object...args){super(args);}}\n'
 definitions+='class NebulaAiServiceEditorFragment {static Target neuroDeck(){return new Target();}}'
 definitions+='class NebulaUpdateSettingsSheet {static void show(org.telegram.ui.ActionBar.BaseFragment host){host.last="updates";}}'
 (package/'Targets.java').write_text(definitions,encoding='utf-8')
 harness='''package app.nebulagram.ui;import org.telegram.ui.ActionBar.BaseFragment;public class RouteCheck {
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[]args){BaseFragment host=new BaseFragment();int checked=0;
 for(int id=0;id<=12;id++){check(NebulaSettingsSearch.openSection(host,id,"focus",3));Target target=(Target)host.last;check(target instanceof NebulaSectionFragment&&target.row==3&&(int)target.args[0]==id);checked++;}
 int[]ids={-1,-10,-11,-12,-13,-14,-16,-17,-18,-19,-20,-21,-22,-23,-24,-25,-26,-27,-28,-29,-30,-31,-32,-33,-34,-35,-36,-62,-63,-64,-65,-66,-67,-68,-69,-70,-71,-72,-73,-74,-75,-76,-77,-78,-79,-80,-81,-82,-83,-84,-85,-86,-87,-88,-89,-90};
 for(int id:ids){host.last=null;check(NebulaSettingsSearch.openSection(host,id,"focus",-1));check(host.last!=null);checked++;}
 check(NebulaSettingsSearch.openSection(host,-74,null,-1)&&host.last instanceof NebulaMessageItemsFragment);
 for(int id:new int[]{-72,-73}){check(NebulaSettingsSearch.openSection(host,id,null,-1)&&host.last instanceof NebulaChatDetails&&((Target)host.last).args[0].equals(id==-72));}
 check(NebulaSettingsSearch.openSection(host,-66,null,-1)&&host.last instanceof NebulaSettingsHubFragment&&((Target)host.last).args[0].equals(NebulaSettingsHubFragment.CHATS));
 check(NebulaSettingsSearch.openSection(host,-23,null,-1));check(((Target)host.last).args[0].equals(127));
 check(NebulaSettingsSearch.openSection(host,-17,null,-1));check(((Target)host.last).args[0].equals(127));
 check(NebulaSettingsSearch.openSection(host,-29,null,-1)&&host.last instanceof NebulaAccountsFragment);
 check(NebulaSettingsSearch.openSection(host,-30,null,-1)&&host.last instanceof NebulaAudioSettingsFragment);
 check(NebulaSettingsSearch.openSection(host,-34,null,-1)&&host.last instanceof NebulaFontFragment);
 check(NebulaSettingsSearch.openSection(host,-62,null,-1)&&host.last instanceof NebulaInlineResultsFragment);
 check(NebulaSettingsSearch.openSection(host,-35,null,-1)&&host.last instanceof NebulaBotsFragment&&((Target)host.last).args[0].equals(127));
 check(NebulaSettingsSearch.openSection(host,-36,null,-1)&&host.last instanceof NebulaFeedFragment&&((Target)host.last).args[0].equals(127));
 check(NebulaSettingsSearch.openSection(host,-75,null,-1)&&host.last instanceof NebulaSettingsHubFragment&&((Target)host.last).args[0].equals(NebulaSettingsHubFragment.NAVIGATION));
 check(NebulaSettingsSearch.openSection(host,-76,null,-1)&&host.last instanceof NebulaMediaFeaturesFragment);
 check(NebulaSettingsSearch.openSection(host,-77,null,-1)&&host.last instanceof NebulaQuickRepliesFragment&&((Target)host.last).args[0].equals(127));
 check(NebulaSettingsSearch.openSection(host,-78,null,-1)&&host.last instanceof NebulaSavedTagsFragment&&((Target)host.last).args[0].equals(127));
 check(NebulaSettingsSearch.openSection(host,-79,null,-1)&&host.last instanceof NebulaAiFragment);
 check(NebulaSettingsSearch.openSection(host,-80,null,-1)&&host.last instanceof NebulaAiServicesFragment);
 check(NebulaSettingsSearch.openSection(host,-81,null,-1)&&host.last instanceof NebulaMemoryFragment);
 check(NebulaSettingsSearch.openSection(host,-82,null,-1)&&host.last instanceof NebulaSwipeSettingsFragment);
 check(NebulaSettingsSearch.openSection(host,-83,null,-1)&&host.last instanceof NebulaAiRolesFragment);
 check(NebulaSettingsSearch.openSection(host,-84,null,-1)&&host.last instanceof NebulaAiHistorySettingsFragment);
 check(NebulaSettingsSearch.openSection(host,-85,null,-1)&&host.last instanceof NebulaPillsFragment);
 check(NebulaSettingsSearch.openSection(host,-86,null,-1)&&host.last instanceof NebulaExportFragment);
 for(int page=0;page<3;page++)check(NebulaSettingsSearch.openSection(host,-87-page,null,-1)&&host.last instanceof NebulaPlayerSettings&&((Target)host.last).args[0].equals(page));
 check(NebulaSettingsSearch.openSection(host,-90,null,-1)&&host.last instanceof NebulaCallSettingsFragment);
 for(int id:new int[]{-2,-9,-15,-37,-91,13,999,Integer.MIN_VALUE}){Object last=host.last;check(!NebulaSettingsSearch.openSection(host,id,null,-1)&&host.last==last);}
 System.out.println(checked+" shared settings destinations, account ownership, legacy focus and unknown-route rejection passed");}}
'''
 # Root card labels + rows inside all settings hubs, in source order. The outer
 # shortcuts must resolve to the *same* destinations as actually touching them.
 groups=[]
 for fname,expected in [
    ('NebulaSettingsFragment.java',[4,0,-66,-75,-67,-31]),
    ('NebulaSettingsHubFragment.java',[4,-18,0,-70,-20,-90,1,6,-28,-71,-73,-72,7,2,5,-32,-79,-12,-80,-68,-23,-30,-87,-88,-89,-26,-76,-17,-77,-16,-78,-33,-19])]:
  labels=re.findall(r'(?:hub|row|section)\(context, R.drawable.\w+, "([^"]+)", "([^"]+)"',(ui/fname).read_text(encoding='utf-8'))
  assert len(labels)==len(expected),(fname,labels)
  groups.extend(zip(labels,expected))
 groups.extend([(('О приложении','About'),-63),(('NebulaLink','NebulaLink'),-65)])
 group_checks='\n'.join(f'route(russian?{json.dumps(ru_title)}:{json.dumps(en_title)}, {target});' for (ru_title,en_title),target in groups)
 fixture('app/nebulagram/ui/IndexCheck.java','''package app.nebulagram.ui;
 import org.telegram.ui.ActionBar.BaseFragment;
 import org.telegram.ui.ProfileActivity.SearchAdapter.SearchResult;
 import org.telegram.messenger.LocaleController;
 import java.util.*;
 public class IndexCheck {
  static void check(boolean value, String test) { if (!value) throw new AssertionError(test); }
  static void route(String label,int id) {
   int target=NebulaSettingsLinks.destination(-1,label);
   check(target==id,label+" -> "+target+" instead of "+id);
   check(NebulaSettingsSearch.match(label).stream().anyMatch(e -> e.section==id),label+" not found");
  }
  static void first(String label,int id) {
   ArrayList<NebulaSettingsSearch.Entry> results=NebulaSettingsSearch.match(label);
   check(!results.isEmpty() && results.get(0).section==id,label+" wrong first result");
  }
  public static void main(String[] args) {
   BaseFragment host=new BaseFragment();
   int checks=0;
   for(boolean russian : new boolean[]{true,false}){
    LocaleController.russian=russian;
    for(int sdk : new int[]{28,29,30,31,32,33,34,35,36}) {
     android.os.Build.VERSION.SDK_INT=sdk;
     '''+group_checks+'''
     SearchResult[] nativeItems=NebulaSettingsSearch.append(host,new SearchResult[0]);
     Map<Integer,String> titles=new HashMap<>();
     for(SearchResult e : nativeItems) {
      check(titles.put(e.guid,e.title)==null,"duplicate: "+e.guid);
      host.last=null; e.open.run(); check(host.last!=null,"missing target: "+e.title);
      checks++;
     }
     check(titles.size()==NebulaSettingsSearch.all().size(),"inconsistent index");
     check(titles.get(9020).equals(russian?"Меню сообщения":"Message menu"),"message menu history");
     check(titles.get(9021).equals(russian?"Камера":"Camera"),"camera history");
     check(!titles.containsKey(9103),"reserved history id reused");
     check("NebulaLink".equals(titles.get(9121)),"NebulaLink history");
     check(titles.get(9196).equals(russian?"Пункты меню сообщения":"Message menu items"),"items must append");
     check(NebulaSettingsSearch.match("Monet").isEmpty()==(sdk<31),"Monet availability");
     check(NebulaSettingsSearch.match("Predictive Back").isEmpty()==(sdk<34),"back availability");
     check(NebulaSettingsSearch.match("NebulaGram").size()==12,"result cap");
     check(NebulaSettingsSearch.match(null).isEmpty() && NebulaSettingsSearch.match(" ").isEmpty(),"empty query");
     first("NebulaLink",-65);
     first(russian?"Обводка пузырей":"Bubble outlines",6);
     first(russian?"  ЧаТы  ":"  CHATS  ",-66);
     first(russian?"Профиль":"Profile",7);
     first(russian?"Разворачивать профиль из имени или аватарки":"Expand profile from name or avatar",7);
     first(russian?"Анимации Liquid Glass":"Liquid Glass animations",12);
     first(russian?"Пункты меню сообщения":"Message menu items",-74);
     first(russian?"Параметры материала":"Material controls",12);
     first(russian?"История правок":"Edit history",-33);
     first(russian?"Быстрые ответы":"Quick replies",-77);
     first(russian?"Метки в Избранном":"Saved Messages labels",-78);
     first(russian?"Действия свайпа":"Swipe actions",-82);
     first(russian?"Сервисы ИИ":"AI services",-80);
     first(russian?"Память приложения":"App memory",-81);
     for(String query:russian?new String[]{"Стекло","Перевод","Иконки","Папки","Аккаунты"}:
       new String[]{"Glass","Translate","Icons","Folders","Accounts"})
      check(!NebulaSettingsSearch.match(query).isEmpty(),"chip without results: "+query);
    }
   }
   System.out.println("RU+EN API 28-36: 37 settings cards/hub rows, all search chips, stable recent IDs, "+checks+" indexed opens");
  }
 }''')
 (package/'RouteCheck.java').write_text(harness,encoding='utf-8')
 subprocess.run([shutil.which('javac') or str(java_home/'bin/javac.exe'),'--release','8','-encoding','UTF-8','-d',str(work),*map(str,work.rglob('*.java'))],check=True)
 subprocess.run([shutil.which('java') or str(java_home/'bin/java.exe'),'-cp',str(work),'app.nebulagram.ui.RouteCheck'],check=True)
 subprocess.run([shutil.which('java') or str(java_home/'bin/java.exe'),'-cp',str(work),'app.nebulagram.ui.IndexCheck'],check=True)
