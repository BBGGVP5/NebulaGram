"""Run the native home collapse publisher, reversals and fading Edit glass."""
from pathlib import Path
import subprocess
import sys
import tempfile

root=Path(__file__).resolve().parents[1]
tree=Path(sys.argv[1])
ui=root/'platform/android/overlay/TMessagesProj/src/main/java/app/nebulagram/ui'
stories=(tree/'TMessagesProj/src/main/java/org/telegram/ui/Stories/DialogStoriesCell.java').read_text(encoding='utf-8')
bar=(tree/'TMessagesProj/src/main/java/org/telegram/ui/ActionBar/ActionBar.java').read_text(encoding='utf-8')
glass=(tree/'TMessagesProj/src/main/java/org/telegram/ui/Components/blur3/drawable/GlassRim.java').read_text(encoding='utf-8')
assert 'topWidth > 0.05f' in glass and 'bottomWidth > 0.05f' in glass, 'zero-width outline would draw a hairline'

def method(source,signature):
    start=source.index(signature);end=source.index('{',start)+1;depth=1
    while depth:
        depth+=(source[end]=='{')-(source[end]=='}');end+=1
    return source[start:end]

native='\n'.join(method(stories,s) for s in [
    'private boolean updateNebulaHomeCollapse(', 'private void publishNebulaHomeHeader()', 'private void checkCollapsedProgress()'
])
start=bar.index('        if (nebulaHomeTabsGlass && glassDrawableHomeLeading != null')
leading=bar[start:bar.index('        final boolean nebulaPlainHeaderButtons',start)]
# Telegram 13.2: outlines are GlassRim's; zero widths draw nothing (GlassRim.hasStroke).
layer_line=next(line.strip() for line in method(stories,'protected void dispatchDraw(Canvas canvas)').splitlines()
                if 'final boolean needSaveLayer =' in line)
java='''import java.util.*;import app.nebulagram.ui.NebulaHomeTitleGeometry;
import app.nebulagram.ui.NebulaAvatarBackdrop;
import org.telegram.ui.Components.BackupImageView;
import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;
class HomeMotionCheck {
 static final int VISIBLE=0,EXPANDED_STATE=0,TRANSITION_STATE=1,COLLAPSED_STATE=2;
 static class MathUtils {static float clamp(float p,float min,float max){return Math.max(min,Math.min(max,p));}}
 static class AndroidUtilities {static float lerp(float a,float b,float p){return a+(b-a)*p;}}
 static class ActionBar {boolean home=true;int count,updates;float progress;
  boolean isNebulaHomeLayout(){return home;}void setNebulaHomeStories(int c,float p){count=c;progress=p;updates++;}}
 static class AnimatorSet {int cancels,removes;void removeAllListeners(){removes++;}void cancel(){cancels++;}}
 static class Stories {
  ActionBar actionBar=new ActionBar();ArrayList<Integer> miniItems=new ArrayList<>(Arrays.asList(1,2,3));
  AnimatorSet storiesAnimatorSet;float collapsedProgress1=-1,collapsedProgress2,collapsedProgress,K=.3f;
  boolean collapsed;float alpha=1;int visibility=VISIBLE,state,drawInvalidations,titleUpdates;
  float getAlpha(){return alpha;}
  int getVisibility(){return visibility;}void checkUi_titleVisibility(){titleUpdates++;}
  void updateCurrentState(int s){state=s;}void invalidate(){drawInvalidations++;}
''' + native + '''
 }
 static class View {float alpha=1;int visibility=VISIBLE;int getVisibility(){return visibility;}int getLeft(){return 8;}
  int getTop(){return 30;}int getRight(){return 76;}int getBottom(){return 74;}float getAlpha(){return alpha;}}
 static class Material {float top=1,bottom=1;int alpha,draws;void setStrokeWidth(float t,float b){top=t;bottom=b;}
  void setBounds(int l,int t,int r,int b){}void setAlpha(int a){alpha=a;}void draw(Object c){draws++;}}
 static class AvatarContainer {
  final BackupImageView image=new BackupImageView();
  boolean hasVisibleAvatar(){return true;}
  BackupImageView getAvatarImageView(){return image;}
 }
 static class Bar {float actionModeFactor;boolean nebulaSolidBar,nebulaHomeTabsGlass=true,nebulaHomeLayout=true;Material glassDrawableHomeLeading=new Material();
  boolean nebulaFloatingChatHeader,nebulaChatMenuHidden;
  AvatarContainer nebulaChatAvatarContainer=new AvatarContainer();
  BlurredBackgroundDrawable glassDrawableMenu=new BlurredBackgroundDrawable();
  NebulaAvatarBackdrop nebulaAvatarBackdrop;
  int dp(int value){return value;}
  final int s=dp(46);
  View nebulaHomeLeadingView=new View();Object canvas=new Object();void draw(){
''' + leading + '''
 }}
 static class Canvas {int strokes,operations;void save(){operations++;}void restore(){operations++;}
  boolean clipRect(float l,float t,float r,float b){operations++;return true;}
  void drawRoundRect(float l,float t,float r,float b,float rx,float ry,Paint p){strokes++;}
  void drawPath(Object path,Paint paint){strokes++;}}
 static class Paint {void setColor(int c){}}
 static class Color {static int alpha(int c){return c>>>24;}}
 static class Theme {static int multAlpha(int color,float alpha){return color;}}
 static class Props {float strokeWidthTop=1,strokeWidthBottom=1;int builds;
  Object strokePathTop=new Object(),strokePathBottom=new Object();void build(){builds++;}}
 static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
 static boolean nativeLayer(boolean nebulaHome,float progress,float clipRightPadding){
''' + layer_line + '''
  return needSaveLayer;
 }
 public static void main(String[] args){int cases=0;
  for(float density:new float[]{1,1.5f,2.625f,3.5f})for(int count=0;count<=3;count++) {
   Stories s=new Stories();s.miniItems.clear();for(int i=0;i<count;i++)s.miniItems.add(i);
   AnimatorSet old=s.storiesAnimatorSet=new AnimatorSet();
   float[] path={0,.01f,.3f,.31f,.8f,.8f,.4f,.4f,.9f,1,.99f,.5f,0,1,0};
   for(float p:path){int before=s.actionBar.updates;
    check(s.updateNebulaHomeCollapse(p),"Home did not take the synchronous path");
    check(s.collapsedProgress==p && s.actionBar.progress==NebulaHomeTitleGeometry.gather(p) && s.collapsedProgress2==p,"Title and avatar progress differ");
    check(s.actionBar.updates>before,"Title was not published before paint / on paused frames");
    check(s.actionBar.count==count,"Story identity count lost");
    check(s.state==(p==0?EXPANDED_STATE:p==1?COLLAPSED_STATE:TRANSITION_STATE),"Wrong renderer at reversal");
    int w=(int)Math.ceil(448*density),l=(int)Math.ceil(84*density),r=(int)Math.ceil(97*density),title=(int)Math.ceil(96*density);
    int prefix=NebulaHomeTitleGeometry.storyPrefix(count,(int)Math.ceil(34*density),(int)Math.ceil(16*density),(int)Math.ceil(8*density));
    float x=NebulaHomeTitleGeometry.groupLeftFloat(w,l,r,title,prefix,p);
    check(x>=l && x+title+prefix*p<=w-r+.001f,"Fractional shared slot escapes controls");cases++;
   }
   check(old.cancels==1 && old.removes==1 && s.storiesAnimatorSet==null,"Old spring survived reversal");
   s.visibility=8;s.updateNebulaHomeCollapse(.5f);check(s.actionBar.count==0,"Hidden row leaves a phantom stack");
   s.visibility=VISIBLE;s.alpha=0;s.updateNebulaHomeCollapse(.5f);check(s.actionBar.count==0,"Transparent row leaves a phantom stack");
   s.actionBar.home=false;float before=s.collapsedProgress;check(!s.updateNebulaHomeCollapse(.7f) && s.collapsedProgress==before,"Classic renderer changed");
   s.collapsedProgress1=.6f;s.collapsedProgress2=.8f;s.checkCollapsedProgress();
   check(Math.abs(s.collapsedProgress-.48f)<.001f,"Classic native interpolation changed");
  }
  float a=NebulaHomeTitleGeometry.groupLeftFloat(448,84,97,96,74,.5000f);
  float b=NebulaHomeTitleGeometry.groupLeftFloat(448,84,97,96,74,.5001f);
  check(a!=b && Math.abs(a-b)<.01f,"Fractional movement snaps to integer pixels");
  Bar edit=new Bar();for(int frame=0;frame<=100;frame++){
   edit.glassDrawableHomeLeading.top=edit.glassDrawableHomeLeading.bottom=1;edit.nebulaHomeLeadingView.alpha=frame/100f;
   edit.draw();check(edit.glassDrawableHomeLeading.draws==frame+1 && edit.glassDrawableHomeLeading.alpha==Math.round(255*edit.nebulaHomeLeadingView.alpha),"Edit glass does not follow button opacity");
   check(edit.glassDrawableHomeLeading.top==0 && edit.glassDrawableHomeLeading.bottom==0,"Edit outline retained");
  }
  for(int frame=0;frame<=100;frame++){
   edit.actionModeFactor=frame/100f;edit.draw();
   check(edit.glassDrawableHomeLeading.alpha==Math.round(255*(1f-edit.actionModeFactor)),"Edit glass remains during action mode");
  }
  edit.nebulaHomeLeadingView.visibility=8;int before=edit.glassDrawableHomeLeading.draws;edit.draw();check(before==edit.glassDrawableHomeLeading.draws,"Hidden Edit still draws");
  check(edit.glassDrawableMenu.changes==0 && edit.nebulaAvatarBackdrop==null,"Home draws a chat-only backdrop");
  Bar returning=new Bar();
  returning.nebulaHomeTabsGlass=returning.nebulaHomeLayout=false;
  returning.nebulaFloatingChatHeader=returning.nebulaChatMenuHidden=true;
  returning.draw();returning.draw();
  check(returning.glassDrawableMenu.changes==1 && returning.glassDrawableMenu.radius==14,"Avatar glass not applied or rebuilt on every frame");
  returning.nebulaHomeTabsGlass=returning.nebulaHomeLayout=true;
  returning.nebulaFloatingChatHeader=returning.nebulaChatMenuHidden=false;
  returning.draw();returning.draw();
  check(returning.glassDrawableMenu.changes==2 && returning.glassDrawableMenu.radius==23 && returning.nebulaAvatarBackdrop==null,"Returning home retained the avatar shape");
  check(returning.glassDrawableHomeLeading.draws==2,"Returning home did not restore the Edit backdrop");
  int poses=0;
  for(float density:new float[]{1,1.5f,2,2.625f,3.5f})for(int screen:new int[]{320,360,393,448,600,900})
  for(int actions=2;actions<=5;actions++)for(int count=0;count<=3;count++)for(int text:new int[]{60,96,160,260}) {
   int w=(int)Math.ceil(screen*density),left=(int)Math.ceil(84*density),right=(int)Math.ceil((actions*44+9)*density);
   int available=Math.max(0,w-left-right),title=Math.min((int)Math.ceil(text*density),available);
   int footprint=(int)Math.ceil(34*density),step=(int)Math.ceil(16*density),gap=(int)Math.ceil(8*density);
   int visible=NebulaHomeTitleGeometry.visibleStories(count,available,title,footprint,step,gap);
   int prefix=NebulaHomeTitleGeometry.storyPrefix(visible,footprint,step,gap);
   for(int frame=0;frame<=120;frame++)for(float extra:new float[]{0,(float)Math.ceil(8*density)+(float)Math.ceil(16*density)})for(int barHeight:new int[]{48,56}) {
    float p=frame/120f,q=NebulaHomeTitleGeometry.gather(p);
    check(q>=0 && q<=1,"Invalid scroll fraction");
    float cellWidth=(float)Math.ceil(70*density),size=(float)Math.ceil(48*density)+extra;
    float finalSize=size+((float)Math.ceil(26.33f*density)-size)*q;
    float radius=finalSize/2+(float)Math.ceil(4*density),bottom=100*density,barCenter=bottom-barHeight/2f*density;
    // A fully selected overscroll adds 8+16 dp to the avatar and moves its row
    // down by storiesOverscroll/2 (90 dp / 2), not just by the added radius.
    float expanded=bottom+(float)Math.ceil(5*density)+(float)Math.ceil(48*density)/2-(float)Math.ceil(8*density)+extra/2;
    if(extra>0)expanded+=(float)Math.ceil(90*density)/2;
    // Every ring rides with its row (the cell scrolls 81 dp) but never above the bar centre:
    // one shared y for the whole stack, so it can never fan out into a triangle.
    float row=expanded-81*density*p;
    float y=NebulaHomeTitleGeometry.avatarCenterY(row,barCenter,p,density);
    check(Float.isFinite(y),"Invalid vertical pose");
    check(y>=barCenter-.001f,"Ring rises above the toolbar centre");
    check(y<=Math.max(row,barCenter)+1.5f*density+.001f,"Ring drops below its row and hangs over the chats");
    float slot=NebulaHomeTitleGeometry.groupLeftFloat(w,left,right,title,prefix,q),titleLeft=slot+prefix*q;
    for(int i=0;i<visible;i++) {
     float startLeft=(i+1)*cellWidth,target=slot+(float)Math.ceil(4*density)+i*step;
     float avatarCx=(cellWidth-finalSize)/2*(1-q)+finalSize/2;
     float x=startLeft+(target-startLeft)*q+avatarCx;
     float ry=y;
     // Edit occupies x=8..76 dp, height=44 dp. The title slot starts at 84 dp.
     if(ry-radius<barCenter+22*density)check(x-radius>=76*density-.001f,"Ring overlaps Edit");
     if(ry-radius<barCenter+14*density)check(x+radius<=titleLeft-3*density+.001f,"Ring intersects title; would need rectangular clipping");
     poses++;
    }
    if(frame==120)check(Math.abs(y-barCenter)<.001f,"Mini-list handoff jumps vertically");
   }
  }
  float previousY=Float.MAX_VALUE;
  for(int frame=0;frame<=120;frame++){
   float p=frame/120f,row=121-81*p;
   float y=NebulaHomeTitleGeometry.avatarCenterY(row,72,p,1);
   check(y<=previousY+.0001f,"Opening reverses vertical direction");
   if(row>72+6 && frame>0)check(y<previousY,"Vertical path stops while its row still moves");
   previousY=y;
  }
  check(NebulaHomeTitleGeometry.avatarCenterY(121,72,0,1)==121,"Expanded ring leaves its row");
  check(NebulaHomeTitleGeometry.avatarCenterY(140,72,1,1)==72,"Collapsed stack leaves the bar (tabs push the row down)");
  check(NebulaHomeTitleGeometry.lift(-1)==0 && NebulaHomeTitleGeometry.lift(2)==1,"Overscroll escapes endpoints");
  int escapedFrames=0;
  for(int frame=0;frame<=120;frame++)for(float d:new float[]{1,1.5f,2.625f,3.5f})for(int barHeight:new int[]{48,56}){
   float p=frame/120f,q=NebulaHomeTitleGeometry.gather(p);
   float radius=(48+(26.33f-48)*q)/2*d+4*d;
   float globalCenter=NebulaHomeTitleGeometry.avatarCenterY(121*d-81*d*p,(100-barHeight/2f)*d,p,d);
   float movingViewY=100*d-81*d*p-8*d;
   float localBottom=globalCenter-movingViewY+radius;
   if(localBottom>81*d){escapedFrames++;check(!nativeLayer(true,p,80*d*p-6*d),"Legacy layer slices a reversed home ring");}
   check(nativeLayer(false,p,80*d*p-6*d)==(p!=0 && 80*d*p-6*d>0),"Classic right-menu fade changed");
  }
  check(escapedFrames>0,"Fixture never reproduces rings outside the moving 81 dp layer");
  System.out.println(escapedFrames+" moving-layer escape frames remain unclipped; classic fade preserved");
  System.out.println(cases+" native shared-frame/reversal cases and 202 Edit glass opacity frames passed");
  System.out.println(poses+" full-ring trajectory poses avoid title/Edit collisions, including overscroll and narrow toolbars");
 }
}'''
with tempfile.TemporaryDirectory(prefix='nebula-home-motion-') as directory:
    work=Path(directory);file=work/'HomeMotionCheck.java';file.write_text(java,encoding='utf-8')
    # Compile the real avatar helper with only its Android-facing dependencies doubled.
    image=work/'BackupImageView.java'
    image.write_text('''package org.telegram.ui.Components;
public class BackupImageView {
 public int getMeasuredWidth(){return 40;}public int getMeasuredHeight(){return 40;}
 public int[] getRoundRadius(){return new int[]{11,11,11,11};}
}''',encoding='utf-8')
    material=work/'BlurredBackgroundDrawable.java'
    material.write_text('''package org.telegram.ui.Components.blur3.drawable;
public class BlurredBackgroundDrawable {
 public int changes;public float radius;
 public BlurredBackgroundDrawable setRadius(float value){changes++;radius=value;return this;}
 public void setRadius(float tl,float tr,float br,float bl,boolean bottomZero){
  if(bottomZero || tl!=tr || tl!=br || tl!=bl)throw new AssertionError("Unexpected asymmetric glass");
  setRadius(tl);
 }
}''',encoding='utf-8')
    subprocess.run(['javac','-encoding','UTF-8','-d',str(work),str(ui/'NebulaHomeTitleGeometry.java'),
                    str(ui/'NebulaAvatarBackdrop.java'),str(image),str(material),str(file)],check=True)
    subprocess.run(['java','-cp',str(work),'HomeMotionCheck'],check=True)

draw=method(stories,'protected void dispatchDraw(Canvas canvas)')
assert 'setNebulaHomeStories(' not in draw, 'Story paint mutates an already-painted sibling'
assert 'if (updateNebulaHomeCollapse(progress)) return;' in method(stories,'public void setProgressToCollapse(float progress, boolean animated)')
assert 'translationX = (toX - cell.getLeft()) * homeGather;' in draw
assert 'NebulaHomeTitleGeometry.avatarCenterY(' in draw
assert 'nebulaHomeStoriesClip' not in stories
assert 'drawInParent &= adapterPosition < animateFromPosition + actionBar.getNebulaHomeVisibleStories()' in draw
assert '!nebulaHome && adapterPosition' in draw
print('Home uses one reversible scroll frame; classic spring and ring safety remain separate')
