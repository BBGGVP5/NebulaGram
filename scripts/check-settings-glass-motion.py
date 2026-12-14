"""Run the actual Android settings press renderer on a recording canvas (no Android SDK)."""
from pathlib import Path
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[1]
UI = ROOT / 'platform/android/overlay/TMessagesProj/src/main/java/app/nebulagram/ui'
row = (UI/'NebulaRow.java').read_text(encoding='utf-8')
assert row.index('pressGlass.draw(') < row.index('super.dispatchDraw(canvas)')
assert 'super.setPressed(pressed)' in row and 'super.drawableHotspotChanged(x, y)' in row
assert 'pressGlass = null;' in row.split('onDetachedFromWindow()', 1)[1]
assert 'dispatchTouchEvent(' not in row and 'onInterceptTouchEvent(' not in row
renderer = (UI/'NebulaPressGlass.java').read_text(encoding='utf-8')
assert 'null, feedbackShape(android.graphics.Color.WHITE)' in row
assert 'feedbackShape(theme.primary())' in row and 'selectionSurface = feedbackShape(' in row
assert 'setBackgroundColor(selected ?' not in row
assert 'NebulaPressGlass.radiusPx()' in row and 'NebulaPressGlass.insetPx()' in row
assert 'margin = insetPx()' in renderer and 'corner = radiusPx()' in renderer
frame = renderer.split('boolean draw(Canvas', 1)[1]
assert all(x not in frame for x in ('new ', 'saveLayer(', 'getSharedPreferences(', 'NebulaShape.radius('))
assert 'NebulaSectionGlass.applyNebulaBackdrop(view)' in (UI/'NebulaSettingsStyle.java').read_text(encoding='utf-8')

# Keep the timeline, geometry, material cache and low-power checks in production Java.
# The stubs only record graphics calls; light/dark pixels are checked on an Android emulator.
sources = {
    'Shader': '''public class Shader { public enum TileMode { CLAMP }
        static int created; public Shader(){created++;} public void setLocalMatrix(Matrix m){} }''',
    'Color': 'public class Color { public static final int WHITE=-1; }',
    'LinearGradient': '''public class LinearGradient extends Shader {
        public LinearGradient(float x,float y,float a,float b,int[] c,float[] p,TileMode t){} }''',
    'RadialGradient': '''public class RadialGradient extends Shader {
        public RadialGradient(float x,float y,float r,int[] c,float[] p,TileMode t){} }''',
    'Matrix': '''public class Matrix {
        public void setScale(float x,float y){if(!(x>0 && y>0))throw new AssertionError();}
        public void postTranslate(float x,float y){if(!Float.isFinite(x+y))throw new AssertionError();} }''',
    'Paint': '''public class Paint { public enum Style {FILL,STROKE}
        int alpha; public static int ANTI_ALIAS_FLAG=1; public Paint(int n){}
        public void setStyle(Style style){} public void setShader(Shader s){}
        public void setStrokeWidth(float f){} public void setAlpha(int a){alpha=a;} }''',
    'RectF': '''public class RectF {public float left,top,right,bottom;
        public void set(float l,float t,float r,float b){left=l;top=t;right=r;bottom=b;}
        public boolean isEmpty(){return width()<=0||height()<=0;}
        public float width(){return right-left;} public float height(){return bottom-top;}
        public float centerX(){return (left+right)*.5f;} }''',
    'Canvas': '''public class Canvas {
        public int width,height,calls,alpha; public float center;
        public void drawRoundRect(RectF r,float x,float y,Paint p) {
            if (!(r.left>=0 && r.top>=0 && r.right<=width && r.bottom<=height && !r.isEmpty()
                    && x>=0 && x<=r.width()/2 && y<=r.height()/2 && p.alpha>=0 && p.alpha<=255))
                throw new AssertionError("lens outside row");
            center=r.centerX();alpha=p.alpha;calls++;
        }
        public static int createdShaders(){return Shader.created;}
    }'''
}
checks = '''package app.nebulagram.ui;
import android.graphics.Canvas;
class NebulaShape {static int radius(float n){return Math.round(n);}}
class NebulaShapeProgress {static boolean reduce;static boolean reducedMotion(){return reduce;}}
class NebulaGlass {
    static boolean animations=true, highlights=true;
    static float bend=.34f;
    static boolean animations(){return animations;}static boolean highlights(){return highlights;}
    static float refraction(){return bend;}
}
class PressCheck {
    static void expect(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args) {
        int scenarios=0;
        for (boolean dark : new boolean[]{true,false})
        for (int w : new int[]{240,360,600})
        for (int h : new int[]{42,60,106})
        for (float pivot : new float[]{-1f,0f,.2f,.5f,1f})
        for (float refraction : new float[]{0f,.34f,.5f}) {
            scenarios++;
            NebulaGlass.bend=refraction;
            NebulaPressGlass lens=new NebulaPressGlass();
            Canvas c=new Canvas(); c.width=w;c.height=h;
            expect(!lens.draw(c,w,h,0) && c.calls==0);
            lens.press(w*pivot,h*pivot,w,h,0xff3ab58f,dark,0);
            int cached=Canvas.createdShaders();
            for(int t=0;t<320;t+=4){
                expect(lens.draw(c,w,h,t));
                if (t==32 && pivot>=0) expect(Math.signum(c.center-w*.5f)==Math.signum(pivot-.5f));
            }
            expect(!lens.draw(c,w,h,320) && c.alpha==255);
            expect(!lens.draw(c,w,h,10000) && c.alpha==255); // Held down: no new frame requested
            lens.release(10000);
            for (int t=10000;t<10320;t+=8) {
                int previous=c.alpha;
                expect(lens.draw(c,w,h,t) && c.alpha<=previous);
            }
            int old=c.calls;
            expect(!lens.draw(c,w,h,10320) && old==c.calls);
            lens.press(-1,-1,w,h,0xff3ab58f,dark,11000);
            lens.release(11000); // ScrollView may dispatch a tap within a single frame
            expect(lens.draw(c,w,h,11088) && c.alpha==255);
            expect(lens.draw(c,w,h,11200) && c.alpha>0);
            int mid=c.alpha;
            lens.press(1,1,w,h,0xff3ab58f,dark,11200);
            expect(lens.draw(c,w,h,11200) && c.alpha==mid && Canvas.createdShaders()==cached);
            NebulaShapeProgress.reduce=true;
            expect(!lens.draw(c,w,h,11201) && !NebulaPressGlass.enabled());
            NebulaShapeProgress.reduce=false;
            expect(!lens.draw(c,w,h,11202));
            NebulaGlass.highlights=false;expect(!NebulaPressGlass.enabled());NebulaGlass.highlights=true;
            NebulaGlass.animations=false;expect(!NebulaPressGlass.enabled());NebulaGlass.animations=true;
        }
        System.out.println("Settings glass: "+scenarios+" motion, clipping, reuse and cancellation cases passed");
    }
}
'''
with tempfile.TemporaryDirectory() as tmp:
    out=Path(tmp)
    for name, body in sources.items():
        (out/(name+'.java')).write_text('package android.graphics;'+body,encoding='utf-8')
    (out/'AndroidUtilities.java').write_text('package org.telegram.messenger;public class AndroidUtilities {public static float dpf2(float n){return n;}}',encoding='utf-8')
    (out/'PressCheck.java').write_text(checks,encoding='utf-8')
    subprocess.run(['javac','-encoding','UTF-8','-d',str(out),*map(str,out.glob('*.java')),str(UI/'NebulaPressGlass.java')],check=True)
    subprocess.run(['java','-cp',str(out),'app.nebulagram.ui.PressCheck'],check=True)
