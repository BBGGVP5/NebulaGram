"""Execute production glass preferences and native blur setters, counting hot-path work."""
from pathlib import Path
import subprocess
import sys
import tempfile
import re

root = Path(__file__).resolve().parent.parent
tree = Path(sys.argv[1])

def method(text, signature):
    start = text.index(signature)
    end = text.index('{', start) + 1
    depth = 1
    while depth:
        depth += (text[end] == '{') - (text[end] == '}')
        end += 1
    return text[start:end]

with tempfile.TemporaryDirectory(prefix='nebula-render-hot-path-') as folder:
    work = Path(folder)
    ui = root/'platform/android/overlay/TMessagesProj/src/main/java/app/nebulagram/ui'
    # Rebuild the settings header after a style change. AndroidX blendARGB truncates
    # each float channel to int, including alpha even when both inputs are opaque.
    expressive = (ui/'NebulaExpressive.java').read_text(encoding='utf-8')
    style = (ui/'NebulaSettingsStyle.java').read_text(encoding='utf-8')
    colors = expressive[expressive.index('    public static int tone('):expressive.index('    public static int control(')]
    palettes = expressive[expressive.index('    private static final int[] NIGHT'):expressive.index('    private static synchronized void init()')]
    settings = '\n'.join(method(style, 'public static int ' + name + '(') for name in
                         ('accent', 'basePageColor', 'cardFillColor', 'headerTextColor'))
    check = '''class MaterialContrastCheck {
 static class Context {}
 static class Color {static final int WHITE=0xffffffff, BLACK=0xff000000;}
 static class ColorUtils {
  static int blendARGB(int from,int to,float ratio) {
   int result=0;
   for(int shift=0;shift<=24;shift+=8) {
    float channel=((from>>>shift)&255)*(1f-ratio)+((to>>>shift)&255)*ratio;
    result|=(int)channel<<shift;
   }
   return result;
  }
  static double calculateContrast(int fg,int bg) {
   if ((bg>>>24)!=255) throw new IllegalArgumentException("background can not be translucent: #"+Integer.toHexString(bg));
   return 1.0; // Exercise the fallback contrast check too.
  }
 }
 static class Theme {
  static int key_windowBackgroundWhiteBlueHeader;
  static Object getActiveTheme(){return null;}
  static int getColor(int key){return 0;}
 }
 static class NebulaTheme {
  static final NebulaTheme theme=new NebulaTheme();
  static NebulaTheme of(Context c){return theme;}
  boolean dark; int container;
  boolean isDark(){return dark;}
  int surfaceContainer(){return container;}
  int surface(){return dark ? 0x66000000 : 0x99ffffff;}
  int opaqueSurface(){return surface() | 0xff000000;}
  int primary(){return 0xff61afe9;}
  int onSurface(){return dark ? Color.WHITE : Color.BLACK;}
  int onSurfaceVariant(){return onSurface();}
 }
 static class NebulaExpressive {
  static boolean material; static int color;
  static boolean enabled(){return material;}
  PALETTE
  COLORS
 }
 SETTINGS
 public static void main(String[] args) {
  NebulaTheme theme=NebulaTheme.theme;
  int cases=0;
  for(boolean dark:new boolean[]{true,false}) for(int base:new int[]{0xff191919,0xfe242a2f,0x00112233,0xffffffff,0xff000000})
   for(int index=0;index<NebulaExpressive.NIGHT.length;index++) for(boolean material:new boolean[]{false,true,false}) {
    theme.dark=dark;theme.container=base;NebulaExpressive.color=index;NebulaExpressive.material=material;
    headerTextColor(null);
    int fill=cardFillColor(null);
    if((fill>>>24)!=255 || (NebulaExpressive.bar(null)>>>24)!=255 || (NebulaExpressive.homeHeader(null)>>>24)!=255 || (NebulaExpressive.elevatedSurface(null)>>>24)!=255) throw new AssertionError("translucent surface");
    if(material && dark && base==0xff191919 && index==0 && fill!=0xff242a2f) throw new AssertionError(Integer.toHexString(fill));
    cases++;
   }
  for(int frame=0;frame<=1000;frame++) {
   int segment=NebulaExpressive.blendOpaque(0xff242a2f,0xff8bc4ee,frame/1000f);
   if((segment>>>24)!=255) throw new AssertionError("translucent tab at frame "+frame);
  }
  System.out.println("Material opacity passed for "+cases+" style and palette changes and 1001 tab frames");
 }
}'''.replace('PALETTE',palettes).replace('COLORS',colors).replace('SETTINGS',settings)
    p = work/'MaterialContrastCheck.java'
    p.write_text(check, encoding='utf-8')
    subprocess.run(['javac','-encoding','UTF-8',str(p)],check=True)
    subprocess.run(['java','-cp',str(work),'MaterialContrastCheck'],check=True)

    bubbles = (ui/'NebulaMessageBlur.java').read_text(encoding='utf-8')
    files = {
        'app/nebulagram/ui/NebulaMessageBlur.java': '''package app.nebulagram.ui;
import android.content.SharedPreferences;
public class NebulaMessageBlur {
''' + bubbles[bubbles.index('    public static final String KEY ='):bubbles.index('    private static final Paint')] + '\n'.join(
            method(bubbles, sig) for sig in ('private static final class Settings ', 'public static boolean enabled()', 'public static int tintPercent()')
        ) + '}',
        'app/nebulagram/ui/NebulaGlassRuntime.java': 'package app.nebulagram.ui; public class NebulaGlassRuntime {public static void invalidateWindows() {}}',
        'android/content/SharedPreferences.java': '''package android.content;
import java.util.*;
public class SharedPreferences {
 public int reads; public Map<String,Object> values=new HashMap<>();
 public interface OnSharedPreferenceChangeListener {void onSharedPreferenceChanged(SharedPreferences p,String k);}
 private final java.util.List<OnSharedPreferenceChangeListener> listeners=new java.util.ArrayList<>();
 public void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l){listeners.add(l);}
 public boolean contains(String k){reads++;return values.containsKey(k);}
 public boolean getBoolean(String k,boolean d){reads++;return (Boolean)values.getOrDefault(k,d);}
 public int getInt(String k,int d){reads++;return (Integer)values.getOrDefault(k,d);}
 public Editor edit(){return new Editor();}
 public class Editor {
  List<String> changed=new ArrayList<>(); boolean clear;
  public Editor putBoolean(String k,boolean v){values.put(k,v);changed.add(k);return this;}
  public Editor putInt(String k,int v){values.put(k,v);changed.add(k);return this;}
  public Editor clear(){values.clear();clear=true;return this;}
  public void apply(){for(OnSharedPreferenceChangeListener listener:listeners){if(clear)listener.onSharedPreferenceChanged(SharedPreferences.this,null);else for(String k:changed)listener.onSharedPreferenceChanged(SharedPreferences.this,k);}}
 }
}''',
        'android/content/Context.java': '''package android.content; public class Context {
 public int lookups; public final SharedPreferences p=new SharedPreferences();
 public SharedPreferences getSharedPreferences(String n,int m){lookups++;return p;}
}''',
        'org/telegram/messenger/ApplicationLoader.java': '''package org.telegram.messenger; public class ApplicationLoader {public static android.content.Context applicationContext=new android.content.Context();}''',
        'android/graphics/Path.java': 'package android.graphics; public class Path {public boolean isEmpty(){return false;}}',
        'android/graphics/Paint.java': '''package android.graphics; public class Paint {
 public static final int ANTI_ALIAS_FLAG=1;public enum Style{STROKE}public enum Join{ROUND}public enum Cap{ROUND}
 public Paint(int flags){}public void setStyle(Style style){}public void setStrokeJoin(Join j){}public void setStrokeCap(Cap c){}
 public int rgb,alpha;public float width;public void setStrokeWidth(float w){width=w;}public void setColor(int c){rgb=c;}public void setAlpha(int a){alpha=a;}
}''',
        'android/graphics/Canvas.java': '''package android.graphics; public class Canvas {
 public int depth,draws;public Path clip;public Paint paint;
 public int save(){return depth++;}public void clipPath(Path p){clip=p;}public void restoreToCount(int i){depth=i;clip=null;}
 public void drawPath(Path p,Paint ink){if(depth!=1||clip!=p)throw new AssertionError("outline outside bubble");paint=ink;draws++;}
}''',
        'org/telegram/messenger/AndroidUtilities.java': 'package org.telegram.messenger;public class AndroidUtilities{public static float density=2;public static int dp(float n){return (int)Math.ceil(density*n);} public static float dpf2(float n){return density*n;}}',
        'GlassPrefsCheck.java': '''import app.nebulagram.ui.NebulaBubbleOutline;
import org.telegram.messenger.AndroidUtilities;
import app.nebulagram.ui.NebulaContrast;
import app.nebulagram.ui.NebulaPeerSearch;
import app.nebulagram.ui.NebulaGlass;\nimport app.nebulagram.ui.NebulaMessageBlur;
import org.telegram.messenger.ApplicationLoader;
class GlassPrefsCheck {
 static void check(boolean b,String why){if(!b)throw new AssertionError(why);}
 static void near(float actual,float expected){check(Math.abs(actual-expected)<.0001,"wrong effective setting: "+actual+" vs "+expected);}
 public static void main(String[] args){
  var c=ApplicationLoader.applicationContext;var p=c.p;
  near(NebulaGlass.opacity(),.72f);near(NebulaGlass.blur(),12f);near(NebulaGlass.refraction(),.34f);check(!NebulaGlass.custom(),"default override");
  int reads=p.reads,lookups=c.lookups;
  for(int i=0;i<10000;i++){NebulaGlass.custom();NebulaGlass.opacity();NebulaGlass.blur();NebulaGlass.refraction();NebulaGlass.animations();}
  check(p.reads==reads&&c.lookups==lookups,"render hot path repeatedly reads preferences");
  p.edit().putBoolean("liquid_animations",false).apply();check(!NebulaGlass.animations(),"motion preference not invalidated");
  p.edit().putBoolean("liquid_animations",true).apply();check(NebulaGlass.animations(),"motion preference not restored");
  long revision=NebulaGlass.revision();p.edit().putBoolean("glass_highlights",false).apply();check(NebulaGlass.revision()>revision&&!NebulaGlass.highlights(),"highlight setting not live");
  NebulaGlass.custom(true);NebulaGlass.setValue("blur",25);near(NebulaGlass.blur(),7.5f);
  NebulaGlass.setValue("opacity",-20);near(NebulaGlass.opacity(),.25f);
  NebulaGlass.setValue("refraction",200);near(NebulaGlass.refraction(),.5f);
  revision=NebulaGlass.revision();NebulaGlass.setValue("refraction",100);
  check(NebulaGlass.revision()==revision,"unchanged value advances render revision");
  revision=NebulaGlass.revision();NebulaGlass.preset(0);
  check(NebulaGlass.revision()==revision+1,"preset and duplicate listeners publish more than one material");
  near(NebulaGlass.blur(),12);near(NebulaGlass.refraction(),.06f);
  revision=NebulaGlass.revision();NebulaGlass.preset(0);
  check(NebulaGlass.revision()==revision,"identical preset rebuilds glass");
  // Switching styles must suppress every glass pass without overwriting the user's configuration.
  revision=NebulaGlass.revision();p.edit().putBoolean("expressive_design",true).apply();
  check(NebulaGlass.revision()>revision && !NebulaGlass.animations() && !NebulaGlass.highlights(),"Material retained glass");
  near(NebulaGlass.opacity(),1);near(NebulaGlass.blur(),0);near(NebulaGlass.refraction(),0);near(NebulaGlass.depth(),0);
  p.edit().putBoolean("expressive_design",false).apply();
  check(NebulaGlass.animations() && NebulaGlass.highlights(),"glass preferences lost");
  near(NebulaGlass.blur(),12);near(NebulaGlass.refraction(),.06f);near(NebulaGlass.depth(),.35f);
  // Imported/external preference edits must not leave cached values stale.
  p.edit().putInt("glass_blur",100).putInt("glass_opacity",100).apply();near(NebulaGlass.blur(),30);near(NebulaGlass.opacity(),1);
  p.edit().putBoolean("glass_custom",false).apply();near(NebulaGlass.opacity(),.72f);near(NebulaGlass.blur(),12);near(NebulaGlass.refraction(),.34f);
  reads=p.reads;p.edit().putInt("unrelated",1).apply();check(p.reads==reads,"unrelated setting rebuilds glass cache");
  p.edit().clear().apply();check(!NebulaGlass.custom(),"clear ignored");near(NebulaGlass.opacity(),.72f);
  for(int mode=0;mode<3;mode++)for(int mask=0;mask<8;mask++) {
   NebulaGlass.quality(mode);NebulaGlass.environment((mask&1)!=0,(mask&2)!=0,(mask&4)!=0);
   check(NebulaGlass.reduced()==(mode==2||mode==0&&mask!=0),"adaptive policy mismatch");
  }
  NebulaGlass.quality(0);NebulaGlass.environment(true,false,false);near(NebulaGlass.blur(),6);near(NebulaGlass.refraction(),0);near(NebulaGlass.opacity(),.85f);
  NebulaGlass.environment(false,false,false);near(NebulaGlass.blur(),12);near(NebulaGlass.refraction(),.34f);
  NebulaGlass.custom(true);NebulaGlass.setValue("blur",100);NebulaGlass.quality(2);near(NebulaGlass.blur(),6);NebulaGlass.quality(1);near(NebulaGlass.blur(),30);
  reads=p.reads;lookups=c.lookups;for(int i=0;i<10000;i++){NebulaGlass.reduced();NebulaGlass.blur();}check(p.reads==reads&&c.lookups==lookups,"adaptive draw polls settings");
  check(NebulaMessageBlur.enabled()==NebulaGlass.animations(),"dynamic blur default");
  p.edit().putBoolean("message_blur",true).putBoolean("expressive_design",true).apply();
  check(!NebulaMessageBlur.enabled(),"Material retained explicit bubble blur");
  p.edit().putBoolean("expressive_design",false).apply();
  check(NebulaMessageBlur.enabled(),"Material overwrote bubble override");
  p.edit().putBoolean("message_blur",false).putInt("message_blur_tint",109).apply();
  check(!NebulaMessageBlur.enabled() && NebulaMessageBlur.tintPercent()==90,"blur override and clamp");
  reads=p.reads;lookups=c.lookups;
  for(int i=0;i<10000;i++){NebulaMessageBlur.enabled();NebulaMessageBlur.tintPercent();}
  check(p.reads==reads && c.lookups==lookups,"bubble draw polls preferences");
  p.edit().clear().apply();
  check(NebulaMessageBlur.enabled()==NebulaGlass.animations() && NebulaMessageBlur.tintPercent()==55,"reset");
  for(int dpi=120;dpi<=640;dpi++) {
   AndroidUtilities.density=dpi/160f;
   int extra=AndroidUtilities.dp(6)-NebulaBubbleOutline.joinedInset();
   int wall=AndroidUtilities.dp(6)-extra+AndroidUtilities.dp(2);
   check(wall==AndroidUtilities.dp(8) && extra>=0 && extra<=1,"group wall at "+dpi);
  }
  AndroidUtilities.density=2;
  check(!NebulaBubbleOutline.enabled(),"outlines must be opt-in");
  p.edit().putBoolean("bubble_outline",true).putInt("bubble_outline_in",0xff71caff).putInt("bubble_outline_out",0xff76dfa7).apply();
  var canvas=new android.graphics.Canvas();var path=new android.graphics.Path();
  for(int step=0;step<=7;step++) {
   p.edit().putInt("bubble_outline_half_dp",step).apply();reads=p.reads;lookups=c.lookups;
   for(int i=0;i<1000;i++) {
    boolean out=i%2==1;check(NebulaBubbleOutline.enabled(),"outline flag");
    NebulaBubbleOutline.draw(canvas,path,out,193);
    near(canvas.paint.width/2f,Math.max(1,Math.min(step,6)));
    check(canvas.depth==0 && canvas.paint.rgb==(out?0xff76dfa7:0xff71caff) && canvas.paint.alpha==193,"outline state");
   }
   check(p.reads==reads && c.lookups==lookups,"outline draw polls preferences");
  }
  p.edit().clear().apply();check(!NebulaBubbleOutline.enabled(),"reset outlines");
  check(NebulaContrast.verifiedCheck(-1,-1)==0xff000000,"white check on white badge");
  check(NebulaContrast.verifiedCheck(0xff000000,0xff121212)==-1,"dark check on dark badge");
  check(NebulaContrast.verifiedCheck(-1,0xff33a8e6)==-1,"preserve Telegram blue");
  check(NebulaContrast.verifiedCheck(0xff163053,0xffa6ceff)==0xff163053,"readable custom badge");
  for(int gray=0;gray<256;gray++){
   int badge=0xff000000|gray*0x010101;
   check(NebulaContrast.hasContrast(NebulaContrast.verifiedCheck(badge,badge),badge,3f),"header transition");
  }
  check(NebulaContrast.legible(-1,0xfefafafa)==0xff000000,"white on white");
  check(NebulaContrast.legible(0xff000000,0xfe242a2f)==-1,"dark on dark");
  check(NebulaContrast.legible(0x99ffffff,0xff121212)==0x99ffffff,"preserve readable ink and fade");
  check(NebulaContrast.legible(0xfffafafa,0xffb7b7b7)==0xff000000,"bot keyboard on light service fill");
  check(NebulaContrast.legible(0x99ffffff,0xfff8f8f8)==0x99000000,"disabled inline action keeps its opacity");
  check(NebulaContrast.legible(0xff95ef89,0xff0f1b0f)==0xff95ef89,"keep readable success button");
  check(NebulaContrast.legible(0,0xff000000)==0,"do not reveal hidden text");
  for(String q:new String[]{"User_Name","@User_Name","https://t.me/User_Name/","telegram.me/User_Name","t.me/User_Name"})
   check("User_Name".equals(NebulaPeerSearch.handle(q)),"handle "+q);
  for(String q:new String[]{"@","id: 12345","@name text","test@example.org","t.me/+token","t.me/channel/20","https://t.me/addtheme/abc","t.me2/foo","обычный запрос"})
   check(q.equals(NebulaPeerSearch.handle(q)),"altered search "+q);
  System.out.println("8,000 inset outline draws, 6 widths, two colours, contrast and peer lookups passed");
  System.out.println("Bubble blur settings: 20,000 cached reads, live override and reset passed");
  System.out.println("Glass preferences: 40,000 warmed getter calls without preference access; edits, bounds and reset passed");
 }
}'''
    }
    sources=[str(ui/name) for name in ('NebulaMessagePreferences.java', 'NebulaBubbleOutline.java', 'NebulaContrast.java', 'NebulaPeerSearch.java')]
    for path, text in files.items():
        p=work/path;p.parent.mkdir(parents=True,exist_ok=True);p.write_text(text,encoding='utf-8');sources.append(str(p))
    sources.append(str(root/'platform/android/overlay/TMessagesProj/src/main/java/app/nebulagram/ui/NebulaGlassPolicy.java'))
    sources.append(str(root/'platform/android/overlay/TMessagesProj/src/main/java/app/nebulagram/ui/NebulaGlass.java'))
    subprocess.run(['javac','-encoding','UTF-8','-d',str(work),*sources],check=True)
    subprocess.run(['java','-cp',str(work),'GlassPrefsCheck'],check=True)

    # One recycled result can display an active counter, a muted one, an invite or a bot button.
    cells = tree / 'TMessagesProj/src/main/java/org/telegram/ui/Cells'
    search = (cells / 'ProfileSearchCell.java').read_text(encoding='utf-8')
    assert 'new StaticLayout(countString, badgeTextPaint,' in search
    assert 'updateBadgeColors(muted ? Theme.key_chats_unreadCounterMuted : Theme.key_chats_unreadCounter,' in search
    assert 'updateBadgeColors(Theme.key_featuredStickers_addButton, Theme.key_featuredStickers_buttonText)' in search
    assert 'badgeTextPaint.getColor()' in next(line for line in search.splitlines() if 'openButtonText.draw(' in line)
    badge = '''class SearchBadgeCheck {
    static class Paint { int color; void setColor(int color) { this.color = color; } }
    static class Theme { static int getColor(int key, int[] provider) { return provider[key]; } }
    final Paint badgeTextPaint = new Paint(), badgeBackgroundPaint = new Paint();
    final int[] resourcesProvider = {0xfffafafa, 0xff404040, 0xffffffff, 0xff121212};
    ''' + method(search, 'private void updateBadgeColors(') + '''
    void check(int key, int expected) {
        updateBadgeColors(key, 2);
        if (badgeTextPaint.color != expected || badgeBackgroundPaint.color != resourcesProvider[key])
            throw new AssertionError("Search badge ink or fill " + key);
    }
    public static void main(String[] args) {
        SearchBadgeCheck row = new SearchBadgeCheck();
        row.check(0, 0xff000000);
        row.check(1, 0xffffffff);
        row.check(0, 0xff000000);
        row.resourcesProvider[2] = 0xff121212;
        row.check(3, 0xffffffff);
        row.check(0, 0xff121212);
        System.out.println("Recycled search results, muted counts and bot buttons passed");
    }
}'''
    (work / 'SearchBadgeCheck.java').write_text(badge, encoding='utf-8')
    subprocess.run(['javac', '-encoding', 'UTF-8', '-cp', str(work), str(work / 'SearchBadgeCheck.java')], check=True)
    subprocess.run(['java', '-cp', str(work), 'SearchBadgeCheck'], check=True)

    components = cells.parent / 'Components'
    picker = (components / 'CheckBoxBase.java').read_text(encoding='utf-8')
    viewer = (components / 'CheckBox.java').read_text(encoding='utf-8')
    attach = (components / 'ChatAttachAlert.java').read_text(encoding='utf-8')
    assert 'textPaint.setColor(checkPaint.getColor())' in picker
    assert 'NebulaContrast.legible(ink, color)' in viewer and 'textPaint.setColor(ink)' in viewer
    assert 'NebulaContrast.legible(getThemedColor(Theme.key_dialogRoundCheckBoxCheck), fill)' in attach
    media = '''class MediaBadgeCheck {
    static class Theme { static int key_chat_attachCheckBoxCheck = 8; }
    static class Paint {
        int color; boolean gradient;
        void setColor(int value) {color=value;}
        int getColor(){return color;}
        Object getShader(){return gradient ? this : null;}
    }
    static void check(int ink, int fill, String checkedText, int key, boolean gradient, int expected) {
        boolean cutCheck=false, forbidden=false;
        int checkColorKey=key;
        Paint circlePaint=new Paint(),checkPaint=new Paint();
        circlePaint.color=fill; circlePaint.gradient=gradient; checkPaint.color=ink;
        ''' + method(picker, 'if (!forbidden && !cutCheck && circlePaint != null') + '''
        if (checkPaint.color!=expected || circlePaint.color!=fill) throw new AssertionError("selection " + checkedText);
    }
    public static void main(String[] args) {
        int light=0xfffafafa,dark=0xff121212;
        for (String n : new String[]{null, "1", "22", "103"}) {
            check(-1,light,n,8,false,0xff000000);
            check(dark,dark,n,8,false,-1);
            check(-1,0xff2186ce,n,8,false,-1);
            check(-1,light,n,8,true,-1);
        }
        check(-1,light,null,1,false,-1);
        System.out.println("Media order numbers, attachment ticks and custom fills passed");
    }
}'''
    (work / 'MediaBadgeCheck.java').write_text(media, encoding='utf-8')
    subprocess.run(['javac', '-encoding', 'UTF-8', '-cp', str(work), str(work / 'MediaBadgeCheck.java')], check=True)
    subprocess.run(['java', '-cp', str(work), 'MediaBadgeCheck'], check=True)

    reply = (cells.parent / 'Components/ReplyMessageLine.java').read_text(encoding='utf-8')
    chat = (cells / 'ChatMessageCell.java').read_text(encoding='utf-8')
    assert 'replyLine.replyTextColor(Theme.chat_replyTextPaint.getColor())' in chat
    assert 'replyLine.replyTextColor(Theme.chat_replyTextPaint.linkColor)' in chat
    assert '((ChatMessageCell) parentView).replyLine == this' in reply
    assert 'neutralReplySurface = 0;' in method(reply, 'public int check(MessageObject')
    repair = method(reply, 'private void ensureReplyContrast(')
    repair = repair.replace('app.nebulagram.ui.NebulaAppearance.replyBackground()', 'backdrop')
    test = '''import app.nebulagram.ui.NebulaContrast;
class ReplyCheck {
    static class Color {static final int WHITE=-1;}
    static class ColorUtils {
        static int compositeColors(int fg,int bg) {
            int a=fg>>>24, out=0xff000000;
            for(int s=0;s<24;s+=8) out|=((((fg>>s)&255)*a+((bg>>s)&255)*(255-a))/255)<<s;
            return out;
        }
    }
    static class Theme {
        static int multAlpha(int c,float f){return (c&0xffffff)|((int)((c>>>24)*f)<<24);}
    }
    boolean reversedOut, hasColor3, backdrop;
    int neutralReplySurface,color1,color2,color3,backgroundColor,nameColor;
    ''' + repair + method(reply, 'public int replyTextColor(') + '''
    public static void main(String[] args) {
        ReplyCheck r=new ReplyCheck();
        for(int bubble:new int[]{0xff000000,0xff121212,0xffffffff,0xffeeeae7})
        for(int edge:new int[]{0,0x04ffffff,bubble})
        for(boolean plate:new boolean[]{false,true}) {
            r.color1=r.color2=r.color3=edge;
            r.backdrop=plate;
            r.nameColor=bubble;
            r.ensureReplyContrast(bubble);
            int surface=r.neutralReplySurface;
            assert (surface!=bubble)==plate;
            assert NebulaContrast.hasContrast(r.color1,surface,3f);
            assert NebulaContrast.hasContrast(r.nameColor,surface,4.5f);
            assert NebulaContrast.hasContrast(r.replyTextColor(edge),surface,4.5f);
        }
        r.neutralReplySurface=0;
        r.color1=r.nameColor=0xff32aadd;
        r.backgroundColor=0x1932aadd;
        r.ensureReplyContrast(0xff000000);
        assert r.color1==0xff32aadd && r.nameColor==r.color1 && r.backgroundColor==0x1932aadd;
        assert r.replyTextColor(0x99ffffff)==0x99ffffff;
        r.reversedOut=r.hasColor3=true;
        r.color1=r.color2=r.color3=0;
        r.ensureReplyContrast(0xff000000);
        assert (r.color1>>>24)<(r.color2>>>24) && (r.color2>>>24)<(r.color3>>>24);
    }
}
    '''
    (work / 'ReplyCheck.java').write_text(test, encoding='utf-8')
    subprocess.run(['javac', '-encoding', 'UTF-8', '-cp', str(work), str(work / 'ReplyCheck.java')], check=True)
    subprocess.run(['java', '-ea', '-cp', str(work), 'ReplyCheck'], check=True)
    print("Reply contrast: invisible and translucent edges, text, disabled plate and peer accents passed")

    # Use the same computed ink for the bubble, long-press count and list of people who reacted.
    reactions = (cells.parent / 'Components/Reactions/ReactionsLayoutInBubble.java').read_text(encoding='utf-8')
    tabs = (cells.parent / 'Components/ReactionTabHolderView.java').read_text(encoding='utf-8')
    assert 'button.fromTextColor = lastButton.blendedTextColor;' in reactions
    assert 'textPaint.setColor(lastDrawnTextColor);' in reactions
    assert 'scrimPreviewCounterDrawable.setTextColor(lastDrawnTextColor);' in reactions
    assert 'applyReactionColors(' in method(tabs, 'public void setOutlineProgress(')
    assert 'applyReactionColors(' in method(tabs, 'public void updateColors()')
    check = '''import app.nebulagram.ui.NebulaContrast;
class ReactionCheck {
    static class Color {
        static final int WHITE=-1, BLACK=0xff000000;
        static int alpha(int c){return c>>>24;}
    }
    static class ColorUtils {
        static int setAlphaComponent(int c,int a){return (c&0xffffff)|(a<<24);}
        static int blendARGB(int a,int b,float f){
            int out=0;
            for(int s=0;s<=24;s+=8) out|=(int)(((a>>>s)&255)*(1-f)+((b>>>s)&255)*f)<<s;
            return out;
        }
        static int compositeColors(int fg,int bg){
            int a=fg>>>24,out=0xff000000;
            for(int s=0;s<24;s+=8) out|=((((fg>>s)&255)*a+((bg>>s)&255)*(255-a))/255)<<s;
            return out;
        }
    }
    static class AndroidUtilities {static float computePerceivedBrightness(int c){return 0;}}
    static class Theme {
        static final int key_chat_inBubble=0,key_chat_outBubble=1,key_chat_compact_background=2,
            key_chat_serviceBackground=3,key_actionBarDefaultSubmenuBackground=4,
            key_chat_inReactionButtonText=5,key_chat_inReactionButtonTextSelected=6;
        static int[] colors={0xff000000,-1,-1,0xff121212,0xff000000,-1,-1};
        static int getColor(int k){return colors[k];}
        static int getColor(int k,Theme p){return colors[k];}
        static int getCompactOutBubbleColor(Theme p){return 0xff000000;}
        static int multAlpha(int c,float f){return ColorUtils.setAlphaComponent(c,(int)((c>>>24)*f));}
        static boolean isCurrentThemeDark(){return true;}
        boolean isDark(){return true;}
    }
    static class ChatMessageCell {boolean compact; boolean isCompactMode(){return compact;}}
    static class PorterDuff {enum Mode {MULTIPLY}}
    static class PorterDuffColorFilter {int color; PorterDuffColorFilter(int c,PorterDuff.Mode m){color=c;}}
    Theme resourcesProvider;
    ChatMessageCell parentView=new ChatMessageCell();
    boolean outgoing;
    boolean isOutOwner(){return outgoing;}
    float service,outlineProgress;
    float getDrawServiceShaderBackground(){return service;}
    int fromTextColor,textColor,serviceTextColor,blendedTextColor,lastDrawnTextColor;
    int fromBackgroundColor,backgroundColor,serviceBackgroundColor,lastDrawnBackgroundColor;
    int fromTagDotColor,lastDrawnTagDotColor;
    ReactionCheck bgPaint=this,counterView=this,drawable=this;
    int tabInk,tabFill;
    void setColor(int c){tabFill=c;}
    int getCurrentTextColor(){return tabInk;}
    void setTextColor(int c){tabInk=c;}
    PorterDuffColorFilter filter;
    PorterDuffColorFilter getColorFilter(){return filter;}
    void setColorFilter(PorterDuffColorFilter f){filter=f;}
    ''' + method(reactions,'private int reactionSurface(') + method(reactions,'private static int blendReactionColor(') + method(reactions,'protected void updateColors(float progress)') + method(tabs,'private void applyReactionColors(') + '''
    public static void main(String[] args) {
        ReactionCheck r=new ReactionCheck();
        r.textColor=-1; r.backgroundColor=0xfffafafa;
        r.updateColors(1);
        assert r.lastDrawnTextColor==Color.BLACK && r.lastDrawnBackgroundColor==0xfffafafa;
        r.fromBackgroundColor=r.backgroundColor;
        r.fromTextColor=r.blendedTextColor;
        for(int i=0;i<=100;i++){
            r.updateColors(i/100f);
            assert r.lastDrawnTextColor==Color.BLACK : "count-only flash";
        }
        r.backgroundColor=0x27ffffff;
        for(int i=0;i<=100;i++){
            r.outlineProgress=i/100f;
            r.updateColors(r.outlineProgress);
            int visible=ColorUtils.compositeColors(r.lastDrawnBackgroundColor,Color.BLACK);
            assert NebulaContrast.hasContrast(visible,r.lastDrawnTextColor,3f);
            r.applyReactionColors(-1);
            assert NebulaContrast.hasContrast(ColorUtils.compositeColors(r.tabFill,Color.BLACK),r.tabInk,3f);
            assert r.filter.color==r.tabInk;
        }
        assert r.lastDrawnTextColor==-1 && r.tabInk==Color.BLACK;
        r.outgoing=true; r.updateColors(1); assert r.lastDrawnTextColor==Color.BLACK;
        r.parentView.compact=true; r.updateColors(1); assert r.lastDrawnTextColor==-1;
        r.outgoing=false; r.updateColors(1); assert r.lastDrawnTextColor==Color.BLACK;
        r.parentView.compact=false;
        r.textColor=0xff8ad9ff; r.updateColors(1); assert r.lastDrawnTextColor==r.textColor;
        r.textColor=0xff000000; r.backgroundColor=0xff111111; r.updateColors(1); assert r.lastDrawnTextColor==-1;
        r.service=1; r.serviceBackgroundColor=-1; r.serviceTextColor=-1;
        r.updateColors(1); assert r.lastDrawnTextColor==Color.BLACK;
        r.serviceBackgroundColor=0; r.updateColors(1); assert r.lastDrawnTextColor==-1;
    }
}
    '''
    (work / 'ReactionCheck.java').write_text(check, encoding='utf-8')
    subprocess.run(['javac', '-encoding', 'UTF-8', '-cp', str(work), str(work / 'ReactionCheck.java')], check=True)
    subprocess.run(['java', '-ea', '-cp', str(work), 'ReactionCheck'], check=True)
    print("Reaction contrast: selected, translucent, compact, service, count changes and reaction tabs passed")

    # Reuse a single button through theme switches, icon swaps and the old unfilled composer.
    enter = (cells.parent / 'Components/ChatActivityEnterView.java').read_text(encoding='utf-8')
    button = enter[enter.index('public void setResourceId(int resId)', enter.index('class SendButton ')):]
    assert 'sendColorsApplied = false;' in method(button, 'public void setResourceId(')
    assert 'loadingPaint.setColor(onFillColor);' in button
    send = '''class SendCheck {
        static class Theme {
            static final int key_chat_messagePanelSend=0,key_glass_defaultIcon=1,key_chat_messagePanelVoicePressed=2;
            static int getColor(int key,int[] colors){ return colors[key]; }
        }
        static class Color {
            static final int WHITE=-1;
            static int argb(int a,int r,int g,int b){return a<<24 | r<<16 | g<<8 | b;}
            static int red(int c){return c>>16&255;}
            static int green(int c){return c>>8&255;}
            static int blue(int c){return c&255;}
        }
        static class ColorUtils {static int setAlphaComponent(int c,int a){return c&0xffffff | a<<24;}}
        static class PorterDuff {enum Mode {SRC_IN}}
        static class PorterDuffColorFilter {
            int color;
            PorterDuffColorFilter(int c,PorterDuff.Mode mode){color=c;}
        }
        static class Target {
            int color, changes;
            void setColor(int c){color=c;}
            void setTextColor(int c){color=c;}
            void setColorFilter(PorterDuffColorFilter f){color=f.color; changes++;}
        }
        final int[] resourcesProvider = {0xfefafafa,-1,-1};
        boolean isNewDesignSendButton = true, background;
        boolean shouldDrawBackground(){return background;}
        int getFillColor(){return -1;}
        Target priceText=new Target(),backgroundPaint=new Target(),drawable=new Target(),
            inactiveDrawable=new Target(),drawableInverse=new Target();
    ''' + button[button.index('private int drawableColor,'):button.index('public void setLoading(boolean shown,')] + '''
        public static void main(String[] args) {
            SendCheck b=new SendCheck();
            b.updateColors();
            assert b.backgroundPaint.color==0xfefafafa && b.drawable.color==0xff000000;
            assert b.drawableInverse.color==0xff000000 && b.inactiveDrawable.color==0xb4000000;
            assert b.priceText.color==0xff000000 && b.onFillColor==0xff000000;
            b.updateColors();
            assert b.drawable.changes==1;
            b.resourcesProvider[0]=0xff1261aa;
            b.updateColors();
            assert b.drawable.color==-1 && b.drawableInverse.color==-1 && b.priceText.color==-1;
            b.drawable=new Target();
            b.sendColorsApplied=false;
            b.updateColors();
            assert b.drawable.color==-1;
            b.isNewDesignSendButton=false;
            b.updateColors();
            assert b.drawable.color==0xff1261aa && b.drawableInverse.color==-1;
            b.background=true;
            b.updateColors();
            assert b.drawable.color==0xff1261aa && b.drawableInverse.color==0xff000000;
        }
    }
    '''
    (work / 'SendCheck.java').write_text(send, encoding='utf-8')
    subprocess.run(['javac', '-encoding', 'UTF-8', '-cp', str(work), str(work / 'SendCheck.java')], check=True)
    subprocess.run(['java', '-ea', '-cp', str(work), 'SendCheck'], check=True)
    print("Send button: light and dark accents, icon changes, price, loading and legacy fill passed")


    source=(tree/'TMessagesProj/src/main/java/org/telegram/utils/glass/source/GlassSourceRenderNode.java').read_text(encoding='utf-8')
    methods='\n'.join(method(source,s) for s in ['public void setBlur(float radius)', 'public void setBlur(float radius, RenderEffect effect)', 'private void nebulaSetBlur(float radius, RenderEffect input)'])
    methods=methods.replace('app.nebulagram.ui.NebulaGlass.','Settings.').replace('org.telegram.messenger.AndroidUtilities.dpf2','dp')
    fields=source[source.index('    private float nebulaBlurRadius'):source.index('    @RequiresApi',source.index('    private float nebulaBlurRadius'))]
    java='''class BlurReuseCheck {
 static class RenderEffect {
  static int creates; RenderEffect inner,outer;float radius;
  static RenderEffect createBlurEffect(float x,float y,Object mode){if(x<=0||y<=0)throw new AssertionError("invalid radius");creates++;RenderEffect r=new RenderEffect();r.radius=x;return r;}
  static RenderEffect createChainEffect(RenderEffect outer,RenderEffect inner){creates++;RenderEffect r=new RenderEffect();r.inner=inner;r.outer=outer;return r;}
 }
 static class RenderNode {int installs;RenderEffect value;void setRenderEffect(RenderEffect e){installs++;value=e;}}
 static class Shader {static class TileMode {static Object CLAMP;}}
 static class Settings {static boolean custom,reduced;static boolean reduced(){return reduced;}static float radius;static boolean custom(){return custom;}static float blur(){return radius;}}
 static float dp(float n){return n*2;}
 final RenderNode renderNode=new RenderNode();
 FIELDS
 METHODS
 static void check(boolean b,String why){if(!b)throw new AssertionError(why);}
 public static void main(String[] args){
  BlurReuseCheck source=new BlurReuseCheck();source.setBlur(12);
  for(int i=0;i<10000;i++)source.setBlur(12);
  check(RenderEffect.creates==1&&source.renderNode.installs==1,"identical effects recreated");
  source.setBlur(10);check(source.renderNode.installs==2,"new radius ignored");
  RenderEffect input=new RenderEffect();source.setBlur(10,input);int creates=RenderEffect.creates,installs=source.renderNode.installs;
  for(int i=0;i<10000;i++)source.setBlur(10,input);
  check(RenderEffect.creates==creates&&source.renderNode.installs==installs,"same chain recreated");
  source.setBlur(10,new RenderEffect());check(source.renderNode.installs==++installs,"new input ignored");
  source.setBlur(10);check(source.renderNode.installs==++installs&&source.renderNode.value.inner==null,"chain stuck on plain blur");
  source.setBlur(0,input);check(source.renderNode.value==input,"zero blur loses input");source.setBlur(0);check(source.renderNode.value==null,"zero blur not removed");
  Settings.custom=true;Settings.radius=7;source.setBlur(12);check(source.renderNode.value.radius==14,"custom effective radius ignored");
  creates=RenderEffect.creates;source.setBlur(30);check(RenderEffect.creates==creates,"same effective custom radius recreated");
  Settings.radius=8;source.setBlur(30);check(source.renderNode.value.radius==16,"changed preference ignored");
  Settings.custom=false;source=new BlurReuseCheck();source.setBlur(0);source.setBlur(0);check(source.renderNode.installs==1,"initial zero not cached");
  Settings.reduced=true;source.setBlur(30);check(source.renderNode.value.radius==12,"light cap ignored");Settings.reduced=false;source.setBlur(30);check(source.renderNode.value.radius==30,"full radius not restored");
  System.out.println("Blur effects: 20,000 unchanged setters cached; radius, chain, custom and zero transitions passed");
 }
}'''.replace('FIELDS',fields).replace('METHODS',methods)
    p=work/'BlurReuseCheck.java';p.write_text(java,encoding='utf-8')
    subprocess.run(['javac','-encoding','UTF-8',str(p)],check=True)
    subprocess.run(['java','-cp',str(work),'BlurReuseCheck'],check=True)

    # Exercise the real shader controller: a slider tick is only .005, well
    # below the old .1 cutoff. Unchanged frames must still reuse the effect.
    liquid = (tree/'TMessagesProj/src/main/java/org/telegram/ui/Components/blur3/LiquidGlassEffect.java').read_text(encoding='utf-8')
    liquid = re.sub(r'^(package |import (?!java[.])|@RequiresApi).*\n', '', liquid, flags=re.M)
    (work/'LiquidGlassEffect.java').write_text(liquid, encoding='utf-8')
    (work/'LiquidSliderCheck.java').write_text('''
class RenderNode {
 int installs; RenderEffect effect;
 int getWidth(){return 300;} int getHeight(){return 64;}
 void setRenderEffect(RenderEffect e){installs++;effect=e;}
}
class RuntimeShader {
 static float intensity; RuntimeShader(String code){}
 void setFloatUniform(String name,float... values){if(name.equals("refract_intensity"))intensity=values[0];}
}
class RenderEffect {
 static int creates;
 static RenderEffect createRuntimeShaderEffect(RuntimeShader s,String name){creates++;return new RenderEffect();}
}
class Color {
 static int alpha(int c){return c>>>24;} static int red(int c){return (c>>16)&255;}
 static int green(int c){return (c>>8)&255;} static int blue(int c){return c&255;}
}
class AndroidUtilities {static String readRes(int id){return "shader";}}
class R {static class raw {static int liquid_glass_shader, liquid_glass_arrow_shader;}}
class LiquidSliderCheck {
 static void check(boolean b,String why){if(!b)throw new AssertionError(why);}
 static void update(LiquidGlassEffect effect,float intensity){effect.update(300,64,0,0,32,32,32,32,11,intensity,1.2f,0x99000000,0,0,1);}
 public static void main(String[] args){
  RenderNode node=new RenderNode(); LiquidGlassEffect effect=new LiquidGlassEffect(node);
  update(effect,0);int installs=node.installs;
  for(int i=1;i<=100;i++){
   update(effect,i*.005f);
   check(Math.abs(RuntimeShader.intensity-i*.005f)<.00001f,"slider tick skipped at "+i);
  }
  check(node.installs==installs+100,"slider did not refresh every tick");
  installs=node.installs;for(int i=0;i<10000;i++)update(effect,.5f);
  check(node.installs==installs,"unchanged intensity rebuilds shader");
  effect.setEnabled(false);check(node.effect==null,"zero/reduced bypass retains distortion");
  installs=node.installs;effect.setEnabled(false);check(node.installs==installs,"bypass not cached");
  int creates=RenderEffect.creates;
  for(int i=0;i<10000;i++)update(effect,(i%101)*.005f);
  check(node.effect==null&&node.installs==installs,"disabled geometry update restored refraction");
  check(RenderEffect.creates==creates,"disabled frames create GPU effects");
  effect.setEnabled(true);check(node.effect!=null,"effect not restored");
  check(RenderEffect.creates==creates+1,"latest disabled state not published once on enable");
  check(Math.abs(RuntimeShader.intensity-(9999%101)*.005f)<.00001f,"stale uniforms on enable");
  System.out.println("Liquid glass: 100 slider ticks, 10,000 unchanged frames and 10,000 disabled updates without GPU effects passed");
 }
}''', encoding='utf-8')
    subprocess.run(['javac','-encoding','UTF-8',str(work/'LiquidGlassEffect.java'),str(work/'LiquidSliderCheck.java')],check=True)
    subprocess.run(['java','-cp',str(work),'LiquidSliderCheck'],check=True)

    # NebulaTheme.of is called from onDraw and onMeasure in eight of our views.
    # Every call used to read a preference, ask for the resource configuration
    # and allocate a palette, which is a preference lock and garbage per frame.
    theme = (root / 'platform/android/overlay/TMessagesProj/src/main/java/app/nebulagram/ui/NebulaTheme.java').read_text(encoding='utf-8')
    body = method(theme, 'public static NebulaTheme of(Context context)')
    assert 'getSharedPreferences' not in body, 'NebulaTheme.of reads preferences on a draw path'
    assert 'getConfiguration' not in body, 'NebulaTheme.of asks for the configuration on a draw path'
    assert 'cached' in body, 'NebulaTheme.of does not reuse the palette'
    assert 'private static volatile Boolean materialYou;' in theme, 'the Material You flag is not cached'
    assert 'registerOnSharedPreferenceChangeListener(materialYouListener)' in theme, 'the cached flag is never invalidated'
    # A static holding an Activity outlives it; the palette keeps the application.
    assert 'getApplicationContext()' in body, 'the cached palette may hold an Activity'

    # Shaders are native objects, and rebuilding one makes the paint recompile
    # its fill program. The profile header draws on every scroll frame.
    art = (root / 'platform/android/overlay/TMessagesProj/src/main/java/app/nebulagram/ui/NebulaProfileArt.java').read_text(encoding='utf-8')
    for name in ['IdentityBackground']:
        start = art.index('class ' + name)
        section = art[start:art.index(chr(10) + '    }', start)]
        assert 'new LinearGradient' in section and 'gradient == null' in section, name + ' rebuilds its shader every frame'
    print('Palette and shader reuse: theme cached with invalidation, profile gradients rebuilt only on change')

