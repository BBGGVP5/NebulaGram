package app.nebulagram.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.Theme;

public final class NebulaCleanupRing extends View {
    private static final int[] COLORS = {0xff559aff,0xff945bff,0xffffa72b,0xfffc5083,0xff17c18d,0xff40cbff,0xfff75b68,0xff6a86fc,0xffbc75ff,0xff88a2b9};
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final long[] sizes;
    private long total;
    private float progress, target;
    private ValueAnimator animator;

    public NebulaCleanupRing(Context context, long[] sizes) {
        super(context);
        this.sizes = sizes;
        for (long size : sizes) total += Math.max(0L, size);
        paint.setTypeface(AndroidUtilities.bold());
        paint.setTextAlign(Paint.Align.CENTER);
    }

    public void update(float next) {
        if (next <= target || Float.isNaN(next)) return;
        target = Math.min(1f, next);
        if (animator != null) animator.cancel();
        if (NebulaGlass.reduced() || !isAttachedToWindow()) {
            progress = target;
            invalidate();
            return;
        }
        animator = ValueAnimator.ofFloat(progress, target);
        animator.setDuration(220);
        animator.addUpdateListener(a -> {
            progress = (float) a.getAnimatedValue();
            invalidate();
        });
        animator.start();
    }

    @Override protected void onDetachedFromWindow() {
        if (animator != null) animator.cancel();
        progress = target;
        super.onDetachedFromWindow();
    }

    @Override protected void onDraw(Canvas canvas) {
        float mid = getWidth() / 2f, radius = mid * .87f;
        rect.set(mid-radius, mid-radius, mid+radius, mid+radius);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(mid * (.07f + .1f * (1f-progress)));
        paint.setColor(0x337f8996);
        canvas.drawOval(rect, paint);
        float start = -90f;
        for (int j=0; j<sizes.length; j++) {
            if (sizes[j] <= 0) continue;
            float sweep = 360f * sizes[j] / total * (1f-progress);
            paint.setColor(COLORS[j % COLORS.length]);
            canvas.drawArc(rect, start, sweep - Math.min(2f, sweep*.15f), false, paint);
            start += sweep;
        }
        // Telegram reports work units, not an exact byte count.
        String size = (progress < 1 ? "≈ " : "") + AndroidUtilities.formatFileSize((long) Math.ceil(total * (1d - progress)));
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Theme.getColor(Theme.key_dialogTextBlack));
        paint.setTextSize(mid*.23f);
        if (paint.measureText(size) > mid*1.35f) paint.setTextSize(paint.getTextSize()*mid*1.35f/paint.measureText(size));
        canvas.drawText(size, mid, mid-(paint.ascent()+paint.descent())*.5f, paint);
    }
}
