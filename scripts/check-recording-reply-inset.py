"""Exercise the actual recording-reply inset wiring with deterministic geometry."""
from pathlib import Path
import subprocess
import sys
import tempfile

root = Path(__file__).resolve().parents[1]
tree = Path(sys.argv[1]) if len(sys.argv) > 1 else root / 'build/android-reply-media-verify'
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
assert 'int mainLeft = circleLeft + diameter + AndroidUtilities.dp(6);' in style
assert 'AndroidUtilities.dp(44)' in body(style, 'private boolean drawRecording')
prepare = body(style, 'if (replyPreview != null)')
program = r'''
public class RecordingReplyCheck {
 static class AndroidUtilities {
  static double density;
  static int dp(float value) { return (int)Math.ceil(value*density); }
 }
 static class ViewGroup {
  static class MarginLayoutParams { int leftMargin, rightMargin; }
 }
 static class Layout {
  static class Icon { int dx; void setTranslationX(int x){dx=x;} }
  final Icon icon = new Icon();
  boolean clip=true;
  int left, forceCount;
  int getPaddingLeft(){return left;}
  void setClipToPadding(boolean b){clip=b;}
  void setPadding(int l,int t,int r,int b){if(t!=0||r!=0||b!=0) throw new AssertionError();left=l;}
  void forceLayout(){forceCount++;}
 }
 static class Reply {
  final Layout[] layouts = {new Layout(), new Layout()};
  final ViewGroup.MarginLayoutParams params = new ViewGroup.MarginLayoutParams();
  ViewGroup.MarginLayoutParams getLayoutParams(){return params;}
  REPLY_METHOD
 }
 boolean active, recording;
 final Reply replyPreview=new Reply();
 int forceCount;
 void forceMeasure(Reply r){forceCount++;}
 boolean ownsRecordingIsland(){return recording;}
 void prepare() { STYLE_BLOCK }
 static int dp(int d){return AndroidUtilities.dp(d);}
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
   for(boolean record:new boolean[]{false,true,true,false,true,false}) {
    v.recording=record;
    v.prepare();
    int oldForce=v.forceCount;v.prepare();
    check(v.forceCount==oldForce,"stable frame does not request another layout");
    for(Layout l:v.replyPreview.layouts) {
     int expected=record?dp(10):0;
     int offset=v.replyPreview.params.leftMargin;
     check(offset==(active&&!record?dp(50):0),"correct outer native row left");
     check(l.left==expected&&l.clip==!record,"inside-card recording padding");
     check(l.left+l.icon.dx==0,"arrow outside the card never shifts with text");
     int rowLeft=offset+l.left+dp(52);
     int titleLeft=offset+l.left+dp(media?96:52);
     int nativeDismiss=dp(width)-v.replyPreview.params.rightMargin;
     int imageRight=rowLeft+dp(34);
     if(record) {
      int cardLeft=dp(44)+dp(6);
      check(rowLeft-cardLeft>=dp(10),"thumbnail/text is inside the rounded card");
      check(rowLeft-cardLeft<=dp(13),"no excessive inset");
     }
     if(media)check(titleLeft-imageRight>=dp(9),"gap between square image and name");
     else check(rowLeft==titleLeft,"text/no-media row uses same card leading edge");
     check(dp(6)+dp(34)<=dp(46),"image fits vertically without shifting its native center");
     check(titleLeft<nativeDismiss,"text measure retains room before dismiss");
     cases++;
    }
   }
  }
  System.out.println(cases+" synthetic recording/preview/cancel reply layouts verified");
 }
}
'''.replace('REPLY_METHOD', body(reply, 'public boolean setRecordingContentInset(')).replace('STYLE_BLOCK', prepare)

with tempfile.TemporaryDirectory(prefix='ng-recording-reply-') as td:
    path = Path(td) / 'RecordingReplyCheck.java'
    path.write_text(program, encoding='utf-8')
    subprocess.run(['java', str(path)], check=True)
