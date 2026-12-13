"""Guard all Android forward routes and execute the isolated Java policy tests."""
from pathlib import Path
import runpy

root = Path(__file__).resolve().parents[1]
ui = root / 'platform/android/overlay/TMessagesProj/src/main/java/app/nebulagram/ui'
adds = '\n'.join(line for path in (root / 'patches/android').glob('*.patch')
                 for line in path.read_text(encoding='utf-8').splitlines() if line.startswith('+'))
for obsolete in ('NebulaContentProtection', 'NebulaProtectedCopies.create', 'allow_protected_content'):
    assert obsolete not in adds
    assert not any(obsolete in path.read_text(encoding='utf-8') for path in ui.glob('*.java'))
assert 'NebulaProtectedCopies.containsProtected(currentAccount, messages)' in adds
assert 'NebulaProtectedCopies.isProtected(account, message)' in (ui / 'NebulaPeerSelections.java').read_text(encoding='utf-8')
runpy.run_path(str(root / 'scripts/check-forward-editing.py'), run_name='__main__')

assert '&& !nebulaExportBlocked(message)' in adds
assert 'if (isPeerNoForwards() || hasSelectedNoforwardsMessage()) return;' in adds
assert adds.count('nebulaExportBlocked(selectedObject)') >= 5

# Verify iOS overlay and native patch wiring offline. This is not a device test.
ios = root / 'platform/ios/overlay/submodules/TelegramUI'
chat = ios / 'Sources/Chat'
selection = (chat/'NebulaSelectionActions.swift').read_text(encoding='utf-8')
for guard in ('!actions.isCopyProtected', 'actions.options.contains(.forward)', 'Set(messages.map { $0.id }) == ids',
              'messages.allSatisfy(nebulaExportableSource)', 'guard let source = message.peers[id]',
              '!self.presentationInterfaceState.myCopyProtectionEnabled', 'selectionState?.selectedIds == ids'):
    assert guard in selection, guard
assert 'nebulaExportableSource(message)' in (chat/'NebulaSwipeMessageActions.swift').read_text(encoding='utf-8')
editor = (chat/'NebulaForwardEditor.swift').read_text(encoding='utf-8')
assert editor.index('ids: originalIds, forwarding: true') < editor.index('self.sendMessages(prepared,')
gesture = (ios/'Components/Chat/ChatMessageItem/Sources/NebulaOwnMessageGesture.swift').read_text(encoding='utf-8')
assert gesture.index('!actions.isCopyProtected') < gesture.index('copyText(latest.text)')
hooks = (root/'patches/ios/0176-content-export-guards.patch').read_text(encoding='utf-8')
assert hooks.count('action: nebulaGuardMenuCopy(') == 4
assert 'confirmSource { one?' in hooks and 'confirmSource { many?' in hooks
assert 'ids: Set(ids), forwarding: true' in hooks
print('iOS native and Nebula export wiring checked (not an iOS build)')
