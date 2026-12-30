#!/usr/bin/env python3
"""Verify calls redesign, streaks state machine, bar scaling, animation speed, cookie avatars and dual fonts."""
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile

ROOT = Path(__file__).resolve().parents[1]
OVERLAY = ROOT / "platform/android/overlay/TMessagesProj/src/main/java/app/nebulagram/ui"


def run_jvm_tests():
    with tempfile.TemporaryDirectory(prefix="nebula-calls-streaks-") as tmp:
        work = Path(tmp)
        stubs = {
            "android/content/Context.java": "package android.content; public class Context { public static final int MODE_PRIVATE = 0; public SharedPreferences getSharedPreferences(String n, int m) { return new SharedPreferences(); } }",
            "android/content/SharedPreferences.java": """package android.content;
public class SharedPreferences {
 public static Integer transition;
 public boolean contains(String k) { return k.equals("fragment_transition_style") && transition != null; }
 public static boolean liquid = true, material;
 public int getInt(String k, int d) {
  return k.equals("fragment_transition_style") && transition != null ? transition : d;
 }
 public boolean getBoolean(String k, boolean d) {
  return k.equals("liquid_animations") ? liquid : k.equals("expressive_design") ? material : d;
 }
 public String getString(String k, String d) { return d; }
 public Editor edit() { return new Editor(); }
 public static class Editor {
  public Editor putInt(String k, int v) { return this; }
  public Editor putBoolean(String k, boolean v) { return this; }
  public Editor putString(String k, String v) { return this; }
  public void apply() {}
 }
}""",
            "android/graphics/Color.java": "package android.graphics; public class Color { public static int argb(int a, int r, int g, int b) { return (a<<24)|(r<<16)|(g<<8)|b; } public static int red(int c) { return (c>>16)&255; } public static int green(int c) { return (c>>8)&255; } public static int blue(int c) { return c&255; } }",
            "org/telegram/messenger/ApplicationLoader.java": "package org.telegram.messenger; public class ApplicationLoader { public static android.content.Context applicationContext; }",
            "org/telegram/messenger/AndroidUtilities.java": "package org.telegram.messenger; public class AndroidUtilities { public static int dp(float v) { return Math.round(v); } }",
            "org/telegram/messenger/MessageObject.java": "package org.telegram.messenger; public class MessageObject { public org.telegram.tgnet.TLRPC.Message messageOwner; }",
            "org/telegram/messenger/MessagesController.java": "package org.telegram.messenger; public class MessagesController { public static MessagesController getInstance(int a) { return new MessagesController(); } public org.telegram.tlgen.TLGen_User getUser(long id) { return null; } }",
            "org/telegram/messenger/UserConfig.java": "package org.telegram.messenger; public class UserConfig { public static UserConfig getInstance(int a) { return new UserConfig(); } public long getClientUserId() { return 1L; } }",
 'org/telegram/tlgen/TLGen_User.java': 'package org.telegram.tlgen;import org.telegram.tgnet.*;import java.util.*;public class TLGen_User { public boolean bot; }',
            "org/telegram/tgnet/TLRPC.java": "package org.telegram.tgnet; public class TLRPC { public static class Message { public int date; }  }",
            "org/telegram/messenger/LocaleController.java": "package org.telegram.messenger; public class LocaleController { public static LocaleController getInstance() { return new LocaleController(); } public java.util.Locale getCurrentLocale() { return java.util.Locale.ENGLISH; } }",
            "org/telegram/ui/MainTabsLayout.java": "package org.telegram.ui; public class MainTabsLayout { public void bringChildToFront(Object v) {} public void setViewVisible(Object v, boolean b, boolean a) {} public void requestLayout() {} }",
            "org/telegram/ui/Components/glass/GlassTabView.java": "package org.telegram.ui.Components.glass; public class GlassTabView { public void nebulaApplyLabel() {} }",
            "android/view/View.java": "package android.view; public class View { public static final int VISIBLE=0, GONE=8; public Object getLayoutParams(){return null;} public void setLayoutParams(Object p){} public void setVisibility(int v){} }",
            "android/view/Gravity.java": "package android.view; public class Gravity { public static final int CENTER_HORIZONTAL=1, TOP=2, CENTER=3; }",
            "android/widget/FrameLayout.java": "package android.widget; public class FrameLayout { public static class LayoutParams { public int gravity, topMargin; } }",
            "android/text/TextUtils.java": "package android.text; public class TextUtils { public static String join(CharSequence d, Object[] a) { return String.join(d, java.util.Arrays.copyOf(a, a.length, String[].class)); } }",
        }
        sources = []
        for rel, body in stubs.items():
            p = work / rel
            p.parent.mkdir(parents=True, exist_ok=True)
            p.write_text(body, encoding="utf-8")
            sources.append(str(p))

        for name in ("NebulaText.java", "NebulaPeerId.java", "NebulaStreaks.java", "NebulaBottomBar.java", "NebulaTransitions.java", "NebulaHeaderHit.java"):
            sources.append(str(OVERLAY / name))

        check = work / "CallsStreaksCheck.java"
        check.write_text(r"""
import app.nebulagram.ui.*;
public class CallsStreaksCheck {
    static void ok(boolean cond, String msg) { if (!cond) throw new AssertionError(msg); }
    public static void main(String[] args) {
        ok(NebulaPeerId.parse("ID: 5 122 159 596") == 5122159596L, "64-bit profile ID");
        ok(NebulaPeerId.parse("id: 5 122 159 596") == 5122159596L, "copied ID spacing");
        ok(NebulaPeerId.parse("-1001234567890") == -1001234567890L, "negative ID");
        for (String invalid : new String[]{null, "", "+123", "id: x", "1.0", "0", "001", "4503599627370496", "99999999999999999"}) {
            ok(NebulaPeerId.parse(invalid) == 0, "ordinary query " + invalid);
        }
        // 1. NebulaStreaks pure state machine.
        NebulaStreaks.State s = NebulaStreaks.State.empty();
        ok(NebulaStreaks.milestoneTier(0) == 0 && NebulaStreaks.milestoneTier(9) == 0, "tier 0");
        ok(NebulaStreaks.milestoneTier(10) == 1 && NebulaStreaks.milestoneTier(19) == 1, "tier 1");
        ok(NebulaStreaks.milestoneTier(20) == 2 && NebulaStreaks.milestoneTier(49) == 2, "tier 2");
        ok(NebulaStreaks.milestoneTier(50) == 3 && NebulaStreaks.milestoneTier(99) == 3, "tier 3");
        ok(NebulaStreaks.milestoneTier(100) == 4 && NebulaStreaks.milestoneTier(250) == 4, "tier 4");

        long base = 20000L; // Monday = 0
        s = NebulaStreaks.applyMessage(s, base, 0);
        ok(s.currentDays == 1 && s.bestDays == 1 && s.firstDay == base && s.weekCounts[0] == 1, "first msg");
        s = NebulaStreaks.applyMessage(s, base, 0);
        ok(s.currentDays == 1 && s.weekCounts[0] == 2, "same day increments count not streak");
        for (int i = 1; i <= 11; i++) {
            s = NebulaStreaks.applyMessage(s, base + i, i % 7);
        }
        ok(s.currentDays == 12 && s.bestDays == 12 && s.firstDay == base, "12 consecutive days");
        ok(s.weekStartDay == base + 7 && s.weekCounts[0] == 1 && s.weekCounts[4] == 1, "week rolled over");

        // Gap > 1 day preserves previousDays for grace restore.
        long gapDay = base + 14;
        s = NebulaStreaks.applyMessage(s, gapDay, 0);
        ok(s.currentDays == 1 && s.previousDays == 12 && s.bestDays == 12, "gap preserves previousDays");
        ok(NebulaStreaks.canRestore(s, gapDay), "restore allowed within window");
        ok(NebulaStreaks.canRestore(s, gapDay + 3), "restore allowed at edge");
        ok(!NebulaStreaks.canRestore(s, gapDay + 4), "restore expired after 3 days");

        NebulaStreaks.State restored = NebulaStreaks.applyRestore(s, gapDay + 1);
        ok(restored.currentDays == 13 && restored.bestDays == 13 && restored.previousDays == 0, "restore math");
        ok(NebulaStreaks.liveDays(restored, gapDay + 2) == 13 && NebulaStreaks.liveDays(restored, gapDay + 3) == 0, "liveDays cutoff");

        // Encode/decode round-trip.
        String enc = NebulaStreaks.encode(restored);
        NebulaStreaks.State dec = NebulaStreaks.decode(enc);
        ok(dec.currentDays == 13 && dec.bestDays == 13 && dec.firstDay == base && dec.weekCounts[0] == 1, "codec roundtrip");

        // Break retains record and start date.
        NebulaStreaks.State broken = NebulaStreaks.applyBreak(restored);
        ok(broken.currentDays == 0 && broken.previousDays == 0 && broken.bestDays == 13 && broken.firstDay == base, "break retains best/first");

        // 2. NebulaBottomBar scale bounds.
        ok(NebulaBottomBar.clampBarScale(10) == 80 && NebulaBottomBar.clampBarScale(200) == 135, "bar clamp");
        ok(NebulaBottomBar.barHeightDp(100) == 56 && NebulaBottomBar.barHeightDp(135) == 76 && NebulaBottomBar.barHeightDp(80) == 45, "bar height scale");
        ok(NebulaBottomBar.barMaxWidthDp(100) == 328 && NebulaBottomBar.barMaxWidthDp(135) == 443, "bar width scale");

        int[] circle = {20, 20, 20, 20};
        for (int y = -2; y < 42; y++) for (int x = -2; x < 42; x++) {
            double dx = x + .5 - 20, dy = y + .5 - 20;
            ok(NebulaHeaderHit.contains(x + .5f, y + .5f, 40, 40, circle)
                == (dx * dx + dy * dy <= 400), "only visible avatar accepts down");
        }
        ok(!NebulaHeaderHit.contains(2, 1, 200, 46, null), "transparent title corner");
        ok(NebulaHeaderHit.contains(90, 1, 200, 46, null), "visible title");
        ok(NebulaHeaderHit.contains(0, 0, 40, 40, new int[]{0, 20, 20, 20}), "square corner");
        org.telegram.messenger.ApplicationLoader.applicationContext = new android.content.Context();
        ok(NebulaTransitions.style() == NebulaTransitions.SPRING, "liquid navigation");
        android.content.SharedPreferences.material = true;
        ok(NebulaTransitions.style() == NebulaTransitions.STANDARD, "Material navigation");
        android.content.SharedPreferences.material = false;
        android.content.SharedPreferences.liquid = false;
        ok(NebulaTransitions.style() == NebulaTransitions.STANDARD, "disabled motion");
        android.content.SharedPreferences.liquid = true;
        for (int style = 0; style <= 2; style++) {
            android.content.SharedPreferences.transition = style;
            ok(NebulaTransitions.style() == style, "explicit selection wins");
        }
        float prev = 0, closed = 0;
        for (int i = 0; i <= 1000; i++) {
            float t = i / 1000f;
            float v = NebulaTransitions.settle(t), d = NebulaTransitions.dismiss(t);
            ok(v >= prev && v <= 1 && d >= closed && d <= 1, "smooth travel");
            ok(Math.abs(NebulaTransitions.parallax(1000, i) + .28f * (1000-i)) < .001f, "interactive return");
            prev = v; closed = d;
        }
        ok(prev == 1 && closed == 1 && NebulaTransitions.settle(0) == 0, "exact endpoints");
        // 3. NebulaTransitions speed bounds.
        ok(NebulaTransitions.clampSpeed(1) == 50 && NebulaTransitions.clampSpeed(500) == 200, "speed clamp");
        ok(NebulaTransitions.scaleDuration(220, 100) == 220, "speed 1x");
        ok(NebulaTransitions.scaleDuration(220, 200) == 110, "speed 2x");
        ok(NebulaTransitions.scaleDuration(220, 50) == 440, "speed 0.5x");
        ok(NebulaTransitions.scaleDuration(50, 200) == 40, "speed floor 40ms");

        System.out.println("PASS: NebulaStreaks, NebulaBottomBar scale and NebulaTransitions speed checks passed");
    }
}
""", encoding="utf-8")
        sources.append(str(check))
        classes = work / "classes"
        classes.mkdir()
        subprocess.run([shutil.which("javac"), "--release", "8", "-encoding", "UTF-8", "-d", str(classes), *sources], check=True)
        subprocess.run([shutil.which("java"), "-cp", str(classes), "CallsStreaksCheck"], check=True)


def check_tree(tree: Path):
    java = tree / "TMessagesProj/src/main/java/org/telegram"
    # Patch 0525: attach Material + Liquid Glass
    assert "NebulaAttachStyle" in (java / "ui/Components/AttachSheetChrome.java").read_text(encoding="utf-8")
    assert "NebulaAttachStyle.railBackground" in (java / "ui/Components/ChatAttachAlert.java").read_text(encoding="utf-8")
    assert "nebulaAttachTab" in (java / "ui/Components/glass/GlassTabView.java").read_text(encoding="utf-8")
    # Patch 0526: calls redesign + Liquid Glass
    voip = java / "ui/VoIPFragment.java"
    if voip.exists():
        assert "NebulaCallSliderView" in voip.read_text(encoding="utf-8")
        assert "setNebulaVideoMode" in voip.read_text(encoding="utf-8")
        assert "drawDockBackground" in (java / "ui/Components/voip/VoIPButtonsLayout.java").read_text(encoding="utf-8")
        assert "drawMorphButton" in (java / "ui/Components/voip/VoIpSwitchLayout.java").read_text(encoding="utf-8")
        assert "setNebulaDanger" in (java / "ui/Components/voip/VoIPToggleButton.java").read_text(encoding="utf-8")
        assert "clipMaterialAvatar" in (java / "ui/Components/voip/ImageWithWavesView.java").read_text(encoding="utf-8")
        assert "AndroidUtilities.dp(18)" in (java / "ui/Components/voip/VoIPFloatingLayout.java").read_text(encoding="utf-8")
    # Patch 0527: streaks
    assert "NebulaStreaks.onMessages" in (java / "ui/ChatActivity.java").read_text(encoding="utf-8")
    assert "NebulaStreakSheet.show" in (java / "ui/ProfileActivity.java").read_text(encoding="utf-8")
    profile = (java / "ui/ProfileActivity.java").read_text(encoding="utf-8")
    assert "Tap to view stats and restore" not in profile
    search = (java / "ui/Adapters/DialogsSearchAdapter.java").read_text(encoding="utf-8")
    assert search.index("addPeerById(app.nebulagram.ui.NebulaPeerId.parse(q)") < search.index("updateSearchResults(resultArray,")
    # Patch 0528: bar scale, cookie avatars, dual fonts
    assert "nebulaApplyBarScale" in (java / "ui/MainTabsActivity.java").read_text(encoding="utf-8")
    assert "barScale()" in (java / "ui/MainTabsLayout.java").read_text(encoding="utf-8")
    assert "barHeightWithMarginsDp()" in (java / "ui/DialogsActivity.java").read_text(encoding="utf-8")
    assert "cookieAvatars()" in (java / "messenger/ImageReceiver.java").read_text(encoding="utf-8")
    assert "substituteMessage(" in (java / "ui/ActionBar/Theme.java").read_text(encoding="utf-8")
    print("PASS: Static patch contracts 0525-0528 verified")


def main():
    run_jvm_tests()
    if len(sys.argv) > 1:
        check_tree(Path(sys.argv[1]))


if __name__ == "__main__":
    main()
