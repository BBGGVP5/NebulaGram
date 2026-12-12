package app.nebulagram.ui;

import android.animation.ValueAnimator;
import android.annotation.TargetApi;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.SystemClock;
import android.view.View;

import androidx.core.graphics.ColorUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LiteMode;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.blur3.BlurredBackgroundDrawableViewFactory;
import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;
import org.telegram.utils.glass.source.GlassSourceColor;
import org.telegram.utils.glass.source.GlassSourceRenderNode;

/** One backdrop per list or scroll view, shared by its visible section cards. */
public final class NebulaSectionGlass {
    private final View owner;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final float[] radii = new float[8];
    private Hardware hardware;
    private long startedAt = -1;
    private int accent;

    public NebulaSectionGlass(View owner) {
        this.owner = owner;
    }

    public static boolean enabled() {
        return NebulaAppearance.liquidAnimations();
    }

    public void draw(Canvas canvas, RectF bounds, float top, float bottom, float alpha,
                     int page, int surface, boolean dark) {
        if (bounds.isEmpty() || alpha <= 0f) return;
        final boolean reduced = NebulaGlass.reduced() || (Build.VERSION.SDK_INT >= 26 && !ValueAnimator.areAnimatorsEnabled());
        final boolean live = Build.VERSION.SDK_INT >= 31 && !reduced && canvas.isHardwareAccelerated()
                && LiteMode.isEnabled(LiteMode.FLAG_CHAT_BLUR) && owner.getWidth() > 0 && owner.getHeight() > 0
                && owner.getHeight() <= 2 * owner.getResources().getDisplayMetrics().heightPixels;
        float progress = 1f;
        if (live) {
            long now = SystemClock.uptimeMillis();
            if (startedAt < 0) startedAt = now;
            float t = Math.min(1f, (now - startedAt) / 160f);
            progress = t * t * (3f - 2f * t);
            if (progress < 1f && owner.isShown()) owner.postInvalidateOnAnimation();
        } else if (reduced) {
            // Restart the reveal if the user later re-enables live glass.
            startedAt = -1;
        }

        int tint = sectionTint(page, surface, dark);
        float opacity = NebulaGlass.custom() ? Math.max(.32f, NebulaGlass.opacity()) : dark ? .54f : .76f;
        if (live) {
            int nextAccent = owner instanceof NebulaCard ? NebulaSettingsStyle.accent(owner.getContext()) : 0;
            if (hardware == null || nextAccent != accent) {
                hardware = new Hardware(owner instanceof NebulaCard && !NebulaShape.separateRows() ? 1 : 12);
                accent = nextAccent;
            }
            if (hardware.draw(canvas, owner, bounds, top, bottom, page, tint, dark, opacity, alpha, progress)) return;
        }

        radii[0] = radii[1] = radii[2] = radii[3] = top;
        radii[4] = radii[5] = radii[6] = radii[7] = bottom;
        path.rewind();
        path.addRoundRect(bounds, radii, Path.Direction.CW);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Theme.multAlpha(tint, alpha * opacity));
        canvas.drawPath(path, paint);
        if (NebulaGlass.highlights() && (top > 0f || bottom > 0f)) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(AndroidUtilities.dpf2(.6f));
            paint.setColor(Theme.multAlpha(dark ? 0x30ffffff : 0x26000000, alpha));
            canvas.drawPath(path, paint);
        }
    }

    public static int sectionTint(int page, int surface, boolean dark) {
        return ColorUtils.blendARGB(surface | 0xff000000, page | 0xff000000, dark ? .20f : .11f);
    }

    @TargetApi(31)
    private static final class Hardware {
        // A RenderNode per visible card keeps each recorded draw's geometry independent.
        private final BlurredBackgroundDrawable[] cards;
        private final int[] colors;
        private final int[] rims;

        Hardware(int capacity) {
            cards = new BlurredBackgroundDrawable[capacity];
            colors = new int[capacity];
            rims = new int[capacity];
        }
        private final GlassSourceColor fallback = new GlassSourceColor();
        private final GlassSourceRenderNode source = new GlassSourceRenderNode(fallback);
        private final BlurredBackgroundDrawableViewFactory factory = new BlurredBackgroundDrawableViewFactory(source);
        private long frameTime = -1;
        private int index;
        private Drawable background;
        private int page, width, height;
        private float blur = -1;

        boolean draw(Canvas canvas, View owner, RectF bounds, float top, float bottom,
                     int page, int tint, boolean dark, float opacity, float alpha, float progress) {
            long frame = owner.getDrawingTime();
            if (frame == 0) frame = SystemClock.uptimeMillis();
            if (frameTime != frame) {
                frameTime = frame;
                index = 0;
            }
            if (index >= cards.length) return false;
            int width = owner.getWidth(), height = owner.getHeight();
            Drawable background = owner.getBackground();
            float blur = AndroidUtilities.dpf2(NebulaGlass.blur());
            if (this.blur != blur) {
                this.blur = blur;
                source.setBlur(blur);
            }
            if (this.background != background || this.page != page || this.width != width || this.height != height) {
                this.background = background;
                this.page = page;
                this.width = width;
                this.height = height;
                fallback.setColor(page);
                Canvas backdrop = source.beginRecording(width, height);
                try {
                    backdrop.drawColor(page);
                    // Capture only the layer behind the cards. Drawing the list here would feed its own glass back in.
                    if (owner instanceof NebulaCard) {
                        GradientDrawable gradient = NebulaSettingsStyle.pageGradient(owner.getContext());
                        gradient.setBounds(0, 0, width, height);
                        gradient.draw(backdrop);
                    } else if (background instanceof ColorDrawable || background instanceof GradientDrawable
                            || background instanceof NebulaProfileStyle.PageBackground
                            || background instanceof NebulaProfileStyle.SectionsPage) {
                        background.draw(backdrop);
                    }
                } finally {
                    source.endRecording();
                }
            }
            final int slot = index++;
            BlurredBackgroundDrawable card = cards[slot];
            boolean newCard = card == null;
            if (newCard) {
                factory.setLiquidGlassEffectAllowed(true);
                cards[slot] = card = factory.create();
                card.setThickness(AndroidUtilities.dp(3));
            }
            int fill = Theme.multAlpha(tint, 1f - (1f - opacity) * progress);
            int rim = NebulaGlass.highlights() ? (dark ? 0x38ffffff : 0x2affffff) : Color.TRANSPARENT;
            if (newCard || colors[slot] != fill || rims[slot] != rim) {
                colors[slot] = fill;
                rims[slot] = rim;
                card.setColorProvider(new NebulaMenuStyle.Material(null)
                        .setBackgroundColor((provider, isDark) -> fill)
                        .setStrokeColorTop(rim, rim)
                        .setStrokeColorBottom(rim == Color.TRANSPARENT ? 0 : 0x14000000,
                                rim == Color.TRANSPARENT ? 0 : 0x14000000)
                        .setStrokeWidth(AndroidUtilities.dpf2(.6f), AndroidUtilities.dpf2(.4f))
                        .setShadowColor(Color.TRANSPARENT, Color.TRANSPARENT).build());
            }
            card.setBounds(Math.round(bounds.left), Math.round(bounds.top), Math.round(bounds.right), Math.round(bounds.bottom));
            card.setRadius(top, top, bottom, bottom);
            card.setIntensity(progress * (NebulaGlass.custom() ? NebulaGlass.refraction() : .08f));
            card.setAlpha(Math.round(alpha * 255f));
            card.draw(canvas);
            return true;
        }
    }
}
