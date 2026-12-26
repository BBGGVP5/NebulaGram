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
        float t = Math.max(0, now - start) / (pressed ? 175f : 310f);
        if (t >= 1f) {
            finish();
            return target;
        }
        // Fast rise, gently damped return. Short taps still have a visible tail.
        float k = 1f - t;
        if (pressed) return 1f - (1f - from) * k * k * k;
        return from * k * k * (1f + 2f * t) + (1f - from) * 3f * t * k * k * k;
    }
}
