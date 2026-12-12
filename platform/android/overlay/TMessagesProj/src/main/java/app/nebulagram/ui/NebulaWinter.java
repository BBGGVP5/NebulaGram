package app.nebulagram.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Checkable;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.LocaleController;

/** Nebula controls only. Snow uses the existing chat renderer. Frost is local to each control. */
public final class NebulaWinter {
    public static final String SNOW = "snowflakes", FROST = "nebula_edge_frost";
    private NebulaWinter() {}
    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences("nebulagram", Context.MODE_PRIVATE);
    }
    private static int dp(float d) { return AndroidUtilities.dp(d); }
    private static String text(String ru, String en) { return NebulaText.text(ru, en); }
    static boolean moving(View host) {
        if (!host.isShown() || !host.isAttachedToWindow() || !host.hasWindowFocus()
                || host.getWindowVisibility() != View.VISIBLE || !SharedConfig.animationsEnabled()
                || NebulaGlass.reduced()
                || (Build.VERSION.SDK_INT >= 26 && !ValueAnimator.areAnimatorsEnabled())) return false;
        PowerManager manager = (PowerManager)host.getContext().getSystemService(Context.POWER_SERVICE);
        return manager == null || !manager.isPowerSaveMode();
    }

    /** ViewOverlay drawables have no touch bounds, focus, text, delegate, or accessibility node. */
    static final class Trim extends Drawable implements View.OnAttachStateChangeListener,
            View.OnLayoutChangeListener, SharedPreferences.OnSharedPreferenceChangeListener {
        private final View host;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float scale = Math.max(1f, AndroidUtilities.density);
        private boolean installed;
        private long opened, pulse;
        private int opacity = 255, ice;

        Trim(View host) {
            this.host = host;
            host.addOnAttachStateChangeListener(this);
            if (host.isAttachedToWindow()) onViewAttachedToWindow(host);
        }
        @Override public void onViewAttachedToWindow(View v) {
            opened = SystemClock.uptimeMillis();
            prefs(v.getContext()).registerOnSharedPreferenceChangeListener(this);
            host.addOnLayoutChangeListener(this);
            refresh();
        }
        @Override public void onViewDetachedFromWindow(View v) {
            prefs(v.getContext()).unregisterOnSharedPreferenceChangeListener(this);
            host.removeOnLayoutChangeListener(this);
            clear();
        }
        @Override public void onSharedPreferenceChanged(SharedPreferences preferences, String key) {
            if (FROST.equals(key) || key == null) refresh();
        }
        private void refresh() {
            boolean on = prefs(host.getContext()).getBoolean(FROST, true) && host.isAttachedToWindow();
            if (!on) { clear(); return; }
            boolean dark = NebulaTheme.of(host.getContext()).isDark();
            ice = host instanceof NebulaButton && ((NebulaButton)host).winterFilled()
                    ? (dark ? 0xff25466f : 0xffd9f3ff)
                    : (dark ? 0xffd7f4ff : 0xff488ac6);
            if (!installed) {
                installed=true;
                setBounds(0,0,host.getWidth(),host.getHeight());
                if (!(host instanceof NebulaButton)) host.getOverlay().add(this);
            }
            repaint();
        }
        private void clear() {
            pulse=0;
            layer=null;
            if (installed) {
                installed=false;
                if (host instanceof NebulaButton) host.invalidate();
                else host.getOverlay().remove(this);
            }
        }
        private void repaint() {
            if (host instanceof NebulaButton) host.invalidate();
            else invalidateSelf();
        }
        // Single-line TextViews can scroll their content even when centred.
        // Paint in the button's visible coordinate space, outside its text clip.
        void drawButton(Canvas canvas, View button) {
            if (!installed) return;
            setBounds(0,0,button.getWidth(),button.getHeight());
            int save=canvas.save();
            canvas.translate(button.getScrollX(),button.getScrollY());
            draw(canvas);
            canvas.restoreToCount(save);
        }
        @Override public void onLayoutChange(View v,int l,int t,int r,int b,int a,int e,int f,int g) {
            setBounds(0,0,r-l,b-t);
        }
        void focus() {
            if (SystemClock.uptimeMillis()-opened>300) hit();
        }
        void touch(MotionEvent e) {
            if (e.getActionMasked()==MotionEvent.ACTION_DOWN) hit();
        }
        void hit() {
            if (!installed || !host.isEnabled() || !moving(host)) return;
            long now=SystemClock.uptimeMillis();
            if (pulse!=0 && now-pulse<360) return; // DOWN, child focus and click form one event.
            pulse=now;
            repaint();
        }
        private void crystal(Canvas c,float x,float y,float s) {
            c.drawLine(x-s,y,x+s,y,p);
            c.drawLine(x-s*.5f,y-s*.866f,x+s*.5f,y+s*.866f,p);
            c.drawLine(x+s*.5f,y-s*.866f,x-s*.5f,y+s*.866f,p);
        }
        // A sparse crystal sheet, not a border. Each rail uses a different seed
        // and falloff. Only six immutable paths are replayed between size changes.
        private static final class Rime {
            private static final int[] OPACITY = {24, 43, 69, 97, 139, 191};
            private final android.graphics.Path[] shapes = new android.graphics.Path[OPACITY.length];
            final android.graphics.Path shell = new android.graphics.Path();
            final float width, height, radius;
            final boolean rtl;
            private int seed;
            private boolean upper;
            private float reach;
            private float tail;
            Rime(float w,float h,float r,boolean mirror) {
                width=w; height=h; radius=r; rtl=mirror;
                shell.addRoundRect(.5f,.5f,w-.5f,h-.5f,r-.5f,r-.5f,android.graphics.Path.Direction.CW);
                for (int i=0;i<shapes.length;i++) shapes[i]=new android.graphics.Path();
                corner(true);
                corner(false);
            }
            private float next() {
                seed=seed*1664525+1013904223;
                return (seed>>>8)/16777216f;
            }
            private float x(float d) { return upper!=rtl ? width-d : d; }
            private float y(float d) { return upper ? d : height-d; }
            private void dust(float u,float v,float size,int tone) {
                // Both corners fade out before the text, code or chevron.
                if (u>reach || v>tail || (u>10 && v>Math.min(11f,height*.22f))) return;
                shapes[tone].addCircle(x(u),y(v),size,android.graphics.Path.Direction.CW);
            }
            private void needle(float u,float v,float a,float b,float size,int tone) {
                double d=Math.sqrt(a*a+b*b);
                if (d<.2f) return;
                float px=-b*size/(float)d, py=a*size/(float)d;
                android.graphics.Path p=shapes[tone];
                p.moveTo(x(u+px),y(v+py));
                p.lineTo(x(u+a),y(v+b));
                p.lineTo(x(u-px),y(v-py));
                p.close();
            }
            private void corner(boolean top) {
                upper=top; seed=top?9846251:587293;
                reach=Math.min(width*(top?.29f:.18f),top?76f:40f);
                tail=Math.min(height*(top?.57f:.45f),top?34f:25f);
                float r=Math.min(radius,Math.min(reach,tail));
                int total=(int)((top?66:34)+reach*(top?1.6f:1.04f));
                for (int i=0;i<total;i++) {
                    float zone=next(),t=next(),depth=next()*next(),u,v,power;
                    if (zone<.45f) {
                        float a=1.571f*t;
                        float ray=r-1.0f-depth*Math.min(9.5f,r*.67f);
                        u=r-(float)Math.cos(a)*ray;v=r-(float)Math.sin(a)*ray;
                        power=.94f-depth*.74f;
                    } else if (zone<.86f) {
                        float slide=t*t;
                        u=r+(reach-r)*slide;
                        v=.8f+depth*(.98f-slide*.59f)*Math.min(10f,height*.21f);
                        power=(1-slide*.95f)*(.66f-depth*.52f);
                    } else {
                        u=.8f+depth*7.7f; v=r+(tail-r)*t;
                        power=(1-t*.9f)*(.72f-depth*.49f);
                    }
                    power*=top?1:.77f;
                    int band=Math.min(5,(int)(power*(2.5f+next()*4f)));
                    dust(u,v,.17f+next()*.39f,band);
                    if (i%5==0 && v<10.5f && u<reach-2) {
                        float a=next()*3.14159f;
                        float len=1.6f+next()*(top?5.4f:3.3f);
                        float dx=(float)Math.cos(a)*len, dy=(float)Math.sin(a)*len;
                        if (u+dx>10 && v+dy>height*.22f) dy=Math.min(dy,height*.22f-v);
                        needle(u,v,dx,dy,.17f,Math.min(3,band));
                        needle(u,v,-dx*.7f,-dy*.7f,.13f,Math.min(2,band));
                        if (band>=2) needle(u+dx*.44f,v+dy*.44f,(dx-dy)*.31f,(dy+dx)*.31f,.13f,1);
                    }
                }
                // A few glints and fine fissures meet along the rounded corner.
                int points=top?8:4;
                for (int i=0;i<points;i++) {
                    float t=(i+next()*.6f)/points;
                    float u=r*.58f+t*(reach-r*.64f);
                    float v=1.4f+next()*Math.min(5.2f,height*.1f);
                    if (u<r) v+=Math.max(0,r-(float)Math.sqrt(Math.max(0,r*r-(r-u)*(r-u))));
                    int band=(int)((top?5:4)*(1-t*.84f));
                    float size=(1.04f+next()*2.2f)*(1.12f-.53f*t);
                    for (int k=0;k<4;k++) {
                        float a=k*1.5708f+(.14f+.27f*t);
                        float len=size*(k%2==0?1.24f:.89f);
                        needle(u,v,(float)Math.cos(a)*len,(float)Math.sin(a)*len,.31f,band);
                    }
                    dust(u,v,.56f,Math.min(5,band+1));
                }
            }
            void apply(Canvas c,Paint p,int alpha) {
                p.setStyle(Paint.Style.FILL);
                for(int i=0;i<shapes.length;i++) {
                    p.setAlpha(alpha*OPACITY[i]/255);
                    c.drawPath(shapes[i],p);
                }
            }
        }
        private Rime layer;

        @Override public void draw(Canvas c) {
            if (!installed || getBounds().isEmpty()) return;
            float w=getBounds().width()/scale, h=getBounds().height()/scale;
            if (w<70 || h<34) return;
            int save=c.save();
            c.scale(scale,scale);
            p.setColor(ice);
            p.setStrokeWidth(.80f);
            p.setStrokeCap(Paint.Cap.ROUND);
            int alpha=host.isEnabled()?opacity:opacity/2;
            float radius=Math.min(.5f*h,host instanceof NebulaButton?14f:21f);
            if (layer==null || layer.width!=w || layer.height!=h || layer.rtl!=LocaleController.isRTL) {
                layer=new Rime(w,h,radius,LocaleController.isRTL);
            }
            c.clipPath(layer.shell);
            layer.apply(c,p,alpha);
            if (pulse!=0) {
                float t=(SystemClock.uptimeMillis()-pulse)/680f;
                if (t>=1 || !moving(host)) pulse=0;
                else {
                    for (int i=0;i<10;i++) {
                        float u=(t-.028f*(i%5))/.87f;
                        if (u<=0 || u>=1) continue;
                        float x=2.7f+1.5f*(i%5)+2.4f*(float)Math.sin(u*4+i);
                        x=Math.max(2.2f, Math.min(10.2f,x));
                        if ((i&1)!=0) x=w-x;
                        boolean fromTop=((i&1)!=0)!=LocaleController.isRTL;
                        float y=h*(fromTop?.25f:.60f)+(i%3-1)*2.5f
                                -5f*(float)Math.sin(u*Math.PI)+u*u*h*(fromTop?.58f:.34f);
                        p.setAlpha((int)(alpha*(1f-u*u)));
                        if (i%3==0) crystal(c,x,y,1.66f-u*.5f);
                        else c.drawCircle(x,y,.9f+(i%4)*.24f,p);
                    }
                    // Reschedule only this tiny drawable, and only for this one gesture.
                    host.postInvalidateOnAnimation(0,0,host.getWidth(),host.getHeight());
                    if (!(host instanceof NebulaButton)) invalidateSelf();
                }
            }
            c.restoreToCount(save);
        }
        @Override public void setAlpha(int a) { opacity=a; invalidateSelf(); }
        @Override public int getAlpha() { return opacity; }
        @Override public void setColorFilter(android.graphics.ColorFilter f) { p.setColorFilter(f); invalidateSelf(); }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    private static final class Option extends LinearLayout implements Checkable {
        private final NebulaSwitch control;
        private final String key;
        Option(Context c,String key,String title) {
            super(c); this.key=key;
            setGravity(Gravity.CENTER_VERTICAL);
            setOrientation(HORIZONTAL);
            setMinimumHeight(dp(56));setPadding(dp(16),dp(4),dp(10),dp(4));
            TextView label=new TextView(c);
            label.setText(title);label.setTextSize(15);label.setTextColor(NebulaTheme.of(c).onSurface());
            label.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            addView(label,new LayoutParams(0,-2,1));
            control=new NebulaSwitch(c);
            control.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            addView(control,new LayoutParams(dp(56),dp(48)));
            setContentDescription(title); setFocusable(true);setClickable(true);
            control.setChecked(prefs(c).getBoolean(key,FROST.equals(key)),false);
            setOnClickListener(v->toggle());
        }
        @Override public boolean isChecked() { return control.isChecked(); }
        @Override public void toggle() { setChecked(!isChecked()); }
        @Override public void setChecked(boolean value) {
            if (control.isChecked()==value) return;
            control.setChecked(value,moving(this));
            prefs(getContext()).edit().putBoolean(key,value).apply();
            sendAccessibilityEvent(android.view.accessibility.AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED);
        }
        @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            info.setClassName("android.widget.Switch");info.setCheckable(true);info.setChecked(isChecked());
        }
    }

    /** Only this small window uses the existing snowfall, never the settings screen or editor. */
    static final class SnowWindow extends View implements SharedPreferences.OnSharedPreferenceChangeListener {
        private final Rect visible = new Rect();
        private final android.view.ViewTreeObserver.OnScrollChangedListener scroll = this::invalidate;
        SnowWindow(Context c) { super(c); setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); }
        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            prefs(getContext()).registerOnSharedPreferenceChangeListener(this);
            getViewTreeObserver().addOnScrollChangedListener(scroll);
        }
        @Override protected void onDetachedFromWindow() {
            if (getViewTreeObserver().isAlive()) getViewTreeObserver().removeOnScrollChangedListener(scroll);
            prefs(getContext()).unregisterOnSharedPreferenceChangeListener(this);
            NebulaSnow.release(this);
            super.onDetachedFromWindow();
        }
        @Override public void onSharedPreferenceChanged(SharedPreferences p,String key) {
            if (key==null || SNOW.equals(key)) { NebulaSnow.release(this); invalidate(); }
        }
        @Override public void onWindowFocusChanged(boolean value) {
            super.onWindowFocusChanged(value); if (value) invalidate(); else NebulaSnow.release(this);
        }
        @Override protected void onDraw(Canvas canvas) {
            if (getLocalVisibleRect(visible)) NebulaSnow.sample(this,canvas);
            else NebulaSnow.release(this);
        }
    }
    public static View panel(Context c) {
        NebulaTheme theme=NebulaTheme.of(c);
        LinearLayout panel=new LinearLayout(c);panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackground(NebulaLens.control(theme.surfaceContainer(),22));
        panel.addView(new Option(c,SNOW,text("Снег","Snow")),new LinearLayout.LayoutParams(-1,-2));
        panel.addView(new Option(c,FROST,text("Иней и снежинки при нажатии","Frost and flakes on tap")),new LinearLayout.LayoutParams(-1,-2));
        FrameLayout sample=new FrameLayout(c);
        sample.setBackground(NebulaLens.control(theme.surface(),18));
        sample.setClipToOutline(true);
        sample.addView(new SnowWindow(c),new FrameLayout.LayoutParams(-1,-1));
        LinearLayout row=new LinearLayout(c);row.setGravity(Gravity.CENTER_VERTICAL);
        TextView field=new TextView(c);
        field.setText(text("Поле","Field"));field.setTextSize(15);
        field.setTextColor(theme.onSurface());
        field.setGravity(Gravity.CENTER);
        field.setBackground(new NebulaOrbitAuthView.EntryGlass(theme.isDark()));
        field.setFocusable(true);
        Trim trim=new Trim(field);
        field.setOnClickListener(v->trim.hit());
        row.addView(field,new LinearLayout.LayoutParams(0,dp(48),1));
        NebulaButton button=new NebulaButton(c,NebulaButton.STYLE_FILLED);
        button.setText(text("Нажать","Tap"));
        button.setOnClickListener(v->button.pulseWinter());
        LinearLayout.LayoutParams b=new LinearLayout.LayoutParams(0,dp(48),1);
        b.setMarginStart(dp(10));row.addView(button,b);
        FrameLayout.LayoutParams r=new FrameLayout.LayoutParams(-1,-2,Gravity.CENTER);
        r.leftMargin=r.rightMargin=dp(12);sample.addView(row,r);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(116));
        lp.leftMargin=lp.rightMargin=lp.bottomMargin=dp(10);
        panel.addView(sample,lp);
        return panel;
    }
}