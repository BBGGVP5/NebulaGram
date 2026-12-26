package app.nebulagram.ui;

import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

import java.lang.ref.WeakReference;

/** Touch response for the glass layer. Content and hit targets keep their layout. */
public final class NebulaGlassTouch {
    private final NebulaGlassPulse pulse = new NebulaGlassPulse();
    private final Matrix matrix = new Matrix();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Shader reflection = new RadialGradient(0, 0, 1,
            new int[]{0x40ffffff, 0x1ce8faff, 0x00d3efff},
            new float[]{0f, .43f, 1f}, Shader.TileMode.CLAMP);
    private WeakReference<View> owner;
    private float x, y, amount;

    public static boolean enabled() {
        return NebulaGlass.animations() && !NebulaShapeProgress.reducedMotion();
    }

    public void update(View host, Rect bounds, float px, float py, boolean down) {
        if (owner == null || owner.get() != host) owner = new WeakReference<>(host);
        if (down) {
            x = Math.max(-1f, Math.min(1f, (px - bounds.exactCenterX()) * 2f / Math.max(1, bounds.width())));
            y = Math.max(-1f, Math.min(1f, (py - bounds.exactCenterY()) * 2f / Math.max(1, bounds.height())));
        }
        pulse.setPressed(down, SystemClock.uptimeMillis());
        host.invalidate();
    }

    public boolean pressed() { return pulse.pressed(); }

    public int begin(Canvas canvas, Rect bounds) {
        if (!pulse.visible() || !enabled()) return -1;
        amount = pulse.value(SystemClock.uptimeMillis());
        View host = owner == null ? null : owner.get();
        if (host == null || !host.isAttachedToWindow()) return -1;
        if (pulse.moving()) host.postInvalidateOnAnimation();
        if (amount <= 0f) return -1;
        float unit = Math.min(bounds.width(), bounds.height());
        float dx = unit * .025f * amount;
        int save = canvas.save();
        canvas.translate(x * dx, y * dx);
        canvas.scale(1f + dx / Math.max(1, bounds.width()), 1f + 1.6f * dx / Math.max(1, bounds.height()),
                bounds.exactCenterX(), bounds.exactCenterY());
        return save;
    }

    public Paint light(Rect bounds, int alpha) {
        float size = Math.min(bounds.width(), bounds.height()) * (.62f + .72f * amount);
        matrix.setScale(size * 1.15f, size);
        matrix.postTranslate(bounds.exactCenterX() + x * bounds.width() * .5f,
                bounds.exactCenterY() + y * bounds.height() * .5f);
        reflection.setLocalMatrix(matrix);
        paint.setShader(reflection);
        paint.setAlpha(Math.round(alpha * amount * .72f));
        return paint;
    }
}
