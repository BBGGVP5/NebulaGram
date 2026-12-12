#!/usr/bin/env python3
"""Verify the manual-lock shortcut and the Snowfall artwork on patched native trees.

Run after patches, e.g. python scripts/check-lock-shortcut.py /path/to/telegram-android
Native launcher / device authentication are separate integration tests.
"""
from pathlib import Path
import struct
import sys
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
ANDROID = Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT / "vendor/telegram-android"
A = "{http://schemas.android.com/apk/res/android}"
BASE = ANDROID / "TMessagesProj"
MAIN = BASE / "src/main"
RES = ROOT / "platform/android/overlay/TMessagesProj/src/main/res"
IOS = ROOT / "platform/ios/overlay/Telegram/Telegram-iOS"
read = lambda file: file.read_text(encoding="utf-8")
shortcut_xml = ET.parse(MAIN / "res/xml/shortcuts.xml").getroot()
shortcuts = [s for s in shortcut_xml.findall("shortcut") if s.get(A + "shortcutId") == "nebula_lock"]
assert len(shortcuts) == 1
entry = shortcuts[0]
assert entry.get(A + "enabled") == "true"
assert len(entry) == 1 and len(entry[0]) == 0
assert entry[0].attrib == {
    A + "action": "app.nebulagram.action.LOCK_APPLICATION",
    A + "targetClass": "org.telegram.ui.LaunchActivity",
    A + "targetPackage": "app.nebulagram.messenger",
}
build = read(ANDROID / 'TMessagesProj_AppStandalone/build.gradle')
assert 'task.targetId.set(variant.applicationId)' in build and 'addGeneratedSourceDirectory(lockTask,' in build
for locale in ["values", "values-ru"]:
    labels = ET.parse(RES / locale / "nebula_launcher.xml").getroot()
    for key in ["NebulaLauncherSnowfall", "NebulaLockApp", "NebulaLockAppLong"]:
        assert labels.find(f"string[@name='{key}']").text
for file in [MAIN / "AndroidManifest.xml", BASE / "config/release/AndroidManifest_standalone.xml"]:
    app = ET.parse(file).getroot().find("application")
    icons = [row for row in app.findall('activity-alias') if row.get(A + "icon", "").startswith("@mipmap/nebula_launcher_")]
    assert len(icons) >= 17
    for alias in icons:
        assert any(tag.get(A + "resource") == "@xml/shortcuts" for tag in alias.findall("meta-data"))
    winter = [row for row in icons if row.get(A + "name") == "org.telegram.messenger.NebulaSnowfallIcon"]
    assert len(winter) == 1 and winter[0].get(A + "enabled") == "false"
launch = read(MAIN / "java/org/telegram/ui/LaunchActivity.java")
body = launch.split("private boolean handleNebulaLockShortcut(", 1)[1].split('    @SuppressLint("Range")', 1)[0]
assert "FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY" in body and "!fromPassword" in body and "!restore" in body
assert body.index("!SharedConfig.passcodeHash.isEmpty()") < body.index("SharedConfig.appLocked = true;") < body.index("SharedConfig.saveConfig();") < body.index("showPasscodeActivity(false, false")
assert "PasscodeActivity.determineOpenFragment()" in body
assert "currentAccount != account" in body and "UserConfig.selectedAccount != account" in body
assert launch.index("return handleNebulaLockShortcut(intent,") < launch.index("GiftInfoBottomSheet.handleIntent(intent,")
for unsafe in ["SharedConfig.appLocked = false", "SharedConfig.checkPasscode", "getStringExtra(", "getIntExtra(", "switchToAccount(", "passcodeSaveIntent = request", "getDataString(", "Intent.ACTION_VIEW"]:
    assert unsafe not in body, unsafe
ap = read(ROOT / "patches/ios/0168-nebula-lock-snowfall.patch")
for expected in ["applicationShortcutItems(strings:", "case nebulaLock", "lock.lock()", "challenge.data.isLockable", "passcodeOptionsAccessController(", "passcodeOptionsController(", "contextValue === context", "lock.isPasscodeLocked"]:
    assert expected in ap, expected
assert not any("unlock(" in l or "peer.displayTitle" in l for l in ap.splitlines() if l.startswith("+"))
for suffix, side in [("@2x", 120), ("@3x", 180), ("Ipad", 76), ("Ipad@2x", 152), ("LargeIpad@2x", 167)]:
    head = (IOS / "NebulaSnowfallIcon.alticon" / f"NebulaSnowfallIcon{suffix}.png").read_bytes()[:26]
    assert head[:8] == b"\x89PNG\r\n\x1a\n" and struct.unpack(">II", head[16:24]) == (side, side) and head[25] == 2
print("PASS: lock-only route, configured/unconfigured guards, package-scoped launcher, RU/EN, disabled alternative and five opaque iOS sizes")
