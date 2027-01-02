import UIKit

// The tour owns its RU/EN copy. Telegram still supplies all delivery and recovery instructions.
struct NebulaAuthCopy {
    static let pageCount = 5
    let russian: Bool
    init(_ language: String) { russian = language.lowercased().hasPrefix("ru") }
    var start: String { russian ? "Войти в Telegram" : "Sign in to Telegram" }
    var phone: String { russian ? "Номер телефона" : "Phone number" }
    var password: String { russian ? "Облачный пароль" : "Cloud password" }
    var next: String { russian ? "Далее" : "Next" }

    func tourTitle(_ page: Int) -> String {
        switch page {
        case 1: return russian ? "Ваши чаты" : "Your chats"
        case 2: return russian ? "Приватность" : "Privacy"
        case 3: return russian ? "ИИ в чате" : "AI in chat"
        case 4: return "NebulaLink"
        default: return "NebulaGram"
        }
    }

    func tourSubtitle(_ page: Int) -> String {
        switch page {
        case 1:
            return russian ? "Выберите тему и перенесите папки вниз, чтобы до них было проще дотянуться."
                           : "Pick a theme and move folders to the bottom for easier access."
        case 2:
            return russian ? "Скройте имена, фото и текст сообщений в списке чатов."
                           : "Hide names, photos and message previews in your chat list."
        case 3:
            return russian ? "Выберите помощника в настройках, чтобы переводить и редактировать сообщения."
                           : "Choose an assistant in Settings to translate and edit messages."
        case 4:
            return russian ? "Подключите свой сервер или добавьте подписку. Через NebulaLink идёт только трафик Telegram."
                           : "Connect your server or add a subscription. NebulaLink only routes Telegram traffic."
        default:
            return russian ? "Неофициальный клиент Telegram\nс вашими чатами и темами"
                           : "An unofficial Telegram client\nwith your chats and themes"
        }
    }
}

enum NebulaAuthTypography {
    static func welcome(brand: Bool, width: CGFloat) -> UIFont {
        let font = UIFontMetrics(forTextStyle: .largeTitle).scaledFont(
            for: .systemFont(ofSize: brand ? 38 : 32, weight: .bold), maximumPointSize: 46)
        guard brand else { return font }
        let length = ("NebulaGram" as NSString).size(withAttributes: [.font: font]).width
        return font.withSize(min(font.pointSize, max(1, floor(font.pointSize * (width - 4) / length))))
    }

    static func title(compact: Bool = false) -> UIFont {
        UIFontMetrics(forTextStyle: .title1).scaledFont(for: .systemFont(ofSize: compact ? 25 : 28, weight: .bold),
                                                        maximumPointSize: compact ? 30 : 36)
    }
}

/// Decorative only. No sample codes, timers or access to the actual fields.
final class NebulaAuthArtView: UIView {
    enum Kind { case phone, code, password }
    private let kind: Kind
    private let accent: UIColor

    init(kind: Kind, accent: UIColor) {
        self.kind = kind
        self.accent = accent
        super.init(frame: .zero)
        isOpaque = false
        backgroundColor = .clear
        isUserInteractionEnabled = false
        accessibilityElementsHidden = true
        contentMode = .redraw
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }

    override func draw(_ rect: CGRect) {
        guard let context = UIGraphicsGetCurrentContext() else { return }
        let side = min(bounds.width, bounds.height)
        guard side > 0 else { return }
        let tile = CGRect(x: bounds.midX - side / 2, y: bounds.midY - side / 2, width: side, height: side)
        let face = UIBezierPath(roundedRect: tile, cornerRadius: 0.29 * side)
        context.saveGState()
        face.addClip()
        let colors = [accent.withAlphaComponent(0.20).cgColor, accent.withAlphaComponent(0.075).cgColor]
        if let gradient = CGGradient(colorsSpace: CGColorSpaceCreateDeviceRGB(), colors: colors as CFArray, locations: nil) {
            context.drawLinearGradient(gradient, start: tile.origin, end: CGPoint(x: tile.maxX, y: tile.maxY), options: [])
        }
        context.restoreGState()
        let name: String
        switch kind {
        case .phone: name = "iphone"
        case .code: name = "text.bubble.fill"
        case .password: name = "lock.fill"
        }
        let config = UIImage.SymbolConfiguration(pointSize: side * 0.5, weight: .medium)
        guard let symbol = UIImage(systemName: name, withConfiguration: config) else { return }
        let ratio = side * 0.57 / max(symbol.size.width, symbol.size.height)
        let w = symbol.size.width * ratio, h = symbol.size.height * ratio
        let box = CGRect(x: bounds.midX - w / 2, y: bounds.midY - h / 2, width: w, height: h)
        symbol.withTintColor(accent, renderingMode: .alwaysOriginal).draw(in: box)
    }

    static func drawMark(color: UIColor, trail: UIColor) {
        let dart = UIBezierPath()
        dart.move(to: CGPoint(x: 148, y: 52))
        for point in [CGPoint(x: 96, y: 138), CGPoint(x: 88, y: 104), CGPoint(x: 54, y: 96)] { dart.addLine(to: point) }
        dart.close()
        dart.lineWidth = 13
        dart.lineJoinStyle = .round
        color.setFill(); color.setStroke(); dart.fill(); dart.stroke()
        for (i, curve) in [[44.0,148,58,142,70,139,82,139], [40.0,124,49,120,57,118,65,118]].enumerated() {
            let path = UIBezierPath()
            path.move(to: CGPoint(x: curve[0], y: curve[1]))
            path.addCurve(to: CGPoint(x: curve[6], y: curve[7]), controlPoint1: CGPoint(x: curve[2], y: curve[3]), controlPoint2: CGPoint(x: curve[4], y: curve[5]))
            path.lineWidth = i == 0 ? 9 : 7
            path.lineCapStyle = .round
            trail.withAlphaComponent(i == 0 ? 0.85 : 0.55).setStroke(); path.stroke()
        }
    }
}

final class NebulaAuthBackdropView: UIView {
    private let card = UIView()
    private let accent: UIColor
    init(accent: UIColor, surface: UIColor) {
        self.accent = accent
        super.init(frame: .zero)
        isUserInteractionEnabled = false
        accessibilityElementsHidden = true
        backgroundColor = surface
        card.layer.cornerCurve = .continuous
        addSubview(card)
        NotificationCenter.default.addObserver(self, selector: #selector(updateAccessibility),
                                               name: UIAccessibility.reduceTransparencyStatusDidChangeNotification, object: nil)
        updateAccessibility()
    }
    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }
    deinit { NotificationCenter.default.removeObserver(self) }

    @objc private func updateAccessibility() {
        // Use the app's palette even when the system has the opposite appearance.
        card.backgroundColor = accent.withAlphaComponent(UIAccessibility.isReduceTransparencyEnabled ? 0.19 : 0.105)
    }

    func setFieldFrame(_ frame: CGRect) {
        card.isHidden = frame.isEmpty
        card.layer.cornerRadius = min(21, frame.height * 0.5)
        card.frame = frame
    }
}
