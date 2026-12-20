import UIKit
import TelegramCore
import SwiftSignalKit
import AccountContext
import ChatInterfaceState
import ChatPresentationInterfaceState
import ChatControllerInteraction
import ChatMessageBubbleContentNode
import ChatMessageBubbleItemNode
import ChatMessageItem
import ChatMessageItemCommon
import ChatMessageItemView
import ContextUI
import Display
import AppBundle
import TelegramPresentationData
import NebulaSettingsContract
import UndoUI

/// The context menu retains actions, not the controller or any message text.
final class NebulaMessageMenuSource {
    private weak var controller: ChatControllerImpl?
    private weak var bubble: ChatMessageBubbleItemNode?
    private let id: EngineMessage.Id

    init?(controller: ChatControllerImpl, node: ChatMessageItemView?, messageId: EngineMessage.Id) {
        guard let bubble = node as? ChatMessageBubbleItemNode else { return nil }
        self.controller = controller
        self.bubble = bubble
        self.id = messageId
    }

    private func allowed(_ message: EngineRawMessage) -> Bool {
        guard let state = self.controller?.presentationInterfaceState,
              self.id == message.id, state.chatLocation.peerId == self.id.peerId,
              self.id.namespace == Namespaces.Message.Cloud, self.id.id > 0,
              self.id.peerId.namespace != Namespaces.Peer.SecretChat,
              !self.id.peerId.isRepliesOrVerificationCodes,
              !state.isNotAccessible, !state.copyProtectionEnabled, !state.myCopyProtectionEnabled,
              !message.isCopyProtected(), !message.containsSecretMedia,
              message.adAttribute == nil,
              message.localTags.rawValue & (1 << 29) == 0, // Old local-only copy. Never export it.
              message.minAutoremoveOrClearTimeout != viewOnceTimeout,
              message.activeEphemeralReplacementMessage == nil,
              !message.attributes.contains(where: { $0 is RestrictedContentMessageAttribute || $0 is EphemeralMessageAttribute }),
              !message.effectiveMedia.contains(where: {
                  $0 is TelegramMediaAction || $0 is TelegramMediaExpiredContent || $0 is TelegramMediaPaidContent || $0 is TelegramMediaInvoice
              }) else { return false }
        return true
    }

    private func selectionNode() -> ChatMessageQuoteSourceContentNode? {
        guard NebulaMessageMenuPreferences.shared.visible(.copy), let bubble = self.bubble else { return nil }
        for content in bubble.contentNodes {
            guard let node = content as? ChatMessageQuoteSourceContentNode,
                  let item = content.item, !item.associatedData.isCopyProtectionEnabled,
                  self.allowed(item.message) else { continue }
            return node
        }
        return nil
    }

    func selectAction() -> ContextMenuItem? {
        guard self.selectionNode() != nil, let controller = self.controller else { return nil }
        let ru = controller.presentationInterfaceState.strings.baseLanguageCode.hasPrefix("ru")
        return .action(ContextMenuActionItem(id: "nebula.message.selectText", text: ru ? "Выделить текст" : "Select text", icon: { theme in
            generateTintedImage(image: UIImage(bundleImageName: "Chat/Context Menu/QuoteSelected"), color: theme.actionSheet.primaryTextColor)
        }, action: { _, finish in
            guard let content = self.selectionNode() else { finish(.default); return }
            // Keep the extracted bubble alive. Its own native text node owns
            // selection handles, rich text ranges and the explicit Copy action.
            content.beginTextSelection(range: nil, displayMenu: true)
            if !content.hasTextSelection { finish(.default) }
        }))
    }

    private func groupAuthor(_ message: EngineRawMessage) -> EnginePeer.Id? {
        guard self.allowed(message), let controller = self.controller,
              !controller.context.isFrozen, controller.presentationInterfaceState.reportReason == nil,
              controller.presentationInterfaceState.inputTextPanelState.mediaRecordingState == nil,
              NebulaMessageMenuPreferences.shared.visible(.reply), NebulaMessageMenuPreferences.shared.visible(.forward),
              message.flags.contains(.Incoming), message.forwardInfo == nil,
              let author = message.author as? TelegramUser,
              author.id.namespace == Namespaces.Peer.CloudUser, author.id != controller.context.account.peerId,
              !author.id.isRepliesOrVerificationCodes, !author.id.isTelegramNotifications,
              author.botInfo == nil, !author.flags.contains(.isSupport) else { return nil }
        if let group = message.peers[message.id.peerId] as? TelegramGroup, case .Member = group.membership {
            return author.id
        }
        if let group = message.peers[message.id.peerId] as? TelegramChannel, case .group = group.info,
           case .member = group.participationStatus, !group.isMonoForum {
            return author.id
        }
        return nil
    }

    /// One local, consistent Postbox read. Unknown cached blocking state
    /// and identities with only a public, group-scoped access hash fail closed.
    func replyPeer() -> Signal<EnginePeer?, NoError> {
        guard let controller = self.controller, let message = self.bubble?.item?.message,
              let author = self.groupAuthor(message) else { return .single(nil) }
        return controller.context.engine.data.get(
            TelegramEngine.EngineData.Item.Peer.Peer(id: author),
            TelegramEngine.EngineData.Item.Messages.ChatListIndex(id: author),
            TelegramEngine.EngineData.Item.Peer.IsBlocked(id: author),
            TelegramEngine.EngineData.Item.Peer.IsPremiumRequiredForMessaging(id: author),
            TelegramEngine.EngineData.Item.Peer.SendPaidMessageStars(id: author),
            TelegramEngine.EngineData.Item.Messages.Message(id: self.id)
        )
        |> deliverOnMainQueue
        |> map { peer, index, blocked, requiresPremium, stars, original -> EnginePeer? in
            guard let peer, case let .user(user) = peer, user.id == author,
                  let accessHash = user.accessHash, case let .personal(value) = accessHash, value != 0,
                  user.botInfo == nil, !user.flags.contains(.isSupport), user.restrictionInfo == nil, canSendMessagesToPeer(peer),
                  index != nil, case .known(false) = blocked, !requiresPremium, stars == nil,
                  let original, self.groupAuthor(original._asMessage()) == author else { return nil }
            return peer
        }
    }

    func privateAction(author: EnginePeer) -> ContextMenuItem? {
        guard let controller = self.controller else { return nil }
        let ru = controller.presentationInterfaceState.strings.baseLanguageCode.hasPrefix("ru")
        return .action(ContextMenuActionItem(id: "nebula.message.replyPrivately", text: ru ? "Ответить лично" : "Reply privately", icon: { theme in
            generateTintedImage(image: UIImage(bundleImageName: "Chat/Context Menu/Message"), color: theme.actionSheet.primaryTextColor)
        }, action: { menu, finish in
            guard let menu else { finish(.default); return }
            menu.dismiss(completion: { self.openPrivateReply(author: author.id) })
        }))
    }

    private func openPrivateReply(author: EnginePeer.Id) {
        guard let controller = self.controller else { return }
        let context = controller.context
        let permissions = context.sharedContext.chatAvailableMessageActions(
            engine: context.engine, accountPeerId: context.account.peerId, messageIds: [self.id], keepUpdated: false
        )
        let _ = (combineLatest(self.replyPeer(), permissions)
        |> take(1)
        |> deliverOnMainQueue).startStandalone(next: { [weak controller] peer, permissions in
            guard let controller, controller.isNodeLoaded, controller.view.window != nil,
                  controller.chatLocation.peerId == self.id.peerId,
                  let navigation = controller.effectiveNavigationController else { return }
            guard let peer, peer.id == author, !permissions.isCopyProtected,
                  permissions.options.contains(.forward), !controller.context.isFrozen else {
                self.notice(controller, draft: false)
                return
            }
            // Never transfer the source draft or use the forwarding/send APIs.
            context.sharedContext.navigateToChatController(NavigateToChatControllerParams(
                navigationController: navigation, context: context, chatLocation: .peer(peer),
                keepStack: .always, useExisting: true, completion: { chat in
                    guard let target = chat as? ChatControllerImpl else { return }
                    let _ = (target.ready.get()
                    |> SwiftSignalKit.filter { $0 }
                    |> take(1)
                    |> deliverOnMainQueue).startStandalone(next: { [weak target] _ in
                        guard let target, target.context.account.peerId == context.account.peerId,
                              target.chatLocation.peerId == author, target.chatLocation.threadId == nil else { return }
                        self.attachReply(to: target)
                    })
                }
            ))
        })
    }

    private func attachReply(to chat: ChatControllerImpl) {
        let state = chat.presentationInterfaceState
        guard state.subject == nil, !state.isNotAccessible, !state.peerIsBlocked,
              !state.isPremiumRequiredForMessaging, state.sendPaidMessageStars == nil,
              !chat.context.isFrozen, canSendMessagesToChat(state) else {
            self.notice(chat, draft: false)
            return
        }
        let draft = state.interfaceState
        guard draft.editMessage == nil, draft.replyMessageSubject == nil,
              draft.forwardMessageIds?.isEmpty != false, draft.mediaDraftState == nil,
              draft.synchronizeableInputState == nil, draft.selectionState == nil,
              state.inputTextPanelState.mediaRecordingState == nil else {
            self.notice(chat, draft: true)
            return
        }
        // Telegram resolves this cross-chat reference itself, including
        // access/privacy restrictions. No copied text or custom quote payload.
        let subject = ChatInterfaceState.ReplyMessageSubject(messageId: self.id, quote: nil, innerSubject: nil)
        chat.updateChatPresentationInterfaceState(animated: true, interactive: true, { state in
            state.updatedInterfaceState { $0.withUpdatedReplyMessageSubject(subject) }.updatedSearch(nil)
        })
        chat.activateInput(type: .text)
    }

    private func notice(_ chat: ChatControllerImpl, draft: Bool) {
        let ru = chat.presentationInterfaceState.strings.baseLanguageCode.hasPrefix("ru")
        let reason = draft
            ? (ru ? "Сначала завершите текущий черновик." : "Finish your current draft first.")
            : (ru ? "Ответить лично сейчас нельзя." : "Private reply is unavailable.")
        chat.controllerInteraction?.displayUndo(.info(title: nil, text: reason, timeout: nil, customUndoText: nil))
    }
}
