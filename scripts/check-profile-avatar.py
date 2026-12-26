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
stubs = """
import java.lang.ref.WeakReference;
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
    static int dp(int d){return d;} static float dpf2(int d){return d;}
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
class Outline {
    int w,h; float r;
    void setRoundRect(int l,int t,int right,int bottom,float radius){w=right-l;h=bottom-t;r=radius;}
}
abstract class ViewOutlineProvider { public abstract void getOutline(View view, Outline outline); }
class View {
    int w=360,h=800,x=4,y=12; float tx,ty,sx=1,sy=1,alpha=1; boolean clip;
    ViewOutlineProvider provider;
    boolean isShown(){return true;}
    int getWidth(){return w;} int getHeight(){return h;}
    void getLocationInWindow(int[] p){p[0]=x;p[1]=y;}
    float getPivotX(){return w/2f;} float getPivotY(){return h/2f;}
    float getTranslationX(){return tx;} float getTranslationY(){return ty;}
    float getScaleX(){return sx;} float getScaleY(){return sy;} float getAlpha(){return alpha;}
    void setTranslationX(float a){tx=a;} void setTranslationY(float a){ty=a;}
    void setScaleX(float a){sx=a;} void setScaleY(float a){sy=a;} void setAlpha(float a){alpha=a;}
    ViewOutlineProvider getOutlineProvider(){return provider;}
    void setOutlineProvider(ViewOutlineProvider p){provider=p;} void invalidateOutline(){}
    boolean getClipToOutline(){return clip;} void setClipToOutline(boolean c){clip=c;}
}
class ChatMessageCell extends View {
    ViewGroup list; MessageObject message=new MessageObject(); ImageReceiver avatar=new ImageReceiver();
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
        System.out.println("Profile avatar: default, reattach, recycling, 101 frames and swipe cancellation passed");
    }
}
"""
with tempfile.TemporaryDirectory(prefix='nebula-avatar-') as tmp:
    file = Path(tmp) / 'NebulaProfileTransition.java'
    file.write_text(stubs + body + '}\n' + cases, encoding='utf-8')
    subprocess.run(['javac', '-encoding', 'UTF-8', '-d', tmp, file], check=True)
    subprocess.run(['java', '-cp', tmp, 'Check'], check=True)
