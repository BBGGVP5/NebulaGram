"""An Android build must not capture, retain or mark locally deleted messages."""
from pathlib import Path
import sys

repo = Path(__file__).resolve().parents[1]
src = Path(sys.argv[1]) / 'TMessagesProj/src/main/java/org/telegram'
overlay = repo / 'platform/android/overlay/TMessagesProj/src/main/java/app/nebulagram'
removed = ('NebulaDeletedArchive', 'NebulaDeletedStyle', 'NebulaRetentionPolicy',
           'NebulaPrivacyFragment', 'nebulaDeletedPaint', 'drawNebulaMessageInternal',
           'nebulaCopyDeleteTasks', 'nebulaAllTask', 'nebulaDeleteOwner', '0x4e4443',
           'NebulaGram.DeletedArchive.v1')

for path in [*overlay.rglob('*.java'), *(repo / 'patches/android').glob('*.patch')]:
    data = path.read_text(encoding='utf-8')
    for token in removed:
        assert token not in data, (path, token)
    if path.name != 'NebulaSettingsBackup.java':
        for prefix in ('deleted_archive_', 'deleted_scope_', 'deleted_mark'):
            assert prefix not in data, (path, prefix)

def native(name):
    data = (src / (name + '.java')).read_text(encoding='utf-8')
    for token in removed:
        assert token not in data, (name, token)
    return data

controller = native('messenger/MessagesController')
storage = native('messenger/MessagesStorage')
secret = native('messenger/SecretChatHelper')
cell = native('ui/Cells/ChatMessageCell')
chat = native('ui/ChatActivity')
assert 'getMessagesStorage().markMessagesAsDeleted(key, arrayList, false, true, 0, 0)' in controller
assert 'getNewDeleteTask(task, taskMedia)' in controller
assert 'removeDeletedMessagesFromNotifications(deletedMessagesFinal, false)' in controller
assert 'getMessagesStorage().markMessagesAsDeletedByRandoms(arr)' in secret
randoms = storage[storage.index('public void markMessagesAsDeletedByRandoms('):]
assert 'markMessagesAsDeletedInternal(dialogId, mids, true, 0, 0)' in randoms
assert 'NotificationCenter.messagesDeleted, mids' in randoms
assert 'public void drawInternal(Canvas canvas) {' in cell
assert 'headerItem.lazilyAddSubItem(0x4e4849' in chat
assert 'NebulaEditHistoryFragment' in (overlay / 'ui/NebulaSettingsHubFragment.java').read_text(encoding='utf-8')
print('Android native deletion, expiring media, secret messages, cells and chat tools verified')
