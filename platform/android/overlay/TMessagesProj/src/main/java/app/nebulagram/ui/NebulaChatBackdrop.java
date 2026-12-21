package app.nebulagram.ui;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Shader;
import android.view.View;

import org.telegram.ui.Components.blur3.BlurredBackgroundDrawableViewFactory;
import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;
import org.telegram.ui.Components.blur3.drawable.color.BlurredBackgroundColorProvider;
import org.telegram.utils.glass.GlassEngine;

/** Flat chat chrome. Both views sample Telegram's shared, downscaled frosted capture. */
public final class NebulaChatBackdrop implements BlurredBackgroundColorProvider {
    private final BlurredBackgroundDrawable drawable;
    private int tint;
    private float radius;
    private Paint fade;
    private int fadeTop, fadeBottom;

    public NebulaChatBackdrop(View owner, BlurredBackgroundDrawableViewFactory frosted) {
        drawable = frosted.create(owner, this).setRadius(0);
    }

    // Only the compositing layer is translucent. Theme and contrast calculations stay opaque.
    static int tint(int color, int style, boolean dark) {
        if (style == NebulaProgressiveBlur.OFF) return color | 0xff000000;
        int alpha = style == NebulaProgressiveBlur.STRONG ? 132 : 170;
        if (!dark) alpha += 24;
        return (color & 0x00ffffff) | (alpha << 24);
    }

    public boolean draw(Canvas canvas, int left, int top, int right, int bottom, float corner, int alpha, int color) {
        int style = NebulaProgressiveBlur.style();
        if (style == NebulaProgressiveBlur.OFF || !canvas.isHardwareAccelerated()
                || !GlassEngine.getCurrentGlassSettings().isBlurEnabled
                || alpha <= 0 || bottom <= top || left >= right) {
            clear();
            return false;
        }
        int next = tint(color, style, org.telegram.ui.ActionBar.Theme.isCurrentThemeDark());
        if (tint != next) {
            tint = next;
            drawable.updateColors();
        }
        drawable.setAlpha(alpha);
        drawable.setBounds(left, top, right, bottom);
        if (radius != corner) {
            radius = corner;
            drawable.setRadius(corner);
        }
        if (corner > 0) {
            drawable.draw(canvas);
        } else {
            // Fade only the header capture. A separate layer keeps DST_IN off the messages.
            if (fade == null) {
                fade = new Paint();
                fade.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
            }
            if (fadeTop != top || fadeBottom != bottom) {
                fadeTop = top;
                fadeBottom = bottom;
                fade.setShader(new LinearGradient(0, top, 0, bottom,
                        new int[]{0xffffffff, 0xffffffff, 0xe0ffffff, 0x00ffffff},
                        new float[]{0f, .62f, .82f, 1f}, Shader.TileMode.CLAMP));
            }
            int layer = canvas.saveLayer(left, top, right, bottom, null);
            drawable.draw(canvas);
            canvas.drawRect(left, top, right, bottom, fade);
            canvas.restoreToCount(layer);
        }
        return true;
    }

    public void clear() {
        if (!drawable.getBounds().isEmpty()) drawable.setBounds(0, 0, 0, 0);
    }

    @Override public int getBackgroundColor() { return tint; }
    @Override public int getShadowColor() { return 0; }
    @Override public int getStrokeColorTop() { return 0; }
    @Override public int getStrokeColorBottom() { return 0; }
}
