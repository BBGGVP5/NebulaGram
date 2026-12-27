package app.nebulagram.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.RectF;
import androidx.core.graphics.ColorUtils;
import android.graphics.drawable.Drawable;
import android.graphics.Shader;
import android.graphics.Rect;
import android.graphics.PixelFormat;
import android.graphics.Paint;
import android.graphics.LinearGradient;
import android.graphics.ColorFilter;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.MessagesController;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.AboutLinkCell;
import org.telegram.ui.Cells.CollapseTextCell;
import org.telegram.ui.Cells.GraySectionCell;
import org.telegram.ui.Cells.HeaderCell;
import org.telegram.ui.Cells.TextDetailCell;
import org.telegram.ui.Business.ProfileHoursCell;
import org.telegram.ui.Business.ProfileLocationCell;
import org.telegram.ui.Cells.ShadowSectionCell;
import org.telegram.ui.Cells.TextInfoPrivacyCell;
import org.telegram.ui.Components.ProfileActionsView;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.SectionsScrollView;
import org.telegram.ui.FiltersSetupActivity;

import java.util.Objects;
import java.util.WeakHashMap;

/**
 * Shared geometry for profile information, members and chat settings.
 *
 * <p>The native section renderer still draws the surfaces with its own
 * resources provider, clips pressed states, and tracks animated rows. No
 * adapter, avatar, role label or permission-controlled action is replaced.
 */
public final class NebulaProfileStyle {
    private NebulaProfileStyle() { }
    private static final WeakHashMap<RecyclerListView, Boolean> styledLists = new WeakHashMap<>();
    private static final WeakHashMap<View, Integer> pages = new WeakHashMap<>();

    /**
     * Цвет профиля продолжается ниже шапки на всю страницу, как в Cherrygram:
     * карточки и кнопки лежат на нём полупрозрачными плашками. У профиля без
     * цвета остаётся обычный фон Telegram. Фотобаннер шапки перетекает в этот
     * же цвет.
     */
    public static void page(RecyclerListView list, MessagesController.PeerColor color,
                            Theme.ResourcesProvider provider) {
        if (list == null) return;
        final int base = Theme.getColor(Theme.key_windowBackgroundGray, provider) | 0xff000000;
        final int page = NebulaAppearance.profileStyle() && color != null
                ? color.getBgColor1(Theme.isCurrentThemeDark()) | 0xff000000 : 0;
        peerPages.put(list, page);
        bannerBitmaps.remove(list);
        pages.put(list, page);
        if (page == 0) list.setBackgroundColor(base);
        else list.setBackground(new PageBackground(page, NebulaProfileArt.iosProfile() ? page : base, list));
        invalidateTree(list, 0);
        if (list.getParent() instanceof View) ((View) list.getParent()).invalidate();
    }

    private static final WeakHashMap<View, Integer> peerPages = new WeakHashMap<>();
    private static final WeakHashMap<View, java.lang.ref.WeakReference<Object>> bannerBitmaps = new WeakHashMap<>();

    /**
     * У профиля без своего цвета, но с фотобаннером, страница берёт тон из
     * фото: средний цвет снимка, затемнённый ночью и высветленный днём. Так
     * баннер перетекает в страницу, а карточки ложатся на неё полупрозрачными
     * плашками — тот же вид, что и у цветного профиля. Вызывается шапкой на
     * каждом кадре, поэтому пересчёт идёт только при смене снимка.
     */
    public static void bannerPage(RecyclerListView list, org.telegram.messenger.ImageReceiver photo,
                                  Theme.ResourcesProvider provider) {
        if (list == null || photo == null || !NebulaAppearance.profileStyle()) return;
        Integer peer = peerPages.get(list);
        if (peer != null && peer != 0) return;
        android.graphics.Bitmap bitmap = photo.getBitmap();
        if (bitmap == null || bitmap.isRecycled()) return;
        // Video and GIF decoders rotate buffers; sample only once per source.
        Object sourceKey = photo.getAnimation();
        if (sourceKey == null) sourceKey = bitmap;
        java.lang.ref.WeakReference<Object> known = bannerBitmaps.get(list);
        if (known != null && known.get() == sourceKey) return;
        int average;
        try {
            android.graphics.Bitmap source = bitmap.getConfig() == android.graphics.Bitmap.Config.HARDWARE
                    ? bitmap.copy(android.graphics.Bitmap.Config.ARGB_8888, false) : bitmap;
            android.graphics.Bitmap dot = android.graphics.Bitmap.createScaledBitmap(source, 1, 1, true);
            average = dot.getPixel(0, 0) | 0xff000000;
            if (dot != source) dot.recycle();
            if (source != bitmap) source.recycle();
        } catch (Throwable ignored) {
            return;
        }
        float[] hsl = new float[3];
        bannerBitmaps.put(list, new java.lang.ref.WeakReference<>(sourceKey));
        ColorUtils.colorToHSL(average, hsl);
        boolean dark = Theme.isCurrentThemeDark();
        hsl[1] = Math.min(hsl[1], dark ? .42f : .38f);
        hsl[2] = dark ? Math.min(Math.max(hsl[2] * .45f, .12f), .22f) : Math.max(hsl[2], .86f);
        int page = ColorUtils.HSLToColor(hsl) | 0xff000000;
        final int base = Theme.getColor(Theme.key_windowBackgroundGray, provider) | 0xff000000;
        pages.put(list, page);
        list.setBackground(new PageBackground(page, NebulaProfileArt.iosProfile() ? page : base, list));
        invalidateTree(list, 0);
        if (list.getParent() instanceof View) ((View) list.getParent()).invalidate();
    }

    /** Цвет страницы для вида внутри профиля; 0 — обычный фон. */
    public static int pageColor(View view) {
        for (View current = view; current != null;
             current = current.getParent() instanceof View ? (View) current.getParent() : null) {
            Integer color = pages.get(current);
            if (color != null) return color;
        }
        return 0;
    }

    /**
     * Цвет страницы профиля для вида из шапки: шапка не лежит внутри списка, поэтому
     * ищется ближайший предок, в котором есть список профиля. 0 — обычный фон.
     */
    public static int pageColorAround(View view) {
        for (View ancestor = view; ancestor != null;
             ancestor = ancestor.getParent() instanceof View ? (View) ancestor.getParent() : null) {
            for (java.util.Map.Entry<View, Integer> entry : pages.entrySet()) {
                View list = entry.getKey();
                for (View up = list; up != null; up = up.getParent() instanceof View ? (View) up.getParent() : null) {
                    if (up == ancestor) return entry.getValue() == null ? 0 : entry.getValue();
                }
            }
        }
        return 0;
    }

    private static void invalidateTree(View view, int depth) {
        view.invalidate();
        if (view instanceof RecyclerListView) {
            ((RecyclerListView) view).invalidateItemDecorations();
        }
        if (depth > 8 || !(view instanceof ViewGroup)) return;
        ViewGroup group = (ViewGroup) view;
        for (int i = 0; i < group.getChildCount(); i++) invalidateTree(group.getChildAt(i), depth + 1);
    }

    /** «ID: 1 694 811 956» — число группами по три, как в Cherrygram. */
    public static String idTitle(String id) {
        if (id == null || id.isEmpty()) return "ID";
        int start = id.startsWith("-") ? 1 : 0;
        for (int i = start; i < id.length(); i++) {
            if (!Character.isDigit(id.charAt(i))) return "ID: " + id;
        }
        StringBuilder grouped = new StringBuilder("ID: ").append(id, 0, start);
        for (int i = start; i < id.length(); i++) {
            grouped.append(id.charAt(i));
            int left = id.length() - i - 1;
            if (left > 0 && left % 3 == 0) grouped.append(' ');
        }
        return grouped.toString();
    }

    /** Подпись под ID: дата-центр с именем и городом, иначе тип ID. */
    public static String idSubtitle(String fallback, int dc) {
        switch (dc) {
            case 1: return "DC: 1, Pluto, USA (Miami)";
            case 2: return "DC: 2, Venus, NLD (Amsterdam)";
            case 3: return "DC: 3, Aurora, USA (Miami)";
            case 4: return "DC: 4, Vesta, NLD (Amsterdam)";
            case 5: return "DC: 5, Flora, SGP (Singapore)";
            default: return fallback;
        }
    }

    public static boolean glassMenu() {
        return NebulaAppearance.profileStyle() && NebulaSectionGlass.enabled();
    }

    public static void sections(RecyclerListView list, Theme.ResourcesProvider provider) {
        installSections(list, provider, false);
    }

    public static void profileSections(RecyclerListView list, Theme.ResourcesProvider provider) {
        installSections(list, provider, NebulaProfileControl.enabled());
    }

    public static void settingsSections(RecyclerListView list, Theme.ResourcesProvider provider) {
        list.setSections();
        list.setSectionsDrawBackground(true);
    }

    private static void installSections(RecyclerListView list, Theme.ResourcesProvider provider, boolean grouped) {
        if (list == null) return;
        final boolean enabled = NebulaAppearance.profileStyle();
        if (!enabled) {
            list.setSections();
            return;
        }
        final NebulaProfileArt.Surface surface = new NebulaProfileArt.Surface(list.getContext(), provider, () -> pageColor(list));
        final NebulaSectionGlass glass = grouped ? null : new NebulaSectionGlass(list);
        // These are the native section boundaries. Special rows and shared
        // media retain the tags and grouping chosen by their own adapters.
        list.setSections(view -> !(view instanceof TextInfoPrivacyCell ||
                        view instanceof ShadowSectionCell ||
                        view instanceof FiltersSetupActivity.HintInnerCell ||
                        view instanceof GraySectionCell || view instanceof CollapseTextCell) &&
                        !Objects.equals(view.getTag(), RecyclerListView.TAG_NOT_SECTION),
                AndroidUtilities.dp(16), AndroidUtilities.dp(24),
                (canvas, bounds, top, bottom, alpha) -> {
                    if (grouped) {
                        surface.draw(canvas, bounds, top, bottom, alpha, true);
                    } else if (NebulaSectionGlass.enabled()) {
                        int page = pageColor(list);
                        int base = Theme.getColor(Theme.key_windowBackgroundGray, provider);
                        glass.draw(canvas, bounds, top, bottom, alpha, page == 0 ? base : page,
                                Theme.getColor(Theme.key_windowBackgroundWhite, provider), Theme.isCurrentThemeDark());
                    } else {
                        surface.draw(canvas, bounds, top, bottom, alpha);
                    }
                }, false);
        if (!styledLists.containsKey(list)) {
            styledLists.put(list, true);
            list.addOnChildAttachStateChangeListener(new RecyclerView.OnChildAttachStateChangeListener() {
                @Override
                public void onChildViewAttachedToWindow(View view) {
                    if (view instanceof HeaderCell) header((HeaderCell) view, provider);
                    // Часы работы и адрес рисуют собственный непрозрачный фон
                    // поверх нашей карточки — отсюда тёмная полоса ровно на
                    // этом блоке. Секция под ними уже нарисована, свой фон им
                    // не нужен.
                    if (view instanceof ProfileHoursCell || view instanceof ProfileLocationCell) {
                        view.setBackground(null);
                    }
                    // На карточке строки разделяет воздух, а не линии: у
                    // Telegram они стояли лишь под частью строк.
                    if (view instanceof TextDetailCell) ((TextDetailCell) view).nebulaNoDivider = true;
                    if (view instanceof ProfileHoursCell) ((ProfileHoursCell) view).nebulaNoDivider = true;
                    if (view instanceof ProfileLocationCell) ((ProfileLocationCell) view).nebulaNoDivider = true;
                    if (view instanceof AboutLinkCell) {
                        ((AboutLinkCell) view).setNebulaSectionSurface(true);
                        hideBioShadow((ViewGroup) view);
                    }
                }
                @Override
                public void onChildViewDetachedFromWindow(View view) { }
            });
        }
    }

    /**
     * Убирает полоску-затенение под текстом «О себе».
     *
     * <p>Она нужна, чтобы длинный текст истаивал у нижнего края, и залита
     * цветом строки. У Telegram строка того же цвета, и полоски не видно, а на
     * нашей карточке — другой оттенок, и между «О себе» и именем пользователя
     * проступала тёмная полоса в двенадцать точек. Прозрачности у полоски нет:
     * она рисуется всегда, даже когда текст помещается целиком.
     */
    private static void hideBioShadow(ViewGroup cell) {
        final int height = AndroidUtilities.dp(12);
        for (int i = 0; i < cell.getChildCount(); i++) {
            View child = cell.getChildAt(i);
            ViewGroup.LayoutParams params = child.getLayoutParams();
            if (child instanceof android.widget.FrameLayout && params != null
                    && params.height == height) {
                child.setBackground(null);
            }
        }
    }

    /**
     * Фон страницы под карточками на экранах, где список стоит прямо на окне
     * («Настройки чатов», участники группы).
     *
     * <p>Свои карточки рисуются только при выключенном
     * {@code setSectionsDrawBackground}: иначе декорация Telegram подменила бы
     * их плоскими прямоугольниками. Но тогда серый фон между карточками не
     * рисует никто, и в зазорах и по краям оставались прошлые кадры — края
     * карточек и голубая обводка размножались при прокрутке. Цвет читается
     * при каждой отрисовке, поэтому смена темы на этом же экране его не
     * застаёт врасплох.
     */
    public static void sectionsPage(RecyclerListView list, Theme.ResourcesProvider provider) {
        if (list == null || !NebulaAppearance.profileStyle()) return;
        list.setBackground(new SectionsPage(provider));
    }

    /**
     * Можно ли теме заливать строки списка {@code windowBackgroundWhite}.
     * На карточках нельзя: непрозрачная заливка закрывает карточку, и строка
     * выделяется другим тоном.
     */
    public static boolean cellBackgrounds() {
        return !NebulaAppearance.profileStyle();
    }

    /** Color at the seam in the list's coordinates, not its gradient's top color. */
    public static int pageColorAt(RecyclerListView list, float localY) {
        if (list != null && list.getBackground() instanceof PageBackground) {
            return ((PageBackground) list.getBackground()).colorAt(localY);
        }
        return pageColor(list);
    }

    static final class SectionsPage extends Drawable {
        private final Theme.ResourcesProvider provider;
        private final Paint paint = new Paint();
        SectionsPage(Theme.ResourcesProvider provider) { this.provider = provider; }
        int color() { return Theme.getColor(Theme.key_windowBackgroundGray, provider) | 0xff000000; }
        @Override public void draw(Canvas canvas) {
            paint.setColor(color());
            canvas.drawRect(getBounds(), paint);
        }
        @Override public void setAlpha(int alpha) { }
        @Override public void setColorFilter(ColorFilter filter) { }
        @Override public int getOpacity() { return PixelFormat.OPAQUE; }
    }

    /** All drawing, hit targets, accessibility and avatar blur remain native. */
    public static ProfileActionsView actions(Context context, int height, Theme.ResourcesProvider provider) {
        return NebulaAppearance.profileStyle() || NebulaProfileArt.materialButtons()
                ? new NebulaProfileArt.Actions(context, height, provider)
                : new ProfileActionsView(context, height);
    }

    public static float titleScale(float progress, boolean landscape) {
        return 1f + (NebulaAppearance.profileStyle() && !landscape ? .42f : .12f) * progress;
    }

    public static int titleSpacing(boolean landscape) {
        return NebulaAppearance.profileStyle() && !landscape ? AndroidUtilities.dp(8) : 0;
    }

    /**
     * A separate identity card above the existing settings groups. The gap is
     * a native section boundary; it does not wrap or reparent editable views.
     * Styling is chosen when the screen is created, as with the upstream theme.
     */
    public static void editor(SectionsScrollView scroll, LinearLayout content,
                              View identity, TextView name, TextView description,
                              Theme.ResourcesProvider provider) {
        if (!NebulaAppearance.profileStyle() || scroll == null || content == null) return;
        scroll.setSectionRadius(AndroidUtilities.dp(24));
        NebulaProfileArt.Surface surface = new NebulaProfileArt.Surface(content.getContext(), provider);
        NebulaSectionGlass glass = new NebulaSectionGlass(scroll, false);
        scroll.setSectionBackground((canvas, bounds, top, bottom, alpha) -> {
            if (NebulaSectionGlass.enabled()) {
                glass.draw(canvas, bounds, top, bottom, alpha, Theme.getColor(Theme.key_windowBackgroundGray, provider),
                        Theme.getColor(Theme.key_windowBackgroundWhite, provider), Theme.isCurrentThemeDark());
            } else {
                surface.draw(canvas, bounds, top, bottom, alpha);
            }
        });
        editorInsets(content, 0, 0,
                Math.max(0, content.getPaddingBottom() - AndroidUtilities.dp(12)));

        final int identityPosition = content.indexOfChild(identity);
        if (identityPosition >= 0) {
            identity.setBackground(new NebulaProfileArt.IdentityBackground(content.getContext(), provider));
            identity.setPadding(identity.getPaddingLeft(), AndroidUtilities.dp(12),
                    identity.getPaddingRight(), AndroidUtilities.dp(12));
            View gap = new View(content.getContext());
            gap.setTag(RecyclerListView.TAG_NOT_SECTION);
            gap.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            content.addView(gap, identityPosition + 1,
                    new LinearLayout.LayoutParams(-1, AndroidUtilities.dp(12)));
        }
        if (name != null) {
            // The native name field already wraps to four lines. SP keeps the
            // same field usable when the system font size is increased.
            name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
            name.setTypeface(AndroidUtilities.bold());
        }
        if (description != null) {
            description.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            description.setLineSpacing(AndroidUtilities.dp(2), 1f);
        }
        editorHeaders(content, provider, 0);
    }

    private static void editorHeaders(ViewGroup group, Theme.ResourcesProvider provider, int depth) {
        if (depth > 3) return;
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if (child instanceof HeaderCell) header((HeaderCell) child, provider);
            else if (child instanceof ViewGroup) editorHeaders((ViewGroup) child, provider, depth + 1);
        }
    }

    private static void header(HeaderCell cell, Theme.ResourcesProvider provider) {
        TextView text = cell.getTextView();
        if (text == null) return;
        cell.setHeight(48);
        cell.setTopMargin(8);
        cell.setBottomMargin(8);
        text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        text.setTypeface(AndroidUtilities.bold());
        text.setLetterSpacing(.04f);
        text.setAllCaps(true);
        if (NebulaProfileArt.iosProfile()) {
            // iOS: подпись секции — просто текст над карточкой, без плашки.
            text.setTypeface(null);
            text.setLetterSpacing(.02f);
            text.setPadding(AndroidUtilities.dp(4), 0, AndroidUtilities.dp(4), 0);
            text.setBackground(null);
            return;
        }
        text.setPadding(AndroidUtilities.dp(10), 0, AndroidUtilities.dp(10), 0);
        text.setBackground(new NebulaProfileArt.LabelBackground(cell.getContext(), provider));
    }

    public static void editorInsets(LinearLayout content, int left, int right, int bottom) {
        if (content == null) return;
        final boolean enabled = NebulaAppearance.profileStyle();
        final int inset = AndroidUtilities.dp(enabled ? 16 : 12);
        content.setPadding(inset + (enabled ? left : 0),
                AndroidUtilities.dp(enabled ? 10 : 4),
                inset + (enabled ? right : 0), inset + bottom);
    }

    /**
     * Фон цветной страницы: цвет шапки во всю длину, к низу длинного списка
     * чуть спокойнее. Вкладки и сетка медиа лежат прямо на нём — их сплошную
     * заливку на цветной странице убирает 0302, так что чёрной черты нет.
     */
    public static final class PageBackground extends Drawable {
        private final int top, bottom;
        private final Paint paint = new Paint();
        private LinearGradient gradient;
        private int previousTop = Integer.MIN_VALUE, previousHeight = -1;
        public PageBackground(int color, int base, View owner) {
            top = color;
            bottom = ColorUtils.blendARGB(color, base, Theme.isCurrentThemeDark() ? .3f : .45f);
        }
        public int colorAt(float y) {
            Rect bounds = getBounds();
            float t = (y - bounds.top) / Math.max(1, Math.max(AndroidUtilities.dp(900), bounds.height()));
            return ColorUtils.blendARGB(top, bottom, Math.max(0f, Math.min(1f, t)));
        }
        @Override public void draw(Canvas canvas) {
            Rect bounds = getBounds();
            if (gradient == null || previousTop != bounds.top || previousHeight != bounds.height()) {
                previousTop = bounds.top; previousHeight = bounds.height();
                gradient = new LinearGradient(0, bounds.top, 0, bounds.top + Math.max(AndroidUtilities.dp(900), bounds.height()),
                        top, bottom, Shader.TileMode.CLAMP);
            }
            paint.setShader(gradient);
            canvas.drawRect(bounds, paint);
        }
        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); invalidateSelf(); }
        @Override public void setColorFilter(ColorFilter filter) { }
        @Override public int getOpacity() { return PixelFormat.OPAQUE; }
    }
}
