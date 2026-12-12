#!/usr/bin/env python3
"""Offline invariants for the standalone, account-independent NebulaLink widget."""
from pathlib import Path
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
ANDROID = ROOT / "platform/android/overlay/TMessagesProj/src/main"
IOS = ROOT / "platform/ios/overlay"
A = "{http://schemas.android.com/apk/res/android}"


def read(path):
    return path.read_text(encoding="utf-8")


def check_android():
    source = ANDROID / "java/app/nebulagram/ui"
    provider = read(source / "NebulaLinkWidget.java")
    hook = read(ROOT / "patches/android/0429-nebulalink-widget.patch")
    assert hook.count("<receiver ") >= 1 and 'android:exported="false"' in hook
    assert "NebulaLinkWidget.ACTION.equals(action)" in hook
    assert "FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY" in hook and "!restore" in hook
    assert "NebulaLinkWidget.open(getLastFragment())" in hook
    assert 'new Intent(context, LaunchActivity.class)' in provider
    assert "PendingIntent.FLAG_IMMUTABLE" in provider
    assert "UserConfig.isValidAccount(host.getCurrentAccount())" in provider
    assert "tg://settings/nebula?section=-65" in provider
    assert "NebulaSettingsLinks.open(host, DESTINATION)" in provider
    assert "section == -65" in read(source / "NebulaSettingsSearch.java")
    assert all(x not in provider for x in ("putExtra(", "setData(", "getSharedPreferences(", "startService("))
    res = ANDROID / "res"
    info = ET.parse(res / "xml/ngw_link_info.xml").getroot()
    assert info.attrib[A + "updatePeriodMillis"] == "0"
    assert set(info.attrib[A + "resizeMode"].split("|")) == {"horizontal", "vertical"}
    for kind in ("small", "slim", "wide", "expanded"):
        assert "R.layout.ngw_link_" + kind in provider
        layout = ET.parse(res / ("layout/ngw_link_" + kind + ".xml"))
        targets = [n for n in layout.iter() if n.get(A + "id") == "@+id/ngw_link_target"]
        assert len(targets) == 1 and targets[0].get("style") == "@style/NgLinkTouch"
    style = ET.parse(res / "values/ngw_link_styles.xml")
    assert style.find(".//style[@name='NgLinkTouch']/item[@name='android:contentDescription']").text == "@string/ngw_link_open"
    def names(folder, file):
        return {x.get("name") for x in ET.parse(res / folder / ("ngw_link_" + file + ".xml")).getroot()}
    assert names("values", "palette") == names("values-night", "palette")
    assert names("values", "labels") == names("values-ru", "labels")


def check_ios():
    source = IOS / "Telegram/WidgetKitWidget"
    card = read(source / "NebulaLinkHomeWidget.swift")
    bundle = read(ROOT / "patches/ios/0146-nebulalink-widget.patch")
    assert "NebulaQuickActionsWidget()" in bundle and "+        NebulaLinkHomeWidget()" in bundle
    assert "struct NebulaQuickActionsWidget:" in read(source / "NebulaQuickActionsWidget.swift")
    assert "://settings/nebula/link" in card and "widgetURL(LinkWidgetCopy.url)" in card
    assert 'route == "nebula/link"' in read(IOS / "submodules/SettingsUI/Sources/NebulaQuickActions.swift")
    assert ".systemSmall, .systemMedium" in card
    assert ".widgetRenderingMode" in card and ".showsWidgetContainerBackground" in card
    assert ".accessibilityLabel(" in card and "policy: .never" in card
    assert all(x not in card for x in ("UserDefaults", "URLSession", "NebulaLinkService", "AppIntent"))


if __name__ == "__main__":
    check_android()
    check_ios()
    print("NebulaLink: standalone launcher, no account payload, platform links and layouts OK")
