import UIKit

// Only carry recent geometry from the initiating avatar, never an image.
public enum NebulaProfileOrigin {
    private struct Origin {
        let peer: Int64
        let window: ObjectIdentifier
        let bounds: CGRect
        let time: CFTimeInterval
    }

    private static var pending: Origin?

    public static func capture(_ id: Int64, view: UIView) {
        pending = nil
        guard let window = view.window, !view.isHidden, !UIAccessibility.isReduceMotionEnabled else { return }
        let bounds = view.convert(view.bounds, to: window)
        guard !bounds.isEmpty, !bounds.isNull, !bounds.isInfinite else { return }
        pending = Origin(peer: id, window: ObjectIdentifier(window), bounds: bounds, time: CACurrentMediaTime())
    }

    @discardableResult
    public static func reveal(_ id: Int64, in view: UIView, allowFallback: Bool) -> Bool {
        guard !UIAccessibility.isReduceMotionEnabled else {
            pending = nil
            return true
        }
        guard let window = view.window, let container = view.superview, !view.isHidden,
              view.bounds.width > 0, view.bounds.height > 0 else { return false }

        var startScale: CGFloat = 0.94
        var offset = CGSize.zero
        var hasSource = false
        if let source = pending, source.peer == id {
            pending = nil
            if !allowFallback, source.window == ObjectIdentifier(window), CACurrentMediaTime() - source.time < 1.6 {
                // Both points are in the destination's parent even during a navigation transition.
                let origin = container.convert(source.bounds, from: window)
                let destination = view.convert(view.bounds, to: container)
                if !origin.isEmpty, !origin.isInfinite, !destination.isEmpty, !destination.isInfinite {
                    hasSource = true
                    startScale = max(0.55, min(0.94, origin.width / destination.width))
                    // An avatar can sit under Telegram's scrolling/expanded clip. Keep the
                    // reveal on the avatar instead of translating a whole controller into it.
                    let limit = min(16.0, destination.width * 0.15)
                    offset = CGSize(
                        width: max(-limit, min(limit, origin.midX - destination.midX)),
                        height: max(-limit, min(limit, origin.midY - destination.midY))
                    )
                }
            }
        }
        guard hasSource || allowFallback else { return false }

        let duration = hasSource ? 0.28 : 0.20
        let move = CABasicAnimation(keyPath: "position")
        move.isAdditive = true
        move.fromValue = CGPoint(x: offset.width, y: offset.height)
        move.toValue = CGPoint.zero
        let scale = CABasicAnimation(keyPath: "transform.scale")
        scale.isAdditive = true
        scale.fromValue = startScale - 1.0
        scale.toValue = 0.0
        let group = CAAnimationGroup()
        for animation in [move, scale] { animation.duration = duration }
        group.animations = [move, scale]
        group.duration = duration
        group.timingFunction = CAMediaTimingFunction(controlPoints: 0.2, 0.8, 0.25, 1)
        view.layer.add(group, forKey: "nebulaProfileAvatarReveal")
        return true
    }
}
