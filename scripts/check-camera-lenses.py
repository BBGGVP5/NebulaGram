"""Run the round recorder's physical lens routing against a deterministic camera queue."""
from pathlib import Path
import subprocess
import sys
import tempfile

root = Path(__file__).resolve().parents[1]
ui = root / 'platform/android/overlay/TMessagesProj/src/main/java/app/nebulagram/ui'
tree = Path(sys.argv[1]) / 'TMessagesProj/src/main/java/org/telegram'
controller = (tree / 'utils/recorder/round/RoundVideoCameraController.java').read_text(encoding='utf-8')
view = (tree / 'ui/Components/InstantCameraView2.java').read_text(encoding='utf-8')
assert 'output.setPhysicalCameraId(physicalLens)' in controller
assert 'if (physicalLens != null) return;' in controller
assert 'camera.getPhysicalCameraInfos()' in (ui / 'NebulaCameraXLenses.java').read_text(encoding='utf-8')
assert 'if (lens != null || (session != null && session.isChangingLens()))' in view
assert 'session.getPhysicalLens() != null' in view
start = controller.index('    private volatile List<NebulaRoundLens>')
methods = controller[start:controller.index('    private volatile float nebulaExposure;', start)]
discovery = methods.index('    private void discoverLenses()')
methods = methods[:discovery] + methods[methods.index('    private void resetLenses()', discovery):]
methods = methods.replace('@Nullable ', '')
first = controller.index('                    if (changingLens) {', controller.index('public void onCaptureCompleted('))
ack = controller[first:controller.index('                    verifyTorchResult(', first)]
test = r"""
package app.nebulagram.ui;
import java.util.*;

class LensCheck {
    static class Handler {
        Runnable queued, timeout;
        boolean post(Runnable r) { queued = r; return true; }
        void postDelayed(Runnable r, int delay) { timeout = r; }
        void removeCallbacks(Runnable r) { if (timeout == r) timeout = null; }
    }
    static class RoundVideoSession { enum CameraFacing { BACK, FRONT } }
    enum AfterClose { RETRY_SESSION }
    static final int FIRST_FRAME_TIMEOUT_MS = 2000;
    Handler cameraHandler = new Handler();
    boolean active = true, stopping, switchingCamera, dualActiveMode;
    Object warmCameraDevice, cameraDevice = new Object(), captureSession = new Object();
    RoundVideoSession.CameraFacing activeFacing = RoundVideoSession.CameraFacing.BACK;
    float zoomProgress = .7f;
    Runnable applyZoomRunnable = () -> {};
    LensCheck callback = this, diagnostics = this;
    int sessions, recoveries;
    void onLensesChanged() {}
    void log(String s) {}
    void closeCaptureSession() { captureSession = null; }
    void createCaptureSession() { sessions++; captureSession = new Object(); }
    void closeAllAndReopen(String reason, Exception e) { recoveries++; createCaptureSession(); }
    void disableDualActive(String reason, Exception e) { dualActiveMode = false; }
    void disableDualActive(String reason, Exception e, AfterClose after) {
        dualActiveMode = false; warmCameraDevice = null; createCaptureSession();
    }
    void frame() { FRAME_ACK }
    ROUTING
    static NebulaRoundLens lens(String id, float focal) { return new NebulaRoundLens(id, focal); }
    static void check(boolean ok) { if (!ok) throw new AssertionError(); }
    public static void main(String[] args) {
        LensCheck c = new LensCheck();
        check(NebulaRoundLens.rank(Arrays.asList(lens("1", 25), lens("2", 25.2f), lens("3", Float.NaN)), 0).isEmpty());
        c.lenses = NebulaRoundLens.rank(Arrays.asList(lens("long", 120), lens("wide", 24),
                lens("ultra", 14), lens("tele", 72), lens("depth", 0)), 24);
        check(c.lenses.size() == 4);
        check(Arrays.equals(NebulaRoundLens.zoomStops(c.lenses, .6f, 60), new float[]{.6f, 1, 3, 5, 10}));
        check(Arrays.equals(NebulaRoundLens.zoomStops(c.lenses, 1, 3), new float[]{1, 3}));
        String[] labels = { "UW", "W", "T 3×", "T 5×" };
        for (int i = 0; i < labels.length; i++) check(labels[i].equals(c.lenses.get(i).label));
        check(!c.selectLens("unknown") && !c.selectLens(null));
        check(c.selectLens("wide") && !c.selectLens("tele"));
        c.cameraHandler.queued.run();
        check("wide".equals(c.physicalLens()) && c.changingLens() && c.zoomProgress == 0f);
        c.frame();
        check(!c.changingLens() && c.cameraHandler.timeout == null && !c.selectLens("wide"));
        check(c.selectLens(null));
        c.cameraHandler.queued.run();
        c.frame();
        check(c.physicalLens() == null && c.sessions == 2);
        c.warmCameraDevice = new Object();
        c.dualActiveMode = true;
        check(c.selectLens("tele"));
        c.cameraHandler.queued.run();
        check(!c.dualActiveMode && c.sessions == 3);
        c.cameraHandler.timeout.run();
        check(c.physicalLens() == null && c.recoveries == 1 && c.changingLens());
        c.frame();
        check(!c.selectLens("tele"));
        check(c.selectLens("ultra"));
        c.cameraHandler.queued.run();
        check(c.restoreAutoLens("HAL rejected output") && !c.restoreAutoLens("duplicate error"));
        c.frame();
        check(c.recoveries == 2 && !c.selectLens("ultra"));
        check(c.selectLens("long"));
        c.resetLenses();
        c.cameraHandler.queued.run();
        check(!c.changingLens() && c.physicalLens() == null && c.lenses().isEmpty() && c.sessions == 6);
        System.out.println("CameraX physical optics, dual handoff, AUTO, first-frame acknowledgement, rejection and timeout passed");
    }
}
""".replace('ROUTING', methods).replace('FRAME_ACK', ack)
with tempfile.TemporaryDirectory(prefix='nebula-physical-lens-') as folder:
    file = Path(folder) / 'LensCheck.java'
    file.write_text(test, encoding='utf-8')
    subprocess.run(['javac', '-encoding', 'UTF-8', '-d', folder, file, ui / 'NebulaRoundLens.java'], check=True)
    subprocess.run(['java', '-cp', folder, 'app.nebulagram.ui.LensCheck'], check=True)
