import UIKit
import Display
import AccountContext
import TelegramCore
import TelegramPresentationData
import NebulaSettingsContract

final class NebulaBubbleOutlineController: UITableViewController {
    private let context: AccountContext
    private let theme: PresentationTheme
    private let ru: Bool
    private let prefs = NebulaMessagePreferences.shared
    private let palette = [0xffffff, 0x000000, 0x969ba4, 0x71caff, 0xb49aff, 0xff90b3, 0x76dfa7, 0xffba67]

    init(context: AccountContext, theme: PresentationTheme, russian: Bool) {
        self.context = context
        self.theme = theme
        self.ru = russian
        super.init(style: .insetGrouped)
        self.title = ru ? "Пузыри сообщений" : "Message bubbles"
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }

    override func viewDidLoad() {
        super.viewDidLoad()
        NebulaSettingsStyle.apply(theme: theme, to: self)
        tableView.rowHeight = UITableView.automaticDimension
        tableView.estimatedRowHeight = 62
    }

    override func numberOfSections(in tableView: UITableView) -> Int { prefs.bubbleOutline.enabled ? 2 : 1 }

    override func tableView(_ tableView: UITableView, numberOfRowsInSection section: Int) -> Int {
        section == 0 ? 2 : 3
    }

    private func widthName(_ steps: Int) -> String {
        let half = steps.isMultiple(of: 2) ? "" : (ru ? ",5" : ".5")
        return String(steps / 2) + half + " pt"
    }

    private func hex(_ rgb: Int) -> String { String(format: "#%06X", rgb) }

    private func colorTitle(_ incoming: Bool) -> String {
        incoming ? (ru ? "Входящие" : "Incoming") : (ru ? "Исходящие" : "Outgoing")
    }

    override func tableView(_ tableView: UITableView, cellForRowAt indexPath: IndexPath) -> UITableViewCell {
        let value = prefs.bubbleOutline
        let cell = UITableViewCell(style: .value1, reuseIdentifier: nil)
        if indexPath.section == 0 {
            cell.selectionStyle = .none
            if indexPath.row == 0 {
                cell.textLabel?.text = ru ? "Обводка пузырей" : "Bubble outlines"
                let toggle = NebulaSwitchControl()
                toggle.isOn = value.enabled
                toggle.accessibilityLabel = cell.textLabel?.text
                toggle.addTarget(self, action: #selector(self.toggled(_:)), for: .valueChanged)
                cell.accessoryView = toggle
            } else {
                addPreview(to: cell.contentView, style: value)
            }
        } else {
            cell.accessoryType = .disclosureIndicator
            if indexPath.row == 0 {
                cell.textLabel?.text = ru ? "Толщина линии" : "Line width"
                cell.detailTextLabel?.text = widthName(value.steps)
            } else {
                let incoming = indexPath.row == 1
                let rgb = incoming ? value.incoming : value.outgoing
                cell.textLabel?.text = colorTitle(incoming)
                cell.detailTextLabel?.text = hex(rgb)
                cell.imageView?.image = UIImage(systemName: "circle.fill")?.withTintColor(nebulaBubbleColor(rgb), renderingMode: .alwaysOriginal)
            }
        }
        NebulaSettingsStyle.finish(cell, theme: theme)
        return cell
    }

    @objc private func toggled(_ sender: NebulaSwitchControl) {
        var value = prefs.bubbleOutline
        value.enabled = sender.isOn
        prefs.setBubbleOutline(value)
        tableView.reloadData()
    }

    override func tableView(_ tableView: UITableView, didSelectRowAt indexPath: IndexPath) {
        tableView.deselectRow(at: indexPath, animated: true)
        guard indexPath.section == 1 else { return }
        let value = prefs.bubbleOutline
        if indexPath.row == 0 {
            NebulaChoiceController.show(from: self, title: ru ? "Толщина линии" : "Line width",
                choices: NebulaBubbleOutline.widths.map { self.widthName($0) }, selected: value.steps - 1,
                russian: ru, theme: theme) { [weak self] index in
                guard let self else { return }
                var updated = self.prefs.bubbleOutline
                updated.setWidth(index + 1)
                self.prefs.setBubbleOutline(updated)
                self.tableView.reloadData()
            }
            return
        }
        let incoming = indexPath.row == 1
        let rgb = incoming ? value.incoming : value.outgoing
        let choices = ru
            ? ["Белый", "Чёрный", "Серый", "Голубой", "Сиреневый", "Розовый", "Мятный", "Оранжевый", "Свой цвет…"]
            : ["White", "Black", "Grey", "Blue", "Lilac", "Pink", "Mint", "Orange", "Custom colour…"]
        NebulaChoiceController.show(from: self, title: colorTitle(incoming), choices: choices,
            selected: palette.firstIndex(of: rgb) ?? palette.count, russian: ru, theme: theme,
            subtitles: palette.map { self.hex($0) } + ["#RRGGBB"]) { [weak self] index in
            guard let self else { return }
            if self.palette.indices.contains(index) {
                self.setColor(self.palette[index], incoming: incoming)
            } else {
                self.editColor(rgb, incoming: incoming)
            }
        }
    }

    private func setColor(_ rgb: Int, incoming: Bool) {
        var value = prefs.bubbleOutline
        value.setColor(rgb, forIncoming: incoming)
        prefs.setBubbleOutline(value)
        tableView.reloadData()
    }

    private func editColor(_ rgb: Int, incoming: Bool) {
        let alert = UIAlertController(title: colorTitle(incoming), message: "#RRGGBB", preferredStyle: .alert)
        alert.addTextField { field in
            field.text = self.hex(rgb)
            field.keyboardType = .asciiCapable
            field.autocapitalizationType = .allCharacters
            field.autocorrectionType = .no
            field.addTarget(self, action: #selector(self.hexChanged(_:)), for: .editingChanged)
        }
        alert.addAction(UIAlertAction(title: ru ? "Отмена" : "Cancel", style: .cancel))
        let save = UIAlertAction(title: ru ? "Готово" : "Done", style: .default) { [weak self, weak alert] _ in
            guard let color = NebulaBubbleOutline.parseRGB(alert?.textFields?.first?.text ?? "") else { return }
            self?.setColor(color, incoming: incoming)
        }
        alert.addAction(save)
        alert.preferredAction = save
        present(alert, animated: true)
    }

    @objc private func hexChanged(_ field: UITextField) {
        (presentedViewController as? UIAlertController)?.preferredAction?.isEnabled = NebulaBubbleOutline.parseRGB(field.text ?? "") != nil
    }

    private func addPreview(to content: UIView, style: NebulaBubbleOutline) {
        let data = context.sharedContext.currentPresentationData.with { $0 }
        let corners = data.chatBubbleCorners
        let radius = corners.mainRadius
        let small = corners.mergeBubbleCorners && radius >= 10 ? corners.auxiliaryRadius : radius
        let stack = UIStackView()
        stack.axis = .vertical
        stack.spacing = 0
        stack.translatesAutoresizingMaskIntoConstraints = false
        content.addSubview(stack)
        NSLayoutConstraint.activate([
            stack.leadingAnchor.constraint(equalTo: content.leadingAnchor, constant: 10),
            stack.trailingAnchor.constraint(equalTo: content.trailingAnchor, constant: -10),
            stack.topAnchor.constraint(equalTo: content.topAnchor, constant: 10),
            stack.bottomAnchor.constraint(equalTo: content.bottomAnchor, constant: -10)
        ])
        func add(_ text: String, incoming: Bool, neighbors: MessageBubbleImageNeighbors) {
            let row = UIView()
            stack.addArrangedSubview(row)
            let colors = incoming ? theme.chat.message.incoming : theme.chat.message.outgoing
            let fill = colors.bubble.withWallpaper.fill.first ?? theme.list.itemBlocksBackgroundColor
            func image(mask: Bool) -> UIImage {
                return messageBubbleImage(maxCornerRadius: radius, minCornerRadius: small, incoming: incoming,
                    fillColor: mask ? .black : fill, strokeColor: .clear, neighbors: neighbors, theme: theme.chat,
                    wallpaper: .color(0xffffff), knockout: false, mask: mask, extendedEdges: true, tail: incoming || corners.bubbleMode)
            }
            let bubble = UIImageView(image: image(mask: false))
            bubble.translatesAutoresizingMaskIntoConstraints = false
            row.addSubview(bubble)
            if style.enabled {
                let rgb = incoming ? style.incoming : style.outgoing
                let overlay = UIImageView(image: nebulaBubbleStroke(mask: image(mask: true), color: nebulaBubbleColor(rgb), width: CGFloat(style.steps) / 2))
                overlay.translatesAutoresizingMaskIntoConstraints = false
                bubble.addSubview(overlay)
                NSLayoutConstraint.activate([
                    overlay.leadingAnchor.constraint(equalTo: bubble.leadingAnchor),
                    overlay.trailingAnchor.constraint(equalTo: bubble.trailingAnchor),
                    overlay.topAnchor.constraint(equalTo: bubble.topAnchor),
                    overlay.bottomAnchor.constraint(equalTo: bubble.bottomAnchor)
                ])
            }
            let label = UILabel()
            label.font = .preferredFont(forTextStyle: .subheadline)
            label.textColor = nebulaReadableInk(colors.primaryTextColor, on: fill)
            label.text = text
            label.numberOfLines = 0
            label.adjustsFontForContentSizeCategory = true
            label.translatesAutoresizingMaskIntoConstraints = false
            label.setContentHuggingPriority(.required, for: .horizontal)
            bubble.addSubview(label)
            NSLayoutConstraint.activate([
                incoming ? bubble.leadingAnchor.constraint(equalTo: row.leadingAnchor) : bubble.trailingAnchor.constraint(equalTo: row.trailingAnchor),
                bubble.widthAnchor.constraint(lessThanOrEqualTo: row.widthAnchor),
                bubble.topAnchor.constraint(equalTo: row.topAnchor),
                bubble.bottomAnchor.constraint(equalTo: row.bottomAnchor),
                bubble.heightAnchor.constraint(greaterThanOrEqualToConstant: 40),
                label.leadingAnchor.constraint(equalTo: bubble.leadingAnchor, constant: incoming ? 20 : 14),
                label.trailingAnchor.constraint(equalTo: bubble.trailingAnchor, constant: incoming ? -14 : -20),
                label.centerYAnchor.constraint(equalTo: bubble.centerYAnchor),
                label.topAnchor.constraint(greaterThanOrEqualTo: bubble.topAnchor, constant: 9)
            ])
        }
        add(ru ? "Привет!" : "Hey!", incoming: true, neighbors: .bottom)
        add(ru ? "Как дела?" : "How are you?", incoming: true, neighbors: .top(side: false))
        add(ru ? "Всё отлично!" : "All good!", incoming: false, neighbors: .none)
    }
}
