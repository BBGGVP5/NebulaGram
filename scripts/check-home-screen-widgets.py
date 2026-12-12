#!/usr/bin/env python3
"""Offline source contract for the mobile home screen widgets (not a device test)."""
from pathlib import Path
from xml.etree import ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
ANDROID = ROOT / 'platform/android/overlay/TMessagesProj/src/main'
IOS = ROOT / 'platform/ios/overlay/Telegram/WidgetKitWidget'
A = '{http://schemas.android.com/apk/res/android}'


def read(path):
    return path.read_text(encoding='utf-8')


def layout(name):
    return ET.parse(ANDROID / 'res/layout' / (name + '.xml')).getroot()


def ids(name):
    return {node.get(A + 'id', '').split('/')[-1] for node in layout(name).iter()}


# A provider can choose any of the four row counts, even when the launcher
# only shows one or two of them in its picker. Keep upstream RemoteViews ids.
for kind, row in [('shortcut', 72), ('contacts', 86)]:
    for count in range(1, 5):
        node = layout(f'{kind}_widget_layout_{count}')
        assert node.get(A + 'layout_height') == f'{row * count + 4}dp'
        assert node.find('include').get('layout') == '@layout/ngw_list'
    assert len(layout(f'{kind}_widget_layout_preview').findall('.//include')) >= 2
assert {'list_view', 'empty_view'} <= ids('ngw_list')
assert {'widget_edititem', 'widget_edititem_text'} <= ids('widget_edititem')
assert 'widget_deleted_text' in ids('widget_deleted')
assert 'shortcut_widget_item' in ids('shortcut_widget_item')
for part in ['avatar', 'badge', 'text', 'message', 'time', 'divider']:
    assert 'shortcut_widget_item_' + part in ids('shortcut_widget_item')
for index in ['1', '2']:
    for suffix in ['', '_text', '_avatar', '_badge', '_badge_bg']:
        assert 'contacts_widget_item' + suffix + index in ids('contacts_widget_item_' + index)
for name in ['values', 'values-night', 'values-v31', 'values-night-v31']:
    colors = ET.parse(ANDROID / 'res' / name / 'nebula_home_widget_colors.xml')
    palette = {node.get('name'): node.text for node in colors.findall('color')}
    assert {'ngw_accent', 'ngw_badge', 'ngw_muted', 'ngw_ring', 'ngw_bottom'} <= palette.keys()
    if name.endswith('v31'):
        assert all(value.startswith('@android:color/system_') for value in palette.values())

swift = read(IOS / 'NebulaWidgetSurface.swift')
quick = read(IOS / 'NebulaQuickActionsWidget.swift')
ios_patch = read(ROOT / 'patches/ios/0145-home-screen-widgets.patch')
assert ios_patch.count('+        NebulaWidget') == 2
assert ios_patch.count('route: linkForPeer(accountId:id:)') == 2
assert 'route(item.accountId, item.peer.id)' in swift and 'route(peer.accountId, peer.peer.id)' in swift
assert 'min(2, source.data.selected.count)' in swift and 'min(8, source.data.selected.count)' in swift
assert 'mode != .fullColor' in swift and '|| !showsBackground' in swift
assert '.widgetAccentedRenderingMode(.desaturated)' in swift and '.privacySensitive()' in swift
assert 'kind: "NebulaQuickActions"' in quick and '.supportedFamilies([.systemMedium])' in quick
assert 'destination("settings")' in quick and 'destination("link")' in quick
assert '://settings/nebula/' in quick
print('Home widgets: Android layout/ID/palette and WidgetKit route/rendering contracts OK')
