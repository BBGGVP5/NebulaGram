"""Exercise the real bulk-selection hook and verify forwarding routes in the patched tree."""
from pathlib import Path
import subprocess,sys,tempfile
root=Path(__file__).resolve().parents[1]
source=(Path(sys.argv[1])/'TMessagesProj/src/main/java/org/telegram/ui/ChatActivity.java').read_text(encoding='utf-8')
start=source.index('    private void nebulaSelectAllLoadedMessages()')
method=source[start:source.index('    private boolean nebulaWithoutAuthorAction()',start)]
java=r'''
import java.util.*;
class CheckSelectionActions {
 static class MessageObject {
  static final int TYPE_JOINED_CHANNEL=10,TYPE_GIFT_STARS=30,TYPE_SUGGEST_PHOTO=31;
  int id,type,kind=2;long dialog=1;boolean isDateObject,sending,editing,gift,wallpaper,sponsored,ephemeral;
  MessageObject(int i){id=i;}int getId(){return id;}long getDialogId(){return dialog;}
  boolean isSending(){return sending;}boolean isEditing(){return editing;}boolean isAnyGift(){return gift;}
  boolean isWallpaperAction(){return wallpaper;}boolean isSponsored(){return sponsored;}boolean isEphemeral(){return ephemeral;}
 }
 static class Bar {boolean active=true;boolean isActionModeShowed(){return active;}}
 Bar actionBar=new Bar();boolean report;long dialog_id=1;int finalized,titles,rows,reactions;
 ArrayList<MessageObject> messages=new ArrayList<>();
 HashMap<Integer,MessageObject>[] selectedMessagesIds=new HashMap[]{new HashMap<>(),new HashMap<>()};
 boolean isReport(){return report;}int getMessageType(MessageObject m){return m.kind;}
 void addToSelectedMessages(MessageObject m,boolean outside,boolean last){
  if(last){finalized++;return;}
  if(outside)throw new AssertionError("bulk selection must not toggle albums");
  var selected=selectedMessagesIds[m.dialog==dialog_id?0:1];
  if(selected.remove(m.id)!=null)throw new AssertionError("existing selection was toggled off");
  selected.put(m.id,m);
 }
 void updateActionModeTitle(){titles++;}void updateVisibleRows(){rows++;}void updateSelectedMessageReactions(){reactions++;}
 METHOD
 static void check(boolean ok){if(!ok)throw new AssertionError();}
 public static void main(String[]args){
  var c=new CheckSelectionActions();
  for(int i=1;i<=130;i++)c.messages.add(new MessageObject(i));
  c.selectedMessagesIds[0].put(1,c.messages.get(0));c.nebulaSelectAllLoadedMessages();
  check(c.selectedMessagesIds[0].size()==100&&c.finalized==1&&c.titles==1&&c.rows==1&&c.reactions==1);
  c.nebulaSelectAllLoadedMessages();check(c.selectedMessagesIds[0].size()==100);
  app.nebulagram.ui.NebulaFeatureSettings.unlimited=true;
  c.nebulaSelectAllLoadedMessages();check(c.selectedMessagesIds[0].size()==130);
  check(!app.nebulagram.ui.NebulaSelectionPolicy.full(10000,false));
  check(app.nebulagram.ui.NebulaSelectionPolicy.full(100,true));
  app.nebulagram.ui.NebulaFeatureSettings.unlimited=false;
  var blocked=new CheckSelectionActions();blocked.messages.add(null);blocked.messages.add(new MessageObject(0));
  for(int i=1;i<=13;i++) {var m=new MessageObject(i);blocked.messages.add(m);
   switch(i){case 1:m.isDateObject=true;break;case 2:m.sending=true;break;case 3:m.editing=true;break;
    case 4:m.gift=true;break;case 5:m.wallpaper=true;break;case 6:m.sponsored=true;break;case 7:m.ephemeral=true;break;
    case 8:m.type=10;break;case 9:m.type=30;break;case 10:m.kind=1;break;case 11:m.kind=20;break;case 12:m.kind=31;break;}
  }
  var merged=new MessageObject(13);merged.dialog=2;blocked.messages.add(merged);
  blocked.nebulaSelectAllLoadedMessages();check(blocked.selectedMessagesIds[0].size()==1&&blocked.selectedMessagesIds[1].size()==1);
  blocked.nebulaSelectAllLoadedMessages();check(blocked.selectedMessagesIds[0].size()==1&&blocked.selectedMessagesIds[1].size()==1);
  var hidden=new CheckSelectionActions();hidden.messages.add(new MessageObject(1));hidden.actionBar.active=false;
  hidden.nebulaSelectAllLoadedMessages();check(hidden.finalized==0&&hidden.selectedMessagesIds[0].isEmpty());
  hidden.actionBar.active=true;hidden.report=true;hidden.nebulaSelectAllLoadedMessages();check(hidden.finalized==0);
  System.out.println("Bulk selection: eligibility, native limit, existing selection, merged IDs and inactive/report modes passed");
 }
}
'''.replace('METHOD',method)
with tempfile.TemporaryDirectory(prefix='nebula-selection-actions-') as folder:
 p=Path(folder)/'CheckSelectionActions.java';p.write_text(java,encoding='utf-8')
 stub=Path(folder)/'app/nebulagram/ui/NebulaFeatureSettings.java';stub.parent.mkdir(parents=True,exist_ok=True)
 # Only storage is stubbed; the real selection policy is compiled below.
 # This fixture does not establish integration with Android SharedPreferences.
 stub.write_text('package app.nebulagram.ui; public class NebulaFeatureSettings {public static boolean unlimited;public static boolean enabled(String key){if (!key.equals("unlimited_selection")) throw new AssertionError(key);return unlimited;}}',encoding='utf-8')
 policy=root/'platform/android/overlay/TMessagesProj/src/main/java/app/nebulagram/ui/NebulaSelectionPolicy.java'
 subprocess.run(['javac','-encoding','UTF-8','-d',folder,str(stub),str(policy),str(p)],check=True)
 subprocess.run(['java','-cp',folder,'CheckSelectionActions'],check=True)
# Regression guards on the actual patched paths: no mutable cross-picker flag;
# both draft targets and immediate/multi-target sends use the captured choice.
start=source.index('    private void openForward(boolean fromActionBar, boolean withoutAuthor)')
picker=source[start:source.index('    public void showBottomOverlayProgress',start)]
assert picker.index('isPeerNoForwards() || hasSelectedNoforwardsMessage()') < picker.index('new DialogsActivity')
assert 'nebulaDidSelectDialogs(picker, peers, comment, param, notify, date, repeat, topics, withoutAuthor)' in picker
assert 'return nebulaDidSelectDialogs(fragment, dids, message, param, notify, scheduleDate, scheduleRepeatPeriod, topicsFragment, false);' in source
assert 'sendMessage(fmessages, did, withoutAuthor, false, notify, scheduleDate, scheduleRepeatPeriod' in source
assert 'chatActivity.nebulaShowForwardDraft(fmessages, withoutAuthor);' in source
assert '                    nebulaShowForwardDraft(fmessages, withoutAuthor);' in source
start=source.index('    private void nebulaShowForwardDraft(')
draft=source[start:source.index('    public void showFieldPanelForForward',start)]
assert draft.index('hideForwardSendersName = withoutAuthor') < draft.index('showFieldPanelForForward(true, messages)')
assert 'if (withoutAuthor) messagePreviewParams.hideCaption = false;' in draft
assert 'selectedMessagesCountTextView.setGravity(Gravity.CENTER)' in source
assert source.index('headerItem.lazilyAddSubItem(0x4e4753') < source.index('headerItem.lazilyAddSubItem(0x4e4849')
print('Forward routing/menu guards passed (not on-device interaction verification)')

start=source.index('    private boolean nebulaWithoutAuthorAction()')
mode=source[start:source.index('    private void addToSelectedMessages(', start)]
assert 'NebulaFeatureSettings.enabled("selection_without_author")' in mode
prefs=(root/'platform/android/overlay/TMessagesProj/src/main/java/app/nebulagram/ui/NebulaFeatureSettings.java').read_text(encoding='utf-8')
assert '"selection_without_author".equals(key)' not in prefs  # no default-on exception
footer=(Path(sys.argv[1])/'TMessagesProj/src/main/java/org/telegram/ui/Components/chat/layouts/ChatActivityActionsButtonsLayout.java').read_text(encoding='utf-8')
assert 'if (withoutAuthorMode == enabled) return;' in footer
assert 'addTextView(replyButton, LocaleController.getString(R.string.Reply), R.drawable.input_reply, false);' in footer
assert 'addTextView(forwardButton, LocaleController.getString(R.string.Forward), R.drawable.input_forward, true);' in footer
assert 'enabled ? R.drawable.nebula_input_reply_solar : R.drawable.input_reply, enabled' in footer
assert 'enabled ? R.drawable.nebula_input_forward_solar : R.drawable.input_forward, !enabled' in footer
print('Native footer defaults and reversible opt-in guards passed')

# Exercise the patched menu and selection methods. These doubles have no message
# payload, no account, no network and no real clipboard.
def selected_method(signature):
    start = source.index(signature)
    i = source.index('{', start)
    depth = 1
    while depth:
        i += 1
        depth += (source[i] == '{') - (source[i] == '}')
    return source[start:i + 1].replace('app.nebulagram.ui.NebulaProtectedCopies', 'NebulaProtectedCopies')

export_java = r'''
import java.util.ArrayList;
class ExportMenuGuards {
    static final class UserObject { static final long VERIFY = 777000; }
    static class MessageObject { boolean blocked; }
    static class NebulaProtectedCopies {
        static boolean isProtected(int account, MessageObject item) { return item == null || item.blocked; }
    }
    static class Selection extends ArrayList<MessageObject> {
        MessageObject valueAt(int index) { return get(index); }
    }
    static class Cell {
        MessageObject item;
        MessageObject getMessageObject() { return item; }
    }
    int currentAccount;
    boolean peerBlocked;
    Selection[] selectedMessagesIds = { new Selection(), new Selection() };
    ExportMenuGuards chatActivity = this;
    Cell selectedView = new Cell();
    long getDialogId() { return -555; }
    boolean isPeerNoForwards() { return peerBlocked; }
    EXPORT_BODY
    static void expect(boolean good, String test) {
        if (!good) throw new AssertionError(test);
    }
    public static void main(String[] args) {
        var chat = new ExportMenuGuards();
        var first = new MessageObject();
        var last = new MessageObject();
        chat.selectedView.item = first;
        chat.selectedMessagesIds[0].add(first);
        chat.selectedMessagesIds[1].add(last);
        expect(chat.canCopy() && !chat.hasSelectedNoforwardsMessage(), "ordinary private group");
        chat.peerBlocked = true;
        expect(!chat.canCopy(), "permission changed while menu was open");
        chat.peerBlocked = false;
        first.blocked = true;
        expect(!chat.canCopy() && chat.hasSelectedNoforwardsMessage(), "restricted item");
        first.blocked = false;
        last.blocked = true;
        expect(chat.canCopy() && chat.hasSelectedNoforwardsMessage(), "mixed selection must not export");
        last.blocked = false;
        expect(chat.canCopy() && !chat.hasSelectedNoforwardsMessage(), "restriction lifted");
        chat.selectedView.item = null;
        expect(!chat.canCopy(), "unloaded selected cell");
        chat.selectedMessagesIds[1] = null;
        expect(chat.hasSelectedNoforwardsMessage(), "unavailable selection");
        chat.selectedView = null;
        expect(!chat.canCopy(), "detached cell");
        chat.chatActivity = null;
        expect(!chat.canCopy(), "detached chat");
    }
}
'''.replace('EXPORT_BODY', '\n'.join(selected_method(signature) for signature in (
    'private boolean nebulaExportBlocked(', 'private boolean hasSelectedNoforwardsMessage(',
    'protected boolean canCopy()')))
with tempfile.TemporaryDirectory(prefix='ng-export-gate-') as td:
    path = Path(td)/'ExportMenuGuards.java'
    path.write_text(export_java, encoding='utf-8')
    subprocess.run(['javac', '-encoding', 'UTF-8', '-d', td, str(path)], check=True)
    subprocess.run(['java', '-cp', td, 'ExportMenuGuards'], check=True)
for sig in ('public void didPressCodeCopy(', 'public void didPressRichCodeCopy('):
    actual = selected_method(sig)
    assert actual.index('nebulaExportBlocked(cell.getMessageObject())') < actual.index('AndroidUtilities.addToClipboard(')
assert 'cantForwardMessagesCount == 0 || noforwards' not in source
assert 'if (nebulaExportBlocked(messageObject)) return;' in source
assert source.count('NebulaProtectedCopies.containsProtected(currentAccount, fmessages)') >= 2
assert '&& !nebulaExportBlocked(message)' in source
assert 'NebulaProtectedCopies.containsProtected(currentAccount, arrayList)' in source
print('9 synthetic menu/selection transitions and native action guards passed')

# Only the action card opts out of native dividers, including expanded choices.
components = Path(sys.argv[1]) / 'TMessagesProj/src/main/java/org/telegram/ui/Components'
sheet = (components / 'DeleteMessagesBottomSheet.java').read_text(encoding='utf-8')
adapter = (components / 'UniversalAdapter.java').read_text(encoding='utf-8')
card = sheet[sheet.index('R.string.DeleteAdditionalActions'):sheet.index('boolean needGap = true;')]
assert card.index('firstAction = items.size()') < card.index('fillAction(items, report)')
assert card.index('fillAction(items, banOrRestrict)') < card.index('for (int i = firstAction; i < items.size(); i++)')
assert 'items.get(i).hideDivider = true;' in card and '!item.hideDivider' in adapter
assert 'actionButton.setOnClickListener(e -> proceed());' in sheet
print('Delete sheet action card, expandable rows and confirmation route checked')
