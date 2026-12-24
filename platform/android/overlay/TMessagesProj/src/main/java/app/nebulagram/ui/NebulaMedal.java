package app.nebulagram.ui;

import android.animation.*;
import android.content.Context;
import android.graphics.*;
import android.view.*;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import static org.telegram.messenger.AndroidUtilities.dp;

/** A medal, its celebration and the floating profile shortcut share one painter. */
public final class NebulaMedal extends View {
    private final String glyph;
    private final boolean won, animate;
    private final Paint brush=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path ribbon=new Path();
    private float time=1;
    private ValueAnimator clock;
    private boolean bubble, fly;
    private Shader gold, glass;
    private float radius;
    NebulaMedal(Context context,String glyph,boolean won,boolean animate){
        super(context);this.glyph=glyph;this.won=won;this.animate=animate;
        brush.setTextAlign(Paint.Align.CENTER);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    @Override protected void onSizeChanged(int w,int h,int ow,int oh){
        radius=Math.min(w,h)*(bubble?.22f:fly?.115f:animate?.31f:.38f);
        if(radius<=0)return;
        float r=radius;
        gold=new LinearGradient(-r,-r,r,r,won?new int[]{0xffffe692,0xffff912e,0xffd45618}:new int[]{0xff626375,0xff393a47,0xff262332},null,Shader.TileMode.CLAMP);
        glass=new RadialGradient(-.6f*r,-.7f*r,3*r,new int[]{0x9bb9a4ff,0x5d6338aa,0xdbad75fa},null,Shader.TileMode.CLAMP);
        ribbon.reset();ribbon.moveTo(-.83f*r,-1.6f*r);ribbon.lineTo(-.38f*r,-1.6f*r);ribbon.lineTo(0,-.8f*r);ribbon.lineTo(.38f*r,-1.6f*r);ribbon.lineTo(.83f*r,-1.6f*r);ribbon.lineTo(.22f*r,-.5f*r);ribbon.lineTo(-.22f*r,-.5f*r);ribbon.close();
    }
    @Override protected void onAttachedToWindow(){
        super.onAttachedToWindow();
        if(follow!=null)getViewTreeObserver().addOnPreDrawListener(follow);
        if(!animate||NebulaShapeProgress.reducedMotion())return;
        time=0;clock=ValueAnimator.ofFloat(0,1);clock.setDuration(bubble?3600:fly?1220:1040);
        clock.setInterpolator(new LinearInterpolator());
        if(bubble)clock.setRepeatCount(ValueAnimator.INFINITE);
        clock.addUpdateListener(a->{time=a.getAnimatedFraction();invalidate();});clock.start();
    }
    private ViewTreeObserver.OnPreDrawListener follow;
    @Override protected void onDetachedFromWindow(){
        if(clock!=null){clock.cancel();clock=null;}
        if(follow!=null&&getViewTreeObserver().isAlive())getViewTreeObserver().removeOnPreDrawListener(follow);
        animate().cancel();setEnabled(true);setScaleX(1);setScaleY(1);setRotation(0);
        super.onDetachedFromWindow();
    }
    @Override protected void onDraw(Canvas c){
        float r=radius;if(r<=0)return;
        float t=time, wave=(float)Math.sin(t*2*Math.PI);
        c.save();c.translate(getWidth()*.5f,getHeight()*.5f);
        if(bubble){
            c.translate(0,wave*r*.18f);c.rotate(wave*14);
            c.save();c.scale(1+wave*.13f,1-wave*.1f);
            brush.setShader(glass);c.drawCircle(0,0,r*1.92f,brush);brush.setShader(null);
            brush.setColor(0xbbebddff);brush.setStrokeWidth(dp(1));brush.setStyle(Paint.Style.STROKE);c.drawCircle(0,0,r*1.92f,brush);
            brush.setStrokeWidth(dp(2));c.drawArc(-1.61f*r,-1.61f*r,1.61f*r,1.61f*r,211,47,false,brush);brush.setStyle(Paint.Style.FILL);c.restore();
        }else if(animate){
            float p=Math.min(1,t*2.2f), k=p-1, scale=1+2.7f*k*k*k+1.7f*k*k;
            if(fly){float f=Math.max(0,(t-.5f)*2);c.translate(-getWidth()*.29f*f*f,-getHeight()*.21f*f);scale*=1-f;}
            if(won && t<1){
                for(int i=0;i<24;i++){
                    c.save();c.rotate(15*i+70*t);brush.setColor(i%2==0?0xffffa331:0xff916bff);brush.setAlpha((int)(255*(1-t)));
                    float d=r*(.6f+t*(.8f+i%4*.2f));c.drawRect(-r*.04f,d,r*.04f,d+r*.11f,brush);c.restore();
                }
            }
            c.scale(scale,scale);c.rotate(-32*(1-p));
        }
        if(fly){brush.setColor(0xff6848ed);c.drawPath(ribbon,brush);}
        brush.setColor(won?0xffffca69:0xff7657e9);c.drawCircle(0,0,r,brush);
        brush.setShader(gold);c.drawCircle(0,0,.91f*r,brush);brush.setShader(null);
        brush.setColor(0x80ffffff);c.drawOval(-.55f*r,-.78f*r,.15f*r,-.64f*r,brush);
        brush.setTextSize(r);brush.setColor(won?Color.WHITE:0x85ffffff);c.drawText(glyph,0,-(brush.ascent()+brush.descent())/2,brush);
        c.restore();
    }
    static void celebrate(ViewGroup host,String icon){
        host.post(()->{
            if(!host.isAttachedToWindow()||host.getWidth()==0)return;
            NebulaMedal v=new NebulaMedal(host.getContext(),icon,true,true);v.fly=true;
            v.layout(0,0,host.getWidth(),host.getHeight());host.getOverlay().add(v);
            host.postDelayed(()->host.getOverlay().remove(v),1260);
        });
    }
    public static void attach(FrameLayout host,View avatar,java.util.function.BooleanSupplier visible,Runnable open){
        NebulaMedal v=new NebulaMedal(host.getContext(),"🏆",true,true);v.bubble=true;
        v.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        v.setContentDescription(NebulaText.text("Достижения","Achievements"));
        v.setOnClickListener(view->{
            if(NebulaShapeProgress.reducedMotion()){open.run();return;}
            view.setEnabled(false);
            view.animate().scaleX(1.7f).scaleY(1.5f).rotation(18).translationYBy(dp(36)).setDuration(230).withEndAction(()->{
                view.setScaleX(1);view.setScaleY(1);view.setRotation(0);view.setEnabled(true);
                if(view.isAttachedToWindow()&&visible.getAsBoolean())open.run();
            }).start();
        });
        v.follow=new ViewTreeObserver.OnPreDrawListener(){
            @Override public boolean onPreDraw(){
                if(!v.isEnabled())return true;
                float right=avatar.getX()+avatar.getWidth()*avatar.getScaleX();
                float y=avatar.getY()+avatar.getHeight()*avatar.getScaleY()*.5f-dp(24);
                float x=right+dp(5);
                if(x+dp(48)>host.getWidth())x=avatar.getX()-dp(53);
                boolean show=visible.getAsBoolean()&&avatar.isShown()&&x>=0&&y>=dp(42)&&avatar.getAlpha()>.9f;
                v.setVisibility(show?VISIBLE:INVISIBLE);
                if(show){v.setX(x);v.setY(y);}
                if(v.clock!=null&&v.clock.isPaused()==show){if(show)v.clock.resume();else v.clock.pause();}
                return true;
            }
        };
        host.addView(v,new FrameLayout.LayoutParams(dp(48),dp(48),Gravity.TOP|Gravity.LEFT));
    }
}
