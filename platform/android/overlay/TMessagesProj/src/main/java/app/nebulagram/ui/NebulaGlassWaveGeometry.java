package app.nebulagram.ui;

/** Geometry in settings-content coordinates. No rendering or device dependencies. */
final class NebulaGlassWaveGeometry {
    static final int DURATION_MS = 610;
    static final float END_OVERSCAN_DP = 56f;

    private NebulaGlassWaveGeometry() {}

    static boolean shouldPlay(boolean changedToEnabled, boolean available,
                              boolean motionAllowed, boolean onScreen) {
        return changedToEnabled && available && motionAllowed && onScreen;
    }

    static float expansion(float time) {
        float t = clamp(time);
        // Slightly gentler at the switch, then a quick pull towards the page edges.
        return 1f - (1f - t) * (1f - t) * (1f - .55f * t);
    }

    static float edge(float time) {
        float t = clamp(time);
        return (0.32f + 0.68f * Math.min(1f, t * 9f)) * (1f - Math.max(0f, (t - .36f) / .64f));
    }

    static float outside(float time) {
        return 1f - smooth(clamp((time - .16f) / .70f));
    }

    static float interpolate(float start, float end, float progress) {
        return start + (end - start) * progress;
    }

    private static float smooth(float t) { return t * t * (3f - 2f * t); }
    private static float clamp(float t) { return Math.min(1f, Math.max(0f, t)); }
}
