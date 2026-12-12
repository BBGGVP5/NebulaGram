package app.nebulagram.ui;

import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

/** Only the icon moves. Leave the row's click, ripple, focus and hit area with Telegram. */
public final class NebulaIconMotion {
    private NebulaIconMotion() {}
    private static final DecelerateInterpolator PRESS = new DecelerateInterpolator(1.5f);
    private static final OvershootInterpolator RELEASE = new OvershootInterpolator(1.35f);

    public static void pressed(View icon, boolean down) {
        if (icon == null || icon.getVisibility() != View.VISIBLE) return;
        if (!icon.isAttachedToWindow() || !NebulaGlass.animations() || NebulaShapeProgress.reducedMotion()) {
            reset(icon);
            return;
        }
        icon.animate().cancel();
        float direction = icon.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL ? 1f : -1f;
        // A quick tap can deliver both states during one frame; retain a small visible impulse.
        if (!down && icon.getScaleX() > .955f) {
            icon.setScaleX(.955f);
            icon.setScaleY(.955f);
            icon.setRotation(2.5f * direction);
        }
        float scale = down ? .89f : 1f;
        icon.animate().scaleX(scale).scaleY(scale).rotation(down ? 6f * direction : 0f)
                .setDuration(down ? 88 : 205).setInterpolator(down ? PRESS : RELEASE).start();
    }

    public static void reset(View icon) {
        if (icon == null) return;
        if (icon.hasTransientState() || icon.getScaleX() != 1f || icon.getScaleY() != 1f || icon.getRotation() != 0f) {
            icon.animate().cancel();
            icon.setScaleX(1f);
            icon.setScaleY(1f);
            icon.setRotation(0f);
        }
    }
}
