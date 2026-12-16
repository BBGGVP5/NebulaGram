package app.nebulagram.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.LinearLayout;
import androidx.core.graphics.ColorUtils;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.SharedConfig;

/** Decorative settings-only reveal. Uses one drawable and never samples another view. */
final class NebulaGlassEnableWave extends Drawable implements View.OnAttachStateChangeListener {
    private static final float[] WIDTHS = {18f, 10f, 4f, 1.15f};
    private static final float[] OPACITY = {.06f, .13f, .30f, .85f};
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect visible = new Rect();
    private final RectF origin = new RectF();
    private final RectF growing = new RectF();
    private final Path mask = new Path();
    private final LinearLayout page;
    private View switchView;
    private ValueAnimator animator;
    private float time;
    private int accent, gleam, veil;

    NebulaGlassEnableWave(LinearLayout page) { this.page = page; }

    private boolean geometry(View anchor) {
        if (anchor == null || !anchor.isShown() || !anchor.isAttachedToWindow()
                || !page.isShown() || !page.getLocalVisibleRect(visible)
                || anchor.getWidth() <= 0 || anchor.getHeight() <= 0) return false;
        int[] anchorPosition = new int[2];
        int[] pagePosition = new int[2];
        anchor.getLocationOnScreen(anchorPosition);
        page.getLocationOnScreen(pagePosition);
        int x = anchorPosition[0] - pagePosition[0];
        int y = anchorPosition[1] - pagePosition[1];
        origin.set(x, y, x + anchor.getWidth(), y + anchor.getHeight());
        return RectF.intersects(origin, new RectF(visible));
    }

    void onToggle(View anchor, boolean changedToEnabled, boolean available) {
        clearWave();
        if (!changedToEnabled || !available) return;
        if (!NebulaGlassWaveGeometry.shouldPlay(changedToEnabled, available,
                !NebulaShapeProgress.reducedMotion() && SharedConfig.animationsEnabled()
                        && NebulaAppearance.liquidAnimations() && page.isHardwareAccelerated(),
                geometry(anchor))) return;
        switchView = anchor;
        page.addOnAttachStateChangeListener(this);
        switchView.addOnAttachStateChangeListener(this);
        NebulaTheme theme = NebulaTheme.of(page.getContext());
        accent = theme.primary();
        gleam = ColorUtils.blendARGB(accent, theme.onSurface(), .53f);
        veil = theme.surface();
        setBounds(visible);
        time = 0f;
        page.getOverlay().add(this);

        final ValueAnimator wave = ValueAnimator.ofFloat(0f, 1f);
        animator = wave;
        wave.setInterpolator(new LinearInterpolator());
        wave.setDuration(NebulaGlassWaveGeometry.DURATION_MS);
        wave.addUpdateListener(value -> {
            time = (float) value.getAnimatedValue();
            invalidateSelf();
        });
        wave.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (animator == wave) clearWave();
            }
        });
        wave.start();
    }

    private void clearWave() {
        if (switchView == null && animator == null) return;
        ValueAnimator old = animator;
        animator = null;
        if (old != null) {
            old.removeAllUpdateListeners();
            old.removeAllListeners();
            old.cancel();
        }
        page.removeOnAttachStateChangeListener(this);
        if (switchView != null) {
            switchView.removeOnAttachStateChangeListener(this);
            switchView = null;
        }
        page.getOverlay().remove(this);
    }

    @Override public void draw(Canvas canvas) {
        if (switchView == null || !canvas.isHardwareAccelerated()) return;
        final float progress = NebulaGlassWaveGeometry.expansion(time);
        final float margin = AndroidUtilities.dpf2(NebulaGlassWaveGeometry.END_OVERSCAN_DP);
        growing.set(NebulaGlassWaveGeometry.interpolate(origin.left, visible.left - margin, progress),
                NebulaGlassWaveGeometry.interpolate(origin.top, visible.top - margin, progress),
                NebulaGlassWaveGeometry.interpolate(origin.right, visible.right + margin, progress),
                NebulaGlassWaveGeometry.interpolate(origin.bottom, visible.bottom + margin, progress));
        final float radius = Math.min(Math.min(growing.width(), growing.height()) * .5f,
                NebulaGlassWaveGeometry.interpolate(origin.height() * .5f, AndroidUtilities.dpf2(44f), progress));
        final int save = canvas.save();
        canvas.clipRect(visible);
        mask.rewind();
        mask.setFillType(Path.FillType.EVEN_ODD);
        mask.addRect(visible.left - margin * 2f, visible.top - margin * 2f,
                visible.right + margin * 2f, visible.bottom + margin * 2f, Path.Direction.CW);
        mask.addRoundRect(growing, radius, radius, Path.Direction.CW);
        // Subtle veil outside the silhouette, never a captured or recolored window.
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(ColorUtils.setAlphaComponent(veil,
                Math.round(54f * NebulaGlassWaveGeometry.outside(time))));
        canvas.drawPath(mask, paint);
        paint.setStyle(Paint.Style.STROKE);
        final float glow = NebulaGlassWaveGeometry.edge(time);
        for (int i = 0; i < WIDTHS.length; i++) {
            paint.setStrokeWidth(AndroidUtilities.dpf2(WIDTHS[i]));
            paint.setColor(ColorUtils.setAlphaComponent(i == WIDTHS.length - 1 ? gleam : accent,
                    Math.round(255f * OPACITY[i] * glow)));
            canvas.drawRoundRect(growing, radius, radius, paint);
        }
        canvas.restoreToCount(save);
    }

    @Override public void onViewAttachedToWindow(View view) {}
    @Override public void onViewDetachedFromWindow(View view) { clearWave(); }
    @Override public void setAlpha(int alpha) {}
    @Override public void setColorFilter(ColorFilter filter) {}
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
