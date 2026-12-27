import UIKit
import Display
import AccountContext
import TelegramPresentationData
import NebulaSettingsContract

final class NebulaMessageControlsController: UITableViewController {
    private let context: AccountContext
    private let theme: PresentationTheme
    private let ru: Bool
    private let profile: Bool
    private let prefs = NebulaMessagePreferences.shared
    private var keys: [String] { profile ? ["hide_profile_phone", "profile_photo_dc", "profile_registration"] : ["bubble_outline", "chat_preferences", "share_beautifully", "message_blur", "message_blur_tint", "edited_pencil", "forward_date", "direct_share", "voice_autoplay", "seek_interval", "pause_background_video", "disable_message_effects", "premium_effects", "reaction_effects", "instant_view", "typing_sparks", "typing_dust", "delete_dust", "delete_for_all", "selection_without_author"] }
    private lazy var hero = NebulaSettingsHero(symbol: profile ? "👤" : "💬", title: title ?? "", summary: ru ? (profile ? "Локальное отображение данных профиля" : "Отметки сообщений и воспроизведение") : (profile ? "Local profile presentation" : "Message labels and playback"), context: context, theme: theme)
    init(context: AccountContext, profile: Bool) {
        self.context = context; self.profile = profile
        let data = context.sharedContext.currentPresentationData.with { $0 }; theme = data.theme; ru = data.strings.baseLanguageCode.hasPrefix("ru")
        super.init(style: .insetGrouped); title = ru ? (profile ? "Данные профиля" : "Сообщения и медиа") : (profile ? "Profile information" : "Messages and media")
    }
    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }
    override func viewDidLoad() {
        super.viewDidLoad(); NebulaSettingsStyle.apply(theme: theme, to: self)
        tableView.rowHeight = UITableView.automaticDimension; tableView.estimatedRowHeight = 76
        navigationItem.leftBarButtonItem = UIBarButtonItem(barButtonSystemItem: .close, target: self, action: #selector(close))
    }
    override func viewDidLayoutSubviews() { super.viewDidLayoutSubviews(); hero.fit(in: tableView) }
    override func viewWillAppear(_ animated: Bool) { super.viewWillAppear(animated); hero.setPageVisible(true) }
    override func viewWillDisappear(_ animated: Bool) { super.viewWillDisappear(animated); hero.setPageVisible(false) }
    override func tableView(_ tableView: UITableView, numberOfRowsInSection section: Int) -> Int { keys.count }
    override func tableView(_ tableView: UITableView, titleForFooterInSection section: Int) -> String? {
        if !profile { return ru ? "Отметки и кнопки обновятся при следующем открытии чата. Отключение автовоспроизведения оставляет ручной переход к следующему голосовому." : "Labels and buttons update when you reopen the chat. With autoplay off, you can still advance manually." }
        return ru ? "Изменения оформления видны при следующем открытии чата или профиля. Номер скрывается только в вашем интерфейсе; настройки приватности Telegram не меняются." : "Presentation updates when you reopen the chat or profile. Phone hiding affects your interface only; Telegram privacy settings stay unchanged."
    }
    override func tableView(_ tableView: UITableView, cellForRowAt indexPath: IndexPath) -> UITableViewCell {
        let key = keys[indexPath.row]
        if key == "bubble_outline" {
            let cell = UITableViewCell(style: .subtitle, reuseIdentifier: nil)
            cell.textLabel?.text = ru ? "Пузыри сообщений" : "Message bubbles"
            cell.detailTextLabel?.text = ru ? "Обводка, толщина и цвета" : "Outline, thickness and colours"
            cell.accessoryType = .disclosureIndicator
            NebulaSettingsStyle.finish(cell, theme: theme)
            return cell
        }
        if key == "chat_preferences" {
            let cell = UITableViewCell(style: .subtitle, reuseIdentifier: nil)
            cell.textLabel?.text = ru ? "Сообщения и жесты" : "Messages and gestures"
            cell.detailTextLabel?.text = ru ? "Свайпы, вычисления, стикеры и счётчики" : "Swipe actions, arithmetic, stickers and badges"
            cell.accessoryType = .disclosureIndicator; NebulaSettingsStyle.finish(cell, theme: theme); return cell
        }
        let titles = ru ? ["share_beautifully": "Поделиться красиво", "selection_without_author": "Кнопка «Без авторства»", "message_blur": "Размытые сообщения", "profile_registration": "Месяц регистрации", "typing_sparks": "Частицы при наборе", "typing_dust": "Частицы при стирании текста", "delete_dust": "Эффект удаления сообщений", "message_blur_tint": "Плотность цвета пузыря", "edited_pencil": "Карандаш вместо «изменено»", "forward_date": "Дата исходного сообщения", "direct_share": "Кнопка быстрой пересылки", "voice_autoplay": "Следующее голосовое автоматически", "hide_profile_phone": "Скрывать цифры номера в профиле", "profile_photo_dc": "DC фотографии профиля", "seek_interval": "Шаг перемотки видео", "pause_background_video": "Пауза видео в фоне", "disable_message_effects": "Отключить эффекты сообщений", "premium_effects": "Эффекты Premium-стикеров", "reaction_effects": "Анимация реакций", "instant_view": "Открывать Instant View", "delete_for_all": "Удалять для всех по умолчанию"] : ["share_beautifully": "Share it beautifully", "selection_without_author": "Without author button", "message_blur": "Blurred messages", "profile_registration": "Registration month", "typing_sparks": "Particles while typing", "typing_dust": "Particles on backspace", "delete_dust": "Message deletion effect", "message_blur_tint": "Bubble tint density", "edited_pencil": "Pencil for edited messages", "forward_date": "Original forwarded date", "direct_share": "Quick forward button", "voice_autoplay": "Autoplay the next voice message", "hide_profile_phone": "Hide phone digits in profiles", "profile_photo_dc": "Profile photo DC", "seek_interval": "Video seek interval", "pause_background_video": "Pause background video", "disable_message_effects": "Disable message effects", "premium_effects": "Premium sticker effects", "reaction_effects": "Reaction animations", "instant_view": "Open Instant View", "delete_for_all": "Select delete for everyone by default"]
        let cell = UITableViewCell(style: .subtitle, reuseIdentifier: nil); cell.textLabel?.text = titles[key]
        if key == "share_beautifully" { cell.detailTextLabel?.text = ru ? "Оформлять сообщения карточкой на градиенте из меню инструментов" : "Render messages as a gradient card from the message tools menu" }
        if key == "selection_without_author" { cell.detailTextLabel?.text = ru ? "Добавить кнопку в нижнюю панель выделения. По умолчанию — стандартные кнопки Telegram." : "Add a button to the bottom selection panel. Standard Telegram controls remain the default." }
        if key == "profile_photo_dc" { cell.detailTextLabel?.text = ru ? "Центр данных, где хранится фото пользователя" : "Data center storing the user's profile photo" }
        if key == "profile_registration" { cell.detailTextLabel?.text = ru ? "Если Telegram сообщил его для этого человека. Ничего не запрашивается дополнительно." : "When Telegram has reported it for this person. Nothing extra is requested." }
        if key == "instant_view" { cell.detailTextLabel?.text = ru ? "Если выключено, ссылки открываются в браузере" : "Open links in the browser when disabled" }
        if key == "delete_for_all" { cell.detailTextLabel?.text = ru ? "Выбирать переключатель удаления своих сообщений у собеседника, когда Telegram его предлагает. Подтверждение остаётся." : "Preselect the switch to remove your messages for the recipient when Telegram offers it. Confirmation is still required." }
        if key == "forward_date" { cell.detailTextLabel?.text = ru ? "Показывать полную исходную дату пересланных сообщений" : "Show the full original date of forwarded messages" }
        if key == "delete_dust" {
            cell.detailTextLabel?.text = deletionName(prefs.deletionEffect)
            cell.accessoryType = .disclosureIndicator
            NebulaSettingsStyle.finish(cell, theme: theme)
            return cell
        }
        if key == "message_blur" {
            cell.detailTextLabel?.text = ru ? "Пузыри показывают размытые обои под полупрозрачным цветом сообщения. На однотонных обоях пузыри остаются сплошными." : "Bubbles show the blurred wallpaper under a translucent tint of their colour. On plain colour wallpapers they stay solid."
            let toggle = NebulaSwitchControl(); toggle.isOn = prefs.messageBlur; toggle.accessibilityIdentifier = key; toggle.accessibilityLabel = cell.textLabel?.text
            toggle.addTarget(self, action: #selector(change(_:)), for: .valueChanged); cell.accessoryView = toggle; cell.selectionStyle = .none
            NebulaSettingsStyle.finish(cell, theme: theme); return cell
        }
        if key == "message_blur_tint" {
            cell.detailTextLabel?.text = blurTintName(prefs.messageBlurTint)
            cell.accessoryType = .disclosureIndicator; NebulaSettingsStyle.finish(cell, theme: theme); return cell
        }
        if key == "seek_interval" {
            cell.detailTextLabel?.text = String(prefs.seekInterval) + (ru ? " секунд" : " seconds")
            cell.accessoryType = .disclosureIndicator; NebulaSettingsStyle.finish(cell, theme: theme); return cell
        }
        if key == "pause_background_video" { cell.detailTextLabel?.text = ru ? "Видео в просмотрщике без активного окна Picture in Picture" : "Gallery video without an active Picture in Picture window" }
        let toggle = NebulaSwitchControl(); toggle.isOn = prefs.enabled(key); toggle.accessibilityIdentifier = key; toggle.accessibilityLabel = titles[key]
        toggle.addTarget(self, action: #selector(change(_:)), for: .valueChanged); cell.accessoryView = toggle; cell.selectionStyle = .none
        NebulaSettingsStyle.finish(cell, theme: theme); return cell
    }
    override func tableView(_ tableView: UITableView, didSelectRowAt indexPath: IndexPath) {
        tableView.deselectRow(at: indexPath, animated: true)
        if keys[indexPath.row] == "bubble_outline" {
            navigationController?.pushViewController(NebulaBubbleOutlineController(context: context, theme: theme, russian: ru), animated: true)
            return
        }
        if keys[indexPath.row] == "chat_preferences" { navigationController?.pushViewController(NebulaChatPreferencesController(context: context), animated: true); return }
        if keys[indexPath.row] == "delete_dust" {
            let effects = NebulaMessagePreferences.DeletionEffect.allCases
            NebulaChoiceController.show(from: self, title: ru ? "Эффект удаления сообщений" : "Message deletion effect",
                choices: effects.map { deletionName($0) }, selected: effects.firstIndex(of: prefs.deletionEffect),
                detail: ru ? "При включённом «Уменьшении движения» эффекты отключены." : "Effects are disabled when Reduce Motion is on.",
                russian: ru, theme: theme) { [weak self] index in
                guard let self, effects.indices.contains(index) else { return }
                self.prefs.setDeletionEffect(effects[index])
                self.tableView.reloadData()
            }
            return
        }
        if keys[indexPath.row] == "message_blur_tint" {
            let values = NebulaMessagePreferences.messageBlurTints
            NebulaChoiceController.show(from: self, title: ru ? "Плотность цвета" : "Tint density", choices: values.map { blurTintName($0) }, selected: values.firstIndex(of: prefs.messageBlurTint), russian: ru, theme: theme) { [weak self] index in
                self?.prefs.setMessageBlurTint(values[index]); self?.tableView.reloadData()
            }
            return
        }
        guard keys[indexPath.row] == "seek_interval" else { return }
        let values = [5, 10, 15, 20, 25, 30]
        NebulaChoiceController.show(from: self, title: ru ? "Шаг перемотки" : "Seek interval", choices: values.map { String($0) + (ru ? " секунд" : " seconds") }, selected: values.firstIndex(of: prefs.seekInterval), russian: ru, theme: theme) { [weak self] index in
            self?.prefs.setSeekInterval(values[index]); self?.tableView.reloadData()
        }
    }
    private func deletionName(_ effect: NebulaMessagePreferences.DeletionEffect) -> String {
        switch effect {
        case .none: return ru ? "Без эффекта" : "Off"
        case .dust: return ru ? "Пыль" : "Dust"
        case .dissolve: return ru ? "Растворение" : "Dissolve"
        case .collapse: return ru ? "Схлопывание" : "Collapse"
        }
    }
    private func blurTintName(_ percent: Int) -> String {
        let name: String
        switch percent {
        case 35: name = ru ? "Лёгкая" : "Light"
        case 75: name = ru ? "Плотная" : "Dense"
        default: name = ru ? "Средняя" : "Medium"
        }
        return name + " · " + String(percent) + " %"
    }
    @objc private func change(_ sender: NebulaSwitchControl) {
        guard let key = sender.accessibilityIdentifier else { return }
        if key == "message_blur" { prefs.setMessageBlur(sender.isOn); return }
        prefs.set(key, sender.isOn)
    }
    @objc private func close() { dismiss(animated: true) }
}
