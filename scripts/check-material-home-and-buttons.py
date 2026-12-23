#!/usr/bin/env python3
"""Verify Material home header, elevated floating segments, and bot keyboard contrast."""

from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[1]
OVERLAY = ROOT / "platform/android/overlay/TMessagesProj/src/main/java/app/nebulagram/ui"


def main():
    expressive = (OVERLAY / "NebulaExpressive.java").read_text(encoding="utf-8")
    for name in ("public static int homeHeader(", "public static int elevatedSurface(", "public static int hairline("):
        assert name in expressive, f"Missing {name} in NebulaExpressive.java"
    assert "NebulaTheme.of(context).opaqueSurface()" in expressive
    assert "blendOpaque(surf, Color.WHITE, .10f)" in expressive or "blendOpaque(surface(context), Color.WHITE, .10f)" in expressive

    segments = (OVERLAY / "NebulaSegments.java").read_text(encoding="utf-8")
    assert "NebulaExpressive.elevatedSurface(view.getContext())" in segments
    assert "NebulaExpressive.hairline(view.getContext())" in segments
    assert "strokePaint.setStyle(Paint.Style.STROKE)" in segments
    assert "NebulaExpressive.surface(view.getContext())" not in segments

    patch = (ROOT / "patches/android/0522-material-home-header-segments-and-bot-keyboard.patch").read_text(encoding="utf-8")
    for needle in (
        "nebulaUpdateHomeEditButton()",
        "NebulaExpressive.homeHeader(getContext())",
        "nebulaStoryBackingColor()",
        "setNebulaBarSurface(boolean outline)",
        "bg.setNebulaBarSurface(true);",
        "underKeyboardBackgroundDrawable.setNebulaBarSurface(false);",
        "NebulaExpressive.elevatedSurface(getContext())",
    ):
        assert needle in patch, f"Missing {needle} in 0522 patch"

    if len(sys.argv) > 1:
        native = Path(sys.argv[1]) / "TMessagesProj/src/main/java/org/telegram/ui"
        dialogs = (native / "DialogsActivity.java").read_text(encoding="utf-8")
        assert "nebulaUpdateHomeEditButton();" in dialogs
        assert "NebulaExpressive.homeHeader(getContext())" in dialogs
        assert "nebulaHomeEditMaterial != app.nebulagram.ui.NebulaExpressive.enabled()" in dialogs

        action_bar = (native / "ActionBar/ActionBar.java").read_text(encoding="utf-8")
        assert "nebulaHomeLayout ? app.nebulagram.ui.NebulaExpressive.homeHeader(getContext())" in action_bar

        stories = (native / "Stories/DialogStoriesCell.java").read_text(encoding="utf-8")
        assert "nebulaStoryBackingColor()" in stories
        assert "app.nebulagram.ui.NebulaExpressive.homeHeader(getContext())" in stories

        drawable = (native / "Components/blur3/drawable/BlurredBackgroundDrawable.java").read_text(encoding="utf-8")
        assert "public void setNebulaBarSurface(boolean outline)" in drawable
        assert "nebulaBar ? app.nebulagram.ui.NebulaExpressive.bar(null)" in drawable
        assert "nebulaBar && nebulaBarOutline" in drawable

        main_tabs = (native / "MainTabsLayout.java").read_text(encoding="utf-8")
        assert "bg.setNebulaBarSurface(true);" in main_tabs

        composer = (native / "Components/chat/ChatInputViewsContainer.java").read_text(encoding="utf-8")
        assert "underKeyboardBackgroundDrawable.setNebulaBarSurface(false);" in composer

        bot_kb = (native / "bots/BotKeyboardView.java").read_text(encoding="utf-8")
        assert "color = app.nebulagram.ui.NebulaExpressive.elevatedSurface(getContext());" in bot_kb

    print("OK: Material home header, segments, dock outline, and bot keyboard contrast verified")


if __name__ == "__main__":
    main()
