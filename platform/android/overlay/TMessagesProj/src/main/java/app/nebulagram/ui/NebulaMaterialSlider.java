package app.nebulagram.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.View;
import android.widget.SeekBar;

import androidx.core.graphics.ColorUtils;
import static org.telegram.messenger.AndroidUtilities.dp;

/** Keep SeekBar's own touch, keyboard, accessibility and RTL behaviour. */
final class NebulaMaterialSlider extends SeekBar {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float position = -1f, velocity;
    private long last;
    interface ValueLabel { String format(int value); }
    private final ValueLabel formatter;
    private int lastProgress = -1;
    private String label;

    NebulaMaterialSlider(Context context) { this(context, Integer::toString); }

    NebulaMaterialSlider(Context context, ValueLabel formatter) {
        super(context);
        this.formatter = formatter;
        if (NebulaExpressive.enabled()) setMinimumHeight(dp(44));
    }

    @Override protected synchronized void onMeasure(int widthSpec, int heightSpec) {
        super.onMeasure(widthSpec, heightSpec);
        if (NebulaExpressive.enabled() && getMeasuredHeight() < dp(44)) {
            setMeasuredDimension(getMeasuredWidth(), resolveSize(dp(44), heightSpec));
        }
    }

    @Override protected synchronized void onDraw(Canvas c) {
        if (!NebulaExpressive.enabled() || isIndeterminate() || getMax()<=0) {
            super.onDraw(c);
            return;
        }
        float goal = getProgress()/(float)getMax();
        long now = SystemClock.uptimeMillis();
        if (position<0 || now-last>500 || NebulaGlass.reduced() || !org.telegram.messenger.SharedConfig.animationsEnabled()) {
            position=goal;
            velocity=0;
        } else {
            float elapsed = Math.min(40, Math.max(0,now-last))*.001f;
            for(int i=0;i<4;i++) {
                float dt=elapsed*.25f;
                velocity+=((goal-position)*640f-velocity*36f)*dt;
                position+=velocity*dt;
            }
            if (Math.abs(position-goal)>.0005f || Math.abs(velocity)>.005f) postInvalidateOnAnimation();
            else { position=goal; velocity=0; }
        }
        last=now;
        NebulaTheme theme = NebulaTheme.of(getContext());
        int accent = NebulaExpressive.accent(getContext());
        int track = ColorUtils.blendARGB(theme.surfaceContainer(),accent,.19f);
        float start=Math.max(getPaddingLeft(),dp(12)), stop=getWidth()-Math.max(getPaddingRight(),dp(12));
        if (stop<=start) return;
        float y=getHeight()*.5f+(isPressed()?dp(6):0);
        float thumb=start+(stop-start)*Math.max(0,Math.min(position,1));
        float r=Math.min(dp(7),getHeight()*.16f);
        float gap=dp(4);
        int save=c.save();
        boolean rtl=getLayoutDirection()==View.LAYOUT_DIRECTION_RTL;
        if(rtl)c.scale(-1,1,(start+stop)/2,y);
        p.setColor(track);
        if(thumb+gap<stop)c.drawRoundRect(thumb+gap,y-r,stop,y+r,r,r,p);
        p.setColor(accent);
        if(thumb-gap>start)c.drawRoundRect(start,y-r,thumb-gap,y+r,r,r,p);
        int n=Math.min(12,getMax());
        for(int i=0;i<=n;i++){
            float x=start+r+(stop-start-r*2)*i/n;
            if(Math.abs(x-thumb)<gap*2)continue;
            p.setColor(x<thumb?NebulaExpressive.ink(accent):accent);
            c.drawCircle(x,y,dp(1),p);
        }
        p.setColor(accent);
        float bar=dp(isPressed()?2:1.5f);
        c.drawRoundRect(thumb-bar,y-r-dp(5),thumb+bar,y+r+dp(5),bar,bar,p);
        c.restoreToCount(save);
        if(isPressed() && getHeight()>=dp(42)){
            if (lastProgress != getProgress()) {
                lastProgress = getProgress();
                label = formatter.format(lastProgress);
            }
            p.setTextAlign(Paint.Align.CENTER);p.setTextSize(dp(10));
            float half=p.measureText(label)*.5f+dp(6);
            float x=Math.max(half,Math.min(getWidth()-half,rtl?start+stop-thumb:thumb));
            c.drawRoundRect(x-half,0,x+half,dp(15),dp(8),dp(8),p);
            p.setColor(NebulaExpressive.ink(accent));
            c.drawText(label,x,dp(11),p);
        }
    }
}
