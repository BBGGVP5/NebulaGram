import Foundation
import Postbox
import TelegramCore
import AccountContext

public enum NebulaSearchType: Equatable, CaseIterable {
    case all, media, files, links, music, voice, gifs

    public var tags: MessageTags? {
        switch self {
        case .all: return nil
        case .media: return .photoOrVideo
        case .files: return .file
        case .links: return .webPage
        case .music: return .music
        case .voice: return .voiceOrInstantVideo
        case .gifs: return .gif
        }
    }
}

extension ChatSearchData {
    public func withUpdatedNebulaType(_ value: NebulaSearchType) -> ChatSearchData {
        return ChatSearchData(query: self.query, domain: self.domain, domainSuggestionContext: self.domainSuggestionContext, nebulaType: value, nebulaMemberQuery: self.nebulaMemberQuery)
    }

    public func nebulaMemberPicker() -> ChatSearchData {
        return ChatSearchData(domain: .members, nebulaType: self.nebulaType, nebulaMemberQuery: self.nebulaMemberQuery ?? self.query)
    }

    public func nebulaSelectedDomain(_ value: ChatSearchDomain, query: String) -> ChatSearchData {
        return ChatSearchData(query: self.nebulaMemberQuery ?? query, domain: value, nebulaType: self.nebulaType)
    }
}
