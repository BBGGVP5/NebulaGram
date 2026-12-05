import Foundation

/// Bounded decimal arithmetic, with no scripting engine or executable input.
public enum NebulaArithmetic {
    public static let groupSeparator: Character = "\u{202F}"
    private static let superDigits: [Character] = Array("⁰¹²³⁴⁵⁶⁷⁸⁹")

    public static func result(_ text: String) -> String? {
        result(text, group: false, superscript: false)
    }

    /// With superscript enabled, "2³" reads as 2^(3) and huge results print as 1.2×10³⁰.
    public static func result(_ text: String, group: Bool, superscript: Bool) -> String? {
        guard text.utf16.count <= 120 else { return nil }
        var source = text.trimmingCharacters(in: .whitespacesAndNewlines)
            .replacingOccurrences(of: "×", with: "*")
            .replacingOccurrences(of: "·", with: "*")
            .replacingOccurrences(of: "÷", with: "/")
            .replacingOccurrences(of: "−", with: "-")
            .replacingOccurrences(of: "–", with: "-")
            .replacingOccurrences(of: ",", with: ".")
            .replacingOccurrences(of: "\u{202F}", with: "")
            .replacingOccurrences(of: "\u{00A0}", with: "")
        if superscript { source = readSuperscript(source) }
        let marked = source.hasSuffix("=")
        if marked { source.removeLast() }
        // A calendar date containing slashes must not turn into a division hint.
        if !marked && source.range(of: #"^\d{1,2}[/.-]\d{1,2}[/.-]\d{2,4}$"#, options: .regularExpression) != nil { return nil }
        // Suppress phone numbers, unspaced dates and plain identifiers.
        guard marked || (source.contains("+") && !source.hasPrefix("+")) || source.contains(where: { "*/%()^".contains($0) }) || source.range(of: #"\s[+-]\s"#, options: .regularExpression) != nil else { return nil }
        guard source.allSatisfy({ "0123456789. +-*/%()^\t\r\n".contains($0) }) else { return nil }
        var parser = Parser(Array(source))
        guard let value = try? parser.expression(), parser.finished, parser.operations > 0, !value.isNaN else { return nil }
        var rounded = Decimal(), input = value
        NSDecimalRound(&rounded, &input, 12, .plain)
        let output = format(rounded, group: group, superscript: superscript)
        return output
    }

    /// "2³", "10⁻²", "(1+1)²": a superscript run right after a digit or ")" becomes ^(n).
    static func readSuperscript(_ text: String) -> String {
        let chars = Array(text)
        var out = ""
        var i = 0
        while i < chars.count {
            let c = chars[i]
            let isSuper = superDigits.contains(c) || c == "⁻"
            if isSuper, let last = out.last, last.isNumber || last == ")" {
                var digits = ""
                if c == "⁻" { digits.append("-"); i += 1 }
                while i < chars.count, let idx = superDigits.firstIndex(of: chars[i]) {
                    digits.append(String(idx))
                    i += 1
                }
                if digits.isEmpty || digits == "-" { return text }
                out.append("^(\(digits))")
                continue
            }
            out.append(c)
            i += 1
        }
        return out
    }

    public static func toSuperscript(_ digits: String) -> String {
        var out = ""
        for c in digits {
            if c == "-" { out.append("⁻") }
            else if let d = c.wholeNumberValue, (0...9).contains(d) { out.append(superDigits[d]) }
            else { out.append(c) }
        }
        return out
    }

    private static func format(_ value: Decimal, group: Bool, superscript: Bool) -> String? {
        let number = NSDecimalNumber(decimal: value)
        let raw = number.stringValue
        if raw.contains("E") || raw.contains("e") {
            guard superscript else { return nil }
            let parts = raw.lowercased().split(separator: "e", maxSplits: 1)
            guard parts.count == 2, let exp = Int(parts[1]), abs(exp) <= 100 else { return nil }
            let formatted = "\(parts[0])×10\(toSuperscript(String(exp)))"
            return formatted.count <= 28 ? formatted : nil
        }
        if raw.count > 24 { return nil }
        return group ? groupDigits(raw) : raw
    }

    static func groupDigits(_ plain: String) -> String {
        let neg = plain.hasPrefix("-")
        let body = neg ? String(plain.dropFirst()) : plain
        let parts = body.split(separator: ".", maxSplits: 1, omittingEmptySubsequences: false)
        let intPart = Array(parts[0])
        guard intPart.count >= 5 else { return plain }
        var out = neg ? "-" : ""
        for (i, ch) in intPart.enumerated() {
            if i > 0 && (intPart.count - i) % 3 == 0 { out.append(groupSeparator) }
            out.append(ch)
        }
        if parts.count == 2 { out.append(".\(parts[1])") }
        return out
    }

    private enum Invalid: Error { case expression }
    private struct Parser {
        let text: [Character]
        var position = 0, operations = 0, depth = 0
        init(_ text: [Character]) { self.text = text }
        mutating func spaces() { while position < text.count && text[position].isWhitespace { position += 1 } }
        var finished: Bool { mutating get { spaces(); return position == text.count } }
        mutating func take(_ char: Character) -> Bool {
            spaces(); guard position < text.count, text[position] == char else { return false }
            position += 1; return true
        }
        mutating func calculate(_ lhs: Decimal, _ rhs: Decimal, _ op: Character) throws -> Decimal {
            operations += 1; guard operations <= 40 else { throw Invalid.expression }
            var left = lhs, right = rhs, result = Decimal()
            let status: Decimal.CalculationError
            switch op {
            case "+": status = NSDecimalAdd(&result, &left, &right, .plain)
            case "-": status = NSDecimalSubtract(&result, &left, &right, .plain)
            case "*": status = NSDecimalMultiply(&result, &left, &right, .plain)
            default: status = NSDecimalDivide(&result, &left, &right, .plain)
            }
            guard status == .noError || status == .lossOfPrecision, !result.isNaN else { throw Invalid.expression }
            return result
        }
        mutating func power(_ base: Decimal, _ exp: Decimal) throws -> Decimal {
            operations += 1; guard operations <= 40 else { throw Invalid.expression }
            let expDouble = NSDecimalNumber(decimal: exp).doubleValue
            let baseDouble = NSDecimalNumber(decimal: base).doubleValue
            guard expDouble.isFinite, baseDouble.isFinite, abs(expDouble) <= 100 else { throw Invalid.expression }
            if expDouble == floor(expDouble) && abs(expDouble) <= 60 {
                let n = Int(expDouble)
                if n == 0 { return 1 }
                if base == 0 && n < 0 { throw Invalid.expression }
                var acc = Decimal(1)
                let count = abs(n)
                for _ in 0..<count {
                    var lhs = acc, rhs = base, next = Decimal()
                    let st = NSDecimalMultiply(&next, &lhs, &rhs, .plain)
                    guard st == .noError || st == .lossOfPrecision, !next.isNaN else { throw Invalid.expression }
                    acc = next
                }
                if n < 0 {
                    var one = Decimal(1), denom = acc, inv = Decimal()
                    let st = NSDecimalDivide(&inv, &one, &denom, .plain)
                    guard st == .noError || st == .lossOfPrecision, !inv.isNaN else { throw Invalid.expression }
                    return inv
                }
                return acc
            }
            let value = pow(baseDouble, expDouble)
            guard value.isFinite, abs(value) <= 1e38 else { throw Invalid.expression }
            return Decimal(value)
        }
        mutating func expression() throws -> Decimal {
            var value = try product()
            while true {
                if take("+") { let rhs = try product(); value = try calculate(value, rhs, "+") }
                else if take("-") { let rhs = try product(); value = try calculate(value, rhs, "-") }
                else { return value }
            }
        }
        mutating func product() throws -> Decimal {
            var value = try exponent()
            while true {
                if take("*") { let rhs = try exponent(); value = try calculate(value, rhs, "*") }
                else if take("/") { let rhs = try exponent(); value = try calculate(value, rhs, "/") }
                else { return value }
            }
        }
        mutating func exponent() throws -> Decimal {
            var value = try number()
            if take("^") {
                let rhs = try exponent()
                value = try power(value, rhs)
            }
            return value
        }
        mutating func number() throws -> Decimal {
            depth += 1; defer { depth -= 1 }; guard depth <= 12 else { throw Invalid.expression }
            var value: Decimal
            if take("-") { value = try -exponent() }
            else if take("+") { value = try number() }
            else if take("(") { value = try expression(); guard take(")") else { throw Invalid.expression } }
            else {
                spaces(); let start = position
                while position < text.count && (text[position].isNumber || text[position] == ".") { position += 1 }
                let token = String(text[start..<position])
                guard !token.isEmpty, token.count <= 30, token.filter({ $0 == "." }).count <= 1,
                      token.contains(where: { $0.isNumber }), let number = Decimal(string: token, locale: Locale(identifier: "en_US_POSIX")) else { throw Invalid.expression }
                value = number
            }
            if take("%") { value = try calculate(value, 100, "/") }
            return value
        }
    }
}
