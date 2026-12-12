package app.nebulagram.ui;

import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import org.telegram.messenger.AndroidUtilities;

/** Specular light follows the contour of a control, never the page. Coordinates are normalized per path. */
final class NebulaLens {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix transform = new Matrix();
    private final Shader edge = new LinearGradient(0, 0, .38f, 1,
            new int[]{0x9affffff, 0x22ffffff, 0x0affffff, 0x3cffffff, 0x72ffffff},
            new float[]{0f, .22f, .58f, .88f, 1f}, Shader.TileMode.CLAMP);
    private final Shader sheen = new LinearGradient(0, 0, .22f, 1,
            new int[]{0x27ffffff, 0x0effffff, 0x03ffffff, 0x0affffff},
            new float[]{0f, .23f, .68f, 1f}, Shader.TileMode.CLAMP);

    void draw(Canvas c, Path shape, RectF b, boolean dark, float alpha, float shift, boolean bubble) {
        if (!NebulaGlass.highlights() || b.isEmpty() || alpha <= 0) return;
        transform.setScale(b.width(), b.height());
        transform.postTranslate(b.left + b.width() * Math.max(-.55f, Math.min(.55f, shift)), b.top);
        sheen.setLocalMatrix(transform);
        paint.setShader(sheen);
        paint.setStyle(Paint.Style.FILL);
        paint.setAlpha(Math.min(255, Math.round((bubble ? 95 : dark ? 220 : 155) * alpha)));
        c.drawPath(shape, paint);
        edge.setLocalMatrix(transform);
        paint.setShader(edge);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStrokeWidth(AndroidUtilities.dpf2(bubble ? .75f : 1f));
        paint.setAlpha(Math.min(255, Math.round((bubble ? 144 : 218) * alpha)));
        c.drawPath(shape, paint);
    }

    private static final class HighlightDrawable extends GradientDrawable {
        private final float radius;
        private final Paint reflection = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF area = new RectF();
        private final Matrix position = new Matrix();
        private boolean pressed;
        private long changed;
        private float touchX, touchY;

        HighlightDrawable(float radiusDp) {
            radius = AndroidUtilities.dpf2(radiusDp);
        }
        @Override public boolean isStateful() { return true; }
        @Override public void setHotspot(float x, float y) {
            touchX = x; touchY = y;
            if (pressed) invalidateSelf();
        }
        @Override protected boolean onStateChange(int[] state) {
            boolean result = super.onStateChange(state);
            boolean next = false;
            for (int flag : state) if (flag == android.R.attr.state_pressed) next = true;
            if (pressed == next) return result;
            pressed = next;
            changed = android.os.SystemClock.uptimeMillis();
            invalidateSelf();
            return true;
        }
        @Override public void draw(Canvas canvas) {
            super.draw(canvas);
            if (changed == 0 || !NebulaGlass.animations() || !NebulaGlass.highlights() || NebulaShapeProgress.reducedMotion()) return;
            float t = Math.min(1f, (android.os.SystemClock.uptimeMillis() - changed) / (pressed ? 130f : 260f));
            if (t >= 1 && !pressed) { changed = 0; return; }
            area.set(getBounds());
            if (area.isEmpty()) return;
            if (reflection.getShader() == null) reflection.setShader(new RadialGradient(0, 0, 1, Color.WHITE, 0x00ffffff, Shader.TileMode.CLAMP));
            float size = Math.max(area.width() * .52f, area.height()) * (pressed ? .5f + .5f * t : 1 + .35f * t);
            position.setScale(size, size);
            position.postTranslate(touchX > 0 ? touchX : area.centerX(), touchY > 0 ? touchY : area.centerY());
            reflection.getShader().setLocalMatrix(position);
            reflection.setAlpha(Math.round(52 * (pressed ? .4f + .6f * t : 1f - t)));
            canvas.drawRoundRect(area, radius, radius, reflection);
            if (t < 1f) invalidateSelf();
        }
    }

    static GradientDrawable control(int fill, float radiusDp) {
        GradientDrawable d = new HighlightDrawable(radiusDp);
        d.setCornerRadius(AndroidUtilities.dpf2(radiusDp));
        if (!NebulaGlass.animations() || !NebulaGlass.highlights()) {
            d.setColor(fill);
            return d;
        }
        d.setOrientation(GradientDrawable.Orientation.TL_BR);
        d.setColors(new int[]{Color.alpha(fill) == 0 ? 0x16ffffff : androidx.core.graphics.ColorUtils.blendARGB(fill, 0xffffffff, .12f),
                fill, androidx.core.graphics.ColorUtils.blendARGB(fill, 0xffffffff, .045f)});
        d.setStroke(Math.max(1, AndroidUtilities.dp(.7f)), 0x38ffffff);
        return d;
    }
}
