import UIKit
import Display
import AccountContext
import TelegramPresentationData
import NebulaSettingsContract

final class NebulaChatPreferencesController: UITableViewController {
    private let context: AccountContext
    private let store = NebulaSettingsStore.shared
    private let theme: PresentationTheme
    private let ru: Bool
    private var order: [NebulaSwipeAction] { store.swipeActions }
    private let keys = ["inline_math", "inline_units", "inline_currency", "inline_superscript", "inline_timezones", "inline_world_zones", "inline_default_currency", "channel_forward_count", "folder_unmuted_only", "sticker_time_style"]
    private static let currencies = ["USD", "EUR", "RUB", "UAH", "BYN", "KZT", "UZS", "GBP", "TRY", "CNY", "JPY", "INR", "GEL", "AMD", "AZN", "KGS", "PLN", "CHF", "AED", "ILS"]
    private lazy var hero = NebulaSettingsHero(symbol: "💬", title: title ?? "", summary: t("Детали сообщений и действия жестов", "Message details and gesture actions"), context: context, theme: theme)
    init(context: AccountContext) {
        self.context = context
        let data = context.sharedContext.currentPresentationData.with { $0 }; theme = data.theme; ru = data.strings.baseLanguageCode.hasPrefix("ru")
        super.init(style: .insetGrouped); title = t("Сообщения и жесты", "Messages and gestures")
    }
    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }
    private func t(_ ru: String, _ en: String) -> String { self.ru ? ru : en }
    private func name(_ action: NebulaSwipeAction) -> String { (ru ? ["Ответить", "Копировать", "Инструменты Nebula", "Перевести"] : ["Reply", "Copy", "Nebula tools", "Translate"])[action.rawValue] }
    override func viewDidLoad() {
        super.viewDidLoad(); NebulaSettingsStyle.apply(theme: theme, to: self)
        tableView.rowHeight = UITableView.automaticDimension; tableView.estimatedRowHeight = 64
        navigationItem.rightBarButtonItem = editButtonItem
    }
    override func viewDidLayoutSubviews() { super.viewDidLayoutSubviews(); hero.fit(in: tableView) }
    override func viewWillAppear(_ animated: Bool) { super.viewWillAppear(animated); hero.setPageVisible(true) }
    override func viewWillDisappear(_ animated: Bool) { super.viewWillDisappear(animated); hero.setPageVisible(false) }
    override func numberOfSections(in tableView: UITableView) -> Int { 3 }
    override func tableView(_ tableView: UITableView, numberOfRowsInSection section: Int) -> Int { section == 0 ? keys.count : section == 1 ? order.count : NebulaSwipeAction.allCases.filter { !order.contains($0) }.count }
    override func tableView(_ tableView: UITableView, titleForHeaderInSection section: Int) -> String? { [t("Отображение", "Presentation"), t("Порядок действий свайпа", "Swipe action order"), t("Добавить действие", "Add action")][section] }
    override func tableView(_ tableView: UITableView, titleForFooterInSection section: Int) -> String? {
        if section == 1 { return t("Потяните сообщение влево, затем ведите палец вниз для выбора действия. Отпустите для выполнения. Порядок меняется кнопкой «Править». Доступность зависит от сообщения и прав в чате.", "Swipe a message left, then move down to choose an action. Release to perform it. Use Edit to reorder. Availability depends on the message and chat permissions.") }
        return section == 0 ? t("Вычисления и пересчёт не меняют текст; курсы валют загружаются с open.er-api.com раз в день. Фильтр счётчиков не меняет состав папок. Оформление сообщений обновится при открытии чата.", "Arithmetic and conversions keep your draft unchanged; currency rates come from open.er-api.com once a day. Badge filtering keeps folder membership unchanged. Message appearance updates when opening a chat.") : nil
    }
    override func tableView(_ tableView: UITableView, cellForRowAt indexPath: IndexPath) -> UITableViewCell {
        let cell = UITableViewCell(style: .subtitle, reuseIdentifier: nil)
        if indexPath.section == 0 {
            let key = keys[indexPath.row]
            cell.textLabel?.text = (ru ? ["Вычисления при наборе", "Единицы измерения при наборе", "Валюты при наборе", "Степени надстрочными цифрами", "Часовые пояса при наборе", "Любой город или страна", "Валюта по умолчанию", "Количество пересылок", "Счётчики только со звуком", "Время у стикеров"] : ["Inline arithmetic", "Unit conversion while typing", "Currency conversion while typing", "Superscript powers", "Time zones while typing", "Any city or country", "Default currency", "Forward count", "Unmuted folder counters", "Sticker time"])[indexPath.row]
            if key == "sticker_time_style" {
                cell.detailTextLabel?.text = timeNames[store.stickerTimeStyle]; cell.accessoryType = .disclosureIndicator
            } else if key == "inline_default_currency" {
                cell.detailTextLabel?.text = store.inlineDefaultCurrency.isEmpty ? t("Авто", "Auto") : store.inlineDefaultCurrency; cell.accessoryType = .disclosureIndicator
            } else {
                let toggle = NebulaSwitchControl(); toggle.isOn = ["inline_math": store.inlineArithmetic, "inline_units": store.inlineUnits, "inline_currency": store.inlineCurrency, "inline_timezones": store.inlineTimezones, "inline_superscript": store.inlineSuperscript, "inline_world_zones": store.inlineWorldZones, "channel_forward_count": store.channelForwardCount, "folder_unmuted_only": store.folderUnmutedOnly][key] ?? false
                toggle.accessibilityIdentifier = key; toggle.accessibilityLabel = cell.textLabel?.text; toggle.isEnabled = !store.hasLoadError
                toggle.addTarget(self, action: #selector(change(_:)), for: .valueChanged); cell.accessoryView = toggle; cell.selectionStyle = .none
                if key == "inline_superscript" { cell.detailTextLabel?.text = t("2³ и 2^3 — степень, большие числа как 1,2×10³⁰", "2³ and 2^3 as powers, huge numbers as 1.2×10³⁰") }
                if key == "inline_world_zones" { cell.detailTextLabel?.text = t("«рейкьявик =», «15:00 мск в япония =» — сверх встроенного списка", "\"reykjavik =\", \"15:00 msk in japan =\" — beyond the built-in list") }
            }
        } else {
            let action = indexPath.section == 1 ? order[indexPath.row] : NebulaSwipeAction.allCases.filter { !order.contains($0) }[indexPath.row]
            cell.textLabel?.text = name(action)
            cell.imageView?.image = UIImage(systemName: ["arrowshape.turn.up.left", "doc.on.doc", "sparkles", "character.bubble"][action.rawValue])
            cell.showsReorderControl = indexPath.section == 1
            if indexPath.section == 2 { cell.accessoryView = UIImageView(image: UIImage(systemName: "plus")) }
        }
        NebulaSettingsStyle.finish(cell, theme: theme); return cell
    }
    private var timeNames: [String] { ru ? ["Обычно", "Сбоку", "Без времени"] : ["Default", "Beside sticker", "Hide time"] }
    override func tableView(_ tableView: UITableView, didSelectRowAt indexPath: IndexPath) {
        tableView.deselectRow(at: indexPath, animated: true)
        if indexPath.section == 0 && keys[indexPath.row] == "inline_default_currency" {
            let codes = [""] + Self.currencies
            NebulaChoiceController.show(from: self, title: t("Валюта по умолчанию", "Default currency"), choices: [t("Авто", "Auto")] + Self.currencies, selected: codes.firstIndex(of: store.inlineDefaultCurrency) ?? 0, russian: ru, theme: theme) { [weak self] value in self?.save(.string(codes[max(0, min(codes.count - 1, value))]), key: "inline_default_currency") }
        } else if indexPath.section == 0 && keys[indexPath.row] == "sticker_time_style" {
            NebulaChoiceController.show(from: self, title: t("Время у стикеров", "Sticker time"), choices: timeNames, selected: store.stickerTimeStyle, russian: ru, theme: theme) { [weak self] value in self?.save(.integer(value), key: "sticker_time_style") }
        } else if indexPath.section == 2 {
            let action = NebulaSwipeAction.allCases.filter { !order.contains($0) }[indexPath.row]; saveOrder(order + [action])
        }
    }
    override func tableView(_ tableView: UITableView, canEditRowAt indexPath: IndexPath) -> Bool { indexPath.section == 1 && !store.hasLoadError }
    override func tableView(_ tableView: UITableView, editingStyleForRowAt indexPath: IndexPath) -> UITableViewCell.EditingStyle { indexPath.section == 1 && order.count > 1 ? .delete : .none }
    override func tableView(_ tableView: UITableView, canMoveRowAt indexPath: IndexPath) -> Bool { indexPath.section == 1 && !store.hasLoadError }
    override func tableView(_ tableView: UITableView, targetIndexPathForMoveFromRowAt sourceIndexPath: IndexPath, toProposedIndexPath proposedDestinationIndexPath: IndexPath) -> IndexPath { IndexPath(row: max(0, min(order.count - 1, proposedDestinationIndexPath.section < 1 ? 0 : proposedDestinationIndexPath.section > 1 ? order.count - 1 : proposedDestinationIndexPath.row)), section: 1) }
    override func tableView(_ tableView: UITableView, moveRowAt sourceIndexPath: IndexPath, to destinationIndexPath: IndexPath) { var actions = order; let action = actions.remove(at: sourceIndexPath.row); actions.insert(action, at: destinationIndexPath.row); saveOrder(actions) }
    override func tableView(_ tableView: UITableView, commit editingStyle: UITableViewCell.EditingStyle, forRowAt indexPath: IndexPath) { if editingStyle == .delete && order.count > 1 { var actions = order; actions.remove(at: indexPath.row); saveOrder(actions) } }
    @objc private func change(_ sender: NebulaSwitchControl) { if let key = sender.accessibilityIdentifier { save(.boolean(sender.isOn), key: key) } }
    private func saveOrder(_ actions: [NebulaSwipeAction]) { save(.string(actions.map { String($0.rawValue) }.joined(separator: ",")), key: "swipe_actions") }
    private func save(_ value: SettingValue, key: String) { do { try store.set(value, for: key) } catch { /* Keep the saved state if storage is unavailable. */ }; tableView.reloadData() }
}
