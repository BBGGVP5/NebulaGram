package app.nebulagram.ui;

import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;

import org.telegram.messenger.AndroidUtilities;

/**
 * Samples Telegram's service wallpaper through the native bubble path.
 * Both the refracted edge and the tint follow the same corners and tail.
 */
public final class NebulaMessageBlur {
    public static final String KEY = "message_blur";
    public static final String KEY_TINT = "message_blur_tint";
    public static final int DEFAULT_TINT = 55;

    private static final Paint wallpaper = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private static final Paint tint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Matrix matrix = new Matrix();
    private static final NebulaLens lens = new NebulaLens();
    private static final android.graphics.RectF bounds = new android.graphics.RectF();
    private static final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private static Bitmap shaderBitmap;
    private static BitmapShader shader;

    private NebulaMessageBlur() { }

    // Keep a strong reference: SharedPreferences holds its listeners weakly.
    private static final class Settings implements SharedPreferences.OnSharedPreferenceChangeListener {
        static final Settings INSTANCE = new Settings();
        volatile Boolean override;
        volatile int percent;

        Settings() {
            SharedPreferences prefs = NebulaMessagePreferences.prefs();
            prefs.registerOnSharedPreferenceChangeListener(this);
            onSharedPreferenceChanged(prefs, null);
        }

        @Override public void onSharedPreferenceChanged(SharedPreferences prefs, String key) {
            if (key == null || KEY.equals(key)) {
                override = prefs.contains(KEY) ? prefs.getBoolean(KEY, false) : null;
            }
            if (key == null || KEY_TINT.equals(key)) {
                percent = Math.max(20, Math.min(90, prefs.getInt(KEY_TINT, DEFAULT_TINT)));
            }
        }
    }

    public static boolean enabled() {
        if (NebulaGlass.material()) return false;
        Boolean override = Settings.INSTANCE.override;
        return override != null ? override : NebulaGlass.animations();
    }

    public static void setEnabled(boolean value) {
        NebulaMessagePreferences.set(KEY, value);
    }

    /** Opacity of the bubble colour over the blur, in percent. */
    public static int tintPercent() {
        return Settings.INSTANCE.percent;
    }

    public static void setTintPercent(int value) {
        NebulaMessagePreferences.set(KEY_TINT, Math.max(20, Math.min(90, value)));
    }

    public static boolean active() {
        return enabled() && (NebulaGlass.animations() || org.telegram.ui.ActionBar.Theme.getNebulaServiceBitmap() != null);
    }

    /** Alpha of the tint layer for a bubble colour, honouring the drawable's alpha. */
    public static int tintAlpha(int bubbleColor, int drawableAlpha, int percent) {
        float colorAlpha = Color.alpha(bubbleColor) / 255f;
        return Math.max(0, Math.min(255, Math.round(255f * colorAlpha * percent / 100f * drawableAlpha / 255f)));
    }

    /**
     * Same centre-crop mapping Telegram uses for service backgrounds: the
     * bitmap covers {@code width × height} and the bubble samples it at its
     * own place in the list.
     */
    public static void map(Matrix out, float bitmapWidth, float bitmapHeight, int width, int height, float offsetY) {
        float scale = Math.max(width / bitmapWidth, height / bitmapHeight);
        float x = (width - bitmapWidth * scale) / 2f;
        float y = (height - bitmapHeight * scale) / 2f;
        out.reset();
        out.setTranslate(x, y - offsetY);
        out.preScale(scale, scale);
    }

    /**
     * Draws the blurred bubble. Returns {@code false} when it cannot, so the
     * caller paints the solid bubble as usual.
     */
    public static boolean draw(Canvas canvas, Path path, int listHeight, int top, int bubbleColor, int drawableAlpha) {
        Bitmap bitmap = org.telegram.ui.ActionBar.Theme.getNebulaServiceBitmap();
        if (listHeight <= 0 || drawableAlpha <= 0) return false;
        path.computeBounds(bounds, true);
        if (bounds.isEmpty()) return false;
        boolean dark = org.telegram.ui.ActionBar.Theme.isCurrentThemeDark();
        float shift = (top + bounds.centerY()) / listHeight - .5f;
        boolean glass = NebulaGlass.animations();
        if (bitmap == null || bitmap.isRecycled() || NebulaGlass.reduced()) {
            if (!glass) return false;
            tint.setColor(bubbleColor | 0xff000000);
            tint.setAlpha(Math.round(drawableAlpha * (NebulaGlass.reduced() ? .92f : Math.max(.74f, tintPercent() / 100f))));
            canvas.drawPath(path, tint);
            lens.draw(canvas, path, bounds, dark, drawableAlpha / 255f, shift, true);
            return true;
        }
        if (shaderBitmap != bitmap || shader == null) {
            shaderBitmap = bitmap;
            shader = new BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        }
        map(matrix, bitmap.getWidth(), bitmap.getHeight(), AndroidUtilities.displaySize.x, listHeight, top);
        shader.setLocalMatrix(matrix);
        wallpaper.setShader(shader);
        wallpaper.setAlpha(drawableAlpha);
        canvas.drawPath(path, wallpaper);
        float refraction = glass ? NebulaGlass.refraction() : 0f;
        if (refraction > 0) {
            int save = canvas.save();
            canvas.clipPath(path);
            float scale = 1f + refraction * .24f;
            matrix.postScale(scale, scale, bounds.centerX(), bounds.centerY());
            shader.setLocalMatrix(matrix);
            edge.setStyle(Paint.Style.STROKE);
            edge.setStrokeWidth(AndroidUtilities.dpf2(9));
            edge.setShader(shader);
            edge.setAlpha(drawableAlpha);
            canvas.drawPath(path, edge);
            canvas.restoreToCount(save);
        }
        tint.setColor(bubbleColor | 0xff000000);
        tint.setAlpha(tintAlpha(bubbleColor, drawableAlpha, tintPercent()));
        canvas.drawPath(path, tint);
        if (glass) lens.draw(canvas, path, bounds, dark, drawableAlpha / 255f, shift, true);
        return true;
    }
}
