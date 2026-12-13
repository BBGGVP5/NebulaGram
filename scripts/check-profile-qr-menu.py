"""Exercise the actual Android QR entry callbacks with a synthetic owner, no camera or network."""
from pathlib import Path
import subprocess
import sys
import tempfile

root = Path(__file__).resolve().parents[1]
overlay = root / 'platform/android/overlay/TMessagesProj/src/main/java/app/nebulagram/ui'
tree = Path(sys.argv[1]) if len(sys.argv) > 1 else root / 'vendor/telegram-android'
native = tree / 'TMessagesProj/src/main/java/org/telegram/ui'

def read(path):
    return path.read_text(encoding='utf-8')

dialogs = read(native/'DialogsActivity.java')
main = read(overlay/'NebulaMainMenu.java')
settings = read(native/'SettingsActivity.java')
profile = read(native/'ProfileActivity.java')
actions = read(native/'Components/ProfileActionsView.java')
chat_menu = dialogs.split('private void showItemOptions() {', 1)[1].split('public boolean isSupportEdgeToEdge', 1)[0]
for duplicate in ['R.string.NewChannel', 'R.string.NewGroup', 'CameraScanActivity', 'QrShareActivity', 'NebulaQrMenu']:
    assert duplicate not in chat_menu + main, duplicate
assert 'NebulaAppearance.hideHomeCompose()' in chat_menu and 'openWriteContacts();' in chat_menu
assert dialogs.count('openWriteContacts();') >= 3 and 'new ContactsActivity(args)' in dialogs
assert 'new GroupCreateActivity(args)' in read(native/'ContactsActivity.java')
assert 'new ChannelCreateActivity(args)' in read(native/'ContactsActivity.java')
assert 'ACTION_TYPE_CHANNEL_CREATE' in read(native/'ContactsActivity.java')
assert 'if (communityId != 0)' in chat_menu and 'if (isArchive())' in chat_menu
assert 'if (hasMainTabs)' in settings and 'simpleActionBar.getBackButton(), Gravity.LEFT' in settings
assert 'qr.setOnClickListener(v -> app.nebulagram.ui.NebulaQrMenu.show(this, v, Gravity.RIGHT))' in settings
assert 'openHeaderQr(simpleActionBar.getBackButton())' in profile and 'this::openHeaderQr' in profile
assert 'if (!hasMainTabs) actionsView.addQr();' in profile
assert 'case ProfileActionsView.KEY_QR:' in profile and 'action.key = KEY_QR;' in actions
assert 'myProfile && userId != 0 && userId == getUserConfig().getClientUserId()' in profile
assert 'otherItem.addSubItem(nebula_self_settings' in profile
assert 'presentFragment(new QrShareActivity(args))' in profile.split('private void openHeaderQr(',1)[1]
assert profile.count('NebulaProfileArt.actionsHeight(myProfile)') == 8
assert 'EncodeHintType.CHARACTER_SET, "UTF-8"' in read(native/'Components/QRCodeBottomSheet.java')

# The menu, its actions and all listeners are the production implementation.
# The wrappers substitute only the Android and Telegram endpoints they call.
def embed(filename, name):
    return read(overlay/filename).split('public final class '+name, 1)[1]

fixture = r'''
import java.util.*;
import java.util.function.*;
import java.nio.charset.StandardCharsets;
public class QrCheck {
 static class Manifest {static class permission {static final String CAMERA="camera";}}
 static class R {
  static class string {static int NebulaScanQr=1,NebulaMyQr=2,QrCode=3,OK=4,Create=5,Cancel=6,ErrorOccurred=7,Contacts=8,Calls=9,ArchivedChats=10;}
  static class drawable {static int outline_header_qr_24=1,msg_contacts=2,msg_calls=3,msg_archive=4,msg_channel=5;}
 }
 static class LocaleController {static String getString(int n){return "#"+n;}}
 static class NebulaText {static String text(String ru,String en){return en;}}
 static class NebulaQrIcon {NebulaQrIcon(boolean scan){}}
 static class Theme {static class ResourcesProvider{}}
 static class Build {static class VERSION {static int SDK_INT=36;}}
 static class DialogInterface {static int BUTTON_POSITIVE=-1;}
 static class InputType {static int TYPE_CLASS_TEXT=1,TYPE_TEXT_FLAG_NO_SUGGESTIONS=2;}
 static class EditorInfo {static int IME_ACTION_DONE=1,IME_FLAG_NO_PERSONALIZED_LEARNING=2;}
 static class Activity {boolean isFinishing(){return false;}}
 static class View {
  static int IMPORTANT_FOR_AUTOFILL_NO=1;boolean shown=true;boolean isShown(){return shown;}
  Object getContext(){return this;}Consumer<View> click;
  void setOnClickListener(Consumer<View> listener){click=listener;}
  boolean performClick(){click.accept(this);return true;}
 }
 static class Bundle {void putBoolean(String key,boolean value){} void putInt(String key,int value){}}
 static class LayoutHelper {static int MATCH_PARENT=-1,WRAP_CONTENT=-2;static int createFrame(int...args){return 1;}}
 static class Gravity {static int CENTER=3;}
 static class FrameLayout extends View {FrameLayout(Activity a){}void addView(View v,int layout){}}
 static class EditTextBoldCursor extends View {
  String text="";CharSequence error;boolean save=true;
  interface Done {boolean onAction(View v,int id,Object event);}
  Done done;
  void setTextSize(int n){} void setInputType(int n){}void setSingleLine(boolean b){}
  void setSaveEnabled(boolean b){save=b;} void setImeOptions(int n){} void setImportantForAutofill(int n){}
  void setOnEditorActionListener(Done cb){done=cb;} void requestFocus(){}void post(Runnable r){r.run();}
  String getText(){return text;}void setError(CharSequence s){error=s;}String getHint(){return "hint";}
 }
 static class NebulaFormUi {
  static EditTextBoldCursor field;
  static EditTextBoldCursor field(Activity a,String label,int lines,int limit){return field=new EditTextBoldCursor();}
 }
 static class AlertDialog {
  boolean visible=true;View button=new View();String message;
  View getButton(int n){return button;}boolean isShowing(){return visible;}void dismiss(){visible=false;}
  static class Builder {
   AlertDialog d=new AlertDialog();Builder(Activity ctx,Theme.ResourcesProvider p){}
   Builder setTitle(String s){return this;}Builder setMessage(String s){d.message=s;return this;}
   Builder setPositiveButton(String label,Object cb){return this;}Builder setNegativeButton(String label,Object cb){return this;}
   Builder setView(View v){return this;}AlertDialog create(){return d;}
  }
 }
 static class QRCodeBottomSheet {
  String payload;QRCodeBottomSheet(Activity a,String title,String value,String msg,boolean share,Theme.ResourcesProvider p){payload=value;}
  boolean hasQrCode(){return !payload.equals("error");}
 }
 static class AndroidUtilities {static void showKeyboard(View v){}static void hideKeyboard(View v){}}
 static class Uri {String value;static Uri parse(String s){Uri u=new Uri();u.value=s;return u;}String getScheme(){return value.split(":")[0];}}
 static class AlertsCreator {static String link;static void showOpenUrlAlert(BaseFragment f,String s,boolean a,boolean ask,Theme.ResourcesProvider p){if(!ask)throw new AssertionError();link=s;}}
 static class PermissionRequest {
  static boolean allowed;static Consumer<Boolean> callback;static int requests;
  static boolean hasPermission(String s){return allowed;}
  static void requestPermission(String s,Consumer<Boolean> cb){requests++;callback=cb;}
 }
 static class CameraScanActivity {
  static int TYPE_QR=1,count;static CameraScanActivityDelegate callback;
  interface CameraScanActivityDelegate {void didFindQr(String s);}
  static void showAsSheet(BaseFragment host,boolean gallery,int type,CameraScanActivityDelegate cb){
   if(!gallery||type!=TYPE_QR||!PermissionRequest.allowed)throw new AssertionError("invalid scanner");
   count++;callback=cb;
  }
 }
 static class BaseFragment {
  int account=4;long owner=91;boolean isFinished;View view=new View();Activity activity=new Activity();
  Object destination,dialog;int getCurrentAccount(){return account;}BaseFragment getUserConfig(){return this;}
  long getClientUserId(){return owner;}Activity getParentActivity(){return activity;}View getFragmentView(){return view;}
  Theme.ResourcesProvider getResourceProvider(){return null;}void presentFragment(Object next){destination=next;}
  Object showDialog(Object next){return dialog=next;}
 }
 static class QrShareActivity {
  int id,account;static final String ARG_IMMEDIATE="immediate";
  static QrShareActivity self(int id){QrShareActivity q=new QrShareActivity();q.id=id;return q;}
  void setCurrentAccount(int n){account=n;} Bundle getArguments(){return new Bundle();}
 }
 static class ItemOptions {
  static ItemOptions last;List<String> labels=new ArrayList<>();List<Runnable> taps=new ArrayList<>();int gravity;
  static ItemOptions makeOptions(BaseFragment h,View v){return last=new ItemOptions();}
  void setGravity(int n){gravity=n;}void setOnTopOfScrim(){}void setLongPressSelectionEnabled(boolean b){}
  void setDrawScrim(boolean b){}void setDimAlpha(int i){}void add(Object icon,String s,Runnable cb){labels.add(s);taps.add(cb);}
  void show(){}void tap(int i){taps.get(i).run();}
 }
 static class NebulaMenuDivider {static void add(ItemOptions m,Object c,Object p){m.labels.add("|");}}
 static class CallLogActivity {CallLogActivity(Bundle args){}}
 static class ContactsActivity {ContactsActivity(Bundle args){}}
 static class DialogsActivity {DialogsActivity(Bundle args){}}
 static class NebulaFeedFragment {NebulaFeedFragment(int n){}}
 static final class NebulaMainMenu MAIN_SRC
 static final class NebulaQrMenu QR_SRC
 static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
 public static void main(String[] args) {
  BaseFragment h=new BaseFragment();
  ItemOptions list=new ItemOptions();NebulaMainMenu.addChatActions(h,list);NebulaMainMenu.addNavigation(h,list);
  check(list.labels.equals(Arrays.asList("#8","#9","|","#10","|","Feed")),"chat actions");
  list.tap(0);check(h.destination instanceof ContactsActivity,"contacts");list.tap(1);check(h.destination instanceof CallLogActivity,"calls");
  list.tap(2);check(h.destination instanceof DialogsActivity,"archive");list.tap(3);check(h.destination instanceof NebulaFeedFragment,"feed");
  for(int side:new int[]{1,2}) {
   NebulaQrMenu.show(h,h.view,side);ItemOptions qr=ItemOptions.last;
   check(qr.gravity==side&&qr.labels.equals(Arrays.asList("#1","#2","|","Show my QR")),"QR choices");
   qr.tap(2);QrShareActivity mine=(QrShareActivity)h.destination;
   check(mine.account==4&&mine.id==4&&PermissionRequest.requests==0,"private QR account/permission");
   qr.tap(1);AlertDialog dialog=(AlertDialog)h.dialog;EditTextBoldCursor field=NebulaFormUi.field;
   check(!field.save&&field.text.isEmpty()&&PermissionRequest.requests==0,"blank and private");
   for(String bad:new String[]{"   ","я".repeat(257),"x".repeat(513),"error"}){
    field.error=null;field.text=bad;dialog.button.performClick();
    check(field.error!=null&&h.dialog==dialog&&dialog.visible,"invalid or truncated input");
   }
   field.text="Пример 🌌";field.done.onAction(field,EditorInfo.IME_ACTION_DONE,null);
   check(!dialog.visible&&field.text.equals(((QRCodeBottomSheet)h.dialog).payload),"local QR payload");
  }
  ItemOptions qr=ItemOptions.last;
  qr.tap(0);PermissionRequest.callback.accept(false);check(CameraScanActivity.count==0,"denied camera");
  qr.tap(0);h.account=5;PermissionRequest.allowed=true;PermissionRequest.callback.accept(true);
  check(CameraScanActivity.count==0,"changed account");
  h.account=4;PermissionRequest.allowed=false;qr.tap(0);PermissionRequest.allowed=true;PermissionRequest.callback.accept(true);
  check(CameraScanActivity.count==1,"granted camera");qr.tap(0);check(CameraScanActivity.count==2,"pregranted camera");
  CameraScanActivity.callback.didFindQr("file:///private");check(AlertsCreator.link==null,"unsafe URL");
  CameraScanActivity.callback.didFindQr("https://example.org");check("https://example.org".equals(AlertsCreator.link),"URL confirmation");
  h.owner=100;qr.tap(0);check(CameraScanActivity.count==2,"owner changed");
  h.owner=91;h.isFinished=true;h.destination=h.dialog=null;qr.tap(0);qr.tap(1);qr.tap(2);
  check(CameraScanActivity.count==2&&h.destination==null&&h.dialog==null,"detached host");
  System.out.println("Chat destinations, both QR anchors, local UTF-8, account, permission, and teardown checks passed");
 }
}
'''.replace('QR_SRC', embed('NebulaQrMenu.java','NebulaQrMenu')).replace('MAIN_SRC', embed('NebulaMainMenu.java','NebulaMainMenu'))

with tempfile.TemporaryDirectory(prefix='nebula-profile-qr-') as tmp:
    source = Path(tmp)/'QrCheck.java'
    source.write_text(fixture, encoding='utf-8')
    subprocess.run(['javac', '-encoding', 'UTF-8', '-d', tmp, str(source)], check=True)
    subprocess.run(['java', '-cp', tmp, 'QrCheck'], check=True)
