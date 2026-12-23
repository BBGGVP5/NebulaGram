package app.nebulagram.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.view.View;

import androidx.core.graphics.ColorUtils;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;

/** Material 3 Expressive and upgraded Liquid Glass styling for the attachment sheet. */
public final class NebulaAttachStyle {
    private NebulaAttachStyle() { }

    public static boolean material() {
        return NebulaExpressive.enabled();
    }

    public static boolean liquidGlass() {
        return !NebulaExpressive.enabled() && NebulaMenuStyle.enabled();
    }

    public static int cornerDp() {
        return material() ? 26 : (liquidGlass() ? 24 : 12);
    }

    public static int sheetBackground(Context context, int fallback) {
        return material() ? NebulaExpressive.bar(context) : fallback;
    }

    public static int handleColor(Context context, int fallback) {
        if (material()) {
            return ColorUtils.setAlphaComponent(NebulaTheme.of(context).onSurfaceVariant(), 118);
        }
        if (liquidGlass()) {
            return NebulaTheme.of(context).isDark() ? 0x6EFFFFFF : 0x45000000;
        }
        return fallback;
    }

    public static Drawable railBackground(Context context) {
        GradientDrawable rail = new GradientDrawable();
        rail.setColor(NebulaExpressive.elevatedSurface(context));
        rail.setCornerRadius(dp(28));
        rail.setStroke(Math.max(1, dp(1)), NebulaExpressive.hairline(context));
        return new InsetDrawable(rail, dp(7));
    }

    public static Drawable captionBackground(Context context) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(NebulaExpressive.elevatedSurface(context));
        bg.setCornerRadius(dp(24));
        bg.setStroke(Math.max(1, dp(1)), NebulaExpressive.hairline(context));
        return bg;
    }

    /** Reusable zero-allocation painter held by AttachSheetChrome. */
    public static final class SheetPainter {
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final Path path = new Path();
        private final float[] radii = new float[8];

        public SheetPainter() {
            strokePaint.setStyle(Paint.Style.STROKE);
        }

        public boolean drawMaterialSheet(Canvas canvas, Context context, float left, float top,
                                         float right, float bottom, float radius) {
            if (!material() || right <= left || bottom <= top) {
                return false;
            }
            rect.set(left, top, right, bottom);
            radii[0] = radii[1] = radii[2] = radii[3] = Math.max(0f, radius);
            radii[4] = radii[5] = radii[6] = radii[7] = 0f;
            path.rewind();
            path.addRoundRect(rect, radii, Path.Direction.CW);
            fillPaint.setColor(NebulaExpressive.bar(context));
            canvas.drawPath(path, fillPaint);

            float sw = Math.max(1f, dpf2(0.8f));
            strokePaint.setStrokeWidth(sw);
            strokePaint.setColor(NebulaExpressive.hairline(context));
            canvas.drawPath(path, strokePaint);
            return true;
        }
    }

    private static final Paint pillFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint pillStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final RectF pillRect = new RectF();
    private static LinearGradient glassSheen;
    private static float sheenTop, sheenBottom;
    private static int sheenStart, sheenEnd;

    static {
        pillStroke.setStyle(Paint.Style.STROKE);
    }

    /**
     * Draws an expressive Material pill or upgraded luminous Liquid Glass lens capsule
     * behind an attachment sheet tab. UI thread only.
     *
     * @return contrasting icon/label color in Material mode, or 0 to keep native tinting.
     */
    public static int drawAttachTabPill(Canvas canvas, View view, float viewWidth,
                                        float selectedFactor, float scale, int colorSelected) {
        float t = Math.max(0f, Math.min(1f, selectedFactor));
        Context c = view.getContext();
        float insetX = dp(2);
        float insetY = dp(2);
        pillRect.set(insetX, insetY, viewWidth - insetX, view.getHeight() - insetY);
        if (pillRect.isEmpty()) {
            return material() ? NebulaTheme.of(c).onSurfaceVariant() : 0;
        }
        float r = Math.min(pillRect.width(), pillRect.height()) * 0.5f;

        if (material()) {
            int accent = NebulaExpressive.accent(c);
            if (t > 0.01f) {
                int fill = NebulaExpressive.blendOpaque(NebulaExpressive.elevatedSurface(c), accent, 0.22f + 0.78f * t);
                int alpha = Math.round(255f * t);
                canvas.save();
                canvas.scale(scale, scale, pillRect.centerX(), pillRect.centerY());
                pillFill.setShader(null);
                pillFill.setColor((fill & 0x00FFFFFF) | (alpha << 24));
                canvas.drawRoundRect(pillRect, r, r, pillFill);

                float sw = Math.max(1f, dpf2(0.8f));
                pillStroke.setStrokeWidth(sw);
                int hairline = NebulaExpressive.hairline(c);
                int strokeAlpha = Math.round(((hairline >>> 24) & 0xFF) * t);
                pillStroke.setColor((hairline & 0x00FFFFFF) | (strokeAlpha << 24));
                canvas.drawRoundRect(pillRect, r, r, pillStroke);
                canvas.restore();
            }
            return t >= 0.45f ? NebulaExpressive.ink(accent) : NebulaTheme.of(c).onSurfaceVariant();
        }

        if (t > 0.01f) {
            boolean dark = NebulaTheme.of(c).isDark();
            int baseTop = dark ? 0x38FFFFFF : 0x66FFFFFF;
            int baseBottom = dark ? 0x16FFFFFF : 0x30FFFFFF;
            int tintedTop = ColorUtils.blendARGB(baseTop, colorSelected, 0.14f);
            int tintedBottom = ColorUtils.blendARGB(baseBottom, colorSelected, 0.14f);
            int start = (tintedTop & 0x00FFFFFF) | (Math.round(Color.alpha(tintedTop) * t) << 24);
            int end = (tintedBottom & 0x00FFFFFF) | (Math.round(Color.alpha(tintedBottom) * t) << 24);
            if (glassSheen == null || sheenTop != pillRect.top || sheenBottom != pillRect.bottom
                    || sheenStart != start || sheenEnd != end) {
                sheenTop = pillRect.top;
                sheenBottom = pillRect.bottom;
                sheenStart = start;
                sheenEnd = end;
                glassSheen = new LinearGradient(0f, sheenTop, 0f, sheenBottom, start, end, Shader.TileMode.CLAMP);
            }
            canvas.save();
            canvas.scale(scale, scale, pillRect.centerX(), pillRect.centerY());
            pillFill.setShader(glassSheen);
            pillFill.setColor(Color.WHITE);
            canvas.drawRoundRect(pillRect, r, r, pillFill);
            pillFill.setShader(null);

            float sw = Math.max(1f, dpf2(1f));
            pillStroke.setStrokeWidth(sw);
            int rim = dark ? 0x58FFFFFF : 0x80FFFFFF;
            int rimAlpha = Math.round(Color.alpha(rim) * t);
            pillStroke.setColor((rim & 0x00FFFFFF) | (rimAlpha << 24));
            canvas.drawRoundRect(pillRect, r, r, pillStroke);
            canvas.restore();
        }
        return 0;
    }
}
