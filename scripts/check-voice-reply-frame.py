
"""Execute the patched native voice-frame method against deterministic window coordinates."""
from pathlib import Path
import subprocess
import tempfile

root=Path(__file__).resolve().parents[1]
import sys
src=(Path(sys.argv[1]) if len(sys.argv)>1 else root/'build/voice-reply-check')/'TMessagesProj/src/main/java/org/telegram/ui/Components/ChatActivityEnterView.java'
a=src.read_text(encoding='utf-8')
start=a.index('public boolean getFieldFrame(android.graphics.RectF out, boolean paused)')
method=a[start:a.index('@Override public org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable createGlass',start)].strip()
method=method.replace('android.graphics.RectF','Rect').replace('ChatActivityEnterView.this.getLocationInWindow(a)','getLocationInWindow(a)')
program=r"""
public class VoiceReplyFrame {
 static final int VISIBLE=0;
 static class Rect {
  float left, right, bottom;
  void set(float l, float t, float r, float b){ left=l;right=r;bottom=b; }
  boolean isEmpty(){ return right<=left; }
  float width(){return right-left;}
  float height(){return 36;}
 }
 static class View { static final int VISIBLE=0;
  int x,y,h=46; boolean shown=true;
  boolean isShown(){return shown;}
  int getVisibility(){return shown?VISIBLE:8;}
  int getHeight(){return h;}
  void getLocationInWindow(int[] out){ out[0]=x;out[1]=y; }
 }
 static class app {
  static class nebulagram { static class ui {
   static class NebulaDraftVoiceTranscription { static boolean enabled(){return false;} }
  }}
 }
 View sizeNotifierLayout=new View(), topView, controlsView;
 Rect pauseRect=new Rect(), nebulaAaRect=new Rect();
 boolean isPaused, sendButtonVisible;
 Object parentFragment;
 boolean isInVideoMode(){ return false; }
 int width=390, originX=40, originY=500, density=1;
 int getWidth(){ return width*density; }
 int dp(int d){return d*density;}
 void getLocationInWindow(int[] out){ out[0]=originX;out[1]=originY; }
 METHOD
 public static void main(String[] args) {
  VoiceReplyFrame v=new VoiceReplyFrame();
  int tests=0;
  for(int density:new int[]{1,2,3})
   for(int width:new int[]{320,390,780})
    for(int insetY:new int[]{0,24,80})
     for(int composerY:new int[]{410,600,880})
      for(boolean paused:new boolean[]{false,true})
       for(boolean controls:new boolean[]{false,true})
        for(int replyHeight:new int[]{38,46,74,96})
        for(int dy:new int[]{-30,-6,0,5,21})
         for(int mode=0;mode<4;mode++){
          v.density=density;v.width=width;v.originY=composerY*density;
          v.originX=40*density; v.sizeNotifierLayout.x=17*density;v.sizeNotifierLayout.y=insetY*density;
          v.topView=mode==0?null:new View();
          if(v.topView!=null){
           v.topView.y=(composerY+dy)*density; v.topView.shown=mode!=2;v.topView.h=mode==3?0:replyHeight*density;
          }
          v.controlsView=controls?new View():null;
          if(controls){
           v.controlsView.x=(width+40-60)*density;
           v.pauseRect.set(0,0,36*density,36*density);
          }
          Rect actual=new Rect();
          if(!v.getFieldFrame(actual,paused))throw new AssertionError("reply text area disappeared");
          float wantBottom=(composerY-insetY+(mode==1?Math.min(0,dy-8):0))*density;
          float wantLeft=(40-17)*density;
          float wantRight=wantLeft+(width-(paused?0:(controls?68:64)))*density;
          if(actual.bottom!=wantBottom || actual.left!=wantLeft || actual.right!=wantRight)
             throw new AssertionError("wrong bounds "+actual.bottom+" "+wantBottom+" "+actual.right+" "+wantRight);
          tests++;
         }
  System.out.println(tests+" recording/preview frame scenarios passed");
 }
}
""".replace(' METHOD',method)
with tempfile.TemporaryDirectory() as td:
    path=Path(td)/'VoiceReplyFrame.java'
    path.write_text(program,encoding='utf-8')
    subprocess.run(['java',str(path)],check=True)
