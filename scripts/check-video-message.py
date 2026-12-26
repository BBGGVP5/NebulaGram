#!/usr/bin/env python3
"""Verify NebulaVideoMessageMath, round-video send wiring, and profile full-page tint."""

from pathlib import Path
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[1]
OVERLAY = ROOT / "platform/android/overlay/TMessagesProj/src/main"
MATH_JAVA = OVERLAY / "java/app/nebulagram/ui/NebulaVideoMessageMath.java"
EDITOR_JAVA = OVERLAY / "java/app/nebulagram/ui/NebulaVideoMessageEditor.java"
PROFILE_JAVA = OVERLAY / "java/app/nebulagram/ui/NebulaProfileStyle.java"
GLASS_JAVA = OVERLAY / "java/app/nebulagram/ui/NebulaSectionGlass.java"
PATCH_0520 = ROOT / "patches/android/0520-profile-fullpage-shared-media-background.patch"
PATCH_0521 = ROOT / "patches/android/0521-send-videos-as-video-messages.patch"
PATCH_0523 = ROOT / "patches/android/0523-video-message-entry-points.patch"
ICON_XML = OVERLAY / "res/drawable/nebula_msg_video_message.xml"
STRINGS_EN = OVERLAY / "res/values/strings_nebula_controls.xml"
STRINGS_RU = OVERLAY / "res/values-ru/strings_nebula_controls.xml"


def check_math_runtime():
    harness = r"""
import app.nebulagram.ui.NebulaVideoMessageMath;

public class CheckVideoMessageMath {
    private static void expect(boolean ok, String msg) {
        if (!ok) throw new AssertionError(msg);
    }

    private static void expectClose(float a, float b, float eps, String msg) {
        if (Math.abs(a - b) > eps) throw new AssertionError(msg + " got=" + a + " expected=" + b);
    }

    public static void main(String[] args) {
        expect(NebulaVideoMessageMath.align16(0) == 384, "default size");
        expect(NebulaVideoMessageMath.align16(100) == 240, "min clamp");
        expect(NebulaVideoMessageMath.align16(380) % 16 == 0, "align16");
        expect(NebulaVideoMessageMath.align16(900) == 640, "max clamp");

        expect(NebulaVideoMessageMath.normalizeRotation(-90) == 270, "-90");
        expect(NebulaVideoMessageMath.normalizeRotation(450) == 90, "450");
        expect(NebulaVideoMessageMath.normalizeRotation(0) == 0, "0");

        int[] d0 = NebulaVideoMessageMath.displayedDimensions(1920, 1080, 0);
        expect(d0[0] == 1920 && d0[1] == 1080, "0deg");
        int[] d90 = NebulaVideoMessageMath.displayedDimensions(1920, 1080, 90);
        expect(d90[0] == 1080 && d90[1] == 1920, "90deg");
        int[] d270 = NebulaVideoMessageMath.displayedDimensions(1080, 1920, 270);
        expect(d270[0] == 1920 && d270[1] == 1080, "270deg");

        long[] t1 = NebulaVideoMessageMath.clampTrimMs(120_000L, 10_000L, 110_000L);
        expect(t1[0] == 10_000L && t1[1] == 70_000L, "clamp 60s window");
        long[] t2 = NebulaVideoMessageMath.clampTrimMs(90_000L, 80_000L, 90_000L);
        expect(t2[0] == 80_000L && t2[1] == 90_000L, "keep tail window");
        long[] t3 = NebulaVideoMessageMath.clampTrimMs(20_000L, 5_000L, 5_100L);
        expect(t3[1] - t3[0] == 500L, "min 500ms");
        long[] t4 = NebulaVideoMessageMath.clampTrimMs(400L, 0L, 400L);
        expect(t4[0] == 0L && t4[1] == 400L, "short clip");

        // Landscape 16:9 at zoom 1.0
        float[] land = NebulaVideoMessageMath.computeCropParams(1920, 1080, 300f, 1f, 5000f, 5000f);
        expectClose(land[0], 1080f / 1920f, 1e-4f, "landscape cropPw");
        expectClose(land[1], 1f, 1e-4f, "landscape cropPh");
        expectClose(land[2], 1f, 1e-4f, "landscape cropScale");
        float[] maxLand = NebulaVideoMessageMath.maxPan(1920, 1080, 300f, 1f);
        expect(maxLand[0] > 0f && maxLand[1] == 0f, "landscape maxPan");
        expect(Math.abs(land[3]) > 0f && Math.abs(land[3]) < 0.5f, "landscape clamped panX");
        expectClose(land[4], 0f, 1e-6f, "landscape zero panY");

        // Portrait 9:16 at zoom 2.5
        float[] port = NebulaVideoMessageMath.computeCropParams(1080, 1920, 300f, 2.5f, 0f, -9999f);
        expectClose(port[0], 1f, 1e-4f, "portrait cropPw");
        expectClose(port[1], 1080f / 1920f, 1e-4f, "portrait cropPh");
        expectClose(port[2], 2.5f, 1e-4f, "portrait cropScale");
        expect(Float.isFinite(port[3]) && Float.isFinite(port[4]) && port[4] < 0f, "portrait clamped panY");

        // Square 1:1
        float[] sq = NebulaVideoMessageMath.computeCropParams(1080, 1080, 300f, 1f, 100f, -100f);
        expectClose(sq[0], 1f, 1e-4f, "square pw");
        expectClose(sq[1], 1f, 1e-4f, "square ph");
        expectClose(sq[3], 0f, 1e-6f, "square px");
        expectClose(sq[4], 0f, 1e-6f, "square py");

        expect(NebulaVideoMessageMath.formatDuration(21_000L).equals("0:21"), "0:21");
        expect(NebulaVideoMessageMath.formatDuration(60_000L).equals("1:00"), "1:00");
        System.out.println("OK: NebulaVideoMessageMath runtime checks passed");
    }
}
"""
    with tempfile.TemporaryDirectory(prefix="nebula-video-msg-") as tmp:
        tmp_dir = Path(tmp)
        harness_path = tmp_dir / "CheckVideoMessageMath.java"
        harness_path.write_text(harness, encoding="utf-8")
        subprocess.run(["javac", "-d", str(tmp_dir), str(MATH_JAVA), str(harness_path)], check=True)
        subprocess.run(["java", "-cp", str(tmp_dir), "CheckVideoMessageMath"], check=True)


def check_wiring():
    profile = PROFILE_JAVA.read_text(encoding="utf-8")
    assert "new PageBackground(page, NebulaProfileArt.iosProfile() ? page : base, list)" in profile
    assert "bannerPage" in profile and profile.count("NebulaProfileArt.iosProfile() ? page : base") >= 2
    assert "depth > 8" in profile and "invalidateItemDecorations()" in profile

    glass = GLASS_JAVA.read_text(encoding="utf-8")
    assert "NebulaProfileStyle.pageColor(owner) != 0" in glass
    assert "this(owner, false);" in glass
    assert "specular" not in glass
    assert "highlights.draw(canvas, path, bounds, dark, alpha, (progress - 1f) * .28f," in glass
    assert "installSections(list, provider, true)" not in profile

    p520 = PATCH_0520.read_text(encoding="utf-8")
    assert "nebulaProfileSections" in p520
    assert "setSectionsDrawBackground(false);" in p520
    assert "setLegacySections(true);" in p520
    assert "page.setDrawPageBackground(false);" in p520
    assert "NebulaProfileStyle.pageColor(this) == 0" in p520

    p521 = PATCH_0521.read_text(encoding="utf-8")
    assert "EDIT_MODE_ROUND_VIDEO" in p521
    assert "NebulaSendAsVideoMessage" in p521
    assert "attributeVideo.round_message = isRound;" in p521
    assert "if (info.isVideo && videoEditedInfo.muted && !isRound)" in p521
    assert "if (videoEditedInfo != null && videoEditedInfo.muted && !isRound)" in p521
    assert "if (videoEditedInfo.muted && !isRound)" in p521
    assert "if (!muted && !isRound && groupMediaFinal)" in p521
    assert "sendMessageParams.cover = isRound ? null : coverFinal;" in p521

    p523 = PATCH_0523.read_text(encoding="utf-8")
    assert "roundVideoItem" in p523
    assert "setPendingRoundVideoMode" in p523
    assert "resolveCurrentVideoPath" in p523
    assert "resolveCurrentVideoDurationMs" in p523
    assert "canShowSendAsVideoMessage" in p523
    added_0523 = "\n".join(line for line in p523.splitlines() if line.startswith("+") and not line.startswith("+++"))
    assert "videoConvertSupported" not in added_0523
    assert "canSendSingleSelectedAsVideoMessage" in p523
    assert "openSelectedVideoAsRoundMessage" in p523
    assert "send_as_video_message" in p523
    assert "NebulaSendAsVideoMessage" in p523

    editor = EDITOR_JAVA.read_text(encoding="utf-8")
    assert "info.roundVideo = true;" in editor
    assert "info.bitrate = roundBitrate;" in editor
    assert "cropState.transformRotation = totalRotation;" in editor
    assert "cropState.mirrored = isMirrored;" in editor
    assert "NebulaVideoMessageMath.computeCropParams" in editor
    assert "setLeftRightProgress" in editor
    assert "userAdjustedTrim" in editor

    assert ICON_XML.is_file()
    for strings in (STRINGS_EN, STRINGS_RU):
        txt = strings.read_text(encoding="utf-8")
        for key in (
            "NebulaSendAsVideoMessage",
            "NebulaVideoMessageTitle",
            "NebulaVideoMessageRotate",
            "NebulaVideoMessageMirror",
            "NebulaVideoMessageMute",
            "NebulaVideoMessageUnmute",
            "NebulaVideoMessageMaxDuration",
        ):
            assert f'name="{key}"' in txt, f"Missing {key} in {strings}"

    print("OK: Android profile full-page background and video-message wiring verified")


if __name__ == "__main__":
    check_math_runtime()
    check_wiring()
