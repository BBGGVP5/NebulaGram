"""Draw the actual slider methods with distinct global/chat palettes and fake Canvas."""
from pathlib import Path
import subprocess
import tempfile

root = Path(__file__).resolve().parent.parent
source = (root / 'platform/android/overlay/TMessagesProj/src/main/java/app/nebulagram/ui/NebulaZoomSlider.java').read_text(encoding='utf-8')

def method(signature):
    start = source.index(signature)
    brace = source.index('{', start)
    depth, end = 1, brace + 1
    while depth:
        depth += (source[end] == '{') - (source[end] == '}')
        end += 1
    return source[start:end]

methods = '\n'.join(method(s) for s in [
    'private float compactWidth()', 'private float fullWidth()', 'private float widthForProgress()',
    'private RectF capsuleBounds()', 'private float pixelsPerOctave()', 'private float xForZoom(',
    'protected void onDraw(Canvas canvas)', 'private String label(', 'private void drawPresets(', 'private static int zoomInk(',
    'private void drawMark(', 'private static int blend('])
java = r'''
import java.util.*;
import app.nebulagram.ui.NebulaContrast;
class ZoomColorsCheck {
 static void check(boolean v,String s){if(!v)throw new AssertionError(s);}
 static class Theme {
  static int key_chat_messagePanelSend=1,key_chat_messagePanelText=2,key_chat_messagePanelBackground=3,key_chat_messagePanelVoicePressed=4;
  static class ResourcesProvider {int[] colors;ResourcesProvider(int[] c){colors=c;}}
  static int[] global={0,0xff1144dd,0xff123456,0xff667788,0xffeeeedd};
  static int getColor(int key,ResourcesProvider p){return p==null?global[key]:p.colors[key];}
  static int getColor(int key){return global[key];}
 }
 static class NebulaGlass {static float depth(){return 0;}static boolean highlights(){return false;}}
 static class Color {
  static int WHITE=0xffffffff,BLACK=0xff000000;
  static int red(int c){return c>>>16&255;}static int green(int c){return c>>>8&255;}static int blue(int c){return c&255;}
  static int argb(int a,int r,int g,int b){return a<<24|r<<16|g<<8|b;}
 }
 static class Shader {enum TileMode {CLAMP}}
 static class LinearGradient extends Shader {int first,last;LinearGradient(float x,float y,float a,float b,int first,int last,TileMode mode){this.first=first;this.last=last;}}
 static class android {static class graphics {static class Typeface {static Object DEFAULT_BOLD=new Object();}}}
 static class Paint {
  enum Style {FILL,STROKE}enum Align {CENTER}enum Cap {ROUND,BUTT}
  int color;float size;Shader shader;
  static class FontMetrics {float ascent,descent;FontMetrics(float size){ascent=-size*.75f;descent=size*.25f;}}
  void setStyle(Style s){}void setShader(Shader s){shader=s;}void setShadowLayer(float a,float b,float c,int d){}void clearShadowLayer(){}
  void setStrokeWidth(float w){}void setColor(int c){color=c;}void setAlpha(int a){color=(color&0xffffff)|(a<<24);}
  void setTypeface(Object t){}void setTextAlign(Align a){}void setTextSize(float size){this.size=size;}float getTextSize(){return size;}
  float measureText(String text){return text.length()*size*.5f;}FontMetrics getFontMetrics(){return new FontMetrics(size);}void setStrokeCap(Cap c){}
 }
 static class RectF {float left,top,right,bottom;RectF(float l,float t,float r,float b){left=l;top=t;right=r;bottom=b;}float width(){return right-left;}float centerY(){return (top+bottom)/2;}}
 static class Glass {int tint;int getBackgroundTint(){return tint;}void setBounds(int l,int t,int r,int b){}void draw(Canvas c){}}
 static class Canvas {
  List<Integer> circles=new ArrayList<>(),texts=new ArrayList<>(),lines=new ArrayList<>(),backgrounds=new ArrayList<>();
  List<float[]> tickPositions=new ArrayList<>(),labelPositions=new ArrayList<>();
  void drawRoundRect(RectF rect,float a,float b,Paint p){if(p.shader instanceof LinearGradient)backgrounds.add(((LinearGradient)p.shader).first);}
  void drawCircle(float x,float y,float radius,Paint p){circles.add(p.color);}
  void drawText(String text,float x,float y,Paint p){texts.add(p.color);labelPositions.add(new float[]{x,y,p.size});}
  void drawLine(float x,float y,float a,float b,Paint p){lines.add(p.color);tickPositions.add(new float[]{x,y,b,p.color&0xffffff});}
  void save(){}void restore(){}void clipRect(float l,float t,float r,float b){}
 }
 static class Parent {protected void onDraw(Canvas c){}}
 static class Slider extends Parent {
  Paint paint=new Paint();float current=1.4f,minimum=1,maximum=2,expansion;float[] cameraStops={1,2},rulerMarks={1,2};Glass glass;
  Theme.ResourcesProvider resourcesProvider;
  Slider(Theme.ResourcesProvider p){resourcesProvider=p;}
  int width=352;static float density=1;int getWidth(){return Math.round(width*density);}int getHeight(){return dp(96);}static int dp(float f){return Math.round(f*density);}
  METHODS
 }
 static boolean hasRgb(List<Integer> values,int expected){for(int c:values)if((c&0xffffff)==(expected&0xffffff))return true;return false;}
 public static void main(String[] args){
  Theme.ResourcesProvider provider=new Theme.ResourcesProvider(new int[]{0,0xffff8800,0xffeeeeee,0xff151515,0xff111111});
  Slider slider=new Slider(provider);
  for(int[] palette:new int[][]{provider.colors,new int[]{0,0xffa700df,0xff112244,0xfffafafa,0xfffefefe}}){
   provider.colors=palette;
   for(float progress:new float[]{0,.5f,1}){
    slider.expansion=progress;Canvas canvas=new Canvas();slider.onDraw(canvas);
    check(hasRgb(canvas.backgrounds,palette[3]),"material fallback must follow the active chat background on every draw");
    if(progress<1){check(hasRgb(canvas.circles,palette[1]),"preset accent must come from chat provider, not global theme");check(hasRgb(canvas.texts,palette[4])&&hasRgb(canvas.texts,palette[2]),"selected and inactive labels must both use chat colors");}
    if(progress>0){check(hasRgb(canvas.lines,palette[1])&&hasRgb(canvas.lines,palette[2]),"ruler majors, indicator and minor ticks must use chat palette");}
   }
  }
  int[] saved=provider.colors;
  for(int accent:new int[]{0xffffffff,0xfffcfcfc,0xff111111,0xff787878})for(int fill:new int[]{0xff111111,0xfffefefe}){
   // Matching ink/fill pairs used to hide both the selected zoom and the inactive numbers.
   provider.colors=new int[]{0,accent,fill,fill,accent};
   for(boolean glass:new boolean[]{false,true}){
    slider.glass=glass?new Glass():null;
    int surface=glass?(fill^0xffffff):fill;
    if(glass)slider.glass.tint=surface;
    for(float current:new float[]{1,2})for(float progress:new float[]{0,.5f,1}){
     slider.current=current;slider.expansion=progress;
     Canvas c=new Canvas();slider.onDraw(c);
     check(c.texts.size()>(progress<1?1:0),"missing zoom labels");
     for(int i=0;i<c.texts.size();i++){
      boolean active=progress<1 && i==(current==1?0:1);
      int label=c.texts.get(i);
      check(NebulaContrast.hasContrast(label,active?accent:surface,4.5f),"zoom label lost contrast");
      check((label>>>24)==(progress==.5f?(i<2?128:127):255),"zoom alpha changed");
     }
    }
   }
  }
  slider.glass=null;provider.colors=saved;
  slider.expansion=1;slider.minimum=.6f;slider.maximum=30;slider.rulerMarks=new float[]{.6f,1,2,3.2f,5,10,20,30};
  for(float density:new float[]{1,1.5f,3})for(int width:new int[]{280,352,480})for(float zoom:slider.rulerMarks){
   Slider.density=density;slider.width=width;slider.current=zoom;Canvas canvas=new Canvas();slider.onDraw(canvas);
   for(float[] label:canvas.labelPositions){
    boolean aligned=false;
    for(float[] tick:canvas.tickPositions)if(Math.abs(tick[0]-label[0])<.01f&&Math.abs(tick[2]-(slider.getHeight()/2f-Slider.dp(1)))<.01f){
     aligned=true;check(label[1]-label[2]*.75f-tick[2]>=Slider.dp(5),"label must sit below its exact major tick with a readable gap");
    }
    check(aligned,"every ruler label, including 5x and fractional optics, needs its own correctly aligned major tick");
   }
   for(float[] tick:canvas.tickPositions)if(tick[3]==(provider.colors[2]&0xffffff)){
    for(float value:slider.rulerMarks)check(Math.abs(tick[0]-slider.xForZoom(value))>=Slider.dp(3)-.01f,"minor ticks must not crowd actual major marks");
   }
  }
  Slider.density=1;
  slider.resourcesProvider=null;slider.expansion=0;Canvas fallback=new Canvas();slider.onDraw(fallback);
  check(hasRgb(fallback.circles,Theme.global[1]),"null provider retains native global fallback");
  System.out.println("Zoom palette: chat palettes, white/black accents, glass, both stops, animation and ruler contrast passed");
 }
}
'''.replace('METHODS', methods)
with tempfile.TemporaryDirectory(prefix='nebula-zoom-colors-') as temp:
    file = Path(temp) / 'ZoomColorsCheck.java'
    file.write_text(java, encoding='utf-8')
    subprocess.run(['javac', '-encoding', 'UTF-8', '-d', temp, str(file), str(root / 'platform/android/overlay/TMessagesProj/src/main/java/app/nebulagram/ui/NebulaContrast.java')], check=True)
    subprocess.run(['java', '-cp', temp, 'ZoomColorsCheck'], check=True)
