package app.nebulagram.ui;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Shader;

import org.telegram.messenger.AndroidUtilities;

/** Shallow, stationary reflections on profile controls. The captured image supplies the color. */
public final class NebulaProfileLens {
    private final Paint wash = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix matrix = new Matrix();
    private float lastLeft = Float.NaN, lastTop, lastRight, lastBottom;

    public NebulaProfileLens() {
        wash.setShader(new LinearGradient(0, 0, 0, 1,
                new int[]{0x24ffffff, 0x07ffffff, 0x02ffffff, 0x10ffffff},
                new float[]{0f, .29f, .66f, 1f}, Shader.TileMode.CLAMP));
        edge.setStyle(Paint.Style.STROKE);
        edge.setShader(new LinearGradient(0, 0, .13f, 1,
                new int[]{0x6affffff, 0x16ffffff, 0x33080a12, 0x1d080a12, 0x42ffffff},
                new float[]{0f, .19f, .41f, .78f, 1f}, Shader.TileMode.CLAMP));
    }

    public void draw(Canvas canvas, float left, float top, float right, float bottom, float radius, int alpha) {
        float width = right - left, height = bottom - top;
        if (width <= 1 || height <= 1 || alpha <= 0) return;
        if (lastLeft != left || lastTop != top || lastRight != right || lastBottom != bottom) {
            lastLeft = left;
            lastTop = top;
            lastRight = right;
            lastBottom = bottom;
            matrix.setScale(width, height);
            matrix.postTranslate(left, top);
            wash.getShader().setLocalMatrix(matrix);
            edge.getShader().setLocalMatrix(matrix);
            edge.setStrokeWidth(Math.max(1f, AndroidUtilities.dpf2(height < AndroidUtilities.dp(32) ? .65f : .8f)));
        }
        float r = Math.min(radius, Math.min(height, width) * .5f);
        wash.setAlpha(alpha);
        canvas.drawRoundRect(left, top, right, bottom, r, r, wash);
        float inset = edge.getStrokeWidth() * .5f;
        if (r <= inset) return;
        edge.setAlpha(alpha);
        canvas.drawRoundRect(left + inset, top + inset, right - inset, bottom - inset, r - inset, r - inset, edge);
    }
}
