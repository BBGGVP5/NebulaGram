package app.nebulagram.ui;

/** Hit testing uses the visible image or capsule, without the glass shadow padding. */
public final class NebulaHeaderHit {
    private NebulaHeaderHit() {}

    public static boolean contains(float x, float y, float width, float height, int[] corners) {
        if (x < 0 || y < 0 || x >= width || y >= height) return false;
        int corner = y < height * .5f ? (x < width * .5f ? 0 : 1) : (x < width * .5f ? 3 : 2);
        float half = Math.min(width, height) * .5f;
        float radius = corners == null ? half : Math.min(half, corners[corner]);
        float dx = Math.max(0, radius - Math.min(x, width - x));
        float dy = Math.max(0, radius - Math.min(y, height - y));
        return dx * dx + dy * dy <= radius * radius;
    }
}
