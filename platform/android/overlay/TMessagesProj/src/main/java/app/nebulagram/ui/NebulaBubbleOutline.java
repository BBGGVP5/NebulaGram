package app.nebulagram.ui;

import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import org.telegram.messenger.AndroidUtilities;

/** The native message path includes the tail, flattened joins and media corners. */
public final class NebulaBubbleOutline {
    static final String ENABLED = "bubble_outline";
    static final String WIDTH = "bubble_outline_half_dp";
    static final String IN = "bubble_outline_in";
    static final String OUT = "bubble_outline_out";

    private NebulaBubbleOutline() {}

    private static final class Settings implements SharedPreferences.OnSharedPreferenceChangeListener {
        static final Settings INSTANCE = new Settings();
        volatile boolean enabled;
        volatile int steps, incoming, outgoing;

        Settings() {
            SharedPreferences p = NebulaMessagePreferences.prefs();
            p.registerOnSharedPreferenceChangeListener(this);
            onSharedPreferenceChanged(p, null);
        }

        @Override public void onSharedPreferenceChanged(SharedPreferences p, String key) {
            if (key != null && !key.startsWith("bubble_outline")) return;
            steps = Math.max(1, Math.min(6, p.getInt(WIDTH, 2)));
            incoming = p.getInt(IN, 0xffffffff) | 0xff000000;
            outgoing = p.getInt(OUT, 0xffffffff) | 0xff000000;
            enabled = p.getBoolean(ENABLED, false);
        }
    }

    public static boolean enabled() { return Settings.INSTANCE.enabled; }
    /** The drawn wall is 8dp from the tail tip or 2dp inside a tail-less bubble. */
    public static int joinedInset() { return AndroidUtilities.dp(8) - AndroidUtilities.dp(2); }

    static int steps() { return Settings.INSTANCE.steps; }
    static int color(boolean out) { return out ? Settings.INSTANCE.outgoing : Settings.INSTANCE.incoming; }

    private static final ThreadLocal<Paint> STROKE = new ThreadLocal<Paint>() {
        @Override protected Paint initialValue() {
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setStrokeCap(Paint.Cap.ROUND);
            return p;
        }
    };

    public static void draw(Canvas canvas, Path path, boolean out, int alpha) {
        if (alpha <= 0 || path.isEmpty()) return;
        Paint stroke = STROKE.get();
        // Preserve the native 2dp gutter even when both neighbours use a 3dp line.
        // Clipping the doubled stroke leaves exactly the requested width inside the path.
        stroke.setStrokeWidth(2f * Math.max(1f, AndroidUtilities.dpf2(steps() * .5f)));
        stroke.setColor(color(out));
        stroke.setAlpha(alpha);
        int save = canvas.save();
        canvas.clipPath(path);
        canvas.drawPath(path, stroke);
        canvas.restoreToCount(save);
    }
}
