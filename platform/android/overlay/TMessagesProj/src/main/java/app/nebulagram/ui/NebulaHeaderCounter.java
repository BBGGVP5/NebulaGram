package app.nebulagram.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import org.telegram.messenger.AndroidUtilities;

/** Shared geometry and rendering for the preview and the live chat back control. */
public final class NebulaHeaderCounter {
    private static final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final RectF bounds = new RectF();
    private NebulaHeaderCounter() { }

    public static int backWidth() {
        return backWidth(1);
    }

    public static int backWidth(int count) {
        return AndroidUtilities.dp(count > 0 && NebulaAppearance.headerUnread() && NebulaAppearance.iosUnread() ? 68 : 58);
    }

    public static void draw(Canvas canvas, Context context, float left, float centerY, int count) {
        draw(canvas, context, left, centerY, count, 1f);
    }

    public static void draw(Canvas canvas, Context context, float left, float centerY, int count, float alpha) {
        if (!NebulaAppearance.headerUnread() || count <= 0 || alpha <= 0.01f) return;
        int a = Math.round(255f * Math.max(0f, Math.min(1f, alpha)));
        NebulaTheme theme = NebulaTheme.of(context);
        boolean ios = NebulaAppearance.iosUnread();
        String text = count > 99 ? "99+" : Integer.toString(count);
        paint.setTypeface(AndroidUtilities.bold());
        paint.setTextSize(AndroidUtilities.dp(ios ? 9 : 10));
        paint.setTextAlign(Paint.Align.CENTER);
        float height = AndroidUtilities.dp(ios ? 17 : 18);
        float width = Math.max(height, paint.measureText(text) + AndroidUtilities.dp(ios ? 6 : 8));
        float x = left + AndroidUtilities.dp(ios ? 48 : 43);
        float y = centerY - AndroidUtilities.dp(ios ? 0 : 17);
        bounds.set(x - width / 2, y - height / 2, x + width / 2, y + height / 2);
        paint.setColor(ios ? theme.onSurface() : theme.primary());
        paint.setAlpha(a);
        canvas.drawRoundRect(bounds, height / 2, height / 2, paint);
        paint.setColor(ios ? theme.surface() : theme.onPrimary());
        paint.setAlpha(a);
        canvas.drawText(text, x, y - (paint.ascent() + paint.descent()) / 2, paint);
        paint.setAlpha(255);
    }
}
