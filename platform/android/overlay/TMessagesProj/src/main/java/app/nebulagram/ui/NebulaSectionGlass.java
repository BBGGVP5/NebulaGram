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
    private final RectF cardBounds = new RectF();
    private final float[] radii = new float[8];
    private Hardware hardware;
    private long startedAt = -1;
    private final NebulaLens highlights = new NebulaLens();

    public NebulaSectionGlass(View owner) {
        this(owner, false);
    }

    NebulaSectionGlass(View owner, boolean allowWhiteSweep) {
        this.owner = owner;
    }

    public static boolean enabled() {
        return NebulaGlass.animations();
    }

    public void draw(Canvas canvas, RectF bounds, float top, float bottom, float alpha,
                     int page, int surface, boolean dark) {
        draw(canvas, bounds, top, bottom, alpha, page, surface, dark, null);
    }

    /** Gift children retain their own RenderNodes when the parent list scrolls.
     * Each needs a stable lens, but all tiles can sample the same page recording. */
    public final class GiftTile {
        private BlurredBackgroundDrawable lens;
        private int color;

        public void draw(Canvas canvas, View child, RectF bounds, float alpha, Theme.ResourcesProvider provider) {
            if (alpha <= 0f || bounds.isEmpty()) return;
            int page = NebulaProfileStyle.pageColor(owner);
            if (page == 0) page = Theme.getColor(Theme.key_windowBackgroundGray, provider);
            boolean dark = provider == null ? Theme.isCurrentThemeDark() : provider.isDark();
            float x = 0f, y = 0f;
            for (View v = child; v != owner; ) {
                if (!(v.getParent() instanceof View)) { x = y = 0f; break; }
                x += v.getX();
                y += v.getY();
                v = (View) v.getParent();
                x -= v.getScrollX();
                y -= v.getScrollY();
            }
            int save = canvas.save();
            canvas.translate(-x, -y);
            cardBounds.set(bounds);
            cardBounds.offset(x, y);
            float corner = Math.min(AndroidUtilities.dp(18), Math.min(bounds.width(), bounds.height()) * .5f);
            NebulaSectionGlass.this.draw(canvas, cardBounds, corner, corner, alpha, page,
                    Theme.getColor(Theme.key_windowBackgroundWhite, provider), dark, this);
            canvas.restoreToCount(save);
        }
    }

    private void draw(Canvas canvas, RectF bounds, float top, float bottom, float alpha,
                      int page, int surface, boolean dark, GiftTile tile) {
        if (bounds.isEmpty() || alpha <= 0f) return;
        // RecyclerListView may lend AndroidUtilities.rectTmp; the blur stack uses it too.
        cardBounds.set(bounds);
        bounds = cardBounds;
        final boolean reduced = NebulaGlass.reduced() || (Build.VERSION.SDK_INT >= 26 && !ValueAnimator.areAnimatorsEnabled());
        // A flat page has no backdrop detail to refract. Composite it directly rather than
        // allocating an offscreen texture per scrolling card.
        Drawable backdrop = owner.getBackground();
        final boolean textured = backdrop instanceof GradientDrawable || backdrop instanceof NebulaProfileStyle.PageBackground
                || backdrop instanceof NebulaProfileStyle.SectionsPage;
        final boolean live = textured && Build.VERSION.SDK_INT >= 31 && !reduced && canvas.isHardwareAccelerated()
                && LiteMode.isEnabled(LiteMode.FLAG_CHAT_BLUR) && owner.getWidth() > 0 && owner.getHeight() > 0
                && owner.getHeight() <= 2 * owner.getResources().getDisplayMetrics().heightPixels;
        float progress = 1f;
        if (live && owner.isAttachedToWindow()) {
            long now = SystemClock.uptimeMillis();
            if (startedAt < 0) startedAt = now;
            float t = Math.min(1f, (now - startedAt) / 420f);
            progress = t * t * (3f - 2f * t);
            // Tiles are recorded by child views; never restart the reveal as they are recycled.
            if (tile != null) progress = 1f;
            if (progress < 1f && owner.isShown()) owner.postInvalidateOnAnimation();
        } else if (reduced) {
            // Restart the reveal if the user later re-enables live glass.
            startedAt = -1;
        }

        // Preserve the profile hue underneath both the hardware and low-power paths.
        int tint = (backdrop instanceof NebulaProfileStyle.PageBackground
                || NebulaProfileStyle.pageColor(owner) != 0) && NebulaProfileArt.iosProfile()
                ? ColorUtils.blendARGB(page | 0xff000000, dark ? Color.BLACK : Color.WHITE, dark ? .54f : .91f) | 0xff000000
                : sectionTint(page, surface, dark);
        if (tile != null) {
            int base = ColorUtils.blendARGB(page | 0xff000000, surface | 0xff000000, .35f);
            tint = ColorUtils.blendARGB(base, Color.WHITE, dark ? .15f : .76f);
        }
        float opacity = NebulaGlass.custom() ? Math.max(.32f, NebulaGlass.opacity()) : dark ? .55f : .76f;
        if (reduced) opacity = Math.max(opacity, .88f);
        boolean painted = false;
        if (live) {
            if (hardware == null) hardware = new Hardware(12);
            painted = hardware.draw(canvas, owner, bounds, top, bottom, page, tint, dark, opacity, alpha, progress, tile);
        }

        radii[0] = radii[1] = radii[2] = radii[3] = top;
        radii[4] = radii[5] = radii[6] = radii[7] = bottom;
        path.rewind();
        path.addRoundRect(bounds, radii, Path.Direction.CW);
        if (!painted) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Theme.multAlpha(tint, alpha * opacity));
            canvas.drawPath(path, paint);
        }
        if (top > 0f || bottom > 0f) {
            highlights.draw(canvas, path, bounds, dark, alpha, (progress - 1f) * .28f,
                    false, !reduced && (backdrop instanceof NebulaProfileStyle.PageBackground
                            || backdrop instanceof NebulaProfileStyle.SectionsPage));
        }
    }

    public static int sectionTint(int page, int surface, boolean dark) {
        int base = ColorUtils.blendARGB(surface | 0xff000000, page | 0xff000000, dark ? .12f : .055f);
        // Keep a faint cool tint on black, but let custom themes and light backgrounds dominate.
        return ColorUtils.blendARGB(base, dark ? 0xff8ebbd9 : 0xffd5ecff, dark ? .028f : .035f);
    }

    @TargetApi(31)
    private static final class Hardware {
        // A RenderNode per visible card keeps each recorded draw's geometry independent.
        private final BlurredBackgroundDrawable[] cards;
        private final int[] colors;

        Hardware(int capacity) {
            cards = new BlurredBackgroundDrawable[capacity];
            colors = new int[capacity];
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
                     int page, int tint, boolean dark, float opacity, float alpha, float progress, GiftTile tile) {
            long frame = owner.getDrawingTime();
            if (frame == 0) frame = SystemClock.uptimeMillis();
            if (frameTime != frame) {
                frameTime = frame;
                index = 0;
            }
            if (tile == null && index >= cards.length) return false;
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
                    if (background instanceof ColorDrawable || background instanceof GradientDrawable
                            || background instanceof NebulaProfileStyle.PageBackground
                            || background instanceof NebulaProfileStyle.SectionsPage) {
                        background.draw(backdrop);
                    }
                } finally {
                    source.endRecording();
                }
            }
            final int slot = tile == null ? index++ : -1;
            BlurredBackgroundDrawable card = tile == null ? cards[slot] : tile.lens;
            boolean newCard = card == null;
            if (newCard) {
                factory.setLiquidGlassEffectAllowed(true);
                card = factory.create();
                if (tile == null) cards[slot] = card;
                else tile.lens = card;
                card.setThickness(AndroidUtilities.dp(6));
            }
            int fill = Theme.multAlpha(tint, 1f - (1f - opacity) * progress);
            if (newCard || (tile == null ? colors[slot] : tile.color) != fill) {
                if (tile == null) colors[slot] = fill;
                else tile.color = fill;
                card.setColorProvider(new NebulaMenuStyle.Material(null)
                        .setBackgroundColor((provider, isDark) -> fill)
                        .setStrokeColorTop(Color.TRANSPARENT, Color.TRANSPARENT)
                        .setStrokeColorBottom(Color.TRANSPARENT, Color.TRANSPARENT)
                        .setStrokeWidth(0f, 0f)
                        .setShadowColor(Color.TRANSPARENT, Color.TRANSPARENT).build());
            }
            card.setBounds(Math.round(bounds.left), Math.round(bounds.top), Math.round(bounds.right), Math.round(bounds.bottom));
            card.setRadius(top, top, bottom, bottom);
            card.setIntensity(progress * NebulaGlass.refraction());
            card.setAlpha(Math.round(alpha * 255f));
            card.draw(canvas);
            return true;
        }
    }
}
