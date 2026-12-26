package app.nebulagram.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ValueAnimator;
import android.graphics.Outline;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.animation.PathInterpolator;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ImageReceiver;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.ui.Cells.ChatMessageCell;

import java.lang.ref.WeakReference;

/** Optional transition between a visible sender avatar and a profile. */
public final class NebulaProfileTransition {
    public static final String KEY = "profile_from_avatar";
    // Telegram detaches the entire chat after opening. Its cells may be recycled
    // while away, so keep only the list and the original message identity.
    private final WeakReference<ViewGroup> list;
    private final long dialogId;
    private final int messageId;

    private NebulaProfileTransition(ViewGroup parent, MessageObject message) {
        list = new WeakReference<>(parent);
        dialogId = message.getDialogId();
        messageId = message.getId();
    }

    private static boolean enabled() {
        return NebulaMessagePreferences.enabled(KEY, false)
                && MessagesController.getGlobalMainSettings().getBoolean("view_animations", true)
                && (Build.VERSION.SDK_INT < 26 || ValueAnimator.areAnimatorsEnabled());
    }

    public static NebulaProfileTransition from(ChatMessageCell cell) {
        if (!enabled() || cell == null || !(cell.getParent() instanceof ViewGroup)
                || !cell.isShown() || cell.getAvatarImage() == null) return null;
        MessageObject message = cell.getMessageObject();
        if (message == null || message.deleted || message.getId() == 0) return null;
        return new NebulaProfileTransition((ViewGroup) cell.getParent(), message);
    }

    public void release() {
        list.clear();
    }

    public Motion begin(View page) {
        ViewGroup parent = list.get();
        if (page == null || parent == null || !parent.isAttachedToWindow() || !parent.isShown() || !enabled()) return null;
        for (int i = 0; i < parent.getChildCount(); i++) {
            View child = parent.getChildAt(i);
            if (!(child instanceof ChatMessageCell) || !child.isShown()) continue;
            ChatMessageCell cell = (ChatMessageCell) child;
            MessageObject message = cell.getMessageObject();
            if (message == null || message.deleted || message.getId() != messageId || message.getDialogId() != dialogId) continue;
            ImageReceiver image = cell.getAvatarImage();
            if (image == null || !image.getVisible()) continue;
            // ChatActivity draws the receiver directly on the RecyclerView canvas.
            // In particular getImageY() already includes the cell's top.
            float size = Math.min(image.getImageWidth(), image.getImageHeight());
            if (size < AndroidUtilities.dp(12)) continue;
            float x = image.getImageX() + image.getImageWidth() / 2f + cell.getSlidingOffsetX() + cell.getCheckBoxTranslation();
            float y = image.getImageY() + image.getImageHeight() / 2f;
            if (x < 0 || y < 0 || x > parent.getWidth() || y > parent.getHeight()) continue;
            int[] point = new int[2];
            parent.getLocationInWindow(point);
            x += point[0];
            y += point[1];
            page.getLocationInWindow(point);
            x -= point[0];
            y -= point[1];
            int width = page.getWidth() > 0 ? page.getWidth() : AndroidUtilities.displaySize.x;
            int height = page.getHeight() > 0 ? page.getHeight() : AndroidUtilities.displaySize.y;
            if (x < 0 || y < 0 || x > width || y > height || width < size || height < size) return null;
            return new Motion(page, x, y, size);
        }
        return null;
    }

    /** The same rounded crop and uniform scale for taps, back and interactive swipes. */
    public static final class Motion extends ViewOutlineProvider {
        private final View page;
        private final float x, y, size;
        private final float tx, ty, sx, sy, alpha;
        private final ViewOutlineProvider previous;
        private final boolean clipped;
        private float radius;
        private int insetX, insetY;
        private boolean finished;

        private Motion(View page, float x, float y, float size) {
            this.page = page;
            this.x = x;
            this.y = y;
            this.size = size;
            tx = page.getTranslationX();
            ty = page.getTranslationY();
            sx = page.getScaleX();
            sy = page.getScaleY();
            alpha = page.getAlpha();
            previous = page.getOutlineProvider();
            clipped = page.getClipToOutline();
            page.setOutlineProvider(this);
            page.setClipToOutline(true);
        }

        @Override public void getOutline(View view, Outline outline) {
            outline.setRoundRect(insetX, insetY, view.getWidth() - insetX, view.getHeight() - insetY, radius);
        }

        public void apply(float progress) {
            if (finished) return;
            float f = Math.max(0f, Math.min(1f, progress));
            float k = 1f - f;
            int width = page.getWidth(), height = page.getHeight();
            page.setAlpha(alpha * Math.min(1f, f * 6f));
            if (width <= 0 || height <= 0) return;
            float scale = f + k * size / Math.min(width, height);
            float crop = size * k / (scale * Math.min(width, height));
            insetX = Math.round(Math.max(0, width - height) * crop * .5f);
            insetY = Math.round(Math.max(0, height - width) * crop * .5f);
            radius = (size * .5f * k + AndroidUtilities.dpf2(24) * Math.min(f, 4f * k)) / scale;
            page.setScaleX(scale * sx);
            page.setScaleY(scale * sy);
            page.setTranslationX(tx + (x - width * .5f) * k + (page.getPivotX() - width * .5f) * (1f - scale));
            page.setTranslationY(ty + (y - height * .5f) * k + (page.getPivotY() - height * .5f) * (1f - scale));
            page.invalidateOutline();
        }

        public void restore() {
            if (finished) return;
            finished = true;
            page.setOutlineProvider(previous);
            page.setClipToOutline(clipped);
            page.setScaleX(sx);
            page.setScaleY(sy);
            page.setTranslationX(tx);
            page.setTranslationY(ty);
            page.setAlpha(alpha);
        }
    }

    public AnimatorSet run(View page, boolean open, Runnable finish) {
        Motion motion = begin(page);
        if (motion == null) return null;
        motion.apply(open ? 0f : 1f);
        ValueAnimator progress = ValueAnimator.ofFloat(open ? 0f : 1f, open ? 1f : 0f);
        progress.addUpdateListener(a -> motion.apply((float) a.getAnimatedValue()));
        AnimatorSet set = new AnimatorSet();
        set.play(progress);
        set.setDuration(NebulaTransitions.scaleDuration(open ? 350 : 285));
        set.setInterpolator(open ? new PathInterpolator(.18f, .76f, .24f, 1f) : new PathInterpolator(.45f, 0f, .24f, 1f));
        set.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animator) {
                motion.restore();
                finish.run();
            }
        });
        AndroidUtilities.runOnUIThread(set::start);
        return set;
    }
}
