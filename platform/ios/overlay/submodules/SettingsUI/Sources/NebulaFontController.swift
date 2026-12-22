import UIKit
import UniformTypeIdentifiers
import Display
import TelegramPresentationData
import NebulaSettingsContract

/// Interface font (Android `NebulaFontFragment`): Telegram's system font or an
/// imported TTF/OTF. The file is checked before it replaces the last working one;
/// the choice applies after a restart.
final class NebulaFontController: UITableViewController, UIDocumentPickerDelegate {
    private let ru: Bool
    private let theme: PresentationTheme
    private var families: [(name: String, faces: [String])] = []
    private var importing = false
    private var active: [String] {
        guard customEnabled, let name = NebulaCustomFont.selectedName else { return [] }
        return families.first(where: { $0.faces.contains(name) })?.faces ?? []
    }

    init(russian: Bool, theme: PresentationTheme) {
        self.ru = russian
        self.theme = theme
        super.init(style: .insetGrouped)
        title = ru ? "Шрифт" : "Font"
    }
    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }

    private var customEnabled: Bool { UserDefaults.standard.bool(forKey: NebulaFontFile.enabledKey) && NebulaCustomFont.hasFile }

    override func viewDidLoad() {
        super.viewDidLoad()
        reloadFamilies()
        NebulaSettingsStyle.apply(theme: theme, to: self)
        tableView.rowHeight = UITableView.automaticDimension
        tableView.estimatedRowHeight = 56
        navigationItem.rightBarButtonItem = UIBarButtonItem(barButtonSystemItem: .done, target: self, action: #selector(close))
    }
    @objc private func close() { dismiss(animated: true) }

    private func reloadFamilies() {
        families = NebulaCustomFont.families().map { (name: $0.key, faces: $0.value) }.sorted {
            $0.name.localizedCaseInsensitiveCompare($1.name) == .orderedAscending
        }
    }

    override func numberOfSections(in tableView: UITableView) -> Int { 3 }
    override func tableView(_ tableView: UITableView, numberOfRowsInSection section: Int) -> Int {
        section == 2 ? families.count + 1 : 1
    }
    override func tableView(_ tableView: UITableView, titleForHeaderInSection section: Int) -> String? {
        if section == 1 { return ru ? "Шрифт приложения" : "App font" }
        if section == 2 { return ru ? "Мои шрифты" : "My fonts" }
        return nil
    }
    override func tableView(_ tableView: UITableView, titleForFooterInSection section: Int) -> String? {
        guard section == 2 else { return nil }
        return ru ? "Выберите один или несколько файлов TTF или OTF до 8 МБ каждый. Шрифт кода останется моноширинным." : "Choose one or more TTF or OTF files up to 8 MB each. Code stays monospaced."
    }

    private func preview(_ cell: UITableViewCell) {
        cell.selectionStyle = .none
        let stack = UIStackView()
        stack.axis = .vertical
        stack.spacing = 4
        stack.translatesAutoresizingMaskIntoConstraints = false
        cell.contentView.addSubview(stack)
        let margins = cell.contentView.layoutMarginsGuide
        NSLayoutConstraint.activate([
            stack.topAnchor.constraint(equalTo: margins.topAnchor),
            stack.bottomAnchor.constraint(equalTo: margins.bottomAnchor),
            stack.leadingAnchor.constraint(equalTo: margins.leadingAnchor),
            stack.trailingAnchor.constraint(equalTo: margins.trailingAnchor)
        ])
        let base = active.first.flatMap { UIFont(name: $0, size: 16) } ?? UIFont.systemFont(ofSize: 16)
        let example = NSMutableAttributedString(string: ru ? "Как вам шрифт? " : "How does it look? ", attributes: [.font: base])
        for (text, trait) in [(ru ? "Жирный, " : "Bold, ", UIFontDescriptor.SymbolicTraits.traitBold),
                              (ru ? "курсив, " : "italic, ", UIFontDescriptor.SymbolicTraits.traitItalic)] {
            let face = base.fontDescriptor.withSymbolicTraits(trait).map { UIFont(descriptor: $0, size: 16) } ?? base
            example.append(NSAttributedString(string: text, attributes: [.font: face]))
        }
        example.append(NSAttributedString(string: ru ? "ссылка" : "link", attributes: [.underlineStyle: NSUnderlineStyle.single.rawValue, .font: base]))
        for outgoing in [false, true] {
            let label = UILabel()
            label.font = base
            label.numberOfLines = 0
            if outgoing {
                label.text = ru ? "Ещё пара строк для проверки\n0123456789" : "The quick brown fox jumps over the lazy dog\n0123456789"
            } else {
                label.attributedText = example
            }
            label.textColor = theme.list.itemPrimaryTextColor
            let bubble = UIStackView(arrangedSubviews: [label])
            bubble.isLayoutMarginsRelativeArrangement = true
            bubble.directionalLayoutMargins = NSDirectionalEdgeInsets(top: 8, leading: 12, bottom: 8, trailing: 12)
            bubble.layer.cornerRadius = 16
            bubble.backgroundColor = outgoing ? theme.list.itemAccentColor.withAlphaComponent(0.23) : theme.list.itemSecondaryTextColor.withAlphaComponent(0.12)
            let spacer = UIView()
            let line = UIStackView(arrangedSubviews: outgoing ? [spacer, bubble] : [bubble, spacer])
            spacer.widthAnchor.constraint(greaterThanOrEqualToConstant: 24).isActive = true
            stack.addArrangedSubview(line)
        }
    }

    override func tableView(_ tableView: UITableView, cellForRowAt indexPath: IndexPath) -> UITableViewCell {
        let cell = UITableViewCell(style: .subtitle, reuseIdentifier: nil)
        NebulaSettingsStyle.finish(cell, theme: theme)
        cell.tintColor = theme.list.itemAccentColor
        if indexPath.section == 0 {
            preview(cell)
        } else if indexPath.section == 1 {
            cell.imageView?.image = NebulaSettingsStyle.icon(symbol: "textformat")
            cell.textLabel?.text = ru ? "Системный шрифт Telegram" : "Telegram system font"
            cell.accessoryType = active.isEmpty ? .checkmark : .none
        } else if indexPath.row < families.count {
            let family = families[indexPath.row]
            cell.textLabel?.text = family.name
            cell.textLabel?.font = family.faces.first.flatMap { UIFont(name: $0, size: 17) } ?? UIFont.systemFont(ofSize: 17)
            cell.detailTextLabel?.text = (ru ? "Начертаний — " : "Styles — ") + String(family.faces.count)
            cell.imageView?.image = NebulaSettingsStyle.icon(symbol: "textformat")
            cell.accessoryType = family.faces == active ? .checkmark : .none
        } else {
            cell.imageView?.image = NebulaSettingsStyle.icon(symbol: "plus", color: theme.list.itemAccentColor)
            cell.textLabel?.text = importing ? (ru ? "Импорт…" : "Importing…") : (ru ? "Добавить TTF или OTF" : "Add TTF or OTF")
            cell.textLabel?.textColor = theme.list.itemAccentColor
        }
        return cell
    }

    override func tableView(_ tableView: UITableView, didSelectRowAt indexPath: IndexPath) {
        tableView.deselectRow(at: indexPath, animated: true)
        guard !importing, indexPath.section > 0 else { return }
        if indexPath.section == 2 && indexPath.row == families.count {
            let picker = UIDocumentPickerViewController(forOpeningContentTypes: [.font], asCopy: true)
            picker.delegate = self
            picker.allowsMultipleSelection = true
            present(picker, animated: true)
            return
        }
        NebulaCustomFont.select(indexPath.section == 1 ? [] : families[indexPath.row].faces)
        tableView.reloadData()
        showRestartNote()
    }

    func documentPicker(_ controller: UIDocumentPickerViewController, didPickDocumentsAt urls: [URL]) {
        guard !urls.isEmpty, !importing else { return }
        importing = true
        tableView.reloadData()
        DispatchQueue.global(qos: .userInitiated).async { [weak self] in
            var names: [String] = []
            for url in urls {
                let scoped = url.startAccessingSecurityScopedResource()
                defer { if scoped { url.stopAccessingSecurityScopedResource() } }
                do {
                    let size = (try url.resourceValues(forKeys: [.fileSizeKey])).fileSize ?? 0
                    guard size > 0, size <= NebulaFontFile.limit else { continue }
                    let data = try Data(contentsOf: url)
                    try NebulaFontFile.validate(data)
                    names.append(try NebulaCustomFont.install(data))
                } catch { continue }
            }
            let imported = names
            DispatchQueue.main.async { [weak self] in
                guard let self else { return }
                self.importing = false
                self.reloadFamilies()
                if let name = imported.first, let family = self.families.first(where: { $0.faces.contains(name) }) {
                    NebulaCustomFont.select(family.faces)
                }
                self.tableView.reloadData()
                if imported.count < urls.count {
                    let message = self.ru ? "Проверьте формат и размер файлов. Поддерживаются TTF и OTF до 8 МБ." : "Check the files. Use TTF or OTF up to 8 MB each."
                    let alert = UIAlertController(title: self.ru ? "Не все шрифты загружены" : "Some fonts failed to import", message: message, preferredStyle: .alert)
                    alert.addAction(UIAlertAction(title: "OK", style: .default))
                    self.present(alert, animated: true)
                } else {
                    self.showRestartNote()
                }
            }
        }
    }

    private func showRestartNote() {
        let alert = UIAlertController(title: ru ? "Шрифт выбран" : "Font selected", message: ru ? "Перезапустите приложение, чтобы применить шрифт." : "Restart the app to apply the font.", preferredStyle: .alert)
        alert.addAction(UIAlertAction(title: "OK", style: .default))
        present(alert, animated: true)
    }
}
