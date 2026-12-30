package app.nebulagram.ui;

import android.view.View;

/** A single width and velocity per chat. Only the glass moves, never the avatar or the layout. */
public final class NebulaHeaderSpring {
    private final View bar;
    private int barWidth, target = -1;
    private float width, velocity;
    private long frame;
    private boolean moving;

    public NebulaHeaderSpring(View bar) {
        this.bar = bar;
    }

    public void reset() {
        target = -1;
        moving = false;
    }

    public int set(int requested, View title) {
        int available = bar.getWidth();
        if (requested == target && available == barWidth && !moving) return target;
        long now = bar.getDrawingTime();
        if (target <= 0 || requested <= 0 || barWidth != available || !NebulaAppearance.chatHeader()
                || !NebulaAppearance.adaptiveHeader() || !NebulaAppearance.liquidAnimations()
                || !NebulaHeaderMotion.enabled()) {
            barWidth = available;
            width = target = requested;
            velocity = 0f;
            if (moving) title.invalidate();
            moving = false;
            return target;
        }

        // Solve the damped spring at the frame timestamp. A second draw in the
        // same frame cannot advance it. Retarget without losing momentum.
        float dt = moving ? Math.max(0, now - frame) * .001f : 0f;
        frame = now;
        target = requested;
        if (dt > 0) {
            double decay = Math.exp(-18 * dt);
            double c = decay * Math.cos(20 * dt);
            double s = decay * Math.sin(20 * dt) / 20;
            float x = width - target;
            width = target + (float) (x * c + (velocity + 18 * x) * s);
            velocity = (float) (velocity * c - (18 * velocity + 724 * x) * s);
        }
        int min = NebulaChatStyle.headerWidth(available, 0);
        int max = NebulaChatStyle.headerWidth(available, available);
        if (width < min || width > max) {
            width = Math.max(min, Math.min(max, width));
            velocity = 0f;
        }
        moving = Math.abs(width - target) > .25f || Math.abs(velocity) > 5f;
        if (moving) {
            bar.invalidate();
        } else {
            width = target;
            velocity = 0f;
        }
        title.invalidate();
        return Math.round(width);
    }
}
