#!/usr/bin/env python3
'''Check the iOS settings route graph and persistence contract without Xcode.

This is source coverage of the native controller, not an iOS device test.
'''
from pathlib import Path
import re

root = Path(__file__).resolve().parents[1]
modules = root / 'platform/ios/overlay/submodules'
settings = (modules / 'SettingsUI/Sources/NebulaSettingsController.swift').read_text(encoding='utf-8')
store = (modules / 'NebulaSettingsContract/Sources/NebulaSettingsStore.swift').read_text(encoding='utf-8')


def between(source, first, last):
    return source.split(first, 1)[1].split(last, 1)[0]


def numbers(source):
    return {int(i) for i in re.findall(r'\d+', source)}


# Each page on the landing screen (and in nested pages) needs a destination.
groups = [int(i) for i in re.findall(r'\.group\(\d+, (\d+), ru \?', settings)]
categories = [int(i) for i in re.findall(r'\.category\((\d+), ru \?', settings)]
assert groups == [2, 3, 8, 7, 39, 30, 31, 1, 18]
assert '.shortcuts(iconName.isEmpty ? nil : iconName' in settings
assert 'controller.nebulaPinnedSearch = pinnedSearch' in settings and 'picker.didChange =' in settings
assert 'entries.append(.transitionPreview(store.transitionStyle, ru))' in settings
assert len(categories) == len(set(categories)) == 34
assert {39, 40}.issubset(categories)
destinations = between(settings, 'arguments.openCategory =', 'arguments.updateKey =')
handlers = {int(i) for i in re.findall(r'index == (\d+)', destinations)}
pages = {int(i) for i in re.findall(r'case (\d+):', between(settings, 'switch page {', 'if page == 3'))}
assert pages == {1, 2, 3, 4, 6, 7, 8, 18, 30}
assert set(groups + categories) == handlers | pages
assert 'guard (1...8).contains(index) || index == 18 || index == 30' in destinations

# Check reachability from the visible pages, not only from root search.
section_rules = between(settings, 'case let .category(index, _, _, _):\n            switch index {', 'default: return index >= 13 ? 1 : 0')
sections = {key: int(section) for keys, section in re.findall(r'case ([0-9, ]+): return (\d+)', section_rules)
            for key in numbers(keys)}
chats = numbers(between(settings, 'case let .category(index, _, _, _): return [', '].contains(index)'))
ai = numbers(between(settings, 'func isAiOption', 'func isNavigationOption'))
general = numbers(' '.join(re.findall(r'\.category\((\d+),', between(settings, 'switch page {', 'case 2: return entry.section'))))
assert 34 in chats and sections[34] == 9, 'edit history was only reachable via search'
assert 'case .navigation, .contacts, .category(4, _, _, _)' in settings
assert 'entries.append(.category(6,' in settings
reachable = set(groups) | general | chats | ai | {4, 6}
reachable.update(k for k in categories if sections.get(k, 1 if k >= 13 else 0) in (1, 2, 4, 5))
assert not set(categories) - reachable, set(categories) - reachable
assert 'page == 0 || page == 18 ? nebulaCommunity(context: context)' in settings
assert 'NebulaSettingsSearch.matches(query, in: title)' in between(settings, 'for rootEntry in rootEntries', 'entries.append(rootEntry)')
assert 'entries.append(.footer(warning))' in between(settings, 'if failed || store.hasLoadError', 'entries.sort()')

# Duplicate stable IDs can make an unrelated switch change or disappear during search.
keys = re.findall(r'\.navigationToggle\("(\w+)"', settings)
ids = dict(re.findall(r'case "(\w+)": return (\d+)', between(settings, 'var stableId: Int32', 'static func <')))
assert len(keys) == len(set(keys)) == 45
assert set(ids) == set(keys) and len(set(ids.values())) == len(keys)
editable = set(re.findall(r'"(\w+)"', between(store, 'public static let editableKeys:', ']')))
local = set(re.findall(r'if key == "(\w+)"', between(settings, 'arguments.updateKey =', 'arguments.clearHistory =')))
assert local == {'home_nebulalink', 'tabs_hide_on_scroll', 'profile_phone_blur', 'bottom_bar_news'}
assert 'NebulaMessagePreferences.shared.set("hide_profile_phone", value)' in settings
assert 'NebulaNavigationPolicy.showsNews = value' in settings
assert set(keys) - editable == local
assert 'NebulaHomeLink.setEnabled(value)' in settings and 'NebulaTabScroll.setEnabled(value)' in settings
assert 'try store.set(.boolean(value), for: key)' in settings
assert 'store.showSettingsTab, !store.hasLoadError && store.showProfileTab' in settings
assert 'store.showStories, !store.hasLoadError && !NebulaPresentationPrivacy.enabled' in settings
print(f'iOS source: {len(groups)} groups, {len(categories)} categories, {len(keys)} distinct toggle IDs with storage, community loading and error feedback')
