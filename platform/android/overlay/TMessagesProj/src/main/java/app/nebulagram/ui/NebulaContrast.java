package app.nebulagram.ui;

/** Keep the theme's own ink for legible pairs. Ignore transient layer alpha on the surface. */
public final class NebulaContrast {
    private NebulaContrast() {}

    private static final float[] LINEAR = new float[256];
    static {
        for (int i = 0; i < LINEAR.length; i++) {
            double c = i / 255.0;
            LINEAR[i] = (float) (c <= .04045 ? c / 12.92 : Math.pow((c + .055) / 1.055, 2.4));
        }
    }

    private static float light(int rgb) {
        return .2126f * LINEAR[(rgb >>> 16) & 255] + .7152f * LINEAR[(rgb >>> 8) & 255] + .0722f * LINEAR[rgb & 255];
    }

    public static int legible(int ink, int fill) {
        if ((ink >>> 24) == 0) return ink;
        float a = light(ink) + .05f;
        float b = light(fill) + .05f;
        if (Math.max(a, b) >= 3f * Math.min(a, b)) return ink;
        return (ink & 0xff000000) | (b * b > .0525f ? 0 : 0xffffff);
    }
}
