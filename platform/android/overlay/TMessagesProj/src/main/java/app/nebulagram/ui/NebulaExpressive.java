package app.nebulagram.ui;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.PowerManager;
import android.view.Display;
import android.view.Window;
import android.view.WindowManager;
import android.widget.ImageView;

import androidx.core.graphics.ColorUtils;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.ImageLoader;

import static org.telegram.messenger.AndroidUtilities.dp;

public final class NebulaExpressive {
    private NebulaExpressive() {}
    public static final int CHAT_AVATAR_DP = 46;
    public static final int CHAT_TEXT_START_DP = CHAT_AVATAR_DP + 11;
    public static final int INPUT_RADIUS_DP = 24;
    public static final String STYLE = "expressive_design", COLOR = "expressive_color",
            VECTOR = "expressive_vectors", FAST = "expressive_120hz", LIGHT = "expressive_low_memory",
            WALL = "expressive_wallpaper", GIFT = "expressive_profile_gift";
    private static volatile boolean enabled, fast, light, vector;
    private static volatile int color, wallpaper, gift;
    private static volatile SharedPreferences store;
    private static final SharedPreferences.OnSharedPreferenceChangeListener listener = (p, key) -> {
        if (key == null || key.startsWith("expressive_")) {
            read(p);
            if (key == null || STYLE.equals(key) || COLOR.equals(key)) {
                NebulaGlassRuntime.invalidateWindows();
            }
        }
    };
    private static final int[] NIGHT = {0, 0xffa4caff,0xffffb1d0,0xff9fe5b4,0xffcfbaff,0xff65d5e8,0xfff0c499,0xff7ce3c1,0xffffc36b,0xffffacaa,0xffbdc6da,0xffb9bfff};
    private static final int[] DAY = {0, 0xff275fa2,0xff9b3963,0xff246841,0xff6844a5,0xff146879,0xff7c4c28,0xff00664a,0xff8a4c02,0xff9e3740,0xff494e5c,0xff5058ab};
    private static volatile boolean cInit, cDark, cEnabled;
    private static volatile int cPrimary, cSurface, cContainer, cColor, cAccent, cSurfOut, cBarOut, cElevOut;

    private static synchronized void init() {
        if (store != null || ApplicationLoader.applicationContext == null) return;
        SharedPreferences p = ApplicationLoader.applicationContext.getSharedPreferences("nebulagram",0);
        p.registerOnSharedPreferenceChangeListener(listener);
        read(p);
        store = p;
    }
    private static void read(SharedPreferences p) {
        enabled = p.getBoolean(STYLE,false);
        color = Math.max(0, Math.min(NIGHT.length - 1, p.getInt(COLOR,0)));
        vector = p.getBoolean(VECTOR,true);
        fast = p.getBoolean(FAST,false);
        light = p.getBoolean(LIGHT,false);
        wallpaper = Math.max(0, Math.min(10, p.getInt(WALL,0)));
        gift = Math.max(0, Math.min(4, p.getInt(GIFT,0)));
    }
    public static boolean enabled() { if (store == null) init(); return enabled; }
    public static boolean light() { if (store == null) init(); return light; }
    public static boolean fast() { if (store == null) init(); return fast; }
    public static int wallpaper() { if (store == null) init(); return wallpaper; }
    public static int gift() { if (store == null) init(); return gift; }
    public static boolean vector() { if (store == null) init(); return vector; }
    static int palette() { if (store == null) init(); return color; }
    static void set(String key, int value) { if (store == null) init(); store.edit().putInt(key,value).apply(); }
    static void set(String key, boolean value) { if (store == null) init(); store.edit().putBoolean(key,value).apply(); }
    public static int tone(int base, boolean dark) {
        if (!enabled()) return base;
        return paletteColor(base, dark, color);
    }
    static int paletteColor(int base, boolean dark, int index) {
        if (index == 0) return ColorUtils.blendARGB(base, dark ? Color.WHITE : Color.BLACK, dark ? .27f : .16f);
        return (dark ? NIGHT : DAY)[index];
    }
    private static void ensureCache(NebulaTheme theme) {
        boolean on = enabled();
        boolean dark = theme.isDark();
        int primary = theme.primary();
        int surface = theme.surface();
        int container = theme.surfaceContainer();
        int idx = color;
        if (cInit && cEnabled == on && cDark == dark && cColor == idx
                && cPrimary == primary && cSurface == surface && cContainer == container) {
            return;
        }
        int acc = tone(primary, dark);
        int surf = blendOpaque(container, acc, dark ? .105f : .07f);
        int b = blendOpaque(surface, acc, dark ? .085f : .052f);
        int elev = dark ? blendOpaque(surf, Color.WHITE, .10f) : blendOpaque(Color.WHITE, acc, .025f);
        cPrimary = primary;
        cSurface = surface;
        cContainer = container;
        cColor = idx;
        cDark = dark;
        cEnabled = on;
        cAccent = acc;
        cSurfOut = surf;
        cBarOut = b;
        cElevOut = elev;
        cInit = true;
    }

    public static int accent(Context c) {
        NebulaTheme theme = NebulaTheme.of(c);
        ensureCache(theme);
        return cAccent;
    }
    // blendARGB truncates the interpolated alpha. At .105f even 255 -> 255
    // becomes 254. Keep transitions on the view, never on its contrast surface.
    static int blendOpaque(int base, int tint, float fraction) {
        return ColorUtils.blendARGB(base, tint, fraction) | 0xff000000;
    }

    public static int surface(Context context) {
        NebulaTheme theme = NebulaTheme.of(context);
        ensureCache(theme);
        return cSurfOut;
    }

    public static int bar(Context context) {
        NebulaTheme theme = NebulaTheme.of(context);
        ensureCache(theme);
        return cBarOut;
    }

    /** Matches the home page canvas so the header and stories strip frame the chat cards seamlessly. */
    public static int homeHeader(Context context) {
        return NebulaTheme.of(context).opaqueSurface();
    }

    /** Elevated floating surface for chips, dock tabs and bot keyboard buttons over cards/backdrops. */
    public static int elevatedSurface(Context context) {
        NebulaTheme theme = NebulaTheme.of(context);
        ensureCache(theme);
        return cElevOut;
    }

    /** Crisp hairline outline separating floating Material pills and docks from nearby cards. */
    public static int hairline(Context context) {
        return NebulaTheme.of(context).isDark() ? 0x24FFFFFF : 0x1F000000;
    }

    /** Retain actual coloured action fills such as the send button. */
    public static int control(int original) {
        int max = Math.max(Color.red(original), Math.max(Color.green(original), Color.blue(original)));
        int min = Math.min(Color.red(original), Math.min(Color.green(original), Color.blue(original)));
        if (max - min >= 56 && Color.alpha(original) >= 205) return original | 0xff000000;
        return surface(null);
    }

    public static int ink(int background) {
        return ColorUtils.calculateLuminance(background) > .35 ? 0xff151923 : Color.WHITE;
    }
    private static int badgeFill(Context context, int hue) {
        int base = ColorUtils.blendARGB(hue | 0xff000000, accent(context), .22f);
        return ColorUtils.blendARGB(base, Color.WHITE, .51f);
    }
    public static Drawable badgeBackground(Context context, int hue) {
        int color = badgeFill(context, hue);
        if (vector()) return new Cookie(color);
        android.graphics.drawable.GradientDrawable circle = new android.graphics.drawable.GradientDrawable();
        circle.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        circle.setColor(color);
        return circle;
    }
    public static int badgeInk(Context context, int hue) {
        return ink(badgeFill(context, hue));
    }
    public static void badge(ImageView icon, int hue) {
        badge(icon, hue, 7);
    }
    public static void badge(ImageView icon, int hue, int padDp) {
        Context c = icon.getContext();
        icon.setBackground(badgeBackground(c, hue));
        icon.setColorFilter(badgeInk(c, hue), PorterDuff.Mode.SRC_IN);
        int p = dp(padDp);
        icon.setPadding(p, p, p, p);
    }
    public static void badgeContainer(android.view.View container, ImageView glyph, int hue, int padDp) {
        Context c = container.getContext();
        container.setBackground(badgeBackground(c, hue));
        glyph.setColorFilter(badgeInk(c, hue), PorterDuff.Mode.SRC_IN);
        int p = dp(padDp);
        glyph.setPadding(p, p, p, p);
    }

    /** Twelve softly rounded lobes, rebuilt only when the badge changes size. */
    public static void cookie(Path path, float cx, float cy, float r) {
        path.rewind();
        for (int i=0; i<120; i++) {
            double a = i * Math.PI / 60;
            float radius = r * (float)(.954 + .046 * Math.cos(a * 12));
            float x = cx + radius * (float)Math.cos(a), y = cy + radius * (float)Math.sin(a);
            if (i == 0) path.moveTo(x,y); else path.lineTo(x,y);
        }
        path.close();
    }
    static final class Cookie extends Drawable {
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path path = new Path();
        Cookie(int color) { paint.setColor(color); }
        @Override protected void onBoundsChange(Rect b) { cookie(path,b.exactCenterX(),b.exactCenterY(),Math.min(b.width(),b.height())*.5f); }
        @Override public void draw(Canvas c) { c.drawPath(path,paint); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        @Override public void setAlpha(int a) { paint.setAlpha(a); invalidateSelf(); }
        @Override public void setColorFilter(ColorFilter f) { paint.setColorFilter(f); invalidateSelf(); }
    }

    private static final java.util.WeakHashMap<Window,Float> previous = new java.util.WeakHashMap<>();
    public static void refreshRate(Activity activity) {
        if (activity == null || Build.VERSION.SDK_INT < 23) return;
        Window window = activity.getWindow();
        WindowManager.LayoutParams attrs = window.getAttributes();
        PowerManager power = (PowerManager) activity.getSystemService(Context.POWER_SERVICE);
        if (!fast() || light() || power != null && power.isPowerSaveMode()) {
            Float original = previous.remove(window);
            if (original != null) { attrs.preferredRefreshRate = original; window.setAttributes(attrs); }
            return;
        }
        Display display = window.getWindowManager().getDefaultDisplay();
        Display.Mode current = display.getMode();
        float best = 0;
        for (Display.Mode mode : display.getSupportedModes()) {
            if (mode.getPhysicalWidth() == current.getPhysicalWidth() && mode.getPhysicalHeight() == current.getPhysicalHeight()
                    && mode.getRefreshRate() <= 120.5f) best = Math.max(best,mode.getRefreshRate());
        }
        if (best <= 60.5f || best < current.getRefreshRate() - .5f) return;
        if (!previous.containsKey(window)) previous.put(window, attrs.preferredRefreshRate);
        if (attrs.preferredRefreshRate != best) { attrs.preferredRefreshRate = best; window.setAttributes(attrs); }
    }
    public static void background(int level) {
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN && light()
                && ApplicationLoader.mainInterfacePaused) ImageLoader.getInstance().clearMemory();
    }
}
