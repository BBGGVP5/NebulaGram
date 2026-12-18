"""Forward recipient change, forward targets, and chat search (0340)."""
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[1]
tree = Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT / 'vendor/telegram-android'
src = tree / 'TMessagesProj/src/main/java/org/telegram'


def read(path):
    return path.read_text(encoding='utf-8')


def method(source, signature):
    start = source.index(signature)
    end = source.index('{', start) + 1
    depth = 1
    while depth:
        depth += (source[end] == '{') - (source[end] == '}')
        end += 1
    return source[start:end]


# 1. «Изменить получателя»: черновик уходит из исходного чата.
chat = read(src / 'ui/ChatActivity.java')
moved = chat.index('chatActivity.nebulaShowForwardDraft(fmessages, withoutAuthor);')
assert chat.index('nebulaDropMovedForwardDraft();', moved) - moved < 120
drop = method(chat, 'private void nebulaDropMovedForwardDraft(')
assert 'messagePreviewParams.updateForward(null, dialog_id)' in drop and 'fallbackFieldPanel()' in drop
assert 'forbidForwardingWithDismiss = false' in drop

# 2. Список пересылки: архив в конце, «Все чаты» не прячутся в окне выбора.
controller = read(src / 'messenger/MessagesController.java')
assert 'nebulaArchivedForward.add(d);' in controller
assert controller.index('dialogsForward.addAll(nebulaArchivedForward);') < controller.index('        if (!selfAdded) {')
assert 'd.folder_id == 1 && d.id != selfId && canAddToForward(d)' in controller
dialogs = read(src / 'ui/DialogsActivity.java')
assert 'NebulaAppearance.hideAllChats() && !onlySelect && filters.size() > 1' in dialogs

# 3. Инструменты NebulaGram — только в поиске настроек.
search = read(src / 'ui/Adapters/DialogsSearchAdapter.java')
assert 'NebulaSettingsSearch.match(' not in search
assert 'NebulaSettingsSearch.append(' in read(src / 'ui/ProfileActivity.java')

print('Forward recipient/targets and chat search tools passed')
