import UIKit

// The art and copy can scroll together at accessibility sizes. The three
// navigation actions stay reachable even when the text exceeds the viewport.
struct NebulaWelcomeLayout {
    let split: Bool
    let columnX: CGFloat
    let artX: CGFloat
    let width: CGFloat
    let top: CGFloat
    let primaryY: CGFloat
    let viewportY: CGFloat
    let viewportHeight: CGFloat
    let safeHeight: CGFloat

    init(width screenWidth: CGFloat, height: CGFloat, topInset: CGFloat, bottomInset: CGFloat,
         left: CGFloat, right: CGFloat, rtl: Bool) {
        let span = max(1, screenWidth - left - right - 40)
        let sideBySide = span >= 552 && screenWidth > height * 1.25
        let cell = sideBySide ? (span - 24) / 2 : span
        let column = min(382, cell)
        let origin = left + 20 + (cell - column) / 2
        let y = topInset + 4
        let bottom = height - bottomInset - 8
        split = sideBySide
        width = column
        columnX = origin + (sideBySide && !rtl ? cell + 24 : 0)
        artX = origin + (sideBySide && rtl ? cell + 24 : 0)
        top = y
        safeHeight = max(1, bottom - y)
        primaryY = bottom - 100
        viewportY = y + 44
        viewportHeight = max(1, bottom - 100 - 44 - (y + 44))
    }

    func stack(textHeight: CGFloat) -> (artY: CGFloat, artHeight: CGFloat, titleY: CGFloat, contentHeight: CGFloat) {
        if split {
            let top = max(0, floor((viewportHeight - textHeight) / 2))
            return (0, safeHeight, top, max(viewportHeight, top + textHeight))
        }
        let gap: CGFloat = viewportHeight < 380 ? 12 : 22
        let illustration = min(width * 0.84, max(128, viewportHeight - textHeight - gap - 24))
        let stackHeight = illustration + gap + textHeight
        let top = max(0, floor((viewportHeight - stackHeight) * 0.46))
        return (top, illustration, top + illustration + gap, max(viewportHeight, top + stackHeight + 8))
    }
}

final class NebulaWelcomeController: UIViewController {
    var configureLink: (() -> Void)?
    var createStartButton: ((CGFloat) -> UIView?)?
    var languageChanged: ((String) -> Void)?
    var requestLanguagePicker: (() -> Void)?
    private(set) var selectedLanguage = Locale.preferredLanguages.first?.hasPrefix("ru") == true ? "ru" : "en"
    var defaultFrame = CGRect.zero
    var isEnabled = true { didSet { view.isUserInteractionEnabled = isEnabled } }
    private let art = NebulaWelcomeSceneView(frame: .zero)
    private let titleLabel = UILabel()
    private let subtitleLabel = UILabel()
    private let progress = UIPageControl()
    private let scroll = UIScrollView()
    private let languageButton = UIButton(type: .system)
    private let nextButton = UIButton(type: .system)
    private let previousButton = UIButton(type: .system)
    private let linkButton = UIButton(type: .system)
    private var primary: UIView?
    private var primaryWidth: CGFloat = 0
    private let surface: UIColor
    private let accent: UIColor
    private let textColor: UIColor
    private var page = 0
    private var readingDirection: Int { view.effectiveUserInterfaceLayoutDirection == .rightToLeft ? -1 : 1 }

    init(backgroundColor: UIColor, primaryColor: UIColor, accentColor: UIColor) {
        surface = backgroundColor
        accent = accentColor
        textColor = primaryColor
        super.init(nibName: nil, bundle: nil)
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }

    override func loadView() {
        view = UIView(frame: defaultFrame)
        view.backgroundColor = surface
        view.addSubview(scroll)
        scroll.contentInsetAdjustmentBehavior = .never
        scroll.isDirectionalLockEnabled = true
        scroll.addSubview(art)
        for label in [titleLabel, subtitleLabel] {
            label.numberOfLines = 0
            label.textAlignment = .center
            label.lineBreakStrategy = .pushOut
            label.textColor = textColor
            label.adjustsFontForContentSizeCategory = true
            scroll.addSubview(label)
        }
        titleLabel.accessibilityTraits = .header
        progress.numberOfPages = NebulaAuthCopy.pageCount
        progress.currentPageIndicatorTintColor = accent
        progress.pageIndicatorTintColor = textColor.withAlphaComponent(0.23)
        progress.addTarget(self, action: #selector(selectedStep), for: .valueChanged)
        view.addSubview(progress)

        for (button, name, action) in [
            (languageButton, "Language", #selector(changeLanguage)),
            (previousButton, "Back", #selector(previousPage)),
            (nextButton, "Next", #selector(nextPage)),
            (linkButton, "Link", #selector(openLink))
        ] {
            button.accessibilityIdentifier = "Nebula.Welcome." + name
            button.addTarget(self, action: action, for: .touchUpInside)
            view.addSubview(button)
        }
        for (direction, action) in [(UISwipeGestureRecognizer.Direction.left, #selector(swipedLeft)),
                                    (.right, #selector(swipedRight))] {
            let swipe = UISwipeGestureRecognizer(target: self, action: action)
            swipe.direction = direction
            view.addGestureRecognizer(swipe)
        }
        let center = NotificationCenter.default
        for event in [UIContentSizeCategory.didChangeNotification, UIAccessibility.reduceTransparencyStatusDidChangeNotification,
                      UIAccessibility.reduceMotionStatusDidChangeNotification, UIAccessibility.darkerSystemColorsStatusDidChangeNotification,
                      Notification.Name.NSProcessInfoPowerStateDidChange] {
            center.addObserver(self, selector: #selector(refreshAppearance), name: event, object: nil)
        }
        updateCopy()
    }

    deinit { NotificationCenter.default.removeObserver(self) }

    private func style(_ button: UIButton, _ title: String, _ symbol: String, trailing: Bool = false) {
        var config = UIButton.Configuration.plain()
        config.title = title
        config.image = UIImage(systemName: symbol, withConfiguration: UIImage.SymbolConfiguration(pointSize: 15, weight: .medium))
        config.imagePlacement = trailing ? .trailing : .leading
        config.imagePadding = 6
        config.contentInsets = .zero
        config.baseForegroundColor = button === languageButton ? textColor : accent
        let font = UIFontMetrics(forTextStyle: .subheadline).scaledFont(
            for: .systemFont(ofSize: 16, weight: .medium), maximumPointSize: 21)
        config.titleTextAttributesTransformer = UIConfigurationTextAttributesTransformer { incoming in
            var attributes = incoming
            attributes.font = font
            return attributes
        }
        button.configuration = config
        button.titleLabel?.adjustsFontSizeToFitWidth = true
        button.titleLabel?.minimumScaleFactor = 0.76
        button.contentHorizontalAlignment = button === linkButton ? .center : (trailing ? .trailing : .leading)
    }

    @objc private func refreshAppearance() {
        let copy = NebulaAuthCopy(selectedLanguage)
        style(languageButton, copy.russian ? "Русский" : "English", "globe")
        languageButton.accessibilityLabel = copy.russian ? "Выбрать язык, Русский" : "Choose language, English"
        style(previousButton, copy.russian ? "Назад" : "Back", "chevron.backward")
        style(nextButton, page == 0 ? (copy.russian ? "Обзор" : "Tour") : copy.next, "chevron.forward", trailing: true)
        style(linkButton, copy.russian ? "Настроить NebulaLink" : "Set up NebulaLink", "link")
        subtitleLabel.alpha = UIAccessibility.isDarkerSystemColorsEnabled ? 1 : 0.7
        subtitleLabel.font = .preferredFont(forTextStyle: .body)
        for item in [art, titleLabel, subtitleLabel] { item.layer.removeAnimation(forKey: "nebula.reveal") }
        art.setNeedsDisplay()
        view.setNeedsLayout()
    }

    private func updateCopy() {
        let copy = NebulaAuthCopy(selectedLanguage)
        titleLabel.text = copy.tourTitle(page)
        subtitleLabel.text = copy.tourSubtitle(page)
        languageButton.isHidden = page != 0
        previousButton.isHidden = page == 0
        nextButton.isHidden = page == progress.numberOfPages - 1
        art.page = page
        progress.currentPage = page
        progress.accessibilityValue = "\(copy.tourTitle(page)), \(page + 1) / \(progress.numberOfPages)"
        refreshAppearance()
    }

    @objc private func changeLanguage() { requestLanguagePicker?() }
    @objc private func openLink() { configureLink?() }

    func setLanguage(_ code: String) {
        guard code == "ru" || code == "en" else { return }
        selectedLanguage = code
        languageChanged?(selectedLanguage)
        updateCopy()
    }

    @objc private func previousPage() { move(to: page - 1) }
    @objc private func nextPage() { move(to: page + 1) }
    @objc private func selectedStep() { move(to: progress.currentPage) }
    @objc private func swipedLeft() { move(to: page + readingDirection) }
    @objc private func swipedRight() { move(to: page - readingDirection) }

    private func move(to index: Int) {
        guard (0..<progress.numberOfPages).contains(index), index != page else { return }
        let direction = index > page ? readingDirection : -readingDirection
        scroll.setContentOffset(.zero, animated: false)
        page = index
        updateCopy()
        view.layoutIfNeeded()
        reveal(direction: CGFloat(direction))
        UIAccessibility.post(notification: .screenChanged, argument: titleLabel)
    }

    // Only the illustration and caption move. No per-frame drawing or moving tap targets.
    private func reveal(direction: CGFloat) {
        guard !UIAccessibility.isReduceMotionEnabled, !ProcessInfo.processInfo.isLowPowerModeEnabled else { return }
        for (index, item) in [art, titleLabel, subtitleLabel].enumerated() {
            let layer = item.layer
            let shift = CABasicAnimation(keyPath: "transform")
            let distance: CGFloat = index == 0 ? 24 : 12
            let scale: CGFloat = index == 0 ? 0.93 : 1
            let origin = CATransform3DMakeTranslation(direction * distance, direction == 0 ? 8 : 0, 0)
            shift.fromValue = NSValue(caTransform3D: CATransform3DScale(origin, scale, scale, 1))
            shift.toValue = NSValue(caTransform3D: CATransform3DIdentity)
            let fade = CABasicAnimation(keyPath: "opacity")
            fade.fromValue = 0
            fade.toValue = item.alpha
            fade.duration = 0.16
            let group = CAAnimationGroup()
            group.duration = 0.26
            shift.duration = group.duration
            group.animations = [shift, fade]
            group.timingFunction = CAMediaTimingFunction(controlPoints: 0.22, 0.74, 0.26, 1)
            group.beginTime = layer.convertTime(CACurrentMediaTime(), from: nil) + 0.022 * Double(index)
            group.fillMode = .backwards
            layer.add(group, forKey: "nebula.reveal")
        }
    }

    override func viewDidLayoutSubviews() {
        super.viewDidLayoutSubviews()
        let layout = NebulaWelcomeLayout(width: view.bounds.width, height: view.bounds.height,
            topInset: view.safeAreaInsets.top, bottomInset: view.safeAreaInsets.bottom,
            left: view.safeAreaInsets.left, right: view.safeAreaInsets.right, rtl: readingDirection < 0)
        let x = layout.columnX, width = layout.width
        let half = max(1, (width - 8) / 2)
        let leading = readingDirection > 0 ? x : x + width - half
        let trailing = readingDirection > 0 ? x + width - half : x
        languageButton.frame = CGRect(x: leading, y: layout.top, width: half, height: 44)
        previousButton.frame = languageButton.frame
        nextButton.frame = CGRect(x: trailing, y: layout.top, width: half, height: 44)
        if primary == nil || primaryWidth != width {
            primaryWidth = width
            if let button = createStartButton?(width), primary == nil {
                primary = button
                view.addSubview(button)
            }
        }
        primary?.frame = CGRect(x: x, y: layout.primaryY, width: width, height: 50)
        linkButton.frame = CGRect(x: x, y: layout.primaryY + 54, width: width, height: 46)
        progress.frame = CGRect(x: x, y: layout.primaryY - 44, width: width, height: 44)
        scroll.frame = CGRect(x: x, y: layout.viewportY, width: width, height: layout.viewportHeight)

        titleLabel.font = NebulaAuthTypography.welcome(brand: page == 0, width: width)
        let measure = CGSize(width: width, height: .greatestFiniteMagnitude)
        let titleHeight = ceil(titleLabel.sizeThatFits(measure).height)
        let bodyWidth = min(334, max(1, width - 8))
        let detailHeight = ceil(subtitleLabel.sizeThatFits(CGSize(width: bodyWidth, height: measure.height)).height)
        let stack = layout.stack(textHeight: titleHeight + 10 + detailHeight)
        if layout.split {
            if art.superview !== view { view.insertSubview(art, belowSubview: scroll) }
            art.frame = CGRect(x: layout.artX, y: layout.top, width: width, height: stack.artHeight)
        } else {
            if art.superview !== scroll { scroll.addSubview(art) }
            art.frame = CGRect(x: 0, y: stack.artY, width: width, height: stack.artHeight)
        }
        titleLabel.frame = CGRect(x: 0, y: stack.titleY, width: width, height: titleHeight)
        subtitleLabel.frame = CGRect(x: (width - bodyWidth) / 2, y: stack.titleY + titleHeight + 10,
                                     width: bodyWidth, height: detailHeight)
        scroll.contentSize = CGSize(width: width, height: stack.contentHeight)
    }

    func animateIn() { reveal(direction: 0) }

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

// Static vector illustrations, drawn on page or size changes only.
private final class NebulaWelcomeSceneView: UIView {
    var page = 0 { didSet { if oldValue != page { setNeedsDisplay() } } }
    private let blueLight = OrbitPaint.blueLight
    private let trail = OrbitPaint.trail
    private let ice = OrbitPaint.ice
    private let glass = OrbitPaint.gradient([OrbitPaint.rgb(0x356aa1), OrbitPaint.rgb(0x203e6b), OrbitPaint.rgb(0x122e51)])

    override init(frame: CGRect) {
        super.init(frame: frame)
        backgroundColor = .clear
        isOpaque = false
        contentMode = .redraw
        isUserInteractionEnabled = false
        isAccessibilityElement = false
    }
    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }

    override func draw(_ rect: CGRect) {
        guard let c = UIGraphicsGetCurrentContext(), bounds.width > 0, bounds.height > 0 else { return }
        let k = min(bounds.width / 360, bounds.height / 280)
        c.saveGState()
        defer { c.restoreGState() }
        c.translateBy(x: bounds.midX - 180 * k, y: bounds.midY - 140 * k)
        c.scaleBy(x: k, y: k)
        c.setLineCap(.round)
        c.setLineJoin(.round)
        if !UIAccessibility.isReduceTransparencyEnabled {
            bloom(c, at: CGPoint(x: 151, y: 120), color: blueLight.withAlphaComponent(0.20), radius: 119)
            bloom(c, at: CGPoint(x: 206, y: 153), color: OrbitPaint.rgb(0x4886ff, 0.26), radius: 123)
        }
        switch page {
        case 1: appearance(c)
        case 2: privacy(c)
        case 3: assistant(c)
        case 4: link(c)
        default: welcome(c)
        }
    }

    private func bloom(_ c: CGContext, at center: CGPoint, color: UIColor, radius: CGFloat) {
        guard let gradient = OrbitPaint.fade(color) else { return }
        c.drawRadialGradient(gradient, startCenter: center, startRadius: 0,
                            endCenter: center, endRadius: radius, options: [])
    }

    private func welcome(_ c: CGContext) {
        // Keep the mark upright and optically centered, as on the home screen.
        let tile = UIBezierPath(roundedRect: CGRect(x: 94, y: 54, width: 172, height: 172), cornerRadius: 45)
        c.saveGState()
        if !UIAccessibility.isReduceTransparencyEnabled {
            c.setShadow(offset: CGSize(width: 0, height: 11), blur: 20, color: OrbitPaint.rgb(0x215ccc, 0.29).cgColor)
        }
        OrbitPaint.rgb(0x1452bb).setFill()
        tile.fill()
        c.restoreGState()
        c.saveGState()
        tile.addClip()
        if let gradient = OrbitPaint.gradient([OrbitPaint.rgb(0x439dff), OrbitPaint.rgb(0x2165ce), OrbitPaint.rgb(0x112f75)]) {
            c.drawLinearGradient(gradient, start: CGPoint(x: 100, y: 54), end: CGPoint(x: 254, y: 226),
                                 options: [.drawsBeforeStartLocation, .drawsAfterEndLocation])
        }
        bloom(c, at: CGPoint(x: 158, y: 113), color: OrbitPaint.rgb(0x35e5ef, 0.95), radius: 70)
        bloom(c, at: CGPoint(x: 224, y: 164), color: OrbitPaint.rgb(0x38d9ff, 0.7), radius: 55)
        c.translateBy(x: 94, y: 54)
        c.scaleBy(x: 0.86, y: 0.86)
        c.setShadow(offset: CGSize(width: 0, height: 3), blur: 7, color: OrbitPaint.rgb(0x072770, 0.32).cgColor)
        NebulaAuthArtView.drawMark(color: ice, trail: trail)
        c.restoreGState()
        OrbitPaint.star(291, 80, 11, blueLight)
        OrbitPaint.star(66, 183, 8, OrbitPaint.rgb(0x67a8ff))
        OrbitPaint.star(278, 217, 5, trail)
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
                      _ r: CGFloat) {
        let shape = UIBezierPath(roundedRect: CGRect(x: x, y: y, width: w, height: h), cornerRadius: r)
        c.saveGState()
        shape.addClip()
        if let gradient = glass {
            if !UIAccessibility.isReduceTransparencyEnabled { c.setAlpha(0.9) }
            c.drawLinearGradient(gradient, start: CGPoint(x: x, y: y),
                                 end: CGPoint(x: x + w, y: y + h), options: [])
        }
        c.restoreGState()
    }
    private func orbit(_ c: CGContext, _ angle: CGFloat, _ rx: CGFloat, _ ry: CGFloat, _ color: UIColor, _ time: CGFloat) {
        c.saveGState()
        c.translateBy(x: 180, y: 140)
        c.rotate(by: angle * .pi / 180)
        c.setStrokeColor(color.withAlphaComponent(0.56).cgColor)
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
        let color = blueLight
        c.saveGState()
        c.translateBy(x: 180, y: 141)
        c.rotate(by: -.pi / 20)
        pane(c, -123, -90, 221, 182, 28)
        c.restoreGState()
        pane(c, 74, 40, 220, 193, 28)
        rows(97, 96, 1)
        let y = CGFloat(55)
        pill(91, y, 183, 34, 17, OrbitPaint.rgb(0x151c39, 0.95))
        pill(96, y + 4, 55, 26, 13, color)
        for i in 0..<3 {
            pill(CGFloat(108 + i * 57), y + 15, 31, 5, 2.5,
                 i == 0 ? OrbitPaint.ink : ice.withAlphaComponent(0.6))
        }
        c.saveGState()
        c.translateBy(x: 256, y: 211)
        c.rotate(by: .pi / 22)
        pane(c, -65, -24, 129, 53, 26)
        dot(-38, 2, 12, trail); dot(0, 2, 12, blueLight); dot(37, 2, 12, OrbitPaint.rgb(0xeef4ff))
        c.setStrokeColor(ice.cgColor)
        c.setLineWidth(1.9)
        c.strokeEllipse(in: CGRect(x: -16, y: -14, width: 32, height: 32))
        c.restoreGState()
        OrbitPaint.star(60, 67, 13, blueLight)
        OrbitPaint.star(298, 158, 8, trail)
    }
    private func privacy(_ c: CGContext) {
        let shown: CGFloat = 0
        pane(c,55,56,222,171,29)
        rows(73,81,shown)
        c.saveGState()
        c.translateBy(x: 247, y: 157)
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
        let phase: CGFloat = 1.34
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
            let u = 0.23 + 0.5 * CGFloat(j)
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
