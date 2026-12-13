"""Share as image: run the colour and message choice of NebulaMessageImage, then check the sheet, the setting and the 0378 hooks."""
from pathlib import Path
import os, re, shutil, subprocess, sys, tempfile

root = Path(__file__).resolve().parents[1]
ui = root / 'platform/android/overlay/TMessagesProj/src/main/java/app/nebulagram/ui'
java_home = Path(os.environ.get('JAVA_HOME', 'C:/Program Files/Java/jdk-26.0.2'))
javac = shutil.which('javac') or str(java_home / 'bin/javac.exe')
java = shutil.which('java') or str(java_home / 'bin/java.exe')
source = (ui / 'NebulaMessageImage.java').read_text(encoding='utf-8')

def block(signature):
    start = source.index(signature)
    depth, i = 0, source.index('{', start)
    while True:
        if source[i] == '{': depth += 1
        elif source[i] == '}':
            depth -= 1
            if depth == 0: return source[start:i + 1]
        i += 1

day = source[source.index('    static final int[][] DAY'):source.index('};', source.index('static final int[][] DAY')) + 2]
pure = '\n'.join([day, 'static final int LIMIT = 10;', block('static int night('), block('static int[] colors('), block('static List<MessageObject> pick('), block('static List<Integer> kept('), block('static int[] stickerSize(')])
stubs = {
'android/graphics/Color.java': 'package android.graphics; public class Color {public static int red(int c){return (c>>16)&255;}public static int green(int c){return (c>>8)&255;}public static int blue(int c){return c&255;}public static int argb(int a,int r,int g,int b){return (a<<24)|(r<<16)|(g<<8)|b;}}',
'org/telegram/messenger/MessageObject.java': 'package org.telegram.messenger; public class MessageObject {public int id;public MessageObject(int i){id=i;} public static class GroupedMessages {public java.util.ArrayList<MessageObject> messages=new java.util.ArrayList<>();}}',
'Pure.java': 'import java.util.*; import android.graphics.Color; import org.telegram.messenger.MessageObject;\npublic class Pure {\n' + pure + '\n}',
'Check.java': r'''import java.util.*; import org.telegram.messenger.MessageObject;
public class Check {
 static int cases;
 static void check(boolean ok,String m){if(!ok)throw new AssertionError(m);cases++;}
 public static void main(String[] a){
  check(Pure.DAY.length==8,"eight backgrounds");
  int[] day=Pure.colors(0,false),night=Pure.colors(0,true);
  check(day[0]==Pure.DAY[0][0]&&night[0]!=day[0]&&(night[0]>>>24)==255,"night is an opaque darker copy");
  check(((night[0]>>16)&255)<((day[0]>>16)&255),"darker");
  check(Arrays.equals(Pure.colors(9,false),Pure.DAY[1])&&Arrays.equals(Pure.colors(-1,false),Pure.DAY[7]),"index wraps");
  int[] copy=Pure.colors(2,false);copy[0]=0;check(Pure.DAY[2][0]!=0,"callers cannot change the palette");
  MessageObject one=new MessageObject(1);
  check(Pure.pick(one,null).size()==1&&Pure.pick(null,null).isEmpty(),"single message");
  MessageObject.GroupedMessages album=new MessageObject.GroupedMessages();for(int i=0;i<14;i++)album.messages.add(new MessageObject(i));album.messages.add(2,null);
  List<MessageObject> picked=Pure.pick(one,album);
  check(picked.size()==10&&picked.get(0).id==0&&!picked.contains(null),"album, at most ten, no gaps");
  check(Pure.pick(one,new MessageObject.GroupedMessages()).get(0)==one,"empty album falls back to the message");
  Set<Integer> none=new HashSet<>();check(Pure.kept(3,none).equals(Arrays.asList(0,1,2)),"all kept");
  Set<Integer> skip=new HashSet<>(Arrays.asList(1));check(Pure.kept(3,skip).equals(Arrays.asList(0,2)),"one excluded");
  Set<Integer> all=new HashSet<>(Arrays.asList(0,1,2));check(Pure.kept(3,all).equals(Arrays.asList(0)),"never an empty picture");
  check(Arrays.equals(Pure.stickerSize(1000,400),new int[]{512,205})&&Arrays.equals(Pure.stickerSize(300,600),new int[]{256,512})&&Arrays.equals(Pure.stickerSize(0,5),new int[]{0,0}),"sticker 512 px on the long side");
  System.out.println("Message image: "+cases+" cases passed");
 }
}
'''}

# Exercise the exact same privacy predicates for single-message and bulk exports.
stubs['android/util/SparseArray.java'] = """
package android.util;
public class SparseArray<T> extends java.util.ArrayList<T> {
    public T valueAt(int i) { return get(i); }
}
"""
stubs['org/telegram/messenger/UserObject.java'] = """
package org.telegram.messenger;
public class UserObject { public static long VERIFY = 777000; }
"""
stubs['QuotePrivacy.java'] = """
import java.util.*;
import android.util.SparseArray;
class QuotePrivacy {
    static boolean active = true;
    static final int LIMIT = 10;
    static boolean enabled() { return active; }
    static class NebulaMessagePreferences {
        static boolean header = true;
        static boolean enabled(String key, boolean fallback) { return key.equals("quote_header") && header; }
    }
    static class NebulaProtectedCopies {
        static boolean denied;
        static boolean isProtected(int account, MessageObject message) { return denied; }
    }
    static class ChatActivity {
        boolean encrypted, protectedPeer;
        long dialog = 42;
        Object getCurrentEncryptedChat() { return encrypted ? this : null; }
        int getCurrentAccount() { return 0; }
        boolean isPeerNoForwards() { return protectedPeer; }
        long getDialogId() { return dialog; }
    }
    static class MessageObject {
        static final int TYPE_PAID_MEDIA = 30;
        long dialog = 42;
        int id = 1, type;
        boolean ephemeral, secret, sponsored, noforwards, canForward = true;
        MessageObject messageOwner = this;
        boolean isEphemeral() { return ephemeral; }
        boolean isSecretMedia() { return secret; }
        boolean isSponsored() { return sponsored; }
        boolean canForwardMessage() { return canForward; }
        long getDialogId() { return dialog; }
        int getId() { return id; }
    }
""" + block('public static boolean allowed(') + block('private static boolean canRender(') + block('public static boolean headerAvailable(') + """
    static void expect(boolean b) { if (!b) throw new AssertionError("privacy gate"); }
    @SuppressWarnings("unchecked")
    public static void main(String[] args) {
        ChatActivity c = new ChatActivity();
        SparseArray<MessageObject>[] s = new SparseArray[]{new SparseArray<>(),new SparseArray<>()};
        expect(!headerAvailable(c, s));
        for (int i=0; i<10; i++) s[0].add(new MessageObject());
        expect(headerAvailable(c,s) && canRender(c,s[0]));
        NebulaProtectedCopies.denied=true;
        expect(!headerAvailable(c,s) && !canRender(c,s[0]));
        NebulaProtectedCopies.denied=false;
        s[0].add(new MessageObject()); expect(!headerAvailable(c,s) && !canRender(c,s[0])); s[0].remove(10);
        s[1].add(new MessageObject()); expect(!headerAvailable(c,s)); s[1].clear();
        active=false; expect(!headerAvailable(c,s) && !canRender(c,s[0])); active=true;
        NebulaMessagePreferences.header=false; expect(!headerAvailable(c,s)); NebulaMessagePreferences.header=true;
        c.encrypted=true; expect(!headerAvailable(c,s)); c.encrypted=false;
        c.protectedPeer=true; expect(!canRender(c,s[0])); c.protectedPeer=false;
        MessageObject m=s[0].get(7);
        m.ephemeral=true; expect(!headerAvailable(c,s)); m.ephemeral=false;
        m.secret=true; expect(!canRender(c,s[0])); m.secret=false;
        m.noforwards=true; expect(!canRender(c,s[0])); m.noforwards=false;
        m.sponsored=true; expect(!headerAvailable(c,s)); m.sponsored=false;
        m.type=30; expect(!canRender(c,s[0])); m.type=0;
        m.canForward=false; expect(!headerAvailable(c,s)); m.canForward=true;
        m.dialog=43; expect(!canRender(c,s[0])); m.dialog=42;
        m.id=0; expect(!canRender(c,s[0])); m.id=1;
        m.messageOwner=null; expect(!headerAvailable(c,s));
        System.out.println("Quote privacy: 17 checks passed");
    }
}
"""

with tempfile.TemporaryDirectory(prefix='nebula-message-image-') as work:
    work = Path(work)
    for name, text in stubs.items():
        path = work / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(text.encode('utf-8'))
    subprocess.run([javac, '-encoding', 'UTF-8', '-d', str(work), *map(str, work.rglob('*.java'))], check=True)
    subprocess.run([java, '-cp', str(work), 'Check'], check=True)
    subprocess.run([java, '-cp', str(work), 'QuotePrivacy'], check=True)

assert 'KEY = "share_beautifully"' in source and 'NebulaMessagePreferences.enabled(KEY, false)' in source
assert 'OPTION = 7931' in source
# The chat's own MessageObject is never handed to the preview cell.
assert 'TLRPC.Message owner = original.messageOwner;' in source and 'MessageObject copy = new MessageObject(account, owner, true, true);' in source and 'cell.setMessageObject(copy,' in source
for part in ['TLRPC.Message.TLdeserialize(in, in.readInt32(false), false)', 'new TLRPC.TL_messageEntitySpoiler()', 'cell.nebulaHideTime = hideTime;',
             'if (hideText) {', 'TLRPC.Message detached = detached(owner);', '"image/webp"', 'Bitmap.CompressFormat.WEBP_LOSSY', 'SendMessagesHelper.prepareSendingDocument(',
             'NebulaText.text("Скрыть текст", "Hide text")', 'NebulaText.text("Скрыть время", "Hide time")', 'NebulaText.text("Отправить стикером", "Send as sticker")', 'NebulaText.text("Отправить файлом", "Send as file")',
             'new DarkThemeResourceProvider()', 'SendMessagesHelper.prepareSendingPhoto(', 'MediaController.saveFile(', 'FileProvider.getUriForFile(', 'bitmap.recycle()',
             'NebulaText.text("Поделиться красиво", "Share it beautifully")', 'NebulaText.text("Отправить в этот чат", "Send to this chat")']:
    assert part in source, part
# A failed detached copy must never export unredacted content.
details = (ui / 'NebulaChatDetails.java').read_text(encoding='utf-8')
for key in ('quote_wallpaper','quote_time','quote_views','quote_author','quote_reactions','quote_media','quote_text','quote_header','quote_names','quote_avatars','quote_sender','quote_soft_mask'):
    assert key in details and key in source, key
rebuild = block('private void rebuild()')
assert rebuild.index('TLRPC.Message detached = detached(owner)') < rebuild.index('renderBlocked = true;') < rebuild.index('owner = detached;') < rebuild.index('owner.reactions = null;')
assert 'if (renderBlocked) return null;' in block('private File render(boolean sticker)')
section = (ui / 'NebulaSectionFragment.java').read_text(encoding='utf-8')
assert 'preference(context, R.drawable.msg_photos, NebulaMessageImage.KEY, false,' in section and '"Поделиться картинкой", "Share as image"' in section
assert '0382-share-image-hide-time.patch' in (root / 'patches/android/HOOKS.md').read_text(encoding='utf-8')
assert '0378-share-message-as-image.patch' in (root / 'patches/android/HOOKS.md').read_text(encoding='utf-8')
if len(sys.argv) > 1:
    chat = (Path(sys.argv[1]) / 'TMessagesProj/src/main/java/org/telegram/ui/ChatActivity.java').read_text(encoding='utf-8')
    assert 'if (!noforwards && !isEphemeral && message.type != MessageObject.TYPE_PAID_MEDIA && app.nebulagram.ui.NebulaMessageImage.enabled()' in chat
    assert '&& app.nebulagram.ui.NebulaMessageImage.allowed(this, message)) {' in chat
    assert 'NebulaMessageImage.showSelection(ChatActivity.this, selectedMessagesIds);' in chat
    assert 'chatMode != MODE_SCHEDULED && currentEncryptedChat == null' in chat
    assert 'if (!canRender(chat, source)) return null;' in block('private File render(boolean sticker)')
    assert 'if (hideAvatars || peer == null)' in block('private View senderHeader(')
    assert 'if (!hideNames && peer instanceof TLRPC.User)' in block('private View senderHeader(')
    assert 'owner.fwd_from = null;' in rebuild and 'if (hideAuthor || hideNames)' in rebuild
    assert 'options.add(app.nebulagram.ui.NebulaMessageImage.OPTION);' in chat
    assert 'case app.nebulagram.ui.NebulaMessageImage.OPTION:\n                app.nebulagram.ui.NebulaMessageImage.show(this, selectedObject, selectedObjectGroup);' in chat
    assert not re.search(r'case 7931\b|options\.add\(7931\)', chat), 'the option id is used once'
    cell = (Path(sys.argv[1]) / 'TMessagesProj/src/main/java/org/telegram/ui/Cells/ChatMessageCell.java').read_text(encoding='utf-8')
    assert 'public boolean nebulaHideTime;' in cell
    draw = cell[cell.index('public void drawTime(Canvas canvas, float alpha, boolean fromParent) {'):]
    assert draw.index('if (nebulaHideTime) return;') < draw.index('isAnyKindOfSticker()')
    assert 'public ChatMessageCell(Context context, int currentAccount, boolean canDrawBackgroundInParent, ChatMessageSharedResources sharedResources, Theme.ResourcesProvider resourcesProvider)' in cell
print('Message image: sheet, setting and 0378 hooks verified')
