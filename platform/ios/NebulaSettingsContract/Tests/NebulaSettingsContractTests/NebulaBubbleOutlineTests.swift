import Foundation
import XCTest
@testable import NebulaSettingsContract

final class NebulaBubbleOutlineTests: XCTestCase {
    func testOutlineRoundTrip() throws {
        let suite = "NebulaBubbleOutlineTests." + UUID().uuidString
        let defaults = try XCTUnwrap(UserDefaults(suiteName: suite))
        defer { defaults.removePersistentDomain(forName: suite) }
        let prefs = NebulaMessagePreferences(defaults: defaults)
        XCTAssertEqual(prefs.bubbleOutline, NebulaBubbleOutline())
        XCTAssertFalse(prefs.bubbleOutline.enabled)
        XCTAssertEqual(prefs.bubbleOutline.steps, 2)
        var outline = prefs.bubbleOutline
        outline.enabled = true
        outline.setColor(0, forIncoming: true)
        outline.setColor(0x76dfa7, forIncoming: false)
        for step in 1 ... 6 {
            outline.setWidth(step)
            prefs.setBubbleOutline(outline)
            let saved = NebulaMessagePreferences(defaults: defaults).bubbleOutline
            XCTAssertEqual(saved.steps, step)
            XCTAssertTrue(saved.enabled)
            XCTAssertEqual(saved.incoming, 0)
            XCTAssertEqual(saved.outgoing, 0x76dfa7)
        }
        outline.setWidth(7)
        outline.setColor(-1, forIncoming: true)
        outline.setColor(0x1000000, forIncoming: false)
        XCTAssertEqual(outline, prefs.bubbleOutline)
        outline.enabled = false
        prefs.setBubbleOutline(outline)
        XCTAssertEqual(NebulaMessagePreferences(defaults: defaults).bubbleOutline, outline)
    }

    func testColorsAndHandles() {
        XCTAssertEqual(NebulaBubbleOutline.parseRGB(" #71caFF "), 0x71caff)
        XCTAssertEqual(NebulaBubbleOutline.parseRGB("000000"), 0)
        for invalid in ["fff", "ffffff00", "##00000", "+00000", "gggggg"] {
            XCTAssertNil(NebulaBubbleOutline.parseRGB(invalid))
        }
        for prefix in ["@", "t.me/", "HTTPS://T.ME/", "http://telegram.me/"] {
            XCTAssertEqual(NebulaPeerLookup.handle(prefix + "User_12"), "User_12")
        }
        XCTAssertEqual(NebulaPeerLookup.handle(" https://t.me/themegifqeria/ "), "themegifqeria")
        for raw in ["@1", "@", "foo@site.org", "test", "#tag", "t.me/+abcdef", "t.me/name/42", "t.me/addtheme/id", "id: 55", "-1000000000001", "@è", "@" + String(repeating: "a", count: 33)] {
            XCTAssertEqual(NebulaPeerLookup.handle(raw), raw)
        }
    }
}
