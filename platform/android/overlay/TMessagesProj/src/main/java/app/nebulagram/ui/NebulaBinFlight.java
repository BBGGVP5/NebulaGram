package app.nebulagram.ui;

import android.animation.*;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.animation.LinearInterpolator;
import java.util.WeakHashMap;
import org.telegram.ui.Cells.ChatMessageCell;
import static org.telegram.messenger.AndroidUtilities.dp;

/** Live row only: never retain a screenshot of a deleted message. */
final class NebulaBinFlight extends Drawable implements View.OnAttachStateChangeListener {
    private static final WeakHashMap<View,NebulaBinFlight> bins = new WeakHashMap<>();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float phase;
    private int flights;
    private boolean preview;
    private ValueAnimator fade;

    static ValueAnimator create(View row, float cx, float cy) {
        if (!(row.getParent() instanceof View) || !row.isAttachedToWindow() || NebulaShapeProgress.reducedMotion()) return null;
        View list = (View) row.getParent();
        if (list.getHeight() <= 0 || list.getWidth() <= 0) return null;
        boolean sample = !(row instanceof ChatMessageCell);
        float ax = row.getTranslationX(), ay = row.getTranslationY(), rotation = row.getRotation();
        float sx = row.getScaleX(), sy = row.getScaleY(), alpha = row.getAlpha();
        float endX = list.getWidth()*.5f + list.getScrollX() - row.getLeft() - row.getPivotX();
        float endY = list.getHeight() - dp(sample ? 18 : 36) + list.getScrollY() - row.getTop() - row.getPivotY();
        ValueAnimator flight = ValueAnimator.ofFloat(0,1);
        flight.setDuration(485);
        flight.setInterpolator(new LinearInterpolator());
        flight.addListener(new AnimatorListenerAdapter() {
            NebulaBinFlight bin;
            boolean cancelled;
            @Override public void onAnimationStart(Animator a) {
                bin = bins.get(list);
                if (bin == null) {
                    bin = new NebulaBinFlight(); bins.put(list,bin);
                    bin.preview = sample;
                    bin.setBounds(0,0,list.getWidth(),list.getHeight());
                    list.getOverlay().add(bin); list.addOnAttachStateChangeListener(bin);
                }
                if (bin.fade != null) bin.fade.cancel();
                bin.flights++; bin.phase = 0; bin.invalidateSelf();
            }
            @Override public void onAnimationCancel(Animator a) { cancelled=true; }
            @Override public void onAnimationEnd(Animator a) {
                row.setRotation(rotation); row.setTranslationX(ax); row.setTranslationY(ay);
                row.setScaleX(sx); row.setScaleY(sy); row.setAlpha(alpha);
                if (bin != null && --bin.flights == 0 && bins.get(list)==bin) {
                    if (cancelled) bin.remove(list); else bin.finish(list);
                }
            }
        });
        flight.addUpdateListener(a -> {
            float t = a.getAnimatedFraction(), p=t*t*(3-2*t), k=1-p;
            row.setRotation(rotation - 11*(float)Math.sin(Math.PI*t));
            row.setScaleX(sx*k); row.setScaleY(sy*k);
            row.setTranslationX(ax*k + endX*p - dp(sample?8:34)*4*p*k);
            row.setTranslationY(ay*k + endY*p - dp(sample?5:28)*4*p*k);
            row.setAlpha(alpha*(1-t*t*t*t));
        });
        return flight;
    }
    private void finish(View host) {
        fade=ValueAnimator.ofFloat(0,1); fade.setDuration(preview?260:1800);
        fade.setInterpolator(new LinearInterpolator());
        fade.addUpdateListener(a -> {phase=a.getAnimatedFraction();invalidateSelf();});
        fade.addListener(new AnimatorListenerAdapter(){
            @Override public void onAnimationEnd(Animator a){if(fade==a)remove(host);}
        });
        fade.start();
    }
    private void remove(View host) {
        ValueAnimator old=fade; fade=null; if(old!=null)old.cancel();
        host.removeOnAttachStateChangeListener(this);host.getOverlay().remove(this);
        if(bins.get(host)==this)bins.remove(host);
    }
    @Override public void onViewDetachedFromWindow(View view){remove(view);}
    @Override public void onViewAttachedToWindow(View view){}
    @Override public void draw(Canvas c) {
        float x=getBounds().width()*.5f, y=getBounds().height()-dp(preview?18:36);
        float p=preview?0:Math.min(1,phase*8), r=dp(preview?15:20);
        int alpha=(int)(255*Math.min(1,5*(1-phase)));
        String text=NebulaText.text("Сообщение удалено","Message deleted");
        paint.setTextSize(dp(14));float w=Math.min(getBounds().width()*.46f,r+p*(paint.measureText(text)*.5f+dp(12)));
        paint.setStyle(Paint.Style.FILL);paint.setColor(0xff332745);paint.setAlpha(alpha*9/10);
        c.drawRoundRect(x-w,y-r,x+w,y+r,r,r,paint);
        x-=w-r;paint.setColor(Color.WHITE);paint.setAlpha(alpha);paint.setStrokeWidth(dp(1.6f));paint.setStyle(Paint.Style.STROKE);
        if(p<.65f){
            c.drawRoundRect(x-dp(5),y-dp(3),x+dp(5),y+dp(7),dp(2),dp(2),paint);
            c.drawLine(x-dp(7),y-dp(6),x+dp(7),y-dp(6),paint);c.drawLine(x-dp(2),y-dp(8),x+dp(2),y-dp(8),paint);
        }else{
            c.drawArc(x-dp(8),y-dp(8),x+dp(8),y+dp(8),-90,360*(1-phase),false,paint);
            paint.setStyle(Paint.Style.FILL);paint.setAlpha((int)(alpha*(p-.65f)/.35f));c.drawText(text,x+r,y+dp(5),paint);
        }
    }
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    @Override public void setAlpha(int value){}
    @Override public void setColorFilter(ColorFilter value){}
}
