package app.nebulagram.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Bitmap;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.Choreographer;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.SystemClock;
import android.view.View;
import android.widget.TextView;
import org.telegram.messenger.AndroidUtilities;

/** Decorative, local artwork for sign-in. Never reads the number, URL or the clipboard. */
public final class NebulaOrbitAuthView extends View {
    private static final int PAPER = NebulaIntroArt.ICE, LIGHT = NebulaIntroArt.LIGHT, VEIL = NebulaIntroArt.VEIL;
    private static final float TAU = (float) Math.PI * 2;
    private final Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint filter = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private Bitmap joinedLinks;
    private final Path path = new Path();
    private final RectF rect = new RectF();
    private final LinearGradient pearl = new LinearGradient(75, 12, 189, 166,
            new int[]{VEIL, NebulaIntroArt.BLUE, NebulaIntroArt.DEEP}, null, Shader.TileMode.CLAMP);
    private final LinearGradient glass = new LinearGradient(83, 25, 197, 149,
            new int[]{0xff376da8,0xff214771,0xff102c50}, null, Shader.TileMode.CLAMP);
    private final boolean phone;
    private boolean dark, resumed = true, playing;
    private long epoch, since, frame;
    private final NebulaIntroArt.Air sky;
    private final LinearGradient ribbon = new LinearGradient(-48,-28,43,32,
            new int[]{PAPER,VEIL,0xff98c5f0,NebulaIntroArt.BLUE},null,Shader.TileMode.CLAMP);
    private final LinearGradient river = new LinearGradient(-46,-32,45,28,
            new int[]{PAPER,LIGHT,0xff327edc},null,Shader.TileMode.CLAMP);

    public NebulaOrbitAuthView(Context context, boolean phone, boolean dark) {
        super(context);
        this.phone = phone;
        this.dark = dark;
        this.sky = new NebulaIntroArt.Air(context,false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setFocusable(false);
    }
    static int dp(float d) { return AndroidUtilities.dp(d); }
    static boolean moving() {
        return NebulaGlass.animations() && !NebulaGlass.reduced()
                && (android.os.Build.VERSION.SDK_INT < 26 || android.animation.ValueAnimator.areAnimatorsEnabled());
    }
    // NebulaTheme owns the live Telegram colors and both pre-theme fallbacks.
    private static NebulaTheme theme() { return NebulaTheme.of(null); }
    static int accent(boolean dark) { return theme().primary(); }
    static int copy(boolean dark) {
        return NebulaIntroArt.tone(theme().onSurfaceVariant(),theme().onSurface(),.34f);
    }
    static int title(boolean dark) { return theme().onSurface(); }
    /**
     * The lens is the background of the native editable surface, not a view over the text.
     * Each shader is cached at the field's measured size. No screen captures, offscreen blur,
     * redraw timer, bitmap of user input, touch listener, or per-frame allocation.
     */
    static final class EntryGlass extends android.graphics.drawable.Drawable {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        private final RectF body = new RectF(), rim = new RectF(), inner = new RectF();
        private final boolean night;
        private final int tint, highlight, failure, base;
        private final float unit = Math.max(1f, AndroidUtilities.density);
        private LinearGradient surface, crest, edge, under;
        private android.graphics.RadialGradient flare;
        private int opacity = 255;
        private boolean invalid, editing;
        private float radius;

        EntryGlass(boolean dark) {
            night = dark;
            tint = accent(dark);
            highlight = NebulaIntroArt.tone(tint, LIGHT, .45f);
            failure = org.telegram.ui.ActionBar.Theme.getColor(org.telegram.ui.ActionBar.Theme.key_text_RedBold);
            base = theme().surfaceContainer();
        }

        boolean matches(boolean dark) {
            return night == dark && tint == accent(dark) && base == theme().surfaceContainer()
                    && failure == org.telegram.ui.ActionBar.Theme.getColor(org.telegram.ui.ActionBar.Theme.key_text_RedBold);
        }
        void state(boolean error, boolean focus) {
            if (invalid == error && editing == focus) return;
            invalid = error;
            editing = focus;
            invalidateSelf();
        }
        private int alpha(int c, int a) { return (c & 0x00ffffff) | (a << 24); }
        @Override protected void onBoundsChange(android.graphics.Rect b) {
            super.onBoundsChange(b);
            body.set(b);
            if (body.isEmpty()) return;
            float w = body.width(), h = body.height();
            float x = body.left, y = body.top;
            float border = unit * .55f;
            radius = Math.min(Math.min(w, h) * .5f, unit * 21);
            rim.set(body); rim.inset(border,border);
            inner.set(body); inner.inset(unit*1.6f,unit*1.6f);
            int sky = NebulaIntroArt.tone(base, tint, night ? .085f : .103f);
            int bed = NebulaIntroArt.tone(base, tint, night ? .040f : .036f);
            surface = new LinearGradient(x,y,x+w*.20f,y+h,
                    new int[]{alpha(sky,225), alpha(bed,210), alpha(base,218), alpha(sky,209)},
                    new float[]{0f,.4f,.79f,1f}, Shader.TileMode.CLAMP);
            crest = new LinearGradient(x,y,x,y+h,
                    new int[]{alpha(0xffffffff,night?22:142),alpha(PAPER,night?7:62),
                            alpha(PAPER,0),alpha(highlight,0),alpha(highlight,night?15:10)},
                    new float[]{0f,.10f,.37f,.75f,1f}, Shader.TileMode.CLAMP);
            flare = new android.graphics.RadialGradient(x+w*.89f,y+h*1.35f,Math.max(w*.36f,h),
                    new int[]{alpha(highlight,night?26:27),alpha(highlight,0)},null,Shader.TileMode.CLAMP);
            edge = new LinearGradient(x,y,x+w,y+h,
                    new int[]{alpha(0xffffffff,night?129:205),alpha(tint,night?82:67),alpha(tint,night?46:50),
                            alpha(tint,night?87:74),alpha(highlight,night?137:115)},
                    new float[]{0f,.14f,.5f,.82f,1f}, Shader.TileMode.CLAMP);
            under = new LinearGradient(x,y,x,y+h,
                    new int[]{alpha(0xffffffff,night?71:208),alpha(0xffffffff,0),alpha(tint,0),alpha(tint,night?52:42)},
                    new float[]{0f,.17f,.80f,1f}, Shader.TileMode.CLAMP);
        }
        private void layer(Canvas canvas, RectF b, float r, Shader shader) {
            p.setShader(shader);
            canvas.drawRoundRect(b,r,r,p);
        }
        @Override public void draw(Canvas canvas) {
            if (surface == null || body.isEmpty()) return;
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xffffffff); p.setAlpha(opacity);
            layer(canvas,body,radius,surface);
            layer(canvas,body,radius,crest);
            layer(canvas,body,radius,flare);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(.85f*unit);
            layer(canvas,inner,radius-1.6f*unit,under);
            if (invalid || editing) {
                p.setShader(null);
                p.setColor(invalid ? failure : tint);
                p.setAlpha(opacity);
                p.setStrokeWidth(unit*1.65f);
                canvas.drawRoundRect(inner,radius-1.6f*unit,radius-1.6f*unit,p);
                p.setColor(0xffffffff); p.setAlpha(opacity);
            }
            p.setStrokeWidth(unit*1.1f);
            layer(canvas,rim,radius-.55f*unit,edge);
        }
        @Override public void setAlpha(int a) { if (opacity != a) { opacity=a; invalidateSelf(); } }
        @Override public int getAlpha() { return opacity; }
        @Override public void setColorFilter(android.graphics.ColorFilter f) { p.setColorFilter(f); invalidateSelf(); }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    static GradientDrawable field(boolean dark, boolean error, boolean focused) {
        int base=theme().surfaceContainer() | 0xff000000;
        GradientDrawable shape = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{NebulaIntroArt.tone(base,accent(dark),dark?.07f:.022f),base});
        shape.setCornerRadius(dp(20));
        int stroke = error ? org.telegram.ui.ActionBar.Theme.getColor(org.telegram.ui.ActionBar.Theme.key_text_RedBold)
                : focused ? accent(dark) : NebulaIntroArt.tone(base,accent(dark),dark?.27f:.24f);
        shape.setStroke(Math.max(1,dp(focused || error ? 1.4f : 0.6f)),stroke);
        return shape;
    }
    static RippleDrawable primary(boolean dark, boolean lightGlyph) {
        int primary=accent(dark);
        if (lightGlyph && dark) primary=NebulaIntroArt.tone(NebulaIntroArt.DEEP,primary,.20f);
        int edge=NebulaIntroArt.tone(primary,lightGlyph?NebulaIntroArt.DEEP:theme().surfaceContainer(),.06f);
        GradientDrawable back = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{primary,edge});
        back.setCornerRadius(dp(20));
        return new RippleDrawable(ColorStateList.valueOf(0x35ffffff),back,null);
    }
    static void action(TextView view, boolean dark) {
        view.setBackground(primary(dark,false));view.setMinimumHeight(dp(56));
        view.setTextColor(theme().onPrimary());
    }
    View backdrop() { return sky; }
    void palette(boolean dark) { this.dark=dark; sky.refresh(); invalidate(); }
    void setVisible(boolean visible,boolean restart) {
        resumed=visible;
        if (restart) { epoch=frame=0;since=SystemClock.uptimeMillis(); }
        sync();
    }
    void detach() { resumed=false; stop(); }
    private void stop() {
        if (!playing) return;
        epoch=frame;
        playing=false;
        Choreographer.getInstance().removeFrameCallback(tick);
    }
    // One callback per actual display frame. The old 22ms repost missed every
    // other refresh at 60Hz and redrew the entire window to animate a small icon.
    private final Choreographer.FrameCallback tick = new Choreographer.FrameCallback() {
        @Override public void doFrame(long nanos) {
            if (!playing || !isShown()) { stop(); return; }
            frame=Math.max(frame,epoch+nanos/1_000_000L-since);
            invalidate();
            Choreographer.getInstance().postFrameCallback(this);
        }
    };
    private void sync() {
        if (sky==null) return;
        if (!resumed || !isAttachedToWindow() || !hasWindowFocus() || !isShown()
                || getWindowVisibility()!=VISIBLE || !moving()) stop();
        else if (!playing) {
            playing=true; since=SystemClock.uptimeMillis();
            Choreographer.getInstance().postFrameCallback(tick);
        }
        invalidate();
    }
    @Override public void onWindowFocusChanged(boolean focused) { super.onWindowFocusChanged(focused);sync(); }
    @Override protected void onWindowVisibilityChanged(int value) { super.onWindowVisibilityChanged(value);sync(); }
    @Override protected void onVisibilityChanged(View v,int value) { super.onVisibilityChanged(v,value);sync(); }
    @Override protected void onAttachedToWindow() { super.onAttachedToWindow();sync(); }
    @Override protected void onDetachedFromWindow() { stop();joinedLinks=null;super.onDetachedFromWindow(); }
    private float phase() {
        return playing ? (frame%10800)*TAU/10800f : 1.9f;
    }
    @Override protected void onMeasure(int ws,int hs) {
        int w=MeasureSpec.getSize(ws);
        float visible=getResources().getDisplayMetrics().heightPixels / Math.max(1,AndroidUtilities.density);
        int target=dp(visible<440?88:visible<650?124:178);
        setMeasuredDimension(w,resolveSize(Math.min(target,(int)(w*.67f)),hs));
    }
    private static float sin(float v) { return (float)Math.sin(v); }
    private static float cos(float v) { return (float)Math.cos(v); }
    private void ink(int color) {
        brush.setShader(null);brush.setColor(color);brush.setStyle(Paint.Style.FILL);
    }
    private void line(int color,float width) {
        ink(color);brush.setStyle(Paint.Style.STROKE);brush.setStrokeWidth(width);
        brush.setStrokeCap(Paint.Cap.ROUND);brush.setStrokeJoin(Paint.Join.ROUND);
    }
    private void dot(Canvas c,float x,float y,float r,int color) {
        ink(color);c.drawCircle(x,y,r,brush);
    }
    private void star(Canvas c,float x,float y,float r,int color) {
        path.reset();path.moveTo(x,y-r);path.quadTo(x,y,x+r*.82f,y);path.quadTo(x,y,x,y+r);
        path.quadTo(x,y,x-r*.82f,y);path.quadTo(x,y,x,y-r);path.close();ink(color);c.drawPath(path,brush);
    }
    private void pane(Canvas c,float x,float y,float w,float h,float r,Shader fill) {
        rect.set(x,y+5,x+w,y+h+5);ink(0x2805091a);c.drawRoundRect(rect,r,r,brush);
        rect.offset(0,-5);ink(0xffffffff);brush.setShader(fill);c.drawRoundRect(rect,r,r,brush);
        line(0x9cebfdff,1.08f);c.drawRoundRect(rect,r,r,brush);
        line(0x8de9fff9,1.35f);c.drawLine(x+r,y+1,x+w*.55f,y+1,brush);
    }
    @Override protected void onDraw(Canvas c) {
        float a=phase(),k=Math.min(getWidth()/306f,getHeight()/184f);
        if(k<=0)return;
        c.save();c.translate(getWidth()*.5f-153*k,getHeight()*.5f-92*k);c.scale(k,k);
        c.translate(0,2.7f*sin(a));
        c.save();c.rotate(-13+4*sin(a),153,92);
        rect.set(28,48,278,136);
        line(dark?0x66bbd6ff:0x63327edc,1.25f);c.drawOval(rect,brush);
        line(dark?LIGHT:NebulaIntroArt.DEEP,2);
        c.drawArc(rect,a*360/TAU-26,26,false,brush);
        dot(c,153+125*cos(a),92+44*sin(a),4.3f,dark?LIGHT:NebulaIntroArt.BLUE);
        c.restore();
        if(phone)drawPhone(c,a);else drawLink(c,a);
        star(c,48,63,8,dark?VEIL:NebulaIntroArt.BLUE);star(c,244,31,9,dark?LIGHT:NebulaIntroArt.DEEP);
        star(c,229,151,5,dark?PAPER:NebulaIntroArt.BLUE);
        c.restore();
    }
    private void drawPhone(Canvas c,float a) {
        c.save();c.rotate(-8+2.6f*sin(a),146,91);
        pane(c,99,15,91,149,23,pearl);
        pane(c,105,22,79,134,18,glass);
        line(0x96ffffff,4);c.drawLine(130,30,159,30,brush);
        line(0x95ffffff,3);c.drawLine(132,148,158,148,brush);
        for(int i=0;i<9;i++){
            float glint=Math.max(0,cos(a-i*TAU/9));
            glint=glint*glint*glint*glint;
            int color=NebulaIntroArt.tone(0xff617c9b,LIGHT,glint);
            dot(c,123+i%3*21,92+i/3*17,4.25f+glint,color);
        }
        c.restore();
        float y=40+4*sin(a+.8f);
        pane(c,137,y,89,44,19,glass);
        for(int i=0;i<3;i++)dot(c,163+18*i,y+22-3.5f*sin(2*a-i*.85f),4.4f,i==0?VEIL:LIGHT);
        c.save();c.translate(99,125+3*cos(a));c.rotate(-7);
        dot(c,0,0,22,0xff142e53);dot(c,0,0,19,LIGHT);
        line(0xff143552,4);c.drawLine(0,-8,0,8,brush);c.drawLine(-8,0,8,0,brush);
        c.restore();
    }
    private void coupler(Canvas c, float x, float y, float tilt, Shader shader) {
        c.save();
        c.translate(x,y);
        c.rotate(tilt);
        rect.set(-48,-24,48,24);
        c.translate(0,5);
        line(0x39124080,21);c.drawRoundRect(rect,24,24,brush);
        c.translate(0,-2);
        line(NebulaIntroArt.DEEP,19);c.drawRoundRect(rect,24,24,brush);
        c.translate(0,-3);
        line(PAPER,17);brush.setShader(shader);c.drawRoundRect(rect,24,24,brush);
        line(0x95ffffff,1.7f);
        c.drawLine(-22,-30,19,-30,brush);
        rect.set(-54,-30,6,30);
        c.drawArc(rect,-175,76,false,brush);
        c.restore();
    }
    private void drawPair(Canvas c,float left,float right,float tilt) {
        coupler(c,left,90,-tilt,ribbon);
        coupler(c,right,90,tilt,river);
        c.save();
        c.clipRect(143,46,177,88);
        coupler(c,left,90,-tilt,ribbon);
        c.restore();
    }
    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w,h,oldw,oldh);
        if (phone || w<1 || h<1) return;
        // Rasterize the immutable *joined* vector geometry once at the measured
        // device scale. The traveling packet and lock stay live. Never capture
        // the view, text field or account. Keep the memory bound under 1.2 MiB.
        float scale=Math.min(w/306f,h/184f);
        if (scale>4 || scale<.5f) { joinedLinks=null;return; }
        scale=Math.min(4,scale*1.35f);
        int bw=(int)Math.ceil(202*scale),bh=(int)Math.ceil(88*scale);
        Bitmap atlas=Bitmap.createBitmap(bw,bh,Bitmap.Config.ARGB_8888);
        Canvas image=new Canvas(atlas);
        image.scale(bw/202f,bh/88f);
        image.translate(-52,-46);
        drawPair(image,117,189,0);
        joinedLinks=atlas;
    }
    private static float arrive(float u) {
        u=Math.max(0,Math.min(1,u)); return 1-(1-u)*(1-u)*(1-u);
    }
    private void drawLink(Canvas c,float a) {
        // Two separate links dock once. A signal moves along the joined path.
        // No labels, server addresses or decorative "connected" claims.
        float joined=playing?arrive(frame/915f):1;
        float open=1-joined;
        c.save();
        c.rotate(-14+2.6f*sin(a),153,91);
        float left=117-25*open, right=189+25*open;
        float tilt=12*open;
        if (open <= 0 && joinedLinks != null) {
            rect.set(52,46,254,134);
            c.drawBitmap(joinedLinks,null,rect,filter);
        } else drawPair(c,left,right,tilt);
        float t=2*a;
        float x=153+78*sin(t);
        float y=90+18*sin(2*t);
        if (joined>.8f) {
            int alpha=Math.round(255*arrive((joined-.8f)*5));
            for(int j=3;j>=0;j--) {
                float phase=t-j*.046f;
                dot(c,153+78*sin(phase),90+18*sin(2*phase),4.3f-.62f*j,
                        (PAPER&0xffffff)|((alpha/(j+1))<<24));
            }
            dot(c,x,y,8.5f,(LIGHT&0xffffff)|((alpha/4)<<24));
        }
        c.restore();
        float seat=playing?arrive((frame-275)/630f):1;
        c.save();
        c.translate(197,126+16*(1-seat)+2*cos(a));
        c.scale(.74f+.26f*seat,.74f+.26f*seat);
        c.rotate(7);
        pane(c,-23,-22,46,44,15,glass);
        line(VEIL,3.2f);
        float up=5*(1-seat);
        rect.set(-7,-12-up,7,5-up);c.drawArc(rect,180,180,false,brush);
        c.drawLine(-7,-4-up,-7,-2,brush);
        c.drawLine(7,-4-up,7,-2,brush);
        rect.set(-11,-5,11,11);ink(PAPER);c.drawRoundRect(rect,4,4,brush);
        dot(c,0,1.9f,2.8f,NebulaIntroArt.DEEP);
        c.restore();
    }
}
