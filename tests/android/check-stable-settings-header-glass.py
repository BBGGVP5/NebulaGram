"""Settings toolbar sampling regression, across normal and downsampled paths."""
from pathlib import Path
import math
import re
import sys

repo = Path(__file__).resolve().parents[2]
patch = (repo / 'patches/android/0494-stable-settings-header-glass.patch').read_text(encoding='utf-8')
added = '\n'.join(line[1:] for line in patch.splitlines() if line.startswith('+') and not line.startswith('+++'))
assert 'buttonsGlass.setStableSettingsHeader(isSettings());' in added
assert 'return stableSettingsHeader && simpleSource != null;' in added
assert re.search(r'if\s*\(photo && \(!stable \|\| photoProgress > 0f\)\)', added)
assert re.search(r'if\s*\(!stable \|\| photoProgress > 0f\)', added)
assert added.count('Math.round(255 * photoProgress)') == 2
assert 'fillPaint.setColor(Theme.multAlpha(buttonColor, alpha));' in added
assert all(not line.startswith(('+', '-')) or 'setOnClickListener(' not in line for line in patch.splitlines())

# At rest a changing source must not enter the Settings toolbar. Explicit
# photo progress reintroduces the photo continuously, in both draw paths.
def photo_alpha(settings, header, progress):
    if not (settings and header):
        return 255
    return math.floor(255 * progress + .5)

checks = 0
for settings in (False, True):
    for header in (False, True):
        for theme in (24, 231):
            values = [photo_alpha(settings, header, i / 1024) for i in range(1025)]
            assert values[-1] == 255 and values == sorted(values)
            if settings and header:
                assert values[0] == 0
                assert len({theme + (bg - theme) * values[0] / 255 for bg in range(256)}) == 1
            else:
                assert values == [255] * 1025
            checks += len(values)
print(f'Settings-only sampler contract; {checks} synthetic progress checks.')

