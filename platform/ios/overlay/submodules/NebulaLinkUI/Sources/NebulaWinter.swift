import UIKit
import NebulaSettingsContract

/// The pre-existing snow flag retains its value; frost has a separate local preference.
public enum NebulaWinter {
    public static let snowKey = "nebula.chat.snowflakes"
    public static let weatherKey = "nebula.chat.weather"
    public static var weather: Int {
        guard snow else { return 0 }
        return max(1, min(4, UserDefaults.standard.integer(forKey: weatherKey)))
    }
    public static func setWeather(_ index: Int) {
        UserDefaults.standard.set(index, forKey: weatherKey)
        set(snow: index != 0)
    }
    public static let frostKey = "nebula.ui.edgeFrost"
    static let changed = Notification.Name("NebulaWinter.Changed")
    public static var snow: Bool { UserDefaults.standard.bool(forKey: snowKey) }
    public static var frost: Bool { UserDefaults.standard.object(forKey: frostKey) as? Bool ?? true }
    public static func set(snow: Bool? = nil, frost: Bool? = nil) {
        if let value = snow { UserDefaults.standard.set(value, forKey: snowKey) }
        if let value = frost { UserDefaults.standard.set(value, forKey: frostKey) }
        NotificationCenter.default.post(name: changed, object: nil)
    }
    static var moving: Bool {
        !UIAccessibility.isReduceMotionEnabled && !ProcessInfo.processInfo.isLowPowerModeEnabled
            && UIApplication.shared.applicationState == .active
    }
    static var signals: [Notification.Name] {
        [changed, UIAccessibility.reduceMotionStatusDidChangeNotification, .NSProcessInfoPowerStateDidChange,
         UIApplication.didBecomeActiveNotification, UIApplication.willResignActiveNotification]
    }
}

/// One bounded emitter per visible chat (or compact settings sample), never a display link.
public final class NebulaWinterSnow: CAEmitterLayer {
    private var sample = false
    private var appearance: SettingsObservation?
    public init(bounds: CGRect, sample: Bool) {
        super.init()
        self.sample = sample
        frame = bounds
        emitterShape = .line
        emitterMode = .surface
        emitterPosition = CGPoint(x: bounds.midX, y: 0)
        emitterSize = CGSize(width: bounds.width, height: 1)
        masksToBounds = true
        for signal in NebulaWinter.signals {
            NotificationCenter.default.addObserver(self, selector: #selector(refresh(_:)), name: signal, object: nil)
        }
        appearance = NebulaSettingsStore.shared.observe { [weak self] in
            guard let self, !self.isHidden else { return }
            self.birthRate = NebulaExpressive.lowMemory ? 0.5 : 1
        }
        apply(active: NebulaWinter.moving)
    }
    public override init(layer: Any) {
        super.init(layer: layer) // Core Animation's presentation copy has no observers.
    }
    public required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }
    deinit { NotificationCenter.default.removeObserver(self) }
    @objc private func refresh(_ note: Notification) {
        apply(active: note.name != UIApplication.willResignActiveNotification && NebulaWinter.moving)
    }
    private func apply(active: Bool) {
        guard active && NebulaWinter.snow else {
            removeAnimation(forKey: "nebula.storm")
            birthRate = 0
            emitterCells = nil
            isHidden = true
            return
        }
        isHidden = false
        let mode = NebulaWinter.weather
        backgroundColor = nil
        removeAnimation(forKey: "nebula.storm")
        if mode == 4 {
            let fog = CAEmitterCell()
            let size = CGSize(width: 240, height: 132)
            let image = UIGraphicsImageRenderer(size: size).image { renderer in
                let cg = renderer.cgContext
                cg.scaleBy(x: 1, y: 0.55)
                if let gradient = CGGradient(colorsSpace: CGColorSpaceCreateDeviceRGB(), colors: [UIColor.white.withAlphaComponent(0.11).cgColor, UIColor.white.withAlphaComponent(0).cgColor] as CFArray, locations: [0,1]) {
                    cg.drawRadialGradient(gradient, startCenter: CGPoint(x: 120,y: 120), startRadius: 0, endCenter: CGPoint(x: 120,y: 120), endRadius: 120, options: [])
                }
            }
            fog.contents = image.cgImage
            fog.contentsScale = image.scale
            fog.scale = 1.65
            fog.lifetime = sample ? 5 : 17
            fog.birthRate = 1.2
            fog.emissionLongitude = .pi / 2
            fog.emissionRange = 0.36
            fog.velocity = 55
            emitterCells = [fog]
            birthRate = NebulaExpressive.lowMemory ? 0.5 : 1
            return
        }
        if mode == 2 || mode == 3 {
            let image = UIGraphicsImageRenderer(size: CGSize(width: 3, height: 20)).image { renderer in
                let cg = renderer.cgContext
                cg.setStrokeColor(UIColor.white.withAlphaComponent(0.54).cgColor)
                cg.setLineWidth(1)
                cg.move(to: CGPoint(x: 2,y: 0))
                cg.addLine(to: CGPoint(x: 0.5,y: 20))
                cg.strokePath()
            }
            let rain = CAEmitterCell()
            rain.contents = image.cgImage
            rain.contentsScale = image.scale
            rain.lifetime = sample ? 0.7 : 2.4
            rain.birthRate = sample ? 58 : 78
            rain.velocity = sample ? 350 : 670
            rain.velocityRange = 140
            rain.emissionLongitude = .pi / 2 + 0.075
            rain.scale = 0.78
            rain.scaleRange = 0.28
            emitterCells = [rain]
            birthRate = NebulaExpressive.lowMemory ? 0.5 : 1
            if mode == 3 {
                let glow = CAKeyframeAnimation(keyPath: "backgroundColor")
                glow.values = [UIColor.clear.cgColor, UIColor.white.withAlphaComponent(0.13).cgColor, UIColor.clear.cgColor, UIColor.clear.cgColor]
                glow.keyTimes = [0,0.015,0.08,1]
                glow.duration = 7.8
                glow.repeatCount = .infinity
                add(glow, forKey: "nebula.storm")
            }
            return
        }
        let image = UIGraphicsImageRenderer(size: CGSize(width: 6, height: 6)).image { _ in
            (sample ? UIColor(red: 0.39, green: 0.69, blue: 0.94, alpha: 0.86) : UIColor.white.withAlphaComponent(0.75)).setFill()
            UIBezierPath(ovalIn: CGRect(x: 1, y: 1, width: 4, height: 4)).fill()
        }
        let cell = CAEmitterCell()
        cell.contents = image.cgImage
        cell.birthRate = sample ? 7 : 3
        cell.lifetime = sample ? 2.5 : 12
        cell.velocity = sample ? 49 : 65
        cell.velocityRange = 18
        cell.emissionLongitude = .pi / 2
        cell.emissionRange = .pi / 10
        cell.scale = 0.65
        cell.scaleRange = 0.32
        cell.alphaSpeed = sample ? -0.29 : -0.06
        emitterCells = [cell]
        birthRate = NebulaExpressive.lowMemory ? 0.5 : 1
    }
}

/// Side-only crystals, with one short animation per event. No gesture recognizer, timers or text access.
public final class NebulaWinterEdge: UIView {
    private var flakes: [CAShapeLayer] = []
    private var last: CFTimeInterval = -1
    private var shown: CFTimeInterval = 0
    private let color: UIColor
    private let growth = CAShapeLayer()
    private var reactsToInput = false
    public var inputCornerRadius: CGFloat? {
        didSet {
            guard oldValue != inputCornerRadius else { return }
            setNeedsDisplay()
            updateGrowth(duration: 0)
        }
    }
    private var edgeRadius: CGFloat {
        min(bounds.height / 2, inputCornerRadius ?? (superview is UIButton ? 14 : 21))
    }
    private var coverage: CGFloat = 1
    private var lastBounds: CGRect = .zero

    // Only the capped length crosses the drawing boundary. Never retain a draft.
    public func setInputLength(_ length: Int) {
        let n = CGFloat(max(0, min(length, 16))) / 16
        let target = (1 - n) * (1 - 0.55 * n)
        guard !reactsToInput || coverage != target else { return }
        if !reactsToInput { setNeedsDisplay() }
        reactsToInput = true
        let growing = target > coverage
        coverage = target
        if target == 0 { for f in flakes { f.removeAllAnimations() } }
        updateGrowth(duration: growing ? (length == 0 ? 0.68 : 0.32) : 0.22)
    }

    public override func layoutSubviews() {
        super.layoutSubviews()
        if bounds != lastBounds {
            lastBounds = bounds
            setNeedsDisplay()
            updateGrowth(duration: 0)
        }
    }

    private func updateGrowth(duration: CFTimeInterval) {
        guard reactsToInput, bounds.width >= 70, bounds.height >= 30 else { return }
        let animate = duration > 0 && window != nil && !isHidden && NebulaWinter.moving
        let previous = growth.presentation()?.path ?? growth.path
        let previousOpacity = growth.presentation()?.opacity ?? growth.opacity
        let inset = min(13, bounds.height * 0.42) * coverage
        let radius = edgeRadius
        let path = UIBezierPath(rect: bounds)
        path.append(UIBezierPath(roundedRect: bounds.insetBy(dx: inset, dy: inset), cornerRadius: max(0, radius - inset)))
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        growth.removeAllAnimations()
        growth.frame = bounds
        growth.fillRule = .evenOdd
        growth.path = path.cgPath
        growth.opacity = Float(min(1, coverage * 1.65))
        if coverage == 1 && !animate {
            layer.mask = nil
        } else if layer.mask !== growth {
            layer.mask = growth
        }
        if animate, let previous {
            let reveal = CABasicAnimation(keyPath: "path")
            reveal.fromValue = previous
            reveal.toValue = path.cgPath
            let fade = CABasicAnimation(keyPath: "opacity")
            fade.fromValue = previousOpacity
            fade.toValue = growth.opacity
            for effect in [reveal, fade] {
                effect.duration = duration
                effect.timingFunction = CAMediaTimingFunction(name: .easeOut)
                growth.add(effect, forKey: effect.keyPath)
            }
        }
        if coverage == 1 && animate {
            CATransaction.setCompletionBlock { [weak self] in
                guard let self, self.coverage == 1, self.growth.animationKeys()?.isEmpty != false else { return }
                self.layer.mask = nil
            }
        }
        CATransaction.commit()
    }

    public init(color: UIColor) {
        self.color = color
        super.init(frame: .zero)
        isUserInteractionEnabled = false
        accessibilityElementsHidden = true
        clipsToBounds = true
        isOpaque = false
        contentMode = .redraw
        for signal in NebulaWinter.signals {
            NotificationCenter.default.addObserver(self, selector: #selector(refresh(_:)), name: signal, object: nil)
        }
        update()
    }
    public required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }
    deinit { NotificationCenter.default.removeObserver(self) }
    public static func decorate(_ button: UIControl, color: UIColor) {
        if button.subviews.contains(where: { $0 is NebulaWinterEdge }) { return }
        let edge = NebulaWinterEdge(color: color)
        edge.frame = button.bounds
        edge.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        button.addSubview(edge)
        button.addTarget(edge, action: #selector(NebulaWinterEdge.pulse), for: .touchDown)
    }
    public override func didMoveToWindow() {
        super.didMoveToWindow()
        shown = CACurrentMediaTime()
        update()
    }
    @objc private func refresh(_ note: Notification) {
        if note.name == UIApplication.willResignActiveNotification { stop() }
        update()
    }
    private func stop() {
        growth.removeAllAnimations()
        for f in flakes { f.removeAllAnimations() }
    }
    private func update() {
        isHidden = !NebulaWinter.frost
        if isHidden || window == nil || !NebulaWinter.moving { stop() }
        setNeedsDisplay()
    }
    // The device compositor caches this drawing until size, theme or layout
    // direction changes. A tap animates separate tiny layers, never this canvas.
    private var frostTint: UIColor {
        let c = color.resolvedColor(with: traitCollection)
        var r: CGFloat = 0, g: CGFloat = 0, b: CGFloat = 0, a: CGFloat = 0
        guard c.getRed(&r, green: &g, blue: &b, alpha: &a) else { return c }
        let lit = traitCollection.userInterfaceStyle == .dark
        let paper: CGFloat = lit ? 0.69 : 0.08
        let tint: CGFloat = lit ? 0.31 : 0.79
        return UIColor(red: min(1, paper + tint*r), green: min(1, paper + tint*g),
                       blue: min(1, paper + tint*b), alpha: 1)
    }
    public override func traitCollectionDidChange(_ previous: UITraitCollection?) {
        super.traitCollectionDidChange(previous)
        if previous?.userInterfaceStyle != traitCollection.userInterfaceStyle ||
            previous?.layoutDirection != traitCollection.layoutDirection {
            setNeedsDisplay()
        }
    }
    public override func draw(_ rect: CGRect) {
        let w = bounds.width, h = bounds.height
        guard w >= 70, h >= 30, NebulaWinter.frost else { return }
        let rtl = effectiveUserInterfaceLayoutDirection == .rightToLeft
        let radius = edgeRadius
        UIBezierPath(roundedRect: bounds.insetBy(dx: 0.5, dy: 0.5), cornerRadius: radius - 0.5).addClip()
        let opacity: [CGFloat] = [0.09, 0.17, 0.27, 0.38, 0.54, 0.75]
        let levels = opacity.map { _ in UIBezierPath() }
        func corner(top: Bool) {
            var seed: UInt32 = top ? 9846251 : 587293
            func next() -> CGFloat {
                seed = seed &* 1664525 &+ 1013904223
                return CGFloat(seed >> 8) / 16777216
            }
            func pt(_ u: CGFloat, _ v: CGFloat) -> CGPoint {
                CGPoint(x: top != rtl ? w-u : u, y: top ? v : h-v)
            }
            let reach: CGFloat = reactsToInput
                ? min(w * (top ? 0.22 : 0.15), top ? 52 : 32)
                : min(w * (top ? 0.29 : 0.18), top ? 76 : 40)
            // Keep the same crystal pattern as the input changes height.
            let patternHeight = reactsToInput ? CGFloat(72) : h
            let tail = min(patternHeight * (top ? 0.57 : 0.45), top ? 34 : 25)
            func dust(_ u: CGFloat, _ v: CGFloat, _ radius: CGFloat, _ tone: Int) {
                guard u <= reach, v <= tail, u <= 10 || v <= min(11,patternHeight*0.22) else { return }
                let p = pt(u,v)
                let circle = CGRect(x: p.x-radius, y: p.y-radius, width: radius*2, height: radius*2)
                levels[tone].append(UIBezierPath(ovalIn: circle))
            }
            func needle(_ u: CGFloat, _ v: CGFloat, _ a: CGFloat, _ b: CGFloat, _ size: CGFloat, _ tone: Int) {
                let d = hypot(a,b)
                guard d >= 0.2 else { return }
                let px = -b*size/d, py = a*size/d
                let p = levels[tone]
                p.move(to: pt(u+px,v+py))
                p.addLine(to: pt(u+a,v+b))
                p.addLine(to: pt(u-px,v-py))
                p.close()
            }
            let r = min(radius,min(reach,tail))
            let total = (top ? 66 : 34) + Int(reach * (top ? 1.6 : 1.04))
            for i in 0..<total {
                let zone = next(), t = next(), depth = next()*next()
                let u: CGFloat, v: CGFloat
                var power: CGFloat
                if zone < 0.45 {
                    let a = 1.571*t
                    let ray = r - 1 - depth*min(9.5,r*0.67)
                    u = r - cos(a)*ray
                    v = r - sin(a)*ray
                    power = 0.94 - depth*0.74
                } else if zone < 0.86 {
                    let slide = t*t
                    u = r + (reach-r)*slide
                    v = 0.8 + depth*(0.98-slide*0.59)*min(10,h*0.21)
                    power = (1-slide*0.95)*(0.66-depth*0.52)
                } else {
                    u = 0.8 + depth*7.7
                    v = r + (tail-r)*t
                    power = (1-t*0.9)*(0.72-depth*0.49)
                }
                if !top { power *= 0.77 }
                let band = min(5,Int(power*(2.5+next()*4)))
                dust(u,v,0.17+next()*0.39,band)
                if i.isMultiple(of: 5), v<10.5, u<reach-2 {
                    let angle = next() * CGFloat.pi
                    let length = 1.6 + next() * (top ? 5.4 : 3.3)
                    let dx = cos(angle)*length
                    var dy = sin(angle)*length
                    if u+dx > 10 && v+dy > h*0.22 { dy = min(dy,h*0.22-v) }
                    needle(u,v,dx,dy,0.17,min(3,band))
                    needle(u,v,-dx*0.7,-dy*0.7,0.13,min(2,band))
                    if band >= 2 { needle(u+dx*0.44,v+dy*0.44,(dx-dy)*0.31,(dy+dx)*0.31,0.13,1) }
                }
            }
            let points = top ? 8 : 4
            for i in 0..<points {
                let t = (CGFloat(i)+next()*0.6)/CGFloat(points)
                let u = r*0.58+t*(reach-r*0.64)
                var v = 1.4+next()*min(5.2,h*0.1)
                if u<r { v += max(0, r-sqrt(max(0,r*r-(r-u)*(r-u)))) }
                let band = Int((top ? 5.0 : 4.0)*(1-t*0.84))
                let size = (1.04+next()*2.2)*(1.12-0.53*t)
                for k in 0..<4 {
                    let angle = CGFloat(k)*1.5708 + (0.14+0.27*t)
                    let len = size*(k.isMultiple(of: 2) ? 1.24 : 0.89)
                    needle(u,v,cos(angle)*len,sin(angle)*len,0.31,band)
                }
                dust(u,v,0.56,min(5,band+1))
            }
        }
        corner(top: true)
        corner(top: false)
        // Mirror the same paths in local coordinates. No screen/inset math or
        // second watcher: both rims melt and regrow with the one mask in RTL too.
        if reactsToInput {
            var mirror = CGAffineTransform(a: -1, b: 0, c: 0, d: 1, tx: w, ty: 0)
            for path in levels {
                if let reflected = path.cgPath.copy(using: &mirror) {
                    path.append(UIBezierPath(cgPath: reflected))
                }
            }
        }
        let tint = frostTint
        if reactsToInput {
            // Trace the actual expanding input perimeter, including the straight
            // sections between the four corner branches on a reply or long draft.
            let rim = UIBezierPath(roundedRect: bounds.insetBy(dx: 1, dy: 1), cornerRadius: max(0, radius - 1))
            rim.lineWidth = 0.85
            tint.withAlphaComponent(0.24).setStroke()
            rim.stroke()
            func fringe(_ length: CGFloat, horizontal: Bool) {
                var seed: UInt32 = horizontal ? 12567 : 6079
                var t = radius
                while t < length - radius {
                    seed = seed &* 1664525 &+ 1013904223
                    let depth = CGFloat(seed % 45) / 10 + 1
                    let r = CGFloat((seed >> 8) % 10 + 4) / 16
                    for side in [depth, (horizontal ? h : w) - depth] {
                        let point = horizontal ? CGPoint(x: t, y: side) : CGPoint(x: side, y: t)
                        levels[Int(seed % 3)].append(UIBezierPath(ovalIn: CGRect(x: point.x-r, y: point.y-r, width: 2*r, height: 2*r)))
                    }
                    t += CGFloat((seed >> 12) % 4) + 1.5
                }
            }
            fringe(w, horizontal: true)
            fringe(h, horizontal: false)
        }
        for (i,p) in levels.enumerated() {
            tint.withAlphaComponent(opacity[i] * (reactsToInput ? 0.86 : 1)).setFill()
            p.fill()
        }
    }

    @objc public func focusPulse() {
        if CACurrentMediaTime() - shown > 0.32 { pulse() }
    }
    @objc public func pulse() {
        let now = CACurrentMediaTime()
        guard window != nil, !isHidden, NebulaWinter.moving, bounds.width >= 70,
              bounds.height >= 16, now - last > 0.36 else { return }
        last = now
        if flakes.isEmpty {
            for _ in 0..<8 {
                let flake = CAShapeLayer()
                flake.opacity = 0
                flake.path = UIBezierPath(ovalIn: CGRect(x: -1.25, y: -1.25, width: 2.5, height: 2.5)).cgPath
                layer.addSublayer(flake)
                flakes.append(flake)
            }
        }
        for (i, flake) in flakes.enumerated() {
            flake.fillColor = frostTint.cgColor
            // The frost stays on the corners. The tap effect falls from the top
            // in staggered columns; it does not spray inwards or reverse in RTL.
            let column = (i * 5 + 2) % flakes.count
            let inset = min(18, bounds.width * 0.14)
            let x = inset + (bounds.width - 2 * inset) * (CGFloat(column) + 0.5) / CGFloat(flakes.count)
            let drift = CGFloat(i % 3 - 1) * 2.25
            let path = UIBezierPath()
            path.move(to: CGPoint(x: x, y: 1.5))
            path.addQuadCurve(to: CGPoint(x: x + drift, y: bounds.height - 3),
                              controlPoint: CGPoint(x: x - drift, y: bounds.height * 0.44))
            let movement = CAKeyframeAnimation(keyPath: "position")
            movement.path = path.cgPath
            let fade = CAKeyframeAnimation(keyPath: "opacity")
            fade.values = [0, 0.95, 0.80, 0]
            let group = CAAnimationGroup()
            group.beginTime = flake.convertTime(now, from: nil) + 0.018 * Double(i)
            group.duration = 0.62 + 0.055 * Double(i % 4)
            movement.duration = group.duration
            fade.duration = group.duration
            group.animations = [movement,fade]
            flake.add(group, forKey: "tap")
        }
    }
}

/// Local-only input sample. It cannot send, save or restore a draft.
public final class NebulaWinterPreview: UIView {
    private var snow: NebulaWinterSnow?
    private let wallpaper: UIView?
    private let field = UITextField()
    private let action = UIButton(type: .system)
    private let rim: NebulaWinterEdge
    private let russian: Bool
    private var demo: Timer?
    private var demoStep = 0
    private var example: String { russian ? "Зимний NebulaGram" : "Winter NebulaGram" }
    public init(accent: UIColor, surface: UIColor, russian: Bool, wallpaper: UIView? = nil) {
        self.rim = NebulaWinterEdge(color: accent)
        self.russian = russian
        self.wallpaper = wallpaper
        super.init(frame: .zero)
        layer.cornerRadius = 18
        clipsToBounds = true
        backgroundColor = surface
        if let wallpaper {
            wallpaper.frame = bounds
            wallpaper.autoresizingMask = [.flexibleWidth, .flexibleHeight]
            wallpaper.isUserInteractionEnabled = false
            wallpaper.accessibilityElementsHidden = true
            addSubview(wallpaper)
        }
        let plate = UIView()
        plate.backgroundColor = surface
        plate.layer.cornerRadius = 21
        plate.layer.borderWidth = 1
        plate.layer.borderColor = accent.withAlphaComponent(0.32).cgColor
        field.placeholder = russian ? "Сообщение" : "Message"
        field.accessibilityLabel = russian ? "Пробное сообщение" : "Sample message"
        field.font = .systemFont(ofSize: 15)
        field.returnKeyType = .done
        field.autocorrectionType = .no
        field.addTarget(self, action: #selector(inputChanged), for: [.editingChanged, .editingDidBegin])
        field.addTarget(self, action: #selector(clearSample), for: .editingDidEndOnExit)
        field.translatesAutoresizingMaskIntoConstraints = false
        plate.addSubview(field)
        rim.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        rim.frame = plate.bounds
        plate.addSubview(rim)
        action.layer.cornerRadius = 21
        action.backgroundColor = surface
        action.setTitleColor(accent, for: .normal)
        action.titleLabel?.font = .systemFont(ofSize: 14, weight: .semibold)
        action.addTarget(self, action: #selector(tapped), for: .touchUpInside)
        NebulaWinterEdge.decorate(action, color: accent)
        let buttons = UIStackView(arrangedSubviews: [plate, action])
        buttons.spacing = 8
        buttons.translatesAutoresizingMaskIntoConstraints = false
        addSubview(buttons)
        NSLayoutConstraint.activate([
            buttons.leadingAnchor.constraint(equalTo: leadingAnchor, constant: 10),
            buttons.trailingAnchor.constraint(equalTo: trailingAnchor, constant: -10),
            buttons.heightAnchor.constraint(equalToConstant: 48),
            buttons.centerYAnchor.constraint(equalTo: centerYAnchor),
            action.widthAnchor.constraint(equalToConstant: 86),
            field.leadingAnchor.constraint(equalTo: plate.leadingAnchor, constant: 13),
            field.trailingAnchor.constraint(equalTo: plate.trailingAnchor, constant: -13),
            field.topAnchor.constraint(equalTo: plate.topAnchor),
            field.bottomAnchor.constraint(equalTo: plate.bottomAnchor)
        ])
        field.setContentCompressionResistancePriority(.defaultLow, for: .horizontal)
        updateSample()
    }
    private func updateSample() {
        let length = field.text?.utf16.count ?? 0
        rim.setInputLength(length)
        action.setTitle(length == 0 ? (russian ? "Пример" : "Demo") : (russian ? "Стереть" : "Clear"), for: .normal)
    }
    @objc private func inputChanged() {
        demo?.invalidate()
        demo = nil
        updateSample()
    }
    @objc private func clearSample() {
        field.text = ""
        inputChanged()
    }
    @objc private func tapped() {
        if demo != nil || field.hasText { clearSample(); return }
        field.resignFirstResponder()
        guard NebulaWinter.moving else { field.text = example; updateSample(); return }
        demoStep = 0
        demo = Timer.scheduledTimer(timeInterval: 0.105, target: self, selector: #selector(advanceDemo), userInfo: nil, repeats: true)
    }
    @objc private func advanceDemo() {
        demoStep += 1
        guard window != nil, NebulaWinter.moving, demoStep <= example.count + 8 else { clearSample(); return }
        field.text = String(example.prefix(demoStep))
        updateSample()
    }
    public required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }
    public override func didMoveToWindow() {
        super.didMoveToWindow()
        if window == nil { clearSample() }
        snow?.removeFromSuperlayer()
        snow = nil
        if window != nil {
            let effect = NebulaWinterSnow(bounds: bounds, sample: true)
            if let wallpaper {
                layer.insertSublayer(effect, above: wallpaper.layer)
            } else {
                layer.insertSublayer(effect, at: 0)
            }
            snow = effect
        }
    }
    public override func layoutSubviews() {
        super.layoutSubviews()
        snow?.frame = bounds
        snow?.emitterPosition = CGPoint(x: bounds.midX, y: 0)
        snow?.emitterSize = CGSize(width: bounds.width, height: 1)
    }
}
