package app.nebulagram.ui;

import android.animation.*;
import android.graphics.Outline;
import android.view.*;
import android.view.animation.PathInterpolator;
import java.lang.ref.WeakReference;
import org.telegram.messenger.ImageReceiver;
import org.telegram.messenger.AndroidUtilities;

/** Screen-space origin and identity only. No chat screenshot or retained message. */
public final class NebulaProfileTransition {
    private final WeakReference<View> anchor;
    private final float offsetX, offsetY, side;
    private final int[] point = new int[2];
    private final android.view.View.OnAttachStateChangeListener recycled = new View.OnAttachStateChangeListener() {
        public void onViewAttachedToWindow(View v) {}
        public void onViewDetachedFromWindow(View v) { anchor.clear(); v.removeOnAttachStateChangeListener(this); }
    };

    private NebulaProfileTransition(View v, float x, float y, float side) {
        this.anchor = new WeakReference<>(v);
        this.offsetX = x;
        this.offsetY = y;
        this.side = side;
    }

    public static NebulaProfileTransition from(View v, ImageReceiver image) {
        if (v == null || !v.isAttachedToWindow() || !NebulaGlass.animations() || NebulaShapeProgress.reducedMotion()) return null;
        float side = image == null ? Math.min(v.getWidth(), v.getHeight()) : image.getImageWidth();
        if (side < AndroidUtilities.dp(12)) return null;
        return new NebulaProfileTransition(v, image == null ? 0 : image.getImageX(), image == null ? 0 : image.getImageY(), side);
    }
    public void release() {
        View v = anchor.get();
        if (v != null) v.removeOnAttachStateChangeListener(recycled);
        anchor.clear();
    }
    public AnimatorSet run(View page, boolean open, Runnable finish) {
        View from = anchor.get();
        if (page == null || from == null || !from.isAttachedToWindow() || !NebulaGlass.animations() ||
                NebulaShapeProgress.reducedMotion() || !from.isShown()) return null;
        from.removeOnAttachStateChangeListener(recycled);
        if (open) from.addOnAttachStateChangeListener(recycled);
        from.getLocationInWindow(point);
        float ax = point[0] + offsetX + side * .5f, ay = point[1] + offsetY + side * .5f;
        page.getLocationInWindow(point);
        int width = page.getWidth() > 0 ? page.getWidth() : AndroidUtilities.displaySize.x;
        int height = page.getHeight() > 0 ? page.getHeight() : AndroidUtilities.displaySize.y;
        float x = ax - point[0], y = ay - point[1];
        if (width <= 0 || height <= 0 || x < 0 || y < 0 || x > width || y > height) return null;
        float oldX = page.getPivotX(), oldY = page.getPivotY();
        float oldAlpha = page.getAlpha();
        float min = Math.max(.07f, Math.min(.25f, side / width));
        ViewOutlineProvider previous = page.getOutlineProvider();
        boolean clipped = page.getClipToOutline();
        final class Corners extends ViewOutlineProvider {
            float radius;
            @Override public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0,0,view.getWidth(),view.getHeight(),radius);
            }
        }
        Corners corners = new Corners();
        page.setPivotX(0); page.setPivotY(0);
        page.setOutlineProvider(corners); page.setClipToOutline(true);
        ValueAnimator scale = ValueAnimator.ofFloat(open ? 0f : 1f, open ? 1f : 0f);
        ValueAnimator.AnimatorUpdateListener step = a -> {
            float f = a.isStarted() ? (float) a.getAnimatedValue() : open ? 0f : 1f;
            float k = 1 - f;
            float s = min + (1f - min) * f;
            page.setTranslationX((x - width * .5f * min) * k);
            page.setTranslationY((y - height * .5f * min) * k);
            page.setScaleX(s); page.setScaleY(s);
            page.setAlpha(Math.min(1f, f * 3.5f));
            corners.radius = Math.min(width * .5f, AndroidUtilities.dpf2(32) * Math.min(1f,k * 6f) / s);
            page.invalidateOutline();
        };
        step.onAnimationUpdate(scale);
        scale.addUpdateListener(step);
        AnimatorSet set = new AnimatorSet();
        set.play(scale);
        set.setDuration(open ? 370 : 285);
        set.setInterpolator(open ? new PathInterpolator(.18f,.76f,.24f,1f) : new PathInterpolator(.45f,0,.24f,1));
        set.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator a) {
                page.setOutlineProvider(previous); page.setClipToOutline(clipped);
                page.setPivotX(oldX); page.setPivotY(oldY);
                page.setTranslationX(0); page.setTranslationY(0); page.setScaleX(1); page.setScaleY(1);
                if (open) page.setAlpha(1);
                finish.run();
                if (!open) page.setAlpha(oldAlpha);
            }
        });
        AndroidUtilities.runOnUIThread(set::start);
        return set;
    }
}
