package app.nebulagram.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.ColorFilter;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;

import androidx.core.graphics.ColorUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ImageReceiver;
import org.telegram.ui.ActionBar.SimpleTextView;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.BackupImageView;
import org.telegram.ui.Components.ProfileActionsView;

/** Decorative rendering only; Telegram owns the content and interaction. */
public final class NebulaProfileArt {
    private NebulaProfileArt() { }

    private static int dp(float value) { return AndroidUtilities.dp(value); }
    private static float clamp(float value) { return Math.max(0f, Math.min(1f, value)); }
    private static int accent(Theme.ResourcesProvider provider) {
        // A peer can override profile colors. The decoration should follow
        // the app theme instead of inheriting that peer's pink accent.
        return Theme.getColor(Theme.key_windowBackgroundWhiteBlueText);
    }
    private static int surface(Theme.ResourcesProvider provider) {
        return Theme.getColor(Theme.key_windowBackgroundWhite);
    }
    /** Ночная тема — по светлоте фона карточек, без обращения к глобальной теме. */
    static boolean dark(Theme.ResourcesProvider provider) {
        return ColorUtils.calculateLuminance(surface(provider) | 0xff000000) < .5;
    }

    public static int sectionColor(Context context, Theme.ResourcesProvider provider) {
        NebulaTheme material = NebulaTheme.of(context);
        return ColorUtils.blendARGB(surface(provider), accent(provider), .065f);
    }

    /** Tinted surfaces remain in the native section drawing/blur capture path. */
    public static final class Surface {
        private final Theme.ResourcesProvider provider;
        private final NebulaTheme material;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final float[] radii = new float[8];
        private final java.util.function.IntSupplier page;
        public Surface(Context context, Theme.ResourcesProvider provider) {
            this(context, provider, null);
        }
        /** page — цвет страницы профиля под карточкой; 0 — обычный фон. */
        public Surface(Context context, Theme.ResourcesProvider provider, java.util.function.IntSupplier page) {
            this.provider = provider;
            this.page = page;
            material = NebulaTheme.of(context);
        }

        private int accentColor() { return accent(provider); }
        private int surfaceColor() { return surface(provider); }

        public void draw(Canvas canvas, RectF rect, float top, float bottom, float alpha) {
            draw(canvas, rect, top, bottom, alpha, false);
        }

        void draw(Canvas canvas, RectF rect, float top, float bottom, float alpha, boolean grouped) {
            radii[0] = radii[1] = radii[2] = radii[3] = top;
            radii[4] = radii[5] = radii[6] = radii[7] = bottom;
            path.rewind();
            path.addRoundRect(rect, radii, Path.Direction.CW);
            paint.setStyle(Paint.Style.FILL);
            final int backdrop = page == null ? 0 : page.getAsInt();
            if (grouped) {
                // A section belongs to the scrolling content, not the floating
                // controls. Keep the page hue and paint just one continuous fill.
                int tint = surfaceColor();
                if (backdrop != 0) {
                    int red = backdrop >> 16 & 255, green = backdrop >> 8 & 255, blue = backdrop & 255;
                    int chroma = Math.max(red, Math.max(green, blue)) - Math.min(red, Math.min(green, blue));
                    if (dark(provider) && iosProfile() && chroma > 16 && ColorUtils.calculateLuminance(backdrop | 0xff000000) > .045) {
                        // Retain the profile hue below the photo and keep white labels legible.
                        tint = ColorUtils.blendARGB(backdrop, Color.BLACK, .38f);
                    } else if (dark(provider) && ColorUtils.calculateLuminance(backdrop | 0xff000000) < .06) {
                        tint = ColorUtils.blendARGB(backdrop, Color.WHITE, .075f);
                    } else {
                        tint = ColorUtils.blendARGB(backdrop, tint, dark(provider) ? .68f : .87f);
                    }
                }
                paint.setColor(Theme.multAlpha(tint | 0xff000000, alpha));
                canvas.drawPath(path, paint);
                return;
            }
            if (backdrop != 0) {
                // На цветной странице карточка — затемнённый тон того же цвета
                // ночью и почти белая плашка днём; текст темы читается на обеих.
                paint.setColor(Theme.multAlpha(dark(provider) ? (iosProfile() ? 0x570b0004 : 0x42000000) : 0xebffffff, alpha));
                canvas.drawPath(path, paint);
                return;
            }
            paint.setColor(Theme.multAlpha(ColorUtils.blendARGB(surfaceColor(), accentColor(), .065f), alpha));
            canvas.drawPath(path, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(1));
            paint.setColor(Theme.multAlpha(accentColor(), alpha * .12f));
            canvas.drawPath(path, paint);
            paint.setStyle(Paint.Style.FILL);
        }
    }

    /** Follows native avatar/title coordinates and disappears into native collapse. */
    public static final class Hero {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final Path bannerClip = new Path();
        private LinearGradient gradient, bottomFade;
        private int previousFadeColor;
        private float previousFadeTop, previousFadeBottom;
        private int previousStart, previousEnd, previousWidth;
        private float previousTop, previousBottom;

        private final RectF savedRegion = new RectF();
        private final int[] savedRadii = new int[4];
        private final int[] squareRadii = new int[4];
        private float foregroundAlpha;
        private java.util.function.IntSupplier page;
        private java.util.function.DoubleToIntFunction pageAt;

        /** Цвет страницы профиля: баннер перетекает в него, а не в серый фон. */
        public void page(java.util.function.IntSupplier value) { page = value; }
        public void pageAt(java.util.function.DoubleToIntFunction value) { pageAt = value; }

        private int pageColorAt(float y) {
            final int sampled = pageAt != null ? pageAt.applyAsInt(y) : 0;
            return sampled != 0 ? sampled : page != null ? page.getAsInt() : 0;
        }

        private java.util.function.Consumer<ImageReceiver> bannerPhoto;
        /** Фото баннера: из него берётся цвет страницы, если у профиля нет своего. */
        public void bannerPhoto(java.util.function.Consumer<ImageReceiver> value) { bannerPhoto = value; }

        public void draw(Canvas canvas, int width, View avatar, SimpleTextView title,
                         View subtitle, View actions, BackupImageView galleryPhoto, float headerBottom,
                         float progress, float expanded, float media, float opening,
                         Theme.ResourcesProvider provider) {
            foregroundAlpha = 0;
            Actions buttons = actions instanceof Actions ? (Actions) actions : null;
            if (buttons != null) buttons.bannerReady = false;
            final float alpha = clamp((progress - .25f) / .75f)
                    * (1f - clamp(media)) * clamp(opening);
            if (avatar == null || title == null || subtitle == null
                    || alpha <= .01f || width < dp(240) || headerBottom <= dp(64)) {
                if (buttons != null) buttons.setBannerActive(false);
                return;
            }
            final float top = Math.max(dp(4), avatar.getY() - dp(14));
            // The native header includes the music row below the actions.
            // Its bounds also follow the search/media transition and expansion.
            final float bottom = headerBottom;
            rect.set(0, 0, width, bottom);
            BackupImageView collapsedPhoto = findPhoto(avatar);
            if (collapsedPhoto != null && !collapsedPhoto.getImageReceiver().hasImageLoaded()) collapsedPhoto = null;
            if (galleryPhoto != null && !galleryPhoto.getImageReceiver().hasImageLoaded()) galleryPhoto = null;
            // The banner switch controls the photo independently of card styling.
            // bannerPage keeps the peer's own colour when one is available.
            final boolean banner = NebulaAppearance.profilePhotoBanner()
                    && (collapsedPhoto != null || galleryPhoto != null);
            if (buttons != null) buttons.setBannerActive(banner);
            // Keep Telegram's peer colour/emoji decoration when no photo is available.
            if (!banner) {
                primaryFrame.begin(null);
                secondaryFrame.begin(null);
                if (iosProfile() && expanded > 0f) iosExpandFade(width, title, bottom, clamp(expanded) * (1f - clamp(media)), provider);
                return;
            }
            final ImageReceiver collapsedReceiver = (collapsedPhoto != null ? collapsedPhoto : galleryPhoto).getImageReceiver();
            final ImageReceiver galleryReceiver = galleryPhoto != null ? galleryPhoto.getImageReceiver() : collapsedReceiver;
            if (bannerPhoto != null) bannerPhoto.accept(collapsedReceiver);
            final float expansion = clamp(expanded);
            final NebulaTheme material = NebulaTheme.of(avatar.getContext());
            final int accent = accent(provider);
            int base = material.isDynamic() ? material.surfaceContainer() : surface(provider);
            final int titleColor = title.getTextPaint().getColor() | 0xff000000;
            if (ColorUtils.calculateContrast(titleColor, base | 0xff000000) < 4.5) {
                base = ColorUtils.blendARGB(base,
                        ColorUtils.calculateLuminance(titleColor) > .5 ? Color.BLACK : Color.WHITE, .85f);
            }
            final int start = ColorUtils.blendARGB(base, accent, .2f);
            if (gradient == null || previousStart != start || previousEnd != base || previousWidth != width ||
                    previousTop != top || previousBottom != bottom) {
                gradient = new LinearGradient(0, top, width, bottom, start, base, Shader.TileMode.CLAMP);
                previousStart = start; previousEnd = base; previousWidth = width;
                previousTop = top; previousBottom = bottom;
            }
            final int pageColor = pageColorAt(bottom);
            final int page = pageColor != 0 ? pageColor : Theme.getColor(Theme.key_windowBackgroundGray, provider) | 0xff000000;
            final float fadeTop = Math.max(0, bottom - dp(156));
            if (bottomFade == null || previousFadeColor != page || previousFadeTop != fadeTop
                    || previousFadeBottom != bottom) {
                // Keep the original photo and page colour. Don't wash the white
                // action captions out when the selected page tint is very bright.
                final int underControls = ColorUtils.calculateLuminance(page | 0xff000000) > .32
                        ? ColorUtils.blendARGB(page, Color.BLACK, .64f) : page;
                bottomFade = new LinearGradient(0, fadeTop, 0, bottom,
                        new int[] {ColorUtils.setAlphaComponent(underControls, 0),
                                ColorUtils.setAlphaComponent(underControls, 28),
                                ColorUtils.setAlphaComponent(underControls, 102),
                                ColorUtils.setAlphaComponent(underControls, 176), page, page},
                        new float[] {0f, .27f, .61f, .80f, .96f, 1f}, Shader.TileMode.CLAMP);
                previousFadeColor = page;
                previousFadeTop = fadeTop; previousFadeBottom = bottom;
            }
            foregroundAlpha = alpha;
            // Telegram keeps the gallery transparent until its animation ends.
            // Retain a full backdrop underneath it throughout either direction.
            primaryFrame.begin(collapsedReceiver);
            secondaryFrame.begin(galleryReceiver == collapsedReceiver ? null : galleryReceiver);
            drawBannerBackdrop(canvas, collapsedReceiver, galleryReceiver, rect, expansion, alpha);
            if (buttons != null && canvas.isHardwareAccelerated()) {
                buttons.captureBanner(this, collapsedReceiver, galleryReceiver, rect, expansion);
            }
        }

        /**
         * Раскрытое фото как в iOS: низ снимка растворяется в цвете страницы над именем,
         * имя, плашки и кнопки лежат уже на цвете профиля.
         */
        private void iosExpandFade(int width, SimpleTextView title, float bottom, float alpha, Theme.ResourcesProvider provider) {
            if (alpha <= .01f) return;
            final int pageColor = pageColorAt(bottom);
            final int color = pageColor != 0 ? pageColor : Theme.getColor(Theme.key_windowBackgroundGray, provider) | 0xff000000;
            final float titleTop = title.getY();
            final float fadeTop = Math.max(0, titleTop - dp(130));
            final float fadeEnd = Math.min(bottom, titleTop + dp(6));
            if (fadeEnd <= fadeTop) return;
            rect.set(0, fadeTop, width, bottom);
            if (bottomFade == null || previousFadeColor != color || previousFadeTop != fadeTop || previousFadeBottom != fadeEnd) {
                bottomFade = new LinearGradient(0, fadeTop, 0, fadeEnd,
                        new int[] {ColorUtils.setAlphaComponent(color, 0), ColorUtils.setAlphaComponent(color, 90),
                                ColorUtils.setAlphaComponent(color, 205), color},
                        new float[] {0f, .4f, .75f, 1f}, Shader.TileMode.CLAMP);
                previousFadeColor = color;
                previousFadeTop = fadeTop;
                previousFadeBottom = fadeEnd;
            }
            foregroundAlpha = alpha;
        }

        public void clear(View actions) {
            primaryFrame.begin(null);
            secondaryFrame.begin(null);
            foregroundAlpha = 0;
            if (actions instanceof Actions) {
                ((Actions) actions).bannerReady = false;
                ((Actions) actions).setBannerActive(false);
            }
        }

        /** After native photo/blur children, before controls, music and title. */
        public void drawForeground(Canvas canvas) {
            if (foregroundAlpha <= 0 || bottomFade == null) return;
            paint.setShader(bottomFade);
            paint.setAlpha(Math.round(255 * foregroundAlpha));
            canvas.drawRect(rect.left, rect.top, rect.right, rect.bottom + 1f, paint);
            paint.setShader(null);
        }

        private void drawBannerTreatment(Canvas canvas, RectF bounds, float alpha) {
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(null);
            paint.setColor(Color.BLACK);
            paint.setAlpha(Math.round(110 * alpha));
            canvas.drawRect(bounds, paint);
            paint.setShader(gradient);
            paint.setAlpha(Math.round(255 * alpha * .20f));
            canvas.drawRect(bounds, paint);
            paint.setShader(null);
        }

        private void drawBannerBackdrop(Canvas canvas, ImageReceiver collapsed, ImageReceiver gallery,
                                       RectF bounds, float expansion, float alpha) {
            if (collapsed == gallery || expansion <= 0f) {
                drawPhotoBanner(canvas, collapsed, bounds, .78f * alpha);
            } else if (expansion >= 1f) {
                drawPhotoBanner(canvas, gallery, bounds, .78f * alpha);
            } else {
                // Crossfade at constant group opacity; tint/veil are painted once.
                int save = canvas.saveLayerAlpha(bounds, Math.round(255 * .78f * alpha));
                try {
                    drawPhotoBanner(canvas, collapsed, bounds, 1f);
                    drawPhotoBanner(canvas, gallery, bounds, expansion);
                } finally {
                    canvas.restoreToCount(save);
                }
            }
            drawBannerTreatment(canvas, bounds, alpha);
        }

        private void drawBannerSurface(Canvas canvas, ImageReceiver collapsed, ImageReceiver gallery,
                                       RectF bounds, float expansion, float alpha) {
            drawBannerBackdrop(canvas, collapsed, gallery, bounds, expansion, alpha);
            paint.setShader(bottomFade);
            paint.setAlpha(Math.round(255 * alpha));
            canvas.drawRect(bounds, paint);
            paint.setShader(null);
        }

        private BackupImageView findPhoto(View root) {
            if (root instanceof BackupImageView) return (BackupImageView) root;
            if (!(root instanceof ViewGroup)) return null;
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                BackupImageView photo = findPhoto(group.getChildAt(i));
                if (photo != null) return photo;
            }
            return null;
        }

        /**
         * Р¤РѕСЂРјР° С€Р°РїРєРё вЂ” РїСЂСЏРјРѕСѓРіРѕР»СЊРЅРёРє РІРѕ РІСЃСЋ С€РёСЂРёРЅСѓ, Р±РµР· СЃРєСЂСѓРіР»РµРЅРёР№.
         *
         * <p>РЎРєСЂСѓРіР»РµРЅРёРµ СЃРЅРёР·Сѓ РІС‹РіР»СЏРґРµР»Рѕ РєР°Рє СЂР°РјРєР° РІРѕРєСЂСѓРі С„РѕС‚РѕРіСЂР°С„РёРё: РѕРЅР°
         * РѕР±СЂС‹РІР°Р»Р°СЃСЊ, РЅРµ РґРѕС…РѕРґСЏ РґРѕ РєСЂР°С‘РІ, Рё С€Р°РїРєР° С‡РёС‚Р°Р»Р°СЃСЊ РєР°Рє РєР°СЂС‚РѕС‡РєР°,
         * РІСЃС‚Р°РІР»РµРЅРЅР°СЏ РІ СЌРєСЂР°РЅ, Р° РЅРµ РєР°Рє СЃР°Рј РІРµСЂС… РїСЂРѕС„РёР»СЏ.
         */
        private static void heroPath(Path path, RectF bounds) {
            path.rewind();
            path.addRect(bounds, Path.Direction.CW);
        }

        // The avatar swaps decoder buffers after the parent records its display list.
        // Snapshot once per pass, alternating targets so the previous draw stays intact.
        private static final class BannerFrame {
            private final android.graphics.Bitmap[] buffers = new android.graphics.Bitmap[2];
            private final Canvas copy = new Canvas();
            private final Rect dst = new Rect();
            private ImageReceiver owner;
            private int index;
            private boolean captured;

            void begin(ImageReceiver receiver) {
                owner = receiver;
                captured = false;
                if (receiver == null || receiver.getAnimation() == null) {
                    buffers[0] = buffers[1] = null;
                    owner = null;
                }
            }

            android.graphics.Bitmap snapshot(org.telegram.ui.Components.AnimatedFileDrawable animation) {
                if (captured) return buffers[index];
                // Consume Telegram's pending tick before the parent records the backdrop.
                // swapBuffers clears the tick, so the child draws the same frame.
                if (owner.getVisible() && animation.isRunning()) {
                    animation.updateCurrentFrame(System.currentTimeMillis(), false);
                }
                android.graphics.Bitmap source = animation.getAnimatedBitmap();
                if (source == null || source.isRecycled()) return null;
                int w = source.getWidth(), h = source.getHeight();
                index ^= 1;
                android.graphics.Bitmap target = buffers[index];
                if (target == null || target.getWidth() != w || target.getHeight() != h) {
                    buffers[index] = target = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888);
                }
                if (source.hasAlpha()) target.eraseColor(0);
                dst.set(0, 0, w, h);
                copy.setBitmap(target);
                try {
                    copy.drawBitmap(source, null, dst, null);
                } finally {
                    copy.setBitmap(null);
                }
                captured = true;
                return target;
            }
        }
        private final BannerFrame primaryFrame = new BannerFrame(), secondaryFrame = new BannerFrame();
        private final Paint framePaint = new Paint(Paint.FILTER_BITMAP_FLAG);
        private final RectF frameRect = new RectF();

        private void drawPhotoBanner(Canvas canvas, ImageReceiver receiver, RectF target, float alpha) {
            // Both backdrop and glass read one snapshot of the avatar.
            org.telegram.ui.Components.AnimatedFileDrawable animation = receiver.getAnimation();
            if (animation != null) {
                android.graphics.Bitmap frame = (receiver == primaryFrame.owner ? primaryFrame : secondaryFrame).snapshot(animation);
                if (frame != null && !frame.isRecycled()) {
                    int rotation = animation.getOrientation();
                    boolean swap = rotation == 90 || rotation == 270;
                    float w = frame.getWidth(), h = frame.getHeight();
                    float scale = Math.max(target.width() / (swap ? h : w), target.height() / (swap ? w : h));
                    float x = w * scale / 2f, y = h * scale / 2f;
                    frameRect.set(-x, -y, x, y);
                    framePaint.setAlpha(Math.round(255 * alpha));
                    int checkpoint = canvas.save();
                    try {
                        canvas.clipRect(target);
                        canvas.translate(target.centerX(), target.centerY());
                        canvas.rotate(rotation);
                        canvas.drawBitmap(frame, null, frameRect, framePaint);
                    } finally {
                        canvas.restoreToCount(checkpoint);
                    }
                    return;
                }
            }
            final float imageX = receiver.getImageX(), imageY = receiver.getImageY();
            final float imageW = receiver.getImageWidth(), imageH = receiver.getImageHeight();
            final float imageAlpha = receiver.getAlpha();
            // Баннер рисует фото аватарки тем же ImageReceiver: его drawRegion берёт
            // PhotoViewer для анимации открытия и закрытия, поэтому область возвращаем.
            savedRegion.set(receiver.getDrawRegion());
            System.arraycopy(receiver.getRoundRadius(), 0, savedRadii, 0, 4);
            int save = canvas.save();
            try {
                heroPath(bannerClip, target);
                canvas.clipPath(bannerClip);
                receiver.setImageCoords(target);
                // The array overload preserves the user's base avatar radius.
                receiver.setRoundRadius(squareRadii);
                receiver.setAlpha(alpha);
                receiver.drawNebulaImage(canvas);
            } finally {
                canvas.restoreToCount(save);
                receiver.setAlpha(imageAlpha);
                receiver.setRoundRadius(savedRadii);
                receiver.setImageCoords(imageX, imageY, imageW, imageH);
                receiver.getDrawRegion().set(savedRegion);
            }
        }
    }

    /** The banner already limits brightness. Let its color show through the controls. */
    public static int controlTint(boolean lightIcons) {
        return lightIcons ? 0x20080a10 : 0x72ffffff;
    }

    public static boolean wideButtons() {
        return NebulaMessagePreferences.enabled("profile_wide_actions", false);
    }

    public static boolean iosProfile() {
        try {
            return NebulaAppearance.profileStyle() && NebulaMessagePreferences.enabled("profile_ios", true);
        } catch (Throwable e) {
            return false;
        }
    }

    /**
     * На сколько короче шапка над кнопками в iOS: ряд кнопок вырос на 24 dp, но аватарка
     * и имя остались на месте, и весь прирост уходил в зазор между «в сети» и кругами.
     */
    public static int headerTrim() {
        return iosProfile() ? dp(22) : 0;
    }

    /** Existing header and album/balance anchors remain fixed when a subtitle wraps. */
    public static int actionsHeight() {
        return dp(iosProfile() ? 98 : 74);
    }

    /** The owner's compact two/three-action group needs 8 dp more than a channel row. */
    public static int actionsHeight(boolean own) {
        return own && iosProfile() ? dp(106) : actionsHeight();
    }

    /** Full height of the music and balance row, including space on both sides. */
    public static int pillsHeight() {
        return dp(iosProfile() ? 44 : 25);
    }

    /** Кнопки действий профиля пилюлями Material 3 с тональной заливкой. */
    public static boolean materialButtons() {
        try {
            return NebulaMessagePreferences.enabled("profile_m3_buttons", false);
        } catch (Throwable e) {
            return false;
        }
    }

    /** secondaryContainer: акцент, растворённый в фоне страницы. */
    static int materialTonal(Theme.ResourcesProvider provider) {
        return ColorUtils.blendARGB(surface(provider), accent(provider), dark(provider) ? .30f : .20f);
    }

    /** onSecondaryContainer: тот же акцент, сдвинутый к контрасту с заливкой. */
    static int materialOnTonal(Theme.ResourcesProvider provider) {
        return ColorUtils.blendARGB(accent(provider), dark(provider) ? Color.WHITE : Color.BLACK, dark(provider) ? .62f : .55f);
    }

    /** One slot model for native touch rects, accessibility nodes and the moving call icon.
     * Dense channel rows spend side margins before giving up tappable surface. */
    public static final class ActionRow {
        private float width, start, step;
        public void measure(int available, int count, float margin, boolean round, boolean rtl) {
            int n = Math.max(1, count);
            float inset = margin;
            if (round) {
                // Inset + (n-1) half-gutters + inset. At 320dp, even six slots stay over 48dp.
                float budget = 2f * (available - dp(62) * n) / (n + 3);
                inset = Math.min(margin, Math.max(dp(4), budget));
            }
            float gap = inset * .5f;
            width = Math.max(0f, (available - 2f * inset - gap * (n - 1)) / n);
            step = width + gap;
            if (round && !wideButtons()) {
                // ProfileHeaderLayout: 54pt circles, 42/30/21pt gaps, 74pt columns.
                // Compress the spacing before shrinking the hit areas on narrow phones.
                float pitch = AndroidUtilities.dpf2(n <= 2 ? 96 : n <= 4 ? 84 : 75);
                float room = (available - 2f * margin - dp(54)) / Math.max(1, n - 1);
                step = Math.min(pitch, Math.max(dp(48) + 1f, room));
                step = Math.min(step, Math.max(0f, (available - 2f * dp(4)) / n));
                width = Math.max(0f, Math.min(dp(74), step - 1f));
            }
            start = (available - width - step * (n - 1)) * .5f;
            if (round && rtl) {
                start = available - start - width;
                step = -step;
            }
        }
        public float width() { return width; }
        public float left(int index) { return start + step * index; }
    }

    /** Publish only after endRecording, never during a clear or a software pass. */
    public static org.telegram.utils.glass.source.GlassSource bannerSource(View view) {
        if (!(view instanceof Actions)) return null;
        Actions row = (Actions) view;
        return row.bannerReady && row.glass != null ? row.glass.headerSource() : null;
    }

    /** Native hit targets and press animation, with a shared photographic glass source. */
    public static final class Actions extends ProfileActionsView {
        private final Paint actionFill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private NebulaProfileLens lens;
        private final RectF cell = new RectF();
        private final RectF iconCircle = new RectF();
        private boolean hasCell;
        private final Theme.ResourcesProvider provider;
        private NebulaProfileGlass glass;
        private boolean bannerReady, bannerActive, hasNativeColor, nativeHasColorById;
        private int nativeColor;
        public Actions(Context context, int height, Theme.ResourcesProvider provider) {
            super(context, height);
            this.provider = provider;
        }
        @Override public void setActionsColor(int color, boolean hasColorById) {
            nativeColor = color; nativeHasColorById = hasColorById; hasNativeColor = true;
            super.setActionsColor(bannerActive ? 0x66101010 : color, !bannerActive && hasColorById);
        }
        private void setBannerActive(boolean active) {
            if (bannerActive == active) return;
            bannerActive = active;
            if (hasNativeColor) super.setActionsColor(active ? 0x66101010 : nativeColor,
                    !active && nativeHasColorById);
        }
        @Override protected boolean hasCustomActionSurface(Canvas canvas) {
            return iosProfile() || materialButtons() || NebulaAppearance.profileStyle() && NebulaMenuStyle.enabled();
        }
        @Override public float getRoundRadius() { return iosProfile() || materialButtons() ? dp(28) : dp(22); }

        // The entire row reserves the tallest actual caption. This avoids circles of
        // different sizes for adjacent one- and two-line actions, including RTL.
        private int reservedDiameter;
        @Override protected void reserveActionDiameter(float room) {
            reservedDiameter = Math.max(dp(48), (int) room);
        }
        private int diameter() {
            int preferred = dp(wideButtons() ? 50 : 60);
            return reservedDiameter > 0 ? Math.min(reservedDiameter, preferred) : preferred;
        }

        /** Icons, glass and the anchored native menu share one cell centre. */
        @Override protected float actionIconTop(float top, RectF rect) {
            if (!iosProfile()) return top;
            cell.set(rect);
            hasCell = true;
            return rect.top + (diameter() - actionIconSize()) * .5f;
        }
        @Override protected int actionIconSize() {
            return iosProfile() ? dp(25) : super.actionIconSize();
        }
        @Override protected boolean actionLabelRegular() { return iosProfile(); }
        @Override protected CharSequence actionLabel(CharSequence text) {
            return text;
        }
        @Override protected float actionTextY(float y, int lines) {
            if (!iosProfile() || !hasCell) return y;
            return cell.top + diameter() + dp(lines > 1 ? 1 : wideButtons() ? 4 : 3);
        }
        static float actionCircleRadius(float fittedRadius, float iconSize) {
            // Change only the paint. Keep the existing slot, icon centre, label anchor and touch target.
            float iconClearance = iconSize * .5f + AndroidUtilities.dpf2(3f);
            float preferred = Math.min(AndroidUtilities.dpf2(27f), fittedRadius - AndroidUtilities.dpf2(1f));
            return Math.max(preferred, Math.min(fittedRadius, iconClearance));
        }

        @Override protected void drawActionIconBackground(Canvas canvas, Rect bounds, int key, int lines, float alpha) {
            if (!iosProfile()) return;
            final float cx = (bounds.left + bounds.right) / 2f, cy = (bounds.top + bounds.bottom) / 2f;
            // Fit the same circle above both one- and two-line labels, even on fractional densities.
            final float roomY = Math.min(cy - cell.top, cell.top + diameter() - cy);
            final float radius = actionCircleRadius(Math.min(roomY, cell.width() * .5f - dp(1)),
                    Math.max(bounds.width(), bounds.height()));
            if (radius <= 0f) return;
            boolean wide = wideButtons();
            float half = wide ? Math.max(radius, Math.min(cx - cell.left, cell.right - cx) - dp(1)) : radius;
            iconCircle.set(cx - half, cy - radius, cx + half, cy + radius);
            final boolean tinted = bannerActive || nativeHasColorById;
            if (bannerReady && glass != null && canvas.isHardwareAccelerated() && NebulaProfileGlass.supported()) {
                glass.draw(canvas, iconCircle, key, radius, alpha, getX(), getY());
            } else {
                final boolean useLens = NebulaProfileControl.enabled() && NebulaMenuStyle.enabled();
                if (useLens && tinted) {
                    actionFill.setColor(controlTint(true));
                } else if (tinted && !dark(provider)) {
                    actionFill.setColor(0xeaffffff);
                } else if (bannerActive) {
                    actionFill.setColor(NebulaMenuStyle.enabled() ? controlTint(true) : 0xb022282f);
                } else if (nativeHasColorById) {
                    actionFill.setColor(NebulaMenuStyle.enabled() ? 0x47253240 : dark(provider) ? 0x620b0004 : 0x66000000);
                } else {
                    actionFill.setColor(mode == MODE_BOT
                            ? ColorUtils.blendARGB(surface(provider), accent(provider), dark(provider) ? .15f : .10f)
                            : surface(provider));
                }
                actionFill.setAlpha(Math.round(Color.alpha(actionFill.getColor()) * alpha));
                if (wide) canvas.drawRoundRect(iconCircle, radius, radius, actionFill);
                else canvas.drawCircle(cx, cy, radius, actionFill);
                if (useLens && canvas.isHardwareAccelerated()) {
                    if (lens == null) lens = new NebulaProfileLens();
                    lens.draw(canvas, iconCircle.left, iconCircle.top, iconCircle.right, iconCircle.bottom,
                            radius, Math.round(255f * alpha));
                }
            }
            // The native button already springs under the finger. Fade an
            // even tint only during the press; an idle button has no second lens.
            float pressure = clamp(nebulaActionPressure);
            if (pressure > 0f) {
                actionFill.setColor(tinted || dark(provider) ? Color.WHITE : Color.BLACK);
                actionFill.setAlpha(Math.round(32f * alpha * pressure));
                canvas.drawRoundRect(iconCircle, radius, radius, actionFill);
            }
        }
        @Override protected int actionIconColor(int color, int key) {
            if ((bannerActive || nativeHasColorById) && NebulaProfileControl.enabled() && NebulaMenuStyle.enabled()) return Color.WHITE;
            return iosProfile() && !dark(provider) ? NebulaContrast.legible(accent(provider), 0xffffffff) : color;
        }
        @Override protected int actionTextColor(int color) {
            if (materialButtons() && !bannerActive && !nativeHasColorById) return materialOnTonal(provider);
            return bannerActive||nativeHasColorById?android.graphics.Color.WHITE:Theme.getColor(Theme.key_windowBackgroundWhiteBlackText,provider);
        }

        private void captureBanner(Hero hero, ImageReceiver collapsed, ImageReceiver gallery, RectF bounds, float expansion) {
            if (!NebulaProfileGlass.supported()) return;
            if (glass == null) glass = new NebulaProfileGlass(provider);
            Canvas capture = glass.begin((int) Math.ceil(bounds.width()), (int) Math.ceil(bounds.height()));
            try { hero.drawBannerSurface(capture, collapsed, gallery, bounds, expansion, 1f); }
            finally { glass.end(); }
            bannerReady = true;
        }

        @Override protected void drawActionSurface(Canvas canvas, RectF rect, int key, float radius, float alpha) {
            if (iosProfile()) return; // drawActionIconBackground draws the circle.
            if (materialButtons()) {
                // Material 3: заполненная тональная пилюля. Цвет профиля сохраняется —
                // на нём пилюля становится светлым тоном того же цвета.
                actionFill.setColor(bannerActive ? 0x882b3337 : nativeHasColorById
                        ? (dark(provider) ? 0x38ffffff : 0x40ffffff) : materialTonal(provider));
                actionFill.setAlpha(Math.round(android.graphics.Color.alpha(actionFill.getColor()) * alpha));
                float pill = rect.height() / 2f;
                canvas.drawRoundRect(rect, pill, pill, actionFill);
                return;
            }
            if (!NebulaMenuStyle.enabled()) return;
            if (bannerReady && glass != null && canvas.isHardwareAccelerated() && NebulaProfileGlass.supported()) {
                glass.draw(canvas, rect, key, radius, alpha, getX(), getY());
            } else {
                // На цветном профиле кнопки — полупрозрачный тон цвета, а не
                // чёрные плашки поверх него.
                actionFill.setColor(bannerActive?0x882b3337:nativeHasColorById?(dark(provider)?0x42000000:0x2e000000)
                        :Theme.getColor(Theme.key_windowBackgroundGray,provider));
                actionFill.setAlpha(Math.round(android.graphics.Color.alpha(actionFill.getColor())*alpha));
                canvas.drawRoundRect(rect,radius,radius,actionFill);
            }
        }

        @Override protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            glass = null;
            bannerReady = false; setBannerActive(false);
        }
    }

    public static class LabelBackground extends Drawable {
        final Theme.ResourcesProvider provider;
        final NebulaTheme material;
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        final RectF rect = new RectF();
        int alpha = 255;
        public LabelBackground(Context context, Theme.ResourcesProvider provider) {
            this.provider = provider;
            material = NebulaTheme.of(context);
        }
        @Override public void draw(Canvas canvas) {
            rect.set(getBounds());
            int accentColor = accent(provider);
            paint.setColor(Theme.multAlpha(accentColor, .12f * alpha / 255f));
            canvas.drawRoundRect(rect, dp(10), dp(10), paint);
        }
        @Override public void setAlpha(int alpha) { this.alpha = alpha; invalidateSelf(); }
        @Override public void setColorFilter(ColorFilter filter) { }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    public static final class IdentityBackground extends LabelBackground {
        public IdentityBackground(Context context, Theme.ResourcesProvider provider) { super(context, provider); }
        /**
         * Р“РѕС‚РѕРІС‹Р№ РіСЂР°РґРёРµРЅС‚. РЁРµР№РґРµСЂ вЂ” РЅР°С‚РёРІРЅС‹Р№ РѕР±СЉРµРєС‚, Рё РµРіРѕ СЃР±РѕСЂРєР° РЅР° РєР°Р¶РґС‹Р№
         * РєР°РґСЂ Р·Р°СЃС‚Р°РІР»СЏРµС‚ РєСЂР°СЃРєСѓ РїРµСЂРµСЃРѕР±РёСЂР°С‚СЊ РїСЂРѕРіСЂР°РјРјСѓ Р·Р°Р»РёРІРєРё; С€Р°РїРєР° РїСЂРѕС„РёР»СЏ
         * РїСЂРё РїСЂРѕРєСЂСѓС‚РєРµ СЂРёСЃСѓРµС‚СЃСЏ РїРѕСЃС‚РѕСЏРЅРЅРѕ. РЎРѕСЃРµРґРЅРёР№ РіСЂР°РґРёРµРЅС‚ РІС‹С€Рµ РїРѕ С„Р°Р№Р»Сѓ
         * РєСЌС€РёСЂСѓРµС‚СЃСЏ СЂРѕРІРЅРѕ С‚Р°Рє Р¶Рµ.
         */
        private LinearGradient gradient;
        private int previousStart, previousEnd;
        private float previousLeft, previousTop, previousRight, previousBottom;
        @Override public void draw(Canvas canvas) {
            rect.set(getBounds());
            int base = material.isDynamic() ? material.surfaceContainer() : surface(provider);
            int accentColor = accent(provider);
            int start = ColorUtils.blendARGB(base, accentColor, .22f);
            int end = ColorUtils.blendARGB(base, accentColor, .04f);
            if (gradient == null || previousStart != start || previousEnd != end
                    || previousLeft != rect.left || previousTop != rect.top
                    || previousRight != rect.right || previousBottom != rect.bottom) {
                gradient = new LinearGradient(rect.left, rect.top, rect.right, rect.bottom,
                        start, end, Shader.TileMode.CLAMP);
                previousStart = start; previousEnd = end;
                previousLeft = rect.left; previousTop = rect.top;
                previousRight = rect.right; previousBottom = rect.bottom;
            }
            paint.setShader(gradient);
            paint.setAlpha(alpha);
            canvas.drawRoundRect(rect, dp(24), dp(24), paint);
            paint.setShader(null);
        }
    }
}
