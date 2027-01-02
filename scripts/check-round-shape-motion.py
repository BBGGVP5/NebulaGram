'''Run the patched round-video spring and picker hit testing on the host JVM.'''
from pathlib import Path
import subprocess
import sys
import tempfile

base = Path(sys.argv[1]) / 'TMessagesProj/src/main/java/org/telegram'
ui = base / 'ui/Components'
camera = (ui / 'InstantCameraView2.java').read_text(encoding='utf-8')
picker = (ui / 'VideoMessageShapeIsland.java').read_text(encoding='utf-8')
shapes = base / 'utils/roundvideo/RoundVideoShapes.java'

# Exercise the exact frame update, without an Android camera session or a GL surface.
tick = camera[camera.index('private final Runnable shapeTick'):]
tick = tick[tick.index('final float[] target = RoundVideoShapes.profile(currentShape);'):tick.index('if (!moving) {')]


def method(signature):
    start = picker.index(signature)
    return picker[start:picker.index('\n    }', start) + 6]


harness = '''
import org.telegram.utils.roundvideo.RoundVideoShapes;
public class Motion {
    static class Build { static class VERSION { static int SDK_INT = 33; } }
    static class ValueAnimator {
        static boolean enabled = true;
        static boolean areAnimatorsEnabled() { return enabled; }
    }
    static class AndroidUtilities {
        static float density;
        static int dp(float x) { return (int)Math.ceil(x * density); }
    }
    final float[] shapeR = RoundVideoShapes.profile(0).clone();
    final float[] shapeV = new float[shapeR.length];
    int currentShape;
    void advance(float dt) {
        ''' + tick + '''
        for (float r : out) assert r > 0 && r <= 1 : r;
    }
    static void same(float[] a, float[] b) {
        for (int i = 0; i < a.length; i++) assert Math.abs(a[i] - b[i]) < .00001f : i;
    }
    final Object[] glyphs = new Object[RoundVideoShapes.COUNT];
    boolean open;
    int selected = RoundVideoShapes.HEART;
    float openK;
    int getWidth() { return AndroidUtilities.dp(OPEN_DP + 6); }
    int getHeight() { return AndroidUtilities.dp(CLOSED_DP + 6); }
    ''' + next(line for line in picker.splitlines() if 'int CLOSED_DP =' in line) + '''
    ''' + method('public float currentWidth()') + method('private float rightEdge()') + '''
    ''' + method('private float slotCenter(') + method('private int hit(') + '''
    void checkPicker() {
        for (float density : new float[]{1f, 1.5f, 2.625f, 3.5f}) {
            AndroidUtilities.density = density;
            float y = getHeight() / 2f;
            open = false;
            openK = 0;
            assert hit(0, y) == -1;
            assert hit(slotCenter(selected), y) == selected;
            open = true;
            for (float f : new float[]{.35f, .65f, .9f, 1f}) {
                openK = f;
                for (int i = 0; i < glyphs.length; i++) {
                    assert hit(slotCenter(i), y) == i;
                    assert hit(slotCenter(i), -1) == -1;
                }
                assert hit(getWidth() + 1, y) == -1;
            }
        }
    }
    public static void main(String[] args) {
        new Motion().checkPicker();
        float[] triangle = RoundVideoShapes.profile(RoundVideoShapes.PYRAMID);
        int n = triangle.length;
        assert triangle[3*n/4] > .97f && triangle[n/4] < .61f;
        for (int j = 0; j < n; j++) {
            assert triangle[j] > 0 && triangle[j] <= 1;
            assert Math.abs(triangle[j] - triangle[(n + n/2 - j) % n]) < .001f;
        }
        for (int hz : new int[]{30, 60, 90, 120, 144, 240}) {
            Motion a = new Motion(), ref = new Motion();
            // Change the destination before the previous transition can settle.
            for (int shape : new int[]{1, 2, 0, 3, 4, 1}) {
                a.currentShape = ref.currentShape = shape;
                ref.advance(1f / 6);
                for (int i = 0; i < hz / 6; i++) a.advance(1f / hz);
                same(a.shapeR, ref.shapeR);
            }
            for (int i = 0; i < hz; i++) a.advance(1f / hz);
            same(a.shapeR, RoundVideoShapes.profile(a.currentShape));
        }
        Motion m = new Motion();
        m.currentShape = RoundVideoShapes.HEXAGON;
        m.advance(.05f);
        ValueAnimator.enabled = false;
        m.advance(0);
        same(m.shapeR, RoundVideoShapes.profile(m.currentShape));
        same(m.shapeV, new float[m.shapeV.length]);
        System.out.println("Round motion passed: rapid switches, 30-240 Hz, reduced motion and picker hit targets");
    }
}
'''
with tempfile.TemporaryDirectory(prefix='round-motion-') as tmp:
    path = Path(tmp) / 'Path.java'
    path.write_text('''package android.graphics;
public class Path {
    public void rewind() {}
    public void moveTo(float x, float y) {}
    public void quadTo(float x, float y, float u, float v) {}
    public void close() {}
}''', encoding='utf-8')
    gesture = Path(__file__).resolve().parents[1] / 'platform/android/overlay/TMessagesProj/src/main/java/app/nebulagram/ui/NebulaRoundGesture.java'
    test = Path(tmp) / 'GestureCheck.java'
    test.write_text('''package app.nebulagram.ui;
public class GestureCheck {
    public static void main(String[] args) {
        NebulaRoundGesture gate = new NebulaRoundGesture();
        assert gate.accept("Victory", .4f, 50) == 0;
        assert gate.accept("Victory", .85f, 200) == 0;
        assert gate.accept("Victory", .86f, 360) == 3;
        for (int i = 1; i < 20; i++) assert gate.accept("Victory", .99f, 360 + i * 165) == 0;
        for (int i = 0; i < 3; i++) assert gate.accept("", 0, 3700 + 165*i) == 0;
        assert gate.accept("Thumb_Up", .9f, 4250) == 0;
        assert gate.accept("Thumb_Up", .9f, 4400) == 2;
        for (int i = 0; i < 3; i++) assert gate.accept("Open_Palm", 1, 4600 + 165*i) == 0;
        assert gate.accept("Victory", .9f, 5200) == 0;
        assert gate.accept("Victory", .9f, 5400) == 0;
        assert gate.accept("Victory", .9f, 6450) == 3;
    }
}''', encoding='utf-8')
    main = Path(tmp) / 'Motion.java'
    main.write_text(harness, encoding='utf-8')
    subprocess.run(['javac', '-encoding', 'UTF-8', '-d', tmp, path, shapes, main, gesture, test], check=True)
    subprocess.run(['java', '-ea', '-cp', tmp, 'app.nebulagram.ui.GestureCheck'], check=True)
    subprocess.run(['java', '-ea', '-cp', tmp, 'Motion'], check=True)
