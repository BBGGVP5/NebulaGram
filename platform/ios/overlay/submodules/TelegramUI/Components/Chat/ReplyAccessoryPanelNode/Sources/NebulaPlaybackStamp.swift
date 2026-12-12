import Foundation

enum NebulaPlaybackStamp {
    static func parse(_ raw: String, duration: Double) -> Int? {
        guard raw.utf8.count <= 16, duration.isFinite, duration > 0 else { return nil }
        let text = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        let fields = text.split(separator: ":", omittingEmptySubsequences: false)
        guard (1 ... 3).contains(fields.count) else { return nil }
        var result = 0
        for (index, field) in fields.enumerated() {
            guard !field.isEmpty, field.utf8.count <= (fields.count == 1 ? 6 : 2),
                  field.utf8.allSatisfy({ (48 ... 57).contains($0) }),
                  let value = Int(field), index == 0 || (field.utf8.count == 2 && value < 60) else { return nil }
            result = result * 60 + value
        }
        return result < 360000 && Double(result) < duration ? result : nil
    }

    static func format(_ seconds: Int) -> String {
        if seconds < 3600 { return String(format: "%d:%02d", seconds / 60, seconds % 60) }
        return String(format: "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
    }
}
