import Foundation

/// All ranges are UTF-16 offsets into the actual displayed string, including translated text.
public struct NebulaMoney {
    public let range: NSRange
    public let label: String
    public let currency: String
    public let amount: Double
    private static let pattern: NSRegularExpression? = {
        let unit = #"(US\$|[$€₽£¥₴₸₹₺]|USD|EUR|RUB|RUR|GBP|JPY|CNY|UAH|KZT|BYN|TRY|INR|GEL|AMD|AZN|KGS|UZS|CHF|PLN|AED|ILS|CAD|AUD|BRL|THB|VND|MDL|NGN|PHP|HUF|CZK|евро|руб(?:\.|ль|ля|лей)?|доллар(?:а|ов|ы)?|тенге|грн)"#
        let number = #"([+−-]?(?:\d{1,3}(?:[ \u00a0\u202f]\d{3}){1,5}|\d{1,3}(?:,\d{3}){1,5}|\d{1,16})(?:[.,]\d{1,4})?)"#
        let gap = #"[ \u00a0\u202f]{0,3}"#
        let scale = "(?:" + gap + #"(thousand|million|billion|тыс\.?|млн|млрд|трлн|миллион(?:а|ов)?|миллиард(?:а|ов)?|[kкmb]))?"#
        let prefix = unit + gap + number + scale
        let suffix = number + scale + gap + unit
        let expression = #"(?<![\p{L}\p{N}_@#])(?:"# + prefix + "|" + suffix + #")(?![\p{L}\p{N}_])"#
        return try? NSRegularExpression(pattern: expression, options: .caseInsensitive)
    }()

    public static func find(_ text: String, at index: Int) -> NebulaMoney? {
        let source = text as NSString
        guard index >= 0, index < source.length, let pattern else { return nil }
        let start = max(index - 64, 0)
        let end = min(index + 64, source.length)
        for match in pattern.matches(in: text, options: .withTransparentBounds, range: NSRange(location: start, length: end - start)) {
            guard NSLocationInRange(index, match.range) else { continue }
            func group(_ i: Int) -> String {
                let r = match.range(at: i)
                return r.location == NSNotFound ? "" : source.substring(with: r)
            }
            let prefix = match.range(at: 1).location != NSNotFound
            let unit = group(prefix ? 1 : 6)
            let code = NebulaInlineCurrency.code(unit, rates: nil) ?? unit.uppercased()
            let scale = group(prefix ? 3 : 5).lowercased()
            var number = group(prefix ? 2 : 4).filter { !$0.isWhitespace }.replacingOccurrences(of: "−", with: "-")
            let grouped = number.range(of: #"^[+-]?\d{1,3}(,\d{3})+(\.\d+)?$"#, options: .regularExpression) != nil
            number = number.replacingOccurrences(of: ",", with: grouped ? "" : ".")
            guard let value = Double(number), value.isFinite else { continue }
            let power: Double
            if scale.isEmpty { power = 1 }
            else if scale == "трлн" { power = 1e12 }
            else if scale.hasPrefix("миллиард") || ["млрд", "b", "billion"].contains(scale) { power = 1e9 }
            else if scale.hasPrefix("миллион") || ["млн", "m", "million"].contains(scale) { power = 1e6 }
            else { power = 1e3 }
            return NebulaMoney(range: match.range, label: source.substring(with: match.range), currency: code, amount: value * power)
        }
        return nil
    }

    public func convert(_ rates: [String: Double], to target: String) -> String? {
        guard target != currency, let from = rates[currency], let to = rates[target], from > 0, to > 0, from.isFinite, to.isFinite else { return nil }
        let result = amount * to / from
        guard result.isFinite else { return nil }
        let formatter = NumberFormatter()
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.numberStyle = .decimal
        formatter.groupingSeparator = "\u{202f}"
        formatter.groupingSize = 3
        formatter.usesGroupingSeparator = abs(result) >= 10000
        formatter.roundingMode = .halfUp
        formatter.maximumFractionDigits = abs(result) >= 1000 ? 0 : 2
        if abs(result) < 1 { formatter.usesSignificantDigits = true; formatter.maximumSignificantDigits = 3 }
        guard let value = formatter.string(from: NSNumber(value: result)) else { return nil }
        return "≈ \(value) \(NebulaInlineCurrency.label(target))"
    }
}

#if canImport(UIKit)
import UIKit

private final class NebulaAmountHint: UIView {
    private let value = UILabel()
    private let caption = UILabel()
    private let pointer = CAShapeLayer()
    private weak var anchor: UIView?
    private var rect = CGRect.zero
    private var initial = CGRect.zero
    private var expiry: TimeInterval = 0

    func display(_ money: NebulaMoney, target: String, view: UIView, rect: CGRect, russian: Bool) {
        guard let window = view.window else { return }
        window.subviews.compactMap { $0 as? NebulaAmountHint }.forEach { $0.removeFromSuperview() }
        self.anchor = view
        self.rect = rect
        initial = view.convert(rect, to: window)
        isUserInteractionEnabled = false
        let surface = UIColor(white: 0.13, alpha: 0.97)
        backgroundColor = surface
        layer.cornerRadius = 13
        pointer.fillColor = surface.cgColor
        layer.addSublayer(pointer)
        for label in [value, caption] {
            label.adjustsFontSizeToFitWidth = true
            label.textAlignment = .center
            label.textColor = .white
            addSubview(label)
        }
        value.font = .systemFont(ofSize: 18, weight: .semibold)
        caption.font = .systemFont(ofSize: 14)
        caption.alpha = 0.7
        caption.text = money.label
        window.addSubview(self)
        expiry = CACurrentMediaTime() + 12
        refresh(money, target: target, russian: russian)
    }

    private func refresh(_ money: NebulaMoney, target: String, russian: Bool) {
        guard let anchor, let window, anchor.window === window,
              anchor.convert(rect, to: window) == initial, CACurrentMediaTime() < expiry else {
            removeFromSuperview()
            return
        }
        if value.text == nil || value.tag == 0 {
            if let rates = NebulaInlineRates.shared.current() {
                value.text = money.convert(rates, to: target) ?? (russian ? "Курс недоступен" : "Rate unavailable")
                value.tag = 1
                expiry = CACurrentMediaTime() + 3.8
                UIAccessibility.post(notification: .announcement, argument: value.text)
            } else if expiry - CACurrentMediaTime() < 3 {
                value.text = russian ? "Курс недоступен" : "Rate unavailable"
                value.tag = 1
            } else {
                value.text = russian ? "Загружаем курс…" : "Loading rate…"
            }
            let safe = window.bounds.inset(by: window.safeAreaInsets).insetBy(dx: 10, dy: 8)
            let w = min(safe.width, max(value.intrinsicContentSize.width, caption.intrinsicContentSize.width) + 32)
            let above = initial.minY > safe.minY + 68
            frame = CGRect(x: max(safe.minX, min(safe.maxX - w, initial.midX - w / 2)), y: above ? initial.minY - 65 : initial.maxY + 7, width: w, height: 58)
            value.frame = CGRect(x: 10, y: 6, width: w - 20, height: 23)
            caption.frame = CGRect(x: 10, y: 30, width: w - 20, height: 20)
            let x = min(w - 18, max(18, initial.midX - frame.minX))
            let y: CGFloat = above ? 58 : 0
            let path = UIBezierPath()
            path.move(to: CGPoint(x: x - 7, y: y))
            path.addLine(to: CGPoint(x: x, y: y + (above ? 7 : -7)))
            path.addLine(to: CGPoint(x: x + 7, y: y))
            path.close()
            pointer.path = path.cgPath
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.1) { [weak self] in
            self?.refresh(money, target: target, russian: russian)
        }
    }
}

public extension NebulaMoney {
    func show(on view: UIView, rect: CGRect, target: String, russian: Bool) {
        NebulaAmountHint().display(self, target: target, view: view, rect: rect, russian: russian)
    }
}
#endif
