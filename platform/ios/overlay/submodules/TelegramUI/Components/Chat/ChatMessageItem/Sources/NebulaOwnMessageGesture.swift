import Foundation
import Postbox
import TelegramCore
import SwiftSignalKit
import AccountContext
import ChatControllerInteraction
import ChatMessageItemCommon
import NebulaSettingsContract

extension ChatMessageItem {
    public func nebulaPerformOwnDoubleTap(_ message: EngineRawMessage) -> Bool {
        let item = self
        guard item.controllerInteraction.selectionState == nil, !item.sending, !item.unsent, !item.failed,
              message.id.namespace == Namespaces.Message.Cloud,
              message.id.peerId.namespace != Namespaces.Peer.SecretChat else { return false }
        if let subject = item.associatedData.subject {
            switch subject {
            case .messageOptions, .scheduledMessages, .customChatContents: return false
            default: break
            }
        }
        var isChannelPost = false
        if let channel = message.peers[message.id.peerId] as? TelegramChannel, case .broadcast = channel.info {
            isChannelPost = true
        }
        let mayReply: Bool
        if case .reply = item.controllerInteraction.canSetupReply(message) {
            mayReply = true
        } else {
            mayReply = false
        }
        let action = NebulaMessageGesturePolicy.doubleTap(
            preference: NebulaSettingsStore.shared.ownDoubleTap,
            owned: message.author?.id == item.context.account.peerId && !message.flags.contains(.Incoming),
            channelPost: isChannelPost,
            canEdit: item.controllerInteraction.canEditMessageRichText(message) && item.controllerInteraction.nebulaEditMessage != nil,
            canReply: mayReply,
            canCopy: !item.associatedData.isCopyProtectionEnabled && !message.isCopyProtected(),
            hasText: !message.text.isEmpty
        )
        switch action {
        case .reaction:
            return false
        case .edit:
            item.controllerInteraction.nebulaEditMessage?(message.id)
        case .reply:
            item.controllerInteraction.setupReply(message.id)
        case .copy:
            let id = message.id
            let permissions = item.context.sharedContext.chatAvailableMessageActions(
                engine: item.context.engine, accountPeerId: item.context.account.peerId, messageIds: [id], keepUpdated: false)
            let current = item.context.engine.data.get(TelegramEngine.EngineData.Item.Messages.Message(id: id))
            let _ = (combineLatest(permissions, current) |> take(1) |> deliverOnMainQueue).startStandalone(next: { actions, value in
                guard !actions.isCopyProtected, let latest = value?._asMessage(), latest.id == id,
                      latest.author?.id == item.context.account.peerId, !latest.isCopyProtected(), !latest.containsSecretMedia,
                      !latest.text.isEmpty, item.controllerInteraction.selectionState == nil else { return }
                if id.peerId.namespace == Namespaces.Peer.CloudGroup || id.peerId.namespace == Namespaces.Peer.CloudChannel {
                    guard let peer = latest.peers[id.peerId], !peer.isCopyProtectionEnabled else { return }
                }
                item.controllerInteraction.copyText(latest.text)
            })
        case .none:
            break
        }
        return true
    }

}
