import Foundation
import UIKit
import TelegramCore
import TelegramPresentationData
import AccountContext
import ChatPresentationInterfaceState

final class NebulaTypePicker: UIButton {
    var onSelect: ((NebulaSearchType) -> Void)?
    private(set) var visibleType: NebulaSearchType?
    private var nebulaTypeLanguage: String?

    func configure(_ state: ChatPresentationInterfaceState, search: ChatSearchData) -> Bool {
        guard #available(iOS 14.0, *) else { return false }
        var current: NebulaSearchType?
        switch search.domain {
        case .everything, .member:
            if let peer = state.renderedPeer?.peer, !(peer is TelegramSecretChat) {
                switch state.chatLocation {
                case .peer, .replyThread: current = search.nebulaType
                case .customChatContents: break
                }
            }
        case .members, .tag:
            break
        }
        let language = state.strings.baseLanguageCode.lowercased()
        self.tintColor = state.theme.chat.inputPanel.panelControlAccentColor
        guard current != self.visibleType || self.nebulaTypeLanguage != language else { return false }
        self.visibleType = current
        self.nebulaTypeLanguage = language
        if let current {
            let ru = language.hasPrefix("ru")
            func description(_ type: NebulaSearchType) -> (String, String) {
                switch type {
                case .all: return (ru ? "Все сообщения" : "All messages", "line.3.horizontal.decrease.circle")
                case .media: return (ru ? "Фото и видео" : "Photos and videos", "photo.on.rectangle")
                case .files: return (ru ? "Файлы" : "Files", "doc.fill")
                case .links: return (ru ? "Ссылки" : "Links", "link")
                case .music: return (ru ? "Музыка" : "Music", "music.note")
                case .voice: return (ru ? "Голосовые и кружки" : "Voice and round video", "waveform")
                case .gifs: return ("GIF", "play.rectangle")
                }
            }
            let title = ru ? "Тип сообщений" : "Message type"
            let selected = description(current)
            self.accessibilityLabel = title
            self.accessibilityValue = selected.0
            self.setImage(UIImage(systemName: selected.1), for: .normal)
            let actions = NebulaSearchType.allCases.map { type -> UIAction in
                let item = description(type)
                return UIAction(title: item.0, image: UIImage(systemName: item.1), state: type == current ? .on : .off) { [weak self] _ in
                    if type != current { self?.onSelect?(type) }
                }
            }
            self.menu = UIMenu(title: title, children: actions)
            self.showsMenuAsPrimaryAction = true
        } else {
            self.menu = nil
        }
        return true
    }
}
