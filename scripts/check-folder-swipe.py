"""Check frame-rate-independent folder settling and continuity after a drag."""
from pathlib import Path
import subprocess
import sys

root = Path(__file__).resolve().parent.parent
ui = root / 'platform/android/overlay/TMessagesProj/src/main/java/app/nebulagram/ui'
native = Path(sys.argv[1]) / 'TMessagesProj/src/main/java/org/telegram/ui/Components'
work = root / 'build/folder-swipe-check'
work.mkdir(parents=True, exist_ok=True)
source = r'''
import app.nebulagram.ui.NebulaFolderMotion;
public class CheckFolderSwipe {
 static void check(boolean ok,String why) { if(!ok) throw new AssertionError(why); }
 static void near(float a,float b) { check(Math.abs(a-b)<.001f,"continuity: "+a+" != "+b); }
 public static void main(String[] args) {
  for(int hz:new int[]{60,90,120}) {
   float p=0; long previous=0;
   for(int frame=1;frame<=hz;frame++) {
    long now=Math.round(frame*1000.0/hz);
    p=NebulaFolderMotion.advance(p,now-previous); previous=now;
    near(p,Math.min(1,now/320f));
   }
   near(p,1);
  }
  near(NebulaFolderMotion.advance(.25f,0),.25f);
  near(NebulaFolderMotion.advance(.25f,-20),.25f);
  near(NebulaFolderMotion.advance(.25f,1000),1);
  for(float origin:new float[]{-50,0,120,900}) for(float target:new float[]{0,90,400}) {
   near(NebulaFolderMotion.release(origin,target,0),origin);
   near(NebulaFolderMotion.release(origin,target,1),target);
   float last=origin;
   for(int i=1;i<=100;i++) {
    float next=NebulaFolderMotion.release(origin,target,i/100f);
    check(target>=origin ? next>=last : next<=last,"release reversed"); last=next;
   }
  }
  System.out.println("Folder timing at 60/90/120 Hz, delayed frames and 12 continuous releases passed");
 }
}
'''
target = work / 'CheckFolderSwipe.java'
target.write_text(source, encoding='utf-8')
subprocess.run(['javac','-d',str(work),str(target),str(ui/'NebulaFolderMotion.java')],check=True)
subprocess.run(['java','-cp',str(work),'CheckFolderSwipe'],check=True)
folders = (native/'FilterTabsView.java').read_text(encoding='utf-8')
assert 'lastAnimationTime = newTime;' in folders
assert 'postOnAnimation(animationRunnable)' in folders
assert 'postOnAnimation(this)' in folders
assert 'runOnUIThread(animationRunnable)' not in folders
assert 'nebulaReleaseCenter - nebulaReleaseWidth / 2f' in folders
assert 'x + nebulaDragOffsetX' in folders
assert 'nebulaLens.pulse()' not in folders
lens = (ui/'NebulaTabLens.java').read_text(encoding='utf-8')
assert 'dragSpeed' not in lens, 'per-draw speed estimate changes shape at unrelated redraws'
scrim = (native/'ScrimOptions.java').read_text(encoding='utf-8')
assert scrim.count('if (!app.nebulagram.ui.NebulaMenuStyle.enabled()) {') >= 2
print('Vsync scheduling, drag handoff, stable lens and untinted menu-source wiring passed')

# Execute the geometry before TabView.onDraw has ever run. The old selector read its
# cached text width here, so an unrelated redraw changed a 387px pill to ~240px.
geometry = folders[folders.index('        float indicatorX =', folders.index('private void drawSelector(')):]
geometry = geometry[:geometry.index('        if (indicatorWidth !=')]
assert 'positionToX.put(a, xOffset);' in folders
assert 'selectorDrawable.setBounds(Math.round(indicatorX), y, Math.round(indicatorX + indicatorWidth)' in folders
assert 'counterResultWidth = countWidth + dp(TAB_COUNTER_GAP)' in folders
assert folders.count(' + titleWidth + dp(TAB_COUNTER_GAP)') == 2
test = '''
class SlotCheck {
    static class TabView {
        int left=30,width=387;
        boolean animateTabWidth;
        float changeProgress, animateFromWidth;
        int getLeft(){return left;}
        float getX(){return left;}
        int getMeasuredWidth(){return width;}
    }
    static class RecyclerListView {
        static int NO_POSITION=-1;
        static class ViewHolder { TabView itemView=new TabView(); }
        ViewHolder first=new ViewHolder();
        ViewHolder findViewHolderForAdapterPosition(int index){return first;}
        int findFirstVisibleItemPosition(){return 0;}
    }
    RecyclerListView listView=new RecyclerListView(), layoutManager=listView;
    java.util.Map<Integer,Integer> positionToX=java.util.Map.of(0,30,1,417);
    java.util.Map<Integer,Integer> positionToWidth=java.util.Map.of(0,186,1,94);
    final int TAB_PADDING_WIDTH=24;
    int currentPosition,previousPosition,additionalTabWidth=147,manualScrollingToPosition=-1;
    boolean animatingIndicator,nebulaReleaseFromDrag;
    float animatingIndicatorProgress,nebulaReleaseCenter,nebulaReleaseWidth,x,w;
    int dp(float v){return Math.round(v*2.25f);}
    float lerp(float a,float b,float t){return a+(b-a)*t;}
    void select(){
''' + geometry + '''
        x=indicatorX; w=indicatorWidth;
    }
    void check(float left,float width) {
        select();
        assert Math.abs(x-left)<.01f && Math.abs(w-width)<.01f : x+" / "+w;
    }
    public static void main(String[] args){
        SlotCheck bar=new SlotCheck();
        TabView first=bar.listView.first.itemView;
        bar.check(30,387);
        first.animateTabWidth=true;
        bar.check(30,387);
        first.animateFromWidth=367; first.changeProgress=.5f;
        bar.check(30,377);
        first.animateTabWidth=false;
        bar.manualScrollingToPosition=1;
        bar.check(30,387);
        bar.animatingIndicatorProgress=.5f;
        bar.check(223.5f,341);
        first.left=-60;
        bar.animatingIndicatorProgress=1f;
        bar.check(327,295);
        bar.manualScrollingToPosition=-1;
        bar.animatingIndicator=bar.nebulaReleaseFromDrag=true;
        bar.currentPosition=1;
        bar.nebulaReleaseCenter=250;bar.nebulaReleaseWidth=380;
        bar.animatingIndicatorProgress=0;
        bar.check(60,380);
        bar.animatingIndicatorProgress=1;
        bar.check(327,295);
        bar.animatingIndicator=false;
        first.left=327;first.width=295;
        bar.check(327,295);
    }
}
'''
target = work / 'SlotCheck.java'
target.write_text(test,encoding='utf-8')
subprocess.run(['javac','-cp',str(work),'-d',str(work),str(target)],check=True)
subprocess.run(['java','-ea','-cp',str(work),'SlotCheck'],check=True)
print('Measured folder bounds passed for first paint, count resize, scroll, swipe and drag release')
