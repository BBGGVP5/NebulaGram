import UIKit
import NebulaSettingsContract

final class NebulaMaterialSlider: UISlider {
    private let expressive = NebulaExpressive.enabled
    private let bubble = UILabel()
    private var lastNumber: Int?

    override init(frame: CGRect) {
        super.init(frame: frame)
        guard expressive else { return }
        let accent = NebulaExpressive.accent(tintColor ?? .systemBlue, dark: traitCollection.userInterfaceStyle == .dark)
        minimumTrackTintColor = accent
        maximumTrackTintColor = accent.withAlphaComponent(0.18)
        let handle = UIGraphicsImageRenderer(size: CGSize(width: 20, height: 36)).image { _ in
            accent.setFill()
            UIBezierPath(roundedRect: CGRect(x: 7, y: 1, width: 6, height: 34), cornerRadius: 3).fill()
        }
        setThumbImage(handle, for: .normal)
        setThumbImage(handle, for: .highlighted)
        bubble.font = .monospacedDigitSystemFont(ofSize: 14, weight: .semibold)
        bubble.textAlignment = .center
        bubble.textColor = NebulaExpressive.ink(accent)
        bubble.backgroundColor = accent
        bubble.layer.cornerRadius = 16
        bubble.clipsToBounds = true
        bubble.isUserInteractionEnabled = false
        bubble.alpha = 0
        addTarget(self, action: #selector(start), for: .touchDown)
        addTarget(self, action: #selector(updateNumber), for: .valueChanged)
        addTarget(self, action: #selector(stop), for: [.touchCancel, .touchUpInside, .touchUpOutside])
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }

    override func trackRect(forBounds bounds: CGRect) -> CGRect {
        var rect = super.trackRect(forBounds: bounds)
        if expressive { rect.origin.y = bounds.midY - 6; rect.size.height = 12 }
        return rect
    }

    @objc private func start() {
        guard let window else { return }
        window.addSubview(bubble)
        bubble.bounds = CGRect(x: 0, y: 0, width: 56, height: 32)
        updateNumber()
        bubble.transform = CGAffineTransform(scaleX: 0.6, y: 0.6)
        UIView.animate(withDuration: UIAccessibility.isReduceMotionEnabled ? 0 : 0.36, delay: 0,
            usingSpringWithDamping: 0.73, initialSpringVelocity: 0.5, options: [.beginFromCurrentState, .allowUserInteraction], animations: {
                self.bubble.transform = .identity
                self.bubble.alpha = 1
            })
    }

    @objc private func updateNumber() {
        guard let window, bubble.superview != nil else { return }
        let rect = thumbRect(forBounds: bounds, trackRect: trackRect(forBounds: bounds), value: value)
        let anchor = convert(CGPoint(x: rect.midX, y: rect.minY - 24), to: window)
        bubble.center = CGPoint(x: min(window.bounds.width - 30, max(30, anchor.x)), y: max(window.safeAreaInsets.top + 16, anchor.y))
        let number = Int(value.rounded())
        if number != lastNumber { bubble.text = String(number); lastNumber = number }
    }

    @objc private func stop() {
        bubble.removeFromSuperview()
        bubble.alpha = 0
    }

    override func didMoveToWindow() {
        super.didMoveToWindow()
        if window == nil { stop() }
    }
}
