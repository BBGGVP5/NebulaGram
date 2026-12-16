"""Verify the settings-only enable path and exercise its real Java geometry."""
from pathlib import Path
import subprocess
import tempfile

root=Path(__file__).resolve().parents[2]
ui=root/'platform/android/overlay/TMessagesProj/src/main/java/app/nebulagram/ui'
logic=(ui/'NebulaGlassSettings.java').read_text(encoding='utf-8')
scene=(ui/'NebulaGlassEnableWave.java').read_text(encoding='utf-8')
assert logic.count('wave.onToggle(')==1
assert logic.index('LiteMode.toggleFlag(flags, value)') < logic.index('wave.onToggle(')
assert 'switchTrackView(), !wasEnabled && value, available' in logic
assert 'SDK_INT >= 33' in logic
for g in ('NebulaShapeProgress.reducedMotion()', 'SharedConfig.animationsEnabled()',
          'NebulaAppearance.liquidAnimations()', 'page.isHardwareAccelerated()'):
    assert g in scene
assert 'canvas.clipRect(visible)' in scene and 'page.getLocalVisibleRect(visible)' in scene
assert 'switchView.removeOnAttachStateChangeListener(this)' in scene and 'page.getOverlay().remove(this)' in scene
for forbidden in ('getRootView(', 'getDecorView(', 'Bitmap', 'RenderNode', 'PixelCopy', 'setLayerType('):
    assert forbidden not in scene

java = r"""
package app.nebulagram.ui;
public final class WaveCheck {
    static void check(boolean c) { if (!c) throw new AssertionError(); }
    public static void main(String[] args) {
        int cases = 0;
        for (int m = 0; m < 16; ++m)
            check(NebulaGlassWaveGeometry.shouldPlay((m&1)!=0,(m&2)!=0,(m&4)!=0,(m&8)!=0) == (m==15));
        for (int w : new int[]{240,320,393,800,1024})
        for (int h : new int[]{260,440,756,1100})
        for (int vertical : new int[]{0,48,100,170})
        for (int horizontal : new int[]{0,15,40})
        for (boolean rtl : new boolean[]{false,true}) {
            float l = rtl ? horizontal : w-52-horizontal;
            float t = Math.max(0, Math.min(h-32,h/2+vertical-50));
            float old = -1;
            for (int i=0;i<=150;i++) {
                float time = i/150f, p = NebulaGlassWaveGeometry.expansion(time);
                float e = NebulaGlassWaveGeometry.edge(time);
                float o = NebulaGlassWaveGeometry.outside(time);
                check(p>=old && p<=1 && e>=0 && e<=1 && o>=0 && o<=1);
                old = p;
                float left = NebulaGlassWaveGeometry.interpolate(l,-56,p);
                float top = NebulaGlassWaveGeometry.interpolate(t,-56,p);
                float right = NebulaGlassWaveGeometry.interpolate(l+52,w+56,p);
                float bottom = NebulaGlassWaveGeometry.interpolate(t+32,h+56,p);
                check(left<=l && top<=t && right>=l+52 && bottom>=t+32);
                if (i==0) check(left==l && right==l+52 && top==t && bottom==t+32);
                if (i==150) check(left<=-44 && right>=w+44 && top<=-44 && bottom>=h+44 && e==0 && o==0);
                cases++;
            }
        }
        System.out.println(cases+" settings-contour frames and 16 trigger combinations verified");
    }
}
"""
with tempfile.TemporaryDirectory(prefix='ng-glass-wave-') as td:
    dest=Path(td)
    test=dest/'WaveCheck.java'
    test.write_text(java,encoding='utf-8')
    subprocess.run(['javac','-encoding','UTF-8','-d',str(dest),str(ui/'NebulaGlassWaveGeometry.java'),str(test)],check=True)
    subprocess.run(['java','-cp',str(dest),'app.nebulagram.ui.WaveCheck'],check=True)
