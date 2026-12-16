"""Exercise the actual recording-reply inset wiring with deterministic geometry."""
from pathlib import Path
import subprocess
import sys
import tempfile

root = Path(__file__).resolve().parents[1]
tree = Path(sys.argv[1]) if len(sys.argv) > 1 else root / 'build/android-validation'
base = tree / 'TMessagesProj/src/main/java'
style = (base / 'app/nebulagram/ui/NebulaComposerStyle.java').read_text(encoding='utf-8')
reply = (base / 'org/telegram/ui/Components/ChatReplyContainer.java').read_text(encoding='utf-8')
activity = (base / 'org/telegram/ui/ChatActivity.java').read_text(encoding='utf-8')
entry = (base / 'org/telegram/ui/Components/ChatActivityEnterView.java').read_text(encoding='utf-8')


def body(src, marker):
    idx = src.index(marker)
    opening = src.index('{', idx)
    depth = 1
    end = opening + 1
    while depth:
        depth += (src[end] == '{') - (src[end] == '}')
        end += 1
    return src[idx:end]


assert 'createFrame(34, 34, Gravity.TOP | Gravity.LEFT, 52, 6, 0, 0)' in reply
assert 'layoutParams3.leftMargin = AndroidUtilities.dp(96)' in activity
assert 'layoutParams3.leftMargin = AndroidUtilities.dp(52)' in activity
assert 'addView(replyCloseImageView, LayoutHelper.createFrame(52, 46, Gravity.RIGHT | Gravity.TOP' in activity
assert 'recordPanel.setVisibility(VISIBLE)' in entry and 'recordedAudioPanel.setVisibility(VISIBLE)' in entry
assert 'fieldBottom' not in body(entry, 'public boolean getFieldFrame(android.graphics.RectF out, boolean paused)')
assert 'nebulaSupported || keepComposerRails' in entry
assert 'setRecordingContentInset' not in reply and 'setRecordingContentInset' not in style
assert 'int editorRight = right - diameter - gap;' in style
prepare = body(style, 'if (replyPreview != null)')
lock = body(entry, 'if (nebulaComposerStyle.isActive() && topView != null)')
radius = entry[entry.index('final float maxSplitRadius ='):entry.index('final float dropBaseRadius = radius;')]
assert 'animatorInputFieldHeight.getFactor()' in body(entry, 'public int getNebulaInputRowHeight()')
assert 'drawRecordCancelDust' in body(entry, 'if (vtDustMode)')
assert 'if (split) radius = Math.min(maxSplitRadius, radius);' in radius
assert 'clamp01(getTopViewEnterProgress())' in entry
program = r'''
public class RecordingReplyCheck {
 static class AndroidUtilities {
  static double density;
  static int dp(float value) { return (int)Math.ceil(value*density); }
 }
 static class ViewGroup {
  static class MarginLayoutParams { int leftMargin, rightMargin; }
 }
 static class Reply {
  final ViewGroup.MarginLayoutParams params = new ViewGroup.MarginLayoutParams();
  ViewGroup.MarginLayoutParams getLayoutParams(){return params;}
 }
 boolean active;
 final Reply replyPreview=new Reply();
 int forceCount;
 void forceMeasure(Reply r){forceCount++;}
 void prepare() { STYLE_BLOCK }
 static int dp(int d){return AndroidUtilities.dp(d);}
 static float dpf2(float d){return (float)(d*AndroidUtilities.density);}
 static float clamp01(float a){return Math.max(0,Math.min(1,a));}
 final RecordingReplyCheck nebulaComposerStyle=this;
 static class Header { int getMeasuredHeight(){return dp(46);} }
 final Header topView=new Header();
 int getMeasuredHeight(){return dp(194);}
 boolean isActive(){return active;}
 float progress;
 float getTopViewEnterProgress(){return progress;}
 void controls(float k, boolean locked){
  progress=k;
  float lockSize=dp(locked?36:64), lockY=dp(locked?74:46), dy=dp(20)*k;
  float lockMiddleY=lockY+lockSize/2, lockTopY=lockY+dp(8), original=lockY;
  LOCK_BLOCK
  if(active&&k>0)check(lockY+dy+lockSize<=getMeasuredHeight()-dp(46)-dp(46)*k-dp(6)+.01f,"lock over reply");
  if(!active||k==0)check(lockY==original,"native lock changed");
  check(Math.abs(lockMiddleY-lockY-lockSize/2)<.01f&&Math.abs(lockTopY-lockY-dp(8))<.01f,"lock glyph drift");
  boolean split=active;
  float circleRadius=dpf2(41),circleRadiusAmplitude=dp(30),amplitude=k,sc=1,slideToCancelScale=1;
  float bubbleProgress=split?1-k:0;
  CIRCLE_BLOCK
  if(active) {
   check(radius<=dpf2(22)+dpf2(5)*(1-k),"mic/send overflow");
   if(k==0)check(radius>=dpf2(25),"missing active recording bubble");
   if(k==1)check(radius<=dpf2(22),"reply controls are not protected");
  }
  else check(radius==circleRadius+circleRadiusAmplitude*k,"native radius changed");
 }
 static void check(boolean b,String why){if(!b)throw new AssertionError(why);}
 public static void main(String[] args) {
  int cases=0;
  for(double density:new double[]{1,1.25,1.5,2,2.25,2.625,3,3.5,4})
  for(int width:new int[]{260,320,390,780})
  for(boolean active:new boolean[]{false,true})
  for(boolean media:new boolean[]{false,true})
  {
   AndroidUtilities.density=density;
   RecordingReplyCheck v=new RecordingReplyCheck();
   v.active=active;
   for(int i=0;i<=60;i++)v.controls(i/60f,media);
   int initialTitle=-1,initialRow=-1;
   for(boolean record:new boolean[]{false,true,true,false,true,false}) {
    // Replay the real onMeasure flags through start, lock, cancel and retry.
    boolean nebulaSupported=!record;
    boolean keepComposerRails=active;
    v.active=active&&(nebulaSupported||keepComposerRails);
    v.prepare();
    int oldForce=v.forceCount;v.prepare();
    check(v.forceCount==oldForce,"stable frame does not request another layout");
    check(v.forceCount==1,"recording/cancel must not relayout the reply");
    int offset=v.replyPreview.params.leftMargin;
    check(offset==(active?dp(50):0),"correct outer native row left");
    int rowLeft=offset+dp(52);
    int titleLeft=offset+dp(media?96:52);
    if(initialTitle<0){initialTitle=titleLeft;initialRow=rowLeft;}
    check(titleLeft==initialTitle&&rowLeft==initialRow,"thumbnail/title jumped on record");
    int nativeDismiss=dp(width)-v.replyPreview.params.rightMargin;
    int imageRight=rowLeft+dp(34);
    if(active) {
     int cardLeft=dp(44)+dp(6);
     check(rowLeft-cardLeft>=dp(10),"thumbnail/text is inside the rounded card");
     check(Math.abs(offset-cardLeft)<=1,"native icon remains inside the stable card");
    }
    if(media)check(titleLeft-imageRight>=dp(9),"gap between square image and name");
    else check(rowLeft==titleLeft,"text/no-media row uses same card leading edge");
    check(dp(6)+dp(34)<=dp(46),"image fits vertically without shifting its native center");
    check(titleLeft<nativeDismiss,"text measure retains room before dismiss");
    cases++;
   }
  }
  System.out.println(cases+" synthetic recording/preview/cancel reply layouts verified");
 }
}
'''.replace('STYLE_BLOCK', prepare).replace('LOCK_BLOCK', lock).replace('CIRCLE_BLOCK', radius)

with tempfile.TemporaryDirectory(prefix='ng-recording-reply-') as td:
    path = Path(td) / 'RecordingReplyCheck.java'
    path.write_text(program, encoding='utf-8')
    subprocess.run(['java', str(path)], check=True)
