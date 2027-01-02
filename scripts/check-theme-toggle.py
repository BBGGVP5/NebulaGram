#!/usr/bin/env python3
"""Exercise the real palette/accent controller with in-memory Android preferences."""
from pathlib import Path
import re
import shutil
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parent.parent
SOURCE = ROOT / 'platform/android/overlay/TMessagesProj/src/main/java/app/nebulagram/ui/NebulaTheme.java'

def main():
    with tempfile.TemporaryDirectory(prefix='nebula-theme-') as temp:
        tree = Path(temp)
        def put(name, text):
            path = tree / name
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(text, encoding='utf-8')
        put('app/nebulagram/ui/NebulaTheme.java', SOURCE.read_text(encoding='utf-8'))
        put('app/nebulagram/ui/NebulaPictureAccent.java', (SOURCE.parent / 'NebulaPictureAccent.java').read_text(encoding='utf-8'))
        put('app/nebulagram/ui/NebulaMonetPalette.java', (SOURCE.parent / 'NebulaMonetPalette.java').read_text(encoding='utf-8'))
        put('app/nebulagram/ui/NebulaText.java', 'package app.nebulagram.ui; public class NebulaText {public static String text(String ru,String en){return en;}}')
        colors = sorted(set(re.findall(r'android.R.color.(\w+)', SOURCE.read_text(encoding='utf-8'))))
        put('android/R.java', 'package android; public class R { public static class color { '
            + ' '.join(f'public static final int {color} = {i};' for i, color in enumerate(colors)) + ' }}')
        put('android/os/Build.java', '''package android.os; public class Build {
            public static class VERSION { public static int SDK_INT=36; }
            public static class VERSION_CODES { public static final int S=31; }
        }''')
        put('android/os/SystemClock.java', '''package android.os; public class SystemClock {
            public static long now=1000; public static long elapsedRealtime() { return now; }
        }''')
        put('android/content/res/Configuration.java', '''package android.content.res;
            public class Configuration { public static final int UI_MODE_NIGHT_MASK=48, UI_MODE_NIGHT_YES=32;
            public int uiMode=32; }''')
        put('android/content/res/Resources.java', '''package android.content.res;
            public class Resources { public Configuration config=new Configuration();
            public String getResourceEntryName(int id){return "system_accent1_600";}
            public int getIdentifier(String name,String type,String pkg){
                if(name.equals("system_accent2_600"))return 1002;
                if(name.equals("system_accent3_600"))return 1003;
                if(name.equals("system_neutral1_600"))return 1004;
                return 0;
            }
            public int reads; public Configuration getConfiguration() { reads++; return config; } }''')
        put('android/content/SharedPreferences.java', '''package android.content;
            public interface SharedPreferences {
                boolean contains(String key); int getInt(String key,int fallback);
                boolean getBoolean(String key,boolean fallback); Editor edit();
                void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener listener);
                interface OnSharedPreferenceChangeListener { void onSharedPreferenceChanged(SharedPreferences prefs,String key); }
                interface Editor { Editor putInt(String key,int value); Editor putBoolean(String key,boolean value);
                    Editor remove(String key); void apply(); }
            }''')
        put('android/content/ComponentCallbacks.java', '''package android.content;
            public interface ComponentCallbacks { void onConfigurationChanged(android.content.res.Configuration c); void onLowMemory(); }''')
        put('android/content/Context.java', '''package android.content;
            public class Context { public final android.content.res.Resources resources=new android.content.res.Resources();
                public SharedPreferences prefs; public android.content.res.Resources getResources(){return resources;}
                public SharedPreferences getSharedPreferences(String name,int mode){return prefs;}
                public Context getApplicationContext(){return this;}
                public java.util.List<ComponentCallbacks> callbacks=new java.util.ArrayList<>();
                public void registerComponentCallbacks(ComponentCallbacks callback){callbacks.add(callback);}
                public void night(boolean night){resources.config.uiMode=night?32:0;for(ComponentCallbacks cb:callbacks)cb.onConfigurationChanged(resources.config);} }''')
        put('androidx/core/content/ContextCompat.java', '''package androidx.core.content;
            public class ContextCompat { public static int wallpaper=0xffeeaa88;
                public static int getColor(android.content.Context c,int id){ return wallpaper; } }''')
        put('androidx/core/graphics/ColorUtils.java', '''package androidx.core.graphics;
            public class ColorUtils { public static double calculateLuminance(int color){ return 0.4; } }''')
        put('org/telegram/messenger/ApplicationLoader.java', '''package org.telegram.messenger;
            public class ApplicationLoader { public static android.content.Context applicationContext; }''')
        put('org/telegram/messenger/AndroidUtilities.java', '''package org.telegram.messenger;
            public class AndroidUtilities { public static int dp(int value){return value;} }''')
        put('org/telegram/messenger/FileLog.java', '''package org.telegram.messenger;
            public class FileLog { public static void e(Throwable e){throw new AssertionError(e);} }''')
        put('org/telegram/ui/ActionBar/Theme.java', '''package org.telegram.ui.ActionBar;
            public class Theme {
                public static final int key_windowBackgroundWhiteBlueText=1,key_windowBackgroundGray=2,key_windowBackgroundWhite=3,key_windowBackgroundWhiteBlackText=4,key_windowBackgroundWhiteGrayText2=5,key_divider=6,key_dialogBackground=7;
                public static boolean dark=true; public static boolean isCurrentThemeDark(){return dark;}
                public static int getColor(int key){return active.getAccent(false).accentColor;}

                public static java.util.ArrayList<ThemeInfo> themes=new java.util.ArrayList<>();
                public static ThemeInfo active;
                public static class ThemeAccent { public int accentColor,id;
                    public ThemeAccent(int id,int color){this.id=id;accentColor=color;} }
                public static class ThemeInfo { public String key; public int index;
                    public java.util.ArrayList<ThemeAccent> themeAccents=new java.util.ArrayList<>();
                    public ThemeInfo(String key,int... colors){this.key=key; for(int c:colors) themeAccents.add(new ThemeAccent(themeAccents.size(),c));}
                    public String getKey(){return key;} public ThemeAccent getAccent(boolean create){return themeAccents.get(index);} }
                public static ThemeInfo getActiveTheme(){return active;}
                public static void saveThemeAccents(ThemeInfo info,boolean a,boolean b,boolean c,boolean d){}
                public static void refreshThemeColors(){app.nebulagram.ui.NebulaTheme.applyMaterialYou(org.telegram.messenger.ApplicationLoader.applicationContext);}
            }''')
        put('CheckTheme.java', '''import android.content.*;
            import app.nebulagram.ui.NebulaTheme;
            import org.telegram.messenger.ApplicationLoader;
            import org.telegram.ui.ActionBar.Theme;
            import androidx.core.content.ContextCompat;
            public class CheckTheme {
                static class Prefs implements SharedPreferences, SharedPreferences.Editor {
                    java.util.Map<String,Object> values=new java.util.HashMap<>();
                    public boolean contains(String k){return values.containsKey(k);}
                    public int getInt(String k,int d){return (int)values.getOrDefault(k,d);}
                    public boolean getBoolean(String k,boolean d){return (boolean)values.getOrDefault(k,d);}
                    public Editor edit(){return this;} public Editor putInt(String k,int v){values.put(k,v);return this;}
                    public Editor putBoolean(String k,boolean v){values.put(k,v);notifyChanged(k);return this;}
                    public Editor remove(String k){values.remove(k);notifyChanged(k);return this;} public void apply(){}
                    java.util.List<OnSharedPreferenceChangeListener> listeners=new java.util.ArrayList<>();
                    public void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l){listeners.add(l);}
                    void notifyChanged(String k){for(OnSharedPreferenceChangeListener l:new java.util.ArrayList<>(listeners))l.onSharedPreferenceChanged(this,k);}
                    int reads;
                }
                static int checks;
                static void eq(int actual,int expected){checks++;if(actual!=expected)throw new AssertionError(actual+" != "+expected);}
                static void apply(Context c){NebulaTheme.applyMaterialYou(c);}
                public static void main(String[] args){
                    Context c=new Context(); Prefs p=new Prefs(); c.prefs=p; ApplicationLoader.applicationContext=c;
                    Theme.ThemeInfo day=new Theme.ThemeInfo("day",0xff1144aa,0xffbb2233);
                    Theme.ThemeInfo night=new Theme.ThemeInfo("night",0xff447788);
                    Theme.themes.add(day); Theme.themes.add(night); Theme.active=day;
                    // Dark surface brightness is neutral by default and reversible.
                    Theme.dark=true;
                    int original=0xff203040;
                    NebulaTheme.setMaterialYouEnabled(true);
                    eq(app.nebulagram.ui.NebulaMonetPalette.surface(original), original);
                    p.putInt("monet_dark_brightness",20);apply(c);
                    eq(app.nebulagram.ui.NebulaMonetPalette.surface(original),0xff101820);
                    eq(app.nebulagram.ui.NebulaMonetPalette.surface(0x80203040),0x80203040);
                    p.putInt("monet_dark_brightness",999);apply(c);
                    eq(app.nebulagram.ui.NebulaMonetPalette.surface(original),0xff344454);
                    eq(app.nebulagram.ui.NebulaMonetPalette.surface(0xffc0ffee),0xffc0ffee);
                    Theme.dark=false;
                    eq(app.nebulagram.ui.NebulaMonetPalette.surface(original), original);
                    Theme.dark=true;
                    NebulaTheme.setMaterialYouEnabled(false);
                    eq(app.nebulagram.ui.NebulaMonetPalette.surface(original), original);
                    p.putInt("monet_dark_brightness",100);Theme.dark=false;
                    for(int cycle=0;cycle<3;cycle++){
                        NebulaTheme.setMaterialYouEnabled(true); apply(c);
                        eq(day.getAccent(false).accentColor,ContextCompat.wallpaper);
                        NebulaTheme snapshot=NebulaTheme.of(c);
                        day.index=1; apply(c); Theme.active=night; apply(c);
                        // An app restart reconstructs theme objects; only preferences retain backups.
                        day=new Theme.ThemeInfo("day",ContextCompat.wallpaper,ContextCompat.wallpaper);
                        night=new Theme.ThemeInfo("night",ContextCompat.wallpaper);
                        Theme.themes.clear();Theme.themes.add(day);Theme.themes.add(night);Theme.active=night;
                        NebulaTheme.setMaterialYouEnabled(false);
                        eq(day.themeAccents.get(0).accentColor,0xff1144aa);
                        eq(day.themeAccents.get(1).accentColor,0xffbb2233);
                        eq(night.getAccent(false).accentColor,0xff447788);
                        eq(snapshot.primary(),0xff447788);
                        eq(NebulaTheme.of(c).primary(),0xff447788);
                        eq((int)p.values.keySet().stream().filter(k->k.startsWith("accent_before_material_you")).count(),0);
                        Theme.active=day;
                    }
                    p.putInt("accent_before_material_you",0xff229955); day.getAccent(false).accentColor=ContextCompat.wallpaper;
                    NebulaTheme.setMaterialYouEnabled(false); eq(day.getAccent(false).accentColor,0xff229955);
                    // Rapid toggles and consecutive startup themes must apply without a time delay.
                    NebulaTheme.setMaterialYouEnabled(true); NebulaTheme.applyMaterialYou(c);
                    eq(day.getAccent(false).accentColor,ContextCompat.wallpaper);
                    NebulaTheme.setMaterialYouEnabled(false); eq(day.getAccent(false).accentColor,0xff229955);
                    // The same palette object must read the current Telegram theme on every render.
                    int reads=c.resources.reads;
                    NebulaTheme fixed=NebulaTheme.of(c);
                    for(int i=0;i<10000;i++){
                        Theme.dark=(i%2==0); ContextCompat.wallpaper=i;
                        day.getAccent(false).accentColor=i;
                        if(NebulaTheme.of(c)!=fixed)throw new AssertionError("uncached palette");
                        eq(fixed.primary(),i); eq(fixed.surface(),i);
                        eq(fixed.surfaceContainer(),i); eq(fixed.onSurface(),i);
                    }
                    eq(c.resources.reads,reads); eq(c.callbacks.size(),1);
                    eq(fixed.modalSurface() >>> 24,255);
                    eq(fixed.opaqueSurface() >>> 24,255);
                    day.getAccent(false).accentColor=0xff229955;
                    c.night(false); eq(NebulaTheme.of(c).primary(),0xff229955);
                    eq(NebulaTheme.of(c).surface(),0xff229955);
                    eq(NebulaTheme.of(c).surfaceContainer(),0xff229955);
                    c.night(true); eq(NebulaTheme.of(c).primary(),0xff229955);
                    app.nebulagram.ui.NebulaMonetPalette.select(0); eq(app.nebulagram.ui.NebulaMonetPalette.resource(c,42),42);
                    for(int palette=1;palette<=3;palette++) {
                        app.nebulagram.ui.NebulaMonetPalette.select(palette);
                        eq(app.nebulagram.ui.NebulaMonetPalette.resource(c,42),1001+palette);
                    }
                    android.os.Build.VERSION.SDK_INT=30;
                    eq(app.nebulagram.ui.NebulaMonetPalette.resource(c,42),42);
                    NebulaTheme.setMaterialYouEnabled(true); apply(c);
                    eq(day.getAccent(false).accentColor,0xff229955);
                    // A picture accent works below Android 12 and outranks Material You.
                    int seed=0xff1e5bd8; Theme.dark=true;
                    p.putInt("picture_accent_source",2); p.putInt("picture_accent_seed",seed);
                    NebulaTheme.refreshAccentSource(c);
                    eq(day.getAccent(false).accentColor,app.nebulagram.ui.NebulaPictureAccent.tone(seed,true));
                    Theme.dark=false; apply(c);
                    eq(day.getAccent(false).accentColor,app.nebulagram.ui.NebulaPictureAccent.tone(seed,false));
                    // Turning Material You off keeps the picture accent.
                    NebulaTheme.setMaterialYouEnabled(false);
                    eq(day.getAccent(false).accentColor,app.nebulagram.ui.NebulaPictureAccent.tone(seed,false));
                    // An unknown source value is treated as off.
                    p.putInt("picture_accent_source",7); eq(NebulaTheme.pictureSource(),0);
                    // Turning the picture off restores the accent from before any override.
                    p.putInt("picture_accent_source",0); NebulaTheme.refreshAccentSource(c);
                    eq(day.getAccent(false).accentColor,0xff229955);
                    eq((int)p.values.keySet().stream().filter(k->k.startsWith("accent_before_material_you")).count(),0);
                    // With Material You on (Android 12+), turning the picture off goes back to the wallpaper.
                    android.os.Build.VERSION.SDK_INT=36; NebulaTheme.setMaterialYouEnabled(true);
                    p.putInt("picture_accent_source",1); NebulaTheme.refreshAccentSource(c);
                    eq(day.getAccent(false).accentColor,app.nebulagram.ui.NebulaPictureAccent.tone(seed,false));
                    p.putInt("picture_accent_source",0); NebulaTheme.refreshAccentSource(c);
                    eq(day.getAccent(false).accentColor,ContextCompat.wallpaper);
                    NebulaTheme.setMaterialYouEnabled(false); eq(day.getAccent(false).accentColor,0xff229955);
                    System.out.println(checks+" palette/accent restoration checks passed");
                }
            }''')
        javac = shutil.which('javac')
        java = shutil.which('java')
        if not javac or not java:
            raise SystemExit('A JDK is required for the theme regression check')
        sources = [str(path) for path in tree.rglob('*.java')]
        subprocess.run([javac, '-encoding', 'UTF-8', '-d', str(tree / 'classes'), *sources], check=True)
        subprocess.run([java, '-cp', str(tree / 'classes'), 'CheckTheme'], check=True)

if __name__ == '__main__':
    main()
