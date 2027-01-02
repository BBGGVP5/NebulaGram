import Foundation
import XCTest
@testable import NebulaSettingsContract

final class SettingsCatalogTests: XCTestCase {
    func testCatalogAndImplementationStatus() throws {
        let catalog = try SettingsCatalog.bundled()
        XCTAssertEqual(catalog.settings.count, 112)
        XCTAssertEqual(catalog.settings.filter(\.transferV1).count, 96)
        XCTAssertFalse(catalog.settings.contains(where: \.isImplementedOnIOS))
        XCTAssertEqual(catalog.settings.first { $0.key == "material_you" }?.iosStatus, "unsupported")
        XCTAssertEqual(catalog.settings.first { $0.key == "centered_chat_header" }?.defaultValue, .boolean(true))
        for setting in catalog.settings {
            if let value = setting.defaultValue { XCTAssertNoThrow(try setting.validate(value)) }
        }
    }

    func testAndroidAdditionsStayPendingOnIOS() throws {
        let catalog = try SettingsCatalog.bundled()
        for key in ["sticker_time_style", "channel_forward_count", "inline_math", "folder_unmuted_only", "swipe_actions"] {
            let setting = try XCTUnwrap(catalog.settings.first { $0.key == key })
            XCTAssertEqual(setting.iosStatus, "planned")
            XCTAssertTrue(setting.transferV1)
            XCTAssertFalse(setting.isImplementedOnIOS)
        }
    }

    func testMonetBrightnessTransfer() throws {
        let catalog = try SettingsCatalog.bundled()
        let setting = try XCTUnwrap(catalog.settings.first { $0.key == "monet_dark_brightness" })
        XCTAssertTrue(setting.transferV1)
        XCTAssertFalse(setting.isImplementedOnIOS)
        XCTAssertEqual(setting.defaultValue, .integer(100))
        for value in [50, 100, 150] { XCTAssertNoThrow(try setting.validate(.integer(value))) }
        for value in [49, 151] { XCTAssertThrowsError(try setting.validate(.integer(value))) }
    }

    func testFolderPanelStyleBoundsAndPlatformStatus() throws {
        let catalog = try SettingsCatalog.bundled()
        let setting = try XCTUnwrap(catalog.settings.first { $0.key == "folder_panel_style" })
        XCTAssertEqual(setting.defaultValue, .integer(0))
        XCTAssertEqual(setting.iosStatus, "planned")
        XCTAssertFalse(setting.transferV1)
        for value in 0...2 { XCTAssertNoThrow(try setting.validate(.integer(value))) }
        XCTAssertThrowsError(try setting.validate(.integer(-1)))
        XCTAssertThrowsError(try setting.validate(.integer(3)))
        XCTAssertThrowsError(try setting.validate(.boolean(true)))
    }

    func testTransferValidationDoesNotApplyDefaults() throws {
        let catalog = try SettingsCatalog.bundled()
        let document = SettingsDocument(settings: ["centered_chat_header": .boolean(true), "avatar_round": .integer(40)])
        try catalog.validate(document)
        let restored = try JSONDecoder().decode(SettingsDocument.self, from: JSONEncoder().encode(document))
        XCTAssertEqual(restored.settings, document.settings)
        try catalog.validate(SettingsDocument(settings: [:]))
        let invalid: [[String: SettingValue]] = [
            ["centered_chat_header": .integer(1)], ["avatar_round": .integer(101)],
            ["avatar_round": .integer(-1)], ["api_key": .string("secret")],
            ["ios_glass_style": .integer(1)], // Local iOS material settings never enter Android transfer.
            ["ios_glass_tint": .integer(30)],
            ["glass_opacity": .integer(50)], // inventoried, not enabled in legacy v1 transfer
            ["bottom_bar_order": .string(String(repeating: "🫧", count: 513))]
        ]
        for values in invalid {
            XCTAssertThrowsError(try catalog.validate(SettingsDocument(settings: values)))
        }
        let future = try JSONDecoder().decode(SettingsDocument.self, from: Data("{\"format\":\"NebulaGram-settings\",\"version\":2,\"settings\":{}}".utf8))
        XCTAssertThrowsError(try catalog.validate(future))
    }

    func testRejectsNonScalarValues() {
        for json in ["null", "[]", "{}", "1.25"] {
            XCTAssertThrowsError(try JSONDecoder().decode(SettingValue.self, from: Data(json.utf8)))
        }
    }
}
