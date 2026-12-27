import UIKit

public func nebulaBubbleColor(_ rgb: Int) -> UIColor {
    return UIColor(red: CGFloat((rgb >> 16) & 255) / 255, green: CGFloat((rgb >> 8) & 255) / 255,
                   blue: CGFloat(rgb & 255) / 255, alpha: 1)
}

/// Work on Telegram's tiny stretchable mask, never on a full-size message or the wallpaper.
/// Removing the intersection of shifted masks gives an inner stroke, including concave tails.
public func nebulaBubbleStroke(mask: UIImage, color: UIColor, width: CGFloat) -> UIImage? {
    guard let shape = mask.cgImage, width > 0 else { return nil }
    let rect = CGRect(origin: .zero, size: mask.size)
    let format = UIGraphicsImageRendererFormat()
    format.opaque = false
    format.scale = mask.scale
    let stroke = UIGraphicsImageRenderer(size: mask.size, format: format).image { renderer in
        let ctx = renderer.cgContext
        ctx.translateBy(x: 0, y: rect.height)
        ctx.scaleBy(x: 1, y: -1)
        ctx.saveGState()
        ctx.clip(to: rect, mask: shape)
        ctx.setFillColor(color.cgColor)
        ctx.fill(rect)
        ctx.restoreGState()
        for index in 0 ..< 16 {
            let angle = CGFloat(index) * .pi / 8
            ctx.clip(to: rect.offsetBy(dx: width * cos(angle), dy: width * sin(angle)), mask: shape)
        }
        ctx.clear(rect)
    }
    return stroke.resizableImage(withCapInsets: mask.capInsets, resizingMode: .stretch)
}

/// Avoid white ink on a white button in imported themes. Keep the theme's colours when readable.
public func nebulaReadableInk(_ ink: UIColor, on surface: UIColor) -> UIColor {
    func luminance(_ color: UIColor) -> CGFloat? {
        var r: CGFloat = 0, g: CGFloat = 0, b: CGFloat = 0, a: CGFloat = 0
        guard color.getRed(&r, green: &g, blue: &b, alpha: &a), a > 0 else { return nil }
        func linear(_ v: CGFloat) -> CGFloat {
            return v <= 0.04045 ? v / 12.92 : pow((v + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * linear(r) + 0.7152 * linear(g) + 0.0722 * linear(b) + 0.05
    }
    guard surface.cgColor.alpha > 0.6, let text = luminance(ink), let fill = luminance(surface),
          max(text, fill) < 3 * min(text, fill) else { return ink }
    return (fill * fill > 0.0525 ? UIColor.black : UIColor.white).withAlphaComponent(ink.cgColor.alpha)
}
