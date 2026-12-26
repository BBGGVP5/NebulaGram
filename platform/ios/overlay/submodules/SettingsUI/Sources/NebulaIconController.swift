import UIKit
import TelegramPresentationData

/// Browsing changes only the preview. SpringBoard owns the applied selection.
public final class NebulaIconController: UIViewController, UIScrollViewDelegate {
    var didChange: (() -> Void)?
    private let russian: Bool
    private let theme: PresentationTheme?
    private let names = ["Blue", "NewYear", "Snowfall", "Ocean", "Aurora", "Sunset", "Graphite", "Pearl", "Ink", "Paper", "Mint", "Lavender", "Tangerine", "Rose", "Orbit", "Blueprint", "Nova", "Monogram"]
    private let carousel = UIScrollView()
    private let strip = UIScrollView()
    private let nameLabel = UILabel()
    private let detail = UILabel()
    private let apply = UIButton(type: .system)
    private var large: [UIButton] = []
    private var small: [UIButton] = []
    private var selected = 0
    private var applying = false
    private var step: CGFloat = 0
    private var lastSize: CGSize = .zero

    public init(russian: Bool, theme: PresentationTheme? = nil) {
        self.russian = russian
        self.theme = theme
        super.init(nibName: nil, bundle: nil)
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }

    public override func viewDidLoad() {
        super.viewDidLoad()
        title = russian ? "Иконка приложения" : "App Icon"
        NebulaSettingsStyle.apply(theme: theme, to: self)
        view.backgroundColor = theme?.list.blocksBackgroundColor ?? .systemGroupedBackground
        navigationItem.leftBarButtonItem = UIBarButtonItem(barButtonSystemItem: .close, target: self, action: #selector(close))
        let page = UIScrollView()
        page.alwaysBounceVertical = false
        page.showsVerticalScrollIndicator = false
        page.contentInsetAdjustmentBehavior = .never
        let stack = UIStackView()
        stack.axis = .vertical
        stack.spacing = 12
        page.translatesAutoresizingMaskIntoConstraints = false
        stack.translatesAutoresizingMaskIntoConstraints = false
        view.addSubview(page)
        page.addSubview(stack)
        let safe = view.safeAreaLayoutGuide
        NSLayoutConstraint.activate([
            page.topAnchor.constraint(equalTo: safe.topAnchor), page.bottomAnchor.constraint(equalTo: safe.bottomAnchor),
            page.leadingAnchor.constraint(equalTo: safe.leadingAnchor), page.trailingAnchor.constraint(equalTo: safe.trailingAnchor),
            stack.topAnchor.constraint(equalTo: page.contentLayoutGuide.topAnchor, constant: 12),
            stack.bottomAnchor.constraint(equalTo: page.contentLayoutGuide.bottomAnchor, constant: -16),
            stack.leadingAnchor.constraint(equalTo: page.contentLayoutGuide.leadingAnchor),
            stack.trailingAnchor.constraint(equalTo: page.contentLayoutGuide.trailingAnchor),
            stack.widthAnchor.constraint(equalTo: page.frameLayoutGuide.widthAnchor),
            stack.heightAnchor.constraint(greaterThanOrEqualTo: page.frameLayoutGuide.heightAnchor, constant: -28)
        ])
        for scroller in [carousel, strip] {
            scroller.showsHorizontalScrollIndicator = false
            scroller.decelerationRate = .fast
            scroller.contentInsetAdjustmentBehavior = .never
            scroller.semanticContentAttribute = .forceLeftToRight
        }
        let top = UIView(), bottom = UIView()
        stack.addArrangedSubview(top)
        stack.addArrangedSubview(carousel)
        let text = UIStackView(arrangedSubviews: [nameLabel, detail])
        text.axis = .vertical
        text.spacing = 8
        text.isLayoutMarginsRelativeArrangement = true
        text.layoutMargins = UIEdgeInsets(top: 0, left: 22, bottom: 0, right: 22)
        for label in [nameLabel, detail] {
            label.adjustsFontForContentSizeCategory = true
            label.numberOfLines = 0
            label.textAlignment = .center
        }
        nameLabel.font = .preferredFont(forTextStyle: .title1)
        nameLabel.textColor = theme?.list.itemPrimaryTextColor ?? .label
        nameLabel.accessibilityTraits.insert(.header)
        detail.font = .preferredFont(forTextStyle: .subheadline)
        detail.textColor = theme?.list.itemSecondaryTextColor ?? .secondaryLabel
        stack.addArrangedSubview(text)
        stack.addArrangedSubview(bottom)
        stack.addArrangedSubview(strip)
        let footer = UIStackView(arrangedSubviews: [apply])
        footer.isLayoutMarginsRelativeArrangement = true
        footer.layoutMargins = UIEdgeInsets(top: 0, left: 16, bottom: 0, right: 16)
        stack.addArrangedSubview(footer)
        top.heightAnchor.constraint(equalTo: bottom.heightAnchor).isActive = true
        top.heightAnchor.constraint(greaterThanOrEqualToConstant: 0).isActive = true
        carousel.heightAnchor.constraint(equalToConstant: 212).isActive = true
        strip.heightAnchor.constraint(equalToConstant: 68).isActive = true
        apply.heightAnchor.constraint(greaterThanOrEqualToConstant: 52).isActive = true
        apply.titleLabel?.font = .preferredFont(forTextStyle: .headline)
        apply.titleLabel?.adjustsFontForContentSizeCategory = true
        apply.layer.cornerRadius = 26
        apply.backgroundColor = theme?.list.itemAccentColor ?? .systemBlue
        apply.setTitleColor(theme?.list.itemCheckColors.foregroundColor ?? .white, for: .normal)
        apply.addTarget(self, action: #selector(commit), for: .touchUpInside)
        for index in 0...names.count {
            let name = iconName(at: index)
            if name == UIApplication.shared.alternateIconName { selected = index }
            let image = Self.artwork(named: name)
            for scroller in [carousel, strip] {
                let button = UIButton(type: .custom)
                button.tag = index
                button.accessibilityLabel = label(at: index)
                button.setImage(image, for: .normal)
                button.imageView?.contentMode = .scaleAspectFit
                button.clipsToBounds = true
                button.layer.cornerCurve = .continuous
                button.addTarget(self, action: #selector(choose(_:)), for: .touchUpInside)
                scroller.addSubview(button)
                if scroller === carousel { large.append(button) } else { small.append(button) }
            }
        }
        carousel.delegate = self
        refresh()
    }

    private func iconName(at index: Int) -> String? {
        index == 0 ? nil : "Nebula\(names[index - 1])Icon"
    }

    private func label(at index: Int) -> String {
        guard index > 0 else { return russian ? "Основная" : "Default" }
        switch names[index - 1] {
        case "Snowfall": return russian ? "Снегопад" : "Snowfall"
        case "NewYear": return russian ? "Новый год" : "New Year"
        default: return names[index - 1]
        }
    }

    static func artwork(named name: String?) -> UIImage? {
        let resource = name ?? "NebulaBlueIcon"
        let file = resource + "@3x"
        let url = Bundle.main.url(forResource: file, withExtension: "png", subdirectory: resource + ".alticon")
            ?? Bundle.main.url(forResource: file, withExtension: "png")
        return url.flatMap { UIImage(contentsOfFile: $0.path) } ?? UIImage(named: resource) ?? UIImage(systemName: "paperplane.fill")
    }

    public override func viewDidLayoutSubviews() {
        super.viewDidLayoutSubviews()
        guard carousel.bounds.width > 0, carousel.bounds.size != lastSize else { return }
        lastSize = carousel.bounds.size
        let width = lastSize.width
        step = min(210, width * 0.48)
        carousel.delegate = nil
        for (scroller, buttons, stride, side) in [(carousel, large, step, step * 0.90), (strip, small, CGFloat(64), CGFloat(52))] {
            scroller.contentSize = CGSize(width: width + CGFloat(names.count) * stride, height: scroller.bounds.height)
            for (index, button) in buttons.enumerated() {
                button.bounds = CGRect(x: 0, y: 0, width: side, height: side)
                button.center = CGPoint(x: width / 2 + CGFloat(index) * stride, y: scroller.bounds.height / 2)
                button.layer.cornerRadius = side * 0.23
            }
            scroller.setContentOffset(CGPoint(x: CGFloat(selected) * stride, y: 0), animated: false)
        }
        carousel.delegate = self
        scrollViewDidScroll(carousel)
    }

    public func scrollViewWillEndDragging(_ scrollView: UIScrollView, withVelocity velocity: CGPoint, targetContentOffset target: UnsafeMutablePointer<CGPoint>) {
        guard step > 0 else { return }
        target.pointee.x = max(0, min(CGFloat(names.count), (target.pointee.x / step).rounded())) * step
    }

    public func scrollViewDidScroll(_ scrollView: UIScrollView) {
        guard step > 0 else { return }
        let position = max(0, min(CGFloat(names.count), scrollView.contentOffset.x / step))
        for (index, button) in large.enumerated() where abs(CGFloat(index) - position) < 3 {
            let d = min(1, abs(CGFloat(index) - position))
            let t = d * d * (3 - 2 * d)
            let scale = 1 - t * 0.36
            button.transform = UIAccessibility.isReduceMotionEnabled ? .identity : CGAffineTransform(scaleX: scale, y: scale)
            button.alpha = 1 - t * 0.58
        }
        let nearest = Int(position.rounded())
        if selected != nearest {
            selected = nearest
            refresh()
        }
        if !strip.isDragging && !strip.isTracking {
            strip.setContentOffset(CGPoint(x: position * 64, y: 0), animated: false)
        }
    }

    private func refresh() {
        let active = UIApplication.shared.alternateIconName
        let installed = active == iconName(at: selected)
        nameLabel.text = label(at: selected)
        let status = descriptionForSelection()
        detail.text = "\(selected + 1) / \(large.count)  ·  \(status)"
        for (index, button) in small.enumerated() {
            button.layer.borderColor = (theme?.list.itemAccentColor ?? UIColor.systemBlue).cgColor
            button.layer.borderWidth = index == selected ? 2.5 : 0
            button.accessibilityTraits = index == selected ? [.button, .selected] : .button
            let current = iconName(at: index) == active
            button.accessibilityValue = current ? statusForInstalledIcon : nil
            large[index].accessibilityValue = button.accessibilityValue
        }
        apply.setTitle(installed ? statusForInstalledIcon : (russian ? "Применить" : "Apply"), for: .normal)
        apply.isEnabled = !applying && !installed
        apply.alpha = apply.isEnabled ? 1 : 0.48
    }

    private func descriptionForSelection() -> String {
        guard selected > 0 else { return russian ? "Основной значок NebulaGram" : "Original NebulaGram icon" }
        switch names[selected - 1] {
        case "NewYear": return russian ? "Праздничная шапка и снежинки" : "Holiday hat and snowflakes"
        case "Snowfall": return russian ? "Зимний значок со снегом" : "Winter snowfall"
        case "Graphite", "Ink": return russian ? "Тёмное оформление" : "Dark finish"
        case "Paper", "Pearl": return russian ? "Светлое оформление" : "Light finish"
        case "Rose", "Tangerine", "Sunset": return russian ? "Тёплые оттенки" : "Warm tones"
        case "Blue", "Ocean", "Mint": return russian ? "Холодные оттенки" : "Cool tones"
        default: return russian ? "Коллекция NebulaGram" : "NebulaGram collection"
        }
    }

    private var statusForInstalledIcon: String { russian ? "Установлена" : "In use" }

    @objc private func close() { dismiss(animated: true) }

    @objc private func choose(_ button: UIButton) {
        guard step > 0 else { return }
        let animated = !UIAccessibility.isReduceMotionEnabled
        carousel.setContentOffset(CGPoint(x: CGFloat(button.tag) * step, y: 0), animated: animated)
        if button.tag == selected {
            strip.setContentOffset(CGPoint(x: CGFloat(button.tag) * 64, y: 0), animated: animated)
        }
    }

    @objc private func commit() {
        guard !applying, !carousel.isDragging, !carousel.isDecelerating,
              abs(carousel.contentOffset.x - CGFloat(selected) * step) < 1 else { return }
        guard UIApplication.shared.supportsAlternateIcons else {
            showError(russian ? "Смена иконки недоступна." : "Changing the icon is unavailable.")
            return
        }
        let name = iconName(at: selected)
        guard name != UIApplication.shared.alternateIconName else { return }
        applying = true
        refresh()
        UIApplication.shared.setAlternateIconName(name) { [weak self] error in
            DispatchQueue.main.async {
                guard let self else { return }
                self.applying = false
                self.refresh()
                if let error { self.showError(error.localizedDescription) }
                else { self.didChange?() }
            }
        }
    }

    private func showError(_ message: String) {
        let alert = UIAlertController(title: russian ? "Не удалось сменить иконку" : "Could not change icon", message: message, preferredStyle: .alert)
        alert.addAction(UIAlertAction(title: "OK", style: .default))
        present(alert, animated: true)
    }
}
