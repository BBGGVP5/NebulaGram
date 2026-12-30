package app.nebulagram.ui;

import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.ActionBarPopupWindow.ActionBarPopupWindowLayout;
import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;
import android.view.View;
import java.lang.ref.WeakReference;
import android.view.MotionEvent;
import androidx.dynamicanimation.animation.FloatPropertyCompat;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;

/** One anchored surface transition; resolve window coordinates only after layout. */
public final class NebulaMenuReveal {
    private final ActionBarPopupWindowLayout host;
    private WeakReference<View> anchor;
    private final RectF bounds = new RectF();
    private final Rect contentBounds = new Rect();
    private final Rect screen = new Rect();
    private final Path clip = new Path();
    private final NebulaFlow.Neck neck = new NebulaFlow.Neck();
    private final Path skin = new Path();
    private int style;
    private float growth, closeGrowth;
    private boolean shaped;
    private final Matrix contentTransform = new Matrix();
    private final Matrix inverseContentTransform = new Matrix();
    private final int[] location = new int[2];
    private boolean viewportReady;
    private boolean morphEnabled = true;
    private final NebulaMenuBubble.Frame frame = new NebulaMenuBubble.Frame();
    private final NebulaMenuBubble.Frame closeFrame = new NebulaMenuBubble.Frame();
    private float seed;
    private float seedWidth, seedHeight, seedRadius;
    private View focusContent;
    private float progress = 1, originX, originY, originShareX, originShareY, clockStart;
    private float closeProgress, closeStart;
    private boolean closing;
    private int focusStep = -1;
    private float pullX, pullY, touchX, touchY, contactX, contactY;
    private boolean touching, began, originResolved;
    private final android.view.ViewTreeObserver.OnPreDrawListener originListener = this::resolveOrigin;
    private final SpringAnimation springX, springY;

    public NebulaMenuReveal(ActionBarPopupWindowLayout host) {
        this.host = host;
        springX = spring(true); springY = spring(false);
    }
    private SpringAnimation spring(boolean horizontal) {
        return new SpringAnimation(this, new FloatPropertyCompat<NebulaMenuReveal>(horizontal ? "pullX" : "pullY") {
            @Override public float getValue(NebulaMenuReveal value) { return horizontal ? pullX : pullY; }
            @Override public void setValue(NebulaMenuReveal value, float position) {
                if (horizontal) pullX = position; else pullY = position;
                host.invalidate();
            }
        }).setSpring(new SpringForce(0).setStiffness(520).setDampingRatio(.72f));
    }
    public void onTouch(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) NebulaHaptics.tick(host);
        if (!NebulaMenuStyle.animated(host)) return;
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE && !touching) {
            if (action == MotionEvent.ACTION_MOVE) NebulaHaptics.tick(host);
            touching = true; touchX = event.getRawX(); touchY = event.getRawY();
            // The overflow button can forward events in its own local space.
            host.getLocationOnScreen(location);
            contactX = contact(touchX - location[0], host.getWidth());
            contactY = contact(touchY - location[1], host.getHeight());
            springX.animateToFinalPosition(contactX);
            springY.animateToFinalPosition(contactY);
        }
        if (action == MotionEvent.ACTION_MOVE && touching) {
            springX.animateToFinalPosition(rubber(event.getRawX()-touchX, contactX));
            springY.animateToFinalPosition(rubber(event.getRawY()-touchY, contactY));
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            touching = false; springX.animateToFinalPosition(0); springY.animateToFinalPosition(0);
        }
    }
    private static float contact(float coordinate, int extent) {
        float unit = 2f * coordinate / Math.max(1, extent) - 1f;
        return AndroidUtilities.dp(2) * Math.max(-1f, Math.min(1f, unit));
    }
    private float rubber(float delta, float bias) {
        float limit = AndroidUtilities.dp(9);
        return bias + (limit - Math.signum(delta) * bias) * delta / (AndroidUtilities.dp(45) + Math.abs(delta));
    }
    public void stopTouch() {
        springX.cancel(); springY.cancel(); touching = false;
        pullX = pullY = 0;
    }
    public void reset() {
        stopTouch();
        viewportReady = false;
        removeOriginListener();
        began = false;
        originResolved = false;
        closing = false;
        progress = 1; clockStart = 0;
        clearFocus();
        host.setScaleX(1); host.setScaleY(1); host.setAlpha(1);
    }
    public void setViewportReady(boolean ready) { viewportReady = ready; }
    public boolean isMorphEnabled() { return morphEnabled; }
    public void setMorphEnabled(boolean enabled) { morphEnabled = enabled; }
    public View getAnchor() { return anchor == null ? null : anchor.get(); }
    public void setAnchor(View view) {
        setAnchor(view, Float.NaN, Float.NaN);
    }

    private float anchorX, anchorY;
    public void setAnchor(View view, float x, float y) {
        anchorX = x;
        anchorY = y;
        anchor = view == null ? null : new WeakReference<>(view);
        began = false;
    }
    public void begin() {
        style = Math.min(3, NebulaGlass.value("flow", 0));
        stopTouch(); removeOriginListener(); began = true; originResolved = false; progress = 0; clockStart = 0; closing = false;
        clearFocus();
        host.setScaleX(1); host.setScaleY(1); host.setAlpha(0);
        host.getViewTreeObserver().addOnPreDrawListener(originListener);
        resolveOrigin();
    }
    private void removeOriginListener() {
        if (host.getViewTreeObserver().isAlive()) host.getViewTreeObserver().removeOnPreDrawListener(originListener);
    }
    private boolean resolveOrigin() { return locateOrigin(true); }
    private boolean locateOrigin(boolean opening) {
        if (!host.isAttachedToWindow() || host.getWidth() == 0 || host.getHeight() == 0) return true;
        View view = anchor == null ? null : anchor.get();
        if (originResolved) {
            // Якоря уже нет — меню закрывается туда же, откуда открылось. Доля,
            // а не пиксели: подменю меняет размер окна, и правый край, взятый
            // в старых пикселях, оказался бы посреди меню.
            originX = originShareX * host.getWidth(); originY = originShareY * host.getHeight();
        } else if (opening) {
            originX = host.getWidth();
            originY = host.shownFromBottom ? host.getHeight() : 0;
        } else {
            // Меню открылось без нашей анимации и без якоря: угла, из которого
            // оно выросло, не было. Сворачиваться в выдуманный угол хуже, чем
            // на месте.
            originX = host.getWidth() / 2f; originY = host.getHeight() / 2f;
        }
        float diameter=AndroidUtilities.dp(NebulaMenuBubble.SEED_DP);
        if (view != null && view.isAttachedToWindow()) {
            view.getLocationOnScreen(location);
            float x = location[0] + (Float.isNaN(anchorX) ? view.getWidth() / 2f : anchorX);
            float y = location[1] + (Float.isNaN(anchorY) ? view.getHeight() / 2f : anchorY);
            host.getLocationOnScreen(location);
            originX = x - location[0];
            originY = y - location[1];
            // Центр якоря почти всегда лежит за пределами меню: кнопка стоит
            // рядом с ним, а не внутри. Снаружи расти неоткуда, поэтому точка
            // прижимается к краю — по каждой оси отдельно, а не целиком в угол.
            // Углы при этом получаются сами: у кнопки меню трёх точек обе оси
            // выходят за край, и источник оказывается в ближнем углу. А у
            // вкладки папки за край уходит только высота, и меню растёт из
            // своего верхнего края прямо под папкой, а не выезжает из угла.
            originX = Math.max(0, Math.min(host.getWidth(), originX));
            originY = Math.max(0, Math.min(host.getHeight(), originY));
        }
        originShareX = originX / host.getWidth(); originShareY = originY / host.getHeight();
        // Native backgrounds inset 8dp. Map the seed through the same padded
        // rectangle rather than adding a fixed amount that enlarges the button.
        float padding=AndroidUtilities.dp(16);
        seedWidth=diameter*host.getWidth()/Math.max(1,host.getWidth()-padding);
        seedHeight=diameter*host.getHeight()/Math.max(1,host.getHeight()-padding);
        seedRadius=diameter/2;seed=Math.min(seedWidth,seedHeight);
        host.getWindowVisibleDisplayFrame(screen);
        host.getLocationOnScreen(location);
        screen.offset(-location[0], -location[1]);
        host.setPivotX(originX); host.setPivotY(originY);
        if (opening) { clockStart = progress; progress = 0; }
        originResolved = true; removeOriginListener(); applyMotion();
        return true;
    }
    public float getProgress() { return progress; }
    public void setProgress(float value) {
        progress = Math.max(0, Math.min(1, originResolved ? (value - clockStart) / Math.max(.01f, 1 - clockStart) : value));
        applyMotion(); host.invalidate();
    }
    private void applyMotion() {
        if (!originResolved) return;
        updateFrame();
        // The glass changes shape in window coordinates. Scaling the host would
        // make both the surface and text grow around the same fixed corner.
        host.setScaleX(1); host.setScaleY(1); host.setAlpha(frame.alpha);
        View content = host.getItemsCount() == 0 ? null : (View) host.getItemAt(0).getParent();
        if (content != focusContent) { clearFocus(); focusContent = content; }
        // RenderEffect is inside the canvas scale. Keep its visible blur radius
        // independent of the growing content, as in the reference's outer filter.
        float scale = NebulaMenuBubble.contentScale(frame, host.getWidth(), host.getHeight(), AndroidUtilities.dp(8), closing);
        int step = Math.min(48, Math.round(12 * (1 - frame.content) / scale));
        if (focusContent != null && step != focusStep) {
            NebulaMenuFocus.apply(focusContent, step); focusStep = step;
        }
    }
    private void clearFocus() {
        if (focusContent != null) NebulaMenuFocus.clear(focusContent);
        focusContent = null; focusStep = -1;
    }
    private void updateFrame() {
        if (!viewportReady || !morphEnabled) {
            // Без морфа поверхность не перетекает из зерна в прямоугольник: она
            // уже своего размера, и остаётся только проявиться. Этого и ждут от
            // меню по удержанию — оно раскрывается на месте, у самого сообщения,
            // а не выползает из угла, как меню трёх точек.
            frame.x = host.getWidth() / 2f; frame.y = host.getHeight() / 2f;
            frame.width = host.getWidth(); frame.height = host.getHeight(); frame.radius = NebulaMenuStyle.radius();
            frame.alpha = closing ? closeFrame.alpha * (1 - closeProgress) : Math.min(1, progress * 5);
            frame.content = 1;
            return;
        }
        if (style != 3) {
            float w = host.getWidth(), h = host.getHeight();
            float t = closing ? closeGrowth * (1 - closeProgress * closeProgress * (3 - 2 * closeProgress))
                    : NebulaFlow.response(progress, style);
            growth = t;
            float size = style == NebulaFlow.CASCADE ? .92f + .08f*t : t;
            float travel = style == NebulaFlow.CASCADE ? .93f + .07f*t : t;
            float drop = style == NebulaFlow.DROP ? .425f : 1;
            frame.width = NebulaFlow.mix(seedWidth*drop, w, size);
            frame.height = NebulaFlow.mix(seedHeight*drop, h, size);
            frame.x = NebulaFlow.mix(originX, w/2, travel);
            frame.y = NebulaFlow.mix(originY, h/2, travel);
            frame.radius = NebulaFlow.mix(seedRadius*drop, NebulaMenuStyle.radius(), NebulaFlow.clamp(size));
            frame.content = closing ? closeFrame.content * NebulaFlow.clamp(1 - closeProgress * 3.5f)
                    : NebulaFlow.clamp((t - .30f) / .70f);
            frame.alpha = closing ? closeFrame.alpha * NebulaFlow.clamp(t * 5)
                    : style == NebulaFlow.CASCADE ? NebulaFlow.clamp(t*3) : 1;
            return;
        }
        if (closing) NebulaMenuBubble.closing(frame, closeFrame, closeProgress,
                host.getWidth(), host.getHeight(), originX, originY, seedWidth,seedHeight,seedRadius);
        else NebulaMenuBubble.openingWithin(frame, progress, host.getWidth(), host.getHeight(),
                originX, originY, seedWidth,seedHeight,seedRadius, NebulaMenuStyle.radius(), screen.left, screen.top, screen.right, screen.bottom);
    }
    private float shape(Rect finalBounds) {
        bounds.set(finalBounds);
        if (progress != 1) {
            updateFrame();
            // Map native split/submenu rectangles into the same expanding surface.
            float sx = frame.width / Math.max(1, host.getWidth());
            float sy = frame.height / Math.max(1, host.getHeight());
            bounds.set(frame.x + (bounds.left - host.getWidth() / 2f) * sx,
                    frame.y + (bounds.top - host.getHeight() / 2f) * sy,
                    frame.x + (bounds.right - host.getWidth() / 2f) * sx,
                    frame.y + (bounds.bottom - host.getHeight() / 2f) * sy);
        }
        float x = pullX, y = pullY;
        bounds.left -= Math.max(0, -x); bounds.right += Math.max(0, x);
        bounds.top -= Math.max(0, -y); bounds.bottom += Math.max(0, y);
        return progress == 1 ? NebulaMenuStyle.radius() : frame.radius;
    }
    public void drawSurface(Canvas canvas, Drawable drawable) {
        if (!shaped) { drawable.draw(canvas); return; }
        int save = canvas.save();
        canvas.clipPath(skin);
        drawable.draw(canvas);
        canvas.restoreToCount(save);
    }
    public void applyBounds(Rect rect, Drawable material) {
        shaped = false;
        if (material instanceof BlurredBackgroundDrawable) {
            float pull = (float) Math.hypot(pullX, pullY) / AndroidUtilities.dp(9);
            float lift = Math.min(1f, pull + Math.abs(1f - progress));
            ((BlurredBackgroundDrawable) material).setThickness(AndroidUtilities.dp(10) + Math.round(AndroidUtilities.dp(5) * lift));
        }
        if (pullX == 0 && pullY == 0 && progress == 1) return;
        float radius = shape(rect);
        rect.set(Math.round(bounds.left), Math.round(bounds.top), Math.round(bounds.right), Math.round(bounds.bottom));
        if (style == NebulaFlow.DROP && viewportReady && morphEnabled && progress != 1
                && neck.trace(bounds.centerX(), bounds.centerY(), bounds.width()/2, bounds.height()/2,
                radius, originX, originY, seedRadius, growth)) {
            shaped = true;
            skin.rewind();
            skin.moveTo(neck.xs[0], neck.ys[0]);
            for (int i=1; i<NebulaFlow.Neck.COUNT; i++) skin.lineTo(neck.xs[i],neck.ys[i]);
            skin.close();
            // The material is a single uninterrupted sample across both lobes.
            rect.set((int)Math.floor(neck.left), (int)Math.floor(neck.top),
                    (int)Math.ceil(neck.right), (int)Math.ceil(neck.bottom));
            radius = 0;
        }
        setMaterialRadius(material,radius);
        if (material instanceof BlurredBackgroundDrawable) {
            BlurredBackgroundDrawable glass = (BlurredBackgroundDrawable) material;
            glass.setRadius(radius);
            glass.setIntensity(NebulaGlass.refraction());
        }
    }
    public boolean isMorphing() { return viewportReady && progress != 1; }
    private static void setMaterialRadius(Drawable material,float radius) {
        if(material instanceof android.graphics.drawable.InsetDrawable)
            material=((android.graphics.drawable.InsetDrawable)material).getDrawable();
        if(material instanceof android.graphics.drawable.GradientDrawable)
            ((android.graphics.drawable.GradientDrawable)material).setCornerRadius(radius);
    }
    public void clip(Canvas canvas) {
        if (pullX == 0 && pullY == 0 && progress == 1) return;
        int padding=AndroidUtilities.dp(8);
        contentBounds.set(padding, padding, host.getMeasuredWidth()-padding, host.getMeasuredHeight()-padding);
        float radius = shape(contentBounds);
        clip.rewind(); clip.addRoundRect(bounds, radius, radius, Path.Direction.CW);
        canvas.clipPath(shaped ? skin : clip);
        if (frame.content < 1) canvas.saveLayerAlpha(bounds, Math.round(frame.content * 255));
        // Map the content's padded edges to the same stretched edges as the glass.
        // Clipping alone left the labels/icons stationary under a moving surface.
        updateContentTransform();
        canvas.concat(contentTransform);
    }
    private void updateContentTransform() {
        float padding = AndroidUtilities.dp(8);
        float width = host.getMeasuredWidth(), height = host.getMeasuredHeight();
        float scale = 1, x = width / 2, y = height / 2, surfaceWidth = width, surfaceHeight = height;
        if (progress != 1) {
            updateFrame();
            scale = NebulaMenuBubble.contentScale(frame, width, height, padding, closing);
            x = frame.x; y = frame.y; surfaceWidth = frame.width; surfaceHeight = frame.height;
        }
        contentTransform.setScale(scale, scale);
        contentTransform.postTranslate(x - width / 2 * scale, y - height / 2 * scale);
        // Stretch in the moving bubble's coordinates, then inverse-map touches
        // through this same matrix. Its center follows the glass even mid-reveal.
        float sx = NebulaMenuMotion.stretchScale(pullX, surfaceWidth, padding);
        float sy = NebulaMenuMotion.stretchScale(pullY, surfaceHeight, padding);
        contentTransform.postScale(sx, sy);
        contentTransform.postTranslate(Math.min(0, pullX) + (x - surfaceWidth / 2 + padding) * (1 - sx),
                Math.min(0, pullY) + (y - surfaceHeight / 2 + padding) * (1 - sy));
    }
    public MotionEvent contentTouchEvent(MotionEvent event) {
        if (pullX == 0 && pullY == 0 && progress == 1) return event;
        updateContentTransform();
        if (!contentTransform.invert(inverseContentTransform)) return event;
        MotionEvent copy = MotionEvent.obtain(event);
        copy.transform(inverseContentTransform);
        return copy;
    }
    public void finish() {
        closing = false;
        setProgress(1);
        clearFocus();
        Drawable material = host.getBackgroundDrawable();
        setMaterialRadius(material,NebulaMenuStyle.radius());
        if (material instanceof BlurredBackgroundDrawable) {
            ((BlurredBackgroundDrawable) material).setRadius(NebulaMenuStyle.radius());
            ((BlurredBackgroundDrawable) material).setIntensity(NebulaGlass.refraction());
        }
    }
    public void prepareClose() {
        // Some native callers show a popup without an entry animation: it is
        // already open, so only its source is missing, not its progress.
        if (!began) { removeOriginListener(); clearFocus(); began = true; originResolved = false; progress = 1; clockStart = 0; }
        stopTouch();
        // Источник ищется заново, где якорь сейчас: окно меню могли сдвинуть
        // после открытия, а подменю — изменить его размер. Точка, посчитанная
        // в первом кадре, уводила закрытие в чужой угол.
        locateOrigin(false);
        closeProgress = 0; closeStart = progress;
        updateFrame(); closeFrame.copy(frame); closeGrowth = growth;
        closing = true;
    }
    public void setCloseProgress(float value) {
        closeProgress = Math.max(0, Math.min(1, value));
        progress = closeStart * (1 - closeProgress * closeProgress);
        applyMotion(); host.invalidate();
    }
    public int getCloseDuration() {
        return viewportReady ? NebulaMenuBubble.closeDuration(closeFrame, host.getWidth(), host.getHeight(), seed) : 180;
    }
}
