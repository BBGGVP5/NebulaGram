#!/usr/bin/env python3
"""Offline regression checks. Optional arguments point at already patched upstream trees."""
from argparse import ArgumentParser
from pathlib import Path
import shutil
import subprocess as sp
from tempfile import TemporaryDirectory

ROOT = Path(__file__).resolve().parents[1]
android = ROOT / 'platform/android/overlay/TMessagesProj/src/main/java/app/nebulagram/ui'
ios = ROOT / 'platform/ios/overlay/submodules'
chat = ios / 'TelegramUI/Components/Chat'
reply = chat / 'ReplyAccessoryPanelNode/Sources'


def read(path):
    return path.read_text(encoding='utf-8')


def expect(text, *parts):
    for part in parts:
        if part not in text:
            raise AssertionError(part)


def verify_wiring():
    mobile = read(ROOT / 'patches/android/0442-media-reply-search.patch')
    apple = read(ROOT / 'patches/ios/0162-media-reply-search.patch')
    expect(mobile, 'replyingMessageObject == source', 'getDialogId() == dialog_id',
           'nebulaCanStamp(source)', 'source.isVoiceOnce()', 'source.isRoundOnce()',
           'loaded.getDialogId() == reply.getDialogId()', 'mergeGeneration == lastReqId',
           'nebulaMemberQuery', 'nebulaSearchFilters.showAuthor(name, false)')
    expect(apple, 'replyMessageSubject?.messageId == self.messageId', '!message.containsSecretMedia',
           'message.minAutoremoveOrClearTimeout != viewOnceTimeout',
           'fromId: peer.id, tags: search.nebulaType.tags', 'fromId == nil && tags == nil',
           'fromId != nil && fromInputPeer == nil', 'controller.searchState?.location == currentSearchState.location')
    expect(read(reply / 'NebulaReplyTimecode.swift'), 'self.interfaceInteraction?.insertText', 'self.timecodeEnabled')
    filters = read(android / 'NebulaSearchMediaFilters.java')
    scope = read(ios / 'ChatPresentationInterfaceState/Sources/NebulaSearchType.swift')
    expect(filters, 'SparseArray<SparseIntArray>', 'chats.delete(guid)', 'showAuthor(String name, boolean choosing)')
    expect(scope, 'nebulaMemberQuery: self.nebulaMemberQuery ?? self.query',
           'query: self.nebulaMemberQuery ?? query', 'nebulaType: self.nebulaType')
    for api, tag in [('PhotoVideo', 'photoOrVideo'), ('Document', 'file'), ('Url', 'webPage'),
                     ('Music', 'music'), ('RoundVoice', 'voiceOrInstantVideo'), ('Gif', 'gif')]:
        expect(filters, 'new TLRPC.TL_inputMessagesFilter' + api + '()')
        expect(scope, 'return .' + tag)
    print('Reply/seek guardrails; six corresponding search filters; member query isolation: OK')


def verify_android_tree(root):
    src = root / 'TMessagesProj/src/main/java/org/telegram'
    search = read(src / 'messenger/MediaDataController.java')
    markers = search.split('req.filter = app.nebulagram.ui.NebulaSearchMediaFilters.filter(currentAccount, guid);')
    if len(markers) != 3:
        raise AssertionError('Check both the main and migrated chat requests')
    for section in markers[:2]:
        expect(section.rsplit('new TLRPC.TL_messages_search()', 1)[-1],
               'req.from_id = MessagesController.getInputPeer(user)',
               'req.from_id = MessagesController.getInputPeer(chat)', 'req.top_msg_id', 'req.flags |= 1')
    expect(read(src / 'messenger/MessageObject.java'), 'replyMsg.isRoundVideo()', '"audio?" + seconds', '"video?" + seconds')
    activity = read(src / 'ui/ChatActivity.java')
    cell = read(src / 'ui/Cells/ChatMessageCell.java')
    expect(activity, 'mediaController.seekToProgress', 'openPhotoViewerForMessage(cell, messageObject)',
           'nebulaSearchFilters.bindAuthorPicker', 'options.contains(OPTION_REPLY)',
           'case OPTION_REPLY: {', 'showFieldPanelForReply(selectedObject);',
           'selectedObject == nebulaStampSource && nebulaCanReplyAtMoment(nebulaStampSource)',
           'nebulaStampCell.nebulaSelectedVoiceMoment(nebulaStampSource) == nebulaStampSeconds',
           'replyingMessageObject == nebulaStampSource',
           'return nebulaCanUseMessage(message) && !message.scheduled && message.isSent()',
           '!message.messageOwner.noforwards && !isPeerNoForwards()',
           'message.currentAccount == currentAccount', 'message.getDialogId() == dialog_id')
    moment_row = activity.split('if (nebulaStampSeconds >= 0) {', 1)[1].split('}', 1)[0]
    expect(moment_row, 'icons.add(index, R.drawable.menu_reply);', 'options.add(index, NEBULA_REPLY_AT_MOMENT);')
    assert (root / 'TMessagesProj/src/main/res/drawable/menu_reply.xml').is_file(), 'Pinned reply drawable does not exist'
    expect(cell, 'source == currentMessageObject && source == nebulaMomentSource',
           'if (currentMessageObject != messageObject) {\n                nebulaMomentSource = null;',
           'NebulaPlaybackStamp.fromSeek(', 'public void onSeekBarDrag(float progress)')
    assert all(removed not in activity for removed in ('nebulaTimecodeButton', 'nebulaInsertTimecode', 'nebulaCanStamp('))
    print('Contextual voice moment, protected native reply, recycled cell isolation and regular Reply: OK')
    print('Android pinned reply routing and both messages.search paths: OK')


def verify_ios_tree(root):
    modules = root / 'submodules'
    search = read(modules / 'TelegramCore/Sources/TelegramEngine/Messages/SearchMessages.swift')
    expect(search, 'if fromId != nil && fromInputPeer == nil', 'messageFilterForTagMask($0)')
    requests = [line for line in search.splitlines()
                if 'Api.functions.messages.search(' in line and 'fromId: fromInputPeer' in line and 'filter: filter' in line]
    if len(requests) < 2:
        raise AssertionError('Primary/migrated search wiring changed')
    expect(read(modules / 'TelegramUI/Sources/ChatControllerUpdateSearch.swift'),
           'fromId: nil, tags: search.nebulaType.tags', 'fromId: peer.id, tags: search.nebulaType.tags')
    expect(read(modules / 'TelegramUI/Sources/ChatController.swift'),
           'seekToTimecode: {', 'NavigateToMessageParams(timestamp: Double(timestamp)', 'OpenMessageParams(mode: .timecode(Double(timestamp)))')
    print('iOS pinned seek and server message filters: OK')


def stamps(target):
    test = target / 'StampCheck.java'
    test.write_text('''import app.nebulagram.ui.NebulaPlaybackStamp;
public class StampCheck {
    static void test(String raw, double duration, int expected) {
        if (NebulaPlaybackStamp.parse(raw, duration) != expected) throw new AssertionError(raw);
    }
    static void seek(double duration, float progress, int expected) {
        if (NebulaPlaybackStamp.fromSeek(duration, progress) != expected) throw new AssertionError(duration + ":" + progress);
    }
    public static void main(String[] args) {
        seek(60.0, 0f, 0); seek(60.0, .5f, 30); seek(60.0, 1f, 59);
        seek(60.5, 1f, 60); seek(0.3, 1f, 0); seek(360000.0, 1f, 359999);
        seek(360001.0, 1f, -1); seek(60.0, Float.NaN, -1); seek(60.0, Float.POSITIVE_INFINITY, -1);
        seek(60.0, -.2f, -1); seek(60.0, 1.1f, -1);
        seek(0, .5f, -1); seek(Double.NaN, .5f, -1); seek(Double.POSITIVE_INFINITY, .5f, -1);
        test("0:00", 1, 0); test("75", 76, 75); test("1:15", 76, 75); test("1:02:03", 4000, 3723);
        test("99:59:59", 360000, 359999); test("2:00", 120, -1); test("0", 0, -1);
        for (String invalid : new String[]{"", ":", "01:60", "1:2:03", "1:60:00", "-1", "3.14", "360000", "10:00:00:00", "999999999999999"}) {
            test(invalid, 1000000, -1);
        }
        for (int seconds = 0; seconds < 360000; seconds += 29) {
            test(NebulaPlaybackStamp.format(seconds), seconds + 1, seconds);
        }
    }
}''', encoding='utf-8')
    sp.run(['javac', '-encoding', 'UTF-8', '-d', str(target), str(test), str(android / 'NebulaPlaybackStamp.java')], check=True)
    sp.run(['java', '-cp', str(target), 'StampCheck'], check=True)
    print('Android timestamp format, duration boundaries, malformed inputs: OK')
    swift = shutil.which('swiftc')
    if swift:
        main = target / 'main.swift'
        main.write_text('''import Foundation
for value in stride(from: 0, to: 360000, by: 29) {
    precondition(NebulaPlaybackStamp.parse(NebulaPlaybackStamp.format(value), duration: Double(value + 1)) == value)
}
precondition(NebulaPlaybackStamp.parse("1:02:03", duration: 4000) == 3723)
precondition(NebulaPlaybackStamp.parse("2:00", duration: 120) == nil)
for s in ["", ":", "01:60", "1:2:03", "1:60:00", "-1", "3.14", "360000", "10:00:00:00", "999999999999999"] {
    precondition(NebulaPlaybackStamp.parse(s, duration: 1000000) == nil)
}''', encoding='utf-8')
        binary = target / 'stamp-swift'
        sp.run([swift, str(reply / 'NebulaPlaybackStamp.swift'), str(main), '-o', str(binary)], check=True)
        sp.run([binary], check=True)
        print('Swift timestamp cases: OK (Foundation only)')
    else:
        print('Swift runtime skipped: no swiftc')


if __name__ == '__main__':
    args = ArgumentParser()
    args.add_argument('--android', type=Path)
    args.add_argument('--ios', type=Path)
    options = args.parse_args()
    verify_wiring()
    with TemporaryDirectory() as out:
        stamps(Path(out))
    if options.android:
        verify_android_tree(options.android)
    if options.ios:
        verify_ios_tree(options.ios)
