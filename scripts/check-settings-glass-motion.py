"""Keep native settings feedback separate from interactive chat glass."""
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[1]
UI = ROOT / 'platform/android/overlay/TMessagesProj/src/main/java/app/nebulagram/ui'
for name in ('Row', 'Card', 'Button', 'Switch', 'SettingsStyle', 'SettingsLayout'):
    code = (UI / f'Nebula{name}.java').read_text(encoding='utf-8')
    for effect in ('NebulaLens', 'NebulaPressGlass', 'NebulaSectionGlass', 'NebulaIconMotion', 'NebulaSettingsBackdrop'):
        assert effect not in code, (name, effect)
row = (UI / 'NebulaRow.java').read_text(encoding='utf-8')
assert 'setForeground(org.telegram.ui.ActionBar.Theme.getSelectorDrawable(false))' in row
assert 'feedbackShape(theme.primary())' in row and 'selectionSurface = feedbackShape(' in row
assert all(x not in row for x in ('setPressed(', 'dispatchTouchEvent(', 'onInterceptTouchEvent('))
assert 'setBackground(new RippleDrawable(' in (UI / 'NebulaButton.java').read_text(encoding='utf-8')
if len(sys.argv) > 1:
    tree = Path(sys.argv[1]) / 'TMessagesProj/src/main/java/org/telegram/ui'
    settings = (tree / 'SettingsActivity.java').read_text(encoding='utf-8')
    recycler = (tree / 'Components/RecyclerListView.java').read_text(encoding='utf-8')
    assert 'NebulaIconMotion' not in settings and 'listView.useNebulaSettingsMaterial()' in settings
    assert 'installSettingsBackdrop' not in recycler
    guards = [line for line in recycler.splitlines() if 'NebulaSectionGlass.enabled()' in line]
    assert len(guards) == 2 and all('!nebulaSettingsRows' in line for line in guards)
    # Simple glass enables a page-coloured corner bitmap. A sheet has no flat page behind it.
    sheet = (tree / 'Components/BottomSheetWithRecyclerListView.java').read_text(encoding='utf-8')
    sections = sheet.split('void configureNebulaRecipientSections() {', 1)[1].split('\n    }', 1)[0]
    assert 'setLegacySections(true)' in sections and 'setSectionsBackgroundDrawer(' in sections
    assert 'RecyclerListView.drawBackgroundRect(canvas, rect, top, bottom, alpha, resourcesProvider)' in sections
    for name in ('Gifts/GiftRecipientSheet.java', 'UsernameAssign.java'):
        body = (tree / name).read_text(encoding='utf-8')
        assert body.index('recyclerListView.setSections();') < body.index('glass.setViews((FrameLayout) containerView, recyclerListView,') < body.index('configureNebulaRecipientSections();'), name
    print('Gift and username recipient sheets use clipped theme cards after glass header setup')
print('Telegram row selectors, button masks and opaque settings groups passed')

# Release and re-press mid-animation must not reset the light to full brightness.
import subprocess
import tempfile

with tempfile.TemporaryDirectory() as work:
    test = Path(work) / 'GlassPulseCheck.java'
    test.write_text('''package app.nebulagram.ui;
public class GlassPulseCheck {
    public static void main(String[] args) {
        NebulaGlassPulse pulse = new NebulaGlassPulse();
        for (long time = 0; time < 8000; time++) {
            float before = pulse.value(time);
            if (time % 53 == 0 || time % 71 == 0) pulse.setPressed(!pulse.pressed(), time);
            float after = pulse.value(time);
            if (before != after || after < 0 || after > 1 || Float.isNaN(after)) throw new AssertionError();
        }
        pulse.setPressed(false, 8000);
        if (pulse.value(8310) != 0 || pulse.visible()) throw new AssertionError();
        pulse.setPressed(true, 8400);
        if (pulse.value(8575) != 1 || pulse.moving()) throw new AssertionError();
    }
}''', encoding='utf-8')
    subprocess.run(['javac', '-encoding', 'UTF-8', '-d', work, str(UI / 'NebulaGlassPulse.java'), str(test)], check=True)
    subprocess.run(['java', '-cp', work, 'app.nebulagram.ui.GlassPulseCheck'], check=True)
