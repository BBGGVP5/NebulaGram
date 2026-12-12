package app.nebulagram.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.View;
import android.view.Choreographer;
import org.telegram.messenger.AndroidUtilities;

/**
 * Five local vector scenes on the active NebulaGram theme. The atmosphere is
 * stable; only the bounded illustration is clocked. No account data or network.
 */
public final class NebulaIntroArt extends View {
    // Sampled from design/icon/icon-rounded.png. The two trail colors are from mark.svg.
    static final int BLUE = 0xff327edc, DEEP = 0xff12418f, LIGHT = 0xff47d4e7;
    static final int ICE = 0xffeef4ff, VEIL = 0xffbbd6ff;

    static int tone(int from, int to, float k) {
        return Color.rgb(Math.round(Color.red(from) * (1-k) + Color.red(to) * k),
                Math.round(Color.green(from) * (1-k) + Color.green(to) * k),
                Math.round(Color.blue(from) * (1-k) + Color.blue(to) * k));
    }

    /** The shell is theme-owned. Two soft banks of light stay anchored through
     * swipes; the render thread can reuse this display list without sky redraws. */
    static final class Air extends View {
        private final Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        private final boolean allowSplit;
        private int surface, accent, ink;
        private RadialGradient shade;
        private RadialGradient cloud;
        Air(Context context, boolean allowSplit) {
            super(context);
            this.allowSplit = allowSplit;
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            refresh();
        }
        void refresh() {
            NebulaTheme theme = NebulaTheme.of(getContext());
            int bg = theme.surface() | 0xff000000;
            int color = theme.primary() | 0xff000000;
            if (surface == bg && accent == color && shade != null) return;
            surface = bg;
            accent = color;
            ink = theme.onSurface();
            boolean dark = Color.green(surface) < Color.green(ink);
            int blue = tone(BLUE, accent, .38f);
            int sky = tone(LIGHT, accent, .42f);
            shade = glow((blue & 0x00ffffff) | (dark ? 0x44000000 : 0x20000000));
            cloud = glow((sky & 0x00ffffff) | (dark ? 0x30000000 : 0x21000000));
            invalidate();
        }
        private void bank(Canvas c, Shader shader, float x, float y, float rx, float ry) {
            c.save();
            c.translate(x,y);
            c.scale(rx,ry);
            brush.setShader(shader);
            brush.setColor(Color.WHITE);
            c.drawCircle(0,0,1,brush);
            c.restore();
        }
        @Override protected void onDraw(Canvas c) {
            int w = getWidth(), h = getHeight();
            if (w == 0 || h == 0) return;
            c.drawColor(surface);
            boolean split = allowSplit && w >= AndroidUtilities.dp(560) && w > h * 1.32f;
            float mid = split ? (getLayoutDirection()==LAYOUT_DIRECTION_RTL ? .75f : .25f) : .5f;
            float radius = Math.min(w * (split ? .47f : .81f), h * .50f);
            float top = split ? h * .41f : Math.min(w * .47f, h * .245f);
            bank(c, shade, mid * w - radius * .36f, top * .64f, radius, radius * .90f);
            bank(c, cloud, mid * w + radius * .29f, top * 1.18f, radius * .73f, radius * .64f);
            brush.setShader(null);
            float unit = Math.min(w,h) / 400f;
            for (int i=1;i<=29;i++) {
                float x = w * mid + sin(9.86f*i) * radius * .58f;
                float y = top * (.82f + .72f*cos(15.91f*i));
                brush.setColor((ink & 0x00ffffff) | ((27+i%5*7)<<24));
                c.drawCircle(x,y,unit*(.45f+.21f*(i%4)),brush);
            }
        }
    }

    private static final float TWO_PI = (float) (Math.PI * 2);
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final RectF rect = new RectF();
    private final Path path = new Path();
    private final Typeface bold = AndroidUtilities.bold();
    private final LinearGradient pearl = new LinearGradient(63, 23, 290, 270,
            new int[]{LIGHT,BLUE,DEEP},null,Shader.TileMode.CLAMP);
    private final LinearGradient glass = new LinearGradient(39, 61, 305, 230,
            new int[]{0xfa356aa1,0xfd203e6b,0xff122e51},null,Shader.TileMode.CLAMP);
    private final Air sky;
    private int page,previous;
    private long epoch, activeSince, changed, frame;
    private boolean running, resumed, animated = true, selected;
    private float phase, opacity = 1f, entry = 1f;
    private int primary, route;
    private final Choreographer.FrameCallback tick = new Choreographer.FrameCallback() {
        @Override public void doFrame(long nanos) {
            if (!running || !isShown()) { suspend(); return; }
            frame = Math.max(frame, epoch + nanos / 1_000_000L - activeSince);
            invalidate();
            Choreographer.getInstance().postFrameCallback(this);
        }
    };
    public NebulaIntroArt(Context context) {
        super(context);
        sky = new Air(context,true);
        refreshColors();
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setOnClickListener(v -> { selected=!selected;invalidate(); });
        setFocusable(false);
    }
    void refreshColors() {
        NebulaTheme theme = NebulaTheme.of(getContext());
        boolean dark = Color.green(theme.surface()) < Color.green(theme.onSurface());
        primary = tone(theme.primary(), dark ? ICE : BLUE, .29f);
        route = dark ? LIGHT : DEEP;
        sky.refresh();
        invalidate();
    }
    View backdrop() {return sky;}
    void setForeground(boolean value) { resumed=value; sync(); }
    public void setAnimated(boolean value) {
        if (value==animated) return;
        animated=value;
        if (!value) previous=page;
        sync();
        invalidate();
    }
    public void setPage(int value) {
        int next=Math.min(4,Math.max(0,value));
        if(page!=next){previous=animated?page:next;page=next;selected=false;changed=frame;}
        invalidate();
    }
    private void suspend() {
        if (running) {
            epoch=frame;
            running=false;
            Choreographer.getInstance().removeFrameCallback(tick);
        }
    }
    private void sync() {
        if (sky==null) return;
        boolean active=animated && resumed && isAttachedToWindow() && isShown()
                && getWindowVisibility()==VISIBLE && hasWindowFocus();
        if (!active) suspend();
        else if (!running) {
            activeSince=SystemClock.uptimeMillis();
            running=true;
            Choreographer.getInstance().postFrameCallback(tick);
        }
    }
    @Override protected void onWindowVisibilityChanged(int value) {super.onWindowVisibilityChanged(value);sync();}
    @Override protected void onVisibilityChanged(View v,int value) {super.onVisibilityChanged(v,value);sync();}
    @Override public void onWindowFocusChanged(boolean value) {super.onWindowFocusChanged(value);sync();}
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();sync();}
    @Override protected void onDetachedFromWindow(){suspend();super.onDetachedFromWindow();}
    @Override protected void onMeasure(int ws,int hs){
        int w=MeasureSpec.getSize(ws);
        int target=Math.max(AndroidUtilities.dp(148),Math.min(AndroidUtilities.dp(234),Math.round(w*.73f)));
        setMeasuredDimension(w,resolveSize(target,hs));
    }

    private static float sin(float r){return (float)Math.sin(r);}
    private static float cos(float r){return (float)Math.cos(r);}
    private static float smooth(float u){u=Math.min(1,Math.max(0,u));return u*u*(3-2*u);}
    private static RadialGradient glow(int color){
        return new RadialGradient(0,0,1,new int[]{color,color&0xffffff},null,Shader.TileMode.CLAMP);
    }
    private void fill(int color) {
        p.setShader(null);p.setColor(color);p.setAlpha(Math.round(Color.alpha(color)*opacity));p.setStyle(Paint.Style.FILL);
    }
    private void pen(int color,float width) {
        fill(color);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(width);
        p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
    }
    private void dot(Canvas c,float x,float y,float r,int color){fill(color);c.drawCircle(x,y,r,p);}
    private void bar(Canvas c,float x,float y,float w,float h,float r,int color){
        fill(color);rect.set(x,y,x+w,y+h);c.drawRoundRect(rect,r,r,p);
    }
    private void pane(Canvas c,float x,float y,float w,float h,float r,Shader shader){
        bar(c,x,y+6,w,h,r,0x31020312);
        rect.set(x,y,x+w,y+h);fill(Color.WHITE);p.setShader(shader);c.drawRoundRect(rect,r,r,p);
        pen(0x76ebf8ff,1.08f);c.drawRoundRect(rect,r,r,p);
        pen(0x75ffffff,1.22f);c.drawLine(x+r,y+1,x+w*.58f,y+1,p);
    }
    private void label(Canvas c,String s,float x,float y,float size,int ink){
        fill(ink);p.setTypeface(bold);p.setTextAlign(Paint.Align.CENTER);p.setTextSize(size);c.drawText(s,x,y,p);
    }
    private void star(Canvas c,float x,float y,float r,int col){
        path.reset();path.moveTo(x,y-r);path.quadTo(x,y,x+r*.85f,y);path.quadTo(x,y,x,y+r);
        path.quadTo(x,y,x-r*.85f,y);path.quadTo(x,y,x,y-r);path.close();fill(col);c.drawPath(path,p);
    }
    @Override protected void onDraw(Canvas c) {
        int w=getWidth(),h=getHeight(); if(w<=0||h<=0)return;
        // A single continuous orbit. Do not restart the phase on a text/page change.
        phase=animated?(frame%7600L)*TWO_PI/7600f:1.34f;
        float k=Math.min(w/346f,h/286f);
        float elapsed=animated ? Math.max(0,frame-changed) : 900f;
        float turn=page>previous ? 1f : -1f;
        if(getLayoutDirection()==LAYOUT_DIRECTION_RTL)turn=-turn;
        c.save();c.translate(w*.5f-180*k,h*.5f-141*k);c.scale(k,k);
        // Keep the frame of reference, rather than sliding the card and the sky.
        float blend=previous==page?1:smooth(elapsed/540f);
        if(blend<1) {
            float out=smooth(elapsed/295f);
            if(out<1) layer(c,previous,1-out,1-.23f*out,-turn*11*out,4*out);
            float into=smooth((elapsed-78)/455f);
            if(into>0)layer(c,page,Math.min(1,into*2.7f),.80f+.20f*into,turn*10*(1-into),13*(1-into));
            float a=4*blend*(1-blend);
            opacity=a;
            pen((route&0xffffff)|0x77000000,1.8f);
            rect.set(57-26*blend,81-15*blend,303+26*blend,203+15*blend);
            c.rotate(-23,180,140);
            c.drawArc(rect,-160+turn*220*blend,70,false,p);
            opacity=1;
        } else {
            previous=page;
            layer(c,page,1,1,0,0);
        }
        c.restore();
    }
    private void layer(Canvas c,int which,float alpha,float scale,float angle,float rise) {
        opacity=alpha;
        entry=animated && which==page?smooth((frame-changed)/710f):1;
        c.save();
        c.translate(0,rise+(animated?3.2f*sin(phase):0));
        c.scale(scale,scale,180,140);
        c.rotate(angle,180,140);
        switch(which){
          case 1: design(c); break;
          case 2: privacy(c); break;
          case 3: assistant(c); break;
          case 4: link(c); break;
          default: welcome(c);
        }
        c.restore();
        opacity=1;
    }
    private void orbit(Canvas c,float angle,float radius,float height,int color,float t){
        c.save();c.rotate(angle,180,140);
        rect.set(180-radius,140-height,180+radius,140+height);
        pen((color&0xffffff)|0x67000000,1.25f);c.drawOval(rect,p);
        pen((color&0xffffff)|0xc7000000,1.9f);c.drawArc(rect,t*180f/(float)Math.PI-36,36,false,p);
        dot(c,180+radius*cos(t),140+height*sin(t),4.6f,color);c.restore();
    }
    private void welcome(Canvas c){
        float open=entry;
        if(selected)open=.78f;
        orbit(c,-29-7*sin(phase),124+42*open,56,route,phase+.48f);
        orbit(c,34+7*cos(phase),119+46*open,55,primary,-phase+.9f);
        c.save();c.translate(180,140);c.scale(.88f+.12f*open,.88f+.12f*open);c.rotate(-9+3*sin(phase));c.translate(-180,-140);
        pane(c,97,57,166,166,51,pearl);
        pen(0x4af8faff,2);rect.set(105,65,255,215);c.drawRoundRect(rect,44,44,p);
        // Same silhouette as design/icon/mark.svg.
        c.save();c.translate(79,36);c.scale(1.02f,1.02f);
        path.reset();path.moveTo(148,52);path.lineTo(96,138);path.lineTo(88,104);path.lineTo(54,96);path.close();
        pen(ICE,13);p.setStyle(Paint.Style.FILL_AND_STROKE);c.drawPath(path,p);
        path.reset();path.moveTo(44,148);path.cubicTo(58,142,70,139,82,139);pen(0xe4bbd6ff,9);c.drawPath(path,p);
        path.reset();path.moveTo(40,124);path.cubicTo(49,120,57,118,65,118);pen(0xb9bbd6ff,7);c.drawPath(path,p);
        c.restore();c.restore();
        star(c,291,66,13,ICE);star(c,60,205,10,route);star(c,261,236,7,primary);
    }

    private void rows(Canvas c,float x,float y,float shown){
        for(int i=0;i<3;i++){
            int ink=i==0?LIGHT:i==1?VEIL:0xff99cdf9;
            float top=y+42*i;
            dot(c,x+16,top+14,14,ink);
            dot(c,x+16,top+10,4.7f,0x990c2140);
            bar(c,x+8,top+16,16,6.8f,3.4f,0x990c2140);
            bar(c,x+39,top+4,62+18*(i%2),6.6f,3,0xccf0f3ff);
            bar(c,x+39,top+17,98-i*11,5.4f,2.7f,0x79cadeff);
            if(shown<1){
                int alpha=Math.round(255*(1-shown));
                bar(c,x-1,top-2,149,32,12,Color.argb(alpha,26,52,87));
                for(int d=0;d<5;d++)dot(c,x+20+12*d,top+14,3,Color.argb(alpha,193,221,248));
            }
        }
    }
    private void design(Canvas c){
        float f=selected?1:(animated?smooth(.5f-.66f*cos(phase))*entry:0);
        int color=tone(VEIL,LIGHT,f);
        c.save();c.rotate(-9,180,141);pane(c,57,51,221,182,28,glass);c.restore();
        pane(c,74,40,220,193,28,glass);
        rows(c,97,96-32*f,1);
        float y=55+129*f;
        bar(c,91,y,183,34,17,0xe8151c39);
        bar(c,96+58*f,y+4,55,26,13,color);
        for(int j=0;j<3;j++)bar(c,108+j*57,y+15,31,5,2.5f,j==Math.round(f)?0xbc161f37:0x99deebff);
        c.save();c.rotate(8,256,211);
        pane(c,191,187,129,53,26,glass);
        dot(c,218,213,12,VEIL);dot(c,256,213,12,LIGHT);dot(c,293,213,12,ICE);
        pen(ICE,1.9f);c.drawCircle(218+38*f,213,16,p);
        c.restore(); star(c,60,67,13,LIGHT);star(c,298,158,8,VEIL);
    }
    private void privacy(Canvas c){
        float visible=selected?1:(animated?1-smooth((frame-changed-310)/850f):0);
        float pulse=sin(phase);
        pane(c,55,56,222,171,29,glass);rows(c,73,81,visible);
        c.save();c.translate(247+19*(1-entry),157+4*pulse+21*(1-entry));c.rotate(-6+9*(1-entry));
        path.reset();path.moveTo(0,-65);path.lineTo(59,-40);path.lineTo(56,1);
        path.quadTo(54,44,0,72);path.quadTo(-54,44,-56,1);path.lineTo(-59,-40);path.close();
        fill(BLUE);c.drawPath(path,p);pen(0xdfd7d4ff,2);c.drawPath(path,p);
        c.scale(.91f,.91f);fill(0xff12345c);c.drawPath(path,p);
        pen(LIGHT,7);rect.set(-17,-31-visible*7,17,14-visible*7);c.drawArc(rect,180,180,false,p);
        c.drawLine(-17,-9-visible*7,-17,0,p);c.drawLine(17,-9-visible*7,17,-2-visible*7,p);
        bar(c,-29,-6,58,43,12,LIGHT);
        dot(c,0,11,5,0xff182449);bar(c,-2,10,4,13,2,0xff182449);
        c.restore();star(c,269,64,14,ICE);star(c,57,207,8,LIGHT);
    }
    private void assistant(Canvas c){
        float a=selected?.7f:phase + .36f * (1-entry);
        orbit(c,-20,146,69,VEIL,a);
        orbit(c,23,147,75,LIGHT,-a+.36f);
        c.save();c.rotate(12*sin(a),180,140);
        for(int i=0;i<6;i++){
            c.rotate(60,180,140);rect.set(155,57+16*(1-entry),205,158);
            fill(i%2==0?BLUE:LIGHT);c.drawRoundRect(rect,25,25,p);
            rect.inset(7,7);fill(0x74203e65);c.drawRoundRect(rect,24,24,p);
        }
        c.restore();
        dot(c,180,140,43,0xff142e53);pen(0x93d8ccff,1.6f);c.drawCircle(180,140,41,p);
        star(c,180,140,27+3*sin(a),ICE);
        pane(c,41,50,73,46,22,glass);label(c,"AI",77,80,20,ICE);
        pane(c,231,191,91,46,22,glass);label(c,"MCP",276,221,17,LIGHT);
        star(c,286,67,10,VEIL);star(c,84,219,8,ICE);
    }
    private void link(Canvas c){
        float t=selected?0:phase/TWO_PI;
        c.save();c.rotate(-8,91,149);
        pane(c,41,64,103,170,25,glass);bar(c,72,76,43,6,3,0x89e2ecff);
        dot(c,92,151,35,0x6a327edc);pen(VEIL,2.2f);c.drawCircle(92,151,31,p);
        pen(LIGHT,4);rect.set(78,137,106,165);c.drawArc(rect,-61,302,false,p);c.drawLine(92,132,92,146,p);
        bar(c,72,219,39,4,2,0x80e0e9ff);c.restore();
        for(int i=0;i<3;i++){
            float y=72+46*i+(i+1)*9*(1-entry);pane(c,224,y,101,39,13,glass);
            dot(c,242,y+19,4.3f,i==1?LIGHT:VEIL);
            bar(c,262,y+16,44,5,2.5f,0x94d8ddff);
        }
        path.reset();path.moveTo(140,145);path.cubicTo(174,49,183,225,222,138);
        pen(0x9078b4ef,2.4f);c.drawPath(path,p);
        for(int j=0;j<2;j++){
            float u=(t*2+.5f*j)%1f,v=1-u;
            float x=140*v*v*v+3*174*v*v*u+3*183*v*u*u+222*u*u*u;
            float y=145*v*v*v+3*49*v*v*u+3*225*v*u*u+138*u*u*u;
            dot(c,x,y,10,0x3098c5f0);dot(c,x,y,4.6f,LIGHT);
        }
        star(c,195,65,13,ICE);star(c,241,231,10,LIGHT);
    }
}
