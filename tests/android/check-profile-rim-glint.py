"""Exercise the production profile rim palette and compile its Android drawing code."""
import os
from pathlib import Path
import re
import subprocess
import tempfile

root = Path(__file__).resolve().parents[2]
src = root / 'platform/android/overlay/TMessagesProj/src/main/java/app/nebulagram/ui/NebulaGiftOrbit.java'
code = src.read_text(encoding='utf-8')
assert 'profileRimStops(color, glowColor),' in code
assert 'matrix.postRotate(angle);' in code and 'float ringBreath(' in code
assert 'NebulaGlass.animations() && !NebulaShapeProgress.reducedMotion()' in code

def method(name):
    start = re.search(r'(?m)^    (?:private |public )?static [^\n]+ ' + name + r'\(', code).start()
    end = code.index('\n    }', start) + len('\n    }')
    return code[start:end]

fixture = '''
public final class RimCheck {
  static class Color {
    static int red(int c) { return (c >>> 16) & 255; }
    static int green(int c) { return (c >>> 8) & 255; }
    static int blue(int c) { return c & 255; }
    static int argb(int a,int r,int g,int b) { return (a<<24)|(r<<16)|(g<<8)|b; }
  }
  BODY
  public static void main(String[] args) {
    final int[] levels = {0, 32, 96, 160, 210, 242, 255};
    int cases = 0;
    for (int r : levels) for (int g : levels) for (int b : levels) {
      final int tint = Color.argb(255,r,g,b);
      for (int hsv : levels) {
        final int glow = Color.argb(255, hsv, b,r);
        final int[] stops = profileRimStops(tint,glow);
        final int[] alpha = {209,102,168};
        for (int i=0;i<stops.length;i++) {
          final int c=stops[i];
          if (Color.red(c)>210 || Color.green(c)>210 || Color.blue(c)>210 || (c>>>24)!=alpha[i])
            throw new AssertionError("unbounded rim highlight");
          ++cases;
        }
      }
    }
    final int peak=profileRimStops(0xff126aff,0xff126aff)[0];
    if (!(Color.blue(peak)>Color.green(peak) && Color.green(peak)>Color.red(peak)))
      throw new AssertionError("rim lost its tint");
    if (ringBreath(0L)!=0f || ringBreath(1550L)!=1f || ringBreath(3100L)!=0f)
      throw new AssertionError("avatar animation stopped");
    System.out.println(cases+" profile rim colour states passed");
  }
}
'''.replace('BODY', '\n'.join(method(n) for n in ('profileRimStops', 'capRimChannel', 'alpha', 'mix', 'clamp01', 'ringBreath')))
sdk = Path(os.environ.get('ANDROID_HOME') or os.environ.get('ANDROID_SDK_ROOT') or str(Path.home()/'AppData/Local/Android/Sdk'))
platforms = sorted((p for p in (sdk/'platforms').glob('android-*/android.jar') if re.fullmatch(r'android-\d+(?:\.\d+)*',p.parent.name)), key=lambda p: tuple(map(int,p.parent.name.split('-')[1].split('.'))))
if not platforms:
    raise SystemExit('Android SDK is required')
java_stubs = {
 'AndroidUtilities.java': 'package org.telegram.messenger; public final class AndroidUtilities {public static float dpf2(float x){return x;}}',
 'NebulaGlass.java': 'package app.nebulagram.ui; final class NebulaGlass {static boolean animations(){return true;}}',
 'NebulaShapeProgress.java': 'package app.nebulagram.ui; final class NebulaShapeProgress {static boolean reducedMotion(){return false;}}',
 'NebulaMessagePreferences.java': 'package app.nebulagram.ui; final class NebulaMessagePreferences {static boolean enabled(String x,boolean y){return y;}}',
}
with tempfile.TemporaryDirectory(prefix='nebula-profile-rim-') as name:
    folder=Path(name)
    (folder/'RimCheck.java').write_text(fixture, encoding='utf-8')
    subprocess.run(['javac','-encoding','UTF-8','-d',str(folder),str(folder/'RimCheck.java')],check=True)
    subprocess.run(['java','-cp',str(folder),'RimCheck'],check=True)
    for n,text in java_stubs.items():
        (folder/n).write_text(text, encoding='utf-8')
    subprocess.run(['javac','-encoding','UTF-8','-cp',str(platforms[-1]),'-d',str(folder),str(src),*[str(folder/n) for n in java_stubs]],check=True)
    print('Production profile rim renderer typechecked against '+platforms[-1].parent.name)
