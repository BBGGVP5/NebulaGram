package app.nebulagram.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;

/** Replays one push on tap or selection, without opening a new fragment. */
final class NebulaTransitionSample extends FrameLayout {
    private final View list, chat;
    private NebulaNavigationAnimation motion;
    private final Runnable reset = this::resetPages;

    NebulaTransitionSample(Context context) {
        super(context);
        FrameLayout screen = new FrameLayout(context);
        screen.setBackground(NebulaSettingsStyle.cardBackground(context, 12));
        screen.setClipToOutline(true);
        list = page(context, false);
        chat = page(context, true);
        screen.addView(list);
        screen.addView(chat);
        LayoutParams box = new LayoutParams(dp(114), dp(64), Gravity.START | Gravity.CENTER_VERTICAL);
        box.setMarginStart(dp(14));
        box.topMargin = box.bottomMargin = dp(12);
        addView(screen, box);

        TextView replay = new TextView(context);
        replay.setText(NebulaText.text("Повторить переход", "Replay transition"));
        replay.setTextSize(14);
        replay.setTextColor(NebulaSettingsStyle.headerTextColor(context));
        replay.setGravity(Gravity.CENTER);
        LayoutParams label = new LayoutParams(-1, -2, Gravity.CENTER_VERTICAL);
        label.setMarginStart(dp(136));
        label.setMarginEnd(dp(12));
        addView(replay, label);
        setContentDescription(replay.getText());
        setOnClickListener(v -> play());
        setForeground(org.telegram.ui.ActionBar.Theme.getSelectorDrawable(false));
        resetPages();
    }

    private View page(Context context, boolean conversation) {
        NebulaTheme theme = NebulaTheme.of(context);
        return new View(context) {
            private final Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas c) {
                c.drawColor(theme.surface());
                int save = c.save();
                c.scale(getWidth() / 114f, getHeight() / 64f);
                for (int i = 0; i < 3; i++) {
                    int y = 12 + i * 20;
                    if (conversation) {
                        brush.setColor(i == 1 ? theme.primary() : NebulaTheme.stateLayer(theme.onSurface(), .15f));
                        float left = i == 1 ? 46 : 6;
                        c.drawRoundRect(left, y-7, left + (i == 2 ? 40 : 62), y+7, 7, 7, brush);
                    } else {
                        brush.setColor(NebulaTheme.stateLayer(theme.primary(), 1f - .23f * i));
                        c.drawCircle(13, y, 7, brush);
                        brush.setColor(NebulaTheme.stateLayer(theme.onSurface(), .60f));
                        c.drawRoundRect(26, y-5, 65+i*7, y-1, 2, 2, brush);
                        brush.setColor(NebulaTheme.stateLayer(theme.onSurface(), .22f));
                        c.drawRoundRect(26, y+2, 101-i*8, y+5, 2, 2, brush);
                    }
                }
                c.restoreToCount(save);
            }
        };
    }

    void play() {
        resetPages();
        if (!isAttachedToWindow() || chat.getWidth() == 0) return;
        int style = NebulaTransitions.style();
        if (!NebulaNavigationAnimation.enabled()) return;
        if (style == NebulaTransitions.STANDARD) {
            chat.setTranslationX(chat.getWidth() * .15f);
            chat.setAlpha(0f);
            chat.animate().translationX(0).alpha(1).setDuration(NebulaTransitions.scaleDuration(150))
                    .withEndAction(this::hold).start();
        } else {
            motion = new NebulaNavigationAnimation();
            motion.start(chat, list, true, style, progress -> {}, this::hold);
        }
    }

    private void hold() { postDelayed(reset, 850); }

    private void resetPages() {
        if (motion != null) motion.cancel();
        motion = null;
        chat.animate().cancel();
        removeCallbacks(reset);
        chat.setAlpha(0f);
        list.setTranslationX(0);
    }

    @Override protected void onDetachedFromWindow() {
        resetPages();
        super.onDetachedFromWindow();
    }

    private static int dp(int value) { return AndroidUtilities.dp(value); }
}
