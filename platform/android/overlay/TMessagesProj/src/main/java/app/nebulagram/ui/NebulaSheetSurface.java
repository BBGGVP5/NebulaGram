package app.nebulagram.ui;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.Build;
import android.view.View;
import android.view.ViewTreeObserver;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LiteMode;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.blur3.BlurredBackgroundDrawableViewFactory;
import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;
import org.telegram.utils.glass.GlassEngine;
import org.telegram.utils.glass.source.GlassSourceColor;
import org.telegram.utils.glass.source.GlassSourceRenderNode;

/** One backdrop per dialog, sampled only from the separate originating window. */
@android.annotation.TargetApi(31)
public final class NebulaSheetSurface implements View.OnAttachStateChangeListener, ViewTreeObserver.OnPreDrawListener {
    private final View host, root;
    private final GlassSourceRenderNode source;
    private final BlurredBackgroundDrawable[] materials = new BlurredBackgroundDrawable[3];
    private final BlurredBackgroundDrawableViewFactory factory;
    private final Theme.ResourcesProvider provider;
    private static final class Sections {
        final java.util.ArrayList<BlurredBackgroundDrawable> drawables = new java.util.ArrayList<>();
        int used;
        boolean ready;
        int x, y;
    }
    private final java.util.WeakHashMap<View, Sections> sections = new java.util.WeakHashMap<>();
    private final int[] sectionPosition = new int[2];
    private final int[] origin = new int[2], position = new int[2];
    private boolean ready;
    private final boolean readableModal;

    public static NebulaSheetSurface create(View host, View anchor, Theme.ResourcesProvider provider) {
        return create(host, anchor, provider, false);
    }

    public static NebulaSheetSurface create(View host, View anchor, Theme.ResourcesProvider provider, boolean readableModal) {
        if (anchor == null || org.telegram.ui.PhotoViewer.isViewerWindow(anchor.getRootView())
                || !NebulaMenuStyle.enabled() || Build.VERSION.SDK_INT < 31
                || !LiteMode.isEnabled(LiteMode.FLAG_CHAT_BLUR)) return null;
        return new NebulaSheetSurface(host, anchor.getRootView(), provider, readableModal);
    }

    private NebulaSheetSurface(View host, View root, Theme.ResourcesProvider provider, boolean readableModal) {
        this.host = host;
        this.readableModal = readableModal;
        this.root = root;
        this.provider = provider;
        GlassSourceColor fallback = new GlassSourceColor();
        fallback.setColor(Theme.getColor(Theme.key_dialogBackground, provider));
        source = new GlassSourceRenderNode(fallback);
        source.setBlur(AndroidUtilities.dpf2(Math.max(readableModal ? 38 : 24, NebulaGlass.blur())));
        factory = new BlurredBackgroundDrawableViewFactory(source);
        factory.setLiquidGlassEffectAllowed(NebulaMenuStyle.animated());
        for (int i = 0; i < materials.length; i++) {
            materials[i] = factory.create(host).setColorProvider(NebulaMenuStyle.sheetProvider(provider, readableModal));
            materials[i].setRadius(AndroidUtilities.dp(24));
            materials[i].setThickness(AndroidUtilities.dp(4));
            materials[i].setIntensity(NebulaGlass.refraction());
        }
        host.addOnAttachStateChangeListener(this);
        if (host.isAttachedToWindow()) onViewAttachedToWindow(host);
    }

    public boolean isReady() { return ready && NebulaMenuStyle.enabled(); }

    // A RenderNode from another live window can keep a decoder buffer in
    // two display lists. Sample the already presented surface once instead.
    // The movie itself remains visible through the area above the sheet.
    private Object videoRequest;
    private boolean videoBackdropReady;

    public void useVideoBackdrop(android.view.Window window) {
        final Object request = videoRequest = new Object();
        ready = videoBackdropReady = false;
        int w = root.getWidth(), h = root.getHeight();
        if (window == null || root != window.peekDecorView() || w <= 0 || h <= 0
                || (window.getAttributes().flags & android.view.WindowManager.LayoutParams.FLAG_SECURE) != 0) return;
        android.graphics.Bitmap small = android.graphics.Bitmap.createBitmap(
                Math.max(1, w / 6), Math.max(1, h / 6), android.graphics.Bitmap.Config.ARGB_8888);
        try {
            android.view.PixelCopy.request(window, small, result -> {
                if (request != videoRequest || result != android.view.PixelCopy.SUCCESS
                        || !host.isAttachedToWindow() || !root.isAttachedToWindow()
                        || w != root.getWidth() || h != root.getHeight()) {
                    small.recycle();
                    return;
                }
                Canvas capture = source.beginRecording(w, h);
                try {
                    capture.drawBitmap(small, null, new Rect(0, 0, w, h),
                            new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG));
                } finally {
                    source.endRecording();
                }
                videoBackdropReady = true;
                host.invalidate();
            }, new android.os.Handler(android.os.Looper.getMainLooper()));
        } catch (IllegalArgumentException unavailableSurface) {
            // The window may lose its surface during dismissal. Use the native tray.
            small.recycle();
        }
    }

    @Override public boolean onPreDraw() {
        final boolean wasReady = ready;
        ready = false;
        for (Sections bucket : sections.values()) bucket.used = 0;
        // Never sample the sheet itself, including when hosted in a same-window bubble.
        if (!root.isAttachedToWindow() || host.getRootView() == root || root.getWidth() <= 0
                || root.getHeight() <= 0 || source.inRecording()) {
            updateSectionViews(wasReady);
            return true;
        }
        if (videoRequest == null) {
            Canvas capture = source.beginRecording(root.getWidth(), root.getHeight());
            try { root.draw(capture); } finally { source.endRecording(); }
        } else if (!videoBackdropReady) {
            updateSectionViews(wasReady);
            return true;
        }
        root.getLocationOnScreen(origin);
        host.getLocationOnScreen(position);
        for (BlurredBackgroundDrawable material : materials)
            material.setSourceOffset(position[0] - origin[0], position[1] - origin[1]);
        ready = true;
        updateSectionViews(wasReady);
        return true;
    }

    /** Track fallback draws too: a cached opaque section must redraw when capture becomes ready. */
    public void trackSection(View view) {
        if (!sections.containsKey(view)) sections.put(view, new Sections());
    }

    private void updateSectionViews(boolean wasReady) {
        if (wasReady != ready) host.invalidate();
        for (java.util.Map.Entry<View, Sections> entry : sections.entrySet()) {
            View view = entry.getKey();
            if (view == null || !view.isAttachedToWindow()) continue;
            Sections bucket = entry.getValue();
            view.getLocationOnScreen(sectionPosition);
            int x = sectionPosition[0] - origin[0], y = sectionPosition[1] - origin[1];
            boolean changed = bucket.ready != ready || ready && (bucket.x != x || bucket.y != y);
            bucket.ready = ready;
            bucket.x = x;
            bucket.y = y;
            // No unconditional invalidation: idle sheets must not schedule a redraw loop.
            if (changed) view.invalidate();
        }
    }

    public boolean draw(Canvas canvas, Rect bounds, int insetX, int insetTop, int alpha, int slot) {
        if (!isReady() || !canvas.isHardwareAccelerated()
                || (readableModal && (!LiteMode.isEnabled(LiteMode.FLAG_CHAT_BLUR)
                    || !GlassEngine.getCurrentGlassSettings().isBlurEnabled
                    || (NebulaGlass.custom() && NebulaGlass.blur() < 1f)))
                || bounds.width() <= 2 * insetX || bounds.height() <= insetTop) return false;
        BlurredBackgroundDrawable material = materials[slot];
        material.setBounds(bounds.left + insetX, bounds.top + insetTop, bounds.right - insetX, bounds.bottom);
        material.setAlpha(alpha);
        material.draw(canvas);
        return true;
    }

    public boolean drawFloating(Canvas canvas, Rect bounds, float radius) {
        if (!LiteMode.isEnabled(LiteMode.FLAG_CHAT_BLUR)
                || !GlassEngine.getCurrentGlassSettings().isBlurEnabled) return false;
        materials[0].setRadius(radius);
        return draw(canvas, bounds, 0, 0, 255, 0);
    }

    private BlurredBackgroundDrawable tray;
    private float trayRadius = -1;
    private int trayColor;

    /** Backing of the entire attach tray, not its cards. Share their capture without a second full-window lens. */
    public boolean drawAttachmentBody(Canvas canvas, int left, int top, int right, int bottom, float radius, int color) {
        if (!isReady() || !canvas.isHardwareAccelerated() || left >= right || top >= bottom
                || Color.alpha(color) != 255 || !LiteMode.isEnabled(LiteMode.FLAG_CHAT_BLUR)
                || !GlassEngine.getCurrentGlassSettings().isBlurEnabled
                || (NebulaGlass.custom() && NebulaGlass.blur() < 1f)) return false;
        if (tray == null) {
            trayColor = color;
            tray = new BlurredBackgroundDrawable(source).setColorProvider(new NebulaMenuStyle.Material(provider)
                    .setBackgroundColor((r, dark) -> Theme.multAlpha(trayColor, Math.max(dark ? .84f : .91f, NebulaMenuStyle.opacity())))
                    .setStrokeColorTop(0x9fffffff, 0x30ffffff)
                    .setStrokeWidth(AndroidUtilities.dpf2(.6f), 0)
                    .build());
        } else if (trayColor != color) {
            trayColor = color;
            tray.updateColors();
        }
        // The lower edge is already beyond the viewport. A uniform radius clips on Android 12 too.
        if (trayRadius != radius) {
            tray.setRadius(radius);
            trayRadius = radius;
        }
        tray.setSourceOffset(position[0] - origin[0], position[1] - origin[1]);
        tray.setBounds(left, top, right, bottom);
        tray.draw(canvas);
        return true;
    }

    public boolean drawSection(View view, Canvas canvas, RectF bounds, float topRadius, float bottomRadius, float alpha) {
        trackSection(view);
        if (!isReady() || !canvas.isHardwareAccelerated() || bounds.isEmpty()) return false;
        Sections bucket = sections.get(view);
        // Draw slots are reset once per window frame, not between blur and onscreen passes.
        if (bucket.used == bucket.drawables.size()) {
            BlurredBackgroundDrawable drawable = factory.create().setColorProvider(NebulaMenuStyle.sheetProvider(provider));
            drawable.setThickness(AndroidUtilities.dp(4));
            drawable.setIntensity(NebulaGlass.refraction());
            bucket.drawables.add(drawable);
        }
        BlurredBackgroundDrawable drawable = bucket.drawables.get(bucket.used++);
        view.getLocationOnScreen(sectionPosition);
        drawable.setSourceOffset(sectionPosition[0] - origin[0], sectionPosition[1] - origin[1]);
        drawable.setRadius(topRadius, topRadius, bottomRadius, bottomRadius);
        drawable.setBounds(Math.round(bounds.left), Math.round(bounds.top), Math.round(bounds.right), Math.round(bounds.bottom));
        drawable.setAlpha(Math.round(255 * Math.max(0f, Math.min(1f, alpha))));
        drawable.draw(canvas);
        return true;
    }

    @Override public void onViewAttachedToWindow(View view) {
        view.getViewTreeObserver().removeOnPreDrawListener(this);
        view.getViewTreeObserver().addOnPreDrawListener(this);
    }
    @Override public void onViewDetachedFromWindow(View view) {
        if (videoBackdropReady && !source.inRecording()) {
            // The dialog can be kept for the next tap. Drop the recorded image.
            source.beginRecording(1, 1);
            source.endRecording();
        }
        videoRequest = null;
        ready = videoBackdropReady = false;
        sections.clear();
        if (view.getViewTreeObserver().isAlive()) view.getViewTreeObserver().removeOnPreDrawListener(this);
    }
}
