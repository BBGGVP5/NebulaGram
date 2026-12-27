"""Exercise the actual ImageReceiver overlay code without Android or a decoder."""
import subprocess
import sys
import tempfile
from pathlib import Path

root = Path(sys.argv[1]) / 'TMessagesProj/src/main/java/org/telegram'
source = (root / 'messenger/ImageReceiver.java').read_text(encoding="utf-8")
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
