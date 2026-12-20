package app.nebulagram.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.NonNull;

import org.telegram.messenger.AndroidUtilities;

/**
 * Переключатель по Material 3.
 *
 * <p>Системный {@code android.widget.Switch} рисуется темой платформы: тонкая
 * дорожка, маленький кружок, цвета из AppCompat. Рядом с нашими карточками он
 * выглядел чужим — а Material 3 переключатель устроен иначе: дорожка выше
 * кружка, кружок вырастает при включении, у выключенного состояния есть
 * обводка. Своя отрисовка — единственный способ получить это без Material
 * Components, тянуть которые в форк Telegram означало бы конфликт тем.
 */
public class NebulaSwitch extends View {

    // Размеры из спецификации M3: дорожка 52x32, кружок 24 включённый и
    // 16 выключенный. Уменьшать нельзя — палец промахивается.
    private static final int TRACK_WIDTH = 52;
    private static final int TRACK_HEIGHT = 32;
    private static final int THUMB_ON = 24;
    private static final int THUMB_OFF = 16;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF track = new RectF();
    private NebulaTheme theme;

    private int previewStyle = -1;
    public void setPreviewStyle(int style) { previewStyle = style; invalidate(); }

    /** Draw inside a native Telegram switch while retaining its touch/accessibility logic. */
    public void drawNative(Canvas canvas, float value, int width, int height) {
        progress = value;
        float scale = Math.min(width / (float) AndroidUtilities.dp(52), height / (float) AndroidUtilities.dp(32));
        canvas.save();
        canvas.translate((width - AndroidUtilities.dp(52) * scale) / 2, (height - AndroidUtilities.dp(32) * scale) / 2);
        canvas.scale(scale, scale);
        onDraw(canvas);
        canvas.restore();
    }

    private boolean checked;
    /** 0 — выключен, 1 — включён; дробное значение во время анимации. */
    private float progress;
    private ValueAnimator animator;

    public NebulaSwitch(@NonNull Context context) {
        super(context);
        theme = NebulaTheme.of(context);
        setClickable(false);
        setFocusable(false);
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        setMeasuredDimension(AndroidUtilities.dp(TRACK_WIDTH), AndroidUtilities.dp(TRACK_HEIGHT));
    }

    public boolean isChecked() {
        return checked;
    }

    /** Ставит состояние с анимацией: без неё переключение читается как подмена. */
    public void setChecked(boolean value, boolean animated) {
        if (checked == value) {
            return;
        }
        checked = value;
        if (animator != null) {
            animator.cancel();
        }
        if (!animated || NebulaShapeProgress.reducedMotion()) {
            progress = value ? 1f : 0f;
            invalidate();
            return;
        }
        animator = ValueAnimator.ofFloat(progress, value ? 1f : 0f);
        int style = previewStyle < 0 ? NebulaAppearance.switchStyle() : previewStyle;
        animator.setDuration(animationDuration(style));
        animator.setInterpolator(animationInterpolator(style));
        animator.addUpdateListener(a -> {
            progress = (float) a.getAnimatedValue();
            invalidate();
        });
        animator.start();
    }

    public static int animationDuration(int style) {
        return style == 1 ? 350 : style == 2 ? 240 : style == 3 ? 180 : style == 4 ? 205 : 230;
    }

    public static android.animation.TimeInterpolator animationInterpolator(int style) {
        // iOS: быстрый старт и мягкая, почти пружинная посадка без перелёта
        // (критически затухающая кривая, нормированная к точной единице).
        return t -> style == 1 ? (float) ((1 - (1 + 7 * t) * Math.exp(-7 * t)) / (1 - 8 * Math.exp(-7)))
                : style == 2 ? (1f - (float) Math.cos(Math.PI * t)) * .5f
                : style == 3 ? 1f - (1f - t) * (1f - t) : t * t * (3f - 2f * t);
    }

    public void setChecked(boolean value) {
        setChecked(value, true);
    }

    @Override
    protected void onDetachedFromWindow() {
        if (animator != null) {
            animator.cancel();
            animator = null;
            progress = checked ? 1f : 0f;
        }
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        theme = NebulaTheme.of(getContext());
        int style = previewStyle < 0 ? NebulaAppearance.switchStyle() : previewStyle;
        boolean material = previewStyle < 0 && NebulaExpressive.enabled();
        if (material) style = 0;
        if (style != 0) {
            drawAlternative(canvas, style);
            reflect(canvas, style);
            return;
        }
        float height = AndroidUtilities.dp(TRACK_HEIGHT);
        float width = AndroidUtilities.dp(TRACK_WIDTH);
        float radius = height / 2f;
        int accent = material ? NebulaExpressive.accent(getContext()) : theme.primary();

        // Дорожка: у выключенного — приглушённая поверхность с обводкой, у
        // включённого — акцент. Промежуточные кадры смешиваем, иначе на
        // середине анимации цвет прыгает.
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(blend(NebulaTheme.stateLayer(theme.onSurfaceVariant(), 0.20f),
                accent, progress));
        track.set(0, 0, width, height);
        canvas.drawRoundRect(track, radius, radius, paint);

        if (progress < 1f) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1, AndroidUtilities.dp(2)));
            paint.setColor(withAlpha(theme.onSurfaceVariant(), 1f - progress));
            float inset = paint.getStrokeWidth() / 2f;
            track.set(inset, inset, width - inset, height - inset);
            canvas.drawRoundRect(track, radius, radius, paint);
            paint.setStyle(Paint.Style.FILL);
        }

        float thumb = AndroidUtilities.dp(THUMB_OFF)
                + (AndroidUtilities.dp(THUMB_ON) - AndroidUtilities.dp(THUMB_OFF)) * progress;
        float margin = AndroidUtilities.dpf2(6 - 2 * progress);
        float left = margin + thumb / 2f;
        float right = width - margin - thumb / 2f;
        float position = getLayoutDirection() == LAYOUT_DIRECTION_RTL ? 1 - progress : progress;
        float centerX = left + (right - left) * position;

        paint.setColor(blend(theme.onSurfaceVariant(), material ? NebulaExpressive.ink(accent) : theme.onPrimary(), progress));
        canvas.drawCircle(centerX, height / 2f, thumb / 2f, paint);
        if (material) {
            if (progress>.1f) {
                paint.setColor(withAlpha(accent,progress));
                paint.setStrokeWidth(AndroidUtilities.dpf2(1.9f));
                paint.setStrokeCap(Paint.Cap.ROUND);
                float y=height*.5f, unit=thumb*.24f;
                canvas.drawLine(centerX-unit,y,centerX-unit*.3f,y+unit*.62f,paint);
                canvas.drawLine(centerX-unit*.3f,y+unit*.62f,centerX+unit,y-unit*.62f,paint);
            }
            return;
        }
        reflect(canvas, style);
    }

    private NebulaLens lens;
    private android.graphics.Path contour;
    private void reflect(Canvas canvas, int style) {
        if (!NebulaGlass.animations() || !NebulaGlass.highlights() || NebulaGlass.reduced()) return;
        if (lens == null) {
            lens = new NebulaLens();
            contour = new android.graphics.Path();
        }
        float w = style == 4 ? 40 : style == 3 ? 44 : 52;
        float h = style == 4 ? 22 : style == 3 ? 18 : style == 2 ? 28 : 32;
        float dx = AndroidUtilities.dpf2((TRACK_WIDTH - w + 1) * .5f);
        float dy = AndroidUtilities.dpf2((TRACK_HEIGHT - h + 1) * .5f);
        track.set(dx, dy, AndroidUtilities.dpf2(TRACK_WIDTH) - dx, AndroidUtilities.dpf2(TRACK_HEIGHT) - dy);
        contour.rewind();
        contour.addRoundRect(track, track.height() / 2, track.height() / 2, android.graphics.Path.Direction.CW);
        float position = getLayoutDirection() == LAYOUT_DIRECTION_RTL ? 1 - progress : progress;
        lens.draw(canvas, contour, track, theme.isDark(), .8f, (position - .5f) * .6f, false);
    }

    private void drawAlternative(Canvas canvas, int style) {
        float density = AndroidUtilities.dpf2(1);
        canvas.save();
        canvas.scale(density, density);
        if (style == 4) {
            float x = getLayoutDirection() == LAYOUT_DIRECTION_RTL ? 1f - progress : progress;
            float center = 17 + 18 * x;
            // The liquid thumb elongates mid-travel and catches up at either end.
            // Use position, not direction: reversing halfway through stays continuous.
            float bend = NebulaPressGlass.enabled() ? NebulaGlass.refraction() : 0f;
            float wave = 4f * progress * (1f - progress);
            float stretch = wave * (1.6f + 4f * bend);
            float lift = wave * bend;
            track.set(6, 5, 46, 27);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(blend(NebulaTheme.stateLayer(theme.onSurface(), .06f), theme.primary(), progress));
            canvas.drawRoundRect(track, 11, 11, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.3f);
            paint.setColor(blend(theme.onSurfaceVariant(), theme.primary(), progress));
            canvas.drawRoundRect(track, 11, 11, paint);
            paint.setStyle(Paint.Style.FILL);
            float r = 5.5f + 3f * progress;
            track.set(center - r - stretch, 16 - r + lift, center + r + stretch, 16 + r - lift);
            paint.setColor(blend(theme.onSurfaceVariant(), theme.onPrimary(), progress));
            canvas.drawRoundRect(track, r, r, paint);
            canvas.restore();
            return;
        }
        if (style == 1) {
            // iOS: дорожка во всю высоту, системный серый выключенный и
            // системный зелёный включённый цвет, крупный белый бегунок с мягкой
            // двойной тенью. В движении бегунок вытягивается, как под пальцем.
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(blend(NebulaTheme.stateLayer(theme.onSurfaceVariant(), .26f), 0xff34c759, progress));
            track.set(0, 0, 52, 32);
            canvas.drawRoundRect(track, 16, 16, paint);
            float r = 14, from = r + 2, to = 52 - r - 2;
            float position = getLayoutDirection() == LAYOUT_DIRECTION_RTL ? 1 - progress : progress;
            float cx = from + (to - from) * position;
            float stretch = (float) Math.sin(Math.PI * progress) * 3f;
            float left = cx - r - stretch * (1 - position), right = cx + r + stretch * position;
            paint.setColor(NebulaTheme.stateLayer(0xff000000, .06f));
            track.set(left - .8f, 16 + 1 - r - .8f, right + .8f, 16 + 1 + r + .8f);
            canvas.drawRoundRect(track, r + .8f, r + .8f, paint);
            paint.setColor(NebulaTheme.stateLayer(0xff000000, .10f));
            track.set(left - .3f, 16 + .6f - r - .3f, right + .3f, 16 + .6f + r + .3f);
            canvas.drawRoundRect(track, r + .3f, r + .3f, paint);
            paint.setColor(0xffffffff);
            track.set(left, 16 - r, right, 16 + r);
            canvas.drawRoundRect(track, r, r, paint);
            canvas.restore();
            return;
        }
        float h = style == 1 ? 32 : style == 2 ? 28 : 18;
        float w = style == 3 ? 44 : 52;
        float x = (52 - w) / 2, y = (32 - h) / 2;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(blend(NebulaTheme.stateLayer(theme.onSurfaceVariant(), .32f),
                style == 3 ? NebulaTheme.stateLayer(theme.primary(), .5f) : theme.primary(), progress));
        track.set(x, y, x + w, y + h);
        canvas.drawRoundRect(track, h / 2, h / 2, paint);
        float radius = style == 1 ? 13 : style == 2 ? 11 : 13;
        float from = radius + 3;
        float to = 52 - radius - 3;
        float position = getLayoutDirection() == LAYOUT_DIRECTION_RTL ? 1 - progress : progress;
        float cx = from + (to - from) * position;
        float elongation = (float) Math.sin(Math.PI * progress) * (style == 1 ? 2f : style == 2 ? .7f : 0f);
        paint.setColor(NebulaTheme.stateLayer(0xff000000, .12f));
        track.set(cx - radius - elongation - .4f, 16.6f - radius - .4f,
                cx + radius + elongation + .4f, 16.6f + radius + .4f);
        canvas.drawRoundRect(track, radius, radius, paint);
        paint.setColor(style == 3 ? blend(theme.onSurfaceVariant(), theme.primary(), progress) : 0xffffffff);
        track.set(cx - radius - elongation, 16 - radius, cx + radius + elongation, 16 + radius);
        canvas.drawRoundRect(track, radius, radius, paint);
        canvas.restore();
    }

    /** Линейное смешивание по каналам: цвета берутся из палитры, не из ресурсов. */
    private static int blend(int from, int to, float ratio) {
        int a = (int) (((from >>> 24) & 0xFF) + ((((to >>> 24) & 0xFF)) - ((from >>> 24) & 0xFF)) * ratio);
        int r = (int) (((from >> 16) & 0xFF) + ((((to >> 16) & 0xFF)) - ((from >> 16) & 0xFF)) * ratio);
        int g = (int) (((from >> 8) & 0xFF) + ((((to >> 8) & 0xFF)) - ((from >> 8) & 0xFF)) * ratio);
        int b = (int) ((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * ratio);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static int withAlpha(int color, float alpha) {
        return (color & 0x00FFFFFF) | (((int) (255 * Math.max(0, Math.min(1, alpha)))) << 24);
    }
}
