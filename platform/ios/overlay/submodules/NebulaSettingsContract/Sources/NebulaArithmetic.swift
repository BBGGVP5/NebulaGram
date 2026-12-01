import Foundation

/// Bounded decimal arithmetic, with no scripting engine or executable input.
public enum NebulaArithmetic {
    /// With `superscript` (Android `inline_superscript`), "2³" and "2^3" read as powers and a
    /// result too long to print shows as "1.26765060023×10³⁰". Off keeps the original grammar.
    public static func result(_ text: String, superscript: Bool = false) -> String? {
        guard text.utf16.count <= 120 else { return nil }
        var source = text.trimmingCharacters(in: .whitespacesAndNewlines)
            .replacingOccurrences(of: "×", with: "*").replacingOccurrences(of: "÷", with: "/").replacingOccurrences(of: ",", with: ".")
        if superscript { source = raisedToCarets(source) }
        let marked = source.hasSuffix("=")
        if marked { source.removeLast() }
        // A calendar date containing slashes must not turn into a division hint.
        if !marked && source.range(of: #"^\d{1,2}[/.-]\d{1,2}[/.-]\d{2,4}$"#, options: .regularExpression) != nil { return nil }
        let operators = superscript ? "*/%()^" : "*/%()"
        // Suppress phone numbers, unspaced dates and plain identifiers.
        guard marked || (source.contains("+") && !source.hasPrefix("+")) || source.contains(where: { operators.contains($0) }) || source.range(of: #"\s[+-]\s"#, options: .regularExpression) != nil else { return nil }
        let allowed = superscript ? "0123456789. +-*/%()^\t\r\n" : "0123456789. +-*/%()\t\r\n"
        guard source.allSatisfy({ allowed.contains($0) }) else { return nil }
        var parser = Parser(Array(source), powers: superscript)
        guard let value = try? parser.expression(), parser.finished, parser.operations > 0, !value.isNaN else { return nil }
        var rounded = Decimal(), input = value
        NSDecimalRound(&rounded, &input, 12, .plain)
        let output = NSDecimalNumber(decimal: rounded).stringValue
        if output.count <= 24 && !output.contains("E") && !output.contains("e") { return output }
        return superscript ? scientific(value) : nil
    }

    static let superscriptDigits: [Character] = ["⁰", "¹", "²", "³", "⁴", "⁵", "⁶", "⁷", "⁸", "⁹"]

    /// "-12" as "⁻¹²".
    public static func raised(_ digits: String) -> String {
        String(digits.map { character -> Character in
            if character == "-" { return "⁻" }
            if let digit = character.wholeNumberValue, character.isASCII { return superscriptDigits[digit] }
            return character
        })
    }

    /// "2³", "10⁻²", "(1+1)²": a raised run right after a digit or ")" becomes "^(n)".
    static func raisedToCarets(_ text: String) -> String {
        let characters = Array(text)
        var output = "", index = 0
        while index < characters.count {
            let character = characters[index]
            let raisedStart = character == "⁻" || superscriptDigits.contains(character)
            if raisedStart, let last = output.last, last.isNumber || last == ")" {
                var digits = ""
                if character == "⁻" { digits = "-"; index += 1 }
                while index < characters.count, let digit = superscriptDigits.firstIndex(of: characters[index]) {
                    digits.append(String(digit)); index += 1
                }
                guard digits != "" && digits != "-" else { return text }
                output += "^(" + digits + ")"
                continue
            }
            output.append(character); index += 1
        }
        return output
    }

    /// Twelve significant digits (rounded) and a raised power of ten.
    static func scientific(_ value: Decimal) -> String? {
        guard !value.isNaN, value != 0 else { return nil }
        let negative = value < 0
        guard let first = significantDigits(negative ? -value : value) else { return nil }
        var rounded = Decimal(), input = negative ? -value : value
        NSDecimalRound(&rounded, &input, 11 - first.exponent, .plain)
        guard let shown = significantDigits(rounded) else { return nil }
        var significant = Array(shown.digits.prefix(12))
        while significant.count > 1 && significant.last == "0" { significant.removeLast() }
        let mantissa = significant.count > 1 ? String(significant[0]) + "." + String(significant[1...]) : String(significant[0])
        return (negative ? "-" : "") + mantissa + "×10" + raised(String(shown.exponent))
    }

    /// The digits from the first non-zero one, and the power of ten of that digit.
    private static func significantDigits(_ magnitude: Decimal) -> (digits: String, exponent: Int)? {
        let plain = NSDecimalNumber(decimal: magnitude).stringValue
        guard !plain.contains("e"), !plain.contains("E") else { return nil }
        let parts = plain.split(separator: ".", omittingEmptySubsequences: false)
        let whole = String(parts[0]), fraction = parts.count > 1 ? String(parts[1]) : ""
        if whole != "0" { return (whole + fraction, whole.count - 1) }
        let zeros = fraction.prefix { $0 == "0" }.count
        guard zeros < fraction.count else { return nil }
        return (String(fraction.dropFirst(zeros)), -(zeros + 1))
    }

    private enum Invalid: Error { case expression }
    private struct Parser {
        let text: [Character]
        let powers: Bool
        var position = 0, operations = 0, depth = 0
        init(_ text: [Character], powers: Bool) { self.text = text; self.powers = powers }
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
        /// Whole exponents only, at most 999 in size; a negative one divides.
        mutating func power(_ base: Decimal, _ exponent: Decimal) throws -> Decimal {
            operations += 1; guard operations <= 40 else { throw Invalid.expression }
            var rounded = Decimal(), input = exponent
            NSDecimalRound(&rounded, &input, 0, .plain)
            guard rounded == exponent, abs(exponent) <= 999 else { throw Invalid.expression }
            let count = NSDecimalNumber(decimal: abs(exponent)).intValue
            var left = base, result = Decimal()
            let status = NSDecimalPower(&result, &left, count, .plain)
            guard status == .noError || status == .lossOfPrecision, !result.isNaN else { throw Invalid.expression }
            guard exponent < 0 else { return result }
            guard result != 0 else { throw Invalid.expression }
            var one = Decimal(1), quotient = Decimal()
            let divided = NSDecimalDivide(&quotient, &one, &result, .plain)
            guard divided == .noError || divided == .lossOfPrecision, !quotient.isNaN else { throw Invalid.expression }
            return quotient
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
            var value = try number()
            while true {
                if take("*") { let rhs = try number(); value = try calculate(value, rhs, "*") }
                else if take("/") { let rhs = try number(); value = try calculate(value, rhs, "/") }
                else { return value }
            }
        }
        /// A signed operand; "-2^2" is -(2^2), as on paper.
        mutating func number() throws -> Decimal {
            depth += 1; defer { depth -= 1 }; guard depth <= 12 else { throw Invalid.expression }
            if take("-") { return try -number() }
            if take("+") { return try number() }
            let base = try operand()
            // Right-associative: 2^3^2 is 2^9.
            if powers && take("^") { let exponent = try number(); return try power(base, exponent) }
            return base
        }
        mutating func operand() throws -> Decimal {
            var value: Decimal
            if take("(") { value = try expression(); guard take(")") else { throw Invalid.expression } }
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
