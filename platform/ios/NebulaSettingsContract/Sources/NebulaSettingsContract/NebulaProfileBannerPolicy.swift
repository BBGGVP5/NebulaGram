import Foundation
import CoreGraphics

/// Shared geometry for the native profile foreground and its regression checks.
public enum NebulaProfileBannerPolicy {
    public static func fadeFrame(width: CGFloat, bottom: CGFloat, protectedBottom: CGFloat, pixel: CGFloat) -> CGRect {
        guard width.isFinite, bottom.isFinite, protectedBottom.isFinite, pixel.isFinite,
              width > 0.0, bottom > 0.0 else { return .zero }
        let top = min(bottom, max(max(0.0, bottom - 148.0), protectedBottom))
        guard top < bottom else { return .zero }
        return CGRect(x: 0.0, y: top, width: width, height: bottom - top + max(0.0, min(1.0, pixel)))
    }

    /// Never reuse a previous avatar while its replacement is still loading.
    public static func matches(resource: String?, loaded: String?) -> Bool {
        guard let resource else { return false }
        return resource == loaded
    }

    public static func opacity(photoBanner: Bool, hasPhoto: Bool, editing: Bool) -> CGFloat {
        return photoBanner && hasPhoto && !editing ? 1.0 : 0.0
    }
}
