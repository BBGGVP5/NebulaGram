import UIKit

/// The preview uses the same GlassBackgroundView as chat surfaces.
struct NebulaGlassMaterialState: Equatable {
    let style: Int
    let meshLens: Bool
    let opacity: CGFloat
    let tint: Int
    let blur: Int
    let color: UIColor
    let dark: Bool
    let reduced: Bool
    let opaque: Bool
    let animated: Bool

    func apply(to view: UIVisualEffectView) {
        let fill = color.withAlphaComponent(CGFloat(tint) / 100 * opacity)
        view.contentView.backgroundColor = opaque ? color : .clear
        view.overrideUserInterfaceStyle = dark ? .dark : .light
        if opaque { view.effect = nil; return }
        if meshLens {
            // LegacyGlassView already samples and blurs the backdrop.
            view.effect = nil
            view.contentView.backgroundColor = fill
            return
        }
        if #available(iOS 26.0, *), style == 1 && !reduced {
            let effect = UIGlassEffect(style: .regular)
            // Let UIKit composite the tint with its lens and specular highlights.
            effect.tintColor = fill
            effect.isInteractive = animated
            view.effect = effect
        } else {
            view.contentView.backgroundColor = fill
            let material: UIBlurEffect.Style
            if reduced || blur >= 75 { material = .systemThickMaterial }
            else if blur >= 35 { material = .systemMaterial }
            else if blur >= 15 { material = .systemThinMaterial }
            else { material = .systemUltraThinMaterial }
            view.effect = UIBlurEffect(style: material)
        }
    }
}
