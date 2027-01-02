import Foundation

/// Policies shared by native navigation and its headless regression checks.
public enum NebulaNavigationPolicy {
    // Telegram decides availability per account. An iOS preference may hide a
    // native slot, but must never force an unavailable controller into the bar.
    public static var callsAvailable = false
    public static var newsAvailable = false
    public static var showsNews: Bool {
        get { !UserDefaults.standard.bool(forKey: "nebula.tabs.hideNews") }
        set { UserDefaults.standard.set(!newValue, forKey: "nebula.tabs.hideNews") }
    }

    // The portable contract has four tabs. Merge the two native positions
    // without changing that format or losing the order after an import.
    public static func orderedTabs(_ portable: [String], defaults: UserDefaults = .standard) -> [String] {
        let saved = defaults.stringArray(forKey: "nebula.tabs.nativeOrder") ?? []
        var result = portable
        if saved.count == portable.count + 2 && Set(saved) == Set(portable + ["calls", "news"]) {
            for (index, key) in saved.enumerated() where key == "calls" || key == "news" {
                result.insert(key, at: index)
            }
        } else {
            result.insert("calls", at: (result.firstIndex(of: "contacts") ?? 0) + 1)
            result.append("news")
        }
        return result
    }

    public static func reordering(_ visible: [String], in order: [String]) -> [String] {
        let keys = Set(visible)
        guard keys.count == visible.count, keys.isSubset(of: Set(order)) else { return order }
        var values = visible.makeIterator()
        return order.map { keys.contains($0) ? (values.next() ?? $0) : $0 }
    }

    public static func saveNativePositions(_ keys: [String], defaults: UserDefaults = .standard) {
        defaults.set(keys, forKey: "nebula.tabs.nativeOrder")
    }

    public static func activeTabs(_ store: NebulaSettingsStore) -> [String] {
        var visible = visibleRootTabs(showContacts: store.showContactsTab, showProfile: store.showProfileTab, showSettings: store.showSettingsTab)
        if callsAvailable { visible.insert("calls") }
        if newsAvailable && showsNews { visible.insert("news") }
        return orderedTabs(store.bottomTabOrder).filter { visible.contains($0) }
    }

    /// Native/default presentation still respects Profile's independent choice.
    public static func visibleRootTabs(showContacts: Bool, showProfile: Bool, showSettings: Bool) -> Set<String> {
        var result: Set<String> = ["chats"]
        if showContacts { result.insert("contacts") }
        if showProfile { result.insert("profile") }
        if showSettings || !showProfile { result.insert("settings") }
        return result
    }

    public static func hideAllChats(requested: Bool, customFolderCount: Int) -> Bool {
        // Never leave the root list with no reachable destination.
        requested && customFolderCount > 0
    }

    public static func selectedFolder<Id: Equatable>(current: Id, available: [Id], allChats: Id) -> Id {
        available.contains(current) ? current : (available.first ?? allChats)
    }

    public static func avatarCornerFraction(roundness: Int, uniform: Bool, isForum: Bool) -> Double {
        if isForum && !uniform { return 0.25 }
        return Double(max(0, min(100, roundness))) / 200.0
    }
}
