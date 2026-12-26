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
import android.widget.EditText;
import android.text.TextWatcher;
import android.text.Editable;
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

    /** The renderer receives only a capped UTF-16 length. No draft text is stored. */
    static final class Growth {
        private float start = 1f, end = 1f;
        private long began;
        private int duration;

        static float coverage(int length) {
            float n = Math.min(16, Math.max(0, length)) / 16f;
            return (1f - n) * (1f - .55f * n);
        }

        void update(int length, long now, boolean animate) {
            float target = coverage(length);
            if (animate && target == end) return;
            start = sample(now);
            end = target;
            began = now;
            duration = !animate || start == end ? 0 : end < start ? 220 : length == 0 ? 680 : 320;
        }

        float sample(long now) {
            if (duration == 0 || now - began >= duration) return end;
            float remaining = 1f - Math.max(0L, now - began) / (float) duration;
            return end + (start - end) * remaining * remaining * remaining;
        }

        boolean running(long now) { return duration > 0 && now - began < duration; }
    }

    public static void composer(NebulaComposerStyle style, EditText editor) {
        Trim trim = new Trim(editor, true);
        style.setFieldRim(trim::paintCapsule);
        style.setReplyRim(trim::paintReplyRim);
    }

    /** ViewOverlay drawables have no touch bounds, focus, text, delegate, or accessibility node. */
    static final class Trim extends Drawable implements View.OnAttachStateChangeListener,
            View.OnLayoutChangeListener, SharedPreferences.OnSharedPreferenceChangeListener {
        private final View host;
        private final boolean composer;
        private View drawingParent;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float scale = Math.max(1f, AndroidUtilities.density);
        private boolean installed;
        private long opened, pulse;
        private int opacity = 255, ice;
        private final Growth growth = new Growth();
        private final android.graphics.Path core = new android.graphics.Path();
        private final java.util.ArrayList<EditText> fields = new java.util.ArrayList<>(2);
        private final TextWatcher watcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) { syncGrowth(true); }
        };

        void bind(View view) {
            if (view instanceof EditText) {
                EditText field = (EditText) view;
                if (fields.contains(field)) return;
                fields.add(field);
                if (installed) {
                    field.addTextChangedListener(watcher);
                    syncGrowth(false);
                }
            } else if (view instanceof ViewGroup) {
                ViewGroup group = (ViewGroup) view;
                for (int i = 0; i < group.getChildCount(); i++) bind(group.getChildAt(i));
            }
        }

        private void syncGrowth(boolean animate) {
            int length = 0;
            for (int i = 0; i < fields.size() && length < 16; i++) length += fields.get(i).length();
            if (length >= 16) pulse = 0;
            growth.update(length, SystemClock.uptimeMillis(), animate && moving(host));
            repaint();
        }

        Trim(View host) { this(host, false); }

        private Trim(View host, boolean composer) {
            this.host = host;
            this.composer = composer;
            if (host instanceof EditText) bind(host);
            host.addOnAttachStateChangeListener(this);
            if (host.isAttachedToWindow()) onViewAttachedToWindow(host);
        }
        @Override public void onViewAttachedToWindow(View v) {
            opened = SystemClock.uptimeMillis();
            prefs(v.getContext()).registerOnSharedPreferenceChangeListener(this);
            if (!composer) host.addOnLayoutChangeListener(this);
            refresh();
        }
        @Override public void onViewDetachedFromWindow(View v) {
            prefs(v.getContext()).unregisterOnSharedPreferenceChangeListener(this);
            if (!composer) host.removeOnLayoutChangeListener(this);
            clear();
            drawingParent = null;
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
                    : (dark ? 0xffebfbff : 0xff2e6ca6);
            if (!installed) {
                installed=true;
                for (EditText field : fields) field.addTextChangedListener(watcher);
                syncGrowth(false);
                setBounds(0,0,host.getWidth(),host.getHeight());
                if (!composer && !(host instanceof NebulaButton)) host.getOverlay().add(this);
            }
            repaint();
        }
        private void clear() {
            pulse=0;
            layer=null;
            if (installed) {
                installed=false;
                for (EditText field : fields) field.removeTextChangedListener(watcher);
                if (composer || host instanceof NebulaButton) repaint();
                else host.getOverlay().remove(this);
            }
        }
        private void repaint() {
            if (composer) {
                if (drawingParent != null) drawingParent.postInvalidateOnAnimation();
            } else if (host instanceof NebulaButton) host.invalidate();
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
        // The editor is symmetric across its own centreline. Cache both ends
        // together so a frame still takes at most six path draws.
        private static final class Rime {
            private static final int[] OPACITY = {43, 64, 92, 130, 176, 222};
            private final android.graphics.Path[] shapes = new android.graphics.Path[OPACITY.length];
            final android.graphics.Path shell = new android.graphics.Path();
            final float width, height, radius;
            final boolean rtl, paired;
            private int seed;
            private boolean upper;
            private float reach;
            private float tail;
            Rime(float w,float h,float r,boolean mirror,boolean paired) {
                width=w; height=h; radius=r; rtl=mirror; this.paired=paired;
                shell.addRoundRect(.5f,.5f,w-.5f,h-.5f,r-.5f,r-.5f,android.graphics.Path.Direction.CW);
                for (int i=0;i<shapes.length;i++) shapes[i]=new android.graphics.Path();
                corner(true);
                corner(false);
                if (paired) {
                    android.graphics.Matrix reflection = new android.graphics.Matrix();
                    reflection.setScale(-1f, 1f, w * .5f, 0f);
                    for (android.graphics.Path shape : shapes) {
                        shape.addPath(new android.graphics.Path(shape), reflection);
                    }
                }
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
                reach=paired ? Math.min(width*(top?.22f:.15f),top?52f:32f)
                             : Math.min(width*(top?.29f:.18f),top?76f:40f);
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
                    dust(u,v,.30f+next()*.50f,band);
                    if (i%5==0 && v<10.5f && u<reach-2) {
                        float a=next()*3.14159f;
                        float len=1.6f+next()*(top?5.4f:3.3f);
                        float dx=(float)Math.cos(a)*len, dy=(float)Math.sin(a)*len;
                        if (u+dx>10 && v+dy>height*.22f) dy=Math.min(dy,height*.22f-v);
                        needle(u,v,dx,dy,.25f,Math.min(4,band));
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
                    float size=(1.4f+next()*2.55f)*(1.12f-.53f*t);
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
        private final android.graphics.Path outline = new android.graphics.Path();
        private final android.graphics.Path fringe = new android.graphics.Path();
        private float fringeW, fringeH, fringeR;

        // Both callbacks see the same surface in a reply. Only the complete outer
        // capsule owns the ice, including while its top edge is moving.
        private void paintReplyRim(Canvas c, View parent, Rect bounds, int alpha, int visibleHeight) {
            paintSurface(c, parent, bounds, alpha);
        }

        private void paintCapsule(Canvas c, View parent, Rect bounds, int alpha, float joinedTop) {
            if (joinedTop <= 0f) paintSurface(c, parent, bounds, alpha);
        }

        private void paintSurface(Canvas c, View parent, Rect bounds, int alpha) {
            drawingParent = parent;
            if (!installed || alpha <= 0 || bounds.isEmpty()) return;
            int save = c.save();
            c.translate(bounds.left, bounds.top);
            paintTrim(c, bounds.width(), bounds.height(), alpha);
            c.restoreToCount(save);
        }

        // A narrow continuous film bridges the corner clusters. Keep it inside
        // the outer 3dp, clear of the text, preview image and action icons.
        private void prepareFringe(float w, float h, float radius) {
            if (w == fringeW && h == fringeH && radius == fringeR) return;
            fringeW = w; fringeH = h; fringeR = radius;
            outline.rewind();
            outline.addRoundRect(1f, 1f, w - 1f, h - 1f, radius - 1f, radius - 1f, android.graphics.Path.Direction.CW);
            fringe.rewind();
            for (int axis = 0; axis < 2; axis++) {
                int seed = axis == 0 ? 8943 : 6079;
                float length = axis == 0 ? w : h;
                for (float a = radius; a < length - radius; ) {
                    seed = seed * 1664525 + 1013904223;
                    float depth = 1f + ((seed >>> 16) & 255) * .006f;
                    float size = .19f + ((seed >>> 8) & 255) * .0018f;
                    float x = axis == 0 ? a : depth, y = axis == 0 ? depth : a;
                    fringe.addCircle(x, y, size, android.graphics.Path.Direction.CW);
                    fringe.addCircle(w - x, h - y, size, android.graphics.Path.Direction.CW);
                    a += .85f + (seed & 255) * .009f;
                }
            }
        }

        @Override public void draw(Canvas c) {
            if (!installed || getBounds().isEmpty()) return;
            paintTrim(c, getBounds().width(), getBounds().height(), opacity);
        }

        private void paintTrim(Canvas c, int width, int height, int opacity) {
            float w=width/scale, h=height/scale;
            if (w<70 || h<34) return;
            int save=c.save();
            c.scale(scale,scale);
            p.setColor(ice);
            p.setStrokeWidth(.80f);
            p.setStrokeCap(Paint.Cap.ROUND);
            int alpha=composer || host.isEnabled()?opacity:opacity/2;
            float radius=Math.min(.5f*h,composer ? dp(NebulaExpressive.enabled() ? NebulaExpressive.INPUT_RADIUS_DP : 22)/scale : host instanceof NebulaButton ? 14f : 21f);
            boolean paired = !fields.isEmpty();
            // Reuse both crystal clusters throughout reply and multi-line expansion.
            // Build the same four corners for a compact input, a recording and an
            // expanded reply. Clip the inner tails instead of reseeding on every resize.
            float patternH = composer ? 72f : h;
            if (layer==null || layer.width!=w || layer.height!=patternH || layer.rtl!=LocaleController.isRTL
                    || layer.paired!=paired || layer.radius!=radius) {
                layer=new Rime(w,patternH,radius,LocaleController.isRTL,paired);
            }
            if (composer) {
                prepareFringe(w,h,radius);
                c.clipPath(outline);
            } else c.clipPath(layer.shell);
            long now = SystemClock.uptimeMillis();
            if (growth.running(now)) {
                if (moving(host)) repaint();
                else syncGrowth(false);
            }
            float coverage = growth.sample(now);
            if (coverage > 0f) {
                int rim = c.save();
                if (coverage < 1f) {
                    // Advance inwards from the actual curved edge; do not scale the crystals.
                    float inset = Math.min(13f, h * .42f) * coverage;
                    core.rewind();
                    core.addRoundRect(inset, inset, w - inset, h - inset,
                            radius - inset, radius - inset, android.graphics.Path.Direction.CW);
                    if (Build.VERSION.SDK_INT >= 26) c.clipOutPath(core);
                    else c.clipPath(core, android.graphics.Region.Op.DIFFERENCE);
                }
                int strength = Math.round(alpha * (paired ? .86f : 1f) * Math.min(1f, coverage * 1.65f));
                if (composer) {
                    p.setStyle(Paint.Style.STROKE);
                    p.setAlpha(Math.round(strength * .28f));
                    c.drawPath(outline,p);
                    p.setStyle(Paint.Style.FILL);
                    p.setAlpha(Math.round(strength * .48f));
                    c.drawPath(fringe,p);
                }
                if (patternH != h) {
                    float seam = Math.min(38f, h * .55f);
                    int top = c.save();
                    c.clipRect(0f,0f,w,seam);
                    layer.apply(c,p,strength);
                    c.restoreToCount(top);
                    int bottom = c.save();
                    c.clipRect(0f,Math.max(seam, h - 34f),w,h);
                    c.translate(0f,h-patternH);
                    layer.apply(c,p,strength);
                    c.restoreToCount(bottom);
                } else layer.apply(c,p,strength);
                c.restoreToCount(rim);
            }
            if (pulse!=0) {
                float t=(SystemClock.uptimeMillis()-pulse)/680f;
                if (t>=1 || !moving(host)) pulse=0;
                else {
                    for (int i=0;i<10;i++) {
                        float u=(t-.028f*(i%5))/.87f;
                        if (u<=0 || u>=1) continue;
                        // Start across the upper edge; keep the corners clear of the static rime.
                        float x=w*(.16f+.68f*i/9f)+2.4f*(float)Math.sin(u*4f+i);
                        if (LocaleController.isRTL) x=w-x;
                        float y=2.5f+(i%3)*1.25f+h*(.38f*u+.43f*u*u);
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
            if (key==null || SNOW.equals(key) || NebulaSnow.MODE.equals(key)) { NebulaSnow.release(this); invalidate(); }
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
        panel.setBackground(NebulaSettingsStyle.control(theme.surfaceContainer(),22));
        String[] skies = {text("Ясно","Clear"),text("Снег","Snow"),text("Дождь","Rain"),text("Гроза","Storm"),text("Туман","Fog")};
        NebulaRow weather = new NebulaRow(c).title(text("Погода в чатах","Chat weather"))
                .value(skies[NebulaSnow.mode(c)]).trailing(NebulaRow.TRAIL_CHEVRON);
        weather.withClick(v -> new NebulaDialog.Builder(c).setTitle(text("Погода в чатах","Chat weather"))
                .setSelectedIndex(NebulaSnow.mode(c)).setItems(skies,(dialog,index)->{
                    prefs(c).edit().putBoolean(SNOW,index!=0).putInt(NebulaSnow.MODE,index).apply();
                    weather.value(skies[index]);
                }).show());
        panel.addView(weather,new LinearLayout.LayoutParams(-1,-2));
        panel.addView(new Option(c,FROST,text("Иней и снежинки при нажатии","Frost and flakes on tap")),new LinearLayout.LayoutParams(-1,-2));
        FrameLayout sample=new NebulaWallpaperPreview(c);
        sample.addView(new SnowWindow(c),new FrameLayout.LayoutParams(-1,-1));
        LinearLayout row=new LinearLayout(c);row.setGravity(Gravity.CENTER_VERTICAL);
        EditText field=new EditText(c);
        field.setHint(text("Сообщение","Message"));
        field.setTextSize(15);
        field.setTextColor(theme.onSurface());
        field.setHintTextColor(theme.onSurfaceVariant());
        field.setSingleLine(true);
        field.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        field.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        field.setSaveEnabled(false);
        if (Build.VERSION.SDK_INT >= 26) field.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        field.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        field.setBackground(new NebulaOrbitAuthView.EntryGlass(theme.isDark()));
        field.setPaddingRelative(dp(14),0,dp(14),0);
        Trim trim=new Trim(field);
        field.setOnClickListener(v->trim.hit());
        row.addView(field,new LinearLayout.LayoutParams(0,dp(48),1));
        NebulaButton button=new NebulaButton(c,NebulaButton.STYLE_FILLED);
        String demo = text("Пример","Demo"), erase = text("Стереть","Clear");
        button.setText(demo);
        button.setTextSize(14);
        button.setPadding(dp(6),0,dp(6),0);
        class Example implements Runnable, TextWatcher {
            final String example = text("Зимний NebulaGram", "Winter NebulaGram");
            int step;
            boolean playing, writing;
            void stop() { playing = false; field.removeCallbacks(this); }
            void clear() { stop(); field.setText(""); }
            @Override public void run() {
                if (!playing) return;
                if (!moving(field) || ++step > example.length() + 8) { clear(); return; }
                if (step <= example.length()) {
                    writing = true;
                    field.setText(example.substring(0, step));
                    writing = false;
                }
                field.postDelayed(this, 105);
            }
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                if (!writing) stop();
                button.setText(s.length() == 0 ? demo : erase);
            }
        }
        Example example = new Example();
        field.addTextChangedListener(example);
        field.setOnFocusChangeListener((v, focused) -> {
            if (focused) { example.stop(); trim.focus(); }
        });
        field.setOnEditorActionListener((v, action, event) -> {
            if (action != android.view.inputmethod.EditorInfo.IME_ACTION_DONE) return false;
            example.clear();
            AndroidUtilities.hideKeyboard(field);
            return true;
        });
        field.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) {}
            @Override public void onViewDetachedFromWindow(View v) { example.clear(); }
        });
        button.setOnClickListener(v -> {
            button.pulseWinter();
            if (field.length() != 0) { example.clear(); return; }
            field.clearFocus();
            AndroidUtilities.hideKeyboard(field);
            if (!moving(field)) { field.setText(example.example); return; }
            example.step = 0;
            example.playing = true;
            example.run();
        });
        LinearLayout.LayoutParams b=new LinearLayout.LayoutParams(dp(96),dp(48));
        b.setMarginStart(dp(10));row.addView(button,b);
        FrameLayout.LayoutParams r=new FrameLayout.LayoutParams(-1,-2,Gravity.CENTER);
        r.leftMargin=r.rightMargin=dp(12);sample.addView(row,r);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(116));
        lp.leftMargin=lp.rightMargin=lp.bottomMargin=dp(10);
        panel.addView(sample,lp);
        return panel;
    }
}