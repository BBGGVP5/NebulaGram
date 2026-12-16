"""Verify the Settings QR/Search/More toolbar selects a stable button source."""
from pathlib import Path
import sys

repo = Path(__file__).resolve().parents[2]
patch = (repo / 'patches/android/0494-stable-settings-header-glass.patch').read_text(encoding='utf-8')
assert patch.count('diff --git ') == 1
assert 'org/telegram/ui/SettingsActivity.java' in patch
assert '+        simpleActionBar.setButtonsGlass(getBaseSimpleGlass().factoryColor);' in patch
assert not any(line.startswith('-') and not line.startswith('---') for line in patch.splitlines())

tree = Path(sys.argv[1]) / 'TMessagesProj/src/main/java/org/telegram'
def read(rel): return (tree / rel).read_text(encoding='utf-8')
tabs = read('ui/MainTabsActivity.java')
assert 'return new SettingsActivity(args);' in tabs
settings = read('ui/SettingsActivity.java')
for token in ('R.drawable.outline_header_qr_24', 'R.drawable.outline_header_search', 'R.drawable.ic_ab_other'):
    assert token in settings
glass = read('utils/glass/BaseFragmentSimpleGlass.java')
assert 'factoryColor = new BlurredBackgroundDrawableViewFactory(glassBackgroundSourceColor);' in glass
assert 'glassEngine.addColorSource(glassBackgroundSourceColor, themedColor);' in glass
assert 'simpleActionBar.setMenuGlass(menuFactory, menuGlassSource);' in glass
bar = read('ui/ActionBar/SimpleActionBar.java')
assert 'buttonsGlassFactory != null ? buttonsGlassFactory : glassFactory' in bar
assert 'buttonsGlassFactory = factory;' in bar
print('Settings tab routed to theme-only controls; separate live menu, QR/search/overflow retained.')
