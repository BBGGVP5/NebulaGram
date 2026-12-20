package app.nebulagram.ui;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

import androidx.core.graphics.ColorUtils;

import static org.telegram.messenger.AndroidUtilities.dp;

/** Shared by folder chips and bottom navigation. UI thread only. */
public final class NebulaSegments {
    private static final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final RectF rect = new RectF();
    private static final Path path = new Path();
    private static final float[] corners = new float[8];

    private NebulaSegments() {}

    public static int draw(Canvas canvas, View view, float width, float selected, boolean first, boolean last) {
        float t = Math.max(0f, Math.min(1f, selected));
        int accent = NebulaExpressive.accent(view.getContext());
        float inset = dp(1);
        rect.set(inset, dp(2), width - inset, view.getHeight() - dp(2));
        if (!rect.isEmpty()) {
            float end = Math.min(rect.height() / 2f, rect.width() / 2f);
            float joint = dp(5) + (end - dp(5)) * t;
            corners[0] = corners[1] = corners[6] = corners[7] = first ? end : joint;
            corners[2] = corners[3] = corners[4] = corners[5] = last ? end : joint;
            path.rewind();
            path.addRoundRect(rect, corners, Path.Direction.CW);
            paint.setColor(ColorUtils.blendARGB(NebulaExpressive.surface(view.getContext()), accent | 0xff000000, t));
            canvas.drawPath(path, paint);
        }
        return NebulaExpressive.ink(accent);
    }
}
