package app.nebulagram.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ObjectAnimator;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import static app.nebulagram.ui.NebulaText.text;
import static org.telegram.messenger.AndroidUtilities.dp;

/** A repeatable, synthetic bubble. Never reads a chat, draft or clipboard. */
final class NebulaDeletePreview extends FrameLayout {
    private final TextView bubble;
    private final NebulaParticleBurst dust;
    private final Runnable replay = this::play;
    private Animator exit;

    NebulaDeletePreview(Context context) {
        super(context);
        NebulaTheme theme = NebulaTheme.of(context);
        dust = new NebulaParticleBurst(this);
        setPadding(dp(16), dp(12), dp(16), dp(12));
        bubble = new TextView(context);
        bubble.setText(text("Показать эффект", "Preview effect"));
        bubble.setTextSize(15);
        bubble.setTextColor(theme.onPrimaryContainer());
        bubble.setGravity(Gravity.CENTER);
        bubble.setPadding(dp(19), dp(10), dp(19), dp(10));
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(theme.primaryContainer());
        shape.setCornerRadius(dp(22));
        bubble.setBackground(shape);
        bubble.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(bubble, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        setOnClickListener(v -> play());
        refresh(false);
    }

    void refresh(boolean play) {
        stop();
        setContentDescription(bubble.getText() + ": " + NebulaDeleteEffect.title());
        setVisibility(NebulaDeleteEffect.enabled() ? VISIBLE : GONE);
        if (play && getVisibility() == VISIBLE) postDelayed(replay, 230);
    }

    private void stop() {
        removeCallbacks(replay);
        if (exit != null) {
            Animator previous = exit;
            exit = null;
            previous.cancel();
        }
        dust.cancel();
        bubble.animate().cancel();
        bubble.setAlpha(1f);
    }

    private void play() {
        stop();
        if (!isAttachedToWindow() || !isShown() || !NebulaDeleteEffect.enabled()) return;
        int choice = NebulaDeleteEffect.style();
        if (choice == NebulaDeleteEffect.DUST) {
            dust.bubble(bubble.getLeft(), bubble.getTop(), bubble.getRight(), bubble.getBottom(),
                    NebulaTheme.of(getContext()).primary());
            exit = ObjectAnimator.ofFloat(bubble, View.ALPHA, 1f, 0f).setDuration(215);
        } else {
            exit = NebulaDeleteMotion.create(bubble, choice, bubble.getWidth() * .5f, bubble.getHeight() * .5f);
        }
        if (exit == null) return;
        exit.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (animation != exit) return;
                exit = null;
                bubble.setAlpha(0f);
                bubble.animate().alpha(1f).setStartDelay(110).setDuration(160).start();
            }
        });
        exit.start();
    }

    @Override protected void onDetachedFromWindow() {
        stop();
        super.onDetachedFromWindow();
    }
}
