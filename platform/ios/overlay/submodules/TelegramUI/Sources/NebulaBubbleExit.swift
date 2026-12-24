import UIKit

/// Animate only the live message's own layer. CoreList owns its departing row host,
/// scroll position and lifetime. No snapshot, duplicate view, or model-layer change.
enum NebulaBubbleExit {
    // ListViewImpl reads this override; CoreList instead uses its own 0.4 s spring.
    static let listDuration: Double = 0.30

    static func play(on view: UIView, contentFrame: CGRect, collapsing: Bool, bin: Bool = false) {
        guard !UIAccessibility.isReduceMotionEnabled, UIView.areAnimationsEnabled,
              view.window?.windowScene?.activationState == .foregroundActive,
              !view.isHidden, view.alpha > 0.01,
              !contentFrame.isEmpty, contentFrame.midX.isFinite, contentFrame.midY.isFinite else { return }
        let layer = view.layer
        let opacity = layer.opacity
        let fade = CAKeyframeAnimation(keyPath: "opacity")
        fade.values = [opacity, opacity * (collapsing ? 0.95 : 0.56), Float(0)]
        fade.keyTimes = collapsing ? [0, 0.55, 1] : [0, 0.36, 1]
        fade.timingFunctions = [CAMediaTimingFunction(name: .easeIn), CAMediaTimingFunction(name: .easeOut)]
        fade.duration = collapsing ? 0.24 : 0.26
        fade.fillMode = .forwards
        var animations: [CAAnimation] = [fade]
        if bin, let window = view.window {
            let target = CGPoint(x: window.bounds.midX, y: window.bounds.maxY - window.safeAreaInsets.bottom - 66)
            let local = view.convert(target, from: window)
            let pivot = CGPoint(x: layer.bounds.minX + layer.bounds.width * layer.anchorPoint.x,
                                y: layer.bounds.minY + layer.bounds.height * layer.anchorPoint.y)
            var end = CATransform3DTranslate(layer.transform, local.x - pivot.x, local.y - pivot.y, 0)
            end = CATransform3DRotate(end, -0.32, 0, 0, 1)
            end = CATransform3DScale(end, 0.06, 0.06, 1)
            end = CATransform3DTranslate(end, pivot.x - contentFrame.midX, pivot.y - contentFrame.midY, 0)
            let flight = CABasicAnimation(keyPath: "transform")
            flight.fromValue = NSValue(caTransform3D: layer.transform)
            flight.toValue = NSValue(caTransform3D: end)
            flight.duration = 0.27
            flight.fillMode = .forwards
            flight.timingFunction = CAMediaTimingFunction(name: .easeIn)
            fade.duration = flight.duration
            fade.values = [opacity, opacity, Float(0)]
            fade.keyTimes = [0, 0.86, 1]
            animations.append(flight)
            if !window.subviews.contains(where: { $0.accessibilityIdentifier == "nebula.bin" }) {
                let badge = UILabel()
                badge.accessibilityIdentifier = "nebula.bin"
                badge.backgroundColor = UIColor.black.withAlphaComponent(0.8)
                badge.textColor = .white
                badge.textAlignment = .center
                badge.font = .systemFont(ofSize: 16, weight: .medium)
                badge.text = "🗑️"
                badge.bounds.size = CGSize(width: 44, height: 44)
                badge.center = target
                badge.layer.cornerRadius = 22
                badge.clipsToBounds = true
                window.addSubview(badge)
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.27) {
                    badge.text = Locale.preferredLanguages.first?.hasPrefix("ru") == true ? "Сообщение удалено" : "Message deleted"
                    UIView.animate(withDuration: 0.18) { badge.bounds.size.width = 208 }
                    UIView.animate(withDuration: 0.2, delay: 1.0, options: [], animations: { badge.alpha = 0 }, completion: { _ in badge.removeFromSuperview() })
                }
            }
        } else if collapsing {
            let frame = layer.bounds
            let dx = contentFrame.midX - (frame.minX + frame.width * layer.anchorPoint.x)
            let dy = contentFrame.midY - (frame.minY + frame.height * layer.anchorPoint.y)
            let scale: CGFloat = 0.06
            // Shift in local coordinates so the visual bubble center stays fixed
            // even in flipped chat lists. Do not change anchorPoint or position.
            let shifted = CATransform3DTranslate(layer.transform, dx * (1 - scale), dy * (1 - scale), 0)
            let shrink = CABasicAnimation(keyPath: "transform")
            shrink.fromValue = NSValue(caTransform3D: layer.transform)
            shrink.toValue = NSValue(caTransform3D: CATransform3DScale(shifted, scale, scale, 1))
            shrink.timingFunction = CAMediaTimingFunction(controlPoints: 0.4, 0, 0.75, 0.5)
            shrink.duration = fade.duration
            shrink.fillMode = .forwards
            animations.append(shrink)
        }
        let group = CAAnimationGroup()
        group.animations = animations
        // The visible motion fits in ListView's 0.30 s slot. Hold its transparent
        // final frame through CoreList's independent, slightly longer host fade.
        // The animation then expires by itself, even if a transaction is interrupted.
        group.duration = 0.55
        layer.add(group, forKey: "nebula.messageExit")
    }
}
