"""Check installed/preview artwork and execute native launcher switching without Android."""
from pathlib import Path
import hashlib
import re
import shutil
import struct
import subprocess
import sys
import tempfile
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parent.parent
TREE = Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT / 'vendor/telegram-android'
RES = ROOT / 'platform/android/overlay/TMessagesProj/src/main/res'
A = '{http://schemas.android.com/apk/res/android}'
source = (TREE / 'TMessagesProj/src/main/java/org/telegram/ui/LauncherIconController.java').read_text(encoding='utf-8')
selector = (TREE / 'TMessagesProj/src/main/java/org/telegram/ui/Cells/AppIconsSelectorCell.java').read_text(encoding='utf-8')
bulletin = (TREE / 'TMessagesProj/src/main/java/org/telegram/ui/Components/AppIconBulletinLayout.java').read_text(encoding='utf-8')
labels = (ROOT / 'platform/android/overlay/TMessagesProj/src/main/java/app/nebulagram/ui/NebulaLauncherIconLabels.java').read_text(encoding='utf-8')
picker = (ROOT / 'platform/android/overlay/TMessagesProj/src/main/java/app/nebulagram/ui/NebulaIconPickerFragment.java').read_text(encoding='utf-8')
assert selector.count('NebulaLauncherIconLabels.title(getContext(), icon)') == 2
assert 'NebulaLauncherIconLabels.title(context, icon)' in bulletin
assert picker.count('NebulaLauncherIconLabels.title(') >= 3, 'Picker names, previews and thumbnails use the localized labels'
assert 'getCurrentLocale()' in labels and 'createConfigurationContext(configuration).getString(icon.title)' in labels
variants = [('DEFAULT', 'DefaultIcon', 'blue'), ('VINTAGE', 'VintageIcon', 'ocean'),
            ('AQUA', 'AquaIcon', 'aurora'), ('PREMIUM', 'PremiumIcon', 'sunset'),
            ('TURBO', 'TurboIcon', 'graphite'), ('NOX', 'NoxIcon', 'pearl')]
variants += [(key.upper(), 'Nebula' + key.title() + 'Icon', key) for key in
             ['ink', 'paper', 'mint', 'lavender', 'tangerine', 'rose', 'orbit', 'blueprint', 'nova', 'monogram', 'newyear', 'snowfall']]
for enum, component, key in variants:
    expected = f'{enum}("{component}", R.drawable.nebula_launcher_{key}_background, R.mipmap.nebula_launcher_{key}_foreground, R.string.NebulaLauncher{key.title()})'
    assert expected in source, f'Native selector still uses upstream artwork: {enum}'
    adaptive = ET.parse(RES / f'mipmap-anydpi-v26/nebula_launcher_{key}.xml').getroot()
    assert adaptive.find('background').get(A + 'drawable') == f'@drawable/nebula_launcher_{key}_background'
    assert adaptive.find('foreground').get(A + 'drawable') == f'@mipmap/nebula_launcher_{key}_foreground'
    mono = f'nebula_launcher_{key}_monochrome' if key in ['nova','monogram'] else 'nebula_launcher_monochrome'
    assert adaptive.find('monochrome').get(A + 'drawable') == '@drawable/' + mono
    assert (RES / f'drawable/{mono}.xml').exists()
    for density, factor in [('mdpi', 1), ('hdpi', 1.5), ('xhdpi', 2), ('xxhdpi', 3), ('xxxhdpi', 4)]:
        for suffix, dp in [('', 48), ('_foreground', 108)]:
            png = (RES / f'mipmap-{density}/nebula_launcher_{key}{suffix}.png').read_bytes()
            assert png[:8] == b'\x89PNG\r\n\x1a\n'
            assert struct.unpack('>II', png[16:24]) == (round(dp * factor),) * 2
    for locale in ['values', 'values-ru']:
        labels = ET.parse(RES / locale / 'nebula_launcher.xml').getroot()
        assert labels.find(f"string[@name='NebulaLauncher{key.title()}']").text

assert len({hashlib.sha256((RES / f'mipmap-xxxhdpi/nebula_launcher_{k}.png').read_bytes()).digest() for _, _, k in variants}) == 18
main = ET.parse(TREE / 'TMessagesProj/src/main/AndroidManifest.xml').getroot().find('application')
standalone = ET.parse(TREE / 'TMessagesProj/config/release/AndroidManifest_standalone.xml').getroot().find('application')
for app in [main, standalone]:
    names = [alias.get(A + 'name') for alias in app.findall('activity-alias')]
    assert len(names) == len(set(names)), 'Duplicate launcher component'
    for _, component, key in variants:
        alias = app.find(f"activity-alias[@{A}name='org.telegram.messenger.{component}']")
        if alias is None:
            assert component == 'DefaultIcon' and app is standalone
            alias = app
        for attr in ['icon', 'roundIcon']:
            assert alias.get(A + attr) == f'@mipmap/nebula_launcher_{key}', (component, attr)

# A choice must change the system splash only after Apply, never on a carousel swipe.
splash = (RES.parent / 'java/app/nebulagram/ui/NebulaLaunchSplash.java').read_text(encoding='utf-8')
launch = (TREE / 'TMessagesProj/src/main/java/org/telegram/ui/LaunchActivity.java').read_text(encoding='utf-8')
assert 'frameLayout.post(() -> app.nebulagram.ui.NebulaLaunchSplash.restore(this))' in launch
assert picker.count('NebulaLaunchSplash.apply(') == 1
assert picker.index('LauncherIconController.setIcon(icons[selected])') < picker.index('NebulaLaunchSplash.apply(getParentActivity(), icons[selected])') < picker.index('applied = selected;')
assert selector.index('LauncherIconController.setIcon(icon)') < selector.index('NebulaLaunchSplash.apply(fragment.getParentActivity(), icon)')
app_res = ROOT / 'platform/android/overlay/TMessagesProj_AppStandalone/src/main/res'
for variant in ['values-v21', 'values-night', 'values-v31']:
    styles = ET.parse(app_res / variant / 'styles.xml').getroot()
    assert styles.find("style[@name='Theme.TMessages.Start']") is not None
    assert styles.find(".//item[@name='android:windowSplashScreenAnimatedIcon']").text == '@null'
    assert styles.find(".//item[@name='android:windowSplashScreenBehavior']").text == 'icon_preferred'
styles = ET.parse(RES / 'values-v31/nebula_launch_icons.xml').getroot()
for _, _, key in variants:
    style = styles.find(f"style[@name='NebulaSplash{key.title()}']")
    assert style.get('parent') == 'Theme.TMessages.Start'
    assert style.find("item[@name='android:windowSplashScreenAnimatedIcon']").text == '@mipmap/nebula_launcher_' + key

# Compile the actual controller, not a reimplementation of its transitions.
with tempfile.TemporaryDirectory(prefix='nebula-launcher-') as tmp:
    work = Path(tmp)
    files = {
        'app/nebulagram/ui/NebulaLaunchSplash.java': splash,
        'app/nebulagram/ui/NebulaBrandPalette.java': '''package app.nebulagram.ui;
import org.telegram.ui.LauncherIconController;
import org.telegram.ui.LauncherIconController.LauncherIcon;
public class NebulaBrandPalette {
 public static LauncherIcon current() {
  for (LauncherIcon icon : LauncherIcon.values()) if (LauncherIconController.isEnabled(icon)) return icon;
  throw new AssertionError("Missing icon");
 }
}''',
        'android/os/Build.java': 'package android.os; public class Build { public static class VERSION { public static int SDK_INT=31; } }',
        'android/app/Activity.java': '''package android.app;
public class Activity {
 public int selected, writes;
 public boolean reject;
 public boolean isFinishing(){return false;}
 public boolean isDestroyed(){return false;}
 public Activity getSplashScreen(){if(android.os.Build.VERSION.SDK_INT<31)throw new AssertionError("API too old"); return this;}
 public void setSplashScreenTheme(int theme){if(reject)throw new IllegalStateException(); selected=theme;writes++;}
}''',
        'org/telegram/ui/LauncherIconController.java': source,
        'android/content/ComponentName.java': 'package android.content; public class ComponentName { public final String key; public ComponentName(String pkg,String name){key=pkg+name;} }',
        'android/content/Context.java': 'package android.content; public class Context { public final android.content.pm.PackageManager pm = new android.content.pm.PackageManager(); public String getPackageName(){return "app.nebulagram";} public android.content.pm.PackageManager getPackageManager(){return pm;} }',
        'android/content/pm/PackageManager.java': '''package android.content.pm;
public class PackageManager {
 public static final int COMPONENT_ENABLED_STATE_DEFAULT=0, COMPONENT_ENABLED_STATE_ENABLED=1, COMPONENT_ENABLED_STATE_DISABLED=2, DONT_KILL_APP=1;
 public final java.util.Map<String,Integer> states=new java.util.HashMap<>();
 public int getComponentEnabledSetting(android.content.ComponentName c){return states.getOrDefault(c.key,0);}
 public void setComponentEnabledSetting(android.content.ComponentName c,int state,int flags){if(flags!=DONT_KILL_APP)throw new AssertionError(); states.put(c.key,state);}
}''',
        'org/telegram/messenger/ApplicationLoader.java': 'package org.telegram.messenger; public class ApplicationLoader { public static android.content.Context applicationContext = new android.content.Context(); }',
        'LauncherCheck.java': '''import org.telegram.ui.LauncherIconController;
import org.telegram.ui.LauncherIconController.LauncherIcon;
import org.telegram.messenger.ApplicationLoader;
import app.nebulagram.ui.NebulaLaunchSplash;
import org.telegram.messenger.R;
public class LauncherCheck {
 static void check(LauncherIcon chosen){int enabled=0;for(LauncherIcon i:LauncherIcon.values()){if(LauncherIconController.isEnabled(i)){enabled++;if(i!=chosen)throw new AssertionError();}if(i.premium)throw new AssertionError("Original icons must be free");}if(enabled!=1)throw new AssertionError("Missing/duplicate alias");}
 public static void main(String[] args){
  check(LauncherIcon.DEFAULT);
  android.app.Activity activity = new android.app.Activity();
  LauncherIconController.setIcon(LauncherIcon.SNOWFALL);
  android.os.Build.VERSION.SDK_INT=30;
  NebulaLaunchSplash.restore(activity);
  NebulaLaunchSplash.apply(activity,LauncherIcon.SNOWFALL);
  android.os.Build.VERSION.SDK_INT=31;
  activity.reject=true;
  NebulaLaunchSplash.restore(activity);
  check(LauncherIcon.SNOWFALL);
  activity.reject=false;
  NebulaLaunchSplash.restore(activity);
  NebulaLaunchSplash.restore(activity);
  if(activity.writes!=1 || activity.selected!=R.style.NebulaSplashSnowfall)throw new AssertionError("Upgrade/restore");
  java.util.EnumMap<LauncherIcon,Integer> expected = new java.util.EnumMap<>(LauncherIcon.class);
  EXPECTED_SPLASH_STYLES
  for(LauncherIcon from:LauncherIcon.values())for(LauncherIcon to:LauncherIcon.values()){
   LauncherIconController.setIcon(from);NebulaLaunchSplash.apply(activity,from);
   LauncherIconController.setIcon(to);NebulaLaunchSplash.apply(activity,to);check(to);
   if(activity.selected!=expected.get(to))throw new AssertionError("Wrong launch icon: "+from+" to "+to);
   LauncherIconController.tryFixLauncherIconIfNeeded();check(to);
  }
  for(LauncherIcon i:LauncherIcon.values())ApplicationLoader.applicationContext.pm.setComponentEnabledSetting(i.getComponentName(ApplicationLoader.applicationContext),2,1);
  LauncherIconController.tryFixLauncherIconIfNeeded();check(LauncherIcon.DEFAULT);
  System.out.println("PASS: " + (LauncherIcon.values().length * LauncherIcon.values().length) + " switches and splash themes, upgrade, retained choice, recovery, no Premium gate");
 }
}''',
    }
    files['LauncherCheck.java'] = files['LauncherCheck.java'].replace('EXPECTED_SPLASH_STYLES', '\n'.join(
        f'expected.put(LauncherIcon.{name},R.style.NebulaSplash{key.title()});' for name, _, key in variants))
    r = 'package org.telegram.messenger; public class R {'
    r += 'public static class style {' + ''.join(
        f'public static final int {style.get("name")}={i};' for i, style in enumerate(styles.findall('style'), 1)) + '}'
    for kind in ['drawable', 'mipmap', 'string']:
        names = sorted(set(re.findall(r'R\.' + kind + r'\.(\w+)', source)))
        r += 'public static class ' + kind + '{' + ''.join(f'public static final int {n}={i};' for i, n in enumerate(names)) + '}'
    files['org/telegram/messenger/R.java'] = r + '}'
    for name, content in files.items():
        path = work / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(content, encoding='utf-8')
    javac = shutil.which('javac')
    if not javac:
        candidates = list((Path.home() / '.gradle/jdks').glob('*/bin/javac.exe'))
        assert candidates, 'JDK required for native controller regression'
        javac = str(candidates[0])
    subprocess.run([javac, '-encoding', 'UTF-8', '-d', str(work)] + [str(work / f) for f in files], check=True)
    java = str(Path(javac).with_name('java.exe' if javac.endswith('.exe') else 'java'))
    subprocess.run([java, '-cp', str(work), 'LauncherCheck'], check=True)
print('PASS: 18 branded previews/aliases, legacy densities, adaptive layers and RU/EN titles')
