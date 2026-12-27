import Foundation

/// Width is measured in half points. Colours are opaque RGB, independent of the current theme.
public struct NebulaBubbleOutline: Equatable {
    public static let changed = Notification.Name("NebulaBubbleOutlineChanged")
    public static let widths = 1 ... 6
    private static let key = "nebula.messages.bubble_outline"
    public var enabled: Bool
    public private(set) var steps: Int
    public private(set) var incoming: Int
    public private(set) var outgoing: Int

    public init(enabled: Bool = false, steps: Int = 2, incoming: Int = 0xffffff, outgoing: Int = 0xffffff) {
        self.enabled = enabled
        self.steps = Self.widths.contains(steps) ? steps : 2
        self.incoming = (0 ... 0xffffff).contains(incoming) ? incoming : 0xffffff
        self.outgoing = (0 ... 0xffffff).contains(outgoing) ? outgoing : 0xffffff
    }

    public mutating func setWidth(_ steps: Int) {
        if Self.widths.contains(steps) { self.steps = steps }
    }

    public mutating func setColor(_ color: Int, forIncoming: Bool) {
        guard (0 ... 0xffffff).contains(color) else { return }
        if forIncoming { self.incoming = color } else { self.outgoing = color }
    }

    public static func parseRGB(_ text: String) -> Int? {
        var hex = text.trimmingCharacters(in: .whitespacesAndNewlines)
        if hex.first == "#" { hex.removeFirst() }
        guard hex.utf8.count == 6, hex.allSatisfy({ $0.isHexDigit }) else { return nil }
        return Int(hex, radix: 16)
    }

    static func load(from defaults: UserDefaults) -> Self {
        guard let data = defaults.dictionary(forKey: key) else { return Self() }
        return Self(enabled: data["enabled"] as? Bool ?? false, steps: data["steps"] as? Int ?? 2,
                    incoming: data["in"] as? Int ?? 0xffffff, outgoing: data["out"] as? Int ?? 0xffffff)
    }

    func save(to defaults: UserDefaults) {
        let data: [String: Any] = ["enabled": enabled, "steps": steps, "in": incoming, "out": outgoing]
        defaults.set(data, forKey: Self.key)
    }
}

/// Only change the peer lookup. Message text, hashtags, invites and numeric IDs keep their original meaning.
public enum NebulaPeerLookup {
    public static func handle(_ query: String) -> String {
        guard query.utf8.count <= 64 else { return query }
        let trimmed = query.trimmingCharacters(in: .whitespacesAndNewlines)
        let lower = trimmed.lowercased()
        for prefix in ["@", "https://t.me/", "http://t.me/", "t.me/", "https://telegram.me/", "http://telegram.me/", "telegram.me/"] {
            guard lower.hasPrefix(prefix) else { continue }
            var name = trimmed.dropFirst(prefix.count)
            if name.last == "/" && prefix != "@" { name = name.dropLast() }
            guard (1 ... 32).contains(name.utf8.count), let first = name.first, first.isLetter,
                  name.allSatisfy({ $0.isASCII && ($0.isLetter || $0.isNumber || $0 == "_") }) else { return query }
            return String(name)
        }
        return query
    }
}
