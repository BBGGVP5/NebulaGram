import UIKit

// Presentation only: these views never read a phone number, code or password.
struct NebulaAuthCopy {
    let russian: Bool
    init(_ language: String) { russian = language.lowercased().hasPrefix("ru") }
    var welcome: String { russian ? "Ближе друг к другу\nс NebulaGram" : "A little closer\nwith NebulaGram" }
    var subtitle: String { russian ? "Ваши разговоры, привычные возможности Telegram и подключение, которое всегда рядом." : "Your conversations, familiar Telegram features and a connection that stays with you." }
    var start: String { russian ? "Начать общение" : "Start messaging" }
    var phone: String { russian ? "Ваш номер телефона" : "Your phone number" }
    var password: String { russian ? "Ваш пароль" : "Your password" }
    var linkTitle: String { russian ? "NebulaLink внутри" : "NebulaLink inside" }
    var linkSubtitle: String { russian ? "Подключите свою подписку прямо здесь, а затем войдите в аккаунт." : "Connect your subscription here, then sign in to your account." }
    var next: String { russian ? "Далее" : "Next" }
    var skip: String { russian ? "Пропустить обзор" : "Skip tour" }
    func tourTitle(_ page: Int) -> String {
        let ru = ["Это NebulaGram", "Твой интерфейс", "Больше контроля", "AI по желанию", "Своё подключение"]
        let en = ["This is NebulaGram", "Your interface", "More control", "Optional AI", "Your connection"]
        return (russian ? ru : en)[min(max(page, 0), 4)]
    }
    func tourSubtitle(_ page: Int) -> String {
        let ru = ["Неофициальный клиент Telegram для Android и iOS. Настройте вид чатов, выберите ИИ и способ подключения.",
                  "Настройте вид чатов и панелей. Разместите папки над списком чатов или под ним.",
                  "Скройте имена, фото и тексты в списке чатов. Внутри переписки всё останется видно.",
                  "Выберите провайдера ИИ в настройках NebulaGram и обращайтесь к помощнику, когда он нужен.",
                  "В NebulaLink можно добавить свой сервер или подписку. Через него идёт только трафик мессенджера."]
        let en = ["An unofficial Telegram client for Android and iOS. Customize your chats, choose an AI provider and set up your connection.",
                  "Style your chats and panels. Place folders above or below the chat list.",
                  "Hide names, photos and previews in your chat list. Opening a conversation still shows its contents.",
                  "Choose an AI provider in NebulaGram Settings. Ask the assistant for help only when you need it.",
                  "Add a server or subscription to NebulaLink. Only messenger traffic uses this connection."]
        return (russian ? ru : en)[min(max(page, 0), 4)]
    }
}

enum NebulaAuthTypography {
    static func title() -> UIFont {
        UIFontMetrics(forTextStyle: .largeTitle).scaledFont(for: .systemFont(ofSize: 30, weight: .bold), maximumPointSize: 44)
    }
}

final class NebulaAuthArtView: UIView {
    enum Kind { case welcome, phone, code, password, link }
    let kind: Kind
    private let accent: UIColor
    private var timer: Timer?
    private var phase = 0
    private var active = true
    private var digits: [UILabel] = []
    private var typing: [CALayer] = []
    init(kind: Kind, accent: UIColor) {
        self.kind = kind
        self.accent = accent
        super.init(frame: .zero)
        isOpaque = false
        isUserInteractionEnabled = false
        isAccessibilityElement = false
        contentMode = .redraw
        if kind == .phone {
            accessibilityElementsHidden = true
            for color in [Self.trail, Self.blueLight, Self.paper] {
                let dot = CALayer()
                dot.backgroundColor = color.cgColor
                layer.addSublayer(dot)
                typing.append(dot)
            }
        } else if kind == .code {
            for _ in 0..<5 {
                let label = UILabel()
                label.textAlignment = .center
                label.textColor = accent
                label.layer.borderWidth = 0
                label.backgroundColor = accent.withAlphaComponent(0.12)
                label.clipsToBounds = true
                addSubview(label); digits.append(label)
            }
            updateDigits(animated: false)
        }
        let center = NotificationCenter.default
        center.addObserver(self, selector: #selector(accessibilityChanged), name: UIAccessibility.reduceMotionStatusDidChangeNotification, object: nil)
        center.addObserver(self, selector: #selector(accessibilityChanged), name: Notification.Name.NSProcessInfoPowerStateDidChange, object: nil)
        center.addObserver(self, selector: #selector(background), name: UIApplication.willResignActiveNotification, object: nil)
        center.addObserver(self, selector: #selector(foreground), name: UIApplication.didBecomeActiveNotification, object: nil)
    }
    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }
    deinit { timer?.invalidate(); NotificationCenter.default.removeObserver(self) }
    override func didMoveToWindow() { super.didMoveToWindow(); updateTimer() }
    override var isHidden: Bool { didSet { updateTimer() } }
    @objc private func accessibilityChanged() { updateTimer() }
    @objc private func background() { active = false; updateTimer() }
    @objc private func foreground() { active = true; updateTimer() }
    private func updateTimer() {
        timer?.invalidate(); timer = nil
        if kind == .phone {
            let play = window != nil && !isHidden && active && !UIAccessibility.isReduceMotionEnabled
                && !ProcessInfo.processInfo.isLowPowerModeEnabled
            for (index, dot) in typing.enumerated() {
                if !play { dot.removeAnimation(forKey: "orbit.typing"); continue }
                if dot.animation(forKey: "orbit.typing") != nil { continue }
                let drift = CAKeyframeAnimation(keyPath: "transform.translation.y")
                drift.values = [0, -2.6, 0, 0]
                drift.keyTimes = [0, 0.18, 0.36, 1]
                drift.duration = 2.7
                drift.beginTime = dot.convertTime(CACurrentMediaTime(), from: nil) + 0.17 * Double(index)
                drift.repeatCount = .infinity
                dot.add(drift, forKey: "orbit.typing")
            }
            return
        }
        guard !digits.isEmpty, window != nil, !isHidden, active, !UIAccessibility.isReduceMotionEnabled else {
            digits.forEach { $0.layer.removeAllAnimations() }
            return
        }
        let timer = Timer(timeInterval: 1.4, repeats: true) { [weak self] _ in
            guard let self = self else { return }
            self.phase = (self.phase + 1) % 3
            self.updateDigits(animated: true)
        }
        self.timer = timer
        RunLoop.main.add(timer, forMode: .common)
    }
    private func updateDigits(animated: Bool) {
        // Decorative examples only; never mirror a real login code.
        let examples = ["•••••", "•1•••", "••7••"]
        for (index, character) in examples[phase].enumerated() {
            let label = digits[index]
            label.text = String(character)
            label.backgroundColor = accent.withAlphaComponent(index == 0 ? 0.16 : 0.07)
            if animated {
                let spring = CASpringAnimation(keyPath: "transform.translation.y")
                spring.fromValue = -8; spring.toValue = 0; spring.damping = 18; spring.stiffness = 170
                spring.duration = 0.5; spring.beginTime = CACurrentMediaTime() + Double(index) * 0.04
                label.layer.add(spring, forKey: "nebula.digit")
            }
        }
    }
    override func layoutSubviews() {
        super.layoutSubviews()
        if kind == .phone {
            let scale = min(bounds.width / 212, bounds.height / 162)
            CATransaction.begin()
            CATransaction.setDisableActions(true)
            for (index, dot) in typing.enumerated() {
                dot.bounds = CGRect(x: 0, y: 0, width: 7 * scale, height: 7 * scale)
                dot.position = CGPoint(x: bounds.midX + (13 + CGFloat(index) * 15) * scale, y: bounds.midY - 24 * scale)
                dot.cornerRadius = 3.5 * scale
            }
            CATransaction.commit()
            return
        }
        guard !digits.isEmpty else { return }
        let width = min(250, bounds.width)
        let gap: CGFloat = 4
        let cell = max(1, (width - gap * 4) / 5)
        let height = min(74, bounds.height)
        for (index, label) in digits.enumerated() {
            label.frame = CGRect(x: (bounds.width - width) / 2 + CGFloat(index) * (cell + gap), y: (bounds.height - height) / 2, width: cell, height: height)
            label.layer.cornerRadius = min(16, cell / 3)
            label.font = .monospacedDigitSystemFont(ofSize: min(34, cell * 0.80), weight: .medium)
        }
    }

    private static let trail = UIColor(red: 187/255, green: 214/255, blue: 1, alpha: 1)
    private static let blueLight = UIColor(red: 71/255, green: 212/255, blue: 231/255, alpha: 1)
    private static let paper = UIColor(red: 0.94, green: 0.97, blue: 1, alpha: 1)
    private static let ink = UIColor(red: 0.14, green: 0.18, blue: 0.31, alpha: 1)

    /// Scales within the upstream phone illustration slot. No interaction with the
    /// country picker, keyboard, passkey link, number field or submission.
    private func drawPhone(_ context: CGContext) {
        let scale = min(bounds.width / 212, bounds.height / 162)
        guard scale > 0 else { return }
        context.saveGState()
        defer { context.restoreGState() }
        context.translateBy(x: bounds.midX, y: bounds.midY)
        context.scaleBy(x: scale, y: scale)
        func capsule(_ x: CGFloat, _ y: CGFloat, _ w: CGFloat, _ h: CGFloat, _ r: CGFloat, _ color: UIColor) {
            color.setFill()
            UIBezierPath(roundedRect: CGRect(x: x, y: y, width: w, height: h), cornerRadius: r).fill()
        }
        context.saveGState()
        context.rotate(by: -0.21)
        accent.withAlphaComponent(0.39).setStroke()
        let orbit = UIBezierPath(ovalIn: CGRect(x: -103, y: -35, width: 206, height: 70))
        orbit.lineWidth = 1.2
        orbit.stroke()
        capsule(94, -14, 7, 7, 3.5, Self.blueLight)
        capsule(-89, -23, 5, 5, 2.5, Self.trail)
        context.restoreGState()
        context.saveGState()
        context.rotate(by: -0.12)
        let device = UIBezierPath(roundedRect: CGRect(x: -49, y: -67, width: 80, height: 134), cornerRadius: 21)
        let spectrum = [Self.paper.cgColor, Self.trail.cgColor, UIColor(red: 18/255, green: 65/255, blue: 143/255, alpha: 1).cgColor]
        if let gradient = CGGradient(colorsSpace: CGColorSpaceCreateDeviceRGB(), colors: spectrum as CFArray, locations: nil) {
            context.saveGState()
            device.addClip()
            context.drawLinearGradient(gradient, start: CGPoint(x: -52, y: -72), end: CGPoint(x: 32, y: 73), options: [])
            context.restoreGState()
        }
        Self.paper.withAlphaComponent(0.76).setStroke()
        device.lineWidth = 1.1
        device.stroke()
        capsule(-44, -62, 70, 124, 17, Self.ink)
        capsule(-22, -55, 26, 3.5, 2, Self.paper.withAlphaComponent(0.75))
        capsule(-21, 54, 24, 2.7, 1.5, Self.paper.withAlphaComponent(0.75))
        for index in 0..<9 {
            let x = -31 + CGFloat(index % 3) * 18
            let y = 1 + CGFloat(index / 3) * 14
            capsule(x, y, 7.5, 7.5, 3.75, index == 2 ? Self.blueLight : Self.paper.withAlphaComponent(0.37))
        }
        capsule(-65, 8, 37, 37, 18.5, Self.ink)
        capsule(-62, 11, 31, 31, 15.5, Self.blueLight)
        capsule(-54.5, 24.7, 16, 3.6, 1.8, Self.ink)
        capsule(-48.3, 18.5, 3.6, 16, 1.8, Self.ink)
        context.restoreGState()
        capsule(-9, -42, 74, 36, 16, Self.ink)
        let bubble = UIBezierPath(roundedRect: CGRect(x: -9, y: -42, width: 74, height: 36), cornerRadius: 16)
        Self.paper.withAlphaComponent(0.64).setStroke()
        bubble.lineWidth = 1
        bubble.stroke()
    }

    override func draw(_ rect: CGRect) {
        if !digits.isEmpty { return }
        guard let context = UIGraphicsGetCurrentContext() else { return }
        if kind == .phone {
            drawPhone(context)
            return
        }
        let side = min(bounds.width, bounds.height)
        context.translateBy(x: (bounds.width - side) / 2, y: (bounds.height - side) / 2)
        context.scaleBy(x: side / 200, y: side / 200)
        let tile = UIBezierPath(roundedRect: CGRect(x: 10, y: 10, width: 180, height: 180), cornerRadius: 54)
        accent.withAlphaComponent(0.10).setFill()
        tile.fill()
        if kind == .password {
            let shackle = UIBezierPath(arcCenter: CGPoint(x: 100, y: 76), radius: 30, startAngle: .pi, endAngle: 0, clockwise: true)
            shackle.lineWidth = 9; shackle.lineCapStyle = .round; accent.setStroke(); shackle.stroke()
            let lock = UIBezierPath(roundedRect: CGRect(x: 49, y: 77, width: 102, height: 71), cornerRadius: 23)
            accent.withAlphaComponent(0.18).setFill(); lock.fill()
            accent.setFill(); UIBezierPath(ovalIn: CGRect(x: 93, y: 98, width: 14, height: 14)).fill()
            UIBezierPath(roundedRect: CGRect(x: 97, y: 105, width: 6, height: 23), cornerRadius: 3).fill()
            accent.withAlphaComponent(0.08).setFill()
            UIBezierPath(roundedRect: CGRect(x: 40, y: 161, width: 120, height: 27), cornerRadius: 13).fill()
            accent.setFill()
            for index in 0..<4 { UIBezierPath(ovalIn: CGRect(x: 66 + CGFloat(index) * 20, y: 170, width: 7, height: 7)).fill() }
            return
        }
        // Identical 200-unit dart/trails to Android's NebulaMark, not a stock paper plane.
        let dart = UIBezierPath()
        dart.move(to: CGPoint(x: 148, y: 52))
        for point in [CGPoint(x: 96, y: 138), CGPoint(x: 88, y: 104), CGPoint(x: 54, y: 96)] { dart.addLine(to: point) }
        dart.close()
        dart.lineWidth = 13
        dart.lineJoinStyle = .round
        accent.setFill(); accent.setStroke(); dart.fill(); dart.stroke()
        for (i, curve) in [[44.0,148,58,142,70,139,82,139], [40.0,124,49,120,57,118,65,118]].enumerated() {
            let path = UIBezierPath()
            path.move(to: CGPoint(x: curve[0], y: curve[1]))
            path.addCurve(to: CGPoint(x: curve[6], y: curve[7]), controlPoint1: CGPoint(x: curve[2], y: curve[3]), controlPoint2: CGPoint(x: curve[4], y: curve[5]))
            path.lineWidth = i == 0 ? 9 : 7
            path.lineCapStyle = .round
            accent.withAlphaComponent(i == 0 ? 0.85 : 0.55).setStroke(); path.stroke()
        }
        let symbol: String?
        switch kind {
        case .welcome: symbol = nil
        case .phone: symbol = "phone.fill"
        case .code: symbol = "number"
        case .password: symbol = "lock.fill"
        case .link: symbol = "link"
        }
        if let symbol = symbol {
            let badge = CGRect(x: 136, y: 132, width: 52, height: 52)
            UIColor.secondarySystemBackground.setFill()
            UIBezierPath(ovalIn: badge).fill()
            UIImage(systemName: symbol)?.withTintColor(accent, renderingMode: .alwaysOriginal).draw(in: badge.insetBy(dx: 14, dy: 14))
        }
    }
}

/// Шаги первого запуска — те же полоски, что на Android: активная шире и
/// акцентная, остальные короче и приглушены, под кнопками, а не над заголовком.
final class NebulaAuthProgressView: UIView {
    static let steps = 4
    private let accent: UIColor
    private let muted: UIColor
    private let stepCount: Int
    private var current: Int
    private var dashes: [UIView] = []

    init(current: Int, steps: Int = 4, accent: UIColor, muted: UIColor) {
        self.current = current
        self.stepCount = steps
        self.accent = accent
        self.muted = muted
        super.init(frame: .zero)
        isUserInteractionEnabled = false
        isAccessibilityElement = true
        accessibilityLabel = "\(current + 1) / \(steps)"
        for index in 0..<steps {
            let dash = UIView()
            dash.backgroundColor = index == current ? accent : muted
            dash.layer.cornerRadius = 2
            addSubview(dash)
            dashes.append(dash)
        }
    }
    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }

    func setCurrent(_ value: Int) {
        current = value
        accessibilityLabel = "\(value + 1) / \(stepCount)"
        for (index, dash) in dashes.enumerated() {
            dash.backgroundColor = index == value ? accent : muted
        }
        setNeedsLayout()
    }

    /// Ширина ряда: активная полоска 30, прочие 20, промежуток 6.
    static func width(steps: Int = steps) -> CGFloat {
        CGFloat(steps - 1) * 26 + 30
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        var x: CGFloat = 0
        for (index, dash) in dashes.enumerated() {
            let width: CGFloat = index == current ? 30 : 20
            dash.frame = CGRect(x: x, y: 0, width: width, height: 4)
            x += width + 6
        }
    }
}

final class NebulaAuthBackdropView: UIView {
    private let glow = CAGradientLayer()
    private let card = UIVisualEffectView(effect: UIBlurEffect(style: .systemThinMaterial))
    private let accent: UIColor
    private let surface: UIColor
    init(accent: UIColor, surface: UIColor) {
        self.accent = accent
        self.surface = surface
        super.init(frame: .zero)
        isUserInteractionEnabled = false
        accessibilityElementsHidden = true
        backgroundColor = surface
        glow.colors = [accent.withAlphaComponent(0.16).cgColor, surface.withAlphaComponent(0).cgColor]
        glow.startPoint = CGPoint(x: 0.9, y: 0)
        glow.endPoint = CGPoint(x: 0.1, y: 1)
        layer.addSublayer(glow)
        card.layer.cornerRadius = 26
        card.clipsToBounds = true
        card.layer.borderWidth = 0
        addSubview(card)
        NotificationCenter.default.addObserver(self, selector: #selector(updateAccessibility), name: UIAccessibility.reduceTransparencyStatusDidChangeNotification, object: nil)
        updateAccessibility()
    }
    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }
    deinit { NotificationCenter.default.removeObserver(self) }
    @objc private func updateAccessibility() {
        card.effect = UIAccessibility.isReduceTransparencyEnabled ? nil : UIBlurEffect(style: .systemThinMaterial)
        card.backgroundColor = UIAccessibility.isReduceTransparencyEnabled ? surface : accent.withAlphaComponent(0.06)
        card.layer.borderColor = accent.withAlphaComponent(0.16).cgColor
    }
    override func layoutSubviews() {
        super.layoutSubviews()
        CATransaction.begin(); CATransaction.setDisableActions(true)
        glow.frame = bounds
        CATransaction.commit()
    }
    func setFieldFrame(_ frame: CGRect) {
        card.isHidden = frame.isEmpty
        card.frame = frame
    }
}
