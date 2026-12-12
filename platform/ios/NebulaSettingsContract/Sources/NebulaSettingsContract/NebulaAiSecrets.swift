import Foundation
import Security

/// Stable iOS storage IDs. Never renumber existing providers during migration.
public enum NebulaAiProvider: Int, CaseIterable, Codable, Equatable {
    case openAI = 0
    case claude = 1
    case gemini = 2
    case custom = 3
    case appleIntelligence = 4
    case openRouter = 5
    case perplexity = 6

    /// The default API root. Custom has none: the user supplies it.
    public var endpoint: String? {
        switch self {
        case .openAI: return "https://api.openai.com/v1"
        case .claude: return "https://api.anthropic.com/v1"
        case .gemini: return "https://generativelanguage.googleapis.com/v1beta"
        case .openRouter: return "https://openrouter.ai/api/v1"
        case .perplexity: return "https://api.perplexity.ai/v1"
        case .custom, .appleIntelligence: return nil
        }
    }

    public var title: String {
        switch self {
        case .openAI: return "OpenAI"
        case .claude: return "Claude"
        case .gemini: return "Gemini"
        case .openRouter: return "OpenRouter"
        case .perplexity: return "Perplexity"
        case .custom: return "Custom"
        case .appleIntelligence: return "Apple Intelligence · On-device"
        }
    }
}

/// Where a provider's API key is kept. Injectable so tests never need a real
/// keychain, which a command-line test process on a build machine does not have.
public protocol NebulaSecretStorage {
    func secret(for account: String) throws -> String?
    func setSecret(_ value: String, for account: String) throws
    func removeSecret(for account: String) throws
}

/// API keys, one per provider, kept in the keychain and nowhere else.
///
/// Android keeps them in AES-GCM files under the no-backup directory with the
/// key held by the Android keystore. The keychain is the same guarantee stated
/// once: `ThisDeviceOnly` keeps the item out of iCloud and out of encrypted
/// backups, and `WhenUnlocked` keeps it unreadable while the device is locked,
/// which is stricter than the archive's own key needs to be and right for a
/// credential that only ever moves when someone is looking at the screen.
///
/// Keys are deliberately outside `SettingsCatalog`: the settings transfer
/// carries presentation, not credentials, and `NebulaSettingsStore.exportData`
/// can only serialise what the catalog describes. A key therefore cannot leave
/// the device through an export, and no code here writes one to `UserDefaults`.
public final class NebulaAiSecrets {
    public static let shared = NebulaAiSecrets()

    public enum Failure: Error, Equatable {
        /// The keychain refused the operation; `status` is its OSStatus.
        case keychain(OSStatus)
    }

    private let storage: NebulaSecretStorage
    private let lock = NSLock()

    public init(storage: NebulaSecretStorage? = nil) {
        self.storage = storage ?? NebulaKeychainStorage()
    }

    private func account(_ provider: NebulaAiProvider) -> String {
        "provider-\(provider.rawValue)"
    }

    /// The stored key, or nil when the provider has none.
    public func key(for provider: NebulaAiProvider) throws -> String? {
        lock.lock(); defer { lock.unlock() }
        return try storage.secret(for: account(provider))
    }

    /// Whether a key exists, without reading it. The settings screen shows a
    /// state, never the key itself, so it has no reason to hold one in memory.
    public func hasKey(for provider: NebulaAiProvider) -> Bool {
        ((try? key(for: provider)) ?? nil) != nil
    }

    /// Stores a key. Whitespace is trimmed, because a pasted key usually brings
    /// some, and an empty value removes the key rather than storing nothing.
    public func setKey(_ value: String, for provider: NebulaAiProvider) throws {
        let trimmed = value.trimmingCharacters(in: .whitespacesAndNewlines)
        lock.lock(); defer { lock.unlock() }
        if trimmed.isEmpty {
            try storage.removeSecret(for: account(provider))
        } else {
            try storage.setSecret(trimmed, for: account(provider))
        }
    }

    public func removeKey(for provider: NebulaAiProvider) throws {
        lock.lock(); defer { lock.unlock() }
        try storage.removeSecret(for: account(provider))
    }
    public func serviceKey(id: String) throws -> String? {
        lock.lock(); defer { lock.unlock() }
        return try storage.secret(for: "service-" + id)
    }
    public func setServiceKey(_ value: String, id: String) throws {
        let trimmed = value.trimmingCharacters(in: .whitespacesAndNewlines)
        lock.lock(); defer { lock.unlock() }
        if trimmed.isEmpty { try storage.removeSecret(for: "service-" + id) }
        else {
            let stored = try storage.secret(for: "service-index") ?? "[]"
            var ids = try JSONDecoder().decode([String].self, from: Data(stored.utf8))
            if !ids.contains(id) { ids.append(id) }
            let index = String(decoding: try JSONEncoder().encode(ids), as: UTF8.self)
            try storage.setSecret(index, for: "service-index")
            try storage.setSecret(trimmed, for: "service-" + id)
        }
    }
    public func removeServiceKey(id: String) throws {
        lock.lock(); defer { lock.unlock() }
        try storage.removeSecret(for: "service-" + id)
    }

    /// Forgets every provider's key. Used by "sign out" and by the settings
    /// screen's own reset, so a device changing hands leaves nothing behind.
    public func removeAll() throws {
        for provider in NebulaAiProvider.allCases {
            try removeKey(for: provider)
        }
        lock.lock(); defer { lock.unlock() }
        if let index = try storage.secret(for: "service-index") {
            let ids = try JSONDecoder().decode([String].self, from: Data(index.utf8))
            for id in ids { try storage.removeSecret(for: "service-" + id) }
            try storage.removeSecret(for: "service-index")
        }
    }
}

/// The keychain itself. Separated from the class above so the policy — one item
/// per provider, this device only — is stated in one place and testable in another.
public struct NebulaKeychainStorage: NebulaSecretStorage {
    public static let service = "app.nebulagram.ai"
    private let service: String

    public init(service: String = NebulaKeychainStorage.service) { self.service = service }

    private func query(_ account: String) -> [String: Any] {
        [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: account,
        ]
    }

    public func secret(for account: String) throws -> String? {
        var request = query(account)
        request[kSecReturnData as String] = true
        request[kSecMatchLimit as String] = kSecMatchLimitOne
        var result: CFTypeRef?
        let status = SecItemCopyMatching(request as CFDictionary, &result)
        if status == errSecItemNotFound { return nil }
        guard status == errSecSuccess, let data = result as? Data else {
            throw NebulaAiSecrets.Failure.keychain(status)
        }
        return String(data: data, encoding: .utf8)
    }

    public func setSecret(_ value: String, for account: String) throws {
        let data = Data(value.utf8)
        // Update first: SecItemAdd on an existing account fails with
        // errSecDuplicateItem, and deleting before adding would lose the key
        // if the process died between the two calls.
        let update = SecItemUpdate(query(account) as CFDictionary,
                                   [kSecValueData as String: data] as CFDictionary)
        if update == errSecSuccess { return }
        guard update == errSecItemNotFound else { throw NebulaAiSecrets.Failure.keychain(update) }
        var insert = query(account)
        insert[kSecValueData as String] = data
        insert[kSecAttrAccessible as String] = kSecAttrAccessibleWhenUnlockedThisDeviceOnly
        let add = SecItemAdd(insert as CFDictionary, nil)
        guard add == errSecSuccess else { throw NebulaAiSecrets.Failure.keychain(add) }
    }

    public func removeSecret(for account: String) throws {
        let status = SecItemDelete(query(account) as CFDictionary)
        guard status == errSecSuccess || status == errSecItemNotFound else {
            throw NebulaAiSecrets.Failure.keychain(status)
        }
    }
}

/// A Gemini destination and its credential are a single Keychain value, not
/// independent preferences. Legacy Google keys stay valid only on Google's API.
/// Newlines ensure a record can never accidentally serve as an HTTP header.
public struct NebulaGeminiRoute {
    public enum Failure: Error { case invalid, separateKeyRequired }
    public static let google = "https://generativelanguage.googleapis.com/v1beta"
    private static let tag = "NG-GEMINI-1"
    public let base: URL
    public let key: String
    public let requireProxy: Bool

    public static func normalize(_ value: String) throws -> String {
        let text = value.trimmingCharacters(in: .whitespacesAndNewlines)
        if text.isEmpty { return google }
        guard text.utf8.count <= 1000, text.hasPrefix("https://") else { throw Failure.invalid }
        var pieces = text.dropFirst(8).split(separator: "/", omittingEmptySubsequences: false)
        guard !pieces.isEmpty else { throw Failure.invalid }
        let authority = pieces.removeFirst().split(separator: ":", omittingEmptySubsequences: false)
        guard authority.count == 1 || authority.count == 2, authority[0].utf8.allSatisfy({ $0 < 128 }) else { throw Failure.invalid }
        let name = authority[0].lowercased()
        let labels = name.split(separator: ".", omittingEmptySubsequences: false)
        guard labels.count > 1, name.count <= 253, labels.last?.first?.isLetter == true,
              !name.hasSuffix(".localhost"), !name.hasSuffix(".local"),
              labels.allSatisfy({ part in
                  (1...63).contains(part.count) && part.first != "-" && part.last != "-"
                      && part.allSatisfy { $0.isLetter || $0.isNumber || $0 == "-" }
              }) else { throw Failure.invalid }
        var port = ""
        if authority.count == 2 {
            guard let n = UInt16(authority[1]), n > 0, String(n) == String(authority[1]) else { throw Failure.invalid }
            if n != 443 { port = ":\(n)" }
        }
        if pieces.last == "" { pieces.removeLast() }
        guard pieces.allSatisfy({ part in
            !part.isEmpty && part != "." && part != ".."
                && part.allSatisfy { $0.isASCII && ($0.isLetter || $0.isNumber || "._~-".contains($0)) }
        }) else { throw Failure.invalid }
        let path = pieces.isEmpty ? "v1beta" : pieces.joined(separator: "/")
        return "https://\(name)\(port)/\(path)"
    }
    private static func check(_ credential: String, _ address: String) throws {
        guard !credential.isEmpty, credential.utf8.count <= 10000,
              credential.utf8.allSatisfy({ $0 >= 33 && $0 <= 126 }),
              credential.utf8.count < 8 || !address.contains(credential) else { throw Failure.invalid }
    }
    public init(record: String) throws {
        let address: String
        if record.hasPrefix(Self.tag + "\n") {
            let fields = record.components(separatedBy: "\n")
            guard fields.count == 4, ["0","1"].contains(fields[1]),
                  try Self.normalize(fields[2]) == fields[2] else { throw Failure.invalid }
            address = fields[2]; key = fields[3]; requireProxy = fields[1] == "1"
        } else {
            address = Self.google; key = record; requireProxy = false
        }
        try Self.check(key, address)
        guard let url = URL(string: address) else { throw Failure.invalid }
        base = url
    }
    public static func updated(saved: String?, entered: String, address: String, requireProxy: Bool) throws -> String {
        let target = try normalize(address)
        let previous: Self? = try saved.flatMap { $0.isEmpty ? nil : try Self(record: $0) }
        var value = entered.trimmingCharacters(in: .whitespacesAndNewlines)
        if let previous, previous.base.absoluteString != target,
           value.isEmpty || value == previous.key || (previous.key.utf8.count >= 8 && target.contains(previous.key)) {
            throw Failure.separateKeyRequired
        }
        if value.isEmpty, let previous { value = previous.key }
        try check(value, target)
        if target == google && !requireProxy { return value }
        let record = [tag, requireProxy ? "1" : "0", target, value].joined(separator: "\n")
        guard record.utf8.count <= 10000 else { throw Failure.invalid }
        return record
    }
}
