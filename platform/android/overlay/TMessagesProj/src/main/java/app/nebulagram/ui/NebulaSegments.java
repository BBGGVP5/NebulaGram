package app.nebulagram.ui;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

import static org.telegram.messenger.AndroidUtilities.dp;

/** Shared by folder chips and bottom navigation. UI thread only. */
public final class NebulaSegments {
    private static final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final RectF rect = new RectF();
    private static final RectF strokeRect = new RectF();
    private static final Path path = new Path();
    private static final float[] corners = new float[8];

    static {
        strokePaint.setStyle(Paint.Style.STROKE);
    }

    private NebulaSegments() {}

    public static int draw(Canvas canvas, View view, float width, float selected, boolean first, boolean last) {
        return draw(canvas, view, width, selected, first, last, false);
    }

    public static int draw(Canvas canvas, View view, float width, float selected, boolean first, boolean last, boolean outline) {
        float t = Math.max(0f, Math.min(1f, selected));
        int accent = NebulaExpressive.accent(view.getContext());
        if (t <= 0f) return NebulaExpressive.ink(accent);
        float inset = dp(1);
        rect.set(inset, dp(2), width - inset, view.getHeight() - dp(2));
        if (!rect.isEmpty()) {
            float end = Math.min(rect.height() / 2f, rect.width() / 2f);
            float joint = dp(5) + (end - dp(5)) * t;
            corners[0] = corners[1] = corners[6] = corners[7] = first ? end : joint;
            corners[2] = corners[3] = corners[4] = corners[5] = last ? end : joint;
            path.rewind();
            path.addRoundRect(rect, corners, Path.Direction.CW);
            paint.setColor(NebulaExpressive.blendOpaque(NebulaExpressive.elevatedSurface(view.getContext()), accent, t));
            paint.setAlpha(Math.round(255 * t));
            canvas.drawPath(path, paint);
            if (outline || t < 0.99f) {
                float strokeWidth = Math.max(1f, dp(1));
                float halfStroke = strokeWidth * 0.5f;
                strokeRect.set(rect.left + halfStroke, rect.top + halfStroke, rect.right - halfStroke, rect.bottom - halfStroke);
                if (!strokeRect.isEmpty()) {
                    float sEnd = Math.min(strokeRect.height() / 2f, strokeRect.width() / 2f);
                    float sJoint = Math.max(0f, dp(5) - halfStroke) + (sEnd - Math.max(0f, dp(5) - halfStroke)) * t;
                    corners[0] = corners[1] = corners[6] = corners[7] = first ? sEnd : sJoint;
                    corners[2] = corners[3] = corners[4] = corners[5] = last ? sEnd : sJoint;
                    path.rewind();
                    path.addRoundRect(strokeRect, corners, Path.Direction.CW);
                    int hairline = outline ? NebulaExpressive.ink(accent) : NebulaExpressive.hairline(view.getContext());
                    int alpha = Math.round((hairline >>> 24) * t * (outline ? .54f : 1f - t));
                    strokePaint.setStrokeWidth(strokeWidth);
                    strokePaint.setColor((hairline & 0x00ffffff) | (alpha << 24));
                    canvas.drawPath(path, strokePaint);
                }
            }
        }
        return NebulaExpressive.ink(accent);
    }
}
