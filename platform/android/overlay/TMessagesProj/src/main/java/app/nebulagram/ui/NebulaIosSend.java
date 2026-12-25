package app.nebulagram.ui;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.RectF;

import static org.telegram.messenger.AndroidUtilities.dpf2;

/** Shared 50 × 36 send capsule. The cooldown follows its perimeter, including the straight edges. */
public final class NebulaIosSend {
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path perimeter = new Path(), part = new Path();
    private final PathMeasure measure = new PathMeasure();
    private float lastRight = -1, lastBottom = -1;

    public NebulaIosSend() {
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeWidth(dpf2(1.7f));
    }

    public static void bounds(RectF out, float right, float bottom) {
        out.set(right - dpf2(54), bottom - dpf2(40), right - dpf2(4), bottom - dpf2(4));
    }

    public void draw(Canvas canvas, float right, float bottom, int color, float remaining) {
        bounds(rect, right, bottom);
        fill.setColor(color);
        float radius = dpf2(18);
        if (remaining > 0) {
            if (right != lastRight || bottom != lastBottom) {
                lastRight = right;
                lastBottom = bottom;
                float r = radius - stroke.getStrokeWidth() / 2f;
                float x = rect.centerX(), y = rect.centerY(), side = rect.width() / 2f - radius;
                perimeter.rewind();
                perimeter.moveTo(x, y - r);
                perimeter.lineTo(x + side, y - r);
                perimeter.arcTo(x + side - r, y - r, x + side + r, y + r, -90, 180, false);
                perimeter.lineTo(x - side, y + r);
                perimeter.arcTo(x - side - r, y - r, x - side + r, y + r, 90, 180, false);
                perimeter.close();
                measure.setPath(perimeter, true);
            }
            part.rewind();
            measure.getSegment(0, measure.getLength() * Math.min(1f, remaining), part, true);
            stroke.setColor(color);
            canvas.drawPath(part, stroke);
            float inset = dpf2(4);
            rect.inset(inset, inset);
            radius -= inset;
        }
        canvas.drawRoundRect(rect, radius, radius, fill);
    }
}
