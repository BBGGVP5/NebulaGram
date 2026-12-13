"""Check real menu filtering against empty/disabled/native-action combinations."""
from pathlib import Path
import re, subprocess, tempfile

root = Path(__file__).resolve().parents[1]
source = root / 'platform/android/overlay/TMessagesProj/src/main/java/app/nebulagram/ui/NebulaMessageMenuSettings.java'
ui = source.parent
catalog = ui / "NebulaMenuCatalog.java"
icons = sorted(set(re.findall(r"R\.drawable\.(\w+)", catalog.read_text(encoding="utf-8"))))
files = {
    'org/telegram/messenger/R.java': 'package org.telegram.messenger; public class R {public static class drawable {' +
        ''.join(f'public static int {name}={i};' for i, name in enumerate(icons, 1)) + '}}',
    'app/nebulagram/ui/NebulaText.java': 'package app.nebulagram.ui; final class NebulaText {static String text(String ru,String en){return en;}}',
    'app/nebulagram/ui/NebulaMenuStyle.java': 'package app.nebulagram.ui; final class NebulaMenuStyle {static boolean enabled(){return true;}}',
    'android/content/SharedPreferences.java': '''package android.content;
public interface SharedPreferences {
 boolean getBoolean(String key,boolean fallback); int getInt(String key,int fallback); Editor edit();
 interface Editor {Editor putBoolean(String key,boolean value);Editor putInt(String key,int value); Editor remove(String key);void apply();}
}''',
    'org/telegram/messenger/ApplicationLoader.java': '''package org.telegram.messenger;
public class ApplicationLoader {
 public static Store applicationContext=new Store();
 public static class Store implements android.content.SharedPreferences,android.content.SharedPreferences.Editor {
  java.util.Map<String,Object> values=new java.util.HashMap<>();
  public Store getSharedPreferences(String key,int mode){return this;}
  public boolean getBoolean(String key,boolean fallback){return (Boolean)values.getOrDefault(key,fallback);}
  public int getInt(String key,int fallback){return (Integer)values.getOrDefault(key,fallback);}
  public Store edit(){return this;}public Store putBoolean(String key,boolean value){values.put(key,value);return this;}
  public Store remove(String key){values.remove(key);return this;}
  public Store putInt(String key,int value){values.put(key,value);return this;}public void apply(){}
 }
}''',
    'app/nebulagram/ui/MenuCheck.java': '''package app.nebulagram.ui;
import java.util.*;
public class MenuCheck {
 static void verify(Integer... input){
  ArrayList<Integer> actions=new ArrayList<>(Arrays.asList(input)),icons=new ArrayList<>();
  ArrayList<CharSequence> labels=new ArrayList<>();
  for(int id:input){icons.add(id+1000);labels.add("action-"+id);}
  NebulaMessageMenuSettings.filter(labels,icons,actions);
  if(input.length>0&&actions.isEmpty())throw new AssertionError("empty popup");
  if(labels.size()!=actions.size()||icons.size()!=actions.size())throw new AssertionError("parallel arrays");
  for(int i=0;i<actions.size();i++)if(icons.get(i)!=actions.get(i)+1000||!labels.get(i).equals("action-"+actions.get(i)))throw new AssertionError("action/label mismatch");
  for(int id:input)if((id==1||id==12)&&!actions.contains(id))throw new AssertionError("edit/delete hidden");
 }
 static void catalog(){
  List<Integer> ids=new ArrayList<>();
  for (int[] section:NebulaMenuCatalog.GROUPS) for (int id:section) {
   if (ids.contains(id) || NebulaMenuCatalog.icon(id)==0 || NebulaMenuCatalog.label(id).isEmpty())
    throw new AssertionError("Invalid menu entry "+id);
   ids.add(id);
  }
  if(ids.size()!=16)throw new AssertionError("unexpected configurator size");
  NebulaMessageMenuSettings.set("split",false);
  for(int mask=0;mask<(1<<ids.size());mask++){
   for (int bit=0;bit<ids.size();bit++)
    NebulaMessageMenuSettings.set(NebulaMenuCatalog.key(ids.get(bit)),(mask&(1<<bit))!=0);
   NebulaMenuCatalog.Sample sample=new NebulaMenuCatalog.Sample(true,false);
   int n=0;
   for (int id:ids) {
    boolean visible=NebulaMenuCatalog.selected(id);
    if(id==NebulaMenuCatalog.PRIVATE)visible&=NebulaMenuCatalog.selected(8)&&NebulaMenuCatalog.selected(2);
    if(id==NebulaMenuCatalog.SELECT)visible&=NebulaMenuCatalog.selected(3);
    if(visible!=sample.ids.contains(id))throw new AssertionError("visibility "+id+" mask "+mask);
    if(visible)n++;
   }
   if(!NebulaMenuCatalog.counter().equals(n+" of 16") || sample.ids.size()!=n+2 ||
      !sample.ids.contains(12) || !sample.ids.contains(1))throw new AssertionError("counter/edit/delete");
   for(int i=0;i<sample.ids.size();i++) {
    int id=sample.ids.get(i);
    if(sample.icons.get(i)!=NebulaMenuCatalog.icon(id) || !sample.labels.get(i).equals(NebulaMenuCatalog.label(id)))
     throw new AssertionError("stale preview row");
   }
  }
  if (new NebulaMenuCatalog.Sample(true,false).ids.get(0)!=29)throw new AssertionError("wrong preview order");
  NebulaMessageMenuSettings.set("action_3",false);
  NebulaMenuCatalog.Sample tour=new NebulaMenuCatalog.Sample(false,true);
  if(!tour.ids.contains(3)||NebulaMessageMenuSettings.visible(3))throw new AssertionError("tour wrote settings");
  NebulaMenuCatalog.reset();
  if(!NebulaMenuCatalog.counter().equals("16 of 16")||NebulaMessageMenuSettings.order().get(0)!=8||
        NebulaMessageMenuSettings.heightPercent()!=80||NebulaMessageMenuSettings.enabled("split",true))
   throw new AssertionError("reset touched appearance, restored incorrect order or lost switches");
  System.out.println("16 menu controls: 65536 saved combinations, order, tutorial isolation and partial reset passed");
 }
 public static void main(String[] args){
  NebulaMessageMenuSettings.move(29,0);
  if(NebulaMessageMenuSettings.order().get(0)!=29)throw new AssertionError("order not saved");
  verify(8,3,29,12,1);
  for(int id:new int[]{1,2,3,4,6,7,8,10,12,22,23,29,30,110})NebulaMessageMenuSettings.set("action_"+id,false);
  verify();verify(3);verify(2,3,8,29);verify(1,12);verify(2,1,3,12,8);verify(30,29,110,10);
  NebulaMessageMenuSettings.heightPercent(-100);if(NebulaMessageMenuSettings.heightPercent()!=35)throw new AssertionError("negative height");
  NebulaMessageMenuSettings.heightPercent(10000);if(NebulaMessageMenuSettings.heightPercent()!=80)throw new AssertionError("oversized height");
  catalog();
  System.out.println("Menu stays usable, preserves edit/delete and keeps labels/icons/actions aligned");
 }
}'''
}
with tempfile.TemporaryDirectory(prefix='nebula-menu-policy-') as folder:
    out = Path(folder)
    for name, content in files.items():
        path = out / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(content, encoding='utf8')
    subprocess.run(['javac', '-encoding', 'UTF-8', '-d', folder, str(source), str(catalog), *map(str, out.rglob('*.java'))], check=True)
    subprocess.run(['java', '-cp', folder, 'app.nebulagram.ui.MenuCheck'], check=True)
