package app.nebulagram.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ScrollView;
import org.telegram.ui.ActionBar.Theme;
import static org.telegram.messenger.AndroidUtilities.dp;

/** A detent inside the stock modal. The window owns insets, dim, entry and dismissal. */
public final class NebulaFloatingSheet extends FrameLayout {
    private final ScrollView body;
    private final Button handle;
    private final Runnable dismiss;
    private final NebulaSheetSurface glass;
    private final Theme.ResourcesProvider provider;
    private final Path mask = new Path();
    private final Rect rect = new Rect();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int slop;
    private final float density;
    private float low, high, height, open, radius, startY, lastY, startX;
    private int inset;
    private boolean dragging, horizontal, tracking, interrupted;
    private VelocityTracker tracker;
    private ValueAnimator spring;

    public NebulaFloatingSheet(Context c, ScrollView body, View anchor,
            Theme.ResourcesProvider provider, Runnable dismiss) {
        super(c);
        this.body = body;
        this.dismiss = dismiss;
        this.provider = provider;
        density = getResources().getDisplayMetrics().density;
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
        glass = NebulaSheetSurface.create(this, anchor, provider);
        handle = new Button(c);
        handle.setBackground(null);
        handle.setOnClickListener(v -> {
            float middle = Math.max(low, high * .52f);
            settle(height < middle - 1 ? middle : height < high - 1 ? high : low);
        });
        body.setClipToPadding(true);
        addView(body);
        addView(handle);
    }

    @Override protected void onMeasure(int ws, int hs) {
        int w = MeasureSpec.getSize(ws), available = MeasureSpec.getSize(hs);
        int grip = dp(36);
        body.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(Math.max(0, available - grip - dp(12)), MeasureSpec.AT_MOST));
        int full = Math.min(available, body.getMeasuredHeight() + grip + dp(12));
        if (high != full) {
            if (spring != null) spring.cancel();
            float fraction = high == 0 ? 1 : height/high;
            high = full;
            low = high < dp(260) ? high : Math.min(high, dp(176));
            height = high < dp(370) ? high : fraction >= .99f && getHeight() > 0
                    ? high : fraction < .37f ? low : high * .52f;
        }
        handle.measure(MeasureSpec.makeMeasureSpec(w,MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(grip,MeasureSpec.EXACTLY));
        setMeasuredDimension(w, full);
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        place(height);
    }
    private void place(float h) {
        height = Math.max(1, Math.min(high,h));
        open = high == low || high < dp(370) ? 0 : NebulaFlow.clamp((height-low)/(high-low));
        inset = Math.round(dp(10)*(1-open));
        int top = Math.round(high-height);
        rect.set(inset,top,getWidth()-inset,Math.max(top,getHeight()-inset));
        radius = Math.min(dp(38)*(1-open), Math.min(rect.height(),rect.width())*.5f);
        mask.rewind();
        mask.addRoundRect(rect.left, rect.top, rect.right, rect.bottom, radius, radius, Path.Direction.CW);
        int bottom = top + handle.getMeasuredHeight();
        handle.layout(0,top,getWidth(),bottom);
        handle.setEnabled(low < high);
        handle.setImportantForAccessibility(low < high ? IMPORTANT_FOR_ACCESSIBILITY_YES : IMPORTANT_FOR_ACCESSIBILITY_NO);
        if (low < high) handle.setContentDescription(height >= high-1 ? NebulaText.text("Свернуть","Collapse") : NebulaText.text("Развернуть","Expand"));
        body.layout(0,bottom,getWidth(),bottom+body.getMeasuredHeight());
        if (height < high - 1 && body.getScrollY() != 0) body.scrollTo(0,0);
        // Keep the text at its measured width, even as the side margins move.
        float contentScale = Math.max(.01f, 1-2f*inset/Math.max(1,getWidth()));
        body.setPivotY(0);
        body.setScaleX(contentScale);
        body.setScaleY(contentScale);
        body.setVerticalScrollBarEnabled(height >= high-1);
        invalidate();
    }

    @Override protected void dispatchDraw(Canvas canvas) {
        int save = canvas.save();
        canvas.clipPath(mask);
        boolean blurred = open < 1 && glass != null && glass.drawFloating(canvas,rect,radius);
        paint.setColor(Theme.getColor(Theme.key_dialogBackground,provider));
        paint.setAlpha(blurred ? Math.round(open*255) : 255);
        canvas.drawRect(rect,paint);
        super.dispatchDraw(canvas);
        paint.setColor(Theme.getColor(Theme.key_dialogTextBlack,provider));
        paint.setAlpha(80);
        float y = rect.top+dp(12), x=getWidth()*.5f;
        canvas.drawRoundRect(x-dp(19),y,x+dp(19),y+dp(5),dp(3),dp(3),paint);
        canvas.restoreToCount(save);
    }

    private void settle(float target) {
        if (spring != null) spring.cancel();
        if (target == 0) { if (dismiss != null) dismiss.run(); return; }
        if (!NebulaMenuStyle.animated()) { place(target); return; }
        float from = height;
        int style = NebulaGlass.value("flow",0);
        spring = ValueAnimator.ofFloat(0,1);
        spring.setInterpolator(new android.view.animation.LinearInterpolator());
        spring.setDuration(NebulaTransitions.scaleDuration(365));
        spring.addUpdateListener(a -> place(NebulaFlow.mix(from,target,
                NebulaFlow.response((float)a.getAnimatedValue(),style))));
        spring.start();
    }

    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        float y = e.getY();
        if (action == MotionEvent.ACTION_DOWN) {
            if (!rect.contains((int)e.getX(),(int)y)) {
                if (dismiss != null) dismiss.run();
                return true;
            }
            interrupted = spring != null && spring.isRunning();
            if (spring != null) spring.cancel();
            recycle();
            tracker = VelocityTracker.obtain();
            tracking = true;
            dragging = horizontal = false;
            startX = e.getX();
            startY = lastY = y;
        }
        if (!tracking) return super.dispatchTouchEvent(e);
        tracker.addMovement(e);
        if (action == MotionEvent.ACTION_POINTER_DOWN) horizontal = true;
        if (action == MotionEvent.ACTION_MOVE) {
            float dy = y-lastY;
            if (!dragging && Math.abs(e.getX()-startX)>slop && Math.abs(e.getX()-startX)>Math.abs(y-startY)) horizontal=true;
            if (!dragging && !horizontal && Math.abs(y-startY)>slop
                    && (height < high-1 || startY < handle.getBottom() || dy > 0 && !body.canScrollVertically(-1))) {
                dragging = true;
                MotionEvent cancel = MotionEvent.obtain(e);
                cancel.setAction(MotionEvent.ACTION_CANCEL);
                super.dispatchTouchEvent(cancel);
                cancel.recycle();
            }
            if (dragging) {
                if (height-dy > high && startY > handle.getMeasuredHeight())
                    body.scrollBy(0,Math.round(height-dy-high));
                else if (dy>0 && body.getScrollY()>0) {
                    int old = body.getScrollY();
                    body.scrollBy(0,-Math.round(dy));
                    dy = Math.max(0,dy-old);
                }
                place(height-dy);
            }
            lastY = y;
        }
        if (!dragging) super.dispatchTouchEvent(e);
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            if (tracker == null) return true;
            tracker.computeCurrentVelocity(1000);
            float velocity = action == MotionEvent.ACTION_CANCEL ? 0 : -tracker.getYVelocity();
            boolean finish = dragging || interrupted && spring != null && !spring.isRunning();
            recycle();
            if (finish) settle(NebulaFlow.snap(height,velocity,low,high,density,
                    dismiss != null && action == MotionEvent.ACTION_UP));
        }
        return true;
    }

    private void recycle() {
        if (tracker != null) tracker.recycle();
        tracker = null;
        tracking = dragging = false;
    }
    @Override protected void onDetachedFromWindow() {
        recycle();
        if (spring != null) spring.cancel();
        super.onDetachedFromWindow();
    }
}
