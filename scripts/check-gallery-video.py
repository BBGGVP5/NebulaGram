"""Exercise video overlay and frame buffer behavior without the Android runtime."""
import subprocess
import sys
import tempfile
from pathlib import Path

root = Path(sys.argv[1]) / 'TMessagesProj/src/main/java/org/telegram'
source = (root / 'messenger/ImageReceiver.java').read_text(encoding="utf-8")
# Replaying the viewer window into a backdrop can expose the chat behind a SurfaceView.
viewer = (root / 'ui/PhotoViewer.java').read_text(encoding="utf-8")
assert 'viewer.windowView.getRootView() == root' in viewer
for surface in ('NebulaMenuBackdrop.java', 'NebulaSheetSurface.java'):
    code = (root.parents[1] / 'app/nebulagram/ui' / surface).read_text(encoding="utf-8")
    assert code.index('PhotoViewer.isViewerWindow(anchor.getRootView())') < code.index('root.draw('), surface
# The hole in a translucent viewer can expose the chat even without a backdrop
# capture. Exercise the production decision before ExoPlayer binds its output.
start = viewer.index('    private boolean useSeparateVideoSurface()')
end = viewer.index('    private void createVideoTextureView(', start)
factory = viewer[end:viewer.index('        firstFrameView = new FirstFrameView(', end)]
assert factory.index('if (imagesArrLocals.isEmpty())') < factory.index('if (useSeparateVideoSurface())')
assert factory.index('if (useSeparateVideoSurface())') < factory.index('new SurfaceView(') < factory.index('new TextureView(')
assert 'new VideoEditTextureView(' in factory and 'setSurfaceTexture(injectingVideoPlayerSurface)' in factory
surface_test = """
class ViewerOutput {
    static class View {
        boolean attached, accelerated;
        boolean isAttachedToWindow() { return attached; }
        boolean isHardwareAccelerated() { return accelerated; }
    }
    static class Activity {
        View decor = new View();
        Activity getWindow() { return this; }
        View getDecorView() { return decor; }
    }
    static class Message {
        boolean video;
        boolean isVideo() { return video; }
    }
    Activity parentActivity = new Activity();
    View windowView = new View();
    Message currentMessageObject;
    Object injectingVideoPlayerSurface;
    boolean ALLOW_USE_SURFACE = true;
""" + viewer[start:end] + """
    public static void main(String[] args) {
        ViewerOutput v = new ViewerOutput();
        v.parentActivity.decor.accelerated = true;
        assert v.useSeparateVideoSurface(); // non-message viewer
        v.currentMessageObject = new Message();
        assert v.useSeparateVideoSurface(); // non-video
        v.currentMessageObject.video = true;
        assert !v.useSeparateVideoSurface(); // opened before first layout
        v.windowView.attached = true;
        assert v.useSeparateVideoSurface(); // software window
        v.windowView.accelerated = true;
        assert !v.useSeparateVideoSurface(); // message video with popup
        v.currentMessageObject = null;
        v.injectingVideoPlayerSurface = new Object();
        assert !v.useSeparateVideoSurface(); // preserve injected texture
        v.injectingVideoPlayerSurface = null;
        v.ALLOW_USE_SURFACE = false;
        assert !v.useSeparateVideoSurface(); // pre-Android 11
    }
}
"""
with tempfile.TemporaryDirectory() as folder:
    Path(folder, "ViewerOutput.java").write_text(surface_test, encoding="utf-8")
    subprocess.run(["javac", "-encoding", "UTF-8", "ViewerOutput.java"], cwd=folder, check=True)
    subprocess.run(["java", "-ea", "ViewerOutput"], cwd=folder, check=True)
print("Video viewer: message composition, window attachment, software and injected outputs passed")

sheet = (root / 'ui/Components/ChatAttachAlert.java').read_text(encoding="utf-8")
assert 'super.onStart();\n        keepChatVideo();' in sheet
assert 'receiver.endNebulaVideoOverlay();\n        nebulaPlaying.clear();' in sheet
assert 'cell.getMessageObject().isVideo()' in sheet and 'view.getY() >= list.getHeight()' in sheet
assert sheet.index('videoVisible = true;') < sheet.index('receiver.beginNebulaVideoOverlay()')
assert 'if (videoVisible && nebulaSheetSurface != null)' in sheet and 'nebulaSheetSurface.useVideoBackdrop(' in sheet
surface = (Path(__file__).resolve().parents[1] / 'platform/android/overlay/TMessagesProj/src/main/java/app/nebulagram/ui/NebulaSheetSurface.java').read_text(encoding="utf-8")
assert 'request != videoRequest' in surface and 'FLAG_SECURE' in surface
assert 'PixelCopy.request(window' in surface and 'videoRequest = null;' in surface
code = source[source.index('private AnimatedFileDrawable nebulaOverlayAnimation;'):source.index('public void getParentPosition(')]
skip = next(line for line in source.splitlines() if 'layer == 512' in line and 'hasNebulaVideoOverlay()' in line)
test = """
public class VideoOverlay {
    static class View {
        int frames;
        View parent;
        void invalidate(int... bounds) { frames++; }
        View getParent() { return parent; }
    }
    static class AnimatedFileDrawable {
        boolean playing = true;
        boolean isRunning() { return playing; }
    }
    boolean attachedToWindow = true, allowStartAnimation = true, invalidateAll;
    int currentOpenedLayerFlags, imageX, imageY, imageW, imageH;
    View parentView = new View();
    AnimatedFileDrawable video = new AnimatedFileDrawable();
    AnimatedFileDrawable getAnimation() { return video; }
    """ + code + """
    void stop(int layer) {
        """ + skip + """
        currentOpenedLayerFlags |= layer;
    }
    public static void main(String[] args) {
        VideoOverlay r = new VideoOverlay();
        View list = r.parentView.parent = new View();
        r.video.playing = false;
        assert !r.beginNebulaVideoOverlay();
        r.video.playing = true;
        assert r.beginNebulaVideoOverlay();
        r.stop(512);
        assert r.currentOpenedLayerFlags == 0;
        for (int i = 1; i <= 120; i++) {
            r.invalidate();
            assert list.frames == i && r.parentView.frames == i;
        }
        r.allowStartAnimation = false;
        r.invalidate();
        assert list.frames == 120;
        r.allowStartAnimation = true;
        r.attachedToWindow = false;
        assert !r.hasNebulaVideoOverlay();
        r.attachedToWindow = true;
        assert r.beginNebulaVideoOverlay();
        r.endNebulaVideoOverlay();
        assert r.hasNebulaVideoOverlay();
        r.video = new AnimatedFileDrawable();
        assert !r.hasNebulaVideoOverlay();
        r.endNebulaVideoOverlay();
        assert r.beginNebulaVideoOverlay();
        r.video.playing = false;
        r.stop(512);
        assert r.currentOpenedLayerFlags == 512;
        r.endNebulaVideoOverlay();
        r.video.playing = true;
        assert !r.beginNebulaVideoOverlay();
        r.currentOpenedLayerFlags = 0;
        assert r.beginNebulaVideoOverlay();
        r.stop(8);
        assert r.currentOpenedLayerFlags == 8;
        r.endNebulaVideoOverlay();
        assert !r.hasNebulaVideoOverlay() && r.nebulaOverlayAnimation == null;
    }
}
"""
with tempfile.TemporaryDirectory() as folder:
    Path(folder, "VideoOverlay.java").write_text(test, encoding="utf-8")
    subprocess.run(["javac", "-encoding", "UTF-8", "VideoOverlay.java"], cwd=folder, check=True)
    subprocess.run(["java", "-ea", "VideoOverlay"], cwd=folder, check=True)
print("Video behind gallery: invalidation, pause, layer scope, detach, rebind and cleanup passed")

# Decode success must include writing the output. Otherwise the UI advances to stale pixels.
native = (Path(sys.argv[1]) / 'TMessagesProj/jni/gifvideo.cpp').read_text(encoding='utf-8')
decoder = native[native.index('AnimatedFileNative_nGetVideoFrame('):native.index('jint videoOnJNILoad(')]
assert 'return writeFrameToBitmap(env, info, frame, data, bitmap);' in decoder
write = native[native.index('static inline bool writeFrameToBitmap('):native.index('AnimatedFileNative_nGetFrameAtTime(')]
assert 'AndroidBitmap_unlockPixels(env, bitmap) != ANDROID_BITMAP_RESULT_SUCCESS || !written' in write
assert write.index('AndroidBitmap_unlockPixels') < write.index('dataArr[3] =')

# Model a retained display list. A shader can outlive the pixels it first observed.
buffer = (root / "ui/Components/AnimatedFileBuffer.java").read_text(encoding="utf-8")
buffer = buffer[buffer.index("public class AnimatedFileBuffer"):]
fixture = """
import java.util.Arrays;
class DrawingInBackgroundThreadDrawable { static final int THREAD_COUNT = 2; }
class Bitmap {
    enum Config { ARGB_8888 }
    static Bitmap createBitmap(int w, int h, Config c) { return new Bitmap(); }
    int generation;
    int getGenerationId() { return generation; }
    int getWidth() { return 16; }
    int getHeight() { return 16; }
    void recycle() {}
}
class Shader { enum TileMode { CLAMP } }
class BitmapShader {
    final int frame;
    BitmapShader(Bitmap b, Shader.TileMode x, Shader.TileMode y) { frame = b.generation; }
}
class BufferCheck {
    public static void main(String[] args) {
        AnimatedFileBuffer[] ring = new AnimatedFileBuffer[3];
        for (int i = 0; i < ring.length; i++) ring[i] = AnimatedFileBuffer.of(16, 16);
        BitmapShader retained = ring[0].getShader();
        for (int frame = 1; frame <= 180; ++frame) {
            AnimatedFileBuffer b = ring[frame % ring.length];
            b.bitmap.generation = frame;
            BitmapShader current = b.getShader();
            assert current.frame == frame && current != retained;
            assert b.getShader() == current;
        }
        assert retained.frame == 0;
    }
}
"""
with tempfile.TemporaryDirectory() as folder:
    Path(folder, "AnimatedFileBuffer.java").write_text(fixture + buffer, encoding="utf-8")
    subprocess.run(["javac", "-encoding", "UTF-8", "AnimatedFileBuffer.java"], cwd=folder, check=True)
    subprocess.run(["java", "-ea", "BufferCheck"], cwd=folder, check=True)
print("Video shaders: 180 frames, three reused buffers, generation tracking and unchanged-frame reuse passed")
