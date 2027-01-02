import UIKit
import Display
import ItemListUI
import SwiftSignalKit
import AccountContext
import TelegramPresentationData

final class NebulaSettingsIntroItem: ListViewItem, ItemListItem {
    let sectionId: ItemListSectionId
    let isAlwaysPlain = true
    private let makeHero: () -> UIView
    private init(section: ItemListSectionId, make: @escaping () -> UIView) {
        self.sectionId = section
        self.makeHero = make
    }
    convenience init(context: AccountContext, theme: PresentationTheme, symbol: String, title: String, summary: String) {
        self.init(section: -2) {
            NebulaSettingsHero(symbol: symbol, title: title, summary: summary, context: context, theme: theme)
        }
    }
    func nodeConfiguredForParams(async: @escaping (@escaping () -> Void) -> Void, params: ListViewItemLayoutParams, synchronousLoads: Bool, neighbors: ListViewItemNeighbors, completion: @escaping (ListViewItemNode, @escaping () -> (Signal<Void, NoError>?, (ListViewItemApply) -> Void)) -> Void) {
        Queue.mainQueue().async {
            let node = NebulaSettingsIntroNode(hero: self.makeHero())
            let layout = node.measure(width: params.width)
            node.contentSize = layout.contentSize; node.insets = layout.insets
            completion(node, { (nil, { _ in node.apply(layout) }) })
        }
    }
    func updateNode(async: @escaping (@escaping () -> Void) -> Void, node: @escaping () -> ListViewItemNode, params: ListViewItemLayoutParams, neighbors: ListViewItemNeighbors, animation: ListViewItemUpdateAnimation, completion: @escaping (ListViewItemNodeLayout, @escaping (ListViewItemApply) -> Void) -> Void) {
        Queue.mainQueue().async {
            guard let node = node() as? NebulaSettingsIntroNode else { return }
            node.replaceHero(self.makeHero())
            let layout = node.measure(width: params.width)
            completion(layout, { _ in node.apply(layout) })
        }
    }
}

private final class NebulaSettingsIntroNode: ListViewItemNode {
    private var hero: UIView
    init(hero: UIView) {
        self.hero = hero; super.init(layerBacked: false)
        view.addSubview(hero)
    }
    override var canBeSelected: Bool { false }
    override var visibility: ListViewItemNodeVisibility {
        didSet { (hero as? NebulaSettingsHero)?.setPageVisible(visibility != .none) }
    }
    func replaceHero(_ next: UIView) {
        hero.removeFromSuperview(); hero = next; view.addSubview(next)
        (hero as? NebulaSettingsHero)?.setPageVisible(visibility != .none)
    }
    func measure(width: CGFloat) -> ListViewItemNodeLayout {
        let size = hero.systemLayoutSizeFitting(CGSize(width: width, height: 0), withHorizontalFittingPriority: .required, verticalFittingPriority: .fittingSizeLevel)
        return ListViewItemNodeLayout(contentSize: CGSize(width: width, height: ceil(size.height)), insets: .zero)
    }
    func apply(_ layout: ListViewItemNodeLayout) { hero.frame = CGRect(origin: .zero, size: layout.contentSize) }
}

private final class NebulaPreviewButton: UIControl {
    private let tap: () -> Void
    init(title: String, theme: PresentationTheme, art: UIView, tap: @escaping () -> Void) {
        self.tap = tap
        super.init(frame: .zero)
        isAccessibilityElement = true
        accessibilityLabel = title
        accessibilityTraits = .button
        backgroundColor = theme.list.itemBlocksBackgroundColor
        layer.cornerRadius = 17
        layer.cornerCurve = .continuous
        let label = UILabel()
        label.font = UIFontMetrics(forTextStyle: .footnote).scaledFont(for: .systemFont(ofSize: 13, weight: .medium))
        label.adjustsFontForContentSizeCategory = true
        label.textColor = theme.list.itemPrimaryTextColor
        label.numberOfLines = 0
        label.textAlignment = .center
        label.text = title
        let column = UIStackView(arrangedSubviews: [art, label])
        column.axis = .vertical
        column.spacing = 6
        column.isUserInteractionEnabled = false
        column.translatesAutoresizingMaskIntoConstraints = false
        addSubview(column)
        NSLayoutConstraint.activate([
            art.heightAnchor.constraint(equalToConstant: 40),
            column.leadingAnchor.constraint(equalTo: leadingAnchor, constant: 5),
            column.trailingAnchor.constraint(equalTo: trailingAnchor, constant: -5),
            column.topAnchor.constraint(equalTo: topAnchor, constant: 10),
            column.bottomAnchor.constraint(lessThanOrEqualTo: bottomAnchor, constant: -10)
        ])
        addTarget(self, action: #selector(activate), for: .touchUpInside)
    }
    required init?(coder: NSCoder) { fatalError() }
    override var isHighlighted: Bool { didSet { alpha = isHighlighted ? 0.6 : 1 } }
    @objc private func activate() { tap() }
}

private final class NebulaDockSample: UIView {
    let tabs: Bool
    let theme: PresentationTheme
    let compact: Bool
    let captions: Bool

    init(theme: PresentationTheme, tabs: Bool, compact: Bool, captions: Bool) {
        self.theme = theme
        self.tabs = tabs
        self.compact = compact
        self.captions = captions
        super.init(frame: .zero)
        isOpaque = false
        contentMode = .redraw
    }
    required init?(coder: NSCoder) { fatalError() }

    override func draw(_ rect: CGRect) {
        guard let c = UIGraphicsGetCurrentContext() else { return }
        let scale = min(bounds.width / 102, bounds.height / 40)
        c.translateBy(x: bounds.midX, y: bounds.midY)
        c.scaleBy(x: scale, y: scale)
        let accent = theme.list.itemAccentColor
        let muted = theme.list.itemSecondaryTextColor
        func pill(_ x: CGFloat, _ y: CGFloat, _ w: CGFloat, _ h: CGFloat, _ color: UIColor) {
            color.setFill()
            UIBezierPath(roundedRect: CGRect(x: x, y: y, width: w, height: h), cornerRadius: h / 2).fill()
        }
        let fill = muted.withAlphaComponent(0.16)
        if tabs {
            let w: CGFloat = compact ? 34 : 45
            let h: CGFloat = captions ? 15 : 12
            pill(-w, -h, w * 2, h * 2, fill)
            pill(-w / 3, 2 - h, w * 2 / 3, 2 * h - 4, accent.withAlphaComponent(0.22))
            for i in -1...1 {
                let x = CGFloat(i) * w * 0.64
                let color = i == 0 ? accent : muted
                pill(x - 4, captions ? -7 : -4, 8, 8, color)
                if captions { pill(x - 6, 4, 12, 2, color) }
            }
        } else {
            pill(-46, -11, 22, 22, fill)
            pill(-40, -1, 10, 2, muted)
            pill(-36, -5, 2, 10, muted)
            pill(-20, -11, 66, 22, fill)
            pill(-12, -1, 28, 2, muted)
            pill(26, -9, 18, 18, accent)
            UIImage(systemName: "arrow.up")?.withTintColor(theme.list.itemCheckColors.foregroundColor, renderingMode: .alwaysOriginal)
                .draw(in: CGRect(x: 30, y: -6, width: 10, height: 12))
        }
    }
}

private final class NebulaMotionSample: UIView {
    private let screen = UIView()
    private let list = UIView()
    private let chat = UIView()
    private let style: Int
    init(theme: PresentationTheme, style: Int) {
        self.style = style
        super.init(frame: .zero)
        addSubview(screen)
        screen.clipsToBounds = true
        screen.layer.cornerRadius = 10
        for (page, glyph) in [(list, "list.bullet"), (chat, "bubble.left.fill")] {
            page.backgroundColor = theme.list.blocksBackgroundColor
            let image = UIImageView(image: UIImage(systemName: glyph))
            image.tintColor = theme.list.itemAccentColor
            image.contentMode = .center
            image.translatesAutoresizingMaskIntoConstraints = false
            page.addSubview(image)
            NSLayoutConstraint.activate([
                image.centerXAnchor.constraint(equalTo: page.centerXAnchor),
                image.centerYAnchor.constraint(equalTo: page.centerYAnchor)
            ])
            screen.addSubview(page)
        }
    }
    required init?(coder: NSCoder) { fatalError() }
    override func layoutSubviews() {
        super.layoutSubviews()
        let width = min(bounds.width, 140)
        screen.frame = CGRect(x: (bounds.width - width) * 0.5, y: 0, width: width, height: bounds.height)
        list.bounds = screen.bounds
        chat.bounds = screen.bounds
        list.center = CGPoint(x: screen.bounds.midX, y: screen.bounds.midY)
        chat.center = list.center
        if chat.layer.animationKeys()?.isEmpty != false { reset() }
    }
    private func reset() {
        list.transform = .identity
        chat.transform = CGAffineTransform(translationX: screen.bounds.width, y: 0)
    }
    func play() {
        guard !UIAccessibility.isReduceMotionEnabled else { return }
        list.layer.removeAllAnimations()
        chat.layer.removeAllAnimations()
        reset()
        let push = {
            self.list.transform = CGAffineTransform(translationX: -self.screen.bounds.width * 0.3, y: 0)
            self.chat.transform = .identity
        }
        if style == 1 {
            UIView.animate(withDuration: 0.32, delay: 0, options: [.curveEaseInOut], animations: push)
        } else {
            UIView.animate(withDuration: style == 2 ? 0.42 : 0.5, delay: 0, usingSpringWithDamping: style == 2 ? 0.86 : 1,
                initialSpringVelocity: 0, options: [], animations: push)
        }
    }
}

extension NebulaSettingsIntroItem {
    static func shortcuts(theme: PresentationTheme, ru: Bool, compact: Bool, captions: Bool,
                          icon: String?, open: @escaping (Int) -> Void) -> NebulaSettingsIntroItem {
        NebulaSettingsIntroItem(section: -1) {
            let row = UIStackView()
            row.isLayoutMarginsRelativeArrangement = true
            row.layoutMargins = UIEdgeInsets(top: 10, left: 16, bottom: 4, right: 16)
            row.spacing = 8
            row.distribution = .fillEqually
            let artwork = UIView()
            let image = UIImageView(image: NebulaIconController.artwork(named: icon))
            image.translatesAutoresizingMaskIntoConstraints = false
            image.clipsToBounds = true
            image.layer.cornerRadius = 9
            image.layer.cornerCurve = .continuous
            artwork.addSubview(image)
            NSLayoutConstraint.activate([
                image.centerXAnchor.constraint(equalTo: artwork.centerXAnchor),
                image.centerYAnchor.constraint(equalTo: artwork.centerYAnchor),
                image.widthAnchor.constraint(equalToConstant: 38), image.heightAnchor.constraint(equalToConstant: 38)
            ])
            row.addArrangedSubview(NebulaPreviewButton(title: ru ? "Иконка" : "App icon", theme: theme, art: artwork) { open(0) })
            row.addArrangedSubview(NebulaPreviewButton(title: ru ? "Ввод" : "Input", theme: theme,
                art: NebulaDockSample(theme: theme, tabs: false, compact: compact, captions: captions)) { open(3) })
            row.addArrangedSubview(NebulaPreviewButton(title: ru ? "Вкладки" : "Tabs", theme: theme,
                art: NebulaDockSample(theme: theme, tabs: true, compact: compact, captions: captions)) { open(7) })
            return row
        }
    }

    static func transition(theme: PresentationTheme, ru: Bool, style: Int) -> NebulaSettingsIntroItem {
        NebulaSettingsIntroItem(section: 1) {
            let sample = NebulaMotionSample(theme: theme, style: style)
            let button = NebulaPreviewButton(title: ru ? "Повторить переход" : "Replay transition", theme: theme, art: sample) {
                sample.play()
            }
            let wrapper = UIStackView(arrangedSubviews: [button])
            wrapper.isLayoutMarginsRelativeArrangement = true
            wrapper.layoutMargins = UIEdgeInsets(top: 6, left: 16, bottom: 6, right: 16)
            return wrapper
        }
    }
}
