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

    static boolean inline() {
        return !NebulaExpressive.enabled() && NebulaAppearance.chatHeader() && NebulaAppearance.iosUnread();
    }

    public static int backWidth(int count) {
        return AndroidUtilities.dp(count > 0 && NebulaAppearance.headerUnread() && inline() ? 68 : 58);
    }

    public static void draw(Canvas canvas, Context context, float left, float centerY, int count) {
        draw(canvas, context, left, centerY, count, 1f);
    }

    public static void draw(Canvas canvas, Context context, float left, float centerY, int count, float alpha) {
        if (!NebulaAppearance.headerUnread() || count <= 0 || alpha <= 0.01f) return;
        render(canvas, context, left, centerY, label(count), alpha, null, 1f, 1);
    }

    private static String label(int count) {
        return count > 99 ? "99+" : Integer.toString(count);
    }

    /** State belongs to one ActionBar, never to the settings preview or another account. */
    public static final class Roll {
        private int target = -1, direction;
        private String previous, current;
        private long started;

        public void draw(Canvas canvas, android.view.View host, float y, int count) {
            if (!NebulaAppearance.headerUnread() || !inline() || !NebulaHeaderMotion.enabled()) {
                target = -1;
                NebulaHeaderCounter.draw(canvas, host.getContext(), 0, y, count);
                return;
            }
            count = Math.min(100, Math.max(0, count));
            long now = android.os.SystemClock.uptimeMillis();
            if (target != count) {
                previous = target > 0 ? current : null;
                direction = count > target ? 1 : -1;
                started = target < 0 ? now - 240 : now;
                target = count;
                current = label(count);
            }
            if (count == 0) return;
            float t = Math.min(1f, (now - started) / 240f);
            float progress = 1 - (1 - t) * (1 - t) * (1 - t);
            render(canvas, host.getContext(), 0, y, current, previous == null ? progress : 1f,
                    previous, progress, direction);
            if (t < 1f) host.postInvalidateOnAnimation();
        }
    }

    private static void render(Canvas canvas, Context context, float left, float centerY, String text,
                               float alpha, String old, float progress, int direction) {
        int a = Math.round(255f * Math.max(0f, Math.min(1f, alpha)));
        NebulaTheme theme = NebulaTheme.of(context);
        boolean material = NebulaExpressive.enabled();
        boolean ios = inline();
        paint.setTypeface(AndroidUtilities.bold());
        paint.setTextSize(AndroidUtilities.dp(ios ? 9 : 10));
        paint.setTextAlign(Paint.Align.CENTER);
        float height = AndroidUtilities.dp(ios ? 17 : material ? 16 : 18);
        float width = Math.max(height, paint.measureText(text) + AndroidUtilities.dp(ios ? 6 : 8));
        float x = left + AndroidUtilities.dp(ios ? 48 : material ? 42 : 43);
        float y = centerY - AndroidUtilities.dp(ios ? 0 : material ? 14 : 16);
        bounds.set(x - width / 2, y - height / 2, x + width / 2, y + height / 2);
        int fill = material ? NebulaExpressive.accent(context) : ios ? theme.onSurface() : theme.primary();
        int ink = material ? (androidx.core.graphics.ColorUtils.calculateLuminance(fill) > .18 ? 0xff111418 : 0xffffffff)
                : ios ? theme.surface() : theme.onPrimary();
        paint.setColor(fill);
        paint.setAlpha(a);
        canvas.drawRoundRect(bounds, height / 2, height / 2, paint);
        paint.setColor(ink);
        paint.setAlpha(a);
        float baseline = y - (paint.ascent() + paint.descent()) / 2;
        if (old == null || progress >= 1f) {
            canvas.drawText(text, x, baseline, paint);
        } else {
            canvas.save();
            canvas.clipRect(bounds);
            int prefix = 0;
            if (old.length() == text.length()) {
                while (prefix < text.length() && old.charAt(prefix) == text.charAt(prefix)) prefix++;
            }
            paint.setTextAlign(Paint.Align.LEFT);
            float start = x - paint.measureText(text) / 2;
            if (prefix > 0) canvas.drawText(text, 0, prefix, start, baseline, paint);
            float offset = paint.measureText(text, 0, prefix);
            paint.setAlpha(Math.round(a * (1 - progress)));
            canvas.drawText(old, prefix, old.length(), x - paint.measureText(old) / 2 + offset,
                    baseline - direction * height * progress, paint);
            paint.setAlpha(Math.round(a * progress));
            canvas.drawText(text, prefix, text.length(), start + offset,
                    baseline + direction * height * (1 - progress), paint);
            canvas.restore();
        }
        paint.setAlpha(255);
    }
}
