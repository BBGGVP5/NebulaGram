package app.nebulagram.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.*;
import android.os.SystemClock;
import android.view.View;
import java.util.WeakHashMap;

/** One bounded, time-based particle field per visible chat or preview. */
public final class NebulaSnow {
    static final String MODE = "chat_weather";
    private static final WeakHashMap<View,NebulaSnow> effects = new WeakHashMap<>();
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix matrix = new Matrix();
    private final Shader mist = new RadialGradient(0,0,1,0x33c6d6ef,0x00c6d6ef,Shader.TileMode.CLAMP);
    private final float[] seed = new float[96 * 3];
    private final long start = SystemClock.uptimeMillis();

    private NebulaSnow() {
        java.util.Random random = new java.util.Random(431);
        for (int i=0;i<seed.length;i++) seed[i]=random.nextFloat();
    }
    static int mode(Context c) {
        SharedPreferences sp=c.getApplicationContext().getSharedPreferences("nebulagram",0);
        return mode(sp);
    }
    private static int mode(SharedPreferences sp) {
        return sp.getBoolean(NebulaWinter.SNOW,false) ? Math.min(4,Math.max(1,sp.getInt(MODE,1))) : 0;
    }
    /** A non-interactive child, so each particle tick dirties only this display list. */
    public static final class Layer extends View implements SharedPreferences.OnSharedPreferenceChangeListener {
        private final SharedPreferences prefs;
        private int kind;
        private NebulaSnow scene;
        private boolean scheduled;
        private final Runnable tick = () -> {
            scheduled = false;
            invalidate();
        };

        public Layer(Context context) {
            super(context);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            prefs = context.getApplicationContext().getSharedPreferences("nebulagram", 0);
            setVisibility(GONE);
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            prefs.registerOnSharedPreferenceChangeListener(this);
            updateMode();
        }

        @Override protected void onDetachedFromWindow() {
            prefs.unregisterOnSharedPreferenceChangeListener(this);
            stop();
            super.onDetachedFromWindow();
        }

        @Override public void onSharedPreferenceChanged(SharedPreferences p, String key) {
            if (key == null || NebulaWinter.SNOW.equals(key) || MODE.equals(key)) updateMode();
        }

        private void updateMode() {
            kind = mode(prefs);
            setVisibility(kind == 0 ? GONE : VISIBLE);
            if (kind == 0) stop();
            else invalidate();
        }

        @Override public void onWindowFocusChanged(boolean focused) {
            super.onWindowFocusChanged(focused);
            if (focused && kind != 0) invalidate();
            else stop();
        }

        @Override public void onVisibilityAggregated(boolean visible) {
            super.onVisibilityAggregated(visible);
            if (visible && kind != 0) invalidate();
            else stop();
        }

        private void stop() {
            if (scheduled) removeCallbacks(tick);
            scheduled = false;
            scene = null;
        }

        @Override protected void onDraw(Canvas canvas) {
            if (kind == 0 || !NebulaWinter.moving(this) || getWidth() == 0 || getHeight() == 0) {
                stop();
                return;
            }
            if (scene == null) scene = new NebulaSnow();
            scene.frame(this, canvas, false, kind);
            if (scheduled) return;
            scheduled = true;
            if (NebulaExpressive.light()) postOnAnimationDelayed(tick, 32);
            else postOnAnimation(tick);
        }
    }

    static void release(View view) { effects.remove(view); }
    static void sample(View view, Canvas canvas) { render(view,canvas,true); }
    public static void draw(View view, Canvas canvas) { render(view,canvas,false); }
    private static void render(View v,Canvas c,boolean preview) {
        int kind=mode(v.getContext());
        if (kind==0 || !NebulaWinter.moving(v) || v.getWidth()==0 || v.getHeight()==0) { release(v); return; }
        NebulaSnow scene=effects.get(v);
        if(scene==null){scene=new NebulaSnow();effects.put(v,scene);}
        scene.frame(v,c,preview,kind);
        if (NebulaExpressive.light()) v.postInvalidateDelayed(32);
        else v.postInvalidateOnAnimation();
    }
    private void frame(View view, Canvas c, boolean preview, int mode) {
        float w=view.getWidth(),h=view.getHeight(),d=view.getResources().getDisplayMetrics().density;
        float t=(SystemClock.uptimeMillis()-start)*.001f;
        if(mode==4) {
            for(int i=0;i<4;i++){
                matrix.setScale(w*.92f,h*.38f);
                matrix.postTranslate(w*(.5f+.45f*(float)Math.sin(.33*t+i*2)), h*(.12f+.25f*i));
                mist.setLocalMatrix(matrix);
                p.setShader(mist);
                c.drawRect(0,0,w,h,p);
            }
            return;
        }
        p.setShader(null);
        boolean snow=mode==1;
        p.setColor(preview && !NebulaTheme.of(view.getContext()).isDark()?0xff578ac4:0xffe6f4ff);
        p.setStrokeCap(Paint.Cap.ROUND);
        int n=preview?28:snow?76:96;
        if (NebulaExpressive.light()) n=Math.max(12,n/2);
        for(int i=0;i<n;i++){
            float z=seed[i*3], phase=seed[i*3+1];
            float cycle=t*(snow?32+z*46:440+z*410)*d/(h+32*d)+phase;
            float y=(cycle-(float)Math.floor(cycle))*(h+32*d)-16*d;
            float x=seed[i*3+2]*w+(snow?d*13*(float)Math.sin(1.48*t+i):-.065f*(y-h*.5f));
            p.setAlpha((int)((snow?80:34)+(snow?138:84)*z));
            if(snow)c.drawCircle(x,y,d*(.6f+z*1.65f),p);
            else{
                float len=d*(6+z*14);
                p.setStrokeWidth(d*(.35f+.5f*z));
                c.drawLine(x,y,x-.065f*len,y+len,p);
            }
        }
        if(mode==3) {
            float pulse=t%7.8f;
            if(pulse<.43f)c.drawColor((int)(35*Math.exp(-pulse*6))<<24|0x00cad9ff);
        }
    }
}
