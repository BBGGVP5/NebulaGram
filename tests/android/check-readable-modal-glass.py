"""Regression checks for the native confirmation-sheet glass material."""
from pathlib import Path
import re
import sys

repo = Path(__file__).resolve().parents[2]
ui = repo / 'platform/android/overlay/TMessagesProj/src/main/java/app/nebulagram/ui'
surface = (ui / 'NebulaSheetSurface.java').read_text(encoding='utf-8')
style = (ui / 'NebulaMenuStyle.java').read_text(encoding='utf-8')
drawable = (ui / 'NebulaSheetDrawable.java').read_text(encoding='utf-8')
assert 'create(host, anchor, provider, true)' in drawable
assert 'create(host, anchor, provider, false)' in surface
modal, normal = map(int, re.search(r'Math.max\(readableModal \? (\d+) : (\d+), NebulaGlass.blur\(\)\)', surface).groups())
dark, light, old_dark, old_light = map(float, re.search(
    r'readableModal \? \(dark \? (\.\d+)f : (\.\d+)f\) : \(dark \? (\.\d+)f : (\.\d+)f\)', style).groups())
assert modal >= 36 and modal > normal == 24
assert .84 <= dark < light < 1 and dark > old_dark and light > old_light
assert 'fallback.draw(canvas)' in drawable and 'anchor.getRootView()' in surface
assert 'host.getRootView() == root' in surface and 'root.isAttachedToWindow()' in surface
assert 'bounds.width() <= 2 * insetX || bounds.height() <= insetTop' in surface
assert 'Build.VERSION.SDK_INT < 31' in surface and '!canvas.isHardwareAccelerated()' in surface
assert '!GlassEngine.getCurrentGlassSettings().isBlurEnabled' in surface
assert 'NebulaGlass.custom() && NebulaGlass.blur() < 1f' in surface

def luminance(x):
    x /= 255
    return x / 12.92 if x <= .04045 else ((x + .055) / 1.055) ** 2.4

for base, text, opacity in ((32, 235, dark), (235, 32, light)):
    for bg in range(256):
        flat = opacity * base + (1 - opacity) * bg
        hi, lo = sorted((luminance(flat), luminance(text)), reverse=True)
        assert (hi + .05) / (lo + .05) >= 4.5
if len(sys.argv) > 1:
    tree = Path(sys.argv[1]) / 'TMessagesProj/src/main/java/org/telegram/ui'
    bottom = (tree / 'ActionBar/BottomSheet.java').read_text(encoding='utf-8')
    deletion = (tree / 'Components/DeleteMessagesBottomSheet.java').read_text(encoding='utf-8')
    assert 'new app.nebulagram.ui.NebulaSheetDrawable(' in bottom
    assert 'extends BottomSheetWithRecyclerListView' in deletion
    assert 'actionButton.setOnClickListener(e -> proceed())' in deletion
print('Modal blur routing and fallback guards; 512 synthetic light/dark contrast checks.')

