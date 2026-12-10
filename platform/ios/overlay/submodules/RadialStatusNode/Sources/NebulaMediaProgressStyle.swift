import Foundation
import UIKit

public enum NebulaMediaProgressStyle: String, CaseIterable {
    case telegram
    case expressive
    case segments
    case orbit
    case wave

    private static let preferenceKey = "app.nebulagram.mediaProgressStyle"
    private static let shapes: [(CGFloat, CGFloat)] = [(4.0, 0.13), (2.0, 0.11), (7.0, 0.09)]

    public static var current: Self {
        get {
            UserDefaults.standard.string(forKey: preferenceKey).flatMap { Self(rawValue: $0) } ?? .telegram
        }
        set {
            UserDefaults.standard.set(newValue.rawValue, forKey: preferenceKey)
        }
    }

    public func title(russian: Bool) -> String {
        switch self {
        case .telegram: return "Telegram"
        case .expressive: return "Expressive"
        case .segments: return russian ? "Сегменты" : "Segments"
        case .orbit: return russian ? "Орбита" : "Orbit"
        case .wave: return russian ? "Волна" : "Wave"
        }
    }

    /// The caller sets its native stroke color, including transition opacity and blend mode.
    public func draw(in context: CGContext, center: CGPoint, radius: CGFloat, lineWidth: CGFloat,
                     progress: CGFloat, startAngle: CGFloat, motion: CGFloat) {
        guard radius > 0.0 else { return }
        let circle = CGFloat.pi * 2.0
        let share = min(1.0, max(0.0, progress))
        context.saveGState()
        defer { context.restoreGState() }
        context.setLineWidth(lineWidth)
        context.setLineCap(.round)
        context.setLineJoin(.round)

        func arc(_ start: CGFloat, _ length: CGFloat, radius: CGFloat) {
            guard length > 0.0 else { return }
            if length >= circle {
                context.addEllipse(in: CGRect(x: center.x - radius, y: center.y - radius, width: radius * 2.0, height: radius * 2.0))
            } else {
                context.addArc(center: center, radius: radius, startAngle: start, endAngle: start + length, clockwise: false)
            }
            context.strokePath()
        }

        switch self {
        case .telegram:
            arc(startAngle, max(circle * 0.012, circle * share), radius: radius)
        case .segments:
            let step = circle / 12.0
            let length = step * 0.57
            for segment in 0 ..< 12 {
                let angle = startAngle + CGFloat(segment) * step
                context.setAlpha(0.23)
                arc(angle, length, radius: radius)
                context.setAlpha(1.0)
                arc(angle, length * min(1.0, max(0.0, share * 12.0 - CGFloat(segment))), radius: radius)
            }
        case .orbit:
            let satelliteRadius = radius * 0.63
            context.setAlpha(0.23)
            arc(startAngle, circle, radius: satelliteRadius)
            context.setAlpha(1.0)
            arc(startAngle, circle * share, radius: radius)
            let end = startAngle + circle * share
            let satellite = CGPoint(x: center.x + cos(end) * satelliteRadius, y: center.y + sin(end) * satelliteRadius)
            let dot = max(0.8, lineWidth * 0.45)
            context.setLineWidth(lineWidth * 0.7)
            context.strokeEllipse(in: CGRect(x: satellite.x - dot, y: satellite.y - dot, width: dot * 2.0, height: dot * 2.0))
        case .expressive, .wave:
            let position = max(0.0, motion).truncatingRemainder(dividingBy: CGFloat(Self.shapes.count))
            let index = Int(position)
            let t = position - CGFloat(index)
            let mix = t * t * (3.0 - 2.0 * t)
            let first = Self.shapes[index]
            let second = Self.shapes[(index + 1) % Self.shapes.count]

            func outline(_ length: CGFloat) {
                let samples = max(4, Int(64.0 * length))
                for sample in 0 ... samples {
                    let angle = startAngle + circle * length * CGFloat(sample) / CGFloat(samples)
                    let position = angle - motion * 0.7
                    let r: CGFloat
                    if self == .wave {
                        r = (1.0 + 0.075 * cos(9.0 * position)) / 1.075
                    } else {
                        let a = (1.0 + first.1 * cos(first.0 * position)) / (1.0 + first.1)
                        let b = (1.0 + second.1 * cos(second.0 * position)) / (1.0 + second.1)
                        r = a + (b - a) * mix
                    }
                    let point = CGPoint(x: center.x + cos(angle) * radius * r, y: center.y + sin(angle) * radius * r)
                    if sample == 0 { context.move(to: point) } else { context.addLine(to: point) }
                }
                context.strokePath()
            }
            context.setAlpha(0.26)
            outline(1.0)
            context.setAlpha(1.0)
            outline(max(0.035, share))
        }
    }
}
