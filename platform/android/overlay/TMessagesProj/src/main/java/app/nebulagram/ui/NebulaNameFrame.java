package app.nebulagram.ui;

import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.RenderNode;
import java.util.function.Consumer;

/** One transient display list for a title reveal. Keep the actual profile
 * at its final size and position so its glass, lists and toolbar don't have
 * to follow every change to the clip. Never used for interactive swipes. */
@android.annotation.TargetApi(29)
final class NebulaNameFrame {
    private final RenderNode frame = new RenderNode("profile-title");
    private final Outline crop = new Outline();
    private int width, height;
    private boolean recording;

    NebulaNameFrame() {
        frame.setClipToOutline(true);
    }

    void transform(int w, int h, int ix, int iy, float radius, float scale, float dx, float dy, float alpha) {
        if (width != w || height != h) {
            width = w;
            height = h;
            frame.discardDisplayList();
            frame.setPosition(0, 0, w, h);
            frame.setUseCompositingLayer((long) w * h <= 4_200_000L
                    && org.telegram.messenger.SharedConfig.getDevicePerformanceClass()
                       > org.telegram.messenger.SharedConfig.PERFORMANCE_CLASS_LOW, null);
        }
        crop.setRoundRect(ix, iy, w - ix, h - iy, radius);
        frame.setOutline(crop);
        frame.setScaleX(scale);
        frame.setScaleY(scale);
        frame.setTranslationX(dx);
        frame.setTranslationY(dy);
        frame.setAlpha(alpha);
    }

    boolean draw(Canvas canvas, int w, int h, Consumer<Canvas> content) {
        if (recording || w <= 0 || h <= 0 || w != width || h != height) return false;
        if (!frame.hasDisplayList()) {
            Canvas target = frame.beginRecording(w, h);
            recording = true;
            try {
                content.accept(target);
            } finally {
                recording = false;
                frame.endRecording();
            }
        }
        canvas.drawRenderNode(frame);
        return true;
    }

    void release() {
        frame.discardDisplayList();
    }
}
