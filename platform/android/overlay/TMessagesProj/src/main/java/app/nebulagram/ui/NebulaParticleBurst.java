package app.nebulagram.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.view.View;

import static org.telegram.messenger.AndroidUtilities.dpf2;

/** A short-lived, content-free overlay. No view snapshots, text spans or bitmap allocations. */
final class NebulaParticleBurst extends Drawable implements View.OnAttachStateChangeListener {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final ValueAnimator clock = ValueAnimator.ofFloat(0f, 1f);
    private final View host;
    private static final int MESSAGE = 3;
    private float left, top, width, height, phase;
    private int count, style;

    NebulaParticleBurst(View host) {
        this.host = host;
        paint.setStrokeCap(Paint.Cap.ROUND);
        clock.setInterpolator(new android.view.animation.LinearInterpolator());
        clock.addUpdateListener(a -> invalidateSelf());
        clock.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animator) {
                host.getOverlay().remove(NebulaParticleBurst.this);
                host.removeOnAttachStateChangeListener(NebulaParticleBurst.this);
            }
        });
    }

    void cancel() { clock.cancel(); }

    void caret(float x, float y, float halfHeight, int shape, int amount, int duration, int color) {
        start(x, y, 0, halfHeight, Math.max(0, Math.min(2, shape)),
                Math.max(1, Math.min(20, amount)), Math.max(200, Math.min(600, duration + 80)), color);
    }

    boolean bubble(float left, float top, float right, float bottom, int color) {
        if (right <= left || bottom <= top) return false;
        return start(left, top, right - left, bottom - top, MESSAGE, 48, 480, color);
    }

    private boolean start(float x, float y, float w, float h, int shape, int amount, int duration, int color) {
        cancel();
        if (!host.isAttachedToWindow() || !host.isShown() || NebulaShapeProgress.reducedMotion()) return false;
        left = x;
        top = y;
        width = w;
        height = h;
        style = shape;
        count = amount;
        phase = (android.os.SystemClock.uptimeMillis() % 1000L) * .00628f;
        paint.setColor(color);
        setBounds(0, 0, host.getWidth(), host.getHeight());
        host.addOnAttachStateChangeListener(this);
        host.getOverlay().add(this);
        clock.setDuration(duration);
        clock.start();
        return true;
    }

    @Override public void draw(Canvas canvas) {
        float t = clock.getAnimatedFraction();
        float travel = t * (2 - t);
        paint.setAlpha(Math.round(225f * (1f - t * t)));
        float size = dpf2(1.95f - t * 1.4f);
        paint.setStrokeWidth(size);
        for (int i = 0; i < count; i++) {
            float angle = phase + 2.4f * i;
            float dx = (float) Math.cos(angle), dy = (float) Math.sin(angle);
            float x, y;
            if (style == MESSAGE) {
                x = left + width * ((i * 17 + 3) % 49) / 49f + dx * dpf2(22 * travel);
                y = top + height * ((i * 31 + 5) % 53) / 53f + (dy - 1.2f) * dpf2(20 * travel);
            } else {
                x = left + dx * dpf2(3 + 16 * travel);
                y = top + dy * height * (.55f + .55f * travel) - dpf2(6 * travel);
            }
            if (style == 2) {
                canvas.drawLine(x, y, x + dx * size * 3, y + dy * size * 3, paint);
            } else if (style == 0) {
                canvas.drawRoundRect(x - size, y - size, x + size, y + size, size * .2f, size * .2f, paint);
            } else {
                canvas.drawCircle(x, y, size * (.55f + .2f * (i % 3)), paint);
            }
        }
    }

    @Override public void onViewAttachedToWindow(View view) {}
    @Override public void onViewDetachedFromWindow(View view) { cancel(); }
    @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
    @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
