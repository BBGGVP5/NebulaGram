package app.nebulagram.ui;

/** Two consistent observations to trigger, then release the pose to rearm. */
final class NebulaRoundGesture {
    private int candidate, samples, released;
    private boolean armed = true;
    private long nextAllowed;

    int accept(String label, float score, long time) {
        int burst = score < .68f ? 0 : "Victory".equals(label) ? 3 : "Thumb_Up".equals(label) ? 2 : 0;
        if (burst == 0) {
            samples = candidate = 0;
            if (++released >= 3) armed = true;
            return 0;
        }
        released = 0;
        if (candidate != burst) {
            candidate = burst;
            samples = 0;
        }
        if (++samples < 2 || !armed || time < nextAllowed) return 0;
        armed = false;
        nextAllowed = time + 1900;
        return burst;
    }
}
