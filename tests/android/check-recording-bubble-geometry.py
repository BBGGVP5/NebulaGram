"""Check real native and patched recording draw math against one another."""
from pathlib import Path
import subprocess
import sys
import tempfile

tree, upstream = map(Path, sys.argv[1:3])
name = "TMessagesProj/src/main/java/org/telegram/ui/Components/ChatActivityEnterView.java"
candidate = (tree / name).read_text(encoding="utf-8")
native = subprocess.check_output(
    ["git", "-C", str(upstream), "show", "6121048fa20114a8a44534ffad0758a5587be63d:" + name]
).decode("utf-8").replace("\r\n", "\n")


def block(src, start, end):
    return src[src.index(start):src.index(end, src.index(start))].strip()


def method(src, marker):
    idx = src.index(marker)
    brace = src.index("{", idx)
    depth = 1
    end = brace + 1
    while depth:
        depth += (src[end] == "{") - (src[end] == "}")
        end += 1
    return src[idx:end]


for name in (
    "private void checkDrawables()", "private void drawIconInternal(",
    "private void drawIconInternal0(", "public float getTransformToSeekbarProgressStep3()",
):
    assert method(candidate, name) == method(native, name), name
assert "R.drawable.send_plane_24" in method(candidate, "private void checkDrawables()")
assert "R.drawable.input_mic_pressed" in method(candidate, "private void checkDrawables()")
assert "R.drawable.input_video_pressed" in method(candidate, "private void checkDrawables()")
assert "getTopViewEnterProgress()" in method(candidate, "private float recordingReplyProtection()")
assert "recordingControlCenter(getMeasuredWidth(), recordingReplyProtection())" in candidate

native_radius = block(native, "float radius = (circleRadius + circleRadiusAmplitude", "final float dropBaseRadius")
candidate_radius = block(candidate, "float radius = (circleRadius + circleRadiusAmplitude", "final float dropBaseRadius")
candidate_cap = block(candidate, "if (replyProtection > 0f) radius", "if (!voiceEnterTransitionInProgress)")
native_waves = [line.strip() for line in native.splitlines() if "float s = dictWaveK * scale" in line or "s = dictWaveK * scale" in line]
assert len(native_waves) == 2
assert all(line in candidate for line in native_waves)
wave_guards = [line.strip() for line in candidate.splitlines() if "maxRadius)), replyProtection)" in line]
assert len(wave_guards) == 2

program = r"""
public class NativeRecordingGeometry {
 static float density;
 static boolean video;
 static boolean vmVideoMode(){return video;}
 static float lerp(float a,float b,float t){return a+(b-a)*t;}
 static float clamp01(float a){return Math.max(0,Math.min(1,a));}
 static int dp(float d){return (int)Math.ceil(d*density);}
 static float dpf2(float d){return d*density;}
 static class AndroidUtilities { static int dp2(float d){return (int)Math.ceil(d*density);} }
 CENTER
 static float nativeRadius(float amplitude,float sc,float slideToCancelScale) {
   float circleRadius=dpf2(41), circleRadiusAmplitude=dp(30);
   NATIVE_RADIUS
   return radius;
 }
 static float candidateRadius(float amplitude,float sc,float slideToCancelScale,float replyProtection) {
   float circleRadius=dpf2(41), circleRadiusAmplitude=dp(30);
   CANDIDATE_RADIUS
   CAP
   return radius;
 }
 static class BlobDrawable { static final float SCALE_BIG_MIN=.6f,SCALE_SMALL_MIN=.8f;float amplitude,maxRadius; }
 static float[] waves(float amplitude,float scale,float dictWaveK,float progressToSeekbarStep1,float slideToCancelProgress1,float enter,float replyProtection) {
   BlobDrawable bigWaveDrawable=new BlobDrawable(),tinyWaveDrawable=new BlobDrawable();
   bigWaveDrawable.amplitude=tinyWaveDrawable.amplitude=amplitude;
   bigWaveDrawable.maxRadius=dp(59);
   tinyWaveDrawable.maxRadius=dp(56);
   NATIVE_BIG
   BIG_GUARD
   final float a=s;
   NATIVE_SMALL
   SMALL_GUARD
   return new float[]{a,s};
 }
 static void check(boolean b,String why){if(!b)throw new AssertionError(why);}
 public static void main(String[] args) {
  NativeRecordingGeometry checkCenter=new NativeRecordingGeometry();
  int count=0;
  for(boolean videoMode:new boolean[]{false,true})
  for(float d:new float[]{1f,1.25f,1.5f,2f,2.625f,3f,3.5f,4f})
   for(int width:new int[]{260,320,390,800})
    for(float a:new float[]{0f,.2f,.5f,.8f,1f})
     for(float progress:new float[]{.05f,.25f,.5f,.75f,1f})
      for(float slide:new float[]{.2f,.5f,.7f,1f})
       for(float exit:new float[]{0f,.3f,.6f,1f}) {
        video=videoMode;
        density=d;
        int w=dp(width), cx=checkCenter.recordingControlCenter(w,0f);
        check(cx==w-AndroidUtilities.dp2(26),"unobstructed native button centre");
        float sc=progress<=.5f?progress/.5f:progress<=.75f?1f-(progress-.5f)/.25f*.1f:.9f+(progress-.75f)/.25f*.1f;
        float slideScale=.7f+slide*.3f;
        float radius=nativeRadius(a,sc,slideScale);
        check(Float.floatToIntBits(radius)==Float.floatToIntBits(candidateRadius(a,sc,slideScale,0f)),"native pulse exact");
        float[] base=waves(a,progress,1f,exit,slide,1f,0f), safe=waves(a,progress,1f,exit,slide,1f,1f);
        for(float k:new float[]{0f,.25f,.5f,.75f,1f}) {
          float working=candidateRadius(a,sc,slideScale,k);
          check(working>0f && working<=radius+.0001f,"guard monotonic");
          if(k==1f) check(working<=dpf2(22)+.0001f,"reply bubble clearance");
          count++;
        }
        check(safe[0]*dp(59)<=dpf2(24)+.0001f && safe[1]*dp(56)<=dpf2(24)+.0001f,"reply wave clearance");
        check(safe[0]<=base[0]+.0001f&&safe[1]<=base[1]+.0001f,"guard does not amplify waves");
       }
  System.out.println(count+" actual Java geometry cases; native centre/source/amplitude and reply guard");
 }
}
""".replace("CENTER", method(candidate, "private int recordingControlCenter(")).replace("NATIVE_RADIUS",native_radius).replace(
 "CANDIDATE_RADIUS",candidate_radius).replace("CAP",candidate_cap).replace("NATIVE_BIG",native_waves[0]).replace(
 "NATIVE_SMALL",native_waves[1]).replace("BIG_GUARD",wave_guards[0]).replace("SMALL_GUARD",wave_guards[1])
with tempfile.TemporaryDirectory(prefix="ng-native-record-") as temp:
    f = Path(temp) / "NativeRecordingGeometry.java"
    f.write_text(program, encoding="utf-8")
    subprocess.run(["java", str(f)], check=True)
