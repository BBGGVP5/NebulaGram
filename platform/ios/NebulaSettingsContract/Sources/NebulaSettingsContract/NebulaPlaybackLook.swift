import Foundation

/// Device-local presentation. Raw keys are stable across app upgrades.
public enum NebulaPlaybackLook: String, CaseIterable {
    case mini, backdrop, art, corners, progress, cover, background, alignment, queue, play
    case miniLeft, miniRight, fullLeft, fullRight, doubleTap, dock

    private var key: String { "nebula.playback." + rawValue }
    public var value: Int {
        let fallback: Int
        switch self {
        case .corners: fallback = 3
        case .progress, .play, .doubleTap: fallback = 2
        case .miniRight, .fullRight, .alignment, .backdrop: fallback = 1
        case .dock: fallback = NebulaSettingsStore.shared.compactBottomBar ? 3 : 0
        case .background: fallback = UserDefaults.standard.bool(forKey: "nebulaPlayerPlain") ? 2 : 0
        default: fallback = 0
        }
        guard let stored = UserDefaults.standard.object(forKey: key) as? Int else { return fallback }
        let count: Int
        switch self {
        case .queue: count = 2
        case .backdrop, .art, .cover, .alignment, .play: count = 3
        default: count = 4
        }
        if self == .dock && (stored == 3) != NebulaSettingsStore.shared.compactBottomBar { return fallback }
        return (0 ..< count).contains(stored) ? stored : fallback
    }

    public func select(_ index: Int) {
        guard labels(false).indices.contains(index) else { return }
        UserDefaults.standard.set(index, forKey: key)
        if self == .background { UserDefaults.standard.set(index == 2, forKey: "nebulaPlayerPlain") }
        if self == .dock { try? NebulaSettingsStore.shared.set(.boolean(index == 3), for: "compact_bottom_bar") }
        NebulaSettingsStore.shared.refreshPresentation()
    }

    public func labels(_ ru: Bool) -> [String] {
        let names: String
        switch self {
        case .mini: names = ru ? "Капсула|Стандартный|Минимализм|Колода" : "Capsule|Standard|Minimal|Deck"
        case .backdrop: names = ru ? "Обычный|Цвет обложки|Обложка" : "Default|Cover color|Artwork"
        case .art: names = ru ? "Скруглённая|Круг|Скрыть" : "Rounded|Circle|Hide"
        case .corners: names = ru ? "Нет|Мягкие|Скруглённые|Круглые" : "Square|Soft|Rounded|Round"
        case .progress: names = ru ? "Нет|Линия|Заливка|Кольцо" : "Off|Line|Fill|Ring"
        case .cover: names = ru ? "Стандартный|Пластинка|Большой" : "Standard|Vinyl|Large"
        case .background: names = ru ? "Оттенок|Обложка|Нет|Градиент" : "Tint|Artwork|None|Gradient"
        case .alignment: names = ru ? "Слева|По центру|Справа" : "Left|Center|Right"
        case .queue: names = ru ? "Обычная|Расширенная" : "Regular|Expanded"
        case .play: names = ru ? "Круг|Квадрат|Чистый" : "Circle|Square|Plain"
        case .dock: names = ru ? "Стандартный|Закруглённый|Плавающий|Компактный" : "Standard|Rounded|Floating|Compact"
        default: names = ru ? "Следующий|Предыдущий|Пауза / пуск|Выкл." : "Next|Previous|Pause / play|Off"
        }
        return names.components(separatedBy: "|")
    }

    public static func artworkHeight(width: CGFloat, height: CGFloat) -> CGFloat {
        guard height >= 540, width >= 300 else { return 0 }
        let space = max(0, height - (queue.value == 1 ? 550 : 425))
        return min(space, max(0, width - (cover.value == 2 ? 24 : 80)), 420)
    }
}

#if canImport(UIKit)
import UIKit

/// Reuses the image already prepared for the lock screen. No artwork lookup or disk cache.
public enum NebulaPlayingArt {
    public static let changed = Notification.Name("NebulaPlayingArt.changed")
    public private(set) static var image: UIImage?
    public private(set) static var tint: UIColor?
    public static func update(_ image: UIImage?) {
        guard self.image !== image else { return }
        self.image = image
        self.tint = nil
        if let source = image?.cgImage {
            var bytes = [UInt8](repeating: 0, count: 4)
            bytes.withUnsafeMutableBytes { pixels in
                guard let c = CGContext(data: pixels.baseAddress, width: 1, height: 1, bitsPerComponent: 8, bytesPerRow: 4, space: CGColorSpaceCreateDeviceRGB(), bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue) else { return }
                c.interpolationQuality = .medium
                c.draw(source, in: CGRect(x: 0, y: 0, width: 1, height: 1))
            }
            self.tint = UIColor(red: CGFloat(bytes[0]) / 255, green: CGFloat(bytes[1]) / 255, blue: CGFloat(bytes[2]) / 255, alpha: 1)
        }
        NotificationCenter.default.post(name: changed, object: nil)
    }
}

/// Same drawing and hit targets in the chat and the settings preview.
public final class NebulaTrackPanel: UIControl {
    private let surface = UIView()
    private let backing = UIImageView()
    private let fill = UIView()
    private let cover = UIImageView()
    private let ring = CAShapeLayer()
    private let title = UILabel()
    private let artist = UILabel()
    private let deck = [UIView(), UIView()]
    private let keys = [UIButton(type: .system), UIButton(type: .system), UIButton(type: .system), UIButton(type: .system)]
    private var observation: SettingsObservation?
    private var overrideOption: NebulaPlaybackLook?
    private var overrideIndex = 0
    private var fraction: CGFloat = 0
    private var progressTime: CFTimeInterval = 0
    private var remaining: TimeInterval = 0
    private var dark = false
    private var accent = UIColor.systemBlue
    public var performAction: ((Int) -> Void)?
    public var paused = true { didSet { if oldValue != paused { refresh() } } }

    public override init(frame: CGRect) {
        super.init(frame: frame)
        for v in deck { addSubview(v); v.isUserInteractionEnabled = false }
        addSubview(surface)
        surface.clipsToBounds = true
        surface.isUserInteractionEnabled = false
        for v in [backing, fill, cover, title, artist] as [UIView] { surface.addSubview(v) }
        surface.layer.addSublayer(ring)
        ring.fillColor = UIColor.clear.cgColor
        ring.lineWidth = 2
        backing.contentMode = .scaleAspectFill
        cover.contentMode = .scaleAspectFill
        cover.clipsToBounds = true
        for (i, key) in keys.enumerated() {
            key.tag = i
            addSubview(key)
            key.addTarget(self, action: #selector(press(_:)), for: .touchUpInside)
        }
        addTarget(self, action: #selector(openPlayer), for: .touchUpInside)
        for direction in [UISwipeGestureRecognizer.Direction.left, .right] {
            let g = UISwipeGestureRecognizer(target: self, action: #selector(swipe(_:)))
            g.direction = direction
            addGestureRecognizer(g)
        }
        NotificationCenter.default.addObserver(self, selector: #selector(refresh), name: NebulaPlayingArt.changed, object: nil)
        observation = NebulaSettingsStore.shared.observe { [weak self] in self?.refresh() }
    }

    required init?(coder: NSCoder) { fatalError() }

    @objc private func press(_ sender: UIButton) { performAction?([1, 2, 0, 4][sender.tag]) }
    @objc private func openPlayer() { performAction?(5) }
    @objc private func swipe(_ g: UISwipeGestureRecognizer) {
        performAction?(g.direction == .left ? NebulaPlaybackLook.miniLeft.value : NebulaPlaybackLook.miniRight.value)
    }

    public func configure(title: String, artist: String, dark: Bool, accent: UIColor, russian: Bool, option: NebulaPlaybackLook? = nil, index: Int = 0) {
        self.title.text = title
        self.artist.text = artist
        self.dark = dark
        self.accent = accent
        self.overrideOption = option
        self.overrideIndex = index
        self.title.isAccessibilityElement = true
        self.title.accessibilityTraits = .button
        self.title.accessibilityLabel = title + ", " + artist
        self.artist.isAccessibilityElement = false
        let labels = russian ? ["Предыдущий", "Пауза / пуск", "Следующий", "Закрыть"] : ["Previous", "Play / pause", "Next", "Close"]
        for (i, key) in keys.enumerated() { key.accessibilityLabel = labels[i] }
        refresh()
    }

    private func pick(_ option: NebulaPlaybackLook) -> Int { overrideOption == option ? overrideIndex : option.value }

    @objc private func refresh() {
        let mode = pick(.backdrop)
        let art = NebulaPlayingArt.image
        let ink = dark ? UIColor.white : UIColor.black
        let base = dark ? UIColor(white: 0.15, alpha: 1) : UIColor(white: 0.93, alpha: 1)
        surface.backgroundColor = base
        let tint = NebulaPlayingArt.tint ?? accent
        backing.image = mode == 2 ? art : nil
        backing.backgroundColor = mode == 0 ? base : tint
        backing.alpha = mode == 2 ? 0.21 : 0.34
        cover.image = art ?? UIImage(systemName: "music.note")
        cover.backgroundColor = ink.withAlphaComponent(0.10)
        cover.tintColor = ink
        title.textColor = ink
        artist.textColor = ink.withAlphaComponent(0.72)
        ring.strokeColor = accent.cgColor
        for (i, key) in keys.enumerated() {
            let symbol = ["backward.fill", paused ? "play.fill" : "pause.fill", "forward.fill", "xmark"][i]
            key.setImage(UIImage(systemName: symbol, withConfiguration: UIImage.SymbolConfiguration(pointSize: 13, weight: .semibold)), for: .normal)
            key.tintColor = ink
        }
        setNeedsLayout()
    }

    public func setProgress(_ progress: CGFloat, remaining: TimeInterval) {
        fraction = min(1, max(0, progress))
        progressTime = CACurrentMediaTime()
        self.remaining = remaining
        setNeedsLayout()
    }

    public override func layoutSubviews() {
        super.layoutSubviews()
        guard bounds.width > 0 else { return }
        let style = pick(.mini)
        let inset = style == 2 ? min(32, bounds.width * 0.08) : 0
        let box = bounds.insetBy(dx: inset, dy: style == 2 ? 3 : 1)
        let radius: CGFloat = [0, 6, 12, box.height / 2][pick(.corners)]
        surface.frame = box
        surface.layer.cornerRadius = radius
        backing.frame = surface.bounds
        for (i, layer) in deck.enumerated() {
            layer.isHidden = style != 3
            layer.frame = box.insetBy(dx: CGFloat(2 - i) * 9, dy: 0).offsetBy(dx: 0, dy: CGFloat(2 - i) * 1.7)
            layer.backgroundColor = accent.withAlphaComponent(0.28)
            layer.layer.cornerRadius = radius
        }
        var x = box.maxX
        for (i, key) in keys.enumerated().reversed() {
            key.isHidden = (i == 0 && style != 1) || (i == 2 && style != 1 && style != 3) || (i == 3 && box.width < 230)
            if !key.isHidden {
                x -= box.width > 300 ? 40 : 32
                key.frame = CGRect(x: x, y: 0, width: box.width > 300 ? 40 : 32, height: bounds.height)
            }
        }
        let size = box.height - 10
        cover.frame = CGRect(x: 6, y: 5, width: size, height: size)
        cover.layer.cornerRadius = pick(.art) == 1 ? size / 2 : 7
        cover.isHidden = pick(.art) == 2
        let left = cover.isHidden ? 14 : cover.frame.maxX + 8
        title.font = .systemFont(ofSize: 13, weight: .semibold)
        artist.font = .systemFont(ofSize: 11)
        title.frame = CGRect(x: left, y: box.height / 2 - 15, width: max(0, x - box.minX - left - 3), height: 16)
        artist.frame = title.frame.offsetBy(dx: 0, dy: 15)
        let mode = pick(.progress)
        let line = mode == 1 || (mode == 3 && cover.isHidden)
        fill.isHidden = !line && mode != 2
        fill.backgroundColor = line ? accent : accent.withAlphaComponent(0.23)
        ring.isHidden = mode != 3 || cover.isHidden
        let elapsed = CACurrentMediaTime() - progressTime
        let start = remaining > 0 ? min(1, fraction + (1 - fraction) * CGFloat(elapsed / remaining)) : fraction
        let duration = max(0, remaining - elapsed)
        fill.layer.removeAnimation(forKey: "progress")
        ring.removeAnimation(forKey: "progress")
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        ring.path = UIBezierPath(ovalIn: cover.frame.insetBy(dx: -2, dy: -2)).cgPath
        ring.strokeEnd = duration > 0 ? 1 : start
        fill.layer.anchorPoint = CGPoint(x: 0, y: 0.5)
        fill.frame = CGRect(x: 0, y: line ? box.height - 2 : 0, width: box.width * (duration > 0 ? 1 : start), height: line ? 2 : box.height)
        if duration > 0 && (!ring.isHidden || !fill.isHidden) {
            let layer = ring.isHidden ? fill.layer : ring
            let animation = CABasicAnimation(keyPath: ring.isHidden ? "bounds.size.width" : "strokeEnd")
            let scale: CGFloat = ring.isHidden ? box.width : 1
            animation.fromValue = start * scale
            animation.toValue = scale
            animation.duration = duration
            layer.add(animation, forKey: "progress")
        }
        CATransaction.commit()
    }
}
#endif
