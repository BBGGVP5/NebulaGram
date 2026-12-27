import Foundation
import UIKit
import NebulaLinkUI
import Display
import SwiftSignalKit
import TelegramPresentationData
import ItemListUI
import PresentationDataUtils
import AccountContext
import TelegramCore
import ItemListPeerItem
import NebulaSettingsContract
import RadialStatusNode

private final class NebulaDirectorySearch: UISearchBar, UISearchBarDelegate {
    var changed: ((String) -> Void)?

    func searchBar(_ searchBar: UISearchBar, textDidChange searchText: String) {
        changed?(searchText)
    }

    func searchBarSearchButtonClicked(_ searchBar: UISearchBar) {
        searchBar.resignFirstResponder()
    }

    func update(theme: PresentationTheme, russian: Bool) {
        placeholder = russian ? "Поиск по настройкам" : "Search settings"
        backgroundColor = theme.list.blocksBackgroundColor
        tintColor = theme.list.itemAccentColor
        overrideUserInterfaceStyle = theme.overallDarkAppearance ? .dark : .light
    }
}

private final class NebulaSettingsArguments {
    let context: AccountContext
    let update: (Bool) -> Void
    let transfer: NebulaSettingsFileTransfer
    var openLink: (() -> Void)?
    var openNavigation: (() -> Void)?
    var openGlass: (() -> Void)?
    var updateSectionInsets: (() -> Void)?
    var openExpressive: (() -> Void)?
    var openAi: (() -> Void)?
    var openSupport: (() -> Void)?
    var openCommunity: (() -> Void)?
    var openIcons: (() -> Void)?
    var openBuildInfo: (() -> Void)?
    var openMemory: (() -> Void)?
    var openTransitions: (() -> Void)?
    var openFolderStyle: (() -> Void)?
    var openCategory: ((Int) -> Void)?
    var updateKey: ((String, Bool) -> Void)?
    var clearHistory: (() -> Void)?
    var searchUpdated: ((String) -> Void)?
    var russian = false

    init(context: AccountContext, transfer: NebulaSettingsFileTransfer, update: @escaping (Bool) -> Void) {
        self.context = context
        self.transfer = transfer
        self.update = update
    }
}

private enum NebulaSettingsEntry: ItemListNodeEntry {
    case introduction(String, String, String)
    case category(Int, String, String, String)
    /// Root page entry inside one of the Interface / Features / Accounts and security / NebulaGram groups.
    case group(Int32, Int, String, String, String)
    case search(String, String)
    case shortcuts(String?, Bool, Bool, Bool)
    case transitionPreview(Int, Bool)
    case empty(String)
    case toolsHeader(String)
    case appearanceHeader(String)
    case chatHeader(Int, String)
    case navigation(String, String)
    case contacts(String, Bool, Bool)
    case navigationToggle(String, String, Bool, Bool)
    case glass(String, String)
    case link(String)
    case expressive(String)
    case ai(String)
    case support(String)
    case community(String, EnginePeer?, Int?)
    case icons(String)
    case buildInfo(String)
    case memory(String)
    case transitions(String, String)
    case widePosts(String, Bool, Bool)
    case stories(String, Bool, Bool)
    case history(String, Bool, Bool)
    case clearHistory(String)
    case header(String)
    case hideCounters(String, Bool, Bool)
    case folderStyle(String, String)
    case footer(String)
    case transferHeader(String)
    case importFile(String)
    case exportFile(String, Bool)
    case transferFooter(String)

    var section: ItemListSectionId {
        switch self {
        case .introduction: return -2
        case .search, .empty, .shortcuts: return -1
        case .transitionPreview: return 1
        case let .group(section, _, _, _, _): return section
        case let .category(index, _, _, _):
            switch index {
            case 18, 19, 26, 30, 31: return 0
            case 27, 28, 33: return 2
            case 25: return 4
            case 21, 24: return 5
            case 35: return 6
            case 23: return 7
            case 17: return 8
            case 9, 10, 12, 16, 20, 22, 29, 34: return 9
            case 11: return 10
            default: return index >= 13 ? 1 : 0
            }
        case .toolsHeader, .link, .ai, .buildInfo, .memory, .support, .community: return 0
        case let .chatHeader(section, _): return Int32(section)
        case .widePosts: return 9
        case .stories: return 10
        case .appearanceHeader, .glass, .navigation, .contacts, .icons, .transitions: return 1
        case let .navigationToggle(key, _, _, _):
            if key.hasPrefix("profile_") { return 5 }
            if ["folder_title", "folder_outline", "hide_all_chats", "center_home"].contains(key) { return 2 }
            if ["hide_dividers", "hide_search_field"].contains(key) { return 6 }
            if key.hasPrefix("menu_") || ["centered_chat_header", "adaptive_chat_header", "floating_chat_header_v2", "header_unread", "message_menu_blur"].contains(key) { return 7 }
            if ["formatting_toolbar", "hide_send_as", "hide_attach_camera"].contains(key) { return 8 }
            if key.hasPrefix("reply_") || ["seconds_in_time", "disable_next_channel", "unlimited_selection"].contains(key) { return 9 }
            return 1
        case .header, .hideCounters, .folderStyle, .footer: return 2
        case .history, .clearHistory: return 0
        case .expressive: return 1
        case .transferHeader, .importFile, .exportFile, .transferFooter: return 4
        }
    }
    private var order: Int {
        switch self {
        case .introduction: return -4
        case let .group(_, index, _, _, _): return [2, 3, 7, 39, 30, 31, 1, 18].firstIndex(of: index) ?? index
        case .category(38, _, _, _): return 48
        case .category(39, _, _, _): return 49
        case .category(40, _, _, _): return 44
        case let .category(index, _, _, _): return index == 35 ? 110 : index == 34 ? 115 : index == 33 ? 95 : index == 30 ? 35 : index == 7 ? 45 : index == 31 ? 48 : index == 8 ? 35 : index * 10
        case .shortcuts: return -2
        case .transitionPreview: return 48
        case .search: return -3
        case .empty: return -1
        case .toolsHeader: return 0
        case .chatHeader: return -1
        case .link: return 1
        case .ai: return 20
        case .support: return 5
        case .community: return 6
        case .buildInfo: return 25
        case .memory: return 24
        case .appearanceHeader: return 30
        case .glass: return 40
        case .icons: return 45
        case .transitions: return 47
        case .navigation: return 50
        case .contacts: return 60
        case let .navigationToggle(key, _, _, _):
            switch key {
            case "bottom_bar_profile": return 61
            case "bottom_bar_settings": return 62
            case "tab_labels": return 63
            case "compact_bottom_bar": return 64
            case "hide_home_camera": return 65
            case "hide_home_compose": return 66
            case "home_nebulalink": return 88
            case "formatting_toolbar": return 79
            case "hide_send_as": return 67
            case "hide_attach_camera": return 74
            case "hide_dividers": return 78
            case "menu_search": return 73
            case "menu_mute": return 75
            case "menu_call": return 76
            case "menu_video": return 77
            case "centered_chat_header": return 68
            case "disable_next_channel": return 69
            case "unlimited_selection": return 71
            case "folder_title": return 86
            case "folder_outline": return 87
            case "hide_search_field": return 72
            default: return 72
            }
        case .widePosts: return 80
        case .stories: return 70
        case .header: return 81
        case .folderStyle: return 85
        case .hideCounters: return 90
        case .footer: return 100
        case .expressive: return 35
        case .history: return 130
        case .clearHistory: return 140
        case .transferHeader: return 150
        case .importFile: return 160
        case .exportFile: return 170
        case .transferFooter: return 180
        }
    }
    var stableId: Int32 {
        switch self {
        case .introduction: return -3
        case let .category(index, _, _, _): return Int32(200 + index)
        case let .group(_, index, _, _, _): return Int32(600 + index)
        case .shortcuts: return 801
        case .transitionPreview: return 802
        case .search: return 19
        case .empty: return 20
        case .toolsHeader: return 16
        case let .chatHeader(section, _): return Int32(300 + section)
        case .appearanceHeader: return 17
        case .navigation: return 13
        case .contacts: return 14
        case let .navigationToggle(key, _, _, _):
            switch key {
            case "bottom_bar_profile": return 30
            case "bottom_bar_settings": return 31
            case "tab_labels": return 32
            case "compact_bottom_bar": return 33
            case "hide_home_camera": return 34
            case "hide_home_compose": return 35
            case "formatting_toolbar": return 400
            case "hide_send_as": return 36
            case "hide_attach_camera": return 41
            case "hide_dividers": return 46
            case "menu_search": return 42
            case "menu_mute": return 43
            case "menu_call": return 44
            case "menu_video": return 45
            case "centered_chat_header": return 37
            case "disable_next_channel": return 38
            case "seconds_in_time": return 39
            case "unlimited_selection": return 90
            case "home_nebulalink": return 91
            case "media_ambient": return 92
            case "tabs_hide_on_scroll": return 93
            case "folder_title": return 40
            case "folder_outline": return 47
            case "hide_search_field": return 48
            case "hide_premium_status": return 55
            case "bottom_bar": return 70
            case "hide_all_chats": return 71
            case "center_home": return 72
            case "adaptive_chat_header": return 73
            case "floating_chat_header_v2": return 74
            case "header_unread": return 75
            case "message_menu_blur": return 76
            case "login_style": return 77
            case "profile_style": return 69
            case "profile_channel": return 60
            case "profile_birthday": return 61
            case "profile_business": return 62
            case "profile_background": return 63
            case "profile_emoji": return 64
            case "profile_photo_banner": return 65
            case "reply_background": return 66
            case "reply_colors": return 67
            case "reply_emoji": return 68
            default: return 39
            }
        case .glass: return 12
        case .icons: return 22
        case .transitions: return 24
        case .link: return 7
        case .expressive: return 8
        case .ai: return 15
        case .support: return 53
        case .community: return 54
        case .buildInfo: return 23
        case .memory: return 52
        case .widePosts: return 21
        case .stories: return 9
        case .history: return 10
        case .clearHistory: return 11
        case .header: return 0
        case .hideCounters: return 1
        case .folderStyle: return 49
        case .footer: return 2
        case .transferHeader: return 3
        case .importFile: return 4
        case .exportFile: return 5
        case .transferFooter: return 6
        }
    }

    static func < (lhs: NebulaSettingsEntry, rhs: NebulaSettingsEntry) -> Bool {
        if lhs.section != rhs.section { return lhs.section < rhs.section }
        return lhs.order == rhs.order ? lhs.stableId < rhs.stableId : lhs.order < rhs.order
    }

    var searchableText: String? {
        switch self {
        case let .group(_, _, title, detail, _): return title + " " + detail
        case let .category(index, title, detail, _):
            var text = title + " " + detail
            if index == 17 { text += " автоперевод свои отправленные исходящие sent outgoing перевод при наборе черновик пауза AI live translation draft delay composer" }
            if index == 23 { text += " меню сообщения пункты действия контекстное message menu actions context" }
            return text
        case let .glass(title, detail):
            return title + " " + detail + " жидкое стекло материал прозрачность размытие блики глубина liquid glass material transparency blur highlights depth"
        case let .navigation(title, detail), let .transitions(title, detail), let .folderStyle(title, detail): return title + " " + detail
        case let .widePosts(title, _, _), let .contacts(title, _, _), let .navigationToggle(_, title, _, _), let .stories(title, _, _), let .history(title, _, _),
             let .hideCounters(title, _, _), let .exportFile(title, _): return title
        case let .link(title):
            return title + " Nebula Link прокси серверы подключение подписки proxy servers connection subscriptions"
        case let .expressive(title), let .ai(title), let .support(title), let .community(title, _, _), let .icons(title), let .buildInfo(title), let .memory(title), let .clearHistory(title),
             let .importFile(title): return title
        default: return nil
        }
    }

    var isHeader: Bool {
        switch self {
        case .toolsHeader, .appearanceHeader, .chatHeader, .header, .transferHeader: return true
        default: return false
        }
    }

    func item(presentationData: ItemListPresentationData, arguments: Any) -> ListViewItem {
        let arguments = arguments as! NebulaSettingsArguments
        let ru = arguments.russian
        var controlSize = presentationData.fontSize
        switch controlSize {
        case .extraSmall: controlSize = .small
        case .small: controlSize = .medium
        case .medium: controlSize = .regular
        case .regular: controlSize = .large
        default: break // Respect already large and accessibility sizes.
        }
        let controlData = ItemListPresentationData(theme: presentationData.theme, fontSize: controlSize,
            strings: presentationData.strings, nameDisplayOrder: presentationData.nameDisplayOrder,
            dateTimeFormat: presentationData.dateTimeFormat)

        func disclosure(_ title: String, _ detail: String, _ symbol: String, _ action: (() -> Void)?) -> ListViewItem {
            // Reserve the trailing pill for short selected values. Descriptions keep the full row width.
            let setting: Bool
            switch self {
            case .category(38, _, _, _), .category(40, _, _, _), .folderStyle, .transitions, .glass: setting = true
            default: setting = false
            }
            let badge = setting && !detail.isEmpty && detail.count <= 14 && title.count + detail.count < 30
            return ItemListDisclosureItem(presentationData: controlData, systemStyle: .legacy,
                icon: NebulaSettingsStyle.icon(symbol: symbol, prominent: true), title: title,
                titleFont: .bold,
                label: detail, labelStyle: badge ? .semitransparentBadge(presentationData.theme.list.itemAccentColor) : .multilineDetailText, sectionId: section,
                style: .blocks, action: action)
        }
        switch self {
        case let .introduction(symbol, title, summary):
            return NebulaSettingsIntroItem(context: arguments.context, theme: presentationData.theme, symbol: symbol, title: title, summary: summary)
        case let .community(title, peer, count):
            if let peer {
                let data = arguments.context.sharedContext.currentPresentationData.with { $0 }
                return ItemListPeerItem(presentationData: presentationData, systemStyle: .legacy,
                    dateTimeFormat: data.dateTimeFormat, nameDisplayOrder: data.nameDisplayOrder, context: arguments.context,
                    peer: peer, presence: nil, text: .text(count.map { data.strings.PeerInfo_Community(Int32(clamping: $0)) } ?? "", .secondary),
                    label: .none, editing: ItemListPeerItemEditing(editable: false, editing: false, revealed: false),
                    switchValue: nil, enabled: true, selectable: true, sectionId: section, action: { arguments.openCommunity?() },
                    setPeerIdWithRevealedOptions: { _, _ in }, removePeer: { _ in }, hasTopStripe: false, hasTopGroupInset: false, noInsets: false)
            }
            return disclosure(title, ru ? "Нажмите, чтобы загрузить" : "Tap to load", "bubble.left", { arguments.openCommunity?() })
        case let .support(title):
            return disclosure(title, ru ? "Разработка и значок за поддержку" : "Development and a supporter badge", "heart", { arguments.openSupport?() })
        case let .category(index, title, detail, symbol):
            return disclosure(title, detail, symbol, { arguments.openCategory?(index) })
        case let .group(_, index, title, detail, symbol):
            return disclosure(title, detail, symbol, { arguments.openCategory?(index) })
        case let .shortcuts(icon, compact, labels, russian):
            return NebulaSettingsIntroItem.shortcuts(theme: presentationData.theme, ru: russian, compact: compact,
                captions: labels, icon: icon) { index in
                if index == 0 { arguments.openIcons?() } else { arguments.openCategory?(index) }
            }
        case let .transitionPreview(style, russian):
            return NebulaSettingsIntroItem.transition(theme: presentationData.theme, ru: russian, style: style)
        case let .search(value, placeholder):
            let magnifier = NSTextAttachment()
            magnifier.image = UIImage(systemName: "magnifyingglass", withConfiguration: UIImage.SymbolConfiguration(pointSize: 17, weight: .medium))?
                .withTintColor(presentationData.theme.list.itemSecondaryTextColor, renderingMode: .alwaysOriginal)
            magnifier.bounds = CGRect(x: 0, y: -2, width: 18, height: 18)
            return ItemListSingleLineInputItem(presentationData: presentationData, systemStyle: .legacy,
                title: NSAttributedString(attachment: magnifier), text: value, placeholder: placeholder,
                type: .regular(capitalization: false, autocorrection: false), returnKeyType: .search,
                spacing: 8, clearType: .always, maxLength: 200, sectionId: section,
                textUpdated: { arguments.searchUpdated?($0) }, action: {})
        case let .empty(text):
            return ItemListTextItem(presentationData: presentationData, text: .plain(text), sectionId: section)
        case let .chatHeader(_, text), let .header(text), let .transferHeader(text), let .toolsHeader(text), let .appearanceHeader(text):
            return ItemListSectionHeaderItem(presentationData: controlData, text: text, sectionId: section)
        case let .hideCounters(title, value, enabled):
            return ItemListSwitchItem(presentationData: controlData, systemStyle: .legacy, title: title, value: value, enabled: enabled, sectionId: section, style: .blocks, updated: arguments.update)
        case let .folderStyle(title, detail):
            return disclosure(title, detail, "folder", { arguments.openFolderStyle?() })
        case let .footer(text), let .transferFooter(text):
            return ItemListTextItem(presentationData: presentationData, text: .markdown(text), sectionId: section)
        case let .widePosts(title, value, enabled):
            return ItemListSwitchItem(presentationData: controlData, systemStyle: .legacy, title: title, value: value, enabled: enabled, sectionId: section, style: .blocks, updated: { arguments.updateKey?("wide_posts", $0) })
        case let .stories(title, value, enabled):
            return ItemListSwitchItem(presentationData: controlData, systemStyle: .legacy, title: title, value: value, enabled: enabled, sectionId: section, style: .blocks, updated: { arguments.updateKey?("show_stories", $0) })
        case let .history(title, value, enabled):
            return ItemListSwitchItem(presentationData: controlData, systemStyle: .legacy, title: title, value: value, enabled: enabled, sectionId: section, style: .blocks, updated: { arguments.updateKey?("settings_search_history", $0) })
        case let .clearHistory(title):
            return ItemListActionItem(presentationData: presentationData, systemStyle: .legacy, title: title, kind: .generic, alignment: .natural, sectionId: section, style: .blocks, action: { arguments.clearHistory?() })
        case let .expressive(title):
            return disclosure(title, ru ? "Стиль, фон чата, украшения и плавность" : "Style, chat backgrounds, ornaments and motion", "paintpalette.fill", { arguments.openExpressive?() })
        case let .ai(title):
            return disclosure(title, ru ? "Провайдер, модель и инструкции" : "Provider, model and instructions", "sparkles", { arguments.openAi?() })
        case let .icons(title):
            return disclosure(title, ru ? "Выбрать иконку NebulaGram" : "Choose a NebulaGram icon", "app", { arguments.openIcons?() })
        case let .buildInfo(title):
            return disclosure(title, ru ? "Версия, основа и архитектура" : "Version, source and architecture", "info.circle", { arguments.openBuildInfo?() })
        case let .memory(title):
            return disclosure(title, ru ? "Состояние памяти приложения" : "App memory status", "memorychip", { arguments.openMemory?() })
        case let .transitions(title, detail):
            return disclosure(title, detail, "square.on.square", { arguments.openTransitions?() })
        case let .contacts(title, value, enabled):
            return ItemListSwitchItem(presentationData: controlData, systemStyle: .legacy, title: title, value: value, enabled: enabled, sectionId: section, style: .blocks, updated: { arguments.updateKey?("bottom_bar_contacts", $0) })
        case let .navigationToggle(key, title, value, enabled):
            return ItemListSwitchItem(presentationData: controlData, systemStyle: .legacy, title: title, value: value, enabled: enabled, sectionId: section, style: .blocks, updated: { arguments.updateKey?(key, $0) })
        case let .navigation(title, detail):
            return disclosure(title, detail, "rectangle.bottomthird.inset.filled", { arguments.openNavigation?() })
        case let .glass(title, detail):
            return disclosure(title, detail, "slider.horizontal.3", { arguments.openGlass?() })
        case let .link(title):
            let state = NebulaLinkService.shared.state
            let detail = state == "connected" ? (ru ? "Подключено · прокси активен" : "Connected · proxy active")
                : state == "connecting" ? (ru ? "Подключение…" : "Connecting…")
                : (ru ? "Подписки, серверы и подключение" : "Subscriptions, servers and connection")
            return disclosure(title, detail, "shield", { arguments.openLink?() })
        case let .importFile(title):
            return ItemListActionItem(presentationData: presentationData, systemStyle: .legacy, title: title, kind: .generic, alignment: .natural, sectionId: section, style: .blocks, action: { arguments.transfer.importFile() })
        case let .exportFile(title, enabled):
            return ItemListActionItem(presentationData: presentationData, systemStyle: .legacy, title: title, kind: enabled ? .generic : .disabled, alignment: .natural, sectionId: section, style: .blocks, action: { if enabled { arguments.transfer.exportFile() } })
        }
    }
}

/// Deliberately expose only preferences with a native consumer, not planned ports.
public func nebulaSettingsController(context: AccountContext, page: Int = 0, search: String = "") -> ViewController {
    let store = NebulaSettingsStore.shared
    let writeFailed = ValuePromise(false, ignoreRepeated: true)
    let searchQuery = ValuePromise(search, ignoreRepeated: true)
    let iconChoice = ValuePromise(UIApplication.shared.alternateIconName ?? "", ignoreRepeated: true)
    let pinnedSearch = page == 0 ? NebulaDirectorySearch(frame: .zero) : nil
    if let pinnedSearch {
        pinnedSearch.searchBarStyle = .minimal
        pinnedSearch.autocorrectionType = .no
        pinnedSearch.autocapitalizationType = .none
        pinnedSearch.text = search
        pinnedSearch.delegate = pinnedSearch
        pinnedSearch.changed = { searchQuery.set($0) }
    }
    let loadingStyle = ValuePromise(NebulaMediaProgressStyle.current, ignoreRepeated: true)
    let transfer = NebulaSettingsFileTransfer(store: store, isRussian: {
        context.sharedContext.currentPresentationData.with { $0 }.strings.baseLanguageCode.lowercased().hasPrefix("ru")
    }, didImport: { writeFailed.set(false) })
    let arguments = NebulaSettingsArguments(context: context, transfer: transfer, update: { value in
        do {
            try store.set(.boolean(value), for: "hide_tab_counters")
            writeFailed.set(false)
        } catch {
            writeFailed.set(true)
        }
    })
    let settings = Signal<Bool, NoError> { subscriber in
        let observation = store.observe {
            arguments.updateSectionInsets?()
            subscriber.putNext(store.hideTabCounters)
        }
        subscriber.putNext(store.hideTabCounters)
        return ActionDisposable { observation.cancel() }
    }
    arguments.searchUpdated = { searchQuery.set($0) }
    let communityReload = ValuePromise(0, ignoreRepeated: false)
    var communityPeer: EnginePeer?
    let signal = combineLatest(queue: .mainQueue(), context.sharedContext.presentationData, combineLatest(settings, loadingStyle.get(), iconChoice.get()), writeFailed.get(), searchQuery.get(), communityReload.get() |> mapToSignal { _ -> Signal<NebulaCommunityState, NoError> in
        // The community row is on About (18), and can also appear in root search results.
        return page == 0 || page == 18 ? nebulaCommunity(context: context) : .single(NebulaCommunityState(peer: nil, count: nil))
    })
    |> deliverOnMainQueue
    |> map { presentationData, preferences, failed, query, community -> (ItemListControllerState, (ItemListNodeState, Any)) in
        let (hideCounters, mediaStyle, iconName) = preferences
        // Follow the active Telegram theme, including custom backgrounds and accents.
        let ru = presentationData.strings.baseLanguageCode.lowercased().hasPrefix("ru")
        arguments.russian = ru
        pinnedSearch?.update(theme: presentationData.theme, russian: ru)
        communityPeer = community.peer
        let modes = ru ? ["Автоматически", "Полное", "Облегчённое"] : ["Automatic", "Full", "Light"]
        let transitionModes = ru ? ["Стандартная", "Системная", "Spring"] : ["Standard", "System", "Spring"]
        let folderModes = ru ? ["Названия", "Только значки", "Значки и названия"] : ["Titles", "Icons only", "Icons and titles"]
        let firstTab = store.bottomTabOrder.first(where: {
            switch $0 {
            case "contacts": return store.showContactsTab
            case "settings": return store.showSettingsTab
            case "profile": return store.showProfileTab
            default: return true
            }
        }) ?? "chats"
        let tabName = firstTab == "contacts" ? (ru ? "Контакты" : "Contacts")
            : firstTab == "settings" ? (ru ? "Настройки" : "Settings")
            : firstTab == "profile" ? (ru ? "Профиль" : "Profile") : (ru ? "Чаты" : "Chats")
        let footer = ru
            ? "Скрывает числа на вкладках. Уведомления останутся."
            : "Hides numbers on tabs. Notifications remain active."
        var entries: [NebulaSettingsEntry] = [
            .search(query, ru ? "Поиск настроек" : "Search settings"),
            .toolsHeader(ru ? "Основное" : "Essentials"),
            .appearanceHeader(ru ? "Интерфейс" : "Interface"),
            .category(36, ru ? "Размеры медиа" : "Media sizes", ru ? "Стикеры, эмодзи и GIF" : "Stickers, emoji and GIF", "photo"),
            .category(35, ru ? "Скрыть строки чатов" : "Hide chat rows", ru ? "Имена, фото и превью · показ списка" : "Names, photos and previews · list presentation", "eye.slash"),
            .header(ru ? "Папки чатов" : "Chat folders"),
            .folderStyle(ru ? "Стиль папок" : "Folder style", folderModes[max(0, min(2, store.folderStyle))]),
            .category(33, ru ? "Локальные закрепления" : "Local pins", ru ? "Только на этом устройстве" : "Only on this device", "pin"),
            .category(34, ru ? "История правок" : "Edit history", ru ? "Предыдущие версии сообщений" : "Previous message versions", "clock.arrow.circlepath"),
            .hideCounters(ru ? "Скрыть счётчики папок" : "Hide folder counters", hideCounters, !store.hasLoadError),
            .footer(footer),
            .transferHeader(ru ? "Перенос настроек" : "Transfer settings"),
            .importFile(ru ? "Импорт из файла" : "Import from file"),
            .exportFile(ru ? "Экспорт в файл" : "Export to file", !store.hasLoadError),
            .transferFooter(ru
                ? "JSON NebulaGram · применимые параметры включатся сразу. Аккаунты и ключи не экспортируются."
                : "NebulaGram JSON · supported settings apply immediately. Accounts and keys are not exported."),
            .link("NebulaLink"),
            .support(ru ? "Поддержать проект" : "Support the project"),
            .community("NebulaHub", community.peer, community.count),
            .expressive("Material 3 Expressive"),
            .widePosts(ru ? "Широкие посты в каналах" : "Wide posts in channels", store.widePosts, !store.hasLoadError),
            .stories(ru ? "Показывать истории" : "Show stories", store.showStories, !store.hasLoadError && !NebulaPresentationPrivacy.enabled),
            .history(ru ? "История поиска настроек" : "Settings search history", store.settingsSearchHistory, !store.hasLoadError),
            .clearHistory(ru ? "Очистить историю поиска настроек" : "Clear settings search history"),
            .glass(ru ? "Адаптивное стекло" : "Adaptive glass", modes[max(0, min(2, store.glassQuality))]),
            .icons(ru ? "Иконка приложения" : "App icon"),
            .transitions(ru ? "Анимация переходов" : "Transition animation", transitionModes[store.transitionStyle]),
            .category(39, ru ? "Плеер и мини-плеер" : "Player and mini player", ru ? "Обложка, кнопки, прогресс и жесты" : "Artwork, controls, progress and gestures", "music.note"),
            .category(40, ru ? "Стиль нижней панели" : "Tab bar style", NebulaPlaybackLook.dock.labels(ru)[NebulaPlaybackLook.dock.value], "rectangle.bottomthird.inset.filled"),
            .category(38, ru ? "Анимация загрузки" : "Loading animation", mediaStyle.title(russian: ru), "arrow.down.circle"),
            .navigation(ru ? "Порядок нижних вкладок" : "Bottom tab order", (ru ? "Сначала: " : "First: ") + tabName),
            .contacts(ru ? "Контакты на нижней панели" : "Contacts in bottom bar", store.showContactsTab, !store.hasLoadError),
            .navigationToggle("bottom_bar_profile", ru ? "Профиль на нижней панели" : "Profile in bottom bar", store.showProfileTab, !store.hasLoadError),
            .navigationToggle("bottom_bar_settings", ru ? "Настройки на нижней панели" : "Settings in bottom bar", store.showSettingsTab, !store.hasLoadError && store.showProfileTab),
            .navigationToggle("tab_labels", ru ? "Подписи вкладок" : "Tab labels", store.showTabLabels, !store.hasLoadError),
            .navigationToggle("compact_bottom_bar", ru ? "Компактная нижняя панель" : "Compact bottom bar", store.compactBottomBar, !store.hasLoadError),
            .navigationToggle("hide_home_camera", ru ? "Скрыть камеру на главной" : "Hide camera on home", store.hideHomeCamera, !store.hasLoadError),
            .navigationToggle("media_ambient", ru ? "Свечение за фото в просмотрщике" : "Glow behind photos in the viewer", store.mediaAmbient, !store.hasLoadError),
            .navigationToggle("tabs_hide_on_scroll", ru ? "Скрывать панель при прокрутке чатов" : "Hide the bar while scrolling chats", NebulaTabScroll.enabled(), true),
            .navigationToggle("home_nebulalink", ru ? "NebulaLink на главной" : "NebulaLink on home", NebulaHomeLink.enabled(), true),
            .navigationToggle("hide_home_compose", ru ? "Скрыть кнопку нового чата" : "Hide new-chat button", store.hideHomeCompose, !store.hasLoadError),
            .navigationToggle("unlimited_selection", ru ? "«Выделить загруженные» без лимита 100" : "Select loaded without the 100 limit", store.unlimitedSelection, !store.hasLoadError),
            .navigationToggle("hide_send_as", ru ? "Скрыть «Отправить от имени»" : "Hide Send As", store.hideSendAs, !store.hasLoadError),
            .navigationToggle("hide_attach_camera", ru ? "Скрыть камеру во вложениях" : "Hide camera in attachments", store.hideAttachCamera, !store.hasLoadError),
            .navigationToggle("hide_dividers", ru ? "Скрыть разделители чатов" : "Hide chat dividers", store.hideDividers, !store.hasLoadError),
            .navigationToggle("menu_search", ru ? "Поиск в меню чата" : "Search in chat menu", store.menuSearch, !store.hasLoadError),
            .navigationToggle("menu_mute", ru ? "Уведомления в меню темы" : "Mute in topic menu", store.menuMute, !store.hasLoadError),
            .navigationToggle("menu_call", ru ? "Звонок в меню чата" : "Voice call in chat menu", store.menuCall, !store.hasLoadError),
            .navigationToggle("menu_video", ru ? "Видеозвонок в меню чата" : "Video call in chat menu", store.menuVideo, !store.hasLoadError),
            .navigationToggle("folder_title", ru ? "Имя выбранной папки в шапке" : "Selected folder in header", store.folderTitle, !store.hasLoadError),
            .navigationToggle("folder_outline", ru ? "Контур выбранной папки" : "Selected folder outline", store.folderOutline, !store.hasLoadError),
            .navigationToggle("hide_search_field", ru ? "Скрыть строку поиска в чатах" : "Hide chat-list search field", store.hideSearchField, !store.hasLoadError),
            .navigationToggle("hide_premium_status", ru ? "Скрыть Premium-статусы" : "Hide Premium status", store.hidePremiumStatus, !store.hasLoadError),
            .navigationToggle("centered_chat_header", ru ? "Заголовок чата по центру" : "Center chat title", store.centeredChatHeader, !store.hasLoadError),
            .navigationToggle("disable_next_channel", ru ? "Скрыть переход к следующему каналу" : "Hide next-channel prompt", store.disableNextChannel, !store.hasLoadError),
            .navigationToggle("seconds_in_time", ru ? "Секунды во времени сообщений" : "Show seconds in message times", store.secondsInTime, !store.hasLoadError),
            .navigationToggle("bottom_bar", ru ? "Нижняя панель" : "Bottom bar", store.showBottomBar, !store.hasLoadError),
            .navigationToggle("hide_all_chats", ru ? "Скрыть «Все чаты»" : "Hide All Chats", store.hideAllChats, !store.hasLoadError),
            .navigationToggle("center_home", ru ? "Заголовок списка по центру" : "Center chat-list title", store.centerHome, !store.hasLoadError),
            .navigationToggle("adaptive_chat_header", ru ? "Ширина шапки по заголовку" : "Fit header to title", store.adaptiveChatHeader, !store.hasLoadError),
            .navigationToggle("floating_chat_header_v2", ru ? "Стеклянная шапка чата" : "Glass chat header", store.floatingChatHeader, !store.hasLoadError),
            .navigationToggle("header_unread", ru ? "Счётчик в шапке чата" : "Unread badge in chat header", store.headerUnread, !store.hasLoadError),
            .navigationToggle("message_menu_blur", ru ? "Размывать фон меню сообщения" : "Blur message-menu background", store.messageMenuBlur, !store.hasLoadError),
            .navigationToggle("profile_style", ru ? "Оформление профиля" : "Profile styling", store.profileStyle, !store.hasLoadError),
            .navigationToggle("profile_channel", ru ? "Канал" : "Channel", store.profileChannel, !store.hasLoadError),
            .navigationToggle("profile_birthday", ru ? "День рождения" : "Birthday", store.profileBirthday, !store.hasLoadError),
            .navigationToggle("profile_business", ru ? "Часы работы и адрес" : "Business hours and location", store.profileBusiness, !store.hasLoadError),
            .navigationToggle("profile_background", ru ? "Цветной фон" : "Profile background", store.profileBackground, !store.hasLoadError),
            .navigationToggle("profile_emoji", ru ? "Узор из эмодзи" : "Emoji pattern", store.profileEmoji, !store.hasLoadError),
            .navigationToggle("profile_photo_banner", ru ? "Баннер из фото профиля" : "Profile photo banner", store.profilePhotoBanner, !store.hasLoadError),
            .navigationToggle("reply_background", ru ? "Фон ответа" : "Reply background", store.replyBackground, !store.hasLoadError),
            .navigationToggle("reply_colors", ru ? "Цвета автора в ответах" : "Author colors in replies", store.replyColors, !store.hasLoadError),
            .navigationToggle("reply_emoji", ru ? "Эмодзи в ответах" : "Emoji in replies", store.replyEmoji, !store.hasLoadError),
            .category(12, ru ? "Двойное нажатие на своё сообщение" : "Double tap your message",
                (ru ? ["Реакция", "Редактировать", "Ответить", "Копировать", "Ничего"] : ["React", "Edit", "Reply", "Copy", "Nothing"])[store.ownDoubleTap], "hand.tap"),
            .category(37, ru ? "Шрифт" : "Font", ru ? "Как в Telegram или свой TTF/OTF" : "Telegram default or your own TTF/OTF", "textformat"),
            .category(13, ru ? "Форма" : "Shape", ru ? "Аватары, хвосты, чаты карточками, вкладки профиля" : "Avatars, tails, chat cards, profile tabs", "rectangle.on.rectangle.angled"),
            .category(14, ru ? "Значки интерфейса" : "Interface icons", (NebulaImportedIcons.activeName ?? ["Telegram", "Cupertino", "Solar"][store.iconPack]), "square.grid.2x2"),
            .category(15, ru ? "Переключатели" : "Switches", (ru ? ["Системные", "Округлые", "Компактные", "Минималистичные", "Контурные"] : ["System", "Rounded", "Compact", "Minimal", "Outline"])[store.switchStyle], "switch.2"),
            .navigationToggle("formatting_toolbar", ru ? "Панель форматирования" : "Formatting toolbar", store.formattingToolbar, !store.hasLoadError),
            .navigationToggle("login_style", ru ? "Экран входа NebulaGram" : "NebulaGram welcome screen", store.loginStyle, !store.hasLoadError),
            .category(23, ru ? "Предпросмотр меню" : "Menu preview", ru ? "Сообщение, анимация и кнопки" : "Message, animation and buttons", "rectangle.stack"),
            .category(24, ru ? "Профиль и анимация открытия" : "Profile and opening animation", ru ? "Превью, переход из имени или аватарки" : "Preview, transition from name or photo", "person.crop.rectangle"),
            .category(22, ru ? "Фильтр сообщений" : "Message filter", ru ? "Слова, фразы и исключения" : "Words, phrases and exceptions", "line.3.horizontal.decrease.circle"),
            .category(20, ru ? "Сообщения и медиа" : "Messages and media", ru ? "Обводка пузырей, пересылка и голосовые" : "Bubble outlines, forwarding and voice messages", "bubble.left.and.bubble.right"),
            .category(21, ru ? "Данные профиля" : "Profile information", ru ? "Номер и DC фотографии" : "Phone number and photo data center", "person.crop.circle"),
            .category(27, ru ? "Панель папок" : "Folder panel", ru ? "Стекло, обычная или минимальная" : "Glass, solid or minimal", "rectangle.bottomthird.inset.filled"),
            .category(28, ru ? "Расположение папок" : "Folder position", ru ? "Сверху или снизу" : "Top or bottom", "arrow.up.arrow.down"),
            .category(26, ru ? "Формат ID" : "ID format", "Telegram / Bot API", "number"),
            .category(25, ru ? "Синхронизация настроек" : "Settings sync", ru ? "Через Избранное между устройствами" : "Across devices via Saved Messages", "arrow.triangle.2.circlepath"),
            .category(19, ru ? "Браузер и блокировка рекламы" : "Browser and ad blocking", ru ? "Фильтры и исключения сайтов" : "Filters and excluded sites", "globe"),
            .category(17, ru ? "Перевод в реальном времени" : "Real-time translation", ru ? "Входящие, мой текст, языки, кнопка ИИ" : "Incoming, typing, languages, AI button", "character.bubble"),
            .category(16, ru ? "Уведомления и действия" : "Notifications and actions", ru ? "Упоминания, сохранение, защита" : "Mentions, saving, protection", "bell.badge"),
            .category(29, ru ? "Метки в Избранном" : "Saved Messages labels", ru ? "Ваши метки и сохранённые сообщения" : "Your labels and saved messages", "tag"),
            .category(9, ru ? "Задачи" : "Tasks", "", "checkmark.circle"),
            .category(10, ru ? "Поведение чатов" : "Chat behavior", ru ? "Архив, вибрация, снег, иней и пересылка" : "Archive, vibration, snow, frost and forwarding", "bolt.circle"),
            .category(11, ru ? "Архивация историй" : "Story archiving", "", "circle.dotted.circle"),
            .ai(ru ? "Искусственный интеллект" : "AI assistant"),
            .category(4, ru ? "Папки" : "Folders", ru ? "Стекло, вкладки и счётчики" : "Glass, tabs and counters", "folder"),
            .category(8, ru ? "Профиль" : "Profile", ru ? "Фото, фон и информация" : "Photo, background and details", "person.crop.circle"),
            .category(30, ru ? "ИИ и аудио" : "AI and audio", ru ? "Ассистент, перевод и голоса" : "Assistant, translation and voices", "sparkles"),
            .category(31, ru ? "Аккаунты" : "Accounts", ru ? "Поиск, порядок и переключение" : "Search, order and switching", "person.2"),
            .category(32, ru ? "Аудио и голоса" : "Audio and voices", ru ? "Расшифровка, Aa и озвучивание" : "Transcription, Aa and speech", "waveform"),
            .buildInfo(ru ? "О сборке" : "Build information"),
            .memory(ru ? "Память приложения" : "App memory")
        ]
        func isChatOption(_ entry: NebulaSettingsEntry) -> Bool {
            switch entry {
            case .widePosts, .stories:
                return true
            case let .category(index, _, _, _): return [8, 9, 10, 11, 12, 16, 20, 22, 23, 29, 34, 35].contains(index)
            case let .navigationToggle(key, _, _, _):
                return key.hasPrefix("reply_") || ["formatting_toolbar", "hide_dividers", "hide_send_as", "hide_attach_camera", "menu_search", "menu_mute",
                    "menu_call", "menu_video", "unlimited_selection", "centered_chat_header", "adaptive_chat_header", "floating_chat_header_v2", "header_unread", "message_menu_blur", "disable_next_channel", "seconds_in_time", "hide_search_field"].contains(key)
            default:
                return false
            }
        }
        func isAiOption(_ entry: NebulaSettingsEntry) -> Bool {
            switch entry {
            case .ai: return true
            case let .category(index, _, _, _): return index == 17 || index == 32
            default: return false
            }
        }
        func isNavigationOption(_ entry: NebulaSettingsEntry) -> Bool {
            switch entry {
            case .navigation, .contacts, .category(4, _, _, _), .category(40, _, _, _): return true
            case let .navigationToggle(key, _, _, _):
                return ["bottom_bar", "bottom_bar_profile", "bottom_bar_settings", "tab_labels", "compact_bottom_bar",
                    "hide_home_camera", "hide_home_compose", "home_nebulalink", "tabs_hide_on_scroll"].contains(key)
            default: return false
            }
        }
        func isFolderOption(_ entry: NebulaSettingsEntry) -> Bool {
            if entry.section == 2 { return true }
            if case let .navigationToggle(key, _, _, _) = entry {
                return ["folder_title", "folder_outline", "hide_all_chats", "center_home"].contains(key)
            }
            return false
        }
        if store.expressive {
            entries.removeAll { entry in
                if case .glass = entry { return true }
                if case let .navigationToggle(key, _, _, _) = entry {
                    return ["centered_chat_header", "adaptive_chat_header", "floating_chat_header_v2"].contains(key)
                }
                return false
            }
        }
        let searching = !query.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
        if page == 0 {
            entries.removeAll { if case .search = $0 { return true } else { return false } }
            let rootEntries: [NebulaSettingsEntry] = [
                .shortcuts(iconName.isEmpty ? nil : iconName, store.compactBottomBar, store.showTabLabels, ru),
                .chatHeader(0, ru ? "Подключение и аккаунт" : "Connection and account"),
                .link("NebulaLink"),
                .chatHeader(20, ru ? "Интерфейс" : "Interface"),
                .group(20, 2, ru ? "Оформление" : "Appearance", ru ? "Тема, стекло, значки и анимации" : "Theme, glass, icons and motion", "paintpalette"),
                .group(20, 3, ru ? "Чаты" : "Chats", ru ? "Шапка, пузыри, поле ввода и меню сообщений" : "Header, bubbles, composer and message menu", "bubble.left"),
                .group(20, 7, ru ? "Навигация" : "Navigation", ru ? "Нижняя панель и папки" : "Bottom bar and folders", "rectangle.bottomthird.inset.filled"),
                .chatHeader(21, ru ? "Медиа и помощники" : "Media and assistants"),
                .group(21, 39, ru ? "Плеер и мини-плеер" : "Player and mini player", ru ? "Обложка, кнопки и жесты" : "Artwork, controls and gestures", "music.note"),
                .group(21, 30, ru ? "ИИ и перевод" : "AI and translation", ru ? "Ассистент, перевод, расшифровка и голоса" : "Assistant, translation, transcription and voices", "sparkles"),
                .group(0, 31, ru ? "Аккаунты" : "Accounts", ru ? "Поиск, порядок и переключение" : "Search, order and switching", "person.2"),
                .group(0, 1, ru ? "Основные" : "General", ru ? "Поведение приложения и копия настроек" : "App behavior and settings backup", "gearshape"),
                .chatHeader(23, ru ? "О NebulaGram" : "About NebulaGram"),
                .group(23, 18, ru ? "О приложении" : "About", ru ? "Версия, значки, сообщество и поддержка" : "Version, badges, community and support", "info.circle")
            ]
            if searching {
                // Keep the landing labels searchable without duplicating Accounts or AI.
                for rootEntry in rootEntries {
                    guard case let .group(_, index, title, _, _) = rootEntry,
                          NebulaSettingsSearch.matches(query, in: title) else { continue }
                    entries.removeAll { entry in
                        if case let .category(destination, _, _, _) = entry { return destination == index }
                        return false
                    }
                    entries.append(rootEntry)
                }
            } else {
                entries = rootEntries
            }
        } else {
            entries = entries.filter { entry in
                if case .search = entry { return true }
                switch page {
                case 1:
                    if case .category(19, _, _, _) = entry { return true }
                    if case .category(25, _, _, _) = entry { return true }
                    if case .category(26, _, _, _) = entry { return true }
                    if case .memory = entry { return true }
                    if case .history = entry { return true }
                    if case .clearHistory = entry { return true }
                    return false
                case 2: return entry.section == 1 && !isChatOption(entry) && !isNavigationOption(entry) && !isFolderOption(entry)
                case 3: return isChatOption(entry)
                case 30: return isAiOption(entry)
                case 4: return isFolderOption(entry)
                case 6: return entry.section == 4
                case 7: return isNavigationOption(entry)
                case 8: return entry.section == 5
                case 18:
                    switch entry { case .support, .community, .buildInfo: return true; default: return false }
                default: return false
                }
            }
            if page == 2 && !UIAccessibility.isReduceMotionEnabled {
                entries.append(.transitionPreview(store.transitionStyle, ru))
            }
            if page == 3 {
                let titles = ru ? ["Список чатов", "Заголовок и меню", "Ввод сообщения", "Сообщения", "Истории"] : ["Chat list", "Header and menu", "Composer", "Messages", "Stories"]
                for (index, title) in titles.enumerated() { entries.append(.chatHeader(6 + index, title)) }
            }
            if page == 7 { entries.append(.appearanceHeader(ru ? "Нижняя панель" : "Bottom bar")) }
            if page == 1 {
                entries.append(.category(6, ru ? "Перенос настроек" : "Transfer", ru ? "Импорт и экспорт" : "Import and export", "square.and.arrow.up"))
            }
        }
        if page != 0 && !searching {
            let appVersion = Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? ""
            let appBuild = Bundle.main.object(forInfoDictionaryKey: "CFBundleVersion") as? String ?? ""
            let descriptions: [Int: (String, String, String)] = [
                1: ("gearshape", ru ? "Основные" : "General", ru ? "Настройте поведение приложения" : "Make the app work your way"),
                2: ("paintpalette", ru ? "Оформление" : "Appearance", ru ? "Настройте цвета, стекло и значки" : "Choose colors, glass and icons"),
                3: ("bubble.left.and.bubble.right", ru ? "Чаты и сообщения" : "Chats and messages", ru ? "Ввод, действия, камера и задачи" : "Composer, actions, camera and tasks"),
                30: ("sparkles", ru ? "ИИ и аудио" : "AI and audio", ru ? "Выберите сервисы перевода, распознавания и голоса" : "Choose translation, transcription and speech services"),
                4: ("folder", ru ? "Папки" : "Folders", ru ? "Соберите нужные чаты вместе" : "Keep related chats together"),
                6: ("🔄", ru ? "Перенос настроек" : "Transfer", ru ? "Сохраните оформление и предпочтения" : "Save your appearance and preferences"),
                7: ("rectangle.bottomthird.inset.filled", ru ? "Навигация" : "Navigation", ru ? "Нижняя панель и быстрые действия" : "Bottom bar and quick actions"),
                8: ("person.crop.circle", ru ? "Профиль" : "Profile", ru ? "Настройте содержимое и оформление" : "Choose content and appearance"),
                18: ("🚀", "NebulaGram", (ru ? "Общение, перевод и NebulaLink" : "Messaging, translation and NebulaLink") + "\n" + (ru ? "Версия " : "Version ") + appVersion + " · " + appBuild)
            ]
            if let intro = descriptions[page] { entries.append(.introduction(intro.0, intro.1, intro.2)) }
        }
        if searching {
            let matches = entries.filter { entry in
                guard let title = entry.searchableText else { return false }
                return NebulaSettingsSearch.matches(query, in: title)
            }
            let sections = Set(matches.map { $0.section })
            entries = entries.filter { entry in
                if case .search = entry { return true }
                return matches.contains(where: { $0.stableId == entry.stableId })
                    || entry.isHeader && sections.contains(entry.section)
            }
            if matches.isEmpty { entries.append(.empty(ru ? "Ничего не найдено" : "No settings found")) }
        }
        // The folder hint is filtered out elsewhere. A failed write must be visible
        // on the screen where it happened, even when searching for a toggle.
        if failed || store.hasLoadError {
            let warning = ru ? "Не удалось прочитать или сохранить настройки. Сохранённые данные не сброшены."
                : "Could not read or save preferences. Stored data has not been reset."
            if let index = entries.firstIndex(where: { entry in
                if case .footer = entry { return true }
                return false
            }) {
                entries[index] = .footer(footer + "\n\n" + warning)
            } else {
                entries.append(.footer(warning))
            }
        }
        entries.sort()
        let data = ItemListPresentationData(presentationData)
        let pageTitles: [Int: (String, String)] = [
            1: ("Основные", "General"),
            2: ("Оформление", "Appearance"),
            3: ("Чаты и инструменты", "Chats and tools"),
            4: ("Папки", "Folders"),
            6: ("Перенос настроек", "Transfer"),
            7: ("Навигация", "Navigation"),
            8: ("Профиль", "Profile"),
            18: ("О приложении", "About"),
            30: ("ИИ и перевод", "AI and translation")
        ]
        let titles = pageTitles[page] ?? ("Настройки NebulaGram", "NebulaGram Settings")
        let title = ru ? titles.0 : titles.1
        let state = ItemListControllerState(presentationData: data, title: .text(title), leftNavigationButton: nil, rightNavigationButton: nil, backNavigationButton: ItemListBackButton(title: presentationData.strings.Common_Back))
        return (state, (ItemListNodeState(presentationData: data, entries: entries, style: .blocks, animateChanges: false), arguments))
    }
    let controller = ItemListController(context: context, state: signal)
    controller.nebulaPinnedSearch = pinnedSearch
    arguments.updateSectionInsets = { [weak controller] in
        controller?.additionalSectionInset = NebulaExpressive.iosSections ? 3.0 : 0.0
    }
    arguments.updateSectionInsets?()
    transfer.host = controller
    arguments.openCategory = { [weak controller] index in
        guard let controller else { return }
        if index == 39 || index == 40 {
            guard controller.presentedViewController == nil else { return }
            let data = context.sharedContext.currentPresentationData.with { $0 }
            let picker = NebulaPlaybackController(russian: data.strings.baseLanguageCode.hasPrefix("ru"), theme: data.theme, navigationOnly: index == 40)
            controller.present(UINavigationController(rootViewController: picker), animated: true)
            return
        }
        if index == 38 {
            guard controller.presentedViewController == nil else { return }
            let data = context.sharedContext.currentPresentationData.with { $0 }
            let picker = NebulaMediaProgressPicker(russian: data.strings.baseLanguageCode.lowercased().hasPrefix("ru"), theme: data.theme) {
                loadingStyle.set($0)
            }
            controller.present(UINavigationController(rootViewController: picker), animated: true)
            return
        }
        if index == 36 {
            let data = context.sharedContext.currentPresentationData.with { $0 }
            controller.present(UINavigationController(rootViewController: NebulaMediaSizeController(russian: data.strings.baseLanguageCode.hasPrefix("ru"), theme: data.theme)), animated: true)
            return
        }
        if index == 35 {
            let ru = context.sharedContext.currentPresentationData.with { $0 }.strings.baseLanguageCode.hasPrefix("ru")
            controller.present(UINavigationController(rootViewController: NebulaPrivacyController(context: context, russian: ru, mode: 3)), animated: true)
            return
        }
        if index == 34 {
            let ru = context.sharedContext.currentPresentationData.with { $0 }.strings.baseLanguageCode.hasPrefix("ru")
            controller.present(UINavigationController(rootViewController: NebulaEditHistoryController(context: context, russian: ru)), animated: true)
            return
        }
        if index == 33 {
            let ru = context.sharedContext.currentPresentationData.with { $0 }.strings.baseLanguageCode.hasPrefix("ru")
            controller.present(UINavigationController(rootViewController: NebulaLocalPinsController(context: context, russian: ru)), animated: true)
            return
        }
        if index == 31 {
            controller.present(UINavigationController(rootViewController: NebulaAccountsController(context: context)), animated: true)
            return
        }
        if index == 32 {
            let data = context.sharedContext.currentPresentationData.with { $0 }
            controller.present(UINavigationController(rootViewController: NebulaAudioSettingsController(russian: data.strings.baseLanguageCode.hasPrefix("ru"), theme: data.theme, context: context)), animated: true)
            return
        }
        if index == 14 {
            let data = context.sharedContext.currentPresentationData.with { $0 }
            controller.present(UINavigationController(rootViewController: NebulaIconPacksController(russian: data.strings.baseLanguageCode.hasPrefix("ru"), theme: data.theme)), animated: true); return
        }
        if index == 14 || index == 15 {
            let data = context.sharedContext.currentPresentationData.with { $0 }
            let ru = data.strings.baseLanguageCode.hasPrefix("ru")
            let icons = index == 14
            NebulaChoiceController.show(from: controller,
                title: icons ? (ru ? "Значки интерфейса" : "Interface icons") : (ru ? "Переключатели" : "Switches"),
                choices: icons ? ["Telegram", "Cupertino", "Solar"] : (ru ? ["Системные", "Округлые", "Компактные", "Минималистичные", "Контурные"] : ["System", "Rounded", "Compact", "Minimal", "Outline"]),
                selected: icons ? store.iconPack : store.switchStyle,
                detail: icons ? (ru ? "Перезапустите приложение, чтобы обновить значки на всех экранах." : "Restart the app to update icons on every screen.") : nil,
                russian: ru, theme: data.theme) { value in
                    do { try store.set(.integer(value), for: icons ? "icon_pack" : "switch_style"); writeFailed.set(false) }
                    catch { writeFailed.set(true) }
                }
            return
        }
        if index == 23 || index == 24 {
            controller.present(UINavigationController(rootViewController: NebulaPresentationPreviewController(context: context, profile: index == 24)), animated: true); return
        }
        if index == 22 {
            let filter = NebulaMessageFilterController(context: context) { [weak controller] completion in
                guard let host = controller?.presentedViewController else { return }
                let picker = context.sharedContext.makePeerSelectionController(PeerSelectionControllerParams(context: context,
                    filter: [.doNotSearchMessages], hasContactSelector: false))
                let navigation = NavigationController(mode: .single, theme: NavigationControllerTheme(presentationTheme: context.sharedContext.currentPresentationData.with { $0 }.theme))
                picker.peerSelected = { [weak navigation] peer, _ in
                    completion(peer.id.toInt64(), peer.compactDisplayTitle); navigation?.dismiss(animated: true)
                }
                navigation.setViewControllers([picker], animated: false); host.present(navigation, animated: true)
            }
            controller.present(UINavigationController(rootViewController: filter), animated: true); return
        }
        if index == 20 || index == 21 {
            controller.present(UINavigationController(rootViewController: NebulaMessageControlsController(context: context, profile: index == 21)), animated: true)
            return
        }
        if index == 27 || index == 28 {
            let data = context.sharedContext.currentPresentationData.with { $0 }
            let ru = data.strings.baseLanguageCode.hasPrefix("ru")
            let panel = index == 27
            NebulaChoiceController.show(from: controller,
                title: panel ? (ru ? "Панель папок" : "Folder panel") : (ru ? "Расположение папок" : "Folder position"),
                choices: panel ? (ru ? ["Как в Swiftgram · снизу", "Жидкое стекло", "Обычная", "Минимальная"] : ["Like Swiftgram · bottom", "Liquid Glass", "Solid", "Minimal"]) : (ru ? ["Сверху", "Снизу"] : ["Top", "Bottom"]),
                selected: panel ? (store.folderPanelStyle == 0 && NebulaBehaviorPreferences.shared.folderTabsBottom && !store.folderOutline ? 0 : store.folderPanelStyle + 1) : (NebulaBehaviorPreferences.shared.folderTabsBottom ? 1 : 0), russian: ru, theme: data.theme) { value in
                    if panel {
                        do {
                            try store.set(.integer(max(0, value - 1)), for: "folder_panel_style")
                            if value == 0 {
                                try store.set(.boolean(false), for: "folder_outline")
                                NebulaBehaviorPreferences.shared.setFolderTabsBottom(true)
                            }
                            writeFailed.set(false)
                        } catch { writeFailed.set(true) }
                    }
                    else { NebulaBehaviorPreferences.shared.setFolderTabsBottom(value == 1) }
                }
            return
        }
        if index == 26 {
            let data = context.sharedContext.currentPresentationData.with { $0 }
            let ru = data.strings.baseLanguageCode.hasPrefix("ru")
            NebulaChoiceController.show(from: controller, title: ru ? "Формат ID" : "ID format",
                choices: ["Telegram", "Bot API"], selected: NebulaMessagePreferences.shared.botApiIds ? 1 : 0,
                detail: ru ? "ID можно скопировать в профиле. Bot API использует отрицательные номера групп и каналов." : "Copy the ID from a profile. Bot API uses negative group and channel identifiers.",
                russian: ru, theme: data.theme) { NebulaMessagePreferences.shared.setBotApiIds($0 == 1) }
            return
        }
        if index == 25 {
            controller.present(UINavigationController(rootViewController: NebulaCloudSettingsController(context: context)), animated: true); return
        }
        if index == 19 {
            controller.present(UINavigationController(rootViewController: NebulaBrowserController(context: context)), animated: true)
            return
        }
        if index == 17 {
            let data = context.sharedContext.currentPresentationData.with { $0 }
            let ru = data.strings.baseLanguageCode.hasPrefix("ru")
            let translation = NebulaTranslationController(account: String(context.account.peerId.toInt64()), peer: nil, russian: ru, theme: data.theme)
            translation.chooseChat = { [weak translation] in
                guard let translation else { return }
                let picker = context.sharedContext.makePeerSelectionController(PeerSelectionControllerParams(context: context,
                    filter: [.excludeSecretChats, .doNotSearchMessages], hasContactSelector: false))
                let navigation = NavigationController(mode: .single, theme: NavigationControllerTheme(presentationTheme: data.theme))
                picker.peerSelected = { [weak translation, weak navigation] peer, _ in
                    navigation?.dismiss(animated: true, completion: {
                        guard let translation else { return }
                        translation.navigationController?.pushViewController(NebulaTranslationController(
                            account: String(context.account.peerId.toInt64()), peer: String(peer.id.toInt64()), russian: ru, theme: data.theme), animated: true)
                    })
                }
                navigation.setViewControllers([picker], animated: false)
                translation.present(navigation, animated: true)
            }
            controller.present(NebulaToolsNavigationController(root: translation), animated: true)
            return
        }
        if index == 16 {
            let behavior = NebulaBehaviorController(context: context) { [weak controller] writable, completion in
                guard let controller, let host = controller.presentedViewController else { return }
                let picker = context.sharedContext.makePeerSelectionController(PeerSelectionControllerParams(context: context,
                    filter: writable ? [.onlyWriteable, .excludeDisabled, .excludeSecretChats, .doNotSearchMessages] : [.excludeSecretChats, .doNotSearchMessages], hasContactSelector: false))
                picker.peerSelected = { [weak picker] peer, _ in
                    completion(peer.id.toInt64(), peer.compactDisplayTitle)
                    picker?.dismiss()
                }
                let navigation = NavigationController(mode: .single, theme: NavigationControllerTheme(presentationTheme: context.sharedContext.currentPresentationData.with { $0 }.theme))
                navigation.setViewControllers([picker], animated: false)
                host.present(navigation, animated: true)
            }
            controller.present(UINavigationController(rootViewController: behavior), animated: true)
            return
        }
        if index == 12 {
            let data = context.sharedContext.currentPresentationData.with { $0 }
            let ru = data.strings.baseLanguageCode.hasPrefix("ru")
            NebulaChoiceController.show(from: controller, title: ru ? "Двойное нажатие" : "Double tap",
                choices: ru ? ["Реакция", "Редактировать", "Ответить", "Копировать", "Ничего"] : ["React", "Edit", "Reply", "Copy", "Nothing"],
                selected: store.ownDoubleTap, russian: ru, theme: data.theme) { value in
                    do { try store.set(.integer(value), for: "own_double_tap"); writeFailed.set(false) }
                    catch { writeFailed.set(true) }
                }
            return
        }
        if index == 37 {
            let data = context.sharedContext.currentPresentationData.with { $0 }
            controller.present(UINavigationController(rootViewController: NebulaFontController(russian: data.strings.baseLanguageCode.hasPrefix("ru"), theme: data.theme)), animated: true)
            return
        }
        if index == 13 {
            let data = context.sharedContext.currentPresentationData.with { $0 }
            controller.present(UINavigationController(rootViewController: NebulaAvatarSettingsController(russian: data.strings.baseLanguageCode.hasPrefix("ru"), theme: data.theme)), animated: true)
            return
        }
        if index == 10 || index == 11 {
            let data = context.sharedContext.currentPresentationData.with { $0 }
            controller.present(UINavigationController(rootViewController: NebulaPrivacyController(context: context, russian: data.strings.baseLanguageCode.hasPrefix("ru"), mode: index == 10 ? 1 : 2)), animated: true)
            return
        }
        if index == 29 {
            controller.present(NebulaToolsNavigationController(root: NebulaSavedTagsController(context: context)), animated: true)
            return
        }
        if index == 9 {
            let data = context.sharedContext.currentPresentationData.with { $0 }
            controller.present(UINavigationController(rootViewController: NebulaTasksController(accountId: String(context.account.peerId.toInt64()), russian: data.strings.baseLanguageCode.hasPrefix("ru"), theme: data.theme, context: context)), animated: true)
            return
        }
        guard (1...8).contains(index) || index == 18 || index == 30 else { return }
        (controller.navigationController as? NavigationController)?.pushViewController(
            nebulaSettingsController(context: context, page: index))
    }
    arguments.updateKey = { key, value in
        if key == "home_nebulalink" { NebulaHomeLink.setEnabled(value); return }
        if key == "tabs_hide_on_scroll" { NebulaTabScroll.setEnabled(value); return }
        do { try store.set(.boolean(value), for: key);writeFailed.set(false) }
        catch { writeFailed.set(true) }
    }
    arguments.clearHistory = { [weak controller] in
        guard let controller = controller else { return }
        let ru = context.sharedContext.currentPresentationData.with { $0 }.strings.baseLanguageCode.lowercased().hasPrefix("ru")
        let alert = UIAlertController(title: ru ? "Очистить историю поиска настроек?" : "Clear settings search history?", message: nil, preferredStyle: .alert)
        alert.addAction(UIAlertAction(title: ru ? "Отмена" : "Cancel", style: .cancel))
        alert.addAction(UIAlertAction(title: ru ? "Очистить" : "Clear", style: .destructive) { _ in clearRecentSettingsSearchItems(engine: context.engine) })
        controller.present(alert, animated: true)
    }
    arguments.openLink = { [weak controller] in
        guard let controller = controller, controller.presentedViewController == nil else { return }
        NebulaLinkService.shared.configure(accountManager: context.sharedContext.accountManager)
        let ru = context.sharedContext.currentPresentationData.with { $0 }.strings.baseLanguageCode.lowercased().hasPrefix("ru")
        controller.present(UINavigationController(rootViewController: nebulaLinkController(context: context, russian: ru)), animated: true)
    }
    arguments.openNavigation = { [weak controller] in
        guard let controller = controller else { return }
        let ru = context.sharedContext.currentPresentationData.with { $0 }.strings.baseLanguageCode.hasPrefix("ru")
        let keys = ["chats", "contacts", "settings", "profile"]
        NebulaChoiceController.show(from: controller, title: ru ? "Первой показывать" : "Show first",
            choices: ru ? ["Чаты", "Контакты", "Настройки", "Профиль"] : ["Chats", "Contacts", "Settings", "Profile"],
            selected: keys.firstIndex(of: store.bottomTabOrder.first ?? "chats"),
            detail: ru ? "Звонки остаются рядом с контактами." : "Calls remain next to Contacts.", russian: ru,
            theme: context.sharedContext.currentPresentationData.with { $0 }.theme) { index in
                var order = store.bottomTabOrder; order.removeAll { $0 == keys[index] }; order.insert(keys[index], at: 0)
                do { try store.set(.string(order.joined(separator: ",")), for: "bottom_bar_order"); writeFailed.set(false) }
                catch { writeFailed.set(true) }
            }
    }
    arguments.openGlass = { [weak controller] in
        guard let controller = controller, controller.presentedViewController == nil else { return }
        let ru = context.sharedContext.currentPresentationData.with { $0 }.strings.baseLanguageCode.lowercased().hasPrefix("ru")
        controller.present(UINavigationController(rootViewController: NebulaGlassController(russian: ru,
            theme: context.sharedContext.currentPresentationData.with { $0 }.theme)), animated: true)
    }
    arguments.openAi = { [weak controller] in
        guard let controller = controller, controller.presentedViewController == nil else { return }
        let ru = context.sharedContext.currentPresentationData.with { $0 }.strings.baseLanguageCode.lowercased().hasPrefix("ru")
        controller.present(UINavigationController(rootViewController: NebulaAiController(russian: ru,
            theme: context.sharedContext.currentPresentationData.with { $0 }.theme, account: String(context.account.peerId.toInt64()), context: context)), animated: true)
    }
    arguments.openSupport = { [weak controller] in
        guard let controller = controller, controller.presentedViewController == nil else { return }
        let presentation = context.sharedContext.currentPresentationData.with { $0 }
        controller.present(UINavigationController(rootViewController: NebulaSupportController(
            russian: presentation.strings.baseLanguageCode.lowercased().hasPrefix("ru"),
            theme: presentation.theme, context: context, openCommunity: { [weak controller] id in
                controller?.dismiss(animated: true, completion: { [weak controller] in
                    (controller?.navigationController as? NavigationController)?.pushViewController(context.sharedContext.makeCommunityViewScreen(context: context, communityId: id, mode: .sheet))
                })
            })), animated: true)
    }
    arguments.openCommunity = { [weak controller] in
        guard let controller else { return }
        guard let peer = communityPeer else { communityReload.set(0); return }
        (controller.navigationController as? NavigationController)?.pushViewController(
            context.sharedContext.makeCommunityViewScreen(context: context, communityId: peer.id, mode: .sheet))
    }
    arguments.openIcons = { [weak controller] in
        guard let controller = controller, controller.presentedViewController == nil else { return }
        let data = context.sharedContext.currentPresentationData.with { $0 }
        let ru = data.strings.baseLanguageCode.lowercased().hasPrefix("ru")
        let picker = NebulaIconController(russian: ru, theme: data.theme)
        picker.didChange = { iconChoice.set(UIApplication.shared.alternateIconName ?? "") }
        controller.present(UINavigationController(rootViewController: picker), animated: true)
    }
    arguments.openBuildInfo = { [weak controller] in
        guard let controller = controller, controller.presentedViewController == nil else { return }
        let ru = context.sharedContext.currentPresentationData.with { $0 }.strings.baseLanguageCode.lowercased().hasPrefix("ru")
        controller.present(UINavigationController(rootViewController: NebulaBuildInfoController(context: context, russian: ru)), animated: true)
    }
    arguments.openMemory = { [weak controller] in
        guard let controller = controller, controller.presentedViewController == nil else { return }
        let ru = context.sharedContext.currentPresentationData.with { $0 }.strings.baseLanguageCode.lowercased().hasPrefix("ru")
        controller.present(UINavigationController(rootViewController: NebulaMemoryController(context: context, russian: ru)), animated: true)
    }
    arguments.openTransitions = { [weak controller] in
        guard let controller = controller else { return }
        let ru = context.sharedContext.currentPresentationData.with { $0 }.strings.baseLanguageCode.lowercased().hasPrefix("ru")
        NebulaChoiceController.show(from: controller, title: ru ? "Анимация переходов" : "Transition animation",
            choices: ru ? ["Стандартная", "Системная", "Spring"] : ["Standard", "System", "Spring"], selected: store.transitionStyle,
            detail: ru ? "При включённом уменьшении движения iOS переходы остаются без анимации." : "Reduce Motion turns these animations off.", russian: ru,
            theme: context.sharedContext.currentPresentationData.with { $0 }.theme) { style in
                do { try store.set(.integer(style), for: "fragment_transition_style"); writeFailed.set(false) }
                catch { writeFailed.set(true) }
            }
    }
    arguments.openFolderStyle = { [weak controller] in
        guard let controller = controller else { return }
        let ru = context.sharedContext.currentPresentationData.with { $0 }.strings.baseLanguageCode.lowercased().hasPrefix("ru")
        NebulaChoiceController.show(from: controller, title: ru ? "Стиль папок" : "Folder style",
            choices: ru ? ["Названия", "Только значки", "Значки и названия"] : ["Titles", "Icons only", "Icons and titles"],
            selected: max(0, min(2, store.folderStyle)), russian: ru,
            theme: context.sharedContext.currentPresentationData.with { $0 }.theme) { style in
                do { try store.set(.integer(style), for: "folder_style"); writeFailed.set(false) }
                catch { writeFailed.set(true) }
            }
    }
    arguments.openExpressive = { [weak controller] in
        guard let controller, controller.presentedViewController == nil else { return }
        let data = context.sharedContext.currentPresentationData.with { $0 }
        controller.present(UINavigationController(rootViewController: NebulaExpressiveController(
            russian: data.strings.baseLanguageCode.lowercased().hasPrefix("ru"), theme: data.theme)), animated: true)
    }
    return controller
}
