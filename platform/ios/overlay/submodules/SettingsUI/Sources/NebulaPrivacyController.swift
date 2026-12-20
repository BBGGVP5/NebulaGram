import Display
import Foundation
import UIKit
import NebulaLinkUI
import TelegramCore
import TelegramUIPreferences
import SwiftSignalKit
import AccountContext
import NebulaSettingsContract
import TelegramPresentationData
import AsyncDisplayKit
import WallpaperBackgroundNode

/// Use the same non-chat renderer as Telegram's theme preview. The shared
/// theme, not any open conversation, owns this wallpaper. No chat or peer is read.
private final class NebulaWinterWallpaperView: UIView {
    private let node: WallpaperBackgroundNode
    private var ready: Disposable?

    static func make(context: AccountContext) -> UIView? {
        let data = context.sharedContext.currentPresentationData.with { $0 }
        var wallpaper = data.chatWallpaper
        let shared = context.sharedContext.accountManager.mediaBox
        let local = context.account.postbox.mediaBox
        switch wallpaper {
        case let .image(representations, _):
            guard let image = largestImageRepresentation(representations),
                  shared.completedResourcePath(image.resource) != nil ||
                    local.completedResourcePath(image.resource) != nil else { return nil }
        case let .file(file):
            if shared.completedResourcePath(file.file.resource) == nil &&
                local.completedResourcePath(file.file.resource) == nil {
                // A missing pattern can still show its own palette, without a download.
                guard file.isPattern, let first = file.settings.colors.first else { return nil }
                wallpaper = file.settings.colors.count == 1 ? .color(first)
                    : .gradient(.init(id: nil, colors: file.settings.colors, settings: file.settings))
            }
        case .emoticon:
            return nil
        default:
            break
        }
        let node = createWallpaperBackgroundNode(context: context, forChatDisplay: false)
        node.updateIsLooping(false)
        node.update(wallpaper: wallpaper, animated: false)
        node.updateBubbleTheme(bubbleTheme: data.theme, bubbleCorners: data.chatBubbleCorners)
        return NebulaWinterWallpaperView(node: node)
    }

    private init(node: WallpaperBackgroundNode) {
        self.node = node
        super.init(frame: .zero)
        clipsToBounds = true
        node.view.alpha = 0
        addSubview(node.view)
        ready = (node.isReady |> filter { $0 } |> take(1) |> deliverOnMainQueue).start(next: { [weak self] _ in
            self?.node.view.alpha = 1
        })
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }
    deinit { ready?.dispose() }
    override func layoutSubviews() {
        super.layoutSubviews()
        guard !bounds.isEmpty else { return }
        node.frame = bounds
        node.updateLayout(size: bounds.size, displayMode: .aspectFill, transition: .immediate)
    }
}

/// Chat behavior, edit history and story settings.
final class NebulaPrivacyController: UITableViewController {
    private let context: AccountContext
    private let ru: Bool
    private let sections: [Int]
    private let mode: Int
    private var themeObservation: Disposable?
    private var account: Int64 { context.account.peerId.toInt64() }
    private var currentTheme: PresentationTheme { context.sharedContext.currentPresentationData.with { $0 }.theme }
    init(context: AccountContext, russian: Bool, mode: Int) {
        self.context = context; self.ru = russian; self.mode = mode
        self.sections = mode == 1 ? [7, 5, 9] : mode == 2 ? [8] : [10]
        super.init(style: .insetGrouped)
        title = mode == 1 ? (russian ? "Поведение чатов" : "Chat behavior") : mode == 2 ? (russian ? "Истории" : "Stories") : (russian ? "Скрыть строки чатов" : "Hide chat rows")
    }
    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }
    deinit {
        themeObservation?.dispose()
    }
    private func text(_ russian: String, _ english: String) -> String { ru ? russian : english }
    override func viewDidLoad() {
        super.viewDidLoad()
        applyAppearance(currentTheme)
        if mode == 1 {
            var previous = context.sharedContext.currentPresentationData.with { $0 }
            themeObservation = (context.sharedContext.presentationData |> deliverOnMainQueue).start(next: { [weak self] data in
                guard let self, previous.theme !== data.theme || previous.chatWallpaper != data.chatWallpaper else { return }
                previous = data
                self.applyAppearance(data.theme)
                self.tableView.reloadData()
            })
        }
        navigationItem.rightBarButtonItem = UIBarButtonItem(barButtonSystemItem: .done, target: self, action: #selector(close))
        tableView.rowHeight = UITableView.automaticDimension
        tableView.estimatedRowHeight = 60
    }
    private func applyAppearance(_ theme: PresentationTheme) {
        NebulaSettingsStyle.apply(theme: theme, to: self)
        tableView.backgroundColor = theme.list.blocksBackgroundColor
        tableView.separatorColor = theme.list.itemSecondaryTextColor.withAlphaComponent(0.12)
        view.tintColor = theme.list.itemAccentColor
        let navigationAppearance = UINavigationBarAppearance()
        navigationAppearance.configureWithOpaqueBackground()
        navigationAppearance.backgroundColor = theme.list.blocksBackgroundColor
        navigationAppearance.titleTextAttributes = [.foregroundColor: theme.list.itemPrimaryTextColor]
        navigationController?.navigationBar.standardAppearance = navigationAppearance
        navigationController?.navigationBar.scrollEdgeAppearance = navigationAppearance
    }
    @objc private func close() { dismiss(animated: true) }
    override func numberOfSections(in tableView: UITableView) -> Int { sections.count }
    override func tableView(_ tableView: UITableView, numberOfRowsInSection displaySection: Int) -> Int { let section = sections[displaySection]; return section == 7 ? 5 : section == 8 ? 3 : 1 }
    override func tableView(_ tableView: UITableView, titleForHeaderInSection displaySection: Int) -> String? {
        let section = sections[displaySection]
        return [5: text("Пересылка", "Forwarding"), 7: text("Чаты", "Chats"), 8: text("Истории", "Stories"), 9: text("Правки сообщений", "Message edits"), 10: text("Показ списка", "List presentation")][section]
    }
    override func tableView(_ tableView: UITableView, titleForFooterInSection displaySection: Int) -> String? {
        let section = sections[displaySection]
        if section == 10 { return text("Скрывает строки главного списка, архива и папок, истории в шапке и имена в экране «Аккаунты» NebulaGram. Открытые переписки, уведомления, другие профили и системные экраны не скрываются. Это оформление, а не блокировка доступа.", "Masks the main list, archive and folder rows, header stories and names in NebulaGram's Accounts screen. Open conversations, notifications, other profiles and system screens are not masked. This changes presentation, not access permissions.") }
        if section == 7 { return text("Архив можно вернуть из списка чатов. Снег и иней настраиваются отдельно на этом устройстве.", "You can reopen the archive from the chat list. Snow and frost are set separately on this device.") }
        if section == 8 { return text("Истории выбранных типов будут скрываться через штатный архив Telegram для этого аккаунта.", "Stories from selected peer types will be hidden using Telegram's native story archive for this account.") }
        if section == 5 { return text("Редактор текста и подписей в меню пересылки. Вложения и альбомы сохраняются. Копия без автора, отправка вручную.", "Edit text and captions from forwarding options. Keep attachments and albums. An anonymous copy, sent manually.") }
        return nil
    }
    override func tableView(_ tableView: UITableView, cellForRowAt displayPath: IndexPath) -> UITableViewCell {
        let indexPath = IndexPath(row: displayPath.row, section: sections[displayPath.section])
        let cell = UITableViewCell(style: .subtitle, reuseIdentifier: nil)
        let theme = currentTheme
        defer { NebulaSettingsStyle.finish(cell, theme: theme) }
        cell.textLabel?.font = .preferredFont(forTextStyle: .body)
        cell.textLabel?.adjustsFontForContentSizeCategory = true
        cell.textLabel?.numberOfLines = 0
        if indexPath.section == 10 {
            cell.textLabel?.text = text("Скрыть строки чатов", "Hide chat rows")
            cell.detailTextLabel?.text = text("Имена, фото и превью в списках", "Names, photos and previews in lists")
            let toggle = NebulaSwitchControl(); toggle.isOn = NebulaPresentationPrivacy.enabled
            toggle.addTarget(self, action: #selector(presentationChanged(_:)), for: .valueChanged)
            cell.accessoryView = toggle; cell.selectionStyle = .none
            NebulaSettingsHero.style(cell, symbol: "eye.slash")
            return cell
        }
        if indexPath.section == 9 {
            cell.textLabel?.text = text("История правок", "Edit history")
            cell.detailTextLabel?.text = text("Предыдущие версии на устройстве", "Previous versions on device")
            cell.accessoryType = .disclosureIndicator
            NebulaSettingsHero.style(cell, symbol: "clock.arrow.circlepath")
            return cell
        }
        if indexPath.section == 8 {
            let key = storyArchiveKey(indexPath.row)
            NebulaSettingsHero.style(cell, symbol: "circle.dotted.circle")
            cell.textLabel?.text = ru ? ["Автоматически архивировать истории", "Истории пользователей", "Истории каналов"][indexPath.row]
                : ["Automatically archive stories", "User stories", "Channel stories"][indexPath.row]
            let toggle = NebulaSwitchControl(); toggle.tag = indexPath.row
            toggle.isOn = UserDefaults.standard.object(forKey: key) == nil && indexPath.row == 1
                || UserDefaults.standard.bool(forKey: key)
            toggle.isEnabled = indexPath.row == 0 || UserDefaults.standard.bool(forKey: storyArchiveKey(0))
            toggle.addTarget(self, action: #selector(storyArchiveChanged(_:)), for: .valueChanged)
            cell.accessoryView = toggle; cell.selectionStyle = .none
            return cell
        }
        if indexPath.section == 7 {
            if indexPath.row == 4 {
                let sample = NebulaWinterPreview(accent: theme.list.itemAccentColor,
                    surface: theme.list.blocksBackgroundColor, russian: ru,
                    wallpaper: NebulaWinterWallpaperView.make(context: context))
                sample.translatesAutoresizingMaskIntoConstraints = false
                cell.selectionStyle = .none
                cell.contentView.addSubview(sample)
                let guide = cell.contentView.layoutMarginsGuide
                NSLayoutConstraint.activate([
                    sample.leadingAnchor.constraint(equalTo: guide.leadingAnchor),
                    sample.trailingAnchor.constraint(equalTo: guide.trailingAnchor),
                    sample.topAnchor.constraint(equalTo: guide.topAnchor),
                    sample.bottomAnchor.constraint(equalTo: guide.bottomAnchor),
                    sample.heightAnchor.constraint(equalToConstant: 112)
                ])
                return cell
            }
            NebulaSettingsHero.style(cell, symbol: indexPath.row == 0 ? "archivebox" : indexPath.row == 1 ? "hand.tap" : indexPath.row == 2 ? "snowflake" : "sparkles")
            if indexPath.row == 0 {
                cell.textLabel?.text = text("Архив в списке чатов", "Archive in chat list")
                cell.detailTextLabel?.text = text("Скрыть или показать", "Hide or show")
                cell.accessoryType = .disclosureIndicator
            } else if indexPath.row == 1 {
                cell.textLabel?.text = text("Отключить вибрацию в чатах", "Disable chat vibration")
                let toggle = NebulaSwitchControl()
                toggle.isOn = UserDefaults.standard.bool(forKey: "nebula.chat.disableHaptics")
                toggle.addTarget(self, action: #selector(chatHapticsChanged(_:)), for: .valueChanged)
                cell.accessoryView = toggle; cell.selectionStyle = .none
            } else {
                if indexPath.row == 2 {
                    cell.textLabel?.text = text("Погода в чатах", "Chat weather")
                    cell.detailTextLabel?.text = weatherTitles[NebulaWinter.weather]
                    cell.accessoryView = nil
                    cell.accessoryType = .disclosureIndicator
                    cell.selectionStyle = .default
                    return cell
                }
                let label = text("Иней и снежинки при нажатии", "Frost and flakes on tap")
                cell.textLabel?.text = label
                let toggle = NebulaSwitchControl()
                toggle.accessibilityLabel = label
                toggle.isOn = NebulaWinter.frost
                toggle.addTarget(self, action: #selector(edgeFrostChanged(_:)), for: .valueChanged)
                cell.accessoryView = toggle
                cell.selectionStyle = .none
            }
            return cell
        }
        if indexPath.section == 5 {
            NebulaSettingsHero.style(cell, symbol: "square.and.pencil")
            cell.textLabel?.text = text("Редактирование перед пересылкой", "Edit before forwarding")
            let toggle = NebulaSwitchControl()
            toggle.isOn = NebulaForwardEditing.shared.enabled
            toggle.addTarget(self, action: #selector(forwardEditingChanged(_:)), for: .valueChanged)
            cell.accessoryView = toggle; cell.selectionStyle = .none
            return cell
        }
        return cell
    }
    private func storyArchiveKey(_ row: Int) -> String {
        "nebula.story.archive.\(account).\(row)"
    }
    @objc private func storyArchiveChanged(_ toggle: NebulaSwitchControl) {
        UserDefaults.standard.set(toggle.isOn, forKey: storyArchiveKey(toggle.tag))
        if toggle.tag == 0, let displaySection = sections.firstIndex(of: 8) {
            tableView.reloadSections(IndexSet(integer: displaySection), with: .none)
        }
        NotificationCenter.default.post(name: Notification.Name("NebulaStoryArchiveSettingsChanged"), object: nil)
    }
    @objc private func chatHapticsChanged(_ toggle: NebulaSwitchControl) {
        UserDefaults.standard.set(toggle.isOn, forKey: "nebula.chat.disableHaptics")
    }
    @objc private func edgeFrostChanged(_ toggle: NebulaSwitchControl) {
        NebulaWinter.set(frost: toggle.isOn)
    }

    private var weatherTitles: [String] {
        ru ? ["Ясно", "Снег", "Дождь", "Гроза", "Туман"] : ["Clear", "Snow", "Rain", "Storm", "Fog"]
    }
    @objc private func forwardEditingChanged(_ toggle: NebulaSwitchControl) {
        NebulaForwardEditing.shared.enabled = toggle.isOn
    }
    @objc private func presentationChanged(_ toggle: NebulaSwitchControl) { NebulaPresentationPrivacy.setEnabled(toggle.isOn) }
    override func tableView(_ tableView: UITableView, didSelectRowAt displayPath: IndexPath) {
        let indexPath = IndexPath(row: displayPath.row, section: sections[displayPath.section])
        tableView.deselectRow(at: displayPath, animated: true)
        if indexPath.section == 7 && indexPath.row == 2 {
            NebulaChoiceController.show(from: self, title: text("Погода в чатах", "Chat weather"), choices: weatherTitles,
                selected: NebulaWinter.weather, russian: ru, theme: currentTheme) { [weak self] index in
                NebulaWinter.setWeather(index)
                self?.tableView.reloadData()
            }
            return
        }
        if indexPath.section == 7 && indexPath.row == 0 {
            NebulaChoiceController.show(from: self, title: text("Архив в списке чатов", "Archive in chat list"),
                choices: [text("Скрыть архив", "Hide archive"), text("Показать архив", "Show archive")],
                selected: nil, russian: ru, theme: currentTheme) { [weak self] index in
                guard let self = self else { return }
                let hidden = index == 0
                let _ = updateChatArchiveSettings(engine: self.context.engine, { settings in
                    var settings = settings
                    settings.isHiddenByDefault = hidden
                    return settings
                }).startStandalone()
            }
            return
        }
        if indexPath.section == 9 {
            navigationController?.pushViewController(NebulaEditHistoryController(context: context, russian: ru), animated: true)
            return
        }
    }
}
