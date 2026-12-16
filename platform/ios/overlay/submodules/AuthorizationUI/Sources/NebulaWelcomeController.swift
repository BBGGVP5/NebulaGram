import UIKit
import NebulaLinkUI

// Same transition surface as the native intro, with Nebula artwork and copy.
final class NebulaWelcomeController: UIViewController {
    var startMessaging: (() -> Void)?
    var startMessagingInAlternativeLanguage: ((String?) -> Void)?
    var createStartButton: ((CGFloat) -> UIView?)?
    var languageChanged: ((String) -> Void)?
    var requestLanguagePicker: (() -> Void)?
    var selectedLanguage = Locale.preferredLanguages.first?.hasPrefix("ru") == true ? "ru" : "en"
    var defaultFrame = CGRect.zero
    var isEnabled = true { didSet { view.isUserInteractionEnabled = isEnabled } }
    private let backdrop: NebulaOrbitSky
    private let art: NebulaWelcomeSceneView
    private let titleLabel = UILabel()
    private let subtitleLabel = UILabel()
    private let progress = UIPageControl()
    private let scroll = UIScrollView()
    private let languageButton = UIButton(type: .system)
    private let skipButton = UIButton(type: .system)
    private let previousButton = UIButton(type: .system)
    private var primary: UIView?
    private weak var primaryRim: NebulaWinterEdge?
    private let accent: UIColor
    private let textColor: UIColor
    private var page = 0
    var pageChanged: ((Int, String) -> Void)?

    init(backgroundColor: UIColor, primaryColor: UIColor, accentColor: UIColor) {
        // Use the same PresentationTheme tokens as the native form and CTA.
        accent = accentColor
        textColor = primaryColor
        let scene = NebulaWelcomeSceneView(frame: .zero)
        art = scene
        backdrop = NebulaOrbitSky(scene: scene, surface: backgroundColor, tint: accentColor, ink: primaryColor)
        super.init(nibName: nil, bundle: nil)
    }
    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }
    override func loadView() {
        view = UIView(frame: defaultFrame)
        view.backgroundColor = backdrop.backgroundColor
        view.addSubview(backdrop)
        view.addSubview(scroll)
        scroll.alwaysBounceVertical = false
        scroll.contentInsetAdjustmentBehavior = .never
        for label in [titleLabel, subtitleLabel] {
            label.numberOfLines = 0
            label.textAlignment = .center
            label.textColor = textColor
            label.adjustsFontForContentSizeCategory = true
            scroll.addSubview(label)
        }
        titleLabel.accessibilityTraits = .header
        subtitleLabel.alpha = 0.8
        progress.numberOfPages = 5
        progress.currentPageIndicatorTintColor = accent
        progress.pageIndicatorTintColor = textColor.withAlphaComponent(0.32)
        progress.addTarget(self, action: #selector(selectedStep), for: .valueChanged)
        view.addSubview(progress)
        scroll.addSubview(art)
        languageButton.accessibilityIdentifier = "Nebula.Welcome.Language"
        languageButton.addTarget(self, action: #selector(changeLanguage), for: .touchUpInside)
        view.addSubview(languageButton)
        skipButton.accessibilityIdentifier = "Nebula.Welcome.Skip"
        skipButton.addTarget(self, action: #selector(skipTour), for: .touchUpInside)
        skipButton.tintColor = accent
        view.addSubview(skipButton)
        previousButton.accessibilityIdentifier = "Nebula.Welcome.Back"
        previousButton.addTarget(self, action: #selector(previousPage), for: .touchUpInside)
        previousButton.tintColor = accent
        view.addSubview(previousButton)
        for control in [languageButton, previousButton, skipButton] {
            NebulaWinterEdge.decorate(control, color: accent)
        }
        let left = UISwipeGestureRecognizer(target: self, action: #selector(swipedLeft))
        left.direction = .left
        view.addGestureRecognizer(left)
        let right = UISwipeGestureRecognizer(target: self, action: #selector(swipedRight))
        right.direction = .right
        view.addGestureRecognizer(right)
        updateCopy()
    }
    private func updateCopy() {
        let copy = NebulaAuthCopy(selectedLanguage)
        let titleText = page == 0 ? (copy.russian ? "Добро пожаловать в NebulaGram" : "Welcome to NebulaGram") : copy.tourTitle(page)
        let title = NSMutableAttributedString(string: titleText)
        let brand = page == 4 ? "NebulaLink" : "NebulaGram"
        let range = (titleText as NSString).range(of: brand)
        if range.location != NSNotFound { title.addAttribute(.foregroundColor, value: accent, range: range) }
        titleLabel.attributedText = title
        subtitleLabel.text = copy.tourSubtitle(page)
        languageButton.setTitle(copy.russian ? "Язык · Русский / English" : "Language · English / Русский", for: .normal)
        languageButton.tintColor = accent
        skipButton.setTitle(page == 0 ? (copy.russian ? "Войти" : "Sign in") : copy.skip, for: .normal)
        skipButton.backgroundColor = page == 0 ? accent.withAlphaComponent(0.16) : .clear
        skipButton.layer.cornerRadius = 22
        previousButton.setTitle(copy.russian ? "Назад" : "Back", for: .normal)
        languageButton.isHidden = page != 0
        skipButton.isHidden = page == 4
        previousButton.isHidden = page == 0
        backdrop.setPage(page)
        progress.currentPage = page
        progress.accessibilityValue = titleText + ", \(page + 1) / 5"
        languageChanged?(selectedLanguage)
        pageChanged?(page, selectedLanguage)
        view.setNeedsLayout()
    }
    @objc private func changeLanguage() {
        requestLanguagePicker?()
    }
    func setLanguage(_ code: String) {
        guard code == "ru" || code == "en" else { return }
        selectedLanguage = code
        updateCopy()
    }
    @objc private func skipTour() { startMessaging?() }
    @objc private func previousPage() { move(to: page - 1) }
    private var readingDirection: Int { view.effectiveUserInterfaceLayoutDirection == .rightToLeft ? -1 : 1 }
    @objc private func selectedStep() { move(to: progress.currentPage) }
    @objc private func swipedLeft() { move(to: page + readingDirection) }
    @objc private func swipedRight() { move(to: page - readingDirection) }
    private func move(to index: Int) {
        guard (0...4).contains(index), index != page else { return }
        scroll.setContentOffset(.zero, animated: false)
        page = index
        updateCopy()
        if !UIAccessibility.isReduceMotionEnabled && !ProcessInfo.processInfo.isLowPowerModeEnabled {
            // Animate the caption layers, never the ScrollView, hitboxes or sky.
            for (position, label) in [titleLabel, subtitleLabel].enumerated() {
                let rise = CABasicAnimation(keyPath: "transform.translation.y")
                rise.fromValue = 10
                rise.toValue = 0
                let fade = CABasicAnimation(keyPath: "opacity")
                fade.fromValue = 0.22
                fade.toValue = label.alpha
                let group = CAAnimationGroup()
                group.animations = [rise, fade]
                group.duration = 0.38
                group.timingFunction = CAMediaTimingFunction(name: .easeOut)
                group.beginTime = label.layer.convertTime(CACurrentMediaTime(), from: nil) + 0.055 * Double(position)
                group.fillMode = .backwards
                label.layer.add(group, forKey: "orbit.caption")
            }
        }
        UIAccessibility.post(notification: .screenChanged, argument: titleLabel)
    }
    func advance() {
        primaryRim?.pulse()
        if page < 4 {
            move(to: page + 1)
        } else {
            startMessaging?()
        }
    }
    override func viewWillAppear(_ animated: Bool) {
        super.viewWillAppear(animated)
        backdrop.setPresented(true)
    }
    override func viewDidDisappear(_ animated: Bool) {
        super.viewDidDisappear(animated)
        backdrop.setPresented(false)
    }
    override func viewDidLayoutSubviews() {
        super.viewDidLayoutSubviews()
        let bounds = view.bounds
        backdrop.frame = bounds
        let left = view.safeAreaInsets.left + 20
        let span = max(1, bounds.width - left - 20 - view.safeAreaInsets.right)
        let split = span > 510 && bounds.width > bounds.height * 1.32
        let cell = split ? (span - 12) / 2 : span
        let width = min(430, cell)
        let contentX = left + (split && readingDirection > 0 ? cell + 12 : 0) + (cell - width) / 2
        let top = view.safeAreaInsets.top + 6
        let bottom = bounds.height - view.safeAreaInsets.bottom - 6
        let secondaryY = bottom - 44
        languageButton.frame = CGRect(x: contentX, y: secondaryY, width: max(1, (width - 8) / 2), height: 44)
        let half = max(1, (width - 8) / 2)
        previousButton.frame = CGRect(x: contentX, y: secondaryY, width: page == 4 ? width : half, height: 44)
        skipButton.frame = CGRect(x: contentX + half + 8, y: secondaryY, width: half, height: 44)
        for button in [languageButton, previousButton, skipButton] {
            button.titleLabel?.font = UIFontMetrics(forTextStyle: .subheadline).scaledFont(
                for: .systemFont(ofSize: 14, weight: .semibold), maximumPointSize: 21)
            button.titleLabel?.adjustsFontSizeToFitWidth = true
            button.titleLabel?.minimumScaleFactor = 0.78
            button.titleLabel?.numberOfLines = 2
            button.titleLabel?.textAlignment = .center
        }
        let primaryY = secondaryY - 55
        if let button = createStartButton?(width), primary == nil {
            if let control = button as? UIControl {
                NebulaWinterEdge.decorate(control, color: accent)
            } else {
                // Telegram may supply an ASDisplayNode host instead of UIControl.
                // Keep its action intact; advance() is the existing activation hook.
                let rim = NebulaWinterEdge(color: accent)
                rim.frame = button.bounds
                rim.autoresizingMask = [.flexibleWidth, .flexibleHeight]
                button.addSubview(rim)
                primaryRim = rim
            }
            primary = button
            view.addSubview(button)
        }
        primary?.frame = CGRect(x: contentX, y: primaryY, width: width, height: 50)
        progress.frame = CGRect(x: contentX, y: primaryY - 42, width: width, height: 40)
        let visibleHeight = max(1, progress.frame.minY - top)
        scroll.frame = CGRect(x: contentX, y: top, width: width, height: visibleHeight)
        titleLabel.font = NebulaAuthTypography.title()
        subtitleLabel.font = UIFont.preferredFont(forTextStyle: .body)
        let measure = CGSize(width: width, height: .greatestFiniteMagnitude)
        let titleHeight = ceil(titleLabel.sizeThatFits(measure).height)
        let detailHeight = max(ceil(subtitleLabel.sizeThatFits(measure).height), ceil(subtitleLabel.font.lineHeight * 4))
        let typeHeight = titleHeight + detailHeight + 10
        var y: CGFloat = 0
        if split {
            if art.superview !== view { view.insertSubview(art, belowSubview: scroll) }
            art.frame = CGRect(x: left + (readingDirection < 0 ? cell + 12 : 0),
                               y: top, width: cell, height: max(1, bottom - top))
            y = max(0, (visibleHeight - typeHeight) / 2)
        } else {
            if art.superview !== scroll { scroll.addSubview(art) }
            let artHeight = max(min(165, width * 0.63), visibleHeight - typeHeight - 22)
            art.frame = CGRect(x: 0, y: 0, width: width, height: artHeight)
            y = artHeight + 16
        }
        titleLabel.frame = CGRect(x: 0, y: y, width: width, height: titleHeight)
        subtitleLabel.frame = CGRect(x: 0, y: y + titleHeight + 10, width: width, height: detailHeight)
        scroll.contentSize = CGSize(width: width, height: y + typeHeight + 6)
    }
    func animateIn() {
        guard !UIAccessibility.isReduceMotionEnabled else { return }
        view.alpha = 0
        UIView.animate(withDuration: 0.25) { self.view.alpha = 1 }
    }
    func createAnimationSnapshot() -> UIView? {
        guard let snapshot = art.snapshotView(afterScreenUpdates: false) else { return nil }
        snapshot.frame = art.convert(art.bounds, to: view)
        return snapshot
    }
    func createTextSnapshot() -> UIView? {
        guard let snapshot = titleLabel.snapshotView(afterScreenUpdates: false) else { return nil }
        snapshot.frame = titleLabel.convert(titleLabel.bounds, to: view)
        return snapshot
    }
}

// MARK: - Orbit
// Static atmosphere and a single frame clock for the bounded illustration.
private enum OrbitPaint {
    static func rgb(_ hex: UInt32, _ alpha: CGFloat = 1) -> UIColor {
        return UIColor(red: CGFloat((hex >> 16) & 255) / 255,
                       green: CGFloat((hex >> 8) & 255) / 255,
                       blue: CGFloat(hex & 255) / 255, alpha: alpha)
    }
    // Artwork only: color samples from design/icon/icon-rounded.png and mark.svg.
    static let ink = rgb(0x102c50)
    static let ice = rgb(0xeef4ff)
    static let blueLight = rgb(0x47d4e7)
    static let trail = rgb(0xbbd6ff)
    static func gradient(_ colors: [UIColor]) -> CGGradient? {
        CGGradient(colorsSpace: CGColorSpaceCreateDeviceRGB(),
                   colors: colors.map { $0.cgColor } as CFArray, locations: nil)
    }
    static func fade(_ color: UIColor) -> CGGradient? {
        gradient([color, color.withAlphaComponent(0)])
    }
    static func ease(_ t: CGFloat) -> CGFloat {
        let clamped = max(0, min(1, t))
        return clamped * clamped * (3 - 2 * clamped)
    }
    static func star(_ x: CGFloat, _ y: CGFloat, _ size: CGFloat, _ color: UIColor) {
        let shape = UIBezierPath()
        let center = CGPoint(x: x, y: y)
        shape.move(to: CGPoint(x: x, y: y - size))
        shape.addQuadCurve(to: CGPoint(x: x + 0.85 * size, y: y), controlPoint: center)
        shape.addQuadCurve(to: CGPoint(x: x, y: y + size), controlPoint: center)
        shape.addQuadCurve(to: CGPoint(x: x - 0.85 * size, y: y), controlPoint: center)
        shape.addQuadCurve(to: CGPoint(x: x, y: y - size), controlPoint: center)
        shape.close()
        color.setFill()
        shape.fill()
    }
}

private final class NebulaOrbitTick: NSObject {
    weak var owner: NebulaOrbitSky?
    @objc func advance(_ sender: CADisplayLink) {
        guard let owner = owner else { sender.invalidate(); return }
        owner.renderFrame(sender.timestamp)
    }
}

private final class NebulaOrbitSky: UIView {
    private weak var scene: NebulaWelcomeSceneView?
    private let tick = NebulaOrbitTick()
    private var display: CADisplayLink?
    private var presenting = true
    private var active = true
    private var lastTimestamp: CFTimeInterval?
    private var elapsed: CGFloat = 0
    private var pageStart: CGFloat = 0
    private var page = 0
    private let surface: UIColor
    private let ink: UIColor
    private let light: CGGradient?
    private let cloud = OrbitPaint.fade(OrbitPaint.blueLight.withAlphaComponent(0.13))

    init(scene: NebulaWelcomeSceneView, surface: UIColor, tint: UIColor, ink: UIColor) {
        self.scene = scene
        self.surface = surface
        self.ink = ink
        self.light = OrbitPaint.fade(tint.withAlphaComponent(0.17))
        super.init(frame: .zero)
        tick.owner = self
        backgroundColor = surface
        isOpaque = true
        isUserInteractionEnabled = false
        isAccessibilityElement = false
        contentMode = .redraw
        let center = NotificationCenter.default
        for event in [UIApplication.willResignActiveNotification, UIApplication.didEnterBackgroundNotification] {
            center.addObserver(self, selector: #selector(pause), name: event, object: nil)
        }
        center.addObserver(self, selector: #selector(resume), name: UIApplication.didBecomeActiveNotification, object: nil)
        for event in [UIAccessibility.reduceMotionStatusDidChangeNotification, UIAccessibility.reduceTransparencyStatusDidChangeNotification, Notification.Name.NSProcessInfoPowerStateDidChange] {
            center.addObserver(self, selector: #selector(sync), name: event, object: nil)
        }
    }
    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }
    deinit { display?.invalidate(); NotificationCenter.default.removeObserver(self) }
    override func didMoveToWindow() { super.didMoveToWindow(); sync() }
    override var isHidden: Bool { didSet { sync() } }
    func setPresented(_ value: Bool) { presenting = value; sync() }
    @objc private func pause() { active = false; sync() }
    @objc private func resume() { active = true; sync() }
    @objc private func sync() {
        let running = window != nil && presenting && active && !isHidden && !UIAccessibility.isReduceMotionEnabled
            && !ProcessInfo.processInfo.isLowPowerModeEnabled
        if !running {
            display?.invalidate()
            display = nil
            lastTimestamp = nil
        } else if display == nil {
            let link = CADisplayLink(target: tick, selector: #selector(NebulaOrbitTick.advance(_:)))
            link.preferredFramesPerSecond = 60
            link.add(to: .main, forMode: .common)
            display = link
        }
        redraw()
    }
    func setPage(_ value: Int) {
        if page != value {
            page = value
            pageStart = elapsed
        }
        redraw()
    }
    fileprivate func renderFrame(_ now: CFTimeInterval) {
        if let prior = lastTimestamp {
            elapsed += CGFloat(max(0, min(0.1, now - prior)))
        }
        lastTimestamp = now
        redraw()
    }
    private func redraw() {
        scene?.update(page: page, age: elapsed - pageStart, clock: elapsed, animate: display != nil)
    }
    override func draw(_ rect: CGRect) {
        guard let c = UIGraphicsGetCurrentContext() else { return }
        let w = bounds.width, h = bounds.height
        guard w > 0, h > 0 else { return }
        c.setFillColor(surface.cgColor); c.fill(bounds)
        let split = w > h * 1.32 && w > 550
        let rtl = effectiveUserInterfaceLayoutDirection == .rightToLeft
        let center: CGFloat = split ? (rtl ? 0.75 : 0.25) : 0.5
        let side: CGFloat = split && rtl ? -1 : 1
        func fog(_ gradient: CGGradient?, _ x: CGFloat, _ y: CGFloat, _ radius: CGFloat, _ opacity: CGFloat) {
            guard let gradient = gradient, opacity > 0 else { return }
            let point = CGPoint(x: w * x, y: h * y)
            c.saveGState(); c.setAlpha(opacity)
            c.drawRadialGradient(gradient, startCenter: point, startRadius: 0,
                                 endCenter: point, endRadius: radius, options: [])
            c.restoreGState()
        }
        let diameter = min(w * 0.81, h * 0.5)
        fog(light, center - 0.15 * side, 0.15, diameter, 1)
        fog(cloud, center + 0.19 * side, 0.28, diameter * 0.77, 1)
        c.setFillColor(ink.withAlphaComponent(0.15).cgColor)
        for i in 1...29 {
            let n = CGFloat(i)
            let x = w * center + diameter * 0.58 * sin(n * 9.86)
            let y = h * (0.18 + 0.16 * cos(n * 15.91))
            let r = 0.42 + CGFloat(i % 4) * 0.22
            c.fillEllipse(in: CGRect(x: x-r, y: y-r, width: r*2, height: r*2))
        }
    }
}

private final class NebulaWelcomeSceneView: UIView {
    private var page = 0
    private var age: CGFloat = 0
    private var animate = false
    private var previous = 0
    private var clock: CGFloat = 0
    private var phase: CGFloat { animate ? clock * CGFloat.pi / 3.8 : 1.34 }
    private let blueLight = OrbitPaint.blueLight
    private let trail = OrbitPaint.trail
    private let ice = OrbitPaint.ice
    private let pearl = OrbitPaint.gradient(([0x47d4e7, 0x327edc, 0x12418f] as [UInt32]).map { OrbitPaint.rgb($0) })
    private let glass = OrbitPaint.gradient(([0x356aa1, 0x203e6b, 0x122e51] as [UInt32]).map { OrbitPaint.rgb($0) })

    override init(frame: CGRect) {
        super.init(frame: frame)
        backgroundColor = .clear
        isOpaque = false
        contentMode = .redraw
        isUserInteractionEnabled = false
        isAccessibilityElement = false
    }
    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }
    func update(page: Int, age: CGFloat, clock: CGFloat, animate: Bool) {
        if self.page != page { previous = self.page }
        self.page = page
        self.clock = clock
        self.age = age
        self.animate = animate
        setNeedsDisplay()
    }
    override func draw(_ rect: CGRect) {
        guard let c = UIGraphicsGetCurrentContext(), bounds.width > 0, bounds.height > 0 else { return }
        let k = min(bounds.width / 346, bounds.height / 286)
        c.saveGState()
        c.translateBy(x: bounds.midX - 180 * k, y: bounds.midY - 141 * k)
        c.scaleBy(x: k, y: k)
        c.translateBy(x: 0, y: animate ? 3.2 * sin(phase) : 0)
        c.setLineCap(.round)
        c.setLineJoin(.round)
        if animate && previous != page && age < 0.54 {
            let out = OrbitPaint.ease(age / 0.295)
            let into = OrbitPaint.ease((age - 0.078) / 0.455)
            let direction: CGFloat = (page > previous) == (effectiveUserInterfaceLayoutDirection != .rightToLeft) ? 1 : -1
            plate(c, previous, 1-out, 1 - 0.23 * out, -direction * out * 0.19)
            plate(c, page, min(1, into * 2.7), 0.8 + into * 0.2, direction * (1-into) * 0.17)
        } else {
            paintScene(c, page)
        }
        c.restoreGState()
    }
    private func plate(_ c: CGContext, _ index: Int, _ alpha: CGFloat, _ scale: CGFloat, _ angle: CGFloat) {
        guard alpha > 0 else { return }
        c.saveGState()
        c.setAlpha(alpha)
        c.translateBy(x: 180, y: 140)
        c.rotate(by: angle)
        c.scaleBy(x: scale, y: scale)
        c.translateBy(x: -180, y: -140)
        paintScene(c, index)
        c.restoreGState()
    }
    private func paintScene(_ c: CGContext, _ index: Int) {
        switch index {
        case 1: appearance(c)
        case 2: privacy(c)
        case 3: assistant(c)
        case 4: link(c)
        default: welcome(c)
        }
    }
    private func dot(_ x: CGFloat, _ y: CGFloat, _ r: CGFloat, _ color: UIColor) {
        color.setFill()
        UIBezierPath(ovalIn: CGRect(x: x - r, y: y - r, width: 2 * r, height: 2 * r)).fill()
    }
    private func pill(_ x: CGFloat, _ y: CGFloat, _ w: CGFloat, _ h: CGFloat, _ r: CGFloat, _ color: UIColor) {
        color.setFill()
        UIBezierPath(roundedRect: CGRect(x: x, y: y, width: w, height: h), cornerRadius: r).fill()
    }
    private func pane(_ c: CGContext, _ x: CGFloat, _ y: CGFloat, _ w: CGFloat, _ h: CGFloat,
                      _ r: CGFloat, brand: Bool = false) {
        pill(x, y + 6, w, h, r, OrbitPaint.rgb(0x020312, 0.21))
        let shape = UIBezierPath(roundedRect: CGRect(x: x, y: y, width: w, height: h), cornerRadius: r)
        c.saveGState()
        shape.addClip()
        if let gradient = (brand ? pearl : glass) {
            if !brand && !UIAccessibility.isReduceTransparencyEnabled { c.setAlpha(0.9) }
            c.drawLinearGradient(gradient, start: CGPoint(x: x, y: y),
                                 end: CGPoint(x: x + w, y: y + h), options: [])
        }
        c.restoreGState()
        ice.withAlphaComponent(0.45).setStroke()
        shape.lineWidth = 1.1
        shape.stroke()
        c.setStrokeColor(ice.withAlphaComponent(0.55).cgColor)
        c.setLineWidth(1.2)
        c.move(to: CGPoint(x: x + r, y: y + 1))
        c.addLine(to: CGPoint(x: x + 0.57 * w, y: y + 1))
        c.strokePath()
    }
    private func orbit(_ c: CGContext, _ angle: CGFloat, _ rx: CGFloat, _ ry: CGFloat, _ color: UIColor, _ time: CGFloat) {
        c.saveGState()
        c.translateBy(x: 180, y: 140)
        c.rotate(by: angle * .pi / 180)
        c.setStrokeColor(color.withAlphaComponent(0.4).cgColor)
        c.setLineWidth(1.3)
        c.strokeEllipse(in: CGRect(x: -rx, y: -ry, width: rx * 2, height: ry * 2))
        c.setStrokeColor(color.withAlphaComponent(0.82).cgColor)
        c.setLineWidth(2.0)
        for i in 0...12 {
            let a = time - 0.6 + 0.05 * CGFloat(i)
            let spot = CGPoint(x: rx * cos(a), y: ry * sin(a))
            if i == 0 { c.move(to: spot) } else { c.addLine(to: spot) }
        }
        c.strokePath()
        dot(rx * cos(time), ry * sin(time), 4.6, color)
        c.restoreGState()
    }
    private func welcome(_ c: CGContext) {
        let open: CGFloat = animate ? OrbitPaint.ease(age / 0.89) : 1
        orbit(c, -29 - 7 * sin(phase), 124 + 42 * open, 56, blueLight, phase + 0.48)
        orbit(c, 34 + 7 * cos(phase), 119 + 46 * open, 55, trail, -phase + 0.9)
        c.saveGState()
        c.translateBy(x: 180, y: 140)
        let scale = 0.88 + 0.12 * open
        c.scaleBy(x: scale, y: scale)
        c.rotate(by: (-9 + 3 * sin(phase)) * CGFloat.pi / 180)
        c.translateBy(x: -180, y: -140)
        pane(c, 97, 57, 166, 166, 51, brand: true)
        let bevel = UIBezierPath(roundedRect: CGRect(x: 105, y: 65, width: 150, height: 150), cornerRadius: 44)
        ice.withAlphaComponent(0.29).setStroke()
        bevel.lineWidth = 2
        bevel.stroke()
        c.translateBy(x: 79, y: 36)
        c.scaleBy(x: 1.02, y: 1.02)
        c.setLineWidth(13)
        c.setFillColor(ice.cgColor)
        c.setStrokeColor(ice.cgColor)
        c.move(to: CGPoint(x: 148, y: 52))
        c.addLine(to: CGPoint(x: 96, y: 138))
        c.addLine(to: CGPoint(x: 88, y: 104))
        c.addLine(to: CGPoint(x: 54, y: 96))
        c.closePath()
        c.drawPath(using: .fillStroke)
        c.setLineWidth(9)
        c.setStrokeColor(OrbitPaint.rgb(0xccddff, 0.91).cgColor)
        c.move(to: CGPoint(x: 44, y: 148))
        c.addCurve(to: CGPoint(x: 82, y: 139), control1: CGPoint(x: 58, y: 142), control2: CGPoint(x: 70, y: 139))
        c.strokePath()
        c.setLineWidth(7)
        c.move(to: CGPoint(x: 40, y: 124))
        c.addCurve(to: CGPoint(x: 65, y: 118), control1: CGPoint(x: 49, y: 120), control2: CGPoint(x: 57, y: 118))
        c.strokePath()
        c.restoreGState()
        OrbitPaint.star(291,66,13,ice); OrbitPaint.star(60,205,10,blueLight); OrbitPaint.star(261,236,7,trail)
    }

    private func rows(_ x: CGFloat, _ y: CGFloat, _ shown: CGFloat) {
        let colors = [blueLight, trail, OrbitPaint.rgb(0x99cdf9)]
        for i in 0..<3 {
            let top = y + CGFloat(i * 42)
            let ink = OrbitPaint.rgb(0x0c2140, 0.6)
            dot(x + 16, top + 14, 14, colors[i])
            dot(x + 16, top + 10, 4.7, ink)
            pill(x + 8, top + 16, 16, 6.8, 3.4, ink)
            pill(x + 39, top + 4, i == 1 ? 80 : 62, 6.6, 3, ice.withAlphaComponent(0.82))
            pill(x + 39, top + 17, CGFloat(98 - i * 11), 5.4, 2.7, ice.withAlphaComponent(0.48))
            if shown < 1 {
                pill(x - 1, top - 2, 149, 32, 12, OrbitPaint.rgb(0x1a3457, 1 - shown))
                for d in 0..<5 {
                    dot(x + 20 + CGFloat(12 * d), top + 14, 3, OrbitPaint.rgb(0xbbd6ff, 1 - shown))
                }
            }
        }
    }
    private func appearance(_ c: CGContext) {
        let f: CGFloat = animate ? OrbitPaint.ease(0.5 - 0.7 * cos(phase)) : 0
        let color = UIColor(red: (187 - 116 * f) / 255, green: (214 - 2 * f) / 255,
                            blue: (255 - 24 * f) / 255, alpha: 1)
        c.saveGState()
        c.translateBy(x: 180, y: 141)
        c.rotate(by: -.pi / 20)
        pane(c, -123, -90, 221, 182, 28)
        c.restoreGState()
        pane(c, 74, 40, 220, 193, 28)
        rows(97, 96 - 32 * f, 1)
        let y = 55 + 129 * f
        pill(91, y, 183, 34, 17, OrbitPaint.rgb(0x151c39, 0.95))
        pill(96 + 58 * f, y + 4, 55, 26, 13, color)
        for i in 0..<3 {
            pill(CGFloat(108 + i * 57), y + 15, 31, 5, 2.5,
                 i == Int(f.rounded()) ? OrbitPaint.ink : ice.withAlphaComponent(0.6))
        }
        c.saveGState()
        c.translateBy(x: 256, y: 211)
        c.rotate(by: .pi / 22)
        pane(c, -65, -24, 129, 53, 26)
        dot(-38, 2, 12, trail); dot(0, 2, 12, blueLight); dot(37, 2, 12, OrbitPaint.rgb(0xeef4ff))
        c.setStrokeColor(ice.cgColor)
        c.setLineWidth(1.9)
        c.strokeEllipse(in: CGRect(x: -54 + 38 * f, y: -14, width: 32, height: 32))
        c.restoreGState()
        OrbitPaint.star(60, 67, 13, blueLight)
        OrbitPaint.star(298, 158, 8, trail)
    }
    private func privacy(_ c: CGContext) {
        let shown: CGFloat = animate ? 1 - OrbitPaint.ease((age - 0.31) / 0.85) : 0
        pane(c,55,56,222,171,29)
        rows(73,81,shown)
        c.saveGState()
        c.translateBy(x: 247, y: 157 + 4 * sin(phase))
        c.rotate(by: -.pi / 30)
        let shield = UIBezierPath()
        shield.move(to: CGPoint(x: 0, y: -65))
        shield.addLine(to: CGPoint(x: 59, y: -40)); shield.addLine(to: CGPoint(x: 56, y: 1))
        shield.addQuadCurve(to: CGPoint(x: 0, y: 72), controlPoint: CGPoint(x: 54, y: 44))
        shield.addQuadCurve(to: CGPoint(x: -56, y: 1), controlPoint: CGPoint(x: -54, y: 44))
        shield.addLine(to: CGPoint(x: -59, y: -40)); shield.close()
        shield.lineWidth = 2
        OrbitPaint.rgb(0x327edc).setFill(); shield.fill()
        OrbitPaint.rgb(0xd7d4ff).setStroke(); shield.stroke()
        c.scaleBy(x: 0.91, y: 0.91)
        OrbitPaint.rgb(0x12345c).setFill(); shield.fill()
        c.setStrokeColor(blueLight.cgColor)
        c.setLineWidth(7)
        let lift = 7 * shown
        c.move(to: CGPoint(x: -17, y: 0))
        c.addLine(to: CGPoint(x: -17, y: -9 - lift))
        c.addCurve(to: CGPoint(x: 17, y: -9 - lift), control1: CGPoint(x: -17, y: -39 - lift),
                   control2: CGPoint(x: 17, y: -39 - lift))
        c.addLine(to: CGPoint(x: 17, y: -2 - lift)); c.strokePath()
        pill(-29, -6, 58, 43, 12, blueLight)
        dot(0,11,5,OrbitPaint.ink); pill(-2,10,4,13,2,OrbitPaint.ink)
        c.restoreGState()
        OrbitPaint.star(269, 64, 14, ice)
        OrbitPaint.star(57, 207, 8, blueLight)
    }
    private func assistant(_ c: CGContext) {
        orbit(c, -20, 146, 69, trail, phase)
        orbit(c, 23, 147, 75, blueLight, -phase + 0.36)
        c.saveGState()
        c.translateBy(x: 180, y: 140)
        c.rotate(by: 0.21 * sin(phase))
        for i in 0..<6 {
            c.rotate(by: .pi / 3)
            pill(-25, -83, 50, 101, 25, i % 2 == 0 ? OrbitPaint.rgb(0x327edc) : blueLight)
            pill(-18, -76, 36, 87, 18, OrbitPaint.rgb(0x203e65, 0.47))
        }
        c.restoreGState()
        dot(180, 140, 43, OrbitPaint.rgb(0x142e53))
        OrbitPaint.star(180, 140, 27 + 3 * sin(phase), ice)
        pane(c, 41, 50, 73, 46, 22)
        ("AI" as NSString).draw(at: CGPoint(x: 66, y: 60), withAttributes: [
            .font: UIFont.systemFont(ofSize: 20, weight: .bold), .foregroundColor: ice
        ])
        // iOS uses the provider picker. MCP belongs to the Android scene only.
        pane(c, 231, 191, 91, 46, 22)
        for i in 0..<3 {
            dot(CGFloat(260 + i * 16), 214 + 3 * sin(phase + CGFloat(i)), 4.5, blueLight)
        }
        OrbitPaint.star(286, 67, 10, trail)
        OrbitPaint.star(84, 219, 8, ice)
    }
    private func link(_ c: CGContext) {
        c.saveGState()
        c.translateBy(x: 91, y: 149)
        c.rotate(by: -.pi / 22)
        pane(c, -50, -85, 103, 170, 25)
        pill(-19, -73, 43, 6, 3, ice.withAlphaComponent(0.52))
        dot(1, 2, 35, OrbitPaint.rgb(0x327edc, 0.42))
        c.setStrokeColor(trail.cgColor); c.setLineWidth(2.2)
        c.strokeEllipse(in: CGRect(x: -30, y: -29, width: 62, height: 62))
        c.setStrokeColor(blueLight.cgColor); c.setLineWidth(4)
        c.addArc(center: CGPoint(x: 1, y: 2), radius: 14, startAngle: -1.06, endAngle: 4.2, clockwise: false)
        c.strokePath(); c.move(to: CGPoint(x: 1, y: -17)); c.addLine(to: CGPoint(x: 1, y: -3)); c.strokePath()
        pill(-19, 70, 39, 4, 2, ice.withAlphaComponent(0.52))
        c.restoreGState()
        for i in 0..<3 {
            let y = CGFloat(72 + 46 * i)
            pane(c, 224, y, 101, 39, 13)
            dot(242, y + 19, 4.3, i == 1 ? blueLight : trail)
            pill(262, y + 16, 44, 5, 2.5, ice.withAlphaComponent(0.58))
        }
        c.move(to: CGPoint(x: 140, y: 145))
        c.addCurve(to: CGPoint(x: 222, y: 138), control1: CGPoint(x: 174, y: 49),
                   control2: CGPoint(x: 183, y: 225))
        c.setStrokeColor(blueLight.withAlphaComponent(0.57).cgColor)
        c.setLineWidth(2.4)
        c.strokePath()
        for j in 0...1 {
            let u = (phase / .pi + 0.5 * CGFloat(j)).truncatingRemainder(dividingBy: 1)
            let v = 1 - u
            let a = v * v * v, b = 3 * v * v * u, d = 3 * v * u * u, e = u * u * u
            let x = 140 * a + 174 * b + 183 * d + 222 * e
            let y = 145 * a + 49 * b + 225 * d + 138 * e
            dot(x, y, 10, blueLight.withAlphaComponent(0.21))
            dot(x, y, 4.6, blueLight)
        }
        OrbitPaint.star(195, 65, 13, ice)
        OrbitPaint.star(241, 231, 10, blueLight)
    }
}
