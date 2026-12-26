package app.nebulagram.ui;

import android.animation.AnimatorSet;
import android.content.Context;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.Theme;

import static org.telegram.messenger.AndroidUtilities.dp;

/** Self-contained tap targets, using the same crop and timing as the chat transition. */
final class NebulaProfileTransitionPreview extends LinearLayout {
    private final NebulaWallpaperPreview stage;
    private final LinearLayout profile;
    private final Rect origin = new Rect();
    private final Runnable close = () -> play(false);
    private AnimatorSet animator;

    NebulaProfileTransitionPreview(Context context) {
        super(context);
        setOrientation(VERTICAL);
        setPadding(dp(10), dp(10), dp(10), dp(4));
        NebulaTheme theme = NebulaTheme.of(context);
        String sender = NebulaText.text("Алиса", "Alice");
        stage = new NebulaWallpaperPreview(context);
        addView(stage, new LayoutParams(-1, dp(144 + Math.max(0f, getResources().getConfiguration().fontScale - 1f) * 92)));

        LinearLayout message = new LinearLayout(context);
        message.setOrientation(HORIZONTAL);
        message.setGravity(Gravity.BOTTOM);
        message.setPadding(dp(10), dp(14), dp(10), 0);
        stage.addView(message, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));
        View photo = avatar(40);
        photo.setContentDescription(NebulaText.text("Открыть из аватарки", "Open from avatar"));
        photo.setOnClickListener(this::show);
        message.addView(photo, new LayoutParams(dp(40), dp(40)));

        LinearLayout bubble = new LinearLayout(context);
        bubble.setOrientation(VERTICAL);
        GradientDrawable fill = new GradientDrawable();
        fill.setCornerRadius(dp(16));
        fill.setColor(Theme.getColor(Theme.key_chat_inBubble));
        bubble.setBackground(fill);
        bubble.setPadding(dp(12), dp(5), dp(12), dp(10));
        LayoutParams params = new LayoutParams(-2, -2);
        params.setMarginStart(dp(7));
        message.addView(bubble, params);
        TextView name = label(sender, 14, Theme.getColor(Theme.key_chat_messageLinkIn), true);
        name.setMinHeight(dp(28));
        name.setContentDescription(NebulaText.text("Открыть из имени", "Open from name"));
        name.setOnClickListener(this::show);
        bubble.addView(name, new LayoutParams(-2, -2));
        bubble.addView(label(NebulaText.text("Привет! Как дела?", "Hi! How are you?"), 15,
                Theme.getColor(Theme.key_chat_messageTextIn), false), new LayoutParams(-2, -2));

        TextView reply = label(NebulaText.text("Всё отлично!", "Doing great!"), 15,
                Theme.getColor(Theme.key_chat_messageTextOut), false);
        GradientDrawable outgoing = new GradientDrawable();
        outgoing.setCornerRadius(dp(16));
        outgoing.setColor(Theme.getColor(Theme.key_chat_outBubble));
        reply.setBackground(outgoing);
        reply.setPadding(dp(12), dp(8), dp(12), dp(8));
        FrameLayout.LayoutParams replyParams = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.END);
        replyParams.setMarginEnd(dp(10));
        replyParams.bottomMargin = dp(14);
        stage.addView(reply, replyParams);

        profile = new LinearLayout(context);
        profile.setGravity(Gravity.CENTER);
        profile.setOrientation(VERTICAL);
        profile.setBackgroundColor(theme.surface());
        profile.addView(avatar(58), new LayoutParams(dp(58), dp(58)));
        TextView title = label(sender, 18, theme.onSurface(), true);
        title.setPadding(0, dp(6), 0, 0);
        profile.addView(title);
        profile.addView(label(NebulaText.text("в сети", "online"), 13, theme.primary(), false));
        profile.setVisibility(INVISIBLE);
        profile.setOnClickListener(v -> {
            if (animator == null) {
                removeCallbacks(close);
                play(false);
            }
        });
        stage.addView(profile, new FrameLayout.LayoutParams(-1, -1));
        TextView hint = label(NebulaText.text("Нажмите на имя или аватарку", "Tap the name or avatar"), 13,
                theme.onSurfaceVariant(), false);
        hint.setPadding(0, dp(8), 0, dp(4));
        addView(hint);
    }

    private TextView label(String text, int size, int color, boolean bold) {
        TextView view = new TextView(getContext());
        view.setText(text);
        view.setTextSize(size);
        view.setGravity(Gravity.CENTER);
        view.setTextColor(color);
        if (bold) view.setTypeface(AndroidUtilities.bold());
        return view;
    }

    private View avatar(int diameter) {
        TextView view = label("A", diameter / 2, 0xffffffff, true);
        GradientDrawable circle = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xff64baff, 0xff5264cf});
        circle.setShape(GradientDrawable.OVAL);
        view.setBackground(circle);
        return view;
    }

    private void show(View target) {
        if (profile.getVisibility() == VISIBLE || !profile.isLaidOut()) return;
        target.getDrawingRect(origin);
        stage.offsetDescendantRectToMyCoords(target, origin);
        if (origin.isEmpty()) return;
        profile.setVisibility(VISIBLE);
        play(true);
    }

    private void play(boolean open) {
        if (!NebulaProfileTransition.animationsAllowed()) {
            finish(open);
            return;
        }
        NebulaProfileTransition.Motion motion = new NebulaProfileTransition.Motion(profile,
                origin.exactCenterX(), origin.exactCenterY(), origin.width(), origin.height());
        animator = NebulaProfileTransition.animation(motion, open, () -> finish(open));
        animator.start();
    }

    private void finish(boolean open) {
        animator = null;
        if (open) postDelayed(close, 750);
        else profile.setVisibility(INVISIBLE);
    }

    @Override protected void onDetachedFromWindow() {
        if (animator != null) animator.cancel();
        removeCallbacks(close);
        profile.setVisibility(INVISIBLE);
        super.onDetachedFromWindow();
    }
}
