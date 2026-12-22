package app.nebulagram.ui;

import java.util.Locale;

/** Pure geometry and trim math for converting a regular video into a round video message. */
public final class NebulaVideoMessageMath {
    public static final long MAX_DURATION_MS = 60_000L;
    public static final long MIN_DURATION_MS = 500L;
    public static final int DEFAULT_ROUND_SIZE = 384;
    public static final int DEFAULT_ROUND_BITRATE = 1_000_000;

    private NebulaVideoMessageMath() {
    }

    public static int align16(int size) {
        if (size <= 0) {
            return DEFAULT_ROUND_SIZE;
        }
        int clamped = Math.max(240, Math.min(640, size));
        int aligned = Math.round(clamped / 16f) * 16;
        return Math.max(240, Math.min(640, aligned));
    }

    public static int normalizeRotation(int deg) {
        int value = ((deg % 360) + 360) % 360;
        if (value % 90 != 0) {
            value = Math.round(value / 90f) * 90 % 360;
        }
        return value;
    }

    public static int[] displayedDimensions(int rawWidth, int rawHeight, int totalRotationDeg) {
        int w = Math.max(1, rawWidth);
        int h = Math.max(1, rawHeight);
        int rot = normalizeRotation(totalRotationDeg);
        if (rot == 90 || rot == 270) {
            return new int[]{h, w};
        }
        return new int[]{w, h};
    }

    public static long[] clampTrimMs(long videoDurationMs, long startMs, long endMs) {
        if (videoDurationMs <= 0) {
            return new long[]{0L, MIN_DURATION_MS};
        }
        long minSpan = Math.min(MIN_DURATION_MS, videoDurationMs);
        long maxSpan = Math.min(MAX_DURATION_MS, videoDurationMs);
        long s = Math.max(0L, Math.min(startMs, videoDurationMs));
        long e = endMs <= 0L ? videoDurationMs : Math.max(0L, Math.min(endMs, videoDurationMs));
        if (e < s) {
            long tmp = s;
            s = e;
            e = tmp;
        }
        if (e - s > maxSpan) {
            e = s + maxSpan;
            if (e > videoDurationMs) {
                e = videoDurationMs;
                s = Math.max(0L, e - maxSpan);
            }
        }
        if (e - s < minSpan) {
            e = Math.min(videoDurationMs, s + minSpan);
            if (e - s < minSpan) {
                s = Math.max(0L, e - minSpan);
            }
        }
        return new long[]{s, e};
    }

    public static float[] maxPan(float dispW, float dispH, float circleDiameter, float zoom) {
        if (dispW <= 0f || dispH <= 0f || circleDiameter <= 0f) {
            return new float[]{0f, 0f};
        }
        float z = Math.max(1f, Float.isFinite(zoom) ? zoom : 1f);
        float minSide = Math.min(dispW, dispH);
        float baseScale = circleDiameter / minSide;
        float scaledW = dispW * baseScale * z;
        float scaledH = dispH * baseScale * z;
        float mx = Math.max(0f, (scaledW - circleDiameter) * 0.5f);
        float my = Math.max(0f, (scaledH - circleDiameter) * 0.5f);
        return new float[]{mx, my};
    }

    /**
     * Computes Telegram {@code CropState} parameters verified against the video texture renderer:
     * returns {@code {cropPw, cropPh, cropScale, cropPx, cropPy}}.
     */
    public static float[] computeCropParams(int dispW, int dispH, float circleDiameter,
                                            float zoom, float panX, float panY) {
        float w = Math.max(1, dispW);
        float h = Math.max(1, dispH);
        float minSide = Math.min(w, h);
        float cropPw = minSide / w;
        float cropPh = minSide / h;
        float cropScale = Math.max(1f, Float.isFinite(zoom) ? zoom : 1f);
        float d = circleDiameter > 0f ? circleDiameter : minSide;
        float[] max = maxPan(w, h, d, cropScale);
        float safePanX = Float.isFinite(panX) ? panX : 0f;
        float safePanY = Float.isFinite(panY) ? panY : 0f;
        float clampedX = Math.max(-max[0], Math.min(max[0], safePanX));
        float clampedY = Math.max(-max[1], Math.min(max[1], safePanY));
        float baseScale = d / minSide;
        float scaledW = w * baseScale * cropScale;
        float scaledH = h * baseScale * cropScale;
        float cropPx = scaledW > 0f ? (clampedX / scaledW) : 0f;
        float cropPy = scaledH > 0f ? (clampedY / scaledH) : 0f;
        if (!Float.isFinite(cropPx)) {
            cropPx = 0f;
        }
        if (!Float.isFinite(cropPy)) {
            cropPy = 0f;
        }
        return new float[]{cropPw, cropPh, cropScale, cropPx, cropPy};
    }

    public static String formatDuration(long durationMs) {
        long totalSeconds = Math.max(0L, Math.round(durationMs / 1000.0));
        long minutes = totalSeconds / 60L;
        long seconds = totalSeconds % 60L;
        return String.format(Locale.US, "%d:%02d", minutes, seconds);
    }
}
