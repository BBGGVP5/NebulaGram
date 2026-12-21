import Foundation
import UIKit
import CoreText

/// Imported interface font (Android `NebulaFont`, custom mode). `Font.regular`,
/// `Font.medium`, `Font.semibold`, `Font.bold`, `Font.light` and `Font.with`
/// ask here first, so the whole interface follows one switch. Monospaced
/// fonts are not replaced: code in messages relies on their alignment.
///
/// The file is read and registered once per launch; changing it applies after
/// a restart, like Telegram's own font size cache.
public enum NebulaCustomFont {
    /// Keep in sync with `NebulaFontFile.enabledKey` / `fileName` in NebulaSettingsContract.
    public static let enabledKey = "nebula.font.custom"
    public static let fileName = "nebula-custom-font.sfnt"

    public static var fileURL: URL? {
        guard let directory = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first else { return nil }
        return directory.appendingPathComponent(fileName)
    }

    private static let indexKey = "nebula.font.files"
    private static let selectionKey = "nebula.font.selection"
    private static let membersKey = "nebula.font.members"

    private static var files: [String: String] {
        UserDefaults.standard.dictionary(forKey: indexKey) as? [String: String] ?? [:]
    }

    private static func location(_ id: String) -> URL? {
        guard let directory = fileURL?.deletingLastPathComponent(), let uuid = UUID(uuidString: id) else { return nil }
        return directory.appendingPathComponent("nebula-fonts").appendingPathComponent(uuid.uuidString + ".sfnt")
    }

    public static var selectedName: String? {
        UserDefaults.standard.string(forKey: selectionKey) ?? legacyName
    }

    private static let legacyName: String? = {
        guard let url = fileURL, let data = try? Data(contentsOf: url) else { return nil }
        return register(data)
    }()

    public static var hasFile: Bool {
        guard let name = selectedName else { return false }
        if let id = files[name], let url = location(id) { return FileManager.default.fileExists(atPath: url.path) }
        return name == legacyName
    }

    /// The full library is enumerated only when the font picker is opened.
    public static func families() -> [String: [String]] {
        var names = Set<String>()
        if let legacyName { names.insert(legacyName) }
        for (name, id) in files {
            if let url = location(id), let data = try? Data(contentsOf: url), register(data) == name {
                names.insert(name)
            }
        }
        let sorted = names.sorted { a, b in
            let lhs = UIFont(name: a, size: 12)?.fontDescriptor.symbolicTraits ?? []
            let rhs = UIFont(name: b, size: 12)?.fontDescriptor.symbolicTraits ?? []
            let l = lhs.intersection([.traitBold, .traitItalic]).rawValue.nonzeroBitCount
            let r = rhs.intersection([.traitBold, .traitItalic]).rawValue.nonzeroBitCount
            return l == r ? a < b : l < r
        }
        return Dictionary(grouping: sorted) { UIFont(name: $0, size: 12)?.familyName ?? $0 }
    }

    public static func select(_ names: [String]) {
        guard let name = names.first else {
            UserDefaults.standard.set(false, forKey: enabledKey)
            return
        }
        UserDefaults.standard.set(name, forKey: selectionKey)
        UserDefaults.standard.set(names, forKey: membersKey)
        UserDefaults.standard.set(true, forKey: enabledKey)
    }

    private static let resolvedName: String? = {
        guard UserDefaults.standard.bool(forKey: enabledKey), let selected = selectedName else { return nil }
        let paths = files
        for member in UserDefaults.standard.stringArray(forKey: membersKey) ?? [selected] {
            if let id = paths[member], let url = location(id), let data = try? Data(contentsOf: url) {
                register(data)
            } else if member == legacyName {
                continue
            }
        }
        return UIFont(name: selected, size: 12) == nil ? nil : selected
    }()

    /// Registers the font for this process and returns its PostScript name.
    @discardableResult
    public static func register(_ data: Data) -> String? {
        guard let provider = CGDataProvider(data: data as CFData), let font = CGFont(provider), let name = font.postScriptName as String? else { return nil }
        if UIFont(name: name, size: 12.0) == nil {
            var error: Unmanaged<CFError>?
            if !CTFontManagerRegisterGraphicsFont(font, &error) {
                _ = error?.takeRetainedValue()
                return UIFont(name: name, size: 12.0) == nil ? nil : name
            }
        }
        return name
    }

    /// The file name is generated locally. Re-importing a face replaces only that face.
    public static func install(_ data: Data) throws -> String {
        guard let name = register(data) else { throw CocoaError(.fileReadCorruptFile) }
        var entries = files
        let id = entries[name] ?? UUID().uuidString
        guard let url = location(id) else { throw CocoaError(.fileWriteUnknown) }
        try FileManager.default.createDirectory(at: url.deletingLastPathComponent(), withIntermediateDirectories: true)
        try data.write(to: url, options: .atomic)
        entries[name] = id
        UserDefaults.standard.set(entries, forKey: indexKey)
        return name
    }

    public static func font(size: CGFloat, weight: UIFont.Weight, italic: Bool = false) -> UIFont? {
        guard let name = resolvedName, let base = UIFont(name: name, size: size) else { return nil }
        var traits: UIFontDescriptor.SymbolicTraits = []
        if weight.rawValue >= UIFont.Weight.semibold.rawValue { traits.insert(.traitBold) }
        if italic { traits.insert(.traitItalic) }
        guard !traits.isEmpty, let descriptor = base.fontDescriptor.withSymbolicTraits(traits) else { return base }
        return UIFont(descriptor: descriptor, size: size)
    }
}
