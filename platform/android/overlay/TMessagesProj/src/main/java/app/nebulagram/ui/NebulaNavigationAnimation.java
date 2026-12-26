package app.nebulagram.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.os.Build;
import android.view.View;
import androidx.dynamicanimation.animation.FloatValueHolder;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;
import org.telegram.ui.Components.CubicBezierInterpolator;

/** A single owner cancels navigation without delivering an obsolete completion callback. */
public final class NebulaNavigationAnimation {
    private ValueAnimator animator;
    private SpringAnimation spring;
    private boolean canceled;
    public static boolean enabled() {
        return !NebulaGlass.reduced() && (Build.VERSION.SDK_INT < 26 || ValueAnimator.areAnimatorsEnabled());
    }
    public static boolean ios() {
        return enabled() && NebulaGlass.animations() && NebulaTransitions.style() == NebulaTransitions.SPRING;
    }

    public void start(View front, View back, boolean open, int style, java.util.function.Consumer<Float> progress, Runnable end) {
        java.util.function.Consumer<Float> frame = value -> {
            if (canceled) return;
            float p = Math.max(0, Math.min(1, value));
            front.setAlpha(1); back.setAlpha(1);
            float width = Math.max(1, Math.max(front.getWidth(), back.getWidth()));
            View foreground = open ? front : back;
            View background = open ? back : front;
            float exposed = (open ? 1 - p : p) * width;
            foreground.setTranslationX(exposed);
            background.setTranslationX(style == NebulaTransitions.SPRING
                    ? NebulaTransitions.parallax(width, exposed) : (exposed - width) * .35f);
            // Keep the leading edge flush with its shadow throughout the push.
            float scale = 1f;
            foreground.setScaleX(scale); foreground.setScaleY(scale);
            background.setScaleX(1); background.setScaleY(1);
            progress.accept(p);
        };
        frame.accept(0f);
        if (!enabled()) { frame.accept(1f); end.run(); return; }
        if (style == NebulaTransitions.SPRING) {
            float mult = NebulaTransitions.speedMultiplier();
            float stiffness = Math.max(156.25f, Math.min(2500f, 625f * mult * mult));
            spring = new SpringAnimation(new FloatValueHolder(0f));
            spring.setSpring(new SpringForce(1000f).setStiffness(stiffness).setDampingRatio(1f));
            spring.addUpdateListener((animation, value, velocity) -> frame.accept(value/1000f));
            spring.addEndListener((animation, stopped, value, velocity) -> { if (!canceled && !stopped) { frame.accept(1f); end.run(); } });
            spring.start();
        } else {
            animator = ValueAnimator.ofFloat(0, 1);
            animator.setDuration(NebulaTransitions.scaleDuration(220)); animator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
            animator.addUpdateListener(animation -> frame.accept((Float)animation.getAnimatedValue()));
            animator.addListener(new AnimatorListenerAdapter() { @Override public void onAnimationEnd(Animator animation) { if (!canceled) end.run(); } });
            animator.start();
        }
    }
    public void cancel() { canceled = true; if (spring != null) spring.cancel(); if (animator != null) animator.cancel(); }
}
