import UIKit
import Display
import TelegramPresentationData
import NebulaSettingsContract

final class NebulaExpressiveController: UITableViewController {
    private let store = NebulaSettingsStore.shared
    private let ru: Bool
    private let theme: PresentationTheme
    private var accent: UIColor { NebulaExpressive.accent(theme.list.itemAccentColor, dark: theme.overallDarkAppearance) }
    private func t(_ ruText: String, _ enText: String) -> String { ru ? ruText : enText }
    private var controls: [(String, String, Bool, String)] {
        var items: [(String, String, Bool, String)] = [
            ("expressive_vectors", t("Фигурные значки", "Shaped icons"), store.expressiveVectors, "seal.fill"),
            ("ios_sections", t("Секции в стиле iOS", "iOS-style sections"), NebulaExpressive.iosSections, "rectangle.stack"),
            ("profile_wide_actions", t("Широкие кнопки профиля", "Wide profile buttons"), NebulaExpressive.wideProfileButtons, "capsule"),
            ("expressive_120hz", t("Плавность до 120 Гц", "Up to 120 Hz"), store.expressiveFast, "speedometer"),
            ("expressive_low_memory", t("Экономия памяти", "Memory saver"), store.expressiveLowMemory, "memorychip"),
            ("tap_currency", t("Суммы в сообщениях", "Amounts in messages"), store.tapCurrency, "dollarsign.circle")
        ]
        if !store.expressive && store.floatingChatHeader && store.headerUnread {
            items.append(("ios_unread", t("Счётчик в стиле iOS", "Inline iOS unread badge"), NebulaExpressive.inlineUnread, "number.circle"))
        }
        return items
    }
    init(russian: Bool, theme: PresentationTheme) {
        self.ru = russian
        self.theme = theme
        super.init(style: .insetGrouped)
        self.title = t("Оформление", "Appearance")
    }
    required init?(coder: NSCoder) { fatalError() }

    override func viewDidLoad() {
        super.viewDidLoad()
        NebulaSettingsStyle.apply(theme: theme, to: self)
        navigationItem.rightBarButtonItem = UIBarButtonItem(barButtonSystemItem: .done, target: self, action: #selector(close))
        tableView.backgroundColor = theme.list.blocksBackgroundColor
        tableView.separatorStyle = .none
        tableView.tintColor = accent
    }

    @objc private func close() { dismiss(animated: true) }

    private func save(_ value: SettingValue, _ key: String) {
        do {
            try store.set(value, for: key)
        } catch {
            let alert = UIAlertController(title: t("Не удалось сохранить", "Could not save setting"), message: nil, preferredStyle: .alert)
            alert.addAction(UIAlertAction(title: "OK", style: .default))
            present(alert, animated: true)
        }
        refreshRows()
    }

    private func refreshRows() {
        let offset = tableView.contentOffset
        tableView.tintColor = accent
        tableView.reloadData()
        tableView.layoutIfNeeded()
        tableView.setContentOffset(offset, animated: false)
    }

    override func numberOfSections(in tableView: UITableView) -> Int { 6 }
    override func tableView(_ tableView: UITableView, numberOfRowsInSection section: Int) -> Int { section == 2 ? controls.count + (store.expressive ? 1 : 0) : 1 }
    override func tableView(_ tableView: UITableView, heightForRowAt indexPath: IndexPath) -> CGFloat {
        if indexPath.section == 2 && indexPath.row == controls.count { return 88 }
        return [CGFloat(142), 212, 56, 136, 78, 56][indexPath.section]
    }
    override func tableView(_ tableView: UITableView, titleForHeaderInSection section: Int) -> String? {
        [t("Стиль интерфейса","Interface style"), t("Палитра","Palette"), t("Поведение","Behavior"),
         t("Фоны чатов","Chat backgrounds"), t("Украшения профиля","Profile ornaments"), t("Диагностика", "Diagnostics")][section]
    }
    override func tableView(_ tableView: UITableView, titleForFooterInSection section: Int) -> String? {
        switch section {
        case 1: return t("Первый цвет следует теме Telegram.", "The first color follows your Telegram theme.")
        case 2: return t("На совместимых экранах. Экономия памяти уменьшает количество частиц и отключает запрос 120 Гц. Нажмите на сумму в чате для пересчёта по курсу open.er-api.com.",
                         "On compatible displays. Memory saver reduces particle count and disables 120 Hz requests. Tap amounts to convert using open.er-api.com rates.")
        case 3: return t("У обоев отдельного чата приоритет.", "Individual chat wallpapers take priority.")
        case 5:
            let samples = NebulaHistoryProbe.shared.snapshot().milliseconds
            let durations = samples.map { String($0) }.joined(separator: " · ")
            let info = t("Время до первой страницы истории в пяти чатах. Замеры хранятся в памяти до перезапуска.", "Time to the first history page in five chats. Results stay in memory until restart.")
            return samples.isEmpty ? info : info + "\n" + durations + t(" мс", " ms")
        case 4: return t("Возле вашего имени и аватара. Только на этом устройстве.", "Beside your name and avatar. Only on this device.")
        default: return nil
        }
    }

    override func tableView(_ tableView: UITableView, cellForRowAt indexPath: IndexPath) -> UITableViewCell {
        let cell = UITableViewCell(style: .default, reuseIdentifier: nil)
        cell.selectionStyle = .none
        cell.backgroundColor = theme.list.itemBlocksBackgroundColor
        let section = indexPath.section
        if section == 5 {
            cell.textLabel?.text = t("Измерить загрузку чатов", "Measure chat loading")
            cell.textLabel?.textColor = theme.list.itemPrimaryTextColor
            let toggle = NebulaSwitchControl()
            toggle.onTintColor = accent
            toggle.isOn = NebulaHistoryProbe.shared.snapshot().active
            toggle.addTarget(self, action: #selector(measure(_:)), for: .valueChanged)
            cell.accessoryView = toggle
            return cell
        }
        if section == 2 && indexPath.row == controls.count {
            let title = UILabel()
            title.text = t("Размытие шапки и закрепа", "Header and pin blur")
            title.font = .systemFont(ofSize: 15, weight: .medium)
            title.textColor = theme.list.itemPrimaryTextColor
            let picker = UISegmentedControl(items: ru ? ["Выкл.", "Мягкое", "Сильное"] : ["Off", "Soft", "Strong"])
            picker.selectedSegmentIndex = NebulaExpressive.chatBackdrop
            picker.selectedSegmentTintColor = accent
            picker.setTitleTextAttributes([.foregroundColor: NebulaExpressive.ink(accent)], for: .selected)
            picker.setTitleTextAttributes([.foregroundColor: theme.list.itemPrimaryTextColor], for: .normal)
            picker.accessibilityLabel = title.text
            picker.addTarget(self, action: #selector(self.updateChatBackdrop(_:)), for: .valueChanged)
            let stack = UIStackView(arrangedSubviews: [title, picker])
            stack.axis = .vertical
            stack.spacing = 8.0
            stack.translatesAutoresizingMaskIntoConstraints = false
            cell.contentView.addSubview(stack)
            NSLayoutConstraint.activate([
                stack.leadingAnchor.constraint(equalTo: cell.contentView.layoutMarginsGuide.leadingAnchor),
                stack.trailingAnchor.constraint(equalTo: cell.contentView.layoutMarginsGuide.trailingAnchor),
                stack.centerYAnchor.constraint(equalTo: cell.contentView.centerYAnchor)
            ])
            return cell
        }
        if section == 2 {
            let control = controls[indexPath.row]
            let toggle = NebulaSwitchControl()
            toggle.tag = indexPath.row
            toggle.isOn = control.2
            toggle.onTintColor = accent
            toggle.isEnabled = indexPath.row != 0 || store.expressive
            toggle.addTarget(self, action: #selector(toggleChanged(_:)), for: .valueChanged)
            toggle.sizeToFit()
            cell.accessoryView = toggle
            cell.textLabel?.text = control.1
            cell.textLabel?.font = .systemFont(ofSize: 15, weight: .medium)
            cell.textLabel?.textColor = theme.list.itemPrimaryTextColor
            cell.imageView?.image = NebulaSettingsStyle.icon(symbol: control.3, color: accent)
            return cell
        }

        let labels: [String]
        let current: Int
        let size: CGSize
        switch section {
        case 0:
            labels = ["NebulaGram", "Material 3 Expressive"]
            current = store.expressive ? 1 : 0
            size = CGSize(width: 142, height: 118)
        case 1:
            labels = ru ? ["Авто", "Голубой", "Сакура", "Мята", "Сирень", "Лагуна", "Дюна", "Эвкалипт", "Янтарь", "Коралл", "Туман", "Ирис"] : ["Auto", "Blue", "Cherry", "Mint", "Lilac", "Lagoon", "Dune", "Eucalyptus", "Amber", "Coral", "Mist", "Iris"]
            let grid = UIStackView()
            grid.axis = .vertical
            grid.distribution = .fillEqually
            grid.spacing = 6
            grid.translatesAutoresizingMaskIntoConstraints = false
            cell.contentView.addSubview(grid)
            NSLayoutConstraint.activate([
                grid.topAnchor.constraint(equalTo: cell.contentView.topAnchor, constant: 8),
                grid.leadingAnchor.constraint(equalTo: cell.contentView.leadingAnchor, constant: 8),
                grid.trailingAnchor.constraint(equalTo: cell.contentView.trailingAnchor, constant: -8),
                grid.bottomAnchor.constraint(equalTo: cell.contentView.bottomAnchor, constant: -8)
            ])
            for row in 0 ..< 4 {
                let line = UIStackView()
                line.spacing = 6
                line.distribution = .fillEqually
                grid.addArrangedSubview(line)
                for column in 0 ..< 3 {
                    let i = row * 3 + column
                    let color = NebulaExpressive.accent(theme.list.itemAccentColor, dark: theme.overallDarkAppearance, index: i)
                    let selected = store.expressiveColor == i
                    let button = UIButton(type: .custom)
                    button.tag = 100 + i
                    button.addTarget(self, action: #selector(choose(_:)), for: .touchUpInside)
                    button.accessibilityLabel = labels[i]
                    if selected { button.accessibilityTraits.insert(.selected) }
                    button.backgroundColor = accent.withAlphaComponent(selected ? 0.16 : 0.06)
                    button.layer.cornerRadius = 11
                    button.layer.borderWidth = selected ? 2 : 1
                    button.layer.borderColor = (selected ? accent : theme.list.itemPrimaryTextColor.withAlphaComponent(0.10)).cgColor
                    let symbol = selected ? "checkmark.square.fill" : "square.fill"
                    button.setImage(UIImage(systemName: symbol), for: .normal)
                    button.tintColor = color
                    button.setTitle(" " + labels[i], for: .normal)
                    button.setTitleColor(theme.list.itemPrimaryTextColor, for: .normal)
                    button.titleLabel?.font = .systemFont(ofSize: 12, weight: selected ? .semibold : .regular)
                    button.titleLabel?.adjustsFontSizeToFitWidth = true
                    button.titleLabel?.minimumScaleFactor = 0.72
                    line.addArrangedSubview(button)
                }
            }
            return cell
        case 3:
            labels = ru ? ["Тема","Волна","Персик","Небо","Закат","Лес","Сирень","Север","Песок","Дымка","Ягода"] : ["Theme","Wave","Peach","Sky","Sunset","Forest","Lilac","North","Sand","Mist","Berry"]
            current = store.expressiveWallpaper
            size = CGSize(width: 86, height: 112)
        default:
            labels = [t("Выкл.", "Off"), "🎁", "💎", "⭐", "🎁💎"]
            current = store.expressiveGift
            size = CGSize(width: 52, height: 52)
        }
        let strip = UIScrollView(frame: cell.contentView.bounds)
        strip.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        strip.showsHorizontalScrollIndicator = false
        cell.contentView.addSubview(strip)
        for (index, label) in labels.enumerated() {
            let button = UIButton(type: .custom)
            button.frame = CGRect(x: 12 + CGFloat(index) * (size.width + 8), y: 12, width: size.width, height: size.height)
            button.accessibilityLabel = label
            button.tag = section * 100 + index
            button.addTarget(self, action: #selector(choose(_:)), for: .touchUpInside)
            let active = index == current
            if active { button.accessibilityTraits.insert(.selected) }
            let image = UIGraphicsImageRenderer(size: size).image { _ in
                let bounds = CGRect(origin: .zero, size: size)
                let tile = UIBezierPath(roundedRect: bounds.insetBy(dx: 2, dy: 2), cornerRadius: 15)
                let color = accent
                color.withAlphaComponent(0.13).setFill()
                tile.fill()
                let dark = theme.overallDarkAppearance
                let caption = label
                var ink = theme.list.itemPrimaryTextColor
                if section == 0 {
                    for row in 0 ..< 3 {
                        let y = CGFloat(11 + row * 26)
                        color.withAlphaComponent(0.14).setFill()
                        UIBezierPath(roundedRect: CGRect(x: 9, y: y, width: 124, height: 24), cornerRadius: index == 1 ? 5 : 10).fill()
                        color.setFill()
                        let icon = CGRect(x: 14, y: y + 3, width: 18, height: 18)
                        (index == 1 ? NebulaExpressive.cookie(icon) : UIBezierPath(roundedRect: icon, cornerRadius: 5)).fill()
                        UIBezierPath(roundedRect: CGRect(x: 39, y: y + 9, width: 48, height: 5), cornerRadius: 2.5).fill()
                        UIBezierPath(roundedRect: CGRect(x: 101, y: y + 5, width: 24, height: 14), cornerRadius: 7).fill()
                        NebulaExpressive.ink(color).setFill()
                        UIBezierPath(ovalIn: CGRect(x: row == 1 ? 103 : 113, y: y + 7, width: 10, height: 10)).fill()
                    }
                } else if section == 3 {
                    if index > 0 {
                        let layer = CAGradientLayer()
                        layer.frame = bounds
                        layer.colors = NebulaExpressive.wallpaper(index, dark: dark)
                        layer.startPoint = CGPoint(x: index % 2 == 0 ? 0 : 1, y: 0)
                        layer.endPoint = CGPoint(x: index % 2 == 0 ? 1 : 0, y: 1)
                        if let ctx = UIGraphicsGetCurrentContext() {
                            ctx.saveGState()
                            tile.addClip()
                            layer.render(in: ctx)
                            ctx.restoreGState()
                        }
                        ink = dark ? .white : .black
                    }
                    UIColor.white.withAlphaComponent(0.86).setFill()
                    UIBezierPath(roundedRect: CGRect(x: 10, y: 24, width: 53, height: 17), cornerRadius: 7).fill()
                    UIColor.black.withAlphaComponent(0.35).setFill()
                    UIBezierPath(roundedRect: CGRect(x: 23, y: 45, width: 53, height: 17), cornerRadius: 7).fill()
                }
                let font = UIFont.systemFont(ofSize: section == 4 && index != 0 ? 18 : 11, weight: .semibold)
                let attributes: [NSAttributedString.Key: Any] = [.font: font, .foregroundColor: ink]
                let textSize = (caption as NSString).size(withAttributes: attributes)
                (caption as NSString).draw(at: CGPoint(x: (size.width - textSize.width) / 2, y: (section == 0 || section == 3 ? size.height - 18 : size.height / 2) - textSize.height / 2), withAttributes: attributes)
                if active {
                    color.setStroke()
                    tile.lineWidth = 2.5
                    tile.stroke()
                }
            }
            button.setImage(image.withRenderingMode(.alwaysOriginal), for: .normal)
            strip.addSubview(button)
        }
        strip.contentSize = CGSize(width: CGFloat(labels.count) * (size.width + 8) + 16, height: size.height)
        DispatchQueue.main.async { [weak strip] in
            guard let strip else { return }
            strip.scrollRectToVisible(CGRect(x: CGFloat(current) * (size.width + 8), y: 0, width: size.width + 24, height: size.height), animated: false)
        }
        return cell
    }

    @objc private func updateChatBackdrop(_ sender: UISegmentedControl) {
        NebulaExpressive.chatBackdrop = sender.selectedSegmentIndex
    }

    @objc private func measure(_ sender: NebulaSwitchControl) {
        NebulaHistoryProbe.shared.setEnabled(sender.isOn)
        tableView.reloadSections(IndexSet(integer: 5), with: .none)
    }

    @objc private func choose(_ button: UIButton) {
        let index = button.tag % 100
        switch button.tag / 100 {
        case 0: save(.boolean(index == 1), "expressive_design")
        case 1: save(.integer(index), "expressive_color")
        case 3: save(.integer(index), "expressive_wallpaper")
        default: save(.integer(index), "expressive_profile_gift")
        }
    }

    @objc private func toggleChanged(_ sender: NebulaSwitchControl) {
        let key = controls[sender.tag].0
        if key == "ios_unread" {
            NebulaExpressive.inlineUnread = sender.isOn
            refreshRows()
        } else if key == "profile_wide_actions" {
            NebulaExpressive.wideProfileButtons = sender.isOn
            refreshRows()
        } else if key == "ios_sections" {
            NebulaExpressive.iosSections = sender.isOn
            NebulaSettingsStyle.applySectionInsets(to: tableView)
            refreshRows()
        } else {
            save(.boolean(sender.isOn), key)
        }
    }
}
