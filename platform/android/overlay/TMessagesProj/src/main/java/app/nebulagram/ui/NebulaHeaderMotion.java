package app.nebulagram.ui;

import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Build;
import android.os.SystemClock;
import android.view.View;
import static org.telegram.messenger.AndroidUtilities.dp;

/** Decorative layer below the title and controls; no touch surface or persistent timer. */
public final class NebulaHeaderMotion {
    private final Paint flake = new Paint(Paint.ANTI_ALIAS_FLAG);

    public static boolean enabled() {
        return NebulaGlass.animations() && !NebulaGlass.reduced()
                && (Build.VERSION.SDK_INT < 26 || ValueAnimator.areAnimatorsEnabled());
    }

    public void snow(Canvas canvas, View host, int top, int bottom) {
        int width = host.getWidth();
        top = Math.max(0, top);
        bottom = Math.min(host.getHeight(), bottom);
        if (bottom <= top || width <= 0 || !host.isShown() || !host.hasWindowFocus() || !enabled()) return;
        long now = SystemClock.uptimeMillis();
        int count = Math.min(52, width / dp(13));
        canvas.save();
        canvas.clipRect(0, top, width, bottom);
        flake.setColor(0xffffffff);
        for (int i = 0; i < count; i++) {
            int period = 2350 + i * 379 % 2700;
            float t = ((now + i * 1429L) % period) / (float) period;
            float x = width * ((i * 73 + 11) % 101) / 101f + dp(7) * (float) Math.sin(i + t * 5);
            float y = top + (bottom - top) * t;
            flake.setAlpha(Math.round((85 + i * 17 % 105) * Math.min(1f, Math.min(t, 1 - t) * 6)));
            canvas.drawCircle(x, y, dp(2) * (.28f + .12f * (i % 5)), flake);
        }
        canvas.restore();
        host.postInvalidateDelayed(33);
    }
}
