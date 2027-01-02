package app.nebulagram.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ValueAnimator;
import android.graphics.Outline;
import android.graphics.Rect;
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
import org.telegram.ui.ActionBar.SimpleTextView;

import java.lang.ref.WeakReference;

/** Optional transition between a visible sender name or avatar and a profile. */
public final class NebulaProfileTransition {
    public static final String KEY = "profile_from_avatar";
    // Telegram detaches the entire chat after opening. Its cells may be recycled
    // while away, so keep only the list and the original message identity.
    private final WeakReference<View> source;
    private final long dialogId;
    private final int messageId;
    private final boolean fromName;
    private final android.graphics.Rect pill = new android.graphics.Rect();

    private NebulaProfileTransition(View parent, MessageObject message, boolean fromName) {
        this.fromName = fromName;
        source = new WeakReference<>(parent);
        dialogId = message != null ? message.getDialogId() : 0;
        messageId = message != null ? message.getId() : 0;
    }

    private static boolean enabled() {
        return NebulaMessagePreferences.enabled(KEY, false) && animationsAllowed();
    }

    static boolean animationsAllowed() {
        return MessagesController.getGlobalMainSettings().getBoolean("view_animations", true)
                && (Build.VERSION.SDK_INT < 26 || ValueAnimator.areAnimatorsEnabled());
    }

    public static NebulaProfileTransition from(ChatMessageCell cell) {
        if (!enabled() || cell == null || !(cell.getParent() instanceof ViewGroup)
                || !cell.isShown()) return null;
        boolean fromName = cell.nebulaSenderNamePressed();
        if (!fromName && cell.getAvatarImage() == null) return null;
        MessageObject message = cell.getMessageObject();
        if (message == null || message.deleted || message.getId() == 0) return null;
        return new NebulaProfileTransition((ViewGroup) cell.getParent(), message, fromName);
    }

    /** The bar already knows the live glass bounds, including any unread count inset. */
    public static NebulaProfileTransition fromPill(org.telegram.ui.ActionBar.ActionBar bar) {
        if (bar == null || !bar.isShown() || !animationsAllowed()) return null;
        NebulaProfileTransition origin = new NebulaProfileTransition(bar, null, false);
        return bar.getCenterGlassRect(origin.pill) ? origin : null;
    }

    public static NebulaProfileTransition fromHeader(View view) {
        if (!enabled() || view == null || !view.isShown()) return null;
        return new NebulaProfileTransition(view, null, view instanceof SimpleTextView);
    }

    public void release() {
        source.clear();
    }

    public Motion begin(View page) {
        View anchor = source.get();
        if (page == null || anchor == null || !anchor.isAttachedToWindow() || !anchor.isShown()) return null;
        if (!pill.isEmpty()) {
            if (!animationsAllowed() || !(anchor instanceof org.telegram.ui.ActionBar.ActionBar)) return null;
            if (!((org.telegram.ui.ActionBar.ActionBar) anchor).getCenterGlassRect(pill)) return null;
            return locate(page, anchor, pill.exactCenterX(), pill.exactCenterY(), pill.width(), pill.height());
        }
        if (!enabled()) return null;
        if (messageId == 0) {
            float left = 0f, right = anchor.getWidth(), height = anchor.getHeight();
            if (fromName) {
                SimpleTextView title = (SimpleTextView) anchor;
                if (title.getLayout() == null || title.getLayout().getLineCount() == 0) return null;
                float start = title.getTextStartX() - title.getX() + title.getLayout().getLineLeft(0);
                left = Math.max(0, start);
                right = Math.min(right, start + title.getTextWidth());
                height = Math.min(height, title.getTextHeight());
            }
            return locate(page, anchor, (left + right) * .5f, anchor.getHeight() * .5f, right - left, height);
        }
        ViewGroup parent = (ViewGroup) anchor;
        for (int i = 0; i < parent.getChildCount(); i++) {
            View child = parent.getChildAt(i);
            if (!(child instanceof ChatMessageCell) || !child.isShown()) continue;
            ChatMessageCell cell = (ChatMessageCell) child;
            MessageObject message = cell.getMessageObject();
            if (message == null || message.deleted || message.getId() != messageId || message.getDialogId() != dialogId) continue;
            float x, y, sourceWidth, sourceHeight;
            if (fromName) {
                Rect name = new Rect();
                if (!cell.copyNebulaSenderNameBounds(name)) continue;
                x = cell.getX() + name.exactCenterX();
                y = cell.getY() + name.exactCenterY();
                sourceWidth = name.width();
                sourceHeight = name.height();
            } else {
                ImageReceiver image = cell.getAvatarImage();
                if (image == null || !image.getVisible()) continue;
                // The avatar is drawn directly on the RecyclerView canvas.
                sourceWidth = sourceHeight = Math.min(image.getImageWidth(), image.getImageHeight());
                if (sourceWidth < AndroidUtilities.dp(12)) continue;
                x = image.getImageX() + image.getImageWidth() / 2f + cell.getSlidingOffsetX() + cell.getCheckBoxTranslation();
                y = image.getImageY() + image.getImageHeight() / 2f;
            }
            if (x < 0 || y < 0 || x > parent.getWidth() || y > parent.getHeight()) continue;
            return locate(page, parent, x, y, sourceWidth, sourceHeight);
        }
        return null;
    }

    private Motion locate(View page, View parent, float x, float y, float sourceWidth, float sourceHeight) {
        if (sourceWidth <= 0 || sourceHeight <= 0) return null;
        int[] point = new int[2];
        parent.getLocationInWindow(point);
        x += point[0];
        y += point[1];
        page.getLocationInWindow(point);
        x -= point[0];
        y -= point[1];
        int width = page.getWidth() > 0 ? page.getWidth() : AndroidUtilities.displaySize.x;
        int height = page.getHeight() > 0 ? page.getHeight() : AndroidUtilities.displaySize.y;
        if (x < 0 || y < 0 || x > width || y > height || width < sourceWidth || height < sourceHeight) return null;
        Motion motion = new Motion(page, x, y, sourceWidth, sourceHeight);
        motion.fromPill = !pill.isEmpty();
        return motion;
    }

    /** The same rounded crop and uniform scale for taps, back and interactive swipes. */
    public static final class Motion extends ViewOutlineProvider {
        private final View page;
        private final float x, y, sourceWidth, sourceHeight;
        private final float tx, ty, sx, sy, alpha;
        private final ViewOutlineProvider previous;
        private final boolean clipped;
        private float radius;
        private int insetX, insetY;
        private boolean finished, fromPill;
        private NebulaNameFrame frame;

        Motion(View page, float x, float y, float sourceWidth, float sourceHeight) {
            this.page = page;
            this.x = x;
            this.y = y;
            this.sourceWidth = sourceWidth;
            this.sourceHeight = sourceHeight;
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
            float opacity = Math.min(1f, f * 6f);
            if (frame == null) page.setAlpha(alpha * opacity);
            if (width <= 0 || height <= 0) return;
            if (fromPill) {
                // Reach the side edges first. The bottom keeps travelling while the top
                // edge settles under the status bar. A uniform transform preserves faces.
                float horizontal = f * (2f - f);
                float vertical = f * f * (2f - f);
                float w = sourceWidth + (width - sourceWidth) * horizontal;
                float h = sourceHeight + (height - sourceHeight) * vertical;
                float scale = Math.max(w / width, h / height);
                insetX = Math.max(0, Math.round((width - w / scale) * .5f));
                insetY = Math.max(0, Math.round((height - h / scale) * .5f));
                float top = (y - sourceHeight * .5f) * (1f - horizontal);
                radius = Math.min(h * .5f, AndroidUtilities.dpf2(32f) * Math.min(1f, 4f * k)) / scale;
                page.setScaleX(scale * sx);
                page.setScaleY(scale * sy);
                page.setTranslationX(tx + (x - width * .5f) * (1f - horizontal)
                        + (page.getPivotX() - width * .5f) * (1f - scale));
                page.setTranslationY(ty + top + (h - height) * .5f
                        + (page.getPivotY() - height * .5f) * (1f - scale));
                page.invalidateOutline();
                return;
            }
            float start = Math.max(sourceWidth / width, sourceHeight / height);
            float scale = f + k * start;
            insetX = Math.round(Math.max(0f, width * start - sourceWidth) * .5f * k / scale);
            insetY = Math.round(Math.max(0f, height * start - sourceHeight) * .5f * k / scale);
            radius = (Math.min(sourceWidth, sourceHeight) * .5f * k + AndroidUtilities.dpf2(24) * Math.min(f, 4f * k)) / scale;
            if (frame != null) {
                frame.transform(width, height, insetX, insetY, radius, scale,
                        (x - width * .5f) * k, (y - height * .5f) * k, opacity);
                page.invalidate();
                return;
            }
            page.setScaleX(scale * sx);
            page.setScaleY(scale * sy);
            page.setTranslationX(tx + (x - width * .5f) * k + (page.getPivotX() - width * .5f) * (1f - scale));
            page.setTranslationY(ty + (y - height * .5f) * k + (page.getPivotY() - height * .5f) * (1f - scale));
            page.invalidateOutline();
        }

        public void restore() {
            if (finished) return;
            finished = true;
            if (frame != null) {
                frame.release();
                frame = null;
                page.invalidate();
            }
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
        // The new fragment can still be 0 x 0 here. Keep the first frame
        // anchored until layout, then let the animator run on display pulses.
        if (fromName && Build.VERSION.SDK_INT >= 29 && page.isHardwareAccelerated()) {
            page.setOutlineProvider(motion.previous);
            page.setClipToOutline(motion.clipped);
            motion.frame = new NebulaNameFrame();
            nameMotion = motion;
        }
        AnimatorSet set = animation(motion, open, () -> {
            if (nameMotion == motion) nameMotion = null;
            finish.run();
        });
        View.OnAttachStateChangeListener pending = new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View view) {}
            @Override public void onViewDetachedFromWindow(View view) {
                view.removeOnAttachStateChangeListener(this);
                if (nameMotion == motion) nameMotion = null;
                motion.restore();
            }
        };
        page.addOnAttachStateChangeListener(pending);
        androidx.core.view.OneShotPreDrawListener.add(page, () -> {
            page.removeOnAttachStateChangeListener(pending);
            if (motion.finished) return;
            motion.apply(open ? 0f : 1f);
            if (motion.frame == null && page.isHardwareAccelerated() && page.getLayerType() == View.LAYER_TYPE_NONE
                    && (long) page.getWidth() * page.getHeight() <= 4_200_000L
                    && org.telegram.messenger.SharedConfig.getDevicePerformanceClass()
                            > org.telegram.messenger.SharedConfig.PERFORMANCE_CLASS_LOW) {
                page.setLayerType(View.LAYER_TYPE_HARDWARE, null);
                set.addListener(new AnimatorListenerAdapter() {
                    @Override public void onAnimationEnd(Animator animator) {
                        page.setLayerType(View.LAYER_TYPE_NONE, null);
                    }
                });
            }
            set.start();
        });
        return set;
    }

    private Motion nameMotion;

    public boolean hasNameFrame() {
        return nameMotion != null && nameMotion.frame != null;
    }

    public boolean drawNameFrame(android.graphics.Canvas canvas, View page,
                                 java.util.function.Consumer<android.graphics.Canvas> content) {
        if (!hasNameFrame() || nameMotion.page != page || !canvas.isHardwareAccelerated()) return false;
        return nameMotion.frame.draw(canvas, page.getWidth(), page.getHeight(), content);
    }

    static AnimatorSet animation(Motion motion, boolean open, Runnable finish) {
        motion.apply(open ? 0f : 1f);
        ValueAnimator progress = ValueAnimator.ofFloat(open ? 0f : 1f, open ? 1f : 0f);
        progress.addUpdateListener(a -> motion.apply((float) a.getAnimatedValue()));
        AnimatorSet set = new AnimatorSet();
        set.play(progress);
        set.setDuration(NebulaTransitions.scaleDuration(open ? 365 : 300));
        set.setInterpolator(open ? new PathInterpolator(.25f, .16f, .25f, 1f) : new PathInterpolator(.4f, 0f, .25f, 1f));
        set.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animator) {
                motion.restore();
                finish.run();
            }
        });
        return set;
    }
}
