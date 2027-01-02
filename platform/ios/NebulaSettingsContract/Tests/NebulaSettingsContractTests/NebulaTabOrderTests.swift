import Foundation
import XCTest
@testable import NebulaSettingsContract

final class NebulaTabOrderTests: XCTestCase {
    func testNativeAndHiddenSlotsSurviveAnEditAndImport() {
        let suite = "NebulaTabOrderTests." + UUID().uuidString
        let defaults = UserDefaults(suiteName: suite)!
        defer { defaults.removePersistentDomain(forName: suite) }
        let portable = ["chats", "contacts", "settings", "profile"]
        let original = NebulaNavigationPolicy.orderedTabs(portable, defaults: defaults)
        XCTAssertEqual(original, ["chats", "contacts", "calls", "settings", "profile", "news"])
        let moved = NebulaNavigationPolicy.reordering(["news", "profile", "chats", "calls"], in: original)
        XCTAssertEqual(moved, ["news", "contacts", "profile", "settings", "chats", "calls"])
        NebulaNavigationPolicy.saveNativePositions(moved, defaults: defaults)
        XCTAssertEqual(NebulaNavigationPolicy.orderedTabs(portable, defaults: defaults), ["news"] + portable + ["calls"])
        XCTAssertEqual(NebulaNavigationPolicy.reordering(["chats", "chats"], in: original), original)
        NebulaNavigationPolicy.saveNativePositions(["unexpected"], defaults: defaults)
        XCTAssertEqual(NebulaNavigationPolicy.orderedTabs(portable, defaults: defaults), original)
    }
}
