package app.nebulagram.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.view.View;
import android.view.animation.LinearInterpolator;
import org.telegram.ui.Cells.ChatMessageCell;

import static org.telegram.messenger.AndroidUtilities.dpf2;

/** Transforms a live view, never an image of the message. Native list bookkeeping owns its lifetime. */
public final class NebulaDeleteMotion {
    private NebulaDeleteMotion() {}

    public static Animator forCell(ChatMessageCell cell) {
        int style = NebulaDeleteEffect.style();
        if (style != NebulaDeleteEffect.BIN && style != NebulaDeleteEffect.DISSOLVE && style != NebulaDeleteEffect.COLLAPSE) return null;
        int left = cell.getBackgroundDrawableLeft(), right = cell.getBackgroundDrawableRight();
        int top = cell.getBackgroundDrawableTop(), bottom = cell.getBackgroundDrawableBottom();
        return create(cell, style, right > left ? (left + right) * .5f : cell.getWidth() * .5f,
                bottom > top ? (top + bottom) * .5f : cell.getHeight() * .5f);
    }

    /** Also used by the local settings sample. Compensate for the view's own pivot
     * instead of replacing it: an outgoing bubble is not centred on its row. */
    static ValueAnimator create(View view, int style, float centerX, float centerY) {
        if (style == NebulaDeleteEffect.BIN) return NebulaBinFlight.create(view, centerX, centerY);
        final boolean shrink = style == NebulaDeleteEffect.COLLAPSE;
        if ((!shrink && style != NebulaDeleteEffect.DISSOLVE) || NebulaShapeProgress.reducedMotion()) return null;
        final float alpha = view.getAlpha(), tx = view.getTranslationX(), ty = view.getTranslationY();
        final float sx = view.getScaleX(), sy = view.getScaleY();
        final float dx = centerX - view.getPivotX(), dy = centerY - view.getPivotY();
        final float lift = dpf2(12f);
        ValueAnimator exit = ValueAnimator.ofFloat(0f, 1f);
        exit.setDuration(shrink ? 290 : 340);
        exit.setInterpolator(new LinearInterpolator());
        exit.addUpdateListener(a -> {
            float t = a.getAnimatedFraction();
            float smooth = t * t * (3f - 2f * t);
            if (shrink) {
                float loss = .9f * smooth;
                view.setScaleX(sx * (1f - loss));
                view.setScaleY(sy * (1f - loss));
                view.setTranslationX(tx + dx * sx * loss);
                view.setTranslationY(ty + dy * sy * loss);
                view.setAlpha(alpha * (1f - t * t));
            } else {
                view.setTranslationY(ty - lift * t * (2f - t));
                view.setAlpha(alpha * (1f - smooth));
            }
        });
        exit.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                // Both completion and cancellation can immediately recycle this view.
                view.setAlpha(alpha);
                view.setTranslationY(ty);
                if (shrink) {
                    view.setTranslationX(tx);
                    view.setScaleX(sx);
                    view.setScaleY(sy);
                }
            }
        });
        return exit;
    }
}
