package app.nebulagram.ui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** A physical camera, identified within its logical rear camera. No digital presets. */
public final class NebulaRoundLens {
    public final String id;
    public final float focal;
    public final String label;

    public NebulaRoundLens(String id, float focal) { this(id, focal, ""); }

    private NebulaRoundLens(String id, float focal, String label) {
        this.id = id;
        this.focal = focal;
        this.label = label;
    }

    static float[] zoomStops(List<NebulaRoundLens> lenses, float min, float max) {
        java.util.TreeSet<Float> stops = new java.util.TreeSet<>();
        if (min < .99f) stops.add(min);
        stops.add(1f);
        float wide = 0f;
        for (NebulaRoundLens lens : lenses) if ("W".equals(lens.label)) wide = lens.focal;
        if (wide > 0) {
            for (NebulaRoundLens lens : lenses) {
                float ratio = lens.focal / wide;
                if (ratio <= 1f || ratio > max) continue;
                float rounded = Math.round(ratio);
                stops.add(Math.abs(ratio - rounded) < .16f && rounded <= max ? rounded : ratio);
            }
        }
        if (stops.last() == 1f && max >= 2f) stops.add(2f);
        float high = Math.min(10f, max);
        if (high > 1.1f * stops.last()) stops.add(high);
        float[] result = new float[stops.size()];
        int index = 0;
        for (float stop : stops) result[index++] = stop;
        return result;
    }

    /** Compare 35mm-equivalent focal lengths so sensors of different sizes are comparable. */
    static List<NebulaRoundLens> rank(List<NebulaRoundLens> candidates, float baseline) {
        List<NebulaRoundLens> sorted = new ArrayList<>();
        for (NebulaRoundLens lens : candidates) {
            if (lens.id != null && lens.focal > 0 && !Float.isInfinite(lens.focal)) sorted.add(lens);
        }
        Collections.sort(sorted, (a, b) -> Float.compare(a.focal, b.focal));
        if (sorted.size() < 2) return Collections.emptyList();
        if (!(baseline >= 18f && baseline <= 38f)) baseline = 26f;
        NebulaRoundLens wide = sorted.get(0);
        for (NebulaRoundLens item : sorted) {
            if (Math.abs(item.focal - baseline) < Math.abs(wide.focal - baseline)) wide = item;
        }
        List<NebulaRoundLens> result = new ArrayList<>();
        if (sorted.get(0).focal < wide.focal * .86f) {
            NebulaRoundLens ultra = sorted.get(0);
            result.add(new NebulaRoundLens(ultra.id, ultra.focal, "UW"));
        }
        result.add(new NebulaRoundLens(wide.id, wide.focal, "W"));
        for (NebulaRoundLens item : sorted) {
            if (item.focal < result.get(result.size() - 1).focal * 1.16f) continue;
            float ratio = item.focal / wide.focal;
            int rounded = Math.round(ratio);
            String factor = Math.abs(ratio - rounded) < .16f
                    ? Integer.toString(rounded) : Float.toString(Math.round(ratio * 10) / 10f);
            result.add(new NebulaRoundLens(item.id, item.focal, "T " + factor + "×"));
        }
        return result.size() < 2 ? Collections.emptyList() : Collections.unmodifiableList(result);
    }
}
