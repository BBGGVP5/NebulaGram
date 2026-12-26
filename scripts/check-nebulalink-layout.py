#!/usr/bin/env python3
"""Structural UI/lifecycle guards; not UIKit type checking or screenshot QA."""
from pathlib import Path
import re

ROOT = Path(__file__).resolve().parents[1]
android = ROOT / 'platform/android/overlay/TMessagesProj/src/main/java/app/nebulagram/ui'
ios = ROOT / 'platform/ios/overlay/submodules'
card = (android / 'NebulaConnectionCard.java').read_text(encoding='utf-8')
assert 'setGravity(Gravity.CENTER_HORIZONTAL)' in card and 'statusPill' not in card
assert 'addView(action, fullWidth(' in card and 'updatePulse(connecting)' in card
assert 'R.drawable.nebula_link_checked' in card and 'NebulaLinkRow.serverLabel(server)' in card
assert 'if (connected || connecting)' in card and 'request("tunnel.stop")' in card
assert 'request("tunnel.start")' in card and 'host.presentFragment(new NebulaServersFragment())' in card
assert 'settings.data.optBoolean("auto_select")' in card
assert 'action.setEnabled(!busy)' in card and 'action.setEnabled(false)' in card
assert 'render(lastStatus)' in card and 'detail.setText(result.error)' not in card
assert 'NebulaLink.removeStatusListener(statusListener)' in card
assert 'latency_ms' not in card and 'detail.setSingleLine(true)' in card
controller = (ios / 'NebulaLinkUI/Sources/NebulaLinkController.swift').read_text(encoding='utf-8')
assert 'if isHome { return menuTitles.count }' in controller
assert 'case .servers: return section == 1 || section == 2' in controller
assert 'case .subscriptions: return section == 0' in controller
assert 'case .settings: return section == 3' in controller
assert 'guard !busy, shows(3), tableView.numberOfSections > 3' in controller
assert 'service.activeServerName ?? chosen' in controller
status = controller.split('@objc private func statusUpdated()', 1)[1].split('@objc private func close()', 1)[0]
assert 'reloadPresentation()' not in status and 'tableView.reloadData()' not in status
if 'private var probeRequestId:' in controller:
    # Source management and server actions stay native and keep one connect button.
    assert 'case 0: return 4' in controller
    assert 'case (0, 3):' in controller and 'NebulaLink.Paste' in controller
    assert 'case 1: return 4' in controller
    assert 'case (0, 2):' in controller and 'NebulaSubscriptionsController(russian: ru)' in controller
    assert 'case (1, 1): chooseSort()' in controller
    assert 'case (1, 2): refreshSubscriptions()' in controller
    assert 'case (1, 3): probeActiveConnection()' in controller
    assert 'var changed = [IndexPath(row: 0, section: 1)]' in controller
    assert 'changed.append(IndexPath(row: index, section: 2))' in controller
    assert 'guard !ids.isEmpty else { return }' in controller
else:
    assert 'case 1: return 2' in controller
    assert 'case (1, 0):\n            // Explicit user action' in controller
    assert 'request("probe.url", ["url": "https://telegram.org"])' in controller
    assert 'case (1, 1): request("subscription.refreshAll")' in controller
assert 'overview.onAction = { [weak self]' in controller
assert 'guard let self = self, !self.busy else { return }' in controller
assert 'self.request("tunnel.start", ["id": self.selected])' in controller
assert 'systemLayoutSizeFitting' in controller
overview = (ios / 'NebulaLinkUI/Sources/NebulaLinkOverviewView.swift').read_text(encoding='utf-8')
assert 'action.isEnabled = !busy && (connected || connecting || hasSelection)' in overview
assert 'label.numberOfLines = 0' in overview
assert 'adjustsFontForContentSizeCategory = true' in overview
assert 'CADisplayLink' not in overview and 'UIVisualEffectView' not in overview
settings = (ios / 'SettingsUI/Sources/NebulaSettingsController.swift').read_text(encoding='utf-8')
order = settings.split('private var order: Int', 1)[1].split('var stableId:', 1)[0]
ids = settings.split('var stableId: Int32', 1)[1].split('static func <', 1)[0]
order_values = re.findall(r'case \.(\w+): return (-?\d+)', order)
id_values = re.findall(r'case \.(\w+): return (-?\d+)', ids)
# Dynamic section headers derive their identity from the section index.
order_values = [(name, number) for name, number in order_values if name != 'chatHeader']
assert len(order_values) >= 22 and {name for name, _ in order_values} == {name for name, _ in id_values}
for block, values in ((order, order_values), (ids, id_values)):
    nested = re.findall(r'case "([^"]+)": return (-?\d+)', block)
    assert len(values) == len({number for _, number in values})
    assert len(nested) == len({number for _, number in nested})
    assert {"bottom_bar_profile", "bottom_bar_settings", "tab_labels",
        "compact_bottom_bar", "hide_home_camera", "hide_home_compose", "hide_send_as",
        "hide_attach_camera", "hide_dividers", "menu_search", "menu_mute", "menu_call",
        "menu_video", "centered_chat_header", "disable_next_channel", "folder_title",
        "folder_outline", "hide_search_field"}.issubset({name for name, _ in nested})
    assert not ({number for _, number in values} & {number for _, number in nested})
assert 'entries.sort()' in settings and 'lhs.order < rhs.order' in settings
assert 'lhs.stableId < rhs.stableId' in settings
assert 'case .link: return 7' in ids and 'case .hideCounters: return 1' in ids
print('OK: NebulaLink layout/lifecycle guards; unique settings identities and order ranks')
