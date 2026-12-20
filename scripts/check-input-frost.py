"""Run the actual Android frost timing policy without a device or draft content."""
from pathlib import Path
import subprocess
import tempfile

root = Path(__file__).resolve().parents[1]
android = root / 'platform/android/overlay/TMessagesProj/src/main/java/app/nebulagram/ui'
source = (android / 'NebulaWinter.java').read_text(encoding='utf-8')
ios = (root / 'platform/ios/overlay/submodules/NebulaLinkUI/Sources/NebulaWinter.swift').read_text(encoding='utf-8')
assert 'min(length, 16)' in ios and '0.55 * n' in ios and 'growth.presentation()' in ios
assert 'field.addTextChangedListener(watcher)' in source
assert 'field.removeTextChangedListener(watcher)' in source
assert 'if (!moving(field))' in source and 'NebulaWinter.moving' in ios
growth = source[source.index('    static final class Growth {'):source.index('    public static void composer(')]
rim = source[source.index('        private void paintReplyRim('):source.index('        private void paintSurface(')]
test = """public class VerifyGrowth {
    static class Canvas {}
    static class View {}
    static class Rect {int height; Rect(int h){height=h;}}
    int paints, extent;
    void paintSurface(Canvas c, View p, Rect bounds, int alpha) {
        paints++;
        extent=bounds.height;
    }
""" + rim + """
    void checkJoined() {
        for (int h : new int[]{44, 58, 72, 92, 161, 225}) {
            for (float joined : new float[]{0f, .15f, .6f, 1f}) {
                paints=0;
                int preview=(int)(48*joined);
                if (joined>0) paintReplyRim(null, null, new Rect(h+preview), Math.round(joined*255), preview);
                paintCapsule(null, null, new Rect(h), 255, joined);
                if (paints!=1 || extent!=h+preview) throw new AssertionError("reply frost seam");
            }
        }
    }
""" + growth + """
    static void near(float v, float expected) {
        if (Math.abs(v - expected) > 0.00001f) throw new AssertionError(v + " vs " + expected);
    }
    public static void main(String[] args) {
        new VerifyGrowth().checkJoined();
        Growth g = new Growth();
        near(g.sample(0), 1f);
        float last = 1f;
        for (int i = 1; i <= 16; ++i) {
            float v = Growth.coverage(i);
            if (!(v < last && v >= 0)) throw new AssertionError("non-monotone");
            last = v;
        }
        near(Growth.coverage(16), 0);
        near(Growth.coverage(9999), 0);
        g.update(16, 0, true);
        near(g.sample(220), 0);
        g.update(0, 221, true);
        near(g.sample(221), 0);
        near(g.sample(901), 1);
        if (g.running(901)) throw new AssertionError("idle redraw");
        for (int i = 1; i <= 2000; i++) {
            long t = 901L + i * 18;
            float before = g.sample(t);
            g.update(i % 23, t, true);
            near(g.sample(t), before);
            if (before < 0 || before > 1) throw new AssertionError("overshoot");
        }
        g.update(8, 40000, false);
        near(g.sample(40000), Growth.coverage(8));
        g.update(0, 40001, false);
        near(g.sample(40001), 1);
        if (g.running(40001)) throw new AssertionError("motion disabled");
    }
}
"""
with tempfile.TemporaryDirectory() as d:
    p = Path(d) / 'VerifyGrowth.java'
    p.write_text(test, encoding='utf-8')
    subprocess.run(['java', str(p)], check=True)
print('Frost coverage, paste, clear, disabled motion, idle and 2000 reversals OK')
