import UIKit
import NebulaSettingsContract

public protocol NebulaProfileDestination: AnyObject {
    var nebulaProfileOrigin: NebulaProfileOrigin? { get set }
}

public protocol NebulaSenderNameAnchor: AnyObject {
    func nebulaNameOrigin(owner: AnyObject) -> NebulaProfileOrigin?
}

// Retained only by the profile that was opened. Resolve geometry again for
// interactive dismissal, since the originating message can move or be reused.
public final class NebulaProfileOrigin {
    public static var enabled: Bool {
        NebulaSettingsStore.shared.profileFromAvatar && !UIAccessibility.isReduceMotionEnabled
    }

    public private(set) weak var owner: AnyObject?
    private weak var view: UIView?
    private let bounds: (UIView) -> CGRect?

    public init?(owner: AnyObject, view: UIView?, bounds: @escaping (UIView) -> CGRect? = { $0.bounds }) {
        guard Self.enabled, let view, let rect = bounds(view), !rect.isEmpty else { return nil }
        self.owner = owner
        self.view = view
        self.bounds = bounds
    }

    public func frame(in host: UIView) -> CGRect? {
        guard Self.enabled, let view, view.isDescendant(of: host), let rect = bounds(view) else { return nil }
        var ancestor: UIView? = view
        while let current = ancestor, current !== host {
            if current.isHidden || current.alpha < 0.01 { return nil }
            ancestor = current.superview
        }
        let frame = view.convert(rect, to: host)
        guard !frame.isEmpty, frame.minX.isFinite, frame.minY.isFinite, frame.maxX.isFinite, frame.maxY.isFinite, host.bounds.intersects(frame) else { return nil }
        return frame
    }
}
