package app.nebulagram.ui;

import android.graphics.Canvas;
import android.graphics.RectF;
import android.os.Build;
import android.util.SparseArray;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LiteMode;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.blur3.BlurredBackgroundDrawableViewFactory;
import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;
import org.telegram.ui.Components.blur3.drawable.color.BlurredBackgroundColorProvider;
import org.telegram.utils.glass.source.GlassSourceColor;
import org.telegram.utils.glass.source.GlassSourceRenderNode;

/** One backdrop for all profile actions; never captures the controls or the full window. */
@android.annotation.TargetApi(31)
final class NebulaProfileGlass {
    private final GlassSourceRenderNode source;
    private final BlurredBackgroundDrawableViewFactory factory;
    private final SparseArray<BlurredBackgroundDrawable> buttons = new SparseArray<>();
    private final BlurredBackgroundColorProvider material;
    private float lastBlur = -1f;

    static boolean supported() {
        return Build.VERSION.SDK_INT >= 31 && NebulaMenuStyle.enabled()
                && !NebulaGlass.reduced() && LiteMode.isEnabled(LiteMode.FLAG_CHAT_BLUR);
    }

    NebulaProfileGlass(Theme.ResourcesProvider provider) {
        GlassSourceColor fallback = new GlassSourceColor();
        fallback.setColor(Theme.getColor(Theme.key_windowBackgroundGray, provider));
        source = new GlassSourceRenderNode(fallback);
        factory = new BlurredBackgroundDrawableViewFactory(source);
        factory.setLiquidGlassEffectAllowed(NebulaMenuStyle.animated());
        // Tint the sampled surface once. The caption sits outside this control.
        material = NebulaProfileControl.enabled()
                ? (NebulaProfileControl) () -> NebulaProfileArt.dark(provider) ? NebulaProfileArt.controlTint(true) : 0xeaffffff
                : new NebulaMenuStyle.Material(provider)
                        .setBackgroundColor((r, dark) -> NebulaProfileArt.dark(provider) ? 0x72212a32 : 0xeaffffff)
                        .setStrokeColorTop(0, 0).setStrokeColorBottom(0, 0)
                        .setStrokeWidth(0, 0).setShadowColor(0, 0).build();
    }

    Canvas begin(int width, int height) {
        float blur = AndroidUtilities.dpf2(NebulaGlass.blur());
        if (blur != lastBlur) {
            source.setBlur(blur);
            lastBlur = blur;
        }
        return source.beginRecording(width, height);
    }

    void end() { source.endRecording(); }

    org.telegram.utils.glass.source.GlassSource headerSource() {
        return material instanceof NebulaProfileControl ? source : null;
    }

    void draw(Canvas canvas, RectF rect, int key, float radius, float alpha, float x, float y) {
        if (!canvas.isHardwareAccelerated()) return;
        BlurredBackgroundDrawable button = buttons.get(key);
        if (button == null) {
            button = factory.create().setColorProvider(material);
            button.setThickness(AndroidUtilities.dp(7));
            buttons.put(key, button);
        }
        button.setIntensity(NebulaGlass.refraction());
        button.setRadius(radius);
        button.setSourceOffset(x, y);
        button.setBounds(Math.round(rect.left), Math.round(rect.top), Math.round(rect.right), Math.round(rect.bottom));
        button.setAlpha(Math.round(255 * alpha));
        button.draw(canvas);
    }
}
