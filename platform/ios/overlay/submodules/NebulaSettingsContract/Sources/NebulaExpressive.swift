import Foundation

#if canImport(UIKit)
import UIKit

public enum NebulaExpressive {
    public static var enabled: Bool { NebulaSettingsStore.shared.expressive }
    private static let iosSectionsKey = "nebula.ios_sections"
    public static var iosSections: Bool {
        get { UserDefaults.standard.bool(forKey: iosSectionsKey) }
        set {
            guard newValue != iosSections else { return }
            UserDefaults.standard.set(newValue, forKey: iosSectionsKey)
            NebulaSettingsStore.shared.refreshPresentation()
        }
    }

    private static let wideProfileButtonsKey = "nebula.profile_wide_actions"
    public static var wideProfileButtons: Bool {
        get { UserDefaults.standard.bool(forKey: wideProfileButtonsKey) }
        set {
            guard newValue != wideProfileButtons else { return }
            UserDefaults.standard.set(newValue, forKey: wideProfileButtonsKey)
            NebulaSettingsStore.shared.refreshPresentation()
        }
    }

    private static let inlineUnreadKey = "nebula.ios_unread"
    public static var inlineUnread: Bool {
        get { UserDefaults.standard.object(forKey: inlineUnreadKey) as? Bool ?? true }
        set {
            guard newValue != inlineUnread else { return }
            UserDefaults.standard.set(newValue, forKey: inlineUnreadKey)
            NebulaSettingsStore.shared.refreshPresentation()
        }
    }

    private static let chatBackdropKey = "nebula.material_chat_backdrop"
    public static var chatBackdrop: Int {
        get {
            let value = UserDefaults.standard.object(forKey: chatBackdropKey) as? Int ?? 1
            return (0 ... 2).contains(value) ? value : 1
        }
        set {
            UserDefaults.standard.set(max(0, min(2, newValue)), forKey: chatBackdropKey)
            NebulaSettingsStore.shared.refreshPresentation()
        }
    }

    public static var vector: Bool { enabled && NebulaSettingsStore.shared.expressiveVectors }
    public static var lowMemory: Bool { NebulaSettingsStore.shared.expressiveLowMemory }
    public static var fast: Bool {
        NebulaSettingsStore.shared.expressiveFast && !lowMemory && !ProcessInfo.processInfo.isLowPowerModeEnabled && !UIAccessibility.isReduceMotionEnabled
    }

    private static let day: [UInt32] = [0, 0x275fa2, 0x9b3963, 0x246841, 0x6844a5, 0x146879, 0x7c4c28, 0x00664a, 0x8a4c02, 0x9e3740, 0x494e5c, 0x5058ab]
    private static let night: [UInt32] = [0, 0xa4caff, 0xffb1d0, 0x9fe5b4, 0xcfbaff, 0x65d5e8, 0xf0c499, 0x7ce3c1, 0xffc36b, 0xffacaa, 0xbdc6da, 0xb9bfff]
    private static func color(_ rgb: UInt32) -> UIColor {
        UIColor(red: CGFloat(rgb >> 16) / 255, green: CGFloat((rgb >> 8) & 255) / 255, blue: CGFloat(rgb & 255) / 255, alpha: 1)
    }
    public static func accent(_ base: UIColor, dark: Bool, index: Int? = nil) -> UIColor {
        let i = index ?? NebulaSettingsStore.shared.expressiveColor
        guard i > 0 && i < day.count else { return base }
        return color((dark ? night : day)[i])
    }
    public static func ink(_ background: UIColor) -> UIColor {
        var r: CGFloat = 0, g: CGFloat = 0, b: CGFloat = 0, a: CGFloat = 0
        guard background.getRed(&r, green: &g, blue: &b, alpha: &a) else { return .white }
        return r * 0.299 + g * 0.587 + b * 0.114 > 0.58 ? color(0x151923) : .white
    }
    public static func badgeColor(_ base: UIColor, dark: Bool) -> UIColor {
        let tone = accent(base, dark: dark)
        var r1: CGFloat = 0, g1: CGFloat = 0, b1: CGFloat = 0, a1: CGFloat = 1
        var r2: CGFloat = 0, g2: CGFloat = 0, b2: CGFloat = 0, a2: CGFloat = 1
        guard base.getRed(&r1, green: &g1, blue: &b1, alpha: &a1),
              tone.getRed(&r2, green: &g2, blue: &b2, alpha: &a2) else { return tone }
        let mr = r1 * 0.78 + r2 * 0.22
        let mg = g1 * 0.78 + g2 * 0.22
        let mb = b1 * 0.78 + b2 * 0.22
        return UIColor(red: mr * 0.49 + 0.51, green: mg * 0.49 + 0.51, blue: mb * 0.49 + 0.51, alpha: 1)
    }
    public static func badgePath(_ rect: CGRect) -> UIBezierPath {
        vector ? cookie(rect) : UIBezierPath(ovalIn: rect)
    }
    public static func cookie(_ rect: CGRect) -> UIBezierPath {
        let path = UIBezierPath()
        for i in 0 ..< 120 {
            let a = Double(i) * .pi / 60
            let r = min(rect.width, rect.height) * 0.5 * CGFloat(0.954 + 0.046 * cos(12 * a))
            let point = CGPoint(x: rect.midX + CGFloat(cos(a)) * r, y: rect.midY + CGFloat(sin(a)) * r)
            if i == 0 { path.move(to: point) } else { path.addLine(to: point) }
        }
        path.close()
        return path
    }

    private static let backgrounds: [[UInt32]] = [
        [0x6ab7fe, 0x64ded1, 0x71d594], [0xffc390, 0xff9972, 0xff8689],
        [0x8ddce3, 0x54a8f4, 0x6282ed], [0xffcf6a, 0xf78591, 0xa16fd4],
        [0x98d474, 0x44b99c, 0x387c85], [0xd6acfe, 0x9681f1, 0x728dec],
        [0x72cfbb, 0x48a3c2, 0x325282], [0xf8ddaa, 0xe7b788, 0xcd906a],
        [0xa1b6d2, 0x8f9ab6, 0x596685], [0xffa7d2, 0xef7799, 0x9d5699]
    ]
    public static func wallpaper(_ index: Int, dark: Bool) -> [CGColor] {
        guard backgrounds.indices.contains(index - 1) else { return [] }
        return backgrounds[index - 1].map { rgb in
            var r: CGFloat = 0, g: CGFloat = 0, b: CGFloat = 0, a: CGFloat = 0
            color(rgb).getRed(&r, green: &g, blue: &b, alpha: &a)
            let factor: CGFloat = dark ? 0.4 : 0.85
            let offset: CGFloat = dark ? 0.04 : 0.15
            return UIColor(red: r * factor + offset, green: g * factor + offset, blue: b * factor + offset, alpha: 1).cgColor
        }
    }
    /// Blend once into an opaque surface so scrolling content never shows through.
    public static func tabSurface(_ tone: UIColor, active: Bool, dark: Bool) -> UIColor {
        let surface: CGFloat = dark ? 0.125 : 0.985
        guard active else { return .clear }
        let strength: CGFloat = dark ? 0.30 : 0.19
        var r: CGFloat = 0, g: CGFloat = 0, b: CGFloat = 0, a: CGFloat = 0
        guard tone.getRed(&r, green: &g, blue: &b, alpha: &a) else {
            return UIColor(white: surface, alpha: 1.0)
        }
        let base = surface * (1.0 - strength)
        return UIColor(red: base + strength * r, green: base + strength * g, blue: base + strength * b, alpha: 1.0)
    }

    public static func styleTab(_ item: UIView, selected: UIView, active: Bool, edge: Bool, height: CGFloat, base: UIColor, dark: Bool) {
        if enabled {
            let tone = accent(base, dark: dark)
            item.layer.cornerRadius = edge || active ? height * 0.5 : 8
            item.backgroundColor = tabSurface(tone, active: active, dark: dark)
            selected.layer.cornerRadius = height * 0.5
            selected.backgroundColor = tabSurface(tone, active: true, dark: dark)
        } else if item.backgroundColor != nil {
            item.backgroundColor = nil
            selected.backgroundColor = nil
            item.layer.cornerRadius = 0
            selected.layer.cornerRadius = 0
        }
    }

    public static let symbols = ["", "🎁", "💎", "⭐", "🎁"]
}
#endif
