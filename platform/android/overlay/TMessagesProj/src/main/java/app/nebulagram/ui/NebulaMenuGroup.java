package app.nebulagram.ui;

import android.animation.AnimatorSet;
import android.animation.ValueAnimator;
import android.content.Context;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.LinearLayout;

/** ItemOptions with space gaps: move the islands as a single menu, including on early dismissal. */
public final class NebulaMenuGroup extends LinearLayout {
    private final int[] location = new int[2];
    private float screenX, screenY;
    private boolean anchored, pending;

    public NebulaMenuGroup(Context context) {
        super(context);
    }

    public void anchor(View source, float x, float y) {
        setAlpha(1f);
        setScaleX(1f);
        setScaleY(1f);
        pending = true;
        anchored = source != null && source.isAttachedToWindow();
        if (anchored) {
            source.getLocationOnScreen(location);
            screenX = location[0] + (Float.isNaN(x) ? source.getWidth() * .5f : x);
            screenY = location[1] + (Float.isNaN(y) ? source.getHeight() * .5f : y);
        }
    }

    private void resolvePivot() {
        if (!pending || !isAttachedToWindow() || getWidth() == 0 || getHeight() == 0) return;
        pending = false;
        getLocationOnScreen(location);
        setPivotX(anchored ? Math.max(0, Math.min(getWidth(), screenX - location[0])) : getWidth() * .5f);
        setPivotY(anchored ? Math.max(0, Math.min(getHeight(), screenY - location[1])) : 0f);
    }

    public AnimatorSet transition(boolean opening) {
        if (opening) setAlpha(0f);
        float startAlpha = getAlpha(), startScale = getScaleX();
        ValueAnimator frame = ValueAnimator.ofFloat(0f, 1f);
        frame.setInterpolator(new LinearInterpolator());
        frame.setDuration(opening ? 325 : 175);
        frame.addUpdateListener(a -> {
            resolvePivot();
            float t = (float) a.getAnimatedValue();
            float scale;
            if (opening) {
                if (pending && t < 1f) return;
                float k = t == 1f ? 0f : (float) (Math.exp(-7 * t) * (Math.cos(6 * t) + 7.0 / 6 * Math.sin(6 * t)));
                scale = 1f - .32f * k;
                setAlpha(Math.min(1f, 4f * t));
            } else {
                float k = t * t * (3 - 2 * t);
                scale = startScale * (1f - .18f * k);
                setAlpha(startAlpha * (1f - k));
            }
            setScaleX(scale);
            setScaleY(scale);
        });
        AnimatorSet result = new AnimatorSet();
        result.playTogether(frame);
        return result;
    }
}
