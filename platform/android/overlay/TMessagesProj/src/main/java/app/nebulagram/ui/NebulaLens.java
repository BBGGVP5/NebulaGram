package app.nebulagram.ui;

import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import org.telegram.messenger.AndroidUtilities;

/** Specular light follows the contour of a control, never the page. Coordinates are normalized per path. */
final class NebulaLens {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix transform = new Matrix();
    // Two small off-axis light sources. Avoid a full-width white stripe or a metallic border.
    private final Shader pearl = new RadialGradient(0f, 0f, 1f,
            new int[]{0x1af4faff, 0x09deeaff, 0x00dceaff}, new float[]{0f, .52f, 1f}, Shader.TileMode.CLAMP);
    private final Shader bounce = new RadialGradient(0f, 0f, 1f,
            new int[]{0x0fb1dfff, 0x05b1dfff, 0x00b1dfff}, new float[]{0f, .46f, 1f}, Shader.TileMode.CLAMP);
    private final Shader darkEdge = new LinearGradient(0, 0, .85f, .66f,
            new int[]{0x54f7fcff, 0x1de6efff, 0x0cdaebf9, 0x17eefaff, 0x3edef5ff},
            new float[]{0f, .23f, .51f, .79f, 1f}, Shader.TileMode.CLAMP);
    private final Shader lightEdge = new LinearGradient(0, 0, .46f, .92f,
            new int[]{0xfaffffff, 0xbfffffff, 0x0b345976, 0x1a386588},
            new float[]{0f, .34f, .72f, 1f}, Shader.TileMode.CLAMP);

    private void light(Canvas canvas, Path shape, Shader shader, float rx, float ry, float x, float y, int alpha) {
        transform.setScale(rx, ry);
        transform.postTranslate(x, y);
        shader.setLocalMatrix(transform);
        paint.setShader(shader);
        paint.setAlpha(alpha);
        canvas.drawPath(shape, paint);
    }

    void draw(Canvas c, Path shape, RectF b, boolean dark, float alpha, float shift, boolean bubble) {
        draw(c, shape, b, dark, alpha, shift, bubble, false);
    }

    void draw(Canvas c, Path shape, RectF b, boolean dark, float alpha, float shift, boolean bubble, boolean section) {
        if (!NebulaGlass.highlights() || b.isEmpty() || alpha <= 0f) return;
        float coverage = Math.min(1f, alpha) * (bubble ? .55f : 1f);
        float offset = Math.max(-.5f, Math.min(.5f, shift)) * NebulaGlass.depth();
        float glint = Math.min(b.height() * 1.12f, AndroidUtilities.dpf2(115f));
        paint.setStyle(Paint.Style.FILL);
        light(c, shape, pearl, b.width() * .76f, glint,
                b.left + b.width() * (.13f + offset), b.top - glint * .16f,
                Math.round((section ? 240 : dark ? 155 : 235) * coverage));
        if (!bubble && !NebulaGlass.reduced()) {
            light(c, shape, bounce, b.width() * .68f, glint * .88f,
                    b.right - b.width() * (.10f + offset), b.bottom + glint * .13f,
                    Math.round((section ? 232 : dark ? 148 : 215) * coverage));
        }
        // Single fractional hairline, independent of the RenderNode/fallback fill.
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStrokeWidth(Math.max(1f, AndroidUtilities.dpf2(section ? 1f : bubble ? .48f : .58f)));
        light(c, shape, dark ? darkEdge : lightEdge, b.width(), b.height(),
                b.left + b.width() * offset * .25f, b.top, Math.round(212 * coverage));
        paint.setShader(null);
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
            reflection.setAlpha(Math.round(37 * (pressed ? .4f + .6f * t : 1f - t)));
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
        boolean dark = Color.alpha(fill) == 0 || androidx.core.graphics.ColorUtils.calculateLuminance(fill | 0xff000000) < .42;
        int light = Color.alpha(fill) == 0 ? 0x0cffffff : androidx.core.graphics.ColorUtils.blendARGB(fill, 0xffeef7ff, dark ? .05f : .13f);
        int tail = Color.alpha(fill) == 0 ? 0x04ffffff : androidx.core.graphics.ColorUtils.blendARGB(fill, 0xffabd5f8, dark ? .019f : .047f);
        d.setOrientation(GradientDrawable.Orientation.TL_BR);
        d.setColors(new int[]{light, fill, tail});
        d.setStroke(Math.max(1, Math.round(AndroidUtilities.dpf2(.52f))), dark ? 0x1ee5f2ff : 0x13274562);
        return d;
    }
}
