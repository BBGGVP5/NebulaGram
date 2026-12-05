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
    public void setup(BlurredBackgroundDrawableViewFactory factory, BlurredBackgroundColorProvider provider) {
        setup(null, factory, provider);
    }
    public void setup(View host, BlurredBackgroundDrawableViewFactory factory, BlurredBackgroundColorProvider provider) {
        this.host = host; this.factory = factory; this.provider = provider; owner = null; actions = null;
    }
    public void updateColors() {
        if (actions != null) actions.updateColors();
    }
    public static int counterRight(ActionBarMenu menu, int fallback) {
        int edge = fallback;
        for (int i = 0; i < menu.getChildCount(); i++) {
            View child = menu.getChildAt(i);
            if (!(child instanceof ActionBarMenuItem) || child.getVisibility() != View.VISIBLE
                    || child.getWidth() == 0) continue;
            edge = Math.min(edge, Math.round(menu.getX() + child.getX()) - AndroidUtilities.dp(8));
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
                    || child.getWidth() == 0) continue;
            int left = Math.round(menu.getX() + child.getX()), right = left + child.getWidth();
            first = Math.min(first, left); last = Math.max(last, right);
        }
        if (first < last) {
            final int pad = AndroidUtilities.dp(6);
            final int left = Math.max(0, first - pad);
            final int right = Math.min(width, last + pad);
            if (actions == null) {
                actions = (host != null ? factory.create(host) : factory.create())
                        .setColorProvider(provider).setRadius(AndroidUtilities.dp(23))
                        .setPadding(pad);
            }
            actions.setSourceOffset(material.getSourceOffsetX(), material.getSourceOffsetY());
            actions.setBounds(left, top, right, bottom);
            actions.setAlpha(Math.round(255 * factor));
            actions.draw(canvas);
            // The ActionBar uses this union only for its initial touch dispatch check.
            material.setBounds(left, top, right, bottom);
        } else {
            material.setBounds(0, top, 0, bottom);
        }
    }
}
