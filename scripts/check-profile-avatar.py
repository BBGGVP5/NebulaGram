"""Exercise the production profile morph with detachable, recycled chat cells."""
from pathlib import Path
import subprocess
import sys
import tempfile

root = Path(__file__).resolve().parents[1]
ui = root / 'platform/android/overlay/TMessagesProj/src/main/java/app/nebulagram/ui'
tree = Path(sys.argv[1]) / 'TMessagesProj/src/main/java/org/telegram/ui'
source = (ui / 'NebulaProfileTransition.java').read_text(encoding='utf-8')
assert 'NebulaProfileTransition.from(origin)' in (tree / 'ChatActivity.java').read_text(encoding='utf-8')
assert 'nebulaOrigin.run(fragmentView, isOpen, callback)' in (tree / 'ProfileActivity.java').read_text(encoding='utf-8')
layout = (tree / 'ActionBar/ActionBarLayout.java').read_text(encoding='utf-8')
assert 'beginNebulaAvatarSlide()' in layout and 'nebulaProfileSlide.apply(' in layout
assert 'onSlideAnimationEnd(final boolean backAnimation) {\n        resetNebulaProfileSlide();' in layout

# Substitute only platform dependencies. Keep lookup, coordinates, clipping and cleanup intact.
body = source[source.index('public final class NebulaProfileTransition'):source.index('    public AnimatorSet run(')]
body = body.replace("android.graphics.Rect", "BarRect").replace("org.telegram.ui.ActionBar.ActionBar", "ActionBar")
stubs = """
import java.lang.ref.WeakReference;
class BarRect {
    int w,h;
    boolean isEmpty(){return w==0 || h==0;}
    int width(){return w;} int height(){return h;}
    float exactCenterX(){return 180;} float exactCenterY(){return 62;}
}
class ActionBar extends View {
    boolean visible=true;
    boolean getCenterGlassRect(BarRect rect){rect.w=148;rect.h=44;return visible;}
}
class Build { static class VERSION { static int SDK_INT=33; } }
class ValueAnimator { static boolean areAnimatorsEnabled(){return true;} }
class NebulaMessagePreferences {
    static Boolean optIn;
    static boolean enabled(String key,boolean fallback){return optIn == null ? fallback : optIn;}
}
class MessagesController {
    static boolean animations=true;
    static MessagesController getGlobalMainSettings(){return new MessagesController();}
    boolean getBoolean(String k,boolean fallback){return animations;}
}
class AndroidUtilities {
    static int dp(int d){return d;} static float dpf2(float d){return d;}
    static AndroidUtilities displaySize=new AndroidUtilities();
    int x=360,y=800;
}
class MessageObject {
    int id=3; boolean deleted;
    long getDialogId(){return 22;} int getId(){return id;}
}
class ImageReceiver {
    boolean visible=true;
    boolean getVisible(){return visible;}
    float getImageWidth(){return 42;} float getImageHeight(){return 42;}
    float getImageX(){return 6;} float getImageY(){return 590;}
}
class Rect {
    float exactCenterX(){return 90;} float exactCenterY(){return 22;}
    int width(){return 80;} int height(){return 20;}
}
class Outline {
    int w,h; float r;
    void setRoundRect(int l,int t,int right,int bottom,float radius){w=right-l;h=bottom-t;r=radius;}
}
abstract class ViewOutlineProvider { public abstract void getOutline(View view, Outline outline); }
class View {
    int w=360,h=800,x=4,y=12; float tx,ty,sx=1,sy=1,alpha=1; boolean clip;
    ViewOutlineProvider provider;
    float getX(){return x;} float getY(){return y;}
    boolean isAttachedToWindow(){return true;}
    boolean isShown(){return true;}
    int getWidth(){return w;} int getHeight(){return h;}
    void getLocationInWindow(int[] p){p[0]=x;p[1]=y;}
    float getPivotX(){return w/2f;} float getPivotY(){return h/2f;}
    float getTranslationX(){return tx;} float getTranslationY(){return ty;}
    float getScaleX(){return sx;} float getScaleY(){return sy;} float getAlpha(){return alpha;}
    void setTranslationX(float a){tx=a;} void setTranslationY(float a){ty=a;}
    void setScaleX(float a){sx=a;} void setScaleY(float a){sy=a;} void setAlpha(float a){alpha=a;}
    ViewOutlineProvider getOutlineProvider(){return provider;}
    void setOutlineProvider(ViewOutlineProvider p){provider=p;} void invalidateOutline(){} void invalidate(){}
    boolean getClipToOutline(){return clip;} void setClipToOutline(boolean c){clip=c;}
}
class Canvas {
    int draws;
    void drawRenderNode(RenderNode n){if(!n.recorded)throw new AssertionError();draws++;}
}
class SharedConfig {static int PERFORMANCE_CLASS_LOW=0;static int getDevicePerformanceClass(){return 2;}}
class RenderNode {
    boolean recorded;
    RenderNode(String label){}
    void setClipToOutline(boolean b){} void setPosition(int x,int y,int w,int h){}
    void setUseCompositingLayer(boolean b,Object p){}
    void setOutline(Outline o){} void setScaleX(float v){} void setScaleY(float v){}
    void setTranslationX(float v){} void setTranslationY(float v){} void setAlpha(float v){}
    boolean hasDisplayList(){return recorded;}
    void discardDisplayList(){recorded=false;}
    Canvas beginRecording(int w,int h){return new Canvas();}
    void endRecording(){recorded=true;}
}
class SimpleTextView extends View {
    SimpleTextView getLayout(){return this;}
    int getLineCount(){return 1;} float getLineLeft(int i){return 3;}
    int getTextStartX(){return x+7;} int getTextWidth(){return 80;} int getTextHeight(){return 16;}
}
class ChatMessageCell extends View {
    ViewGroup list; MessageObject message=new MessageObject(); ImageReceiver avatar=new ImageReceiver();
    boolean namePressed,hasName=true;
    boolean nebulaSenderNamePressed(){return namePressed;}
    boolean copyNebulaSenderNameBounds(Rect out){return hasName;}
    ChatMessageCell(ViewGroup list){this.list=list;y=540;}
    Object getParent(){return list;} MessageObject getMessageObject(){return message;}
    ImageReceiver getAvatarImage(){return avatar;}
    float getSlidingOffsetX(){return 2;} float getCheckBoxTranslation(){return 1;}
}
class ViewGroup extends View {
    boolean attached=true; ChatMessageCell row=new ChatMessageCell(this);
    int getChildCount(){return 1;} View getChildAt(int i){return row;}
    boolean isAttachedToWindow(){return attached;}
}
"""
cases = """
class Check {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args) {
        ViewGroup list=new ViewGroup();list.y=90;
        View page=new View();
        ActionBar bar=new ActionBar();
        NebulaProfileTransition fromBar=NebulaProfileTransition.fromPill(bar);
        NebulaProfileTransition.Motion expand=fromBar.begin(page);
        expand.apply(0);
        Outline chip=new Outline();page.provider.getOutline(page,chip);
        check(Math.abs(page.sx*chip.w-148)<1 && Math.abs(page.sy*chip.h-44)<1);
        check(Math.abs(page.tx+page.w/2f-180)<1 && Math.abs(page.ty+page.h/2f-62)<1);
        expand.apply(.6f);check(page.sx==page.sy && page.sx>0 && page.sx<=1);
        expand.apply(1);expand.restore();
        bar.visible=false;check(fromBar.begin(page)==null);
        check(NebulaProfileTransition.from(list.row)==null);
        NebulaMessagePreferences.optIn=true;
        MessagesController.animations=false;
        check(NebulaProfileTransition.from(list.row)==null);
        MessagesController.animations=true;
        NebulaProfileTransition origin=NebulaProfileTransition.from(list.row);
        list.attached=false;check(origin.begin(page)==null);
        list.attached=true;list.row=new ChatMessageCell(list);
        list.row.message.id=5;check(origin.begin(page)==null);
        list.row.message.id=3;list.row.message.deleted=true;check(origin.begin(page)==null);
        list.row.message.deleted=false;list.row.avatar.visible=false;check(origin.begin(page)==null);
        list.row.avatar.visible=true;
        NebulaProfileTransition.Motion m=origin.begin(page);
        for(int i=0;i<=100;i++){
            float f=i/100f;m.apply(f);
            check(page.sx==page.sy && page.sx>0 && page.sx<=1);
            Outline o=new Outline();page.provider.getOutline(page,o);
            check(o.w>0 && o.h>0 && o.r>=0);
            if(i==0){
                check(page.tx+page.w/2f==30 && page.ty+page.h/2f==689);
                check(Math.abs(page.sx*o.w-42)<.01 && Math.abs(page.sy*o.h-42)<.01);
            }
        }
        m.apply(.45f);m.restore();
        check(page.provider==null && !page.clip && page.sx==1 && page.sy==1 && page.alpha==1 && page.tx==0 && page.ty==0);
        origin.release();check(origin.begin(page)==null);
        list.row.avatar=null;
        check(NebulaProfileTransition.from(list.row)==null);
        list.row.namePressed=true;
        origin=NebulaProfileTransition.from(list.row);
        list.row.namePressed=false;
        m=origin.begin(page);m.apply(0);
        Outline pill=new Outline();page.provider.getOutline(page,pill);
        check(page.tx+page.w/2f==94 && page.ty+page.h/2f==640);
        check(Math.abs(page.sx*pill.w-80)<1 && Math.abs(page.sy*pill.h-20)<1);
        m.restore();
        list.row=new ChatMessageCell(list);list.row.y=200;
        m=origin.begin(page);m.apply(0);check(page.ty+page.h/2f==300);m.restore();
        list.row.hasName=false;check(origin.begin(page)==null);
        SimpleTextView title=new SimpleTextView();title.x=25;title.y=60;title.w=150;title.h=22;
        origin=NebulaProfileTransition.fromHeader(title);
        m=origin.begin(page);m.apply(0);
        check(page.tx+page.w/2f==71 && page.ty+page.h/2f==59);m.restore();
        title.x=85;
        m=origin.begin(page);m.apply(0);check(page.tx+page.w/2f==131);m.restore();
        origin.release();check(origin.begin(page)==null);
        NebulaNameFrame frame = new NebulaNameFrame();
        int[] captures = {0}; Canvas canvas = new Canvas();
        for(int i=0;i<240;i++){
            frame.transform(360,800,0,240-i,16, .3f+.7f*i/240f,0,0,1f);
            check(frame.draw(canvas,360,800,c->{captures[0]++;check(!frame.draw(canvas,360,800,b->{}));}));
        }
        check(canvas.draws==240 && captures[0]==1);
        check(!frame.draw(canvas,800,360,c->{}));
        frame.transform(800,360,0,0,0,1f,0,0,1f);
        check(frame.draw(canvas,800,360,c->captures[0]++) && captures[0]==2);
        frame.release();
        check(frame.draw(canvas,800,360,c->captures[0]++) && captures[0]==3);
        System.out.println("Sender name and avatar: default, reattach, recycling, cancellation and 240 cached frames passed");
    }
}
"""
frame = (ui/'NebulaNameFrame.java').read_text(encoding='utf-8')
stubs += frame[frame.index("final class NebulaNameFrame"):].replace("org.telegram.messenger.SharedConfig", "SharedConfig").replace("Consumer<Canvas>", "java.util.function.Consumer<Canvas>")
assert "if (fromName && Build.VERSION.SDK_INT >= 29 && page.isHardwareAccelerated())" in source
profile = (tree / 'ProfileActivity.java').read_text(encoding='utf-8')
assert profile.index("NebulaChatLocks.draw(canvas, this)") < profile.index("nebulaOrigin.drawNameFrame(")
with tempfile.TemporaryDirectory(prefix='nebula-avatar-') as tmp:
    file = Path(tmp) / 'NebulaProfileTransition.java'
    file.write_text(stubs + body + '}\n' + cases, encoding='utf-8')
    subprocess.run(['javac', '-encoding', 'UTF-8', '-d', tmp, file], check=True)
    subprocess.run(['java', '-cp', tmp, 'Check'], check=True)

# A one-pixel pull must not switch to a different gap below the title.
# Compile the production positions for ordinary scroll, pull and release.
geometry = profile[profile.index('    private void refreshNameAndOnlineYBasedOnExpand('):
                   profile.index('    public RecyclerListView getListView()', profile.index('    private void refreshNameAndOnlineYBasedOnExpand('))]
style = (ui / 'NebulaProfileStyle.java').read_text(encoding='utf-8')
spacing = style[style.index('    public static int titleSpacing('):]
spacing = spacing[:spacing.index('\n    }') + 6]
assert 'positionProfileLabels(diff, avatarScale, openAnimationInProgress ? avatarAnimationProgress : diff);' in profile
assert 'refreshNameAndOnlineYBasedOnExpand(diff, newTop);' in profile
test = """
package app.nebulagram.ui;
class AndroidUtilities {
    static float density;
    static int statusBarHeight;
    static int dp(float d) { return (int)Math.ceil(density*d); }
    static float dpf2(float d) { return density*d; }
    static float lerp(float a,float b,float f) { return a + (b-a)*f; }
}
class NebulaAppearance {
    static boolean enabled;
    static boolean profileStyle() { return enabled; }
}
class NebulaProfileStyle {
""" + spacing + """
}
class ActionBar extends AndroidUtilities {
    boolean getOccupyStatusBar() { return true; }
    static int getCurrentActionBarHeight() { return dp(56); }
    float getTranslationY() { return .25f; }
}
class ProfileGeometry extends AndroidUtilities {
    final ActionBar actionBar = new ActionBar();
    final ProfileGeometry avatarGooey = this, listView = this;
    float extraHeight, nameY, onlineY;
    boolean isInLandscapeMode;
    int getHeaderOnlyExtraHeight() { return dp(160); }
    int getHeaderExtraHeight() { return getHeaderOnlyExtraHeight()+dp(88); }
    int getMeasuredWidth() { return dp(isInLandscapeMode ? 800 : 400); }
    float getHiddenAvatarSizeDp() { return 24f; }
""" + geometry + """
    void check() {
        int top = ActionBar.getCurrentActionBarHeight()+statusBarHeight;
        for (int step=0; step<=64; ++step) {
            float diff = step/64f;
            extraHeight = dp(88)+diff*getHeaderOnlyExtraHeight();
            positionProfileLabels(diff, lerp(getHiddenAvatarSizeDp(),96,diff)/100f, diff);
            float title = nameY, subtitle = onlineY;
            refreshNameAndOnlineYBasedOnExpand(diff, top);
            if (Math.abs(title-nameY)>.001f || Math.abs(subtitle-onlineY)>.001f)
                throw new AssertionError("Inconsistent header at "+diff);
        }
        float gap = onlineY-nameY, rest = onlineY;
        float expected = dp(24)-dp(1.3f)-dp(7)+(float)Math.floor(11*density)
                +(NebulaAppearance.enabled && !isInLandscapeMode ? dp(8) : 0);
        if (Math.abs(gap-expected)>.001f) throw new AssertionError("Wrong title spacing");
        for (int pull : new int[]{1,2,10,30,10,2,1,0,1,0}) {
            extraHeight = getHeaderExtraHeight()+pull;
            refreshNameAndOnlineYBasedOnExpand(1f, top);
            if (Math.abs(onlineY-nameY-gap)>.001f || onlineY < rest-.001f ||
                (pull<=1 && Math.abs(onlineY-rest)>1.01f*pull+.001f))
                throw new AssertionError("Subtitle jumps at "+pull+"px, density="+density);
        }
    }
    public static void main(String[] args) {
        ProfileGeometry header = new ProfileGeometry();
        for (float d : new float[]{1,1.25f,1.5f,2,2.625f,2.75f,3,3.5f,4}) {
            density=d;
            statusBarHeight=dp(30);
            for (int flags=0; flags<4; flags++) {
                NebulaAppearance.enabled=(flags&1)!=0;
                header.isInLandscapeMode=(flags&2)!=0;
                header.check();
            }
        }
        System.out.println("Profile title and member count: scroll, pull and return passed at 9 densities, both styles and orientations");
    }
}
"""
with tempfile.TemporaryDirectory(prefix='nebula-profile-text-') as tmp:
    file = Path(tmp) / 'ProfileGeometry.java'
    file.write_text(test, encoding='utf-8')
    subprocess.run(['javac', '-encoding', 'UTF-8', '-d', tmp, file], check=True)
    subprocess.run(['java', '-cp', tmp, 'app.nebulagram.ui.ProfileGeometry'], check=True)
