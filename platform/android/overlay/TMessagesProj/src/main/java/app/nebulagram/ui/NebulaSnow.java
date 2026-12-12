package app.nebulagram.ui;

import android.graphics.Canvas;
import android.view.View;
import java.util.WeakHashMap;
import org.telegram.ui.Components.SnowflakesEffect;

/** Reuses Telegram's bounded particle effect; rendering stops offscreen or in power-saving mode. */
public final class NebulaSnow {
    private static final WeakHashMap<View, SnowflakesEffect> effects = new WeakHashMap<>();
    private NebulaSnow() { }
    static void release(View view) { effects.remove(view); }
    static void sample(View view, Canvas canvas) { render(view,canvas,true); }
    public static void draw(View view, Canvas canvas) { render(view,canvas,false); }
    private static void render(View view, Canvas canvas, boolean sample) {
        if (!NebulaFeatureSettings.enabled("snowflakes") || !NebulaWinter.moving(view)) {
            release(view);
            return;
        }
        SnowflakesEffect effect = effects.get(view);
        if (effect == null) {
            effect = new SnowflakesEffect(0);
            if (sample) effect.setForcedColor(NebulaTheme.of(view.getContext()).isDark() ? 0xffe6f4ff : 0xff437fb6);
            effects.put(view, effect);
        }
        effect.onDraw(view, canvas);
    }
}
