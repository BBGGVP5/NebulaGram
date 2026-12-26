package app.nebulagram.ui;

import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.Theme;

/** A single, interruptible selection lens over the bar's native live blur. */
public final class NebulaTabLens {
    private final View host;
    private final RectF current = new RectF(), target = new RectF(), start = new RectF(), draw = new RectF();
    private final Paint tint = new Paint(Paint.ANTI_ALIAS_FLAG), edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix gradientMatrix = new Matrix();
    private final RectF paintedBounds = new RectF(), outlineBounds = new RectF();
    private final LinearGradient highlight = new LinearGradient(0, 0, .84f, .52f,
            new int[]{0xa6ffffff, 0x20ffffff, 0x06ffffff, 0x5affffff, 0x26ffffff},
            new float[]{0, .24f, .56f, .90f, 1}, Shader.TileMode.CLAMP);
    private ValueAnimator animation;
    private boolean initialized, pressed;
    private float stretch, bubble, pressure, direction;
    private float finger, drift;
    private long lastMove;
    private ValueAnimator settle;

    // Integrate pointer samples, never redraw intervals: identical motion at
    // 60/120 Hz and no extra stretch during an unrelated invalidation.
    public void track(float x, long millis) {
        if (!pressed || !animated()) return;
        long elapsed = millis - lastMove;
        if (lastMove != 0 && elapsed > 0 && elapsed < 100) {
            float velocity = (x - finger) * 32f / (elapsed * AndroidUtilities.dpf2(48));
            float follow = 1f - (float) Math.exp(-elapsed / 26.0);
            drift += (Math.max(-1f, Math.min(1f, velocity)) - drift) * follow;
        }
        finger = x;
        lastMove = millis;
        if (Math.abs(drift) > .001f) {
            if (settle == null) {
                settle = ValueAnimator.ofFloat(1, 0);
                settle.setDuration(210);
                settle.setInterpolator(new android.view.animation.LinearInterpolator());
                settle.addUpdateListener(a -> {
                    float k = (float) a.getAnimatedValue();
                    drift = releaseDrift * k * k;
                    host.invalidate();
                });
            }
            settle.cancel();
            releaseDrift = drift;
            settle.start();
        } else if (settle != null) {
            settle.cancel();
            drift = 0f;
            host.invalidate();
        }
    }

    private float releaseDrift;

    // Unit step of an underdamped spring with zero starting velocity.
    private static float spring(float t) {
        if (t >= 1f) return 1f;
        return 1f - (float) (Math.exp(-7.5 * t) * (Math.cos(8 * t) + .9375 * Math.sin(8 * t)));
    }
    private ValueAnimator pulse, pressAnimation;

    public NebulaTabLens(View host) {
        this.host = host;
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeWidth(AndroidUtilities.dpf2(.65f));
        edge.setShader(highlight);
        host.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View view) { }
            @Override public void onViewDetachedFromWindow(View view) { reset(); }
        });
    }

    public void draw(Canvas canvas, float left, float top, float right, float bottom, int accent) {
        if (right <= left || bottom <= top) return;
        if (!initialized || !animated()) {
            if (animation != null) { animation.cancel(); animation = null; }
            stretch = 0;
            if (!animated()) stopFeedback();
            target.set(left, top, right, bottom);
            current.set(target);
            initialized = true;
        } else if (Math.abs(target.left - left) > .5f || Math.abs(target.right - right) > .5f
                || Math.abs(target.top - top) > .5f || Math.abs(target.bottom - bottom) > .5f) {
            if (animation != null) animation.cancel();
            start.set(current);
            // Retarget the shape actually on screen, including its stretch.
            // Rapid taps must not snap back to the undeformed logical rectangle.
            start.inset(-stretch, stretch * .24f);
            current.set(start);
            stretch = 0;
            target.set(left, top, right, bottom);
            final float travel = Math.abs(target.centerX() - start.centerX());
            final float bulge = Math.min(Math.min(start.width(), target.width()) * .23f, travel * .18f);
            final float sign = Math.signum(target.centerX() - start.centerX());
            animation = ValueAnimator.ofFloat(0, 1);
            animation.setDuration(445);
            animation.setInterpolator(new android.view.animation.LinearInterpolator());
            animation.addUpdateListener(a -> {
                float time = (float) a.getAnimatedValue();
                float p = spring(time);
                current.set(mix(start.left, target.left, p), mix(start.top, target.top, p),
                        mix(start.right, target.right, p), mix(start.bottom, target.bottom, p));
                // Leading edge pulls ahead, then the trailing edge catches up.
                float pull = time >= 1f ? 0f : (float) (Math.sin(10 * time) * Math.exp(-5 * time) * 1.95);
                stretch = pull * bulge;
                direction = sign * pull;
                host.invalidate();
            });
            animation.start();
        }
        draw.set(current);
        draw.inset(-stretch, stretch * .24f);
        paint(canvas, draw, accent);
    }

    public void drawDrag(Canvas canvas, float left, float top, float right, float bottom, int accent) {
        if (!animated()) stopFeedback();
        if (animation != null) { animation.cancel(); animation = null; }
        stretch = direction = 0;
        current.set(left, top, right, bottom); target.set(current); initialized = true;
        draw.set(current);
        paint(canvas, draw, accent);
    }

    private void paint(Canvas canvas, RectF bounds, int accent) {
        float pull = Math.min(bounds.width() * .14f, AndroidUtilities.dpf2(13)) * drift;
        bounds.inset(-bounds.width() * (pressure * .034f + bubble * .07f),
                bounds.height() * (-pressure * .028f + bubble * .08f + Math.abs(drift) * .056f));
        // Keep the leading edge under the finger and draw out the trailing side.
        bounds.left -= Math.max(0f, pull);
        bounds.right -= Math.min(0f, pull);
        // Limit overshoot to the inside of the glass capsule, including compact bars.
        bounds.left = Math.max(host.getPaddingLeft(), bounds.left);
        bounds.right = Math.min(host.getWidth() - host.getPaddingRight(), bounds.right);
        bounds.top = Math.max(0, bounds.top);
        bounds.bottom = Math.min(host.getHeight(), bounds.bottom);
        if (bounds.isEmpty()) return;
        paintedBounds.set(bounds);
        float radius = Math.min(bounds.width(), bounds.height()) * .5f;
        tint.setColor(Theme.multAlpha(accent, (Theme.isCurrentThemeDark() ? .16f : .11f) + .07f * pressure));
        canvas.drawRoundRect(bounds, radius, radius, tint);
        tint.setColor(Theme.isCurrentThemeDark() ? 0x0fffffff : 0x32ffffff);
        canvas.drawRoundRect(bounds, radius, radius, tint);
        if (NebulaGlass.highlights()) {
            float travel = Math.max(-1f, Math.min(1f, drift + direction));
            gradientMatrix.setScale(bounds.width(), bounds.height());
            gradientMatrix.postTranslate(bounds.left + travel * bounds.width() * .24f, bounds.top);
            highlight.setLocalMatrix(gradientMatrix);
            float inset = edge.getStrokeWidth() * .5f;
            bounds.inset(inset, inset);
            canvas.drawRoundRect(bounds, radius, radius, edge);
        }
    }

    public void pulse() {
        if (!animated()) { stopFeedback(); return; }
        if (pulse != null) pulse.cancel();
        pulse = ValueAnimator.ofFloat(0, 1);
        pulse.setDuration(380);
        pulse.setInterpolator(new android.view.animation.LinearInterpolator());
        pulse.addUpdateListener(a -> {
            float t = (float) a.getAnimatedValue();
            bubble = (float) (Math.sin(t * Math.PI * 2) * Math.exp(-2.6 * t) * (1 - t));
            host.invalidate();
        });
        pulse.start();
    }

    public void drawOutline(Canvas canvas, Paint outline) {
        if (paintedBounds.isEmpty()) return;
        outlineBounds.set(paintedBounds);
        outlineBounds.inset(outline.getStrokeWidth() / 2f, outline.getStrokeWidth() / 2f);
        float radius = Math.min(outlineBounds.width(), outlineBounds.height()) / 2f;
        canvas.drawRoundRect(outlineBounds, radius, radius, outline);
    }

    public void setPressed(boolean pressed) {
        if (this.pressed == pressed) return;
        this.pressed = pressed;
        lastMove = 0;
        if (!animated()) { stopFeedback(); host.invalidate(); return; }
        if (pressAnimation != null) pressAnimation.cancel();
        if (pressed && pulse != null) { pulse.cancel(); bubble = 0; }
        float startPressure = pressure;
        pressAnimation = ValueAnimator.ofFloat(0, 1);
        pressAnimation.setDuration(pressed ? 275 : 420);
        pressAnimation.setInterpolator(new android.view.animation.LinearInterpolator());
        pressAnimation.addUpdateListener(a -> {
            pressure = mix(startPressure, pressed ? 1f : 0f, spring((float) a.getAnimatedValue()));
            host.invalidate();
        });
        pressAnimation.start();
    }

    public void reset() {
        stopFeedback(); pressed = false;
        if (animation != null) { animation.cancel(); animation = null; }
        initialized = false;
        stretch = 0;
        paintedBounds.setEmpty();
    }

    private boolean animated() {
        return NebulaGlass.animations() && !NebulaGlass.reduced()
            && (android.os.Build.VERSION.SDK_INT < 26 || ValueAnimator.areAnimatorsEnabled());
    }
    private void stopFeedback() {
        if (settle != null) { settle.cancel(); settle = null; }
        lastMove = 0;
        drift = direction = 0f;
        if (pulse != null) { pulse.cancel(); pulse = null; }
        bubble = 0;
        if (pressAnimation != null) { pressAnimation.cancel(); pressAnimation = null; }
        pressure = 0;
    }

    private static float mix(float a, float b, float p) { return a + (b - a) * p; }
}
