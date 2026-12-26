package app.nebulagram.ui;

/** Retarget a highlight from its current intensity, even on a quick tap or reversal. */
final class NebulaGlassPulse {
    private boolean pressed, moving;
    private float from;
    private long start;

    boolean pressed() { return pressed; }
    boolean visible() { return moving || pressed; }
    boolean moving() { return moving; }
    void finish() { moving = false; }

    void setPressed(boolean next, long now) {
        if (pressed == next) return;
        from = value(now);
        pressed = next;
        start = now;
        moving = true;
    }

    float value(long now) {
        float target = pressed ? 1f : 0f;
        if (!moving) return target;
        float t = Math.max(0, now - start) / (pressed ? 155f : 305f);
        if (t >= 1f) {
            finish();
            return target;
        }
        // Fast rise, gently damped return. Short taps still have a visible tail.
        float k = 1f - t;
        float rest = (float) ((1 + 8.0 * t) * Math.exp(-8 * t));
        float residual = (float) (9 * Math.exp(-8));
        float rise = (1f - rest) / (1f - residual);
        if (pressed) return from + (1f - from) * rise;
        return from * (1f - rise) + (1f - from) * 3f * t * k * k * k;
    }
}
