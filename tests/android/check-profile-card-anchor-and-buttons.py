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
assert 'installSections(list, provider, false);' in style
assert 'installSections(list, provider, NebulaProfileControl.enabled());' in style
assert 'new NebulaSectionGlass(list, true)' not in style
assert 'grouped ? null : new NebulaSectionGlass(list)' in style and 'new NebulaSectionGlass(scroll, false)' in style
assert 'surface.draw(canvas, bounds, top, bottom, alpha, true);' in style
assert 'actionLens' not in art and 'actionRim' not in art
assert 'buttonsGlass.setNebulaBanner(app.nebulagram.ui.NebulaProfileArt.bannerSource(actionsView));' in activity
banner = (org / 'Components/ProfileButtonsGlass.java').read_text(encoding='utf-8')
assert 'this == headerSource && nebulaBanner != null && canvas.isHardwareAccelerated()' in banner
blur = (org / 'Components/blur3/drawable/BlurredBackgroundDrawable.java').read_text(encoding='utf-8')
assert 'if (nebulaClearProfile) return false;' in blur and 'nebulaClearProfile ? dp(4)' in blur
gifts = (org / 'Stars/ProfileGiftsView.java').read_text(encoding='utf-8')
assert 'if (dialogId <= 0 || !nebulaDecorated() || avatarContainer.getWidth() <= 0) return;' in gifts
assert 'this(owner, false);' in glass
assert 'specular' not in glass and 'specularTransform' not in glass
settings = (org / 'SettingsActivity.java').read_text(encoding='utf-8')
assert 'listView.useNebulaSettingsMaterial()' in settings
assert 'installSettingsBackdrop' not in listview and 'if (!nebulaSettingsRows && sectionRadius' in listview
assert 'settingsSections(listView, getResourceProvider())' in (org / 'ThemeActivity.java').read_text(encoding='utf-8')
assert 'void settingsSections(RecyclerListView list, Theme.ResourcesProvider provider) {\n        list.setSections();' in style
assert all(text in glass for text in ('painted = hardware.draw(', 'paint.setColor(Theme.multAlpha(tint, alpha * opacity))', 'highlights.draw(canvas, path, bounds, dark, alpha, (progress - 1f) * .28f,'))
assert activity.count('itemOptions.keepSectionAnchorInPlace();') == 1
assert re.search(r'if \(app\.nebulagram\.ui\.NebulaProfileStyle\.glassMenu\(\)\) \{[^}]+keepSectionAnchorInPlace', activity)
assert 'drawScrim = true;' in options and 'return setDrawScrim(false);' in options
assert 'canvas.drawColor(Theme.multAlpha(dim, dimProgress));' in options
assert 'child.getVisibility() != View.VISIBLE || child.getAlpha() <= 0' in listview
assert actions.count('top + (round ? dpf2(2) : 0f)') == 2
assert 'hit.rect.contains(x, y)' in actions and 'info.addAction(AccessibilityNodeInfo.ACTION_CLICK);' in actions
assert 'return cell.top + diameter() + dp(lines > 1 ? 1 : wideButtons() ? 4 : 3);' in art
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
    static boolean wideButtons(){return false;}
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
                        row.measure(dp(w),n,dp(16),true,rtl);
                        float slot=row.width(), caption=dp(18*lines), height=dp(owner?106:98);
                        int room=Math.max(dp(48), (int)Math.min(slot-2*dp(1),height-caption));
                        int diameter=Math.min(room,dp(60));
                        int icon=dp(30), center=(diameter-icon)/2+icon/2;
                        float fitted=Math.min(Math.min(center,diameter-center),slot*.5f-dp(1));
                        float r=actionCircleRadius(fitted,icon);
                        if (r>fitted+.001f || r<=0 || r<fitted-3*ds-.51f) fail("circle no longer compact");
                        if (r<Math.min(fitted,icon*.5f+3*ds)-.001f) fail("lost icon clearance");
                        if (w>=320 && slot/ds<47.9f) fail("target unexpectedly narrowed");
                        if (r>27*ds+.001f) fail("oversized glass circle");
                        if (n<=4 && w >= 390 && (lines==1 || owner && lines<=2) && Math.abs(r*2-54*ds)>1.01f) fail("own and peer circles must match 54dp");
                        if (n>1 && w>=512 && Math.abs(Math.abs(row.left(1)-row.left(0))-(n<=3?96:n==4?84:75)*ds)>.001f) fail("iOS circle pitch");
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
