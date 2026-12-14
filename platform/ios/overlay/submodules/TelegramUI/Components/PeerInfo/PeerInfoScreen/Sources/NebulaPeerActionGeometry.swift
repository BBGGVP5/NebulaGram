import Foundation

/// Match Telegram's newer ProfileActionButtonsView without changing the rectangular style.
struct NebulaPeerActionGeometry {
    static let diameter: CGFloat = 54.0
    static let glassHeight: CGFloat = 80.0
    static let legacyHeight: CGFloat = 58.0

    let inset: CGFloat
    let gap: CGFloat
    let slot: CGFloat

    /// The caller already removed the asymmetric side strips. Only the remaining
    /// safe inset is needed here, not the width of the same strip a second time.
    init(width: CGFloat, count: Int, margin: CGFloat, safe: CGFloat, glass: Bool) {
        let slots = CGFloat(max(1, count))
        let gaps = slots - 1.0
        let inset: CGFloat
        let gap: CGFloat
        if glass {
            // Reserve a 44pt circle plus 1pt on each side before yielding margin.
            let spaceForMargins = max(0.0, width - 46.0 * slots - 2.0 * gaps)
            inset = max(safe, min(margin, spaceForMargins * 0.5))
            // A five-action row at 320pt still fits five 54pt circles.
            let spaceForGaps = width - inset * 2.0 - (Self.diameter + 2.0) * slots
            gap = min(8.0, max(2.0, spaceForGaps / max(1.0, gaps)))
        } else {
            inset = margin
            gap = 8.0
        }
        self.inset = inset
        self.gap = gap
        self.slot = max(0.0, width - 2.0 * inset - gaps * gap) / slots
    }

    static func circle(slot: CGFloat, titleY: CGFloat) -> CGFloat {
        return max(0.0, min(diameter, min(slot - 2.0, titleY - 3.0)))
    }
}
