import UIKit

// The two controllers live in different modules. Only carry geometry across the push.
public enum NebulaProfileOrigin {
    private static var pending: (Int64, CGRect, CFTimeInterval)?

    public static func capture(_ id: Int64, view: UIView) {
        guard view.window != nil, !UIAccessibility.isReduceMotionEnabled else { return }
        pending = (id, view.convert(view.bounds, to: nil), CACurrentMediaTime())
    }

    public static func reveal(_ id: Int64, in view: UIView) {
        guard let (source, rect, time) = pending, source == id else { return }
        pending = nil
        guard CACurrentMediaTime() - time < 1.2, !UIAccessibility.isReduceMotionEnabled,
              view.bounds.width > 0, view.bounds.height > 0, rect.width > 0 else { return }
        let offset = CABasicAnimation(keyPath: "transform.translation")
        offset.fromValue = NSValue(cgSize: CGSize(width: rect.midX - view.bounds.midX, height: rect.midY - view.bounds.midY))
        offset.toValue = NSValue(cgSize: .zero)
        let expand = CABasicAnimation(keyPath: "transform.scale")
        expand.fromValue = min(0.35, max(0.08, rect.width / view.bounds.width))
        expand.toValue = 1.0
        let radius = CABasicAnimation(keyPath: "cornerRadius")
        radius.fromValue = view.bounds.width * 0.48
        radius.toValue = view.layer.cornerRadius
        let group = CAAnimationGroup()
        for part in [offset, expand, radius] { part.duration = 0.38 }
        group.animations = [offset, expand, radius]
        group.duration = 0.38
        group.timingFunction = CAMediaTimingFunction(controlPoints: 0.2, 0.8, 0.25, 1)
        let clip = view.clipsToBounds
        view.clipsToBounds = true
        CATransaction.begin()
        CATransaction.setCompletionBlock { [weak view] in view?.clipsToBounds = clip }
        view.layer.add(group, forKey: "nebulaProfileReveal")
        CATransaction.commit()
    }
}
