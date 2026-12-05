package app.nebulagram.ui;

import android.graphics.Canvas;
import android.view.View;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.ActionBarMenu;
import org.telegram.ui.ActionBar.ActionBarMenuItem;
import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;
import org.telegram.ui.Components.blur3.BlurredBackgroundDrawableViewFactory;
import org.telegram.ui.Components.blur3.drawable.color.BlurredBackgroundColorProvider;

/** One action capsule, separate from the counter; native child hit areas stay unchanged. */
public final class NebulaSelectionGlass {
    private BlurredBackgroundDrawable actions;
    private BlurredBackgroundDrawableViewFactory factory;
    private BlurredBackgroundColorProvider provider;
    private View host;
    private ActionBarMenu owner;
    private int touchLeft, touchTop, touchRight, touchBottom;
    public void setup(BlurredBackgroundDrawableViewFactory factory, BlurredBackgroundColorProvider provider) {
        setup(null, factory, provider);
    }
    public void setup(View host, BlurredBackgroundDrawableViewFactory factory, BlurredBackgroundColorProvider provider) {
        this.host = host; this.factory = factory; this.provider = provider; owner = null; actions = null;
        touchLeft = touchTop = touchRight = touchBottom = 0;
    }
    public void updateColors() {
        if (actions != null) actions.updateColors();
    }
    public boolean contains(int x, int y) {
        return touchLeft < touchRight && x >= touchLeft && x < touchRight && y >= touchTop && y < touchBottom;
    }
    /** Keep the selection counter centered inside the morphing title capsule and fade it in after the title hides. */
    public static void alignCounter(ActionBarMenu menu, android.graphics.Rect capsule, int fallbackRight, float factor) {
        if (menu == null || capsule == null || menu.getChildCount() == 0) return;
        View counter = menu.getChildAt(0);
        if (counter instanceof ActionBarMenuItem) return;
        if (factor > 0f) {
            int targetRight = counterRight(menu, fallbackRight);
            float targetCenter = (AndroidUtilities.dp(52) + Math.max(AndroidUtilities.dp(52), targetRight)) / 2f;
            counter.setTranslationX((capsule.left + capsule.right) / 2f - targetCenter);
            counter.setAlpha(Math.max(0f, Math.min(1f, (factor - 0.30f) / 0.55f)));
        } else {
            counter.setTranslationX(0f);
            counter.setAlpha(1f);
        }
    }
    public static int counterRight(ActionBarMenu menu, int fallback) {
        int edge = fallback;
        for (int i = 0; i < menu.getChildCount(); i++) {
            View child = menu.getChildAt(i);
            if (!(child instanceof ActionBarMenuItem) || child.getVisibility() != View.VISIBLE
                    || child.getAlpha() <= 0f || child.getWidth() == 0) continue;
            edge = Math.min(edge, Math.round(menu.getX() + child.getX()) - AndroidUtilities.dp(4));
        }
        return edge;
    }
    public void drawActions(Canvas canvas, ActionBarMenu menu, BlurredBackgroundDrawable material,
                                   int width, int top, int bottom, float factor) {
        if (material == null || factory == null) return;
        if (owner != menu) { actions = null; owner = menu; }
        int first = width, last = 0;
        for (int i = 0; i < menu.getChildCount(); i++) {
            View child = menu.getChildAt(i);
            if (!(child instanceof ActionBarMenuItem) || child.getVisibility() != View.VISIBLE
                    || child.getAlpha() <= 0f || child.getWidth() == 0) continue;
            int left = Math.round(menu.getX() + child.getX()), right = left + child.getWidth();
            first = Math.min(first, left); last = Math.max(last, right);
        }
        if (first < last) {
            if (actions == null) {
                actions = (host != null ? factory.create(host) : factory.create())
                        .setColorProvider(provider).setRadius(AndroidUtilities.dp(23))
                        .setPadding(AndroidUtilities.dp(6));
            }
            actions.setSourceOffset(material.getSourceOffsetX(), material.getSourceOffsetY());
            actions.setBounds(first, top, last, bottom);
            actions.setAlpha(Math.round(255 * factor));
            actions.draw(canvas);
            touchLeft = first; touchTop = top; touchRight = last; touchBottom = bottom;
            // Mutating material.setBounds in the same frame after material.draw(canvas)
            // resizes its live RenderNode on the GPU and stretches the fading avatar glass
            // off the right edge. Only update the native touch union once material is transparent.
            if (material.getAlpha() == 0) {
                material.setBounds(first, top, last, bottom);
            }
        } else {
            touchLeft = touchRight = 0; touchTop = top; touchBottom = bottom;
            if (material.getAlpha() == 0) {
                material.setBounds(0, top, 0, bottom);
            }
        }
    }
}
