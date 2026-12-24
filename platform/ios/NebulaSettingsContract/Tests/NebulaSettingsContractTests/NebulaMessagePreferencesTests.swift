import Foundation
import XCTest
@testable import NebulaSettingsContract

final class NebulaMessagePreferencesTests: XCTestCase {
    func testBinEffect() {
        let suite = UUID().uuidString
        let defaults = UserDefaults(suiteName: suite)!
        defer { defaults.removePersistentDomain(forName: suite) }
        NebulaMessagePreferences(defaults: defaults).setDeletionEffect(.bin)
        let prefs = NebulaMessagePreferences(defaults: defaults)
        XCTAssertEqual(prefs.resolvedDeletionEffect(reduceMotion: false, allowsDust: false), .bin)
        XCTAssertEqual(prefs.resolvedDeletionEffect(reduceMotion: true, allowsDust: true), .none)
    }
    func testNativeDefaultsAndRoundTrip() {
        let suite = "MessagePreferencesTests." + UUID().uuidString
        let defaults = UserDefaults(suiteName: suite)!; defer { defaults.removePersistentDomain(forName: suite) }
        let prefs = NebulaMessagePreferences(defaults: defaults)
        XCTAssertTrue(prefs.enabled("direct_share")); XCTAssertTrue(prefs.enabled("voice_autoplay"))
        XCTAssertFalse(prefs.enabled("edited_pencil")); XCTAssertFalse(prefs.enabled("forward_date"))
        XCTAssertFalse(prefs.enabled("hide_profile_phone")); XCTAssertFalse(prefs.enabled("profile_photo_dc"))
        prefs.set("voice_autoplay", false); prefs.set("hide_profile_phone", true)
        let restored = NebulaMessagePreferences(defaults: defaults)
        XCTAssertFalse(restored.enabled("voice_autoplay")); XCTAssertTrue(restored.enabled("hide_profile_phone"))
        for key in ["premium_effects", "reaction_effects"] { XCTAssertTrue(prefs.enabled(key)); prefs.set(key, false); XCTAssertFalse(restored.enabled(key)) }
        prefs.set("unknown", true); XCTAssertFalse(prefs.enabled("unknown"))
        XCTAssertEqual(prefs.seekInterval, 15)
        prefs.setSeekInterval(25); XCTAssertEqual(restored.seekInterval, 25)
        prefs.setSeekInterval(20); XCTAssertEqual(restored.seekInterval, 20)
        prefs.setSeekInterval(-1); XCTAssertEqual(prefs.seekInterval, 20)
        defaults.set(999, forKey: "nebula.messages.seek_interval"); XCTAssertEqual(prefs.seekInterval, 15)
        XCTAssertFalse(prefs.enabled("pause_background_video")); XCTAssertFalse(prefs.enabled("disable_message_effects"))
        XCTAssertTrue(prefs.enabled("instant_view")); XCTAssertFalse(prefs.enabled("delete_for_all"))
        prefs.set("instant_view", false); prefs.set("delete_for_all", true)
        XCTAssertFalse(restored.enabled("instant_view")); XCTAssertTrue(restored.enabled("delete_for_all"))
        XCTAssertFalse(prefs.enabled("selection_without_author"))
        prefs.set("selection_without_author", true)
        XCTAssertTrue(restored.enabled("selection_without_author"))
        prefs.set("selection_without_author", false)
        XCTAssertFalse(restored.enabled("selection_without_author"))
    }
    func testPeerIdentifiersUseBotApiChannelOffset() {
        XCTAssertEqual(NebulaMessagePreferences.peerIdentifier(42, kind: .user, botApi: true), "42")
        XCTAssertEqual(NebulaMessagePreferences.peerIdentifier(42, kind: .group, botApi: true), "-42")
        XCTAssertEqual(NebulaMessagePreferences.peerIdentifier(42, kind: .channel, botApi: true), "-1000000000042")
        XCTAssertEqual(NebulaMessagePreferences.peerIdentifier(1234567890, kind: .channel, botApi: true), "-1001234567890")
        XCTAssertEqual(NebulaMessagePreferences.peerIdentifier(42, kind: .channel, botApi: false), "42")
        XCTAssertNil(NebulaMessagePreferences.peerIdentifier(Int64.max, kind: .channel, botApi: true))
        XCTAssertNil(NebulaMessagePreferences.peerIdentifier(0, kind: .user, botApi: false))
    }
}
