import Foundation
import XCTest
@testable import NebulaSettingsContract

final class MoneyAndAppearanceTests: XCTestCase {
    func testOriginalAmountAndUTF16Bounds() throws {
        let text = "🎾 Призовые $10 млн за год"
        let expected = (text as NSString).range(of: "$10 млн")
        for index in expected.location ..< NSMaxRange(expected) {
            let item = try XCTUnwrap(NebulaMoney.find(text, at: index))
            XCTAssertEqual(item.label, "$10 млн")
            XCTAssertEqual(item.range, expected)
            XCTAssertEqual(item.currency, "USD")
            XCTAssertEqual(item.amount, 10_000_000)
            let result = try XCTUnwrap(item.convert(["USD": 1, "RUB": 82.9997557], to: "RUB"))
            XCTAssertEqual(result, "≈ 829\u{202f}997\u{202f}557 ₽")
        }
        XCTAssertNil(NebulaMoney.find(text, at: expected.location - 1))
        XCTAssertNil(NebulaMoney.find(text, at: NSMaxRange(expected)))
    }

    func testSuffixesPunctuationAndInvalidRates() throws {
        XCTAssertEqual(NebulaMoney.find("1\u{a0}234,50 €", at: 1)?.amount, 1234.5)
        XCTAssertEqual(NebulaMoney.find("USD 12,300.55", at: 8)?.amount, 12300.55)
        XCTAssertEqual(NebulaMoney.find("2,5 млрд рублей", at: 3)?.amount, 2.5e9)
        XCTAssertEqual(NebulaMoney.find("20 тыс. тенге", at: 6)?.currency, "KZT")
        XCTAssertNil(NebulaMoney.find("name$10", at: 5))
        XCTAssertNil(NebulaMoney.find("100 USDX", at: 2))
        XCTAssertNil(NebulaMoney.find("123", at: 1))
        let item = try XCTUnwrap(NebulaMoney.find("10 €", at: 0))
        XCTAssertNil(item.convert(["EUR": 1], to: "EUR"))
        XCTAssertNil(item.convert(["EUR": 1], to: "RUB"))
        XCTAssertNil(item.convert(["EUR": 0, "RUB": 5], to: "RUB"))
        XCTAssertNil(item.convert(["EUR": 1, "RUB": .infinity], to: "RUB"))
    }

    func testSelectionPersistenceAndTransfer() throws {
        let name = "test.nebula.expressive.\(UUID().uuidString)"
        let defaults = try XCTUnwrap(UserDefaults(suiteName: name))
        defer { defaults.removePersistentDomain(forName: name) }
        let store = NebulaSettingsStore(defaults: defaults)
        XCTAssertFalse(store.expressive)
        XCTAssertTrue(store.tapCurrency)
        let options: [String: SettingValue] = [
            "expressive_design": .boolean(true), "expressive_color": .integer(4),
            "expressive_vectors": .boolean(false), "expressive_wallpaper": .integer(10),
            "expressive_profile_gift": .integer(4), "tap_currency": .boolean(false),
            "expressive_low_memory": .boolean(true), "expressive_120hz": .boolean(true)
        ]
        for (key, value) in options { try store.set(value, for: key) }
        XCTAssertThrowsError(try store.set(.integer(11), for: "expressive_wallpaper"))
        let restored = NebulaSettingsStore(defaults: defaults)
        XCTAssertTrue(restored.expressive)
        XCTAssertEqual(restored.expressiveColor, 4)
        XCTAssertFalse(restored.expressiveVectors)
        XCTAssertEqual(restored.expressiveWallpaper, 10)
        XCTAssertEqual(restored.expressiveGift, 4)
        XCTAssertTrue(restored.expressiveFast)
        XCTAssertTrue(restored.expressiveLowMemory)
        XCTAssertFalse(restored.tapCurrency)
        XCTAssertEqual(try restored.previewImport(restored.exportData()).activeKeys, Set(options.keys))
    }
    func testOptionalTimings() throws {
        let probe = NebulaHistoryProbe()
        XCTAssertNil(probe.begin())
        probe.setEnabled(true)
        let stale = try XCTUnwrap(probe.begin())
        probe.setEnabled(false)
        probe.setEnabled(true)
        probe.finish(stale)
        XCTAssertTrue(probe.snapshot().milliseconds.isEmpty)
        for _ in 0 ..< 5 { probe.finish(try XCTUnwrap(probe.begin())) }
        XCTAssertFalse(probe.snapshot().active)
        XCTAssertEqual(probe.snapshot().milliseconds.count, 5)
        XCTAssertNil(probe.begin())
    }
}
