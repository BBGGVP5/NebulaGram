package app.nebulagram.ui;

import android.animation.ValueAnimator;
import android.annotation.TargetApi;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.PixelFormat;
import android.graphics.Shader;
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
    private final boolean allowWhiteSweep;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF cardBounds = new RectF();
    private final float[] radii = new float[8];
    private Hardware hardware;
    private long startedAt = -1;
    private int accent;
    private final NebulaLens highlights = new NebulaLens();
    private final int[] location = new int[2];
    private final android.graphics.Matrix specularTransform = new android.graphics.Matrix();
    private final Shader specular = new LinearGradient(0f,0f,1f,0f,
            new int[] {0x00ffffff,0x04ffffff,0x1fffffff,0x06c1e4ff,0x00ffffff},
            new float[] {0f,.26f,.48f,.64f,1f}, Shader.TileMode.CLAMP);

    public NebulaSectionGlass(View owner) {
        this(owner, true);
    }

    NebulaSectionGlass(View owner, boolean allowWhiteSweep) {
        this.owner = owner;
        this.allowWhiteSweep = allowWhiteSweep;
    }

    public static boolean enabled() {
        return NebulaGlass.animations();
    }

    /** One opaque page behind the entire list, not one bitmap or blur per row.
     * Keep any wallpaper, selector or other background the controller owns. */
    public static boolean installSettingsBackdrop(View list, Theme.ResourcesProvider provider) {
        Drawable old = list.getBackground();
        if (old instanceof SettingsBackdrop) return true;
        if (old != null && !(old instanceof NebulaProfileStyle.SectionsPage)) return false;
        list.setBackground(new SettingsBackdrop(provider, null));
        return true;
    }

    /** Keep the theme's surface intact. All highlights are clipped to their controls. */
    static void applyNebulaBackdrop(View page) {
        NebulaTheme palette = NebulaTheme.of(page.getContext());
        Drawable old = page.getBackground();
        if (old instanceof SettingsBackdrop && ((SettingsBackdrop) old).palette == palette) {
            old.invalidateSelf();
        } else {
            page.setBackground(new SettingsBackdrop(null, palette));
        }
    }

    /** Repaint the stationary page under a scrolled header when live blur is unavailable. */
    static boolean drawSettingsHeader(Canvas canvas, View page, int height) {
        Drawable wash = page.getBackground();
        if (!(wash instanceof SettingsBackdrop)) return false;
        int save = canvas.save();
        canvas.clipRect(0, 0, page.getWidth(), height);
        wash.draw(canvas);
        canvas.restoreToCount(save);
        return true;
    }

    private static final class SettingsBackdrop extends Drawable {
        private final Theme.ResourcesProvider provider;
        private final NebulaTheme palette;
        private final Paint wash = new Paint(Paint.ANTI_ALIAS_FLAG);


        SettingsBackdrop(Theme.ResourcesProvider provider, NebulaTheme palette) {
            this.provider = provider;
            this.palette = palette;
        }

        int accent() {
            return (palette != null ? palette.primary()
                    : Theme.getColor(Theme.key_windowBackgroundWhiteBlueText4, provider)) | Color.BLACK;
        }

        @Override public void draw(Canvas canvas) {
            int color = (palette != null ? palette.surface()
                    : Theme.getColor(Theme.key_windowBackgroundGray, provider)) | Color.BLACK;
            int alpha = wash.getAlpha();
            wash.setColor(color);
            wash.setAlpha(alpha);
            canvas.drawRect(getBounds(), wash);
        }

        @Override public void setAlpha(int alpha) { wash.setAlpha(alpha); invalidateSelf(); }
        @Override public void setColorFilter(ColorFilter filter) { wash.setColorFilter(filter); invalidateSelf(); }
        @Override public int getOpacity() { return PixelFormat.OPAQUE; }
    }

    public void draw(Canvas canvas, RectF bounds, float top, float bottom, float alpha,
                     int page, int surface, boolean dark) {
        if (bounds.isEmpty() || alpha <= 0f) return;
        // RecyclerListView may lend AndroidUtilities.rectTmp; the blur stack uses it too.
        cardBounds.set(bounds);
        bounds = cardBounds;
        final boolean reduced = NebulaGlass.reduced() || (Build.VERSION.SDK_INT >= 26 && !ValueAnimator.areAnimatorsEnabled());
        // A flat page has no backdrop detail to refract. Composite it directly rather than
        // allocating an offscreen texture per scrolling card.
        Drawable backdrop = owner.getBackground();
        final boolean textured = backdrop instanceof GradientDrawable || backdrop instanceof NebulaProfileStyle.PageBackground
                || backdrop instanceof NebulaProfileStyle.SectionsPage || backdrop instanceof SettingsBackdrop;
        final boolean live = textured && Build.VERSION.SDK_INT >= 31 && !reduced && canvas.isHardwareAccelerated()
                && LiteMode.isEnabled(LiteMode.FLAG_CHAT_BLUR) && owner.getWidth() > 0 && owner.getHeight() > 0
                && owner.getHeight() <= 2 * owner.getResources().getDisplayMetrics().heightPixels;
        float progress = 1f;
        if (!reduced && owner.isAttachedToWindow()) {
            long now = SystemClock.uptimeMillis();
            if (startedAt < 0) startedAt = now;
            float t = Math.min(1f, (now - startedAt) / 420f);
            progress = t * t * (3f - 2f * t);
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
        float opacity = NebulaGlass.custom() ? Math.max(.32f, NebulaGlass.opacity()) : dark ? .55f : .76f;
        if (reduced) opacity = Math.max(opacity, .88f);
        boolean painted = false;
        if (live) {
            int nextAccent = backdrop instanceof SettingsBackdrop ? ((SettingsBackdrop) backdrop).accent()
                    : owner instanceof NebulaCard ? NebulaSettingsStyle.accent(owner.getContext()) : 0;
            if (hardware == null || nextAccent != accent) {
                hardware = new Hardware(owner instanceof NebulaCard && !NebulaShape.separateRows() ? 1 : 12);
                accent = nextAccent;
            }
            painted = hardware.draw(canvas, owner, bounds, top, bottom, page, tint, dark, opacity, alpha, progress);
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
            owner.getLocationInWindow(location);
            float shift = (location[1] + bounds.centerY()) / Math.max(1f,owner.getRootView().getHeight()) - .5f;
            // Settings and profile keep the glass tint and edge without a travelling white band.
            final boolean sweep = allowWhiteSweep && !(owner instanceof NebulaCard)
                    && !(backdrop instanceof SettingsBackdrop);
            if (sweep && !reduced && NebulaGlass.highlights()) {
                float band = bounds.width() * .93f;
                float center = bounds.left + bounds.width() * (.4f + .62f * shift - (1f - progress) * 1.15f);
                specularTransform.setScale(band, band);
                specularTransform.postRotate(28f);
                specularTransform.postTranslate(center - band*.44f, bounds.centerY() - band*.235f);
                specular.setLocalMatrix(specularTransform);
                paint.setStyle(Paint.Style.FILL);
                paint.setShader(specular);
                paint.setAlpha(Math.round(alpha * (dark ? 185f : 235f)));
                canvas.drawPath(path,paint);
                paint.setShader(null);
                paint.setAlpha(255);
            }
            float highlightShift = sweep ? shift + (1f - progress) * .32f : 0f;
            highlights.draw(canvas, path, bounds, dark, alpha, highlightShift,
                    false, !reduced && (owner instanceof NebulaCard || backdrop instanceof SettingsBackdrop
                            || backdrop instanceof NebulaProfileStyle.PageBackground || backdrop instanceof NebulaProfileStyle.SectionsPage));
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
                    if (background instanceof ColorDrawable || background instanceof GradientDrawable
                            || background instanceof NebulaProfileStyle.PageBackground
                            || background instanceof NebulaProfileStyle.SectionsPage || background instanceof SettingsBackdrop) {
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
                card.setThickness(AndroidUtilities.dp(2));
            }
            int fill = Theme.multAlpha(tint, 1f - (1f - opacity) * progress);
            if (newCard || colors[slot] != fill) {
                colors[slot] = fill;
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
