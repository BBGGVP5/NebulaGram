"""exteraGram features on iOS (patches 0160-0169): hooks stay behind their settings."""
from pathlib import Path


def read(temp: Path, path: str) -> str:
    return (temp / path).read_text(encoding='utf-8')


def check_inline(temp: Path) -> None:
    hint = read(temp, 'submodules/TelegramUI/Components/Chat/ChatTextInputPanelNode/Sources/NebulaArithmeticHint.swift')
    assert 'NebulaArithmetic.result(source, superscript: store.inlineSuperscript)' in hint
    assert 'NebulaInlineTime.convert(body, worldZones: store.inlineWorldZones)' in hint
    contract = temp / 'submodules/NebulaSettingsContract/Sources'
    store = (contract / 'NebulaSettingsStore.swift').read_text(encoding='utf-8')
    assert 'boolean("inline_superscript", fallback: false)' in store
    assert 'boolean("inline_world_zones", fallback: false)' in store
    editable = store.split('public static let editableKeys', 1)[1].split('\n', 1)[0]
    assert '"inline_superscript"' in editable and '"inline_world_zones"' in editable
    arithmetic = (contract / 'NebulaArithmetic.swift').read_text(encoding='utf-8')
    # Off keeps the original grammar: no caret, no raised digits.
    assert 'let allowed = superscript ? "0123456789. +-*/%()^' in arithmetic
    assert r' : "0123456789. +-*/%()\t' in arithmetic
    assert 'if powers && take("^")' in arithmetic
    time = (contract / 'NebulaInlineTime.swift').read_text(encoding='utf-8')
    assert 'guard worldZones, let id = NebulaWorldZones.find(text) else { return nil }' in time
    zones = (contract / 'NebulaWorldZones.swift').read_text(encoding='utf-8')
    assert 'TimeZone.knownTimeZoneIdentifiers' in zones and 'localizedString(forRegionCode: code)' in zones
    prefs = read(temp, 'submodules/SettingsUI/Sources/NebulaChatPreferencesController.swift')
    assert '"inline_superscript": store.inlineSuperscript' in prefs and '"inline_world_zones": store.inlineWorldZones' in prefs
    print('OK: superscript powers and world time zones stay off until enabled', flush=True)


def check(temp: Path) -> None:
    check_inline(temp)
