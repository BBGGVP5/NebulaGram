package app.nebulagram.ui;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

import org.telegram.messenger.AndroidUtilities;

/** A touch-lit inner lens. Only the light and its rim stretch; labels and hit areas never do. */
final class NebulaPressGlass {
    private static final long SETTLE_MS = 320, RISE_MS = 88;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Matrix transform = new Matrix();
    // Stable hit and focus masks use the same inset and corner as the settled lens.
    static int insetPx() { return Math.round(AndroidUtilities.dpf2(3f)); }
    static int radiusPx() { return NebulaShape.radius(18); }

    private final float margin = insetPx();
    private final float hairline = Math.max(1f, AndroidUtilities.dpf2(.8f));
    private final float corner = radiusPx();
    private Shader refraction, rim;
    private int accent;
    private boolean dark;
    private long started = -1, released = -1;
    private float pivotX, pivotY, initial;

    static boolean enabled() {
        return NebulaGlass.animations() && NebulaGlass.highlights() && !NebulaShapeProgress.reducedMotion();
    }

    private static float pivot(float x, int size) {
        if (x < 0f || size <= 0) return 0f;
        return Math.max(-1f, Math.min(1f, x * 2f / size - 1f));
    }

    void press(float x, float y, int width, int height, int color, boolean dark, long now) {
        // A second tap takes over the current illumination instead of flashing back to zero.
        initial = started < 0 ? 0f : intensity(now);
        started = now;
        released = -1;
        pivotX = pivot(x, width);
        pivotY = pivot(y, height);
        if (refraction == null || this.dark != dark || accent != color) {
            this.dark = dark;
            accent = color;
            int rgb = color & 0x00ffffff;
            refraction = new RadialGradient(0f, 0f, 1f,
                    new int[]{(dark ? 0x20ffffff : 0x80ffffff), 0x16000000 | rgb, 0x06000000 | rgb},
                    new float[]{0f, .52f, 1f}, Shader.TileMode.CLAMP);
            rim = new LinearGradient(0f, 0f, .7f, .83f,
                    new int[]{(dark ? 0x83ffffff : Color.WHITE), 0x34000000 | rgb,
                            0x10000000 | rgb, (dark ? 0x51ffffff : 0xe6ffffff)},
                    new float[]{0f, .29f, .62f, 1f}, Shader.TileMode.CLAMP);
        }
    }

    void release(long now) {
        // Android may dispatch down/up in the same frame inside a ScrollView.
        if (started >= 0 && released < 0) released = Math.max(started + RISE_MS, now);
    }

    private float intensity(long now) {
        float rise = Math.min(1f, Math.max(0f, (now - started) / (float) RISE_MS));
        if (released < 0 || now < released) return 1f - (1f - initial) * (1f - rise) * (1f - rise);
        float t = Math.min(1f, (now - released) / (float) SETTLE_MS);
        return 1f - t * t * (3f - 2f * t);
    }

    /** Return true only while a frame is needed. A held press settles without a running animator. */
    boolean draw(Canvas canvas, int width, int height, long now) {
        if (started < 0) return false;
        if (!enabled() || (released >= 0 && now - released >= SETTLE_MS)
                || width <= 4f * margin || height <= 4f * margin) {
            started = -1;
            return false;
        }

        float t = Math.min(1f, Math.max(0f, (now - started) / (float) SETTLE_MS));
        float a = intensity(now);
        // As in Telegram's glass tabs: the colour settles independently of the shape.
        // A short overshoot (<4% of travel) and a slower returning reflection.
        float rest = 1f - t;
        float strain = rest * rest * (2f * rest - 1f) * (1f - initial);
        float reach = Math.min(width * .12f, height * .63f) * (.55f + NebulaGlass.refraction());
        float dx = reach * strain, dy = height * .13f * strain;
        float ix = Math.max(hairline, margin + dx), iy = Math.max(hairline, margin + dy);
        float shiftX = pivotX * Math.max(0f, dx), shiftY = pivotY * Math.max(0f, dy);
        rect.set(ix + shiftX, iy + shiftY, width - ix + shiftX, height - iy + shiftY);
        if (rect.isEmpty()) return false;
        float r = Math.min(corner, Math.min(rect.height(), rect.width()) * .5f);
        float offset = pivotX * (.24f + .18f * rest) - (1f - a) * .12f;
        paint.setAlpha(Math.round(a * 255f));
        paint.setStyle(Paint.Style.FILL);
        transform.setScale(rect.width() * .76f, rect.height() * 1.7f);
        transform.postTranslate(rect.centerX() + rect.width() * offset, rect.top + pivotY * rect.height() * .2f);
        refraction.setLocalMatrix(transform);
        paint.setShader(refraction);
        canvas.drawRoundRect(rect, r, r, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(hairline);
        transform.setScale(rect.width(), rect.height());
        transform.postTranslate(rect.left - rect.width() * offset * .42f, rect.top);
        rim.setLocalMatrix(transform);
        paint.setShader(rim);
        canvas.drawRoundRect(rect, r, r, paint);
        return released >= 0 || t < 1f;
    }
}
