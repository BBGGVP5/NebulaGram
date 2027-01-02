#!/usr/bin/env python3
"""Check the pinned iOS patch/overlay in a temporary tree, never reset the vendor.

--swift additionally parses native hooks (NOT a Telegram typecheck/build) and
compiles/runs the actual Bazel-side Foundation sources without SWIFT_PACKAGE.
"""
import argparse
import json
import re
import shutil
import subprocess
import sys
import tempfile
import time
from pathlib import Path
from check_onboarding import check as check_onboarding
from check_navigation_refresh import check as check_navigation_refresh
from check_profile_banner import check as check_profile_banner
from check_story_header import check as check_story_header
from check_draft_voice import check as check_draft_voice
from check_formatting_placement import check as check_formatting_placement
from check_formatting_selection import check as check_formatting_selection

ROOT = Path(__file__).resolve().parents[3]


def run(*args, **kwargs):
    # A partial clone may need a GitHub blob while reading an immutable source.
    # Retry only transient object-fetch errors; bad pins/paths still fail once.
    source_read = args[0] == 'git' and 'show' in args
    if not source_read:
        return subprocess.check_output(args, **kwargs)
    for attempt in range(3):
        try:
            return subprocess.check_output(args, **dict(kwargs, stderr=subprocess.PIPE))
        except subprocess.CalledProcessError as error:
            detail = error.stderr.decode('utf-8', errors='replace') if isinstance(error.stderr, bytes) else (error.stderr or '')
            if attempt < 2 and 'promisor remote' in detail and ('Failed to connect' in detail or 'Could not resolve host' in detail or 'RPC failed' in detail):
                print(f'Retrying interrupted pinned GitHub object fetch ({attempt + 1}/2)', flush=True)
                time.sleep(2)
                continue
            sys.stderr.write(detail)
            raise


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--tree', type=Path, default=ROOT / 'vendor/telegram-ios')
    parser.add_argument('--ref', default=None)
    parser.add_argument('--swift', action='store_true')
    args = parser.parse_args()
    tree = args.tree.resolve()
    subprocess.run([sys.executable, str(ROOT / 'platform/ios/tools/generate-overlay.py'), '--check'], check=True)
    subprocess.run([sys.executable, str(ROOT / 'platform/ios/tools/generate-badge-artwork.py'), '--check'], check=True)
    subprocess.run([sys.executable, str(ROOT / 'platform/ios/tools/generate-app-icons.py'), '--check'], check=True)
    subprocess.run([sys.executable, str(ROOT / 'platform/ios/tools/generate-primary-icon.py'), '--check'], check=True)
    entry = run('git', '-C', str(ROOT), 'ls-files', '--stage', '--', 'vendor/telegram-ios', text=True).split()
    if not entry or entry[0] != '160000':
        raise SystemExit('Missing pinned iOS gitlink')
    revision = args.ref or entry[1]
    if args.ref is None:
        actual = run('git', '-C', str(tree), 'rev-parse', 'HEAD', text=True).strip()
        if actual != revision:
            raise SystemExit(f'Upstream revision mismatch: expected {revision}, found {actual}')
    subprocess.run([sys.executable, str(ROOT / 'scripts/generate-settings-icons.py'), '--check'], check=True)
    subprocess.run([sys.executable, str(ROOT / 'scripts/generate-role-badges.py'), '--check'], check=True)
    subprocess.run([sys.executable, str(ROOT / 'scripts/generate-ios-icon-packs.py'), '--check'], check=True)
    patches = sorted((ROOT / 'patches/ios').glob('*.patch'))
    paths = set()
    for patch in patches:
        pairs = re.findall(r'^diff --git a/(\S+) b/(\S+)$', patch.read_text(encoding='utf-8'), re.M)
        if not pairs:
            raise SystemExit(f'Empty patch: {patch.name}')
        for a, b in pairs:
            if a != b or not (a.startswith('submodules/') or a in {'third-party/ZipArchive/PublicHeaders/ZipArchive/ZipArchive.h', 'third-party/ZipArchive/Sources/SSZipArchive.m', 'Telegram/NotificationService/Sources/NotificationService.swift', 'Telegram/NotificationService/BUILD', 'Telegram/BUILD', 'Telegram/WidgetKitWidget/TodayViewController.swift', 'Telegram/Telegram-iOS/Info.plist', 'Telegram/Telegram-iOS/AlternateIcons.plist', 'Telegram/Telegram-iOS/AlternateIcons-iPad.plist'}) or '..' in Path(a).parts or '\\' in a:
                raise SystemExit('Unexpected patch path: ' + a)
            paths.add(a)
    # The executable recording-send adapter must use the pinned payment API type,
    # including its unmodified upstream declaration.
    paths.add('submodules/TelegramUI/Sources/Chat/ChatControllerPaidMessage.swift')
    paths.add('submodules/TelegramCore/Sources/State/ManagedAutoremoveMessageOperations.swift')
    paths.add('submodules/TelegramCore/Sources/State/ProcessSecretChatIncomingDecryptedOperations.swift')
    with tempfile.TemporaryDirectory(prefix='nebula-ios-bootstrap-') as temporary:
        temp = Path(temporary)
        subprocess.run(['git', 'init', '--quiet', str(temp)], check=True)
        for path in paths:
            dest = temp / path
            dest.parent.mkdir(parents=True, exist_ok=True)
            dest.write_bytes(run('git', '-C', str(tree), 'show', revision + ':' + path))
        for patch in patches:
            subprocess.run(['git', '-C', str(temp), 'apply', '--whitespace=error', str(patch)], check=True)
        overlay = ROOT / 'platform/ios/overlay'
        # Telegram 13.1 restricts Postbox clients. Keep our two native consumers
        # explicitly allowed instead of disabling Bazel visibility checking.
        postbox_build = (temp / 'submodules/Postbox/BUILD').read_text(encoding='utf-8')
        clients = postbox_build.split('name = "clients",', 1)[1].split('    ],', 1)[0]
        for package in ('NebulaLinkUI', 'TelegramUI/Components/Chat/ChatMessageItem'):
            assert '"//submodules/' + package + '"' in clients, package
        assert '":clients"' in postbox_build
        account_context = (temp / 'submodules/AccountContext/Sources/AccountContext.swift').read_text(encoding='utf-8')
        assert 'import Postbox' in account_context
        assert 'func canTranscribeWithNebula(message: Message) -> Bool' in account_context
        for source in overlay.rglob('*'):
            if source.is_file():
                dest = temp / source.relative_to(overlay)
                if dest.exists():
                    raise SystemExit(f'Overlay unexpectedly replaces upstream file: {dest}')
                dest.parent.mkdir(parents=True, exist_ok=True)
                dest.write_bytes(source.read_bytes())
        media_root = temp / 'submodules/TelegramUI/Components/Chat'
        radial = temp / 'submodules/RadialStatusNode/Sources'
        progress_style = radial / 'NebulaMediaProgressStyle.swift'
        progress_source = progress_style.read_text(encoding='utf-8')
        assert re.findall(r'^    case (\w+)$', progress_source, re.M) == ['telegram', 'expressive', 'segments', 'orbit', 'wave']
        assert '?? .telegram' in progress_source
        spinner = (radial / 'RadialProgressContentNode.swift').read_text(encoding='utf-8')
        assert 'if parameters.nebulaStyle != .telegram' in spinner
        files = (media_root / 'ChatMessageInteractiveFileNode/Sources/ChatMessageInteractiveFileNode.swift').read_text(encoding='utf-8')
        media = (media_root / 'ChatMessageInteractiveMediaNode/Sources/ChatMessageInteractiveMediaNode.swift').read_text(encoding='utf-8')
        # EngineMedia is a wrapper, not a TelegramMediaFile. Parsing Swift alone cannot catch an invalid cast.
        picker_visibility = media.split('public func nebulaSetBubbleVisibility(', 1)[1].split('public var visibility:', 1)[0]
        assert 'self.media?._asMedia() as? TelegramMediaFile' in picker_visibility
        assert 'containsSecretMedia == false' in picker_visibility and '!file.isInstantVideo' in picker_visibility
        assert '!file.isVideoSticker' in picker_visibility and 'case .playing' in picker_visibility
        assert files.count('nebulaMediaProgress: true') == 2 and 'nebulaMediaProgress: !isPreview' in media
        picker = (temp / 'submodules/SettingsUI/Sources/NebulaMediaProgressPicker.swift').read_text(encoding='utf-8')
        assert 'style.draw(in: context' in picker and 'NebulaMediaProgressStyle.current = selected' in picker
        profile_actions = (temp / 'submodules/TelegramUI/Components/PeerInfo/PeerInfoScreen/Sources/PeerInfoHeaderButtonNode.swift').read_text(encoding='utf-8')
        assert 'width: scaledWidth, height: scaledDiameter' in profile_actions
        assert 'NebulaExpressive.wideProfileButtons' in profile_actions and ' : scaledDiameter' in profile_actions
        assert 'tintColor: .init(kind: .custom(style: .default, color: backgroundColor))' in profile_actions
        assert 'self.key == .message' not in profile_actions
        assert 'UIBezierPath(roundedRect: backgroundFrame, cornerRadius: radius)' in profile_actions
        assert 'NebulaPeerActionGeometry.circle(slot: size.width, titleY: titleY)' in profile_actions
        assert 'self.accessibilityLabel = text' in profile_actions and 'self.accessibilityTraits = .button' in profile_actions
        row_path = temp / 'submodules/TelegramUI/Components/PeerInfo/PeerInfoScreen/Sources/NebulaPeerActionGeometry.swift'
        row_geometry = row_path.read_text(encoding='utf-8')
        assert 'diameter: CGFloat = 54.0' in row_geometry and 'glassHeight: CGFloat = 80.0' in row_geometry
        assert 'min(slot - 2.0, titleY - 3.0)' in row_geometry
        peer_components = temp / 'submodules/TelegramUI/Components/PeerInfo'
        bio = (peer_components / 'PeerInfoScreen/Sources/ListItems/PeerInfoScreenLabeledValueItem.swift').read_text(encoding='utf-8')
        assert 'TextNodeCutout(bottomRight:' in bio and 'expandBackgroundNode' not in bio
        assert 'spoilerTextNode.cutout = self.textNode.cutout' in bio
        profile_gifts = (peer_components / 'PeerInfoVisualMediaPaneNode/Sources/GiftsListView.swift').read_text(encoding='utf-8')
        assert 'glassTile = self.tintsColors || self.nebulaGiftGlass' in profile_gifts
        assert 'glassBackground: glassTile' in profile_gifts and '!self.canSelect && preferences.profileStyle' in profile_gifts
        profile_header = (temp / 'submodules/TelegramUI/Components/PeerInfo/PeerInfoScreen/Sources/PeerInfoHeaderNode.swift').read_text(encoding='utf-8')
        profile_screen = (temp / 'submodules/TelegramUI/Components/PeerInfo/PeerInfoScreen/Sources/PeerInfoScreen.swift').read_text(encoding='utf-8')
        profile_menu = (temp / 'submodules/TelegramUI/Components/PeerInfo/PeerInfoScreen/Sources/PeerInfoScreenPerformButtonAction.swift').read_text(encoding='utf-8')
        assert 'NebulaSettingsStore.shared.profileStyle ? NebulaPeerActionGeometry.glassHeight : NebulaPeerActionGeometry.legacyHeight' in profile_header
        assert 'return 98.0 + self.nebulaActionRowHeight - NebulaPeerActionGeometry.legacyHeight' in profile_header
        assert 'minTitleFrame.origin.y -= 83.0 + expandedActionInset' in profile_header
        assert 'width: width - stripLeft - stripRight, count: buttonKeys.count' in profile_header
        assert 'CGSize(width: row.slot, height: actionRowHeight)' in profile_header
        assert 'buttonRightOrigin.x -= buttonSize.width + row.gap' in profile_header
        assert 'panelWithAvatarHeight += extraActionHeight' in profile_header
        assert 'bottomHeight: !buttonKeys.isEmpty ? 23.0 + actionRowHeight' in profile_header
        assert 'buttonKeys.removeAll(where: { $0 == .more })' in profile_header
        assert 'navigationSets.normal.right.append(.more)' in profile_screen
        assert 'profileMenuSourceView: strongSelf.navigationMenuSourceView(source)' in profile_screen
        assert 'profileMenuSourceView ?? self.headerNode.buttonNodes[.more]?.referenceNode.view' in profile_menu
        # Only the row with Clear in chat search reserves a 44-point action.
        def module_source(module, name):
            return (temp / 'submodules' / module / 'Sources' / (name + '.swift')).read_text(encoding='utf-8')
        history = module_source('ChatListUI', 'ChatListSearchListPaneNode')
        item = module_source('ContactsPeerItem', 'ContactsPeerItem')
        assert 'nebulaReadableInk(list.itemCheckColors.foregroundColor, on: list.itemAccentColor)' in item
        assert 'textColor: buttonInk' in item
        search = module_source('ChatListSearchItemHeader', 'ChatListSearchItemHeader')
        section_header = module_source('ListSectionHeaderNode', 'ListSectionHeaderNode')
        assert history.count('isRecentHistory: true') == 1
        assert 'isRecentHistory: true, actionTitle: strings.WebSearch_RecentSectionClear' in history
        assert 'clearRecentlySearchedPeers(sourceNode)' in history and 'useHeaderHeight: true' in history
        assert 'useHeaderHeight: Bool = false' in item and 'firstWithHeader ? item.headerTopInset : 0.0' in item
        assert 'useHeaderHeight ? (header?.height ?? 28.0) + 1.0 : 29.0' in item
        assert 'history ? 50.0 : 28.0' in search and 'history ? .recentHistory : type.id' in search
        assert 'type.id == .recentPeers && actionTitle != nil && action != nil' in search
        assert 'isRecentHistory ? title : title.uppercased()' in search
        assert 'self.theme.chatList.backgroundColor' in section_header
        assert 'self.theme.list.itemPrimaryTextColor' in section_header
        assert 'self.theme.list.itemAccentColor' in section_header
        assert 'available - hitWidth - gap' in section_header
        assert 'width: hitWidth, height: size.height' in section_header
        assert 'self.activateAction?(actionButton)' in section_header
        print('OK: profile action geometry and scoped recent-search header/clear callback')
        section = (temp / 'submodules/TelegramUI/Components/PeerInfo/PeerInfoScreen/Sources/PeerInfoScreenItemSectionContainerNode.swift').read_text(encoding='utf-8')
        assert 'insertSubview(glass, belowSubview: self.itemContainerNode.view)' in section
        assert 'UIAccessibility.isReduceTransparencyEnabled' in section
        assert 'UIAccessibility.isReduceMotionEnabled ? .immediate : transition' in section
        assert 'self.updateSectionClip(frame: backgroundFrame' in section
        # Coloured settings must not get opaque corner images from individual rows.
        assert 'bottomItem: bottomItem, hasCorners: false, transition: itemTransition)' in section
        assert 'self.backgroundNode.cornerRadius = radius' in section
        assert 'glass.update(size: backgroundFrame.size, cornerRadius: radius,' in section
        assert 'height: contentHeight, radius: radius)' in section
        assert 'self.itemContainerNode.clipsToBounds = true' in section
        assert 'height: frame.minY' in section and 'height: height - frame.maxY' in section
        if args.swift:
            # Exercise the actual radius calculation, including the default untinted settings page.
            geometry = section[section.index('let preferredRadius: CGFloat'):section.index('self.updateSectionClip(frame:')]
            fixture = temp / 'section-corners.swift'
            fixture.write_text('''import Foundation
func corner(_ hasCorners: Bool, _ inset: Bool, _ usesGlass: Bool, _ profileTint: Int?, _ width: CGFloat, _ height: CGFloat) -> CGFloat {
    let backgroundFrame = (width: width, height: height)
    ''' + geometry + '''return radius
}
precondition(corner(true, false, true, nil, 360, 140) == 22)
precondition(corner(true, true, true, nil, 360, 46) == 23)
precondition(corner(true, true, false, nil, 360, 140) == 30)
precondition(corner(true, false, true, 1, 360, 140) == 26)
precondition(corner(true, false, false, nil, 360, 140) == 26)
precondition(corner(false, false, false, nil, 360, 140) == 0)
precondition(corner(false, false, true, nil, 360, 140) == 22)
precondition(corner(true, true, true, nil, 36, 140) == 18)
precondition(corner(true, true, true, nil, 360, 0) == 0)
''', encoding='utf-8')
            subprocess.run(['swift', str(fixture)], check=True)
            print('OK: iOS settings and profile corners in nine layouts')
        assert 'profileTint.map' in section and 'color: surface.withAlphaComponent(opacity)' in section
        assert 'self.headerNode.nebulaUsesPeerArtwork ? page :' in profile_screen
        assert 'hasPhoto: nebulaHasPhoto && (bannerImage != nil || self.isAvatarExpanded)' in profile_header
        assert profile_screen.count('sideInsets.sectionLeft + sectionExtra') == 2
        assert profile_screen.count('sideInsets.sectionRight + sectionExtra') == 2
        gifts_cover = module_source('TelegramUI/Components/PeerInfo/PeerInfoCoverComponent', 'PeerInfoGiftsCoverComponent')
        assert 'let footprint = component.giftBubbles' in gifts_cover
        assert 'iconLayer.updateBubble(component.giftBubbles)' in gifts_cover
        assert 'giftBubbles: nebulaStore.profileStyle' in profile_header
        assert 'self.controller?.additionalSectionInset' in module_source('ItemListUI', 'ItemListControllerNode')
        assert 'controller?.additionalSectionInset = NebulaExpressive.iosSections' in module_source('SettingsUI', 'NebulaSettingsController')
        assert 'NebulaExpressive.iosSections = sender.isOn' in module_source('SettingsUI', 'NebulaExpressiveController')
        print('OK: inset settings, profile card masks and tints, profile backgrounds and gift bubbles', flush=True)
        for component in ('ChatMessageStickerItemNode', 'ChatMessageAnimatedStickerItemNode'):
            media_source = (media_root / component / 'Sources' / (component + '.swift')).read_text(encoding='utf-8')
            assert 'NebulaSettingsStore.shared.stickerPercent' in media_source
            assert 'NebulaSettingsStore.shared.emoji' in media_source
            assert 'NebulaMediaGeometry.boundedScale' in media_source
        media_source = (media_root / 'ChatMessageInteractiveMediaNode/Sources/ChatMessageInteractiveMediaNode.swift').read_text(encoding='utf-8')
        gif_hook = media_source.split('// Standalone GIFs only.', 1)[1].split('var statusSize', 1)[0]
        assert 'case .constrained = sizeCalculation, !isSecretMedia' in gif_hook
        assert 'file.isAnimated' in gif_hook and '!file.isSticker' in gif_hook
        assert '!file.isAnimatedSticker' in gif_hook and '!file.isVideoSticker' in gif_hook
        assert 'NebulaSettingsStore.shared.gifScale' in gif_hook
        folder = temp / 'submodules/TelegramUI/Components/ChatList/ChatListFilterTabContainerNode'
        tabs = (folder / 'Sources/ChatListFilterTabContainerNode.swift').read_text(encoding='utf-8')
        assert 'self.badgeContainerNode.isHidden = NebulaSettingsStore.shared.hideTabCounters' in tabs
        assert '|| self.badgeContainerNode.isHidden {' in tabs
        assert 'strings.VoiceOver_Chat_UnreadMessages(Int32(unreadCount))' in tabs
        assert 'self.unreadCount = unreadCount' in tabs
        assert 'self.nebulaSettingsObservation = NebulaSettingsStore.shared.observe { [weak self]' in tabs
        for build in [folder / 'BUILD', temp / 'submodules/SettingsUI/BUILD']:
            assert '"//submodules/NebulaSettingsContract:NebulaSettingsContract"' in build.read_text(encoding='utf-8')
        peer = temp / 'submodules/TelegramUI/Components/PeerInfo/PeerInfoScreen/Sources'
        header = (peer / 'PeerInfoHeaderNode.swift').read_text(encoding='utf-8')
        check_profile_banner(header, temp, args.swift)
        assert '"//submodules/NebulaSettingsContract:NebulaSettingsContract"' in (peer.parent / 'BUILD').read_text(encoding='utf-8')
        assert 'case .user = peer, threadData == nil' in header
        assert 'self.nebulaBadgeUserId == userId else { return }' in header
        assert 'nebulaTitleConstrainedSize.width - 19.0' in header
        assert 'let badgeSize: CGFloat = 16.0' in header
        assert 'let expandedBadgeSize: CGFloat = 14.0' in header
        assert 'TitleNodeStateRegular)?.view.addSubview(self.nebulaBadgeView)' in header
        assert 'TitleNodeStateExpanded)?.view.addSubview(self.nebulaExpandedBadgeView)' in header
        assert 'UITapGestureRecognizer(target: self, action: #selector(self.nebulaBadgeTapped))' in header
        assert header.index('super.init()', header.index('private let nebulaBadgeView')) < header.index('view.addGestureRecognizer(UITapGestureRecognizer(target: self, action: #selector(self.nebulaBadgeTapped)))')
        assert 'UIAccessibility.isReduceMotionEnabled' in header
        # The badge opens its sheet directly (Android NebulaBadgeSheet): artwork, meaning,
        # how to get it, every badge and a support button for donation badges.
        assert 'NebulaBadgeSheet.present(badge: badge, context: self.context' in header
        assert 'customUndoText' not in header and 'switch badge {' not in header
        badge_sheet = (peer / 'NebulaBadgeSheet.swift').read_text(encoding='utf-8')
        assert 'NebulaBadgeArtworkActionSheetItem(badge: badge)' in badge_sheet
        assert 'badge.howToGet(russian: russian)' in badge_sheet and 'NebulaBadge.displayOrder' in badge_sheet
        assert 'if badge.isDonation' in badge_sheet and 'nebulaSupportScreen(context: context)' in badge_sheet
        assert 'controller.present(sheet, in: .window(.root))' in badge_sheet
        details_artwork = (peer / 'NebulaBadgeArtworkActionSheetItem.swift').read_text(encoding='utf-8')
        assert 'NebulaProfileBadgeArtwork.image(for: badge)' in details_artwork
        assert 'UIAccessibility.isReduceMotionEnabled' in details_artwork
        # Split message menu, Cherrygram-style entrance and blurred bubbles (iOS 0122).
        menu = (temp / 'submodules/SettingsUI/Sources/NebulaMessageMenuPresentation.swift').read_text(encoding='utf-8')
        assert 'return split(result, enabled: prefs.split)' in menu and 'NebulaMessageMenuSplitRowItem(actions: rowActions)' in menu
        menus = (temp / 'submodules/TelegramUI/Sources/ChatInterfaceStateContextMenus.swift').read_text(encoding='utf-8')
        assert menus.count('ContextMenuActionItem(id: NebulaMessageMenuSplit.editIdentifier, text: chatPresentationInterfaceState.strings.Conversation_MessageDialogEdit') == 2
        extracted = (temp / 'submodules/TelegramUI/Components/ContextControllerImpl/Sources/ContextControllerExtractedPresentationNode.swift').read_text(encoding='utf-8')
        assert 'UserDefaults.standard.object(forKey: "nebula.messageMenu.cherryMotion") as? Bool ?? true' in extracted
        assert '!UIAccessibility.isReduceMotionEnabled' in extracted and 'from: (nebulaPop ? 0.72 : 0.01) as NSNumber' in extracted
        wallpaper = (temp / 'submodules/WallpaperBackgroundNode/Sources/WallpaperBackgroundNode.swift').read_text(encoding='utf-8')
        assert wallpaper.count('if nebulaBlurredBubbles() && !hasPlainWallpaper {') == 2
        assert 'case .incoming where nebulaBlur:' in wallpaper and 'case .outgoing where nebulaBlur:' in wallpaper
        assert 'if case .outgoing = self.bubbleType, !nebulaBlur {' in wallpaper
        assert '"nebula.messages.message_blur"' in wallpaper and '"nebula.messages.message_blur_tint"' in wallpaper
        ai_menu = (temp / 'submodules/TelegramUI/Sources/ChatInterfaceStateContextMenus.swift').read_text(encoding='utf-8')
        assert 'NebulaAiSettings.shared' in ai_menu
        assert 'NebulaAiEditorController(source: richSource' in ai_menu
        assert 'NebulaAiChatController(russian: russian, initialText: selectedText, action: .summarize, theme: chatPresentationInterfaceState.theme)' in ai_menu
        assert '!isCopyProtected && messages.count == 1' in ai_menu
        draft_menu = (temp / 'submodules/TelegramUI/Sources/ChatController.swift').read_text(encoding='utf-8')
        assert 'NebulaAiEditorController(source: original' in draft_menu and 'nebulaApplyRichDraft(source: original, result: value)' in draft_menu
        assert 'withUpdatedEffectiveInputState(ChatTextInputState(inputText: result))' in draft_menu
        assert 'effectiveInputState.inputText.isEqual(to: source) else { return }' in draft_menu
        assert 'composerVisible && !nebulaToolsVisible' in draft_menu
        assert 'NebulaToolsNavigationController(root: controller, onDismiss:' in draft_menu
        assert 'self?.nebulaApplyRichDraft(source: original, result: value)' in draft_menu
        assert 'NebulaToolsNavigationController(root: NebulaMessageToolsController' in ai_menu
        assert 'NebulaChatLockEditorController(account:' in draft_menu
        assert 'NebulaChatLockGate.attach(to: self' in draft_menu
        assert 'NebulaChatLockGate.seal(host: self)' in draft_menu
        avatar_menu = draft_menu.split('avatarNode.contextAction =', 1)[1].split('chatInfoButtonItem =', 1)[0]
        assert '.reference(ChatControllerContextReferenceContentSource(' in avatar_menu
        assert 'sourceView: avatarNode.contextMenuAnchorView()' in avatar_menu
        assert 'AvatarGalleryController(' not in avatar_menu
        avatar = (media_root / 'ChatAvatarNavigationNode/Sources/ChatAvatarNavigationNode.swift').read_text(encoding='utf-8')
        anchor = avatar.split('func contextMenuAnchorView()', 1)[1].split('public func setStatus', 1)[0]
        assert 'anchor.frame = self.avatarNode.frame' in anchor
        assert 'insertSubview(anchor, at: 0)' in anchor and 'anchor.morphsIntoContextMenu = true' in anchor
        web_app = (temp / 'submodules/WebUI/Sources/WebAppController.swift').read_text(encoding='utf-8')
        assert 'self.morePressed(view: self.moreBarButton.view, gesture: gesture)' in web_app
        assert 'self.controller?.morePressed(view: node.view, gesture: gesture)' in web_app
        assert 'self.sourceView.morphsIntoContextMenu = true' in web_app and 'sourcePath: outline' in web_app
        chat_list = (temp / 'submodules/Postbox/Sources/ChatListView.swift').read_text(encoding='utf-8')
        assert chat_list.count('peerSummaryIsThreadBased(peer, peer.associatedPeerId.flatMap { peers[$0] })') == 2
        history = (temp / 'submodules/Postbox/Sources/MessageHistoryTable.swift').read_text(encoding='utf-8')
        render = history.split('func renderMessage(_ message: IntermediateMessage', 1)[1].split('func renderMessagePeers', 1)[0]
        assert render.count('peerTable.get(PeerId(threadId))') == 1
        assert render.count('visitedMediaIds.insert(') == 2
        assert 'associatedMessageIds.append(contentsOf: attribute.associatedMessageIds)' in render
        assert 'where visitedMessageIds.insert(messageId).inserted' in history
        lock_store = (temp / 'submodules/NebulaSettingsContract/Sources/NebulaChatLocks.swift').read_text(encoding='utf-8')
        assert 'app.nebulagram.chatlocks' in lock_store and 'CCKeyDerivationPBKDF' in lock_store
        assert 'kSecAttrAccessibleWhenUnlockedThisDeviceOnly' in (temp / 'submodules/NebulaSettingsContract/Sources/NebulaAiSecrets.swift').read_text(encoding='utf-8')
        # All native icon placement code must survive the extra trailing badge.
        original_header = run('git', '-C', str(tree), 'show', revision + ':submodules/TelegramUI/Components/PeerInfo/PeerInfoScreen/Sources/PeerInfoHeaderNode.swift').decode('utf-8')
        native_start = original_header.index('        if let statusIconSize = self.statusIconSize,')
        native_end = original_header.index('        var titleFrame: CGRect', native_start)
        assert original_header[native_start:native_end] in header
        artwork = (peer / 'NebulaProfileBadgeArtwork.swift').read_text(encoding='utf-8')
        assert '.alwaysOriginal' in artwork and 'NebulaProfileBadgeImages.star' in artwork
        print('OK: native profile badge states, user scoping, existing status icons, exact branded artwork', flush=True)
        assert 'case nebulaGram' in (peer / 'PeerInfoScreen.swift').read_text(encoding='utf-8')
        assert 'interaction.openSettings(.nebulaGram)' in (peer / 'PeerInfoSettingsItems.swift').read_text(encoding='utf-8')
        assert 'push(nebulaSettingsController(context: self.context))' in (peer / 'PeerInfoScreenSettingsActions.swift').read_text(encoding='utf-8')
        controller = (temp / 'submodules/SettingsUI/Sources/NebulaSettingsController.swift').read_text(encoding='utf-8')
        assert '"Конфиденциальность"' not in controller and '"Privacy"' not in controller
        assert 'case .widePosts, .stories:' in controller and '.expressive(' in controller
        assert 'makeDefaultPresentationTheme(' not in controller
        assert 'presentationData.withUpdated(theme:' not in controller
        assert 'let data = ItemListPresentationData(presentationData)' in controller
        assert '.widePosts(ru ?' in controller and 'store.widePosts, !store.hasLoadError)' in controller
        bubble_path = temp / 'submodules/TelegramUI/Components/Chat/ChatMessageBubbleItemNode'
        bubble = (bubble_path / 'Sources/ChatMessageBubbleItemNode.swift').read_text(encoding='utf-8')
        assert 'allowFullWidth || (NebulaSettingsStore.shared.widePosts && isBroadcastPost && !isAd)' in bubble
        assert 'case .broadcast = channel.info' in bubble
        assert 'nebulaWidePostsObservation = NebulaSettingsStore.shared.observe' in bubble
        assert 'requestMessageUpdate(item.message.id, false, nil)' in bubble
        assert '//submodules/NebulaSettingsContract:NebulaSettingsContract' in (bubble_path / 'BUILD').read_text(encoding='utf-8')
        assert 'hideCounters, !store.hasLoadError)' in controller
        assert 'value: value, enabled: enabled' in controller
        assert 'ItemListSingleLineInputItem(' in controller and 'NebulaSettingsSearch.matches(query, in: title)' in controller
        settings_search = controller.index('        if searching {\n            let matches =')
        save_warning = controller.index('        if failed || store.hasLoadError {', settings_search)
        list_sort = controller.index('        entries.sort()', save_warning)
        assert settings_search < save_warning < list_sort
        assert 'entries[index] = .footer(footer + "\\n\\n" + warning)' in controller[save_warning:list_sort]
        assert 'entries.append(.footer(warning))' in controller[save_warning:list_sort]
        assert 'case .search: return 19' in controller and 'case .empty: return 20' in controller
        assert 'ItemListDisclosureItem(' in controller
        check_onboarding(temp, tree, revision, swift=args.swift)
        # All add-account routes must agree. Logout/deactivation used to retain
        # the upstream 3/4-account gate even after the profile limit was raised.
        account_paths = [
            'submodules/AccountUtils/Sources/AccountUtils.swift',
            'submodules/SettingsUI/Sources/LogoutOptionsController.swift',
            'submodules/SettingsUI/Sources/DeleteAccountOptionsController.swift',
            'submodules/SettingsUI/Sources/Search/SettingsSearchableItems.swift',
            'submodules/TelegramUI/Components/PeerInfo/PeerInfoScreen/Sources/PeerInfoScreenSettingsActions.swift',
        ]
        for account_path in account_paths:
            account_source = (temp / account_path).read_text(encoding='utf-8')
            assert 'maximumNumberOfAccounts' not in account_source, account_path
            assert 'maximumAvailableAccounts' not in account_source, account_path
            assert 'subject: .accounts' not in account_source, account_path
        for account_path in [account_paths[1], account_paths[2], account_paths[4]]:
            assert 'beginNewAuth(testingEnvironment: context.account.testingEnvironment)' in (temp / account_path).read_text(encoding='utf-8'), account_path
        print('OK: iOS account entrypoints have no count/Premium gate; native account persistence is unchanged')
        widget = (temp / 'Telegram/WidgetKitWidget/NebulaQuickActionsWidget.swift').read_text(encoding='utf-8')
        assert '.policy' not in widget or 'Timeline' in widget
        assert 'policy: .never' in widget and 'UserDefaults' not in widget and 'Postbox' not in widget
        assert 'NebulaQuickActionsWidget()' in (temp / 'Telegram/WidgetKitWidget/TodayViewController.swift').read_text(encoding='utf-8')
        routes = (temp / 'submodules/SettingsUI/Sources/NebulaQuickActions.swift').read_text(encoding='utf-8')
        assert 'route == "nebula/settings"' in routes and 'route == "nebula/link"' in routes
        assert 'tunnel.start' not in routes and 'NebulaDeletedArchive' not in routes
        handler = (temp / 'submodules/SettingsUI/Sources/Search/SettingsSearchableItems.swift').read_text(encoding='utf-8')
        assert 'if nebulaOpenQuickAction(context: context, path: path, navigationController: navigationController)' in handler
        app_build = (temp / 'Telegram/BUILD').read_text(encoding='utf-8')
        upstream_minimum = re.search(r'^minimum_os_version = "([0-9.]+)"', app_build, re.M)[1]
        integration_build = (temp / 'submodules/NebulaIntegrationChecks/BUILD').read_text(encoding='utf-8')
        assert 'minimum_os_version = "' + upstream_minimum + '"' in integration_build, 'integration deployment must match the upstream application'
        assert 'composer_icon_folders = ["NebulaGram"]' in app_build
        theme_defaults = (temp / 'submodules/TelegramUIPreferences/Sources/PresentationThemeSettings.swift').read_text(encoding='utf-8')
        assert 'day.index: PresentationThemeAccentColor(index: -1, baseColor: .blue, accentColor: 0x3C8DF0)' in theme_defaults
        assert 'night.index: PresentationThemeAccentColor(index: -1, baseColor: .blue, accentColor: 0xA8C7FA)' in theme_defaults
        chat_lock = (temp / 'submodules/SettingsUI/Sources/NebulaChatLockController.swift').read_text(encoding='utf-8')
        assert 'private let newCredential = UITextField()' in chat_lock and 'private let next = UITextField()' not in chat_lock
        picker_dir = temp / 'submodules/MediaPickerUI/Sources'
        picker = (picker_dir / 'MediaPickerScreen.swift').read_text(encoding='utf-8')
        assert 'case .assets(_, .default) where NebulaSettingsStore.shared.hideAttachCamera:\n                return .noCamera' in picker
        assert 'private let cameraCellSubject: MediaPickerCameraCellSubject' in picker
        assert 'self.cameraCellSubject = controller.subject.cameraCellSubject' in picker
        assert 'mode == .default && self.cameraCellSubject == .noCamera ? .single(nil)' in picker
        assert picker.count('mediaPickerRequestsCameraAccess(subject: self.cameraCellSubject)') == 2
        assert 'subject: self.cameraCellSubject,' in picker
        opened = picker.split('func openMedia(fetchResult:', 1)[1]
        assert opened.index('index >= 0, index < fetchResult.count') < opened.index('fetchResult[index]')
        item = (picker_dir / 'MediaPickerGridItem.swift').read_text(encoding='utf-8')
        rebound = item.split('if asset.localIdentifier == self.currentAsset?.localIdentifier {', 1)[1].split('return', 1)[0]
        assert 'self.currentAssetState = (fetchResult, index)' in rebound
        tapped = (picker_dir / 'MediaPickerMediaGridHost.swift').read_text(encoding='utf-8').split('private func tapped(index:', 1)[1]
        assert tapped.index('cell.identifier != asset.localIdentifier') < tapped.index('interaction.toggleSelection(')
        round_video = (temp / 'submodules/TelegramUI/Components/VideoMessageCameraScreen/Sources/VideoMessageCameraScreen.swift').read_text(encoding='utf-8')
        assert 'self.nebulaZoomSlider.onZoomChanged' in round_video
        assert (temp / 'submodules/TelegramUI/Components/VideoMessageCameraScreen/Sources/NebulaVideoZoomSlider.swift').is_file()
        primary_icon = temp / 'Telegram/Telegram-iOS/NebulaGram.icon'
        assert (primary_icon / 'icon.json').is_file()
        assert (primary_icon / 'Assets/NebulaMark.svg').is_file()
        assert 'NebulaAppShortcuts.swift' in app_build
        for variant in ('Blue', 'NewYear', 'Snowfall', 'Ocean', 'Aurora', 'Sunset', 'Graphite', 'Pearl', 'Ink', 'Paper',
                        'Mint', 'Lavender', 'Tangerine', 'Rose', 'Orbit', 'Blueprint', 'Nova', 'Monogram'):
            name = 'Nebula' + variant + 'Icon'
            assert '"' + name + '"' in app_build
            for suffix in ('', '-iPad'):
                icon_plist = (temp / ('Telegram/Telegram-iOS/AlternateIcons' + suffix + '.plist')).read_text(encoding='utf-8')
                assert '<key>' + name + '</key>' in icon_plist
            assert (temp / ('Telegram/Telegram-iOS/' + name + '.alticon/' + name + '@3x.png')).is_file()
        assert 'setAlternateIconName(name)' in (temp / 'submodules/SettingsUI/Sources/NebulaIconController.swift').read_text(encoding='utf-8')
        build_info = (temp / 'submodules/SettingsUI/Sources/NebulaBuildInfoController.swift').read_text(encoding='utf-8')
        assert revision in build_info and 'CFBundleShortVersionString' in build_info and 'CFBundleVersion' in build_info
        versions_raw = run('git', '-C', str(tree), 'show', revision + ':versions.json').decode('utf-8') if args.ref is not None else (tree / 'versions.json').read_text(encoding='utf-8')
        upstream_version = json.loads(versions_raw)['app']
        assert 'sourceVersion = "' + upstream_version + '"' in build_info
        assert 'arguments.openBuildInfo' in controller and 'arguments.openIcons' in controller
        swipe = (temp / 'submodules/TelegramUI/Sources/Chat/NebulaSwipeMessageActions.swift').read_text(encoding='utf-8')
        assert 'controllerInteraction?.canSetupReply(message)' in swipe
        selection = (temp / 'submodules/TelegramUI/Sources/Chat/NebulaSelectionActions.swift').read_text(encoding='utf-8')
        # The swipe entry point now delegates message and original-peer checks
        # to the same guard as selection and forwarding. Check both ends.
        readable = swipe.split('let readable = ', 1)[1].split('return NebulaSettingsStore.shared.swipeActions', 1)[0]
        for boundary in ('!message.media.contains(where: { $0 is TelegramMediaAction })',
                         '!presentationInterfaceState.copyProtectionEnabled', '!presentationInterfaceState.myCopyProtectionEnabled',
                         '!presentationInterfaceState.isNotAccessible', '&& nebulaExportableSource(message)', '!message.text.isEmpty'):
            assert boundary in readable, boundary
        exportable = selection.split('func nebulaExportableSource(', 1)[1].split('\n}', 1)[0]
        for boundary in ('guard !message.isCopyProtected(), !message.containsSecretMedia else { return false }',
                         'let id = message.id.peerId', 'Namespaces.Peer.CloudGroup', 'Namespaces.Peer.CloudChannel',
                         'guard let source = message.peers[id], !source.isCopyProtectionEnabled else { return false }'):
            assert boundary in exportable, boundary
        for boundary in ('message.adAttribute == nil', 'nebulaAvailableSwipeActions(value._asMessage()).contains(raw)',
                         'storeMessageTextInPasteboard(message.text, entities: entities)'):
            assert boundary in swipe, boundary
        for kind in ['ChatMessageBubbleItemNode', 'ChatMessageStickerItemNode', 'ChatMessageAnimatedStickerItemNode', 'ChatMessageInstantVideoItemNode']:
            node = (temp / f'submodules/TelegramUI/Components/Chat/{kind}/Sources/{kind}.swift').read_text(encoding='utf-8')
            assert 'if case .ended = recognizer.state, gestureRecognized' in node
            assert 'nebulaAvailableSwipeActions?(item.message)' in node and 'nebulaPerformSwipeAction?' in node
            assert 'updateNebulaAction(self.nebulaSwipeAction.rawValue)' in node
        peer_profile = (temp / 'submodules/TelegramUI/Components/PeerInfo/PeerInfoScreen/Sources/PeerInfoProfileItems.swift').read_text(encoding='utf-8')
        assert 'NebulaMessagePreferences.peerIdentifier' in peer_profile and 'UIPasteboard.general.string = identifier' in peer_profile
        account_context = (temp / 'submodules/TelegramUI/Sources/SharedAccountContext.swift').read_text(encoding='utf-8')
        assert 'disabledNotificationAccounts' in account_context and 'apsProductionUserIds' in account_context
        assert 'return ActionDisposable { NotificationCenter.default.removeObserver(observer) }' in account_context
        saved_menu = (temp / 'submodules/TelegramUI/Sources/ChatInterfaceStateContextMenus.swift').read_text(encoding='utf-8')
        assert 'message.id.peerId == context.account.peerId' in saved_menu and 'NebulaSavedTagsController(context: context, messageId: message.id.id)' in saved_menu
        assert '<string>NebulaGram</string>' in (temp / 'Telegram/Telegram-iOS/Info.plist').read_text(encoding='utf-8')
        app_build = (temp / 'Telegram/BUILD').read_text(encoding='utf-8')
        app_fragment = app_build.split('name = "TelegramInfoPlist",', 1)[1].split('ios_application(', 1)[0]
        assert '<key>CFBundleDisplayName</key>\n    <string>NebulaGram</string>' in app_fragment
        for name in ['NebulaLinkController.swift', 'NebulaSubscriptionsController.swift']:
            link_controller = (temp / 'submodules/NebulaLinkUI/Sources' / name).read_text(encoding='utf-8')
            assert 'refreshControl = UIRefreshControl()' in link_controller
            assert 'guard !busy else { refreshControl?.endRefreshing(); return }' in link_controller
            assert 'self.refreshControl?.endRefreshing()' in link_controller
        search_pane = (temp / 'submodules/ChatListUI/Sources/ChatListSearchListPaneNode.swift').read_text(encoding='utf-8')
        assert 'return nebulaLocalSearch(context: context, query: query, predicate: predicate)' in search_pane
        if args.swift:
            parser = search_pane[search_pane.index('private func nebulaSearchId('):search_pane.index('private func nebulaLocalSearch(')]
            source = temp / 'SearchIdTest.swift'
            source.write_text("import Foundation\n" + parser + """
precondition(nebulaSearchId("ID: 5 122 159 596") == 5122159596)
precondition(nebulaSearchId("id: 5 122 159 596") == 5122159596)
precondition(nebulaSearchId("-1001234567890") == -1001234567890)
for text in ["", "+123", "id: x", "1.0", "0", "001", "4503599627370496", "99999999999999999"] {
    precondition(nebulaSearchId(text) == nil)
}
""", encoding='utf-8')
            subprocess.run(['swift', str(source)], check=True)
        home_layout = (temp / 'submodules/ChatListUI/Sources/ChatListControllerNode.swift').read_text(encoding='utf-8')
        assert 'let styled = nebulaFolderTitle(' in home_layout
        assert 'mainInsets.bottom += self.nebulaBottomFoldersHeight' in home_layout
        assert 'self.toolbarData == nil && self.searchDisplayController == nil' in home_layout
        assert 'nebulaPanelStyle: NebulaSettingsStore.shared.folderPanelStyle' in home_layout
        bottom_strip = home_layout.split('if foldersAtBottom, let tabs {', 1)[1].split('if !foldersAtBottom', 1)[0]
        assert 'nebulaPanelStyle: NebulaExpressive.enabled ? 2 : NebulaSettingsStore.shared.folderPanelStyle' in bottom_strip
        admin_sheet = (temp / 'submodules/TelegramUI/Components/AdminUserActionsSheet/Sources/AdminUserActionsSheet.swift').read_text(encoding='utf-8')
        for items in ('subItems', 'optionsSectionItems'):
            assert 'displaySeparators: false' in admin_sheet.split('items: ' + items + ',', 1)[1].split(')', 1)[0]
        settings_items = (temp / 'submodules/TelegramUI/Components/PeerInfo/PeerInfoScreen/Sources/PeerInfoSettingsItems.swift').read_text(encoding='utf-8')
        assert 'PresentationResourcesSettings.money' not in settings_items
        assert 'PresentationResourcesSettings.contacts' not in settings_items
        assert 'NebulaSettingsStyle.icon(symbol: "wallet.pass", color: .systemBlue)' in settings_items
        assert 'NebulaSettingsStyle.icon(symbol: "person.2", color: .systemBlue)' in settings_items
        ios_style = module_source('SettingsUI', 'NebulaSettingsStyle')
        assert 'let material = NebulaExpressive.enabled' in ios_style
        assert 'NebulaExpressive.badgePath(rect)' in ios_style and 'NebulaExpressive.badgeColor(base, dark: dark)' in ios_style
        ios_link = (ROOT / 'platform/ios/overlay/submodules/NebulaLinkUI/Sources/NebulaLinkController.swift').read_text(encoding='utf-8')
        assert 'NebulaExpressive.badgePath(rect)' in ios_link and 'NebulaExpressive.badgeColor(color, dark: dark)' in ios_link
        ios_routing = (ROOT / 'platform/ios/overlay/submodules/NebulaLinkUI/Sources/NebulaRoutingController.swift').read_text(encoding='utf-8')
        ios_subs = (ROOT / 'platform/ios/overlay/submodules/NebulaLinkUI/Sources/NebulaSubscriptionsController.swift').read_text(encoding='utf-8')
        ios_chat_prefs = module_source('SettingsUI', 'NebulaChatPreferencesController')
        ios_fonts = module_source('SettingsUI', 'NebulaFontController')
        assert 'NebulaLinkController.badgeIcon(' in ios_routing and 'cell.imageView?.image = UIImage(systemName:' not in ios_routing
        assert 'NebulaLinkController.badgeIcon(' in ios_subs and 'cell.imageView?.image = UIImage(systemName:' not in ios_subs
        assert 'NebulaSettingsStyle.icon(symbol:' in ios_chat_prefs and 'cell.imageView?.image = UIImage(systemName:' not in ios_chat_prefs
        assert 'NebulaSettingsStyle.icon(symbol:' in ios_fonts and 'cell.imageView?.image = UIImage(systemName:' not in ios_fonts
        home_controller = (temp / 'submodules/ChatListUI/Sources/ChatListController.swift').read_text(encoding='utf-8')
        assert home_controller.count('.nebulaVisibleFolderTabs') == 2
        modern_tabs = (temp / 'submodules/TelegramUI/Components/HorizontalTabsComponent/Sources/HorizontalTabsComponent.swift').read_text(encoding='utf-8')
        assert 'let style = material ? 1 : component.nebulaPanelStyle' in modern_tabs
        assert 'self.nebulaSelection.isHidden = material ||' in modern_tabs and 'NebulaExpressive.tabSurface(' in modern_tabs
        assert 'AnyHashable("nebula.createFolder")' in modern_tabs and 'NebulaExpressive.enabled && !isEditing' in home_layout
        assert 'self.scrollView.superview !== scrollParent' in modern_tabs and 'self.nebulaSelection.isUserInteractionEnabled = false' in modern_tabs
        filter_counts = (temp / 'submodules/ChatListUI/Sources/TabBarChatListFilterController.swift').read_text(encoding='utf-8')
        assert 'unmutedOnly ? unmutedUnreadCount : count' in filter_counts
        assert 'ActionDisposable { observation.cancel() }' in filter_counts
        for action in ['reply', 'forward', 'copy', 'saveGallery', 'saveFiles', 'copyLink', 'report', 'translate', 'transcribe', 'sound', 'tools', 'checklist']:
            assert 'NebulaMessageMenuAction.' + action + '.identifier' in ai_menu
        assert 'NebulaMessageMenuPresentation.filter(actions)' in ai_menu
        preview = (temp / 'submodules/SettingsUI/Sources/NebulaPresentationPreviewController.swift').read_text(encoding='utf-8')
        assert 'NebulaMessageMenuPresentation.filter(actions)' in preview
        assert 'isExtractedToContextPreview' in preview
        assert 'forEachMessageInCurrentHistoryView' in selection and 'NebulaSelectionPolicy.addingLoaded' in selection
        assert 'actions.isCopyProtected' in selection and 'actions.options.contains(.forward)' in selection
        assert 'selectionState?.selectedIds == ids' in selection and 'storeMessageTextInPasteboard(text, entities: entities)' in selection
        assert 'deleteSelectedMessages(nil)' in selection and 'scrollToStartOfHistory()' in selection
        assert 'Go to beginning' in selection and 'Clear deleted messages' not in selection
        forward_source = (temp / 'submodules/TelegramUI/Sources/ChatControllerForwardMessages.swift').read_text(encoding='utf-8')
        assert 'nebulaPickerParams.nebulaForwardOptions = options' in forward_source
        assert forward_source.count('withUpdatedForwardOptionsState(options ??') == 2
        assert 'options.map { [ForwardOptionsMessageAttribute(' in forward_source
        picker_source = (temp / 'submodules/TelegramUI/Components/PeerSelectionController/Sources/PeerSelectionControllerNode.swift').read_text(encoding='utf-8')
        assert 'withUpdatedForwardOptionsState(nebulaForwardOptions)' in picker_source
        panel_source = (temp / 'submodules/TelegramUI/Components/Chat/ChatMessageSelectionInputPanelNode/Sources/ChatMessageSelectionInputPanelNode.swift').read_text(encoding='utf-8')
        assert 'if showWithoutAuthor { buttons.insert(' in panel_source
        assert 'NebulaMessagePreferences.shared.enabled("selection_without_author")' in panel_source
        emoji_source = (temp / 'submodules/SettingsUI/Sources/NebulaAnimatedSettingsEmoji.swift').read_text(encoding='utf-8')
        assert 'bounds.width > 0 && bounds.height > 0' in emoji_source
        assert 'updatePlayback()' in emoji_source[emoji_source.index('override func layoutSubviews'):emoji_source.index('@objc private func resumeApplication')]
        assert 'NebulaSettingsHero(symbol: "info.circle"' in build_info and 'UIApplication.shared.open(url)' in build_info
        assert 'arguments.openTransitions' in controller
        navigation_source = (temp / 'submodules/Display/Source/Navigation/NavigationController.swift').read_text(encoding='utf-8')
        assert 'NebulaSettingsStore.shared.transitionStyle == 1' in navigation_source
        assert 'NebulaSettingsStore.shared.transitionStyle == 2' in navigation_source
        assert 'UIAccessibility.isReduceMotionEnabled' in navigation_source
        assert '//submodules/NebulaSettingsContract:NebulaSettingsContract' in (temp / 'submodules/Display/BUILD').read_text(encoding='utf-8')
        # //Telegram:Lib and :WidgetExtensionLib are private to their own package
        # upstream; without the grant the integration check fails Bazel analysis.
        assert app_build.count('visibility = ["//submodules/NebulaIntegrationChecks:__pkg__"],') == 2
        integration = (temp / 'submodules/NebulaIntegrationChecks/BUILD').read_text(encoding='utf-8')
        for target in ['//Telegram:Lib', '//Telegram:WidgetExtensionLib', '//submodules/TelegramUI:TelegramUI']:
            assert target in integration

        # Navigation preferences retain Telegram's native bar, lens, search,
        # gestures and badges. The opt-in style must be confined to the item surfaces.
        native_tab_path = 'submodules/TelegramUI/Components/TabBarComponent/Sources/TabBarComponent.swift'
        native_tab = (temp / native_tab_path).read_text(encoding='utf-8')
        marker = '            self.backgroundContainer.nebulaPreservesNativeAppearance = true\n'
        assert native_tab.count(marker) == 1
        original_tab = run('git', '-C', str(tree), 'show', revision + ':' + native_tab_path).decode('utf-8')
        expected_tab = original_tab.replace('import Foundation\n', 'import Foundation\nimport NebulaSettingsContract\n', 1)
        expected_tab = expected_tab.replace('            self.addSubview(self.backgroundContainer)\n', '            self.addSubview(self.backgroundContainer)\n' + marker, 1)
        expected_tab = expected_tab.replace('            let availableSize = CGSize(width: isSystemLayout ? availableSize.width : min(500.0, availableSize.width), height: availableSize.height)\n',
            '            let preferredWidth = NebulaSettingsStore.shared.compactBottomBar ? max(160.0, CGFloat(component.items.count) * 72.0 + 8.0) : 500.0\n'
            '            let availableSize = CGSize(width: isSystemLayout ? availableSize.width : min(preferredWidth, availableSize.width), height: availableSize.height)\n', 1)
        expected_tab = expected_tab.replace('                alphaTransition.setAlpha(view: titleView, alpha: (component.isSearchActive || !component.showsTitle) ? 0.0 : 1.0)\n',
            '                alphaTransition.setAlpha(view: titleView, alpha: (component.isSearchActive || !component.showsTitle || !NebulaSettingsStore.shared.showTabLabels) ? 0.0 : 1.0)\n', 1)
        expected_tab = expected_tab.replace('            let tabsSize = itemsLayout.size\n',
            '            let tabsSize = itemsLayout.size\n            let material = NebulaExpressive.enabled\n            self.liquidLensView.isHidden = material\n', 1)
        layout, items = expected_tab.split('            let material = NebulaExpressive.enabled', 1)
        items = items.replace('isSelected: false,', 'isSelected: material && isItemSelected,', 1)
        items = items.replace('                    if itemComponentView.superview == nil {',
            '                    let itemHost: UIView = material ? self.contextGestureContainerView : self.liquidLensView.contentView\n                    if itemComponentView.superview !== itemHost {', 1)
        items = items.replace('self.liquidLensView.contentView.addSubview(itemComponentView)', 'itemHost.addSubview(itemComponentView)', 1)
        lens_line = next(line for line in items.splitlines() if 'self.liquidLensView.update(size: lensSize,' in line)
        items = items.replace(lens_line, '            if !material {\n    ' + lens_line + '\n            }', 1)
        expected_tab = layout + '            let material = NebulaExpressive.enabled' + items
        tab_style = '                    NebulaExpressive.styleTab(itemComponentView, selected: selectedItemComponentView, active: isItemSelected, edge: index == 0 || index == component.items.count - 1, height: itemFrame.height, base: component.theme.list.itemAccentColor, dark: component.theme.overallDarkAppearance)\n'
        tab_anchor = '                itemTransition.setBounds(view: selectedItemComponentView, bounds: CGRect(origin: CGPoint(), size: itemFrame.size))\n'
        assert native_tab == expected_tab.replace(tab_anchor, tab_anchor + tab_style, 1)
        assert native_tab.count(tab_style) == 1
        archive_actions = (temp / 'submodules/ChatListUI/Sources/ChatListController.swift').read_text(encoding='utf-8')
        archive_actions = archive_actions.split('private func nebulaDeleteArchive()', 1)[1].split('func openArchiveMoreMenu', 1)[0]
        guards = ['NebulaDeletionAuthentication.authorize', 'AlertScreen.Action(title: strings.Common_Delete',
                  'action == .commit', 'ids.intersection(latest)', 'removePeerChats(peerIds: Array(approved))']
        positions = [archive_actions.index(gate) for gate in guards]
        assert positions == sorted(positions) and 'deleteGloballyIfPossible: true' not in archive_actions
        assert '//submodules/NebulaSettingsContract:NebulaSettingsContract' in (temp / 'submodules/TelegramUI/Components/TabBarComponent/BUILD').read_text(encoding='utf-8')
        assert '//submodules/NebulaSettingsContract:NebulaSettingsContract' in (temp / 'submodules/TabBarUI/BUILD').read_text(encoding='utf-8')
        glass = (temp / 'submodules/TelegramUI/Components/GlassBackgroundComponent/Sources/GlassBackgroundComponent.swift').read_text(encoding='utf-8')
        assert 'let reduced = !self.nebulaInNativeContainer && NebulaGlassPolicy.reduced(' in glass
        assert 'while let view = ancestor' in glass and 'ancestor = view.superview' in glass
        assert 'public var nebulaPreservesNativeAppearance: Bool = false' in glass
        assert 'nebulaFallback.clipsToBounds = true' in glass
        root_controller = (temp / 'submodules/TelegramUI/Sources/TelegramRootController.swift').read_text(encoding='utf-8')
        assert 'controllers = nebulaOrderedControllers(controllers)' in root_controller
        assert 'pair.0 !== pair.1' in root_controller and '$0 === old' in root_controller
        for argument, key in [('showContacts', 'showContactsTab'), ('showProfile', 'showProfileTab'), ('showSettings', 'showSettingsTab')]:
            assert f'{argument}: store.{key}' in root_controller
        assert 'NebulaNavigationPolicy.visibleRootTabs(showContacts: store.showContactsTab' in root_controller
        for key in ['contacts', 'settings', 'profile']:
            assert f'if visible.contains("{key}"),' in root_controller
        assert 'self?.nebulaScheduleRootRefresh()' in root_controller
        assert 'guard !self.nebulaNavigationRefreshScheduled else { return }' in root_controller
        assert 'tabBarController.nebulaRefreshControllers = { [weak self] in' in root_controller
        tab_controller = (temp / 'submodules/TabBarUI/Sources/TabBarController.swift').read_text(encoding='utf-8')
        assert 'self.nebulaRefreshControllers?()' in tab_controller
        profile_source = (peer / 'PeerInfoScreen.swift').read_text(encoding='utf-8')
        assert 'isMyProfileTab || !other.isEmpty' in profile_source or 'isMyProfileTab || !primaryAndOther.1.isEmpty' in profile_source
        assert 'animationName = isMyProfileTab || isAvatar || reduceMotion ? nil : "TabSettings"' in profile_source
        assert 'UIImage.SymbolConfiguration(pointSize: 28.0, weight: .regular)' in profile_source
        assert 'let selectedProfileIcon = accountTabBarAvatar?.1 ?? person?.withTintColor(presentationData.theme.rootController.tabBar.selectedTextColor, renderingMode: .alwaysOriginal)' in profile_source
        if args.swift:
            check_navigation_refresh(root_controller, temp)
        assert 'nebulaNavigationButton' in (temp / 'submodules/TabBarUI/Sources/TabBarContollerNode.swift').read_text(encoding='utf-8')
        assert root_controller.index('self.nebulaProfileController = profileController') < root_controller.index('controllers = nebulaOrderedControllers(controllers)')
        assert 'self.pushViewController(settings, animated: true)' in root_controller
        print('OK: native Telegram tab bar retains its lens, search, gestures and badges with live labels, compact width and native profile tab', flush=True)

        input_panel = (temp / 'submodules/TelegramUI/Components/Chat/ChatTextInputPanelNode/Sources/ChatTextInputPanelNode.swift').read_text(encoding='utf-8')
        check_formatting_placement(input_panel, args.swift)
        check_formatting_selection(args.swift)
        search_header = (temp / 'submodules/ListSectionHeaderNode/Sources/ListSectionHeaderNode.swift').read_text(encoding='utf-8')
        search_list = (temp / 'submodules/ChatListSearchItemHeader/Sources/ChatListSearchItemHeader.swift').read_text(encoding='utf-8')
        preferences = (temp / 'submodules/SettingsUI/Sources/NebulaSettingsController.swift').read_text(encoding='utf-8')
        assert 'self.height = history ? 50.0 : 28.0' in search_list
        assert 'if self.isRecentHistory, let button' in search_header
        assert 'self.actionPill?.cornerRadius = pillHeight * 0.5' in search_header
        assert 'pill.alpha = 0.0' in search_header and 'pill?.alpha = highlighted ? 1.0 : 0.0' in search_header
        assert 'self.actionButton?.accessibilityTraits = [.button]' in search_header
        assert 'self.actionButton?.accessibilityLabel = accessibilityLabel' in search_header
        assert 'let titleWidth = max(0.0, available - hitWidth - gap)' in search_header
        assert 'button.frame = CGRect(x: hitX, y: 0.0, width: hitWidth, height: size.height)' in search_header
        assert 'ItemListDisclosureItem(presentationData: controlData' in preferences
        assert preferences.count('ItemListSwitchItem(presentationData: controlData') >= 5
        print('OK: distinct recent-search action, full hit area and larger settings controls')
        particles_path = media_root / 'ChatTextInputPanelNode/Sources/NebulaComposerParticles.swift'
        particles = particles_path.read_text(encoding='utf-8')
        assert 'node.isInputFirstResponder' in input_panel and 'self.currentCaretRect(in: host)' in input_panel
        assert 'self.prepareNebulaEdit()' in input_panel.split('richTextInputNode.onTypingActivity =', 1)[1].split('richTextInputNode.inputHitTestSlop', 1)[0]
        assert 'self.prepareNebulaEdit()' in input_panel.split('public func chatInputTextNode(shouldChangeTextIn', 1)[1].split('private final func unquoteParagraph', 1)[0]
        assert 'input.isSecureTextEntry != true' in particles and 'input.markedTextRange == nil' in particles
        assert '!UIAccessibility.isReduceMotionEnabled' in particles and 'editor.isDescendant(of: host)' in particles
        assert 'self.bursts.count >= 3' in particles and 'self.nebulaComposerParticles.stop()' in input_panel
        assert all(token not in particles for token in ('attributedText', 'insertText(', 'deleteBackward(', 'UserDefaults', 'snapshotView('))
        bubble_settings = module_source('SettingsUI', 'NebulaBubbleOutlineController')
        bubble_background = module_source('ChatMessageBackground', 'ChatMessageBackground')
        bubble_stroke = module_source('TelegramPresentationData', 'NebulaBubbleStroke')
        assert 'bubbleMaskForType(type, graphics: graphics)' in bubble_background
        assert 'self.nativeOutline = outlineImage' in bubble_background and 'NebulaBubbleOutline.changed' in bubble_background
        assert 'self.view.insertSubview(imageView, at: 0)' in bubble_background
        assert 'mask.capInsets' in bubble_stroke and 'ctx.clip(to: rect.offsetBy' in bubble_stroke
        assert 'nebulaBubbleStroke(' in bubble_settings and 'neighbors: .top(side: false)' in bubble_settings
        assert 'nebulaReadableInk(unreadBadgeActiveTextColor' in module_source('TelegramPresentationData', 'PresentationTheme')
        assert module_source('ChatListUI', 'ChatListSearchListPaneNode').count('NebulaPeerLookup.handle(query)') == 4
        message_controls = module_source('SettingsUI', 'NebulaMessageControlsController')
        assert 'NebulaBubbleOutlineController(context:' in message_controls
        assert 'NebulaMessageControlsController(context: context, profile: index == 21)' in preferences
        for key in ('typing_sparks', 'typing_dust', 'delete_dust'):
            assert message_controls.count('"' + key + '"') >= 3, key
        dust = (temp / 'submodules/TelegramUI/Sources/ChatHistoryListNode.swift').read_text(encoding='utf-8')
        assert 'self.context.engine.messages.synchronouslyIsMessageDeletedInteractively(ids: testIds)' in dust
        assert 'reduceMotion: UIAccessibility.isReduceMotionEnabled, allowsDust: self.allowDustEffect' in dust
        assert 'effect == .dissolve || effect == .collapse' in dust and 'if effect != .dust' in dust
        assert 'if keys[indexPath.row] == "delete_dust"' in message_controls and 'self.prefs.setDeletionEffect(effects[index])' in message_controls
        live_exit = dust.split('if effect == .dissolve || effect == .collapse', 1)[1].split('if effect != .dust', 1)[0]
        assert 'expiredMessageStableIds.contains(message.stableId)' in live_exit and 'existingStableIds.contains($0.0.stableId)' in live_exit
        assert 'nebulaExits.append { [weak itemNode]' in live_exit and 'NebulaBubbleExit.play(on: itemNode.view' in live_exit
        assert 'for play in nebulaExits { play() }' in dust and 'dustEffectLayer.addItem(' in dust
        exit_path = temp / 'submodules/TelegramUI/Sources/NebulaBubbleExit.swift'
        exit_view = exit_path.read_text(encoding='utf-8')
        assert '!UIAccessibility.isReduceMotionEnabled' in exit_view and 'if collapsing {' in exit_view
        assert 'CAKeyframeAnimation(keyPath: "opacity")' in exit_view and 'CABasicAnimation(keyPath: "transform")' in exit_view
        assert all(token not in live_exit + exit_view for token in ('makeContentSnapshot(', 'snapshotView(', 'UIGraphics', 'imageView', 'URLSession', 'DispatchQueue', '.anchorPoint =', '.isHidden ='))
        style = module_source('SettingsUI', 'NebulaSettingsStyle')
        assert 'controller.navigationItem.scrollEdgeAppearance = edge' in style
        assert 'cell.backgroundColor = fill.withAlphaComponent(1)' in style
        assert 'NebulaSettingsSelection' not in style and 'glassControl(search.' not in style
        assert 'systemStyle: .glass' not in module_source('SettingsUI', 'NebulaSettingsController')
        preview = module_source('SettingsUI', 'NebulaPresentationPreviewController')
        assert 'profile_from_avatar' in preview and 'NebulaProfileTransitionPreview' in preview
        origin = (temp / 'submodules/Display/Source/NebulaProfileOrigin.swift').read_text(encoding='utf-8')
        assert 'NebulaProfileOrigin.capture' not in (temp / 'submodules/TelegramUI/Sources/ChatController.swift').read_text(encoding='utf-8')
        assert 'nebulaNameOrigin(owner:' in (temp / 'submodules/TelegramUI/Sources/ChatController.swift').read_text(encoding='utf-8')
        assert 'UIAccessibility.isReduceMotionEnabled' in origin and 'weak var view' in origin
        assert 'avatarCornerFraction: self.nebulaAvatarFraction' in avatar and 'self.nebulaAvatarFraction' in anchor
        attach = module_source('AttachmentUI', 'AttachmentController')
        assert 'AttachmentContainer(presentationData: self.presentationData' in attach
        for position in ('sourceButtonFrame', 'targetButtonFrame'):
            assert f'attachmentButtonMorphContent(size: {position}.size, presentationData: self.presentationData)' in attach
        print('OK: edit particles and dust guards, avatar geometry, settings surfaces and attachment theme')
        assert 'let isExpandInputEnabled = self.enableRichTextInput' in input_panel
        assert 'let isTallPanel = actualTextFieldFrame.height >= 70.0' in input_panel
        assert input_panel.count('if !NebulaSettingsStore.shared.hideSendAs, let sendAsPeers = interfaceState.sendAsPeers') == 3
        assert 'self?.requestLayout()' in input_panel
        assert '//submodules/NebulaSettingsContract:NebulaSettingsContract' in (temp / 'submodules/TelegramUI/Components/Chat/ChatTextInputPanelNode/BUILD').read_text(encoding='utf-8')
        chat_title = (temp / 'submodules/TelegramUI/Components/ChatTitleView/Sources/ChatTitleView.swift').read_text(encoding='utf-8')
        assert chat_title.count('NebulaSettingsStore.shared.centeredChatHeader') >= 3
        assert 'self.requestUpdate?(.immediate)' in chat_title
        assert '//submodules/NebulaSettingsContract:NebulaSettingsContract' in (temp / 'submodules/TelegramUI/Components/ChatTitleView/BUILD').read_text(encoding='utf-8')
        assert 'self.interfaceInteraction?.openExpandedInput()' in input_panel
        chat = (temp / 'submodules/TelegramUI/Sources/ChatController.swift').read_text(encoding='utf-8')
        assert '!NebulaSettingsStore.shared.disableNextChannel && contentData.state.offerNextChannelToRead' in chat
        assert 'self.updateNextChannelToReadVisibility()' in chat
        assert 'self.updateChatPresentationInterfaceState(transition: .immediate, interactive: false, force: true)' in chat
        message_times = (temp / 'submodules/TelegramUI/Components/Chat/ChatMessageDateAndStatusNode/Sources/StringForMessageTimestampStatus.swift').read_text(encoding='utf-8')
        assert message_times.count('withSeconds: showSeconds') == 5
        assert '//submodules/NebulaSettingsContract:NebulaSettingsContract' in (temp / 'submodules/TelegramUI/Components/Chat/ChatMessageDateAndStatusNode/BUILD').read_text(encoding='utf-8')
        message_menu = (temp / 'submodules/TelegramUI/Sources/ChatInterfaceStateContextMenus.swift').read_text(encoding='utf-8')
        # Both regular and quick reply edits release the extracted content before focus.
        assert message_menu.count('c.dismiss(result: .dismissWithoutContent, completion: beginEditing)') == 2
        assert 'setupEditMessage(messages[0].id, { transition in' not in message_menu
        assert 'cornerConfiguration = .uniformCorners(radius: .fixed(radius))' in glass
        assert message_menu.count('chatPresentationInterfaceState.strings.baseLanguageCode.lowercased().hasPrefix("ru")') >= 2
        assert 'let russian = presentationData.strings.baseLanguageCode' not in message_menu
        assert chat.count('guard let chosenReaction = chosenReaction else {\n                        itemNode.openMessageContextMenu()') == 2
        assert 'if !canSendReactionsToChat(strongSelf.presentationInterfaceState)' in chat
        print('OK: native rich editor independent of AI; missing quick reaction opens native menu, permission checks retained', flush=True)

        assert not (temp / 'submodules/TelegramCore/Sources/State/NebulaDeletedCapture.swift').exists()
        for source in ['Sync/StateReplay+Messages.swift', 'ManagedAutoremoveMessageOperations.swift', 'ProcessSecretChatIncomingDecryptedOperations.swift']:
            assert 'NebulaDeleted' not in (temp / 'submodules/TelegramCore/Sources/State' / source).read_text(encoding="utf-8")
        choice = (temp / 'submodules/SettingsUI/Sources/NebulaChoiceController.swift').read_text(encoding='utf-8')
        assert 'cell.accessoryType = .none' in choice and 'cell.accessibilityTraits.insert(.selected)' in choice
        assert '.checkmark' not in choice and '.custom' in choice and 'withAlphaComponent(0.6)' in choice and '.automaticDimension' in choice
        assert 'NebulaGlassController(russian: ru,' in controller
        assert 'theme: context.sharedContext.currentPresentationData.with { $0 }.theme' in controller
        glass_preview = (temp / 'submodules/SettingsUI/Sources/NebulaGlassController.swift').read_text(encoding='utf-8')
        assert 'GlassBackgroundView(frame: .zero)' in glass_preview and 'glass.update(size:' in glass_preview
        assert '"ios_glass_tint"' in glass_preview and '"ios_glass_style"' in glass_preview
        assert 'if nebulaCustom || material { nativeView?.effect = nil }' in glass
        assert 'let nebulaCustom = !material' in glass and 'foregroundView?.isHidden = nebulaCustom || material' in glass
        assert 'nativeParamsView?.isHidden = nebulaCustom' not in glass  # Must keep labels/buttons visible.
        assert 'nebulaMaterialState != state' in glass  # No effect allocation on every pan frame.
        zoom = (temp / 'submodules/TelegramUI/Components/VideoMessageCameraScreen/Sources/NebulaVideoZoomSlider.swift').read_text(encoding='utf-8')
        assert 'device.neutralZoomFactor' not in zoom
        assert 'AVCaptureDevice.default' not in zoom and 'setRange(minimum:' in zoom
        camera = (temp / 'submodules/Camera/CameraLegacy/Sources/LegacyCamera.swift').read_text(encoding='utf-8')
        assert 'maximumDeviceFactor: Double(device.maxAvailableVideoZoomFactor)' in camera
        assert 'private let nebulaZoomLock = NSLock()' in camera
        print('OK: native deletion, choice sheets, live glass preview and public zoom API', flush=True)
        ai_chat = (temp / 'submodules/SettingsUI/Sources/NebulaAiChatController.swift').read_text(encoding='utf-8')
        ai_settings = (temp / 'submodules/SettingsUI/Sources/NebulaAiController.swift').read_text(encoding='utf-8')
        ai_home = (temp / 'submodules/ChatListUI/Sources/ChatListController.swift').read_text(encoding='utf-8')
        native_toolbar = (temp / 'submodules/TelegramUI/Components/ChatListHeaderComponent/Sources/ChatListNavigationBar.swift').read_text(encoding='utf-8')
        # 13.1.1 removed NavigationButtonComponent; header buttons are NavigationBarComponent's, tinted with the
        # navigation bar's button colour rather than the input panel's control colour we used to replace.
        assert not (temp / 'submodules/TelegramUI/Components/ChatListHeaderComponent/Sources/NavigationButtonComponent.swift').exists()
        native_bar = run('git', '-C', str(tree), 'show', revision + ':submodules/TelegramUI/Components/NavigationBarComponent/Sources/NavigationBarContentView.swift').decode('utf-8')
        assert 'panelControlColor' not in native_bar and 'color: theme.buttonColor' in native_bar
        assert 'private let nebulaHeaderGlass = GlassBackgroundView(frame: .zero)' in native_toolbar
        assert 'nebulaHeaderGlass.drawsMaterialBorder = false' in native_toolbar
        assert 'bottomLeft: NebulaExpressive.enabled ? 0 : 22.0, bottomRight: NebulaExpressive.enabled ? 0 : 22.0' in native_toolbar
        assert 'component.activeSearch?.isExternal != true' in native_toolbar
        assert 'nebulaHeaderSurface = component.activeSearch == nil ? .home : .search' in native_toolbar
        assert 'if !self.edgeEffectView.isHidden {' in native_toolbar
        assert 'component.activeSearch == nil' in native_toolbar
        assert 'if !NebulaBehaviorPreferences.shared.homeChatsTitle, NebulaSettingsStore.shared.folderTitle,' in ai_home
        assert '"Chat List/AddStoryIcon"' in ai_home and 'id: "compose"' in ai_home and 'id: "edit"' in ai_home
        story_header = (temp / 'submodules/TelegramUI/Components/ChatListHeaderComponent/Sources/ChatListHeaderComponent.swift').read_text(encoding='utf-8')
        story_list = (temp / 'submodules/TelegramUI/Components/Stories/StoryPeerListComponent/Sources/StoryPeerListComponent.swift').read_text(encoding='utf-8')
        story_item_path = 'submodules/TelegramUI/Components/Stories/StoryPeerListComponent/Sources/StoryPeerListItemComponent.swift'
        story_item = run('git', '-C', str(tree), 'show', revision + ':' + story_item_path).decode('utf-8')
        title_layout = run('git', '-C', str(tree), 'show', revision + ':submodules/TelegramUI/Components/Stories/StoryPeerListComponent/Sources/StoryPeerListTitleLayout.swift').decode('utf-8')
        check_story_header(story_header, story_list, story_item, title_layout, temp, args.swift)
        camera_picker = (temp / 'submodules/SettingsUI/Sources/NebulaRoundCameraController.swift').read_text(encoding='utf-8')
        recording = (temp / 'submodules/TelegramUI/Sources/Chat/ChatControllerMediaRecording.swift').read_text(encoding='utf-8')
        assert 'nebulaPresentRecordingCamera(from: self' in recording
        assert 'self?.requestVideoRecorder(initialFrontCamera: index == 0)' in recording
        assert 'controller.modalPresentationStyle = .overFullScreen' in camera_picker
        assert 'UIColor.black.withAlphaComponent(0.10)' in camera_picker
        assert 'currentInputPanelFrame()' in recording and 'inputFrame:' in recording
        assert 'guard !didChoose, !closing, view.window != nil' in camera_picker
        assert 'self.dismiss(animated: false) { if let index { action(index) } }' in camera_picker
        assert 'choices.axis = .vertical' in camera_picker and 'anchor.maxX' in camera_picker
        assert 'choices.distribution = .fillEqually' in camera_picker and 'layer.borderWidth' not in camera_picker
        print('OK: inline recording camera card retains facing, native input anchor, dimming and cancellation', flush=True)

        composer_frost = (media_root / 'ChatTextInputPanelNode/Sources/ChatTextInputPanelNode.swift').read_text(encoding='utf-8')
        assert 'updateAlpha(layer: self.nebulaInputFrost.layer' not in composer_frost
        assert 'self.nebulaInputFrost.alpha =' not in composer_frost
        assert composer_frost.count('addSubview(self.nebulaInputFrost)') == 1
        assert 'insertSubview(self.nebulaInputFrost' not in composer_frost
        assert 'let recordingSurface = mediaRecordingState != nil || interfaceState.interfaceState.mediaDraftState != nil' in composer_frost
        assert 'self.nebulaInputFrost.setInputLength(self.nebulaRecordingSurface ? 0 : self.nebulaLastLength)' in composer_frost
        navigation = temp / 'submodules/TelegramUI/Components/NavigationBarComponent/Sources'
        for file in ('NavigationBarBackButtonView.swift', 'NavigationBarComponent.swift'):
            assert 'GlassBackgroundView.nebulaBackBadge(' in (navigation / file).read_text(encoding='utf-8')
        assert re.search(r'if interfaceState\.interfaceState\.mediaDraftState != nil \{\s+audioRecordingItemsAlpha = 0\.0', composer_frost)
        assert re.search(r'if let mediaRecordingState \{\s+audioRecordingItemsAlpha = 0\.0', composer_frost)
        assert 'self.nebulaInputFrost.inputCornerRadius = nebulaFieldRadius' in composer_frost
        title_component = (media_root.parent / 'ChatTitleView/Sources/ChatTitleComponent.swift').read_text(encoding='utf-8')
        for key in ('floatingChatHeader', 'centeredChatHeader', 'adaptiveChatHeader'):
            assert '!material && NebulaSettingsStore.shared.' + key in title_component
        assert 'self.nebulaWasMaterial != material' in title_component
        assert 'let containerWidth = nebulaChatTitleWidth(' in title_component
        assert 'title: titleSize.width + titleLeftIconsWidth + titleRightIconsWidth' in title_component
        assert 'activityMeasureSubtitleNode' not in title_component
        assert 'availableSize.width - leadingWidth' in title_component
        assert 'host.addSubview(self.containerNode.view)' in avatar and avatar.count('self.addSubnode(self.containerNode)') == 2
        assert 'if self.nebulaShowsMenu { return self.nebulaMore }' in avatar
        assert 'avatar.nebulaShowsMenu, avatar.contextActionIsEnabled' in chat
        assert 'self.chatTitleView?.nebulaAvatarTapped' in chat
        assert '["centered_chat_header", "adaptive_chat_header", "floating_chat_header_v2"].contains(key)' in controller
        assert 'field.union(attachment).union(mic ?? .null)' in composer_frost
        assert 'mic: mediaActionButtonsHidden ? nil : mediaActionButtonsFrame' in composer_frost
        assert 'move.updateFrame(view: self.nebulaInputFrost, frame: frame)' in composer_frost
        assert 'self.nebulaMaterialField.removeFromSuperview()' in composer_frost
        assert 'NebulaExpressive.enabled && !isAgentLayout && !isRecording && !isDictating' in composer_frost
        chat_node = (temp / 'submodules/TelegramUI/Sources/ChatControllerNode.swift').read_text(encoding='utf-8')
        panels = (temp / 'submodules/TelegramUI/Components/HeaderPanelContainerComponent/Sources/HeaderPanelContainerComponent.swift').read_text(encoding='utf-8')
        assert 'self.backgroundView.isHidden = NebulaExpressive.enabled || !NebulaSettingsStore.shared.floatingChatHeader' in chat_title
        assert 'nebulaPanelStyle: materialChatBar ? 3 : 0' in chat_node
        assert 'let chatBackdrop = component.nebulaPanelStyle == 3' in panels
        assert 'belowSubview: self.floatingTopicsPanelContainer.view' in chat_node
        assert 'if self.historyNode.rotated && !isOverlay && !materialChatBar' in chat_node
        assert 'UIAccessibility.isReduceTransparencyEnabled' in chat_node
        assert 'backdrop.update(style: NebulaExpressive.chatBackdrop' in chat_node
        assert 'self.nebulaChatBackdrop = nil' in chat_node
        assert 'height: max(0.0, insets.top)' in chat_node
        assert 'headerPanelsComponentView.insertSubview(pin, at: 0)' in chat_node
        assert 'pin.layer.cornerRadius = min(16.0, frame.height * 0.5)' in chat_node
        assert 'materialChatBar ? 11.0 : 8.0' in chat_node
        assert 'headerPanelsSize != nil ? headerPanelSpacing : 8.0' in chat_node
        print('OK: live Material chat title, avatar, separate header and pin blur, context menu and composer layout', flush=True)
        print('OK: one continuous composer frost layer for text, voice, video and draft preview', flush=True)

        draft_preview = (temp / 'submodules/TelegramUI/Components/Chat/ChatRecordingPreviewInputPanelNode/Sources/ChatRecordingPreviewInputPanelNode.swift').read_text(encoding='utf-8')
        check_draft_voice(draft_preview, temp, args.swift)
        ai_root = (temp / 'submodules/TelegramUI/Sources/TelegramRootController.swift').read_text(encoding='utf-8')
        assert 'private lazy var composerHeight' in ai_chat
        assert ai_chat.index('composerHeight.isActive = true') < ai_chat.index('composer.delegate = self')
        assert 'NebulaSettingsStyle.glassControl(' not in ai_chat
        assert 'local ? NebulaAiService.localModelStatus' in ai_settings
        assert 'NebulaAiMarkdown.parse(raw)' in ai_chat and 'self.gate.accepts(id)' in ai_chat
        assert 'view.keyboardLayoutGuide.topAnchor' in ai_chat and 'work?.cancel()' in ai_chat
        assert 'homeShortcut' in ai_settings and 'Timer.scheduledTimer' in ai_settings
        assert 'nebulaStoryAvailability' in ai_home and 'NebulaAiSettings.openHomeChat' in ai_home
        assert 'NebulaAiChatController.presentSheet(from: self' in ai_root and 'host === self' in ai_root
        assert 'func move(_ gesture:' not in glass_preview
        print('OK: iOS chat lifecycle, Markdown, live local readiness and scoped home shortcut hooks', flush=True)

        peer_info = (temp / 'submodules/TelegramUI/Components/PeerInfo/PeerInfoScreen/Sources/PeerInfoScreen.swift').read_text(encoding='utf-8')
        peer_header = (temp / 'submodules/TelegramUI/Components/PeerInfo/PeerInfoScreen/Sources/PeerInfoHeaderNode.swift').read_text(encoding='utf-8')
        assert 'self.edgeEffectView.update(content: nebulaPaneColor ?? edgeBase' in peer_info
        assert 'self.headerEdgeEffectView.update(content: self.nebulaPageColor ?? presentationData.theme.list.plainBackgroundColor' in peer_header
        media_send = (temp / 'submodules/TelegramUI/Components/ChatMediaSend/Sources/ChatMediaSendMessages.swift').read_text(encoding='utf-8')
        media_single = (temp / 'submodules/TelegramUI/Components/ChatMediaSend/Sources/ChatMediaSendSingleItem.swift').read_text(encoding='utf-8')
        media_editor = (temp / 'submodules/TelegramUI/Components/ChatMediaEditorScreen/Sources/ChatMediaEditorScreen.swift').read_text(encoding='utf-8')
        media_video = (temp / 'submodules/TelegramUI/Components/ChatMediaEditorScreen/Sources/ChatMediaEditorScreenVideo.swift').read_text(encoding='utf-8')
        video_msg_overlay = (temp / 'submodules/TelegramUI/Components/ChatMediaEditorScreen/Sources/NebulaVideoMessageEditor.swift').read_text(encoding='utf-8')
        assert 'case .videoMessage:' in media_send and 'TGMediaVideoConversionPresetVideoMessage' in media_send
        assert 'isVideoMessage ? [.instantRoundVideo] : [.supportsStreaming]' in media_send
        assert 'if isAnimated && !isVideoMessage' in media_send
        assert 'if values.qualityPreset == .videoMessage' in media_send
        assert 'let isVideoMessage = values.qualityPreset == .videoMessage' in media_single
        assert 'NebulaVideoMessageEditorOverlayView' in media_editor and 'import ContextUI' in media_editor
        assert 'NebulaVideoMessageMath.clampTrimRange' in media_video
        assert 'Common_Send' not in video_msg_overlay and 'sendAccessibilityLabel' in video_msg_overlay
        print('OK: iOS profile full-page edge effects and send-as-video-message hooks verified', flush=True)

        print(f'OK: {len(patches)} ordered iOS patch(es), {len(paths)} upstream paths, overlay/hooks, pin {revision}', flush=True)
        # Run the production displacement function on the Mac runner, including rounded corners.
        ui_components = temp / 'submodules/TelegramUI/Components'
        mesh = (ui_components / 'MeshTransform/Sources/GenerateMesh.swift').read_text(encoding='utf-8')
        assert 'self.convexRim = bezier.convexRim' in mesh
        assert 'selectionOrigin: selectionFrame.origin, selectionSize: selectionFrame.size' in modern_tabs
        assert 'size.width += badgeSize.width -' not in modern_tabs
        assert 'subtitleCenter.y += subtitleOffset' not in profile_header
        assert 'strongSelf.videoNode === owner' in media and 'self.nebulaPendingDetach?.cancel()' in media
        assert 'if nativeLens || meshLens { nebulaSheen.isHidden = true }' in glass
        if args.swift:
            surface = glass[glass.index('public enum NebulaHeaderSurface'):glass.index('public var nebulaHeaderSurface:')]
            surface_test = temp / 'HeaderSurfaceCheck.swift'
            surface_test.write_text('import Foundation\n' + surface + '''
for i in 0...100 {
    let value = CGFloat(i) / 100
    let home = NebulaHeaderSurface.home.density(value)
    let search = NebulaHeaderSurface.search.density(value)
    precondition(NebulaHeaderSurface.none.density(value) == value)
    precondition(value <= home && home <= search && search <= 1)
    if i == 0 || i == 100 { precondition(search == value) }
}
''', encoding='utf-8')
            subprocess.run(['swift', str(surface_test)], check=True)
            start = title_component.index('private func nebulaChatTitleWidth(')
            title_width = title_component[start:title_component.index('\n}', start) + 2]
            title_test = temp / 'ChatTitleWidthCheck.swift'
            title_test.write_text('import Foundation\n' + title_width + '''
for available: CGFloat in [0, 22, 64, 144, 212, 400] {
    func width(_ title: CGFloat, _ subtitle: CGFloat, _ adaptive: Bool = true) -> CGFloat {
        return nebulaChatTitleWidth(available: available, title: title, subtitle: subtitle, inset: 14, adaptive: adaptive)
    }
    precondition(width(12, 0) == min(available, 64))
    precondition(width(55, 37) == min(available, 83))
    precondition(width(55, 96.2) == min(available, 125))
    precondition(width(155, 44) == min(available, 183))
    precondition(width(20, 440) == available)
    precondition(width(80, 60, false) == available)
}
''', encoding='utf-8')
            subprocess.run(['swift', str(title_test)], check=True)
            print('OK: chat title adapts to name, icons, status and available width')
            curve = mesh[mesh.index('private func a('):mesh.index('private struct GlassMeshCacheKey')]
            distance = mesh[mesh.index('public func roundedRectSDF'):mesh.index('/// Generates a glass mesh')]
            lens_test = temp / 'LensCheck.swift'
            lens_test.write_text('import Foundation\n' + curve + distance + '''
for radius: CGFloat in [4, 12, 19, 28, 48] {
    let band = min(17, radius * 0.72)
    for angle: CGFloat in [0, .pi / 4, .pi / 2] {
        let nx = cos(angle), ny = sin(angle)
        var previous: CGFloat = -1
        for step in 0...1000 {
            let d = band * CGFloat(step) / 1000
            let sample = computeDisplacement(x: radius - nx * (radius - d), y: radius - ny * (radius - d),
                width: 240, height: 110, cornerRadius: radius, edgeDistance: band, bezier: .nebulaLens)
            let offset = (nx * sample.dx + ny * sample.dy) * band * 0.46
            precondition(offset.isFinite && d + offset > previous && d + offset <= band + 0.00001)
            if step == 0 || step == 1000 { precondition(abs(offset) < 0.00001) }
            if step == 180 { precondition(offset > band * 0.45) }
            previous = d + offset
        }
    }
}
''', encoding='utf-8')
            subprocess.run(['swift', str(lens_test)], check=True)
            print('OK: glass rim samples monotone on straight edges and corners')
            for source in sorted(temp.rglob('*.swift')):
                subprocess.run(['swiftc', '-frontend', '-parse', str(source)], check=True)
            contract = sorted((temp / 'submodules/NebulaSettingsContract/Sources').glob('*.swift'))
            main_file = temp / 'main.swift'
            main_file.write_text('''import Foundation
let catalog = try SettingsCatalog.bundled()
precondition(catalog.settings.count == __CATALOG_COUNT__)
let suite = "NebulaBazelSmoke.\\(UUID().uuidString)"
let defaults = UserDefaults(suiteName: suite)!
defer { defaults.removePersistentDomain(forName: suite) }
let store = NebulaSettingsStore(defaults: defaults)
precondition(!store.hasLoadError && !store.hideTabCounters)
try store.set(.boolean(true), for: "hide_tab_counters")
precondition(NebulaSettingsStore(defaults: defaults).hideTabCounters)
precondition(NebulaSettingsSearch.matches("  СЧЕТЧИКИ  папок ", in: "Счётчики папок"))
precondition(NebulaSettingsSearch.matches("MODEL provider", in: "Provider, model and instructions"))
precondition(NebulaSettingsSearch.matches("", in: "Anything"))
precondition(!NebulaSettingsSearch.matches("glass contacts", in: "Contacts in bottom bar"))
precondition(!NebulaSettingsSearch.matches("Несуществующий параметр", in: "Папки чатов"))
for option in NebulaPlaybackLook.allCases {
    precondition(option.labels(false).count == option.labels(true).count)
    precondition(option.labels(true).indices.contains(option.value))
}
for width: CGFloat in [280, 320, 390, 430, 768] {
    for height: CGFloat in [375, 540, 667, 844, 1024] {
        let art = NebulaPlaybackLook.artworkHeight(width: width, height: height)
        precondition(art >= 0 && art < width && art <= max(0, height - 425))
    }
}
print("OK: embedded catalog and Bazel-side Foundation store compiled and ran")
for width: CGFloat in [320, 350, 375, 390, 430, 568, 812, 1024] {
    let margin = max(16, floor((width - 674) / 2))
    let safe: CGFloat = width >= 568 ? 59 : 0
    for count in 0...5 {
        let row = NebulaPeerActionGeometry(width: width, count: count, margin: margin, safe: safe, glass: true)
        precondition(row.slot.isFinite && row.slot >= 44 && row.inset >= safe)
        if count == 0 { continue }
        let total = 2 * row.inset + CGFloat(count) * row.slot + CGFloat(count - 1) * row.gap
        precondition(abs(total - width) < 0.001)
        let titleY = NebulaPeerActionGeometry.glassHeight - 16 - 7
        precondition(NebulaPeerActionGeometry.circle(slot: row.slot, titleY: titleY) == 54)
        let plain = NebulaPeerActionGeometry(width: width, count: count, margin: margin, safe: safe, glass: false)
        precondition(plain.gap == 8 && plain.inset == margin && NebulaPeerActionGeometry.legacyHeight == 58)
    }
}
let narrow = NebulaPeerActionGeometry(width: 320 - 58, count: 5, margin: 16, safe: 0, glass: true)
precondition(narrow.slot >= 44 && NebulaPeerActionGeometry.circle(slot: narrow.slot, titleY: 57) >= 44)
print("OK: 54pt peer actions, narrow/landscape fit and rectangular fallback")
'''.replace('__CATALOG_COUNT__', str(len(json.loads((ROOT / 'shared/settings/catalog.json').read_text(encoding='utf-8'))['settings']))), encoding='utf-8')
            executable = temp / 'smoke'
            search = temp / 'submodules/SettingsUI/Sources/NebulaSettingsSearch.swift'
            subprocess.run(['swiftc', '-swift-version', '5', '-warnings-as-errors', *map(str, contract), str(search), str(row_path), str(main_file), '-o', str(executable)], check=True)
            subprocess.run([str(executable)], check=True)
            # Real SDK typecheck for the UIKit-only transfer adapter. This is not
            # a mock of Telegram, nor a full SettingsUI/Telegram application build.
            sdk = run('xcrun', '--sdk', 'iphonesimulator', '--show-sdk-path', text=True).strip()
            app_bundle = temp / 'submodules/AppBundle'
            header_path = 'submodules/AppBundle/PublicHeaders/AppBundle/AppBundle.h'
            header = temp / header_path
            header.parent.mkdir(parents=True, exist_ok=True)
            header.write_bytes(run('git', '-C', str(tree), 'show', revision + ':' + header_path))
            subprocess.run(['xcrun', '--sdk', 'iphonesimulator', 'clang', '-fsyntax-only',
                            '-fobjc-arc', '-fmodules', '-Werror', '-target', 'arm64-apple-ios' + upstream_minimum + '-simulator',
                            '-isysroot', sdk, '-I', str(app_bundle / 'PublicHeaders'),
                            str(app_bundle / 'Sources/AppBundle/AppBundle.m')], check=True)
            icon_catalog = temp / 'IconPacks.xcassets'
            icon_catalog.mkdir()
            (icon_catalog / 'Contents.json').write_text('{"info":{"author":"xcode","version":1}}', encoding='utf-8')
            for asset in (temp / 'submodules/TelegramUI/Images.xcassets').glob('NebulaPack*.imageset'):
                shutil.copytree(asset, icon_catalog / asset.name)
            icon_output = temp / 'compiled-icons'
            icon_output.mkdir()
            subprocess.run(['xcrun', 'actool', '--compile', str(icon_output), '--platform', 'iphonesimulator',
                            '--minimum-deployment-target', upstream_minimum, '--target-device', 'iphone',
                            '--output-format', 'human-readable-text', str(icon_catalog)], check=True)
            ios_flags = ['-swift-version', '5', '-warnings-as-errors', '-sdk', sdk,
                         '-target', 'arm64-apple-ios' + upstream_minimum + '-simulator']
            subprocess.run(['swiftc', *ios_flags, '-typecheck',
                            str(temp / 'submodules/TelegramPresentationData/Sources/NebulaBubbleStroke.swift'),
                            str(ui_components / 'GlassBackgroundComponent/Sources/NebulaGlassMaterial.swift')], check=True)
            # Compile the actual composer hook against its declared UIView type.
            # Parsing alone cannot detect UIButton-only APIs used on that hook.
            composer = temp / 'submodules/TelegramUI/Components/Chat/ChatTextInputPanelNode/Sources/ChatTextInputPanelNode.swift'
            composer_text = composer.read_text(encoding='utf-8')
            hook_start = composer_text.index('        if let button = self.nebulaToolsButton {')
            hook_end = composer_text.index('{', hook_start) + 1
            depth = 1
            while depth:
                depth += (composer_text[hook_end] == '{') - (composer_text[hook_end] == '}')
                hook_end += 1
            hook = composer_text[hook_start:hook_end]
            composer_check = temp / 'ComposerUIKitCheck.swift'
            composer_check.write_text('''import UIKit
final class Background { let contentView = UIView() }
struct Transition {
    func updateFrame(layer: CALayer, frame: CGRect) { layer.frame = frame }
    func updateAlpha(layer: CALayer, alpha: CGFloat) { layer.opacity = Float(alpha) }
}
final class Composer {
    var nebulaToolsButton: UIView?
    var nebulaToolsWidth: CGFloat = 40
    let textInputContainerBackgroundView = Background()
    func layout(transition: Transition, nextButtonTopRight: inout CGPoint,
                minimalInputHeight: CGFloat, audioRecordingItemsAlpha: CGFloat) {
''' + hook + '''
    }
}
''', encoding='utf-8')
            subprocess.run(['swiftc', *ios_flags, '-typecheck', str(composer_check)], check=True)
            print('OK: actual composer layout hook typechecked as UIView against UIKit')
            subprocess.run(['swiftc', *ios_flags, '-emit-module', '-parse-as-library',
                            '-module-name', 'NebulaSettingsContract', *map(str, contract),
                            '-emit-module-path', str(temp / 'NebulaSettingsContract.swiftmodule')], check=True)
            subprocess.run(['swiftc', *ios_flags, '-typecheck', '-I', str(temp), str(temp / 'submodules/TelegramUI/Components/Chat/ChatTextInputPanelNode/Sources/NebulaArithmeticHint.swift')], check=True)
            transfer = temp / 'submodules/SettingsUI/Sources/NebulaSettingsFileTransfer.swift'
            subprocess.run(['swiftc', *ios_flags, '-typecheck', '-I', str(temp), str(transfer)], check=True)
            subprocess.run(['swiftc', *ios_flags, '-typecheck', '-I', str(temp),
                            str(peer / 'NebulaProfileBadgeArtwork.swift'),
                            str(peer / 'NebulaProfileBadgeImages.swift')], check=True)
            print('OK: profile badge artwork typechecked against the real iOS simulator SDK')
            settings_ui = temp / 'submodules/SettingsUI/Sources'
            # Palette adapter only; the real SettingsUI/Telegram theme linkage is
            # checked by the native build. UIKit APIs and deployment guards are real.
            theme_api = temp / 'CameraThemeAPI.swift'
            theme_api.write_text('''import UIKit
public struct PresentationThemeList {
 public var blocksBackgroundColor: UIColor = .systemBackground
 public var itemAccentColor: UIColor = .systemTeal
 public var itemPrimaryTextColor: UIColor = .label
 public var itemSecondaryTextColor: UIColor = .secondaryLabel
 public init() {}
}
public struct PresentationThemeChatList {
 public var backgroundColor: UIColor = .systemBackground
 public init() {}
}
public final class PresentationTheme {
 public var overallDarkAppearance = false
 public var list = PresentationThemeList()
 public var chatList = PresentationThemeChatList()
 public init() {}
}
''', encoding='utf-8')
            subprocess.run(['swiftc', *ios_flags, '-emit-module', '-parse-as-library',
                            '-module-name', 'TelegramPresentationData', str(theme_api),
                            str(temp / 'submodules/TelegramPresentationData/Sources/NebulaBubbleStroke.swift'),
                            '-emit-module-path', str(temp / 'TelegramPresentationData.swiftmodule')], check=True)
            subprocess.run(['swiftc', *ios_flags, '-typecheck', '-I', str(temp),
                            str(settings_ui / 'NebulaRoundCameraController.swift')], check=True)
            print('OK: actual recording camera controller typechecked against UIKit at the upstream iOS minimum')
            asdk_api = temp / 'PrivacyNodeAPI.swift'
            asdk_api.write_text('''import UIKit
public class ASDisplayNode: NSObject {
 public let view = UIView()
}
''', encoding='utf-8')
            subprocess.run(['swiftc', *ios_flags, '-emit-module', '-parse-as-library',
                            '-module-name', 'AsyncDisplayKit', str(asdk_api),
                            '-emit-module-path', str(temp / 'AsyncDisplayKit.swiftmodule')], check=True)
            subprocess.run(['swiftc', *ios_flags, '-typecheck', '-I', str(temp),
                            str(temp / 'submodules/ChatListUI/Sources/NebulaChatListPrivacy.swift')], check=True)
            print('OK: actual opaque chat-row mask and observation lifetime typechecked against UIKit')
            # Compile the slider against the same colour helpers as the full camera target.
            zoom_slider = temp / 'submodules/TelegramUI/Components/VideoMessageCameraScreen/Sources/NebulaVideoZoomSlider.swift'
            subprocess.run(['swiftc', *ios_flags, '-typecheck', '-I', str(temp), str(zoom_slider)], check=True)
            subprocess.run(['swiftc', *ios_flags, '-typecheck', str(particles_path)], check=True)
            subprocess.run(['swiftc', *ios_flags, '-typecheck', str(exit_path)], check=True)
            subprocess.run(['swiftc', *ios_flags, '-typecheck', '-I', str(temp),
                            str(settings_ui / 'NebulaActionGrid.swift')], check=True)
            subprocess.run(['swiftc', *ios_flags, '-typecheck',
                            str(settings_ui / 'NebulaToolsNavigationController.swift')], check=True)
            subprocess.run(['swiftc', *ios_flags, '-typecheck',
                            str(settings_ui / 'NebulaAiChatBubble.swift')], check=True)
            print('OK: selectable AI chat bubble typechecked against the real UIKit SDK')
            subprocess.run(['swiftc', *ios_flags, '-typecheck', '-I', str(temp),
                            str(temp / 'submodules/Display/Source/NebulaSwitchControl.swift'),
                            str(settings_ui / 'NebulaMaterialSlider.swift')], check=True)
            subprocess.run(['swiftc', *ios_flags, '-typecheck',
                            str(temp / 'submodules/Display/Source/NebulaAIOutline.swift')], check=True)
            subprocess.run(['swiftc', *ios_flags, '-typecheck', '-I', str(temp),
                            str(settings_ui / 'NebulaAiService.swift'), str(settings_ui / 'NebulaAiModelCatalog.swift'), str(settings_ui / 'NebulaAudioService.swift')], check=True)
            subprocess.run(['swiftc', *ios_flags, '-typecheck', '-I', str(temp),
                            str(settings_ui / 'NebulaLocalTranscription.swift')], check=True)
            print('OK: local Speech recognition and cancellation adapter typechecked against the real iOS SDK')
            # Check actual CoreMedia/AVFoundation decoder calls early. The shim
            # supplies only the pinned public SoftwareAudioSource signatures;
            # actual UniversalMediaPlayer linkage is checked by the native build.
            software_audio = temp / 'SoftwareAudioSourceAPI.swift'
            software_audio.write_text('import CoreMedia\npublic final class SoftwareAudioSource {\npublic init(path: String) {}\npublic var hasStream: Bool { true }\npublic func readSampleBuffer() -> CMSampleBuffer? { nil }\n}\n', encoding='utf-8')
            subprocess.run(['swiftc', *ios_flags, '-emit-module', '-parse-as-library',
                            '-module-name', 'UniversalMediaPlayer', str(software_audio),
                            '-emit-module-path', str(temp / 'UniversalMediaPlayer.swiftmodule')], check=True)
            subprocess.run(['swiftc', *ios_flags, '-typecheck', '-I', str(temp),
                            str(settings_ui / 'NebulaRecordingPCM.swift')], check=True)
            print('OK: production PCM decoder adapter typechecked against CoreMedia/AVFoundation and pinned media API signatures')
            subprocess.run(['swiftc', *ios_flags, '-typecheck', str(settings_ui / 'NebulaEditorSegments.swift')], check=True)
            subprocess.run(['swiftc', *ios_flags, '-typecheck', '-I', str(temp),
                            str(temp / 'submodules/NebulaBrowserCore/Sources/NebulaBrowserContentRules.swift')], check=True)
            subprocess.run(['swiftc', *ios_flags, '-typecheck', str(progress_style)], check=True)
            ai_sources = ['NebulaRecordingPCM.swift', 'NebulaAudioSettingsController.swift', 'NebulaSettingsStyle.swift', 'NebulaSettingsSymbols.swift', 'NebulaSettingsHero.swift',
                          'NebulaAudioTranscriptionController.swift', 'NebulaCloudSettingsController.swift', 'NebulaCloudSettingsSync.swift', 'NebulaChoiceController.swift', 'NebulaAiChatController.swift', 'NebulaAiController.swift',
                          'NebulaAiService.swift', 'NebulaAiHistoryController.swift', 'NebulaActionGrid.swift',
                          'NebulaResultLanguage.swift', 'NebulaMessageToolsController.swift', 'NebulaTasksController.swift',
                          'NebulaCommunity.swift', 'NebulaSupportController.swift', 'NebulaAiServicesController.swift',
                          'NebulaAiRolesController.swift', 'NebulaAnimatedSettingsEmoji.swift', 'NebulaBuildInfoController.swift',
                          'NebulaSettingsIntroItem.swift', 'NebulaPlaybackController.swift', 'NebulaLinkPresentation.swift', 'NebulaAiEditorController.swift', 'NebulaMediaProgressPicker.swift',
                          'NebulaEditorSegments.swift', 'NebulaDraftTranslation.swift', 'NebulaBrowserController.swift', 'NebulaMessageControlsController.swift', 'NebulaMessageFilterController.swift', 'NebulaPresentationPreviewController.swift', 'NebulaImportedIcons.swift', 'NebulaIconPacksController.swift']
            # These views now use Telegram's PresentationTheme module. Parse them
            # here, then typecheck against the real module graph in ios-native.yml.
            subprocess.run(['swiftc', '-frontend', '-parse', '-swift-version', '5',
                            *[str(settings_ui / name) for name in ai_sources]], check=True)
            print('OK: AI chat/settings/service parsed; full module typecheck runs in ios-native.yml')
            link_ui = temp / 'submodules/NebulaLinkUI/Sources'
            subprocess.run(['swiftc', '-frontend', '-parse', '-swift-version', '5',
                            *[str(link_ui / name) for name in ['NebulaLinkController.swift', 'NebulaRoutingController.swift',
                                                               'NebulaLinkService.swift', 'NebulaServerSortController.swift']]], check=True)
            print('OK: NebulaLink server list, auto row and routing screen parsed')
            auth = temp / 'submodules/AuthorizationUI/Sources'
            # The phone number and country picker still use the NebulaLinkUI input effects.
            subprocess.run(['swiftc', *ios_flags, '-I', str(temp), '-emit-module', '-module-name', 'NebulaLinkUI',
                            str(link_ui / 'NebulaWinter.swift'),
                            '-emit-module-path', str(temp / 'NebulaLinkUI.swiftmodule')], check=True)
            subprocess.run(['swiftc', *ios_flags, '-typecheck', '-I', str(temp),
                            str(auth / 'NebulaAuthPresentation.swift'),
                            str(auth / 'NebulaWelcomeLanguageController.swift'),
                            str(auth / 'NebulaWelcomeController.swift')], check=True)
            print('OK: sign-in artwork and welcome UI typechecked against the iOS simulator SDK')
            print('OK: UIKit file-transfer adapter typechecked against the real iOS simulator SDK')
            print('Native hooks parsed only. Full Telegram/Bazel build and iPhone acceptance remain required.')


if __name__ == '__main__':
    main()
