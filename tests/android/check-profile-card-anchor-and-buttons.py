"""Check production profile-only scope, circle paint geometry, and blurred-menu anchor lifetime."""
import argparse
import re
from pathlib import Path
import subprocess
import tempfile

root = Path(__file__).resolve().parents[2]
p = argparse.ArgumentParser()
p.add_argument('--tree', type=Path, required=True, help='fresh pinned Telegram tree after overlays and all patches')
tree = p.parse_args().tree
src = tree / 'TMessagesProj/src/main/java'
org = src / 'org/telegram/ui'
over = src / 'app/nebulagram/ui'
art = (over / 'NebulaProfileArt.java').read_text(encoding='utf-8')
glass = (over / 'NebulaSectionGlass.java').read_text(encoding='utf-8')
style = (over / 'NebulaProfileStyle.java').read_text(encoding='utf-8')
activity = (org / 'ProfileActivity.java').read_text(encoding='utf-8')
options = (org / 'Components/ItemOptions.java').read_text(encoding='utf-8')
listview = (org / 'Components/RecyclerListView.java').read_text(encoding='utf-8')
actions = (org / 'Components/ProfileActionsView.java').read_text(encoding='utf-8')
assert 'profileSections(listView, resourcesProvider); // NebulaGram' in activity
assert 'sections(mediaPages[a].listView, resourcesProvider)' in (org / 'Components/SharedMediaLayout.java').read_text(encoding='utf-8')
assert 'installSections(list, provider, false);' in style and 'installSections(list, provider, true);' in style
assert 'new NebulaSectionGlass(list, allowWhiteSweep)' in style and 'new NebulaSectionGlass(scroll, false)' in style
assert 'this(owner, true);' in glass
assert 'final boolean sweep = allowWhiteSweep && !(owner instanceof NebulaCard)' in glass
assert '&& !(backdrop instanceof SettingsBackdrop);' in glass
assert 'if (sweep && !reduced && NebulaGlass.highlights())' in glass
settings = (org / 'SettingsActivity.java').read_text(encoding='utf-8')
assert 'listView.useNebulaSettingsMaterial()' in settings
assert 'installSettingsBackdrop(this, resourcesProvider)' in listview
assert 'settingsSections(listView, getResourceProvider())' in (org / 'ThemeActivity.java').read_text(encoding='utf-8')
assert 'void settingsSections(RecyclerListView list, Theme.ResourcesProvider provider) {\n        installSections(list, provider, false);' in style
assert 'float highlightShift = sweep ? shift + (1f - progress) * .32f : 0f;' in glass
assert all(text in glass for text in ('painted = hardware.draw(', 'paint.setColor(Theme.multAlpha(tint, alpha * opacity))', 'highlights.draw(canvas, path, bounds, dark, alpha, highlightShift,'))
assert activity.count('itemOptions.keepSectionAnchorInPlace();') == 1
assert re.search(r'if \(app\.nebulagram\.ui\.NebulaProfileStyle\.glassMenu\(\)\) \{[^}]+keepSectionAnchorInPlace', activity)
assert 'drawScrim = true;' in options and 'return setDrawScrim(false);' in options
assert 'canvas.drawColor(Theme.multAlpha(dim, dimProgress));' in options
assert 'child.getVisibility() != View.VISIBLE || child.getAlpha() <= 0' in listview
assert actions.count('top + (round ? dpf2(2) : 0f)') == 2
assert 'hit.rect.contains(x, y)' in actions and 'info.addAction(AccessibilityNodeInfo.ACTION_CLICK);' in actions
assert 'return cell.top + diameter() + dp(lines > 1 ? 1 : 4);' in art
assert 'return rect.top + (diameter() - actionIconSize()) * .5f;' in art
assert 'glass.draw(canvas, iconCircle, key, radius, alpha, getX(), getY());' in art and 'canvas.drawCircle(cx, cy, radius, actionFill);' in art
cap = re.search(r'                final View capturedAnchor = [^\n]+\n.*?                \}\);', options, re.S).group(0)
assert cap.count('setAlpha(') == 2 and 'if (capturedAnchor != null)' in cap
geom = re.search(r'        static float actionCircleRadius\(.*?\n        \}', art, re.S).group(0)
row = re.search(r'    public static final class ActionRow \{.*?\n    \}', art, re.S).group(0)
fixture = r"""
import java.util.ArrayList;
final class ProfileAnchorCheck {
    static float density=1f;
    static int dp(float d){return d==0 ? 0 : (int)Math.ceil(d*density);}
    static final class AndroidUtilities {static float dpf2(float d){return d*density;}}
    ACTION_ROW
    RADIUS
    public static void main(String[] args) {
        int circles=0;
        for (float ds : new float[]{1f, 1.15f, 1.5f, 2f, 2.625f, 3f, 3.5f})
            for(int w : new int[]{280,320,340,360,390,412,512,768})
                for(int n=1;n<=6;n++) for(boolean owner : new boolean[]{true,false})
                    for(boolean rtl : new boolean[]{true,false}) for(int lines=1;lines<=3;lines++){
                        density=ds;
                        ActionRow row = new ActionRow();
                        row.measure(dp(w),n,dp(22),true,owner,rtl);
                        float slot=row.width(), caption=dp(18*lines), height=dp(owner?106:98);
                        int room=Math.max(dp(48), (int)Math.min(slot-2*dp(1),height-caption));
                        int diameter=Math.min(room,dp(owner?66:60));
                        int icon=dp(owner?32:30), center=(diameter-icon)/2+icon/2;
                        float fitted=Math.min(Math.min(center,diameter-center),slot*.5f-dp(1));
                        float r=actionCircleRadius(fitted,icon);
                        if (r>fitted+.001f || r<=0 || r<fitted-4*ds-.001f) fail("circle no longer compact");
                        if (r<Math.min(fitted,icon*.5f+3*ds)-.001f) fail("lost icon clearance");
                        if (w>=320 && slot/ds<47.9f) fail("target unexpectedly narrowed");
                        if (n<=4 && w >= 390 && Math.abs(fitted-r-4*ds)>.001f) fail("normal buttons must shrink 8dp");
                        for(int i=0;i<n;i++)if(row.left(i)<-.001f||row.left(i)+slot>dp(w)+.001f)fail("slot outside layout");
                        circles++;
                    }
        View first = new View(.73f), second = new View(.41f), third = new View(1f);
        Capture a = new Capture(first,true), b = new Capture(second,true), c = new Capture(first,true);
        a.capture(); b.capture(); c.capture();
        if(first.alpha!=.73f || second.alpha!=.41f || first.sets+second.sets!=0) fail("live row alpha flicker before blur callback");
        ScrimOptions.complete(2);ScrimOptions.complete(0);ScrimOptions.complete(0);
        if(first.alpha!=.73f || second.alpha!=.41f || first.sets+second.sets!=0) fail("out-of-order callbacks touched the live row");
        for(Capture cap:new Capture[]{a,b,c}) if(!cap.installed())fail("menu blur lost");
        Capture nativeMenu = new Capture(third,false);nativeMenu.capture();
        if(third.alpha!=0f || third.sets!=1)fail("unrelated native anchor capture changed");
        ScrimOptions.complete(0);
        if(third.alpha!=1f || third.sets!=2 || !nativeMenu.installed())fail("unrelated native anchor restore changed");
        System.out.println(circles+" circle size/clearance cases; 3 out-of-order profile captures and 1 unchanged native capture passed");
    }
    static void fail(String s){throw new AssertionError(s);}
    static final class View {float alpha;int sets;View(float v){alpha=v;}void setAlpha(float v){alpha=v;sets++;}}
    interface BitmapCallback {void run(Object bg,Object option);}
    static final class ScrimOptions {
        static final ArrayList<BitmapCallback> actions=new ArrayList<>();
        static void makeGlobalBlurBitmaps(Object target, BitmapCallback callback){actions.add(callback);}
        static void complete(int i){actions.remove(i).run(new Object(),new Object());}
    }
    static final class Layout { boolean invalidated; void invalidate(){invalidated=true;} }
    static final class BlurSource {Object bitmap;void setBitmap(Object b){bitmap=b;}}
    static final class Blur3Utils {static void checkBitmapSourceMatrixScale(BlurSource source, Capture host){} }
    static final class Capture {
        final View scrimView;final boolean keepSectionAnchorInPlace;final boolean blur=true;
        final BlurSource scrimBlur3SourceBitmap=new BlurSource();
        final Layout layout=new Layout(); final Object pointContainer=new Object(); Object blurBitmap;
        Capture(View view, boolean keep){scrimView=view;keepSectionAnchorInPlace=keep;}
        boolean installed(){return blurBitmap!=null&&scrimBlur3SourceBitmap.bitmap!=null&&layout.invalidated;}
        void capture(){CAPTURE}
    }
}
""".replace('ACTION_ROW', row).replace('RADIUS', geom).replace('CAPTURE', cap.replace('DimView.this','this'))
with tempfile.TemporaryDirectory(prefix='profile-card-anchor-') as name:
    path = Path(name) / 'ProfileAnchorCheck.java'
    path.write_text(fixture, encoding='utf-8')
    subprocess.run(['javac', '-encoding', 'UTF-8', '-d', name, str(path)], check=True)
    subprocess.run(['java', '-cp', name, 'ProfileAnchorCheck'], check=True)
print('Profile-only sweep removal and unchanged menu dim, avatar payload, hit target and caption source verified')
