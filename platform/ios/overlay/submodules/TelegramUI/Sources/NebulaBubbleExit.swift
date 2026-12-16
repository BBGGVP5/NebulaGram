import UIKit

/// Animate only the live message's own layer. CoreList owns its departing row host,
/// scroll position and lifetime. No snapshot, duplicate view, or model-layer change.
enum NebulaBubbleExit {
    // ListViewImpl reads this override; CoreList instead uses its own 0.4 s spring.
    static let listDuration: Double = 0.30

    static func play(on view: UIView, contentFrame: CGRect, collapsing: Bool) {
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
        if collapsing {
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
