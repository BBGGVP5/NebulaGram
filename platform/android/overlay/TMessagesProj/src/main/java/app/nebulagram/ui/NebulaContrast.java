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

    /** The caller composites any translucent foreground over the actual surface first. */
    public static boolean hasContrast(int first, int second, float minimum) {
        float a = light(first) + .05f;
        float b = light(second) + .05f;
        return Math.max(a, b) >= minimum * Math.min(a, b);
    }

    public static int foreground(int fill) {
        float b = light(fill) + .05f;
        return b * b > .0525f ? 0xff000000 : 0xffffffff;
    }

    /** Keep Telegram's white-on-blue badge. Monochrome themes can supply the
     * same color for both layers, including during header interpolation. */
    public static int verifiedCheck(int check, int fill) {
        return (check >>> 24) >= 128 && hasContrast(check, fill, 2f) ? check : foreground(fill);
    }

    public static int legible(int ink, int fill) {
        if ((ink >>> 24) == 0 || hasContrast(ink, fill, 3f)) return ink;
        return (ink & 0xff000000) | (foreground(fill) & 0xffffff);
    }
}
