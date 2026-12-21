import UIKit
import TelegramPresentationData
import NebulaSettingsContract

/// Selections are applied immediately. A tile is one accessible button, including its preview.
final class NebulaPlaybackController: UIViewController {
    private let ru: Bool
    private let theme: PresentationTheme
    private let navigationOnly: Bool
    private let stack = UIStackView()
    private let scroll = UIScrollView()
    private let pages: UISegmentedControl
    private typealias Option = NebulaPlaybackLook

    init(russian: Bool, theme: PresentationTheme, navigationOnly: Bool) {
        self.ru = russian
        self.theme = theme
        self.navigationOnly = navigationOnly
        self.pages = UISegmentedControl(items: russian ? ["Мини-плеер", "Плеер", "Жесты"] : ["Mini player", "Player", "Gestures"])
        super.init(nibName: nil, bundle: nil)
    }

    required init?(coder: NSCoder) { fatalError() }

    override func viewDidLoad() {
        super.viewDidLoad()
        NebulaSettingsStyle.apply(theme: theme, to: self)
        title = navigationOnly ? (ru ? "Нижняя панель" : "Tab bar") : (ru ? "Музыка" : "Music")
        navigationItem.rightBarButtonItem = UIBarButtonItem(barButtonSystemItem: .done, target: self, action: #selector(close))
        view.addSubview(scroll)
        scroll.translatesAutoresizingMaskIntoConstraints = false
        scroll.addSubview(stack)
        stack.axis = .vertical
        stack.spacing = 12
        stack.translatesAutoresizingMaskIntoConstraints = false
        let guide = view.safeAreaLayoutGuide
        NSLayoutConstraint.activate([
            scroll.topAnchor.constraint(equalTo: guide.topAnchor), scroll.leadingAnchor.constraint(equalTo: guide.leadingAnchor),
            scroll.trailingAnchor.constraint(equalTo: guide.trailingAnchor), scroll.bottomAnchor.constraint(equalTo: guide.bottomAnchor),
            stack.topAnchor.constraint(equalTo: scroll.contentLayoutGuide.topAnchor, constant: 12),
            stack.leadingAnchor.constraint(equalTo: scroll.contentLayoutGuide.leadingAnchor, constant: 14),
            stack.trailingAnchor.constraint(equalTo: scroll.contentLayoutGuide.trailingAnchor, constant: -14),
            stack.bottomAnchor.constraint(equalTo: scroll.contentLayoutGuide.bottomAnchor, constant: -26),
            stack.widthAnchor.constraint(equalTo: scroll.frameLayoutGuide.widthAnchor, constant: -28)
        ])
        pages.selectedSegmentIndex = 0
        pages.addTarget(self, action: #selector(pageChanged), for: .valueChanged)
        rebuild()
    }

    @objc private func close() { dismiss(animated: true) }
    @objc private func pageChanged() {
        scroll.contentOffset = .zero
        rebuild()
    }

    @objc private func choose(_ sender: PlaybackTile) {
        let offset = scroll.contentOffset
        sender.option.select(sender.index)
        rebuild()
        view.layoutIfNeeded()
        scroll.contentOffset = offset
        UISelectionFeedbackGenerator().selectionChanged()
    }

    private func rebuild() {
        for v in stack.arrangedSubviews { v.removeFromSuperview() }
        if navigationOnly {
            group(.dock, ru ? "Стиль нижней панели" : "Tab bar style")
            return
        }
        stack.addArrangedSubview(pages)
        switch pages.selectedSegmentIndex {
        case 0:
            let panel = NebulaTrackPanel(frame: .zero)
            panel.configure(title: ru ? "Название трека" : "Track title", artist: ru ? "Исполнитель" : "Artist", dark: theme.overallDarkAppearance, accent: theme.list.itemAccentColor, russian: ru)
            panel.setProgress(0.38, remaining: 0)
            panel.heightAnchor.constraint(equalToConstant: 46).isActive = true
            panel.isUserInteractionEnabled = false
            panel.accessibilityElementsHidden = true
            stack.addArrangedSubview(panel)
            group(.mini, ru ? "Стиль мини-плеера" : "Mini player style")
            group(.backdrop, ru ? "Фон" : "Background")
            group(.art, ru ? "Форма обложки" : "Cover shape")
            group(.corners, ru ? "Скругление границ" : "Corners")
            group(.progress, ru ? "Индикатор прогресса" : "Progress")
        case 1:
            group(.cover, ru ? "Стиль обложки" : "Cover style")
            group(.background, ru ? "Фон плеера" : "Player background")
            group(.alignment, ru ? "Заголовок" : "Title")
            group(.queue, ru ? "Очередь" : "Queue")
            group(.play, ru ? "Кнопка воспроизведения" : "Play button")
        default:
            group(.miniLeft, ru ? "Мини-плеер · свайп влево" : "Mini player · swipe left")
            group(.miniRight, ru ? "Мини-плеер · свайп вправо" : "Mini player · swipe right")
            group(.fullLeft, ru ? "Обложка · свайп влево" : "Cover · swipe left")
            group(.fullRight, ru ? "Обложка · свайп вправо" : "Cover · swipe right")
            group(.doubleTap, ru ? "Двойное касание обложки" : "Double-tap cover")
        }
    }

    private func group(_ option: Option, _ name: String) {
        let header = UILabel()
        header.font = .preferredFont(forTextStyle: .headline)
        header.numberOfLines = 0
        header.text = name
        header.textColor = theme.list.itemPrimaryTextColor
        header.accessibilityTraits = .header
        stack.addArrangedSubview(header)
        let names = option.labels(ru)
        let columns = names.count == 3 && !traitCollection.preferredContentSizeCategory.isAccessibilityCategory ? 3 : 2
        var row = UIStackView()
        for (i, title) in names.enumerated() {
            if i % columns == 0 {
                row = UIStackView()
                row.spacing = 9
                row.distribution = .fillEqually
                stack.addArrangedSubview(row)
            }
            let tile = PlaybackTile(option: option, index: i, name: title, ru: ru, theme: theme)
            tile.addTarget(self, action: #selector(choose(_:)), for: .touchUpInside)
            row.addArrangedSubview(tile)
        }
        if row.arrangedSubviews.count < columns { row.addArrangedSubview(UIView()) }
        stack.setCustomSpacing(22, after: row)
    }
}

private final class PlaybackTile: UIControl {
    let option: NebulaPlaybackLook
    let index: Int
    private let mark = UIImageView()
    private let label = UILabel()
    private let panel: NebulaTrackPanel?
    private let symbol = UIImageView()
    private let accent: UIColor
    private let gradient = CAGradientLayer()

    init(option: NebulaPlaybackLook, index: Int, name: String, ru: Bool, theme: PresentationTheme) {
        self.option = option
        self.index = index
        self.accent = theme.list.itemAccentColor
        switch option {
        case .mini, .backdrop, .art, .corners, .progress: panel = NebulaTrackPanel(frame: .zero)
        default: panel = nil
        }
        super.init(frame: .zero)
        let selected = option.value == index
        let ink = theme.list.itemPrimaryTextColor
        isAccessibilityElement = true
        accessibilityLabel = name
        accessibilityTraits = selected ? [.button, .selected] : .button
        layer.cornerRadius = 16
        layer.borderWidth = selected ? 2 : 1
        layer.borderColor = (selected ? accent : ink.withAlphaComponent(0.11)).cgColor
        backgroundColor = theme.list.itemBlocksBackgroundColor
        gradient.cornerRadius = 16
        gradient.colors = [accent.withAlphaComponent(selected ? 0.21 : 0.035).cgColor, accent.withAlphaComponent(selected ? 0.12 : 0.035).cgColor]
        layer.addSublayer(gradient)
        mark.image = UIImage(systemName: selected ? "checkmark.circle.fill" : "circle")
        mark.tintColor = selected ? accent : ink.withAlphaComponent(0.17)
        addSubview(mark)
        label.text = name
        label.textAlignment = .center
        label.textColor = selected ? ink : theme.list.itemSecondaryTextColor
        label.font = .systemFont(ofSize: 13, weight: selected ? .semibold : .regular)
        label.adjustsFontSizeToFitWidth = true
        label.minimumScaleFactor = 0.72
        label.numberOfLines = 2
        addSubview(label)
        if let panel {
            panel.configure(title: ru ? "Название трека" : "Track title", artist: ru ? "Исполнитель" : "Artist", dark: theme.overallDarkAppearance, accent: accent, russian: ru, option: option, index: index)
            panel.setProgress(0.37, remaining: 0)
            panel.isUserInteractionEnabled = false
            addSubview(panel)
        } else {
            let symbols: [String]
            switch option {
            case .play: symbols = ["play.circle.fill", "play.rectangle.fill", "play.fill"]
            case .queue: symbols = ["rectangle.fill", "list.bullet"]
            case .cover: symbols = ["square.fill", "circle.fill", "rectangle.expand.vertical"]
            case .background: symbols = ["drop.fill", "photo", "nosign", "circle.lefthalf.fill"]
            case .alignment: symbols = ["text.alignleft", "text.aligncenter", "text.alignright"]
            case .dock: symbols = []
            default: symbols = ["forward.fill", "backward.fill", "playpause.fill", "minus.circle"]
            }
            symbol.contentMode = .scaleAspectFit
            symbol.tintColor = selected ? accent : ink.withAlphaComponent(0.64)
            if !symbols.isEmpty { symbol.image = UIImage(systemName: symbols[index]) ?? UIImage(systemName: "music.note") }
            addSubview(symbol)
        }
        heightAnchor.constraint(equalToConstant: option == .mini ? 132 : 100).isActive = true
    }

    required init?(coder: NSCoder) { fatalError() }

    override func layoutSubviews() {
        super.layoutSubviews()
        gradient.frame = bounds
        mark.frame = CGRect(x: bounds.width - 25, y: 7, width: 18, height: 18)
        label.frame = CGRect(x: 4, y: bounds.maxY - 38, width: bounds.width - 8, height: 34)
        symbol.frame = CGRect(x: bounds.midX - 18, y: 26, width: 36, height: 31)
        if let panel {
            let scale = max(0.1, (bounds.width - 12) / 280)
            panel.bounds = CGRect(x: 0, y: 0, width: 280, height: 42)
            panel.center = CGPoint(x: bounds.midX, y: bounds.midY - 6)
            panel.transform = CGAffineTransform(scaleX: scale, y: scale)
        }
    }

    override func draw(_ rect: CGRect) {
        guard option == .dock else { return }
        let w = min(bounds.width - 22, [104, 96, 84, 66][index])
        let bar = CGRect(x: bounds.midX - w / 2, y: 34, width: w, height: 21)
        accent.withAlphaComponent(0.18).setFill()
        UIBezierPath(roundedRect: bar, cornerRadius: index == 0 ? 2 : 10).fill()
        for i in 0 ..< 4 {
            accent.withAlphaComponent(i == 1 ? 1 : 0.48).setFill()
            UIBezierPath(ovalIn: CGRect(x: bar.minX + w * (CGFloat(i) + 0.5) / 4 - 3, y: 41, width: 6, height: 6)).fill()
        }
    }
}
