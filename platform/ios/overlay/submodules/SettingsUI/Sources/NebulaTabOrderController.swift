import UIKit
import TelegramPresentationData
import NebulaSettingsContract

/// Mirrors the visible controllers. Inactive slots retain their positions when
/// someone hides a tab or temporarily changes to an account without News.
final class NebulaTabOrderController: UITableViewController {
    private let theme: PresentationTheme
    private let ru: Bool
    private let store = NebulaSettingsStore.shared
    private var tabs: [String]
    private let strip = UIStackView()
    private let preview = UIView()

    static func name(_ key: String, _ russian: Bool) -> String {
        switch key {
        case "news": return russian ? "Новости" : "News"
        case "calls": return russian ? "Звонки" : "Calls"
        case "contacts": return russian ? "Контакты" : "Contacts"
        case "profile": return russian ? "Профиль" : "Profile"
        case "settings": return russian ? "Настройки" : "Settings"
        default: return russian ? "Чаты" : "Chats"
        }
    }

    private func icon(_ key: String) -> UIImage? {
        let symbols = ["news": "newspaper", "calls": "phone", "contacts": "person.2",
            "profile": "person.crop.circle", "settings": "gearshape", "chats": "bubble.left.and.bubble.right.fill"]
        return UIImage(systemName: symbols[key] ?? "circle")
    }

    init(theme: PresentationTheme, russian: Bool) {
        self.theme = theme
        self.ru = russian
        self.tabs = NebulaNavigationPolicy.activeTabs(.shared)
        super.init(style: .insetGrouped)
        title = russian ? "Вкладки" : "Tabs"
    }
    required init?(coder: NSCoder) { fatalError() }

    override func viewDidLoad() {
        super.viewDidLoad()
        NebulaSettingsStyle.apply(theme: theme, to: self)
        navigationItem.leftBarButtonItem = UIBarButtonItem(barButtonSystemItem: .cancel, target: self, action: #selector(cancel))
        navigationItem.rightBarButtonItem = UIBarButtonItem(barButtonSystemItem: .done, target: self, action: #selector(save))
        tableView.rowHeight = UITableView.automaticDimension
        tableView.estimatedRowHeight = 52
        tableView.setEditing(true, animated: false)
        strip.distribution = .fillEqually
        strip.backgroundColor = theme.list.itemBlocksBackgroundColor
        strip.isLayoutMarginsRelativeArrangement = true
        strip.layoutMargins = UIEdgeInsets(top: 4, left: 4, bottom: 4, right: 4)
        preview.addSubview(strip)
        let header = UIView()
        header.addSubview(preview)
        tableView.tableHeaderView = header
        updatePreview()
    }

    override func viewDidLayoutSubviews() {
        super.viewDidLayoutSubviews()
        guard let header = tableView.tableHeaderView else { return }
        let height: CGFloat = store.compactBottomBar ? 50 : 64
        let size = CGSize(width: tableView.bounds.width, height: height + 24)
        if header.frame.size != size {
            header.frame.size = size
            tableView.tableHeaderView = header
        }
        preview.frame = header.bounds.insetBy(dx: 18, dy: 12)
        strip.frame = preview.bounds
        strip.layer.cornerRadius = height * 0.5
        for slot in strip.arrangedSubviews { slot.layer.cornerRadius = (height - 8) * 0.5 }
    }

    private func updatePreview() {
        for slot in strip.arrangedSubviews { slot.removeFromSuperview() }
        for key in tabs {
            let active = key == "chats"
            let ink = active ? theme.list.itemAccentColor : theme.list.itemPrimaryTextColor
            let image = UIImageView(image: icon(key))
            image.tintColor = ink
            image.contentMode = .center
            let column = UIStackView(arrangedSubviews: [image])
            column.axis = .vertical
            column.isLayoutMarginsRelativeArrangement = true
            column.layoutMargins = UIEdgeInsets(top: 3, left: 1, bottom: 3, right: 1)
            if active { column.backgroundColor = ink.withAlphaComponent(0.13) }
            if store.showTabLabels {
                let label = UILabel()
                label.text = Self.name(key, ru)
                label.font = .systemFont(ofSize: 10, weight: .medium)
                label.adjustsFontSizeToFitWidth = true
                label.minimumScaleFactor = 0.7
                label.textAlignment = .center
                label.textColor = ink
                column.addArrangedSubview(label)
            }
            strip.addArrangedSubview(column)
        }
        view.setNeedsLayout()
    }

    override func tableView(_ tableView: UITableView, numberOfRowsInSection section: Int) -> Int { tabs.count }
    override func tableView(_ tableView: UITableView, titleForFooterInSection section: Int) -> String? {
        ru ? "Перетяните вкладки за значок справа. Сверху видно, как будет выглядеть панель." : "Drag the handles to reorder tabs. The preview above updates as you move them."
    }
    override func tableView(_ tableView: UITableView, cellForRowAt indexPath: IndexPath) -> UITableViewCell {
        let cell = UITableViewCell(style: .default, reuseIdentifier: nil)
        let key = tabs[indexPath.row]
        cell.textLabel?.text = Self.name(key, ru)
        cell.imageView?.image = icon(key)
        cell.showsReorderControl = true
        NebulaSettingsStyle.finish(cell, theme: theme)
        return cell
    }
    override func tableView(_ tableView: UITableView, editingStyleForRowAt indexPath: IndexPath) -> UITableViewCell.EditingStyle { .none }
    override func tableView(_ tableView: UITableView, shouldIndentWhileEditingRowAt indexPath: IndexPath) -> Bool { false }
    override func tableView(_ tableView: UITableView, canMoveRowAt indexPath: IndexPath) -> Bool { tabs.count > 1 }
    override func tableView(_ tableView: UITableView, moveRowAt source: IndexPath, to destination: IndexPath) {
        let key = tabs.remove(at: source.row)
        tabs.insert(key, at: destination.row)
        updatePreview()
    }
    @objc private func cancel() { dismiss(animated: true) }
    @objc private func save() {
        let order = NebulaNavigationPolicy.reordering(tabs, in: NebulaNavigationPolicy.orderedTabs(store.bottomTabOrder))
        let portable = order.filter { $0 != "calls" && $0 != "news" }
        do {
            try store.set(.string(portable.joined(separator: ",")), for: "bottom_bar_order")
            NebulaNavigationPolicy.saveNativePositions(order)
            store.refreshPresentation()
            dismiss(animated: true)
        } catch {
            let alert = UIAlertController(title: ru ? "Не удалось сохранить порядок" : "Could not save tab order", message: nil, preferredStyle: .alert)
            alert.addAction(UIAlertAction(title: "OK", style: .default))
            present(alert, animated: true)
        }
    }
}
