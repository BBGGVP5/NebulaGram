package app.nebulagram.ui;

import android.animation.ValueAnimator;
import android.annotation.TargetApi;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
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
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF cardBounds = new RectF();
    private final float[] radii = new float[8];
    private Hardware hardware;
    private long startedAt = -1;
    private int accent;
    private final NebulaLens highlights = new NebulaLens();

    public NebulaSectionGlass(View owner) {
        this.owner = owner;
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

    /** Own settings use translucent, untextured cards over a single stationary light field.
     * Moving the list therefore changes what shines through without copying the list or
     * creating one blur texture per row. Never sample text, icons or other controls. */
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
        private final Paint base = new Paint();
        private int accent, page, width, height;

        SettingsBackdrop(Theme.ResourcesProvider provider, NebulaTheme palette) {
            this.provider = provider;
            this.palette = palette;
        }

        int accent() {
            return (palette != null ? palette.primary()
                    : Theme.getColor(Theme.key_windowBackgroundWhiteBlueText4, provider)) | Color.BLACK;
        }

        @Override public void draw(Canvas canvas) {
            int w = getBounds().width(), h = getBounds().height();
            if (w <= 0 || h <= 0) return;
            int color = (palette != null ? palette.surface()
                    : Theme.getColor(Theme.key_windowBackgroundGray, provider)) | Color.BLACK;
            boolean glass = enabled();
            if (!glass || wash.getAlpha() < 255 || wash.getColorFilter() != null) {
                base.setColor(color);
                canvas.drawRect(getBounds(), base);
                if (!glass) return;
            }
            int tint = accent();
            if (width != w || height != h || page != color || accent != tint) {
                width = w; height = h; page = color; accent = tint;
                if (palette != null) {
                    // A cool reflection at the far end, with an untinted middle for long pages.
                    boolean dark = palette.isDark();
                    wash.setShader(new LinearGradient(0, 0, w * .8f, h,
                            new int[]{ColorUtils.blendARGB(color, tint, dark ? .18f : .105f),
                                    color, ColorUtils.blendARGB(color, tint, dark ? .105f : .058f)},
                            new float[]{0f, .55f, 1f}, Shader.TileMode.CLAMP));
                } else {
                    boolean dark = provider != null ? provider.isDark() : Theme.isCurrentThemeDark();
                    wash.setShader(new RadialGradient(w * .18f, h * .08f, Math.max(w, h * .83f),
                            ColorUtils.blendARGB(color, tint, dark ? .16f : .10f), color,
                            Shader.TileMode.CLAMP));
                }
            }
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
        float opacity = NebulaGlass.custom() ? Math.max(.32f, NebulaGlass.opacity()) : dark ? .73f : .86f;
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
            float shift = owner.getHeight() == 0 ? 0 : bounds.centerY() / owner.getHeight() - .5f;
            highlights.draw(canvas, path, bounds, dark, alpha, shift + (1f - progress) * .32f,
                    false, !reduced && (owner instanceof NebulaCard || backdrop instanceof SettingsBackdrop));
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
