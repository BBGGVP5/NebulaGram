import XCTest
@testable import NebulaSettingsContract

final class NebulaMissedPromptTests: XCTestCase {
    func testSkipsEmptyAndRespectsCap() {
        let items = [
            NebulaMissedPrompt.Item(sender: "Alice", text: "   "),
            NebulaMissedPrompt.Item(sender: "Bob", text: "Meeting at 15:00\nsharp"),
            NebulaMissedPrompt.Item(sender: "", text: "Link: https://example.com")
        ]
        let req = NebulaMissedPrompt.build(items)
        XCTAssertEqual(req.used, 2)
        XCTAssertEqual(req.total, 2)
        XCTAssertFalse(req.truncated)
        XCTAssertEqual(req.input, "Bob: Meeting at 15:00 sharp\n?: Link: https://example.com\n")
    }

    func testTruncatesLongBacklog() {
        let items = (0..<250).map { NebulaMissedPrompt.Item(sender: "U\($0)", text: "Message number \($0)") }
        let req = NebulaMissedPrompt.build(items)
        XCTAssertEqual(req.used, NebulaMissedPrompt.maxMessages)
        XCTAssertEqual(req.total, 250)
        XCTAssertTrue(req.truncated)
    }

    func testBulletParsingAndLanguageSanitization() {
        let parsed = NebulaMissedPrompt.bullets("Summary:\n- **Decision**: ship Friday\n2. Ask Alex about build\n• Check link\n")
        XCTAssertEqual(parsed, ["Decision: ship Friday", "Ask Alex about build", "Check link"])
        XCTAssertTrue(NebulaMissedPrompt.instruction(language: "ru").contains("'ru'"))
        XCTAssertTrue(NebulaMissedPrompt.instruction(language: "bad;inject").contains("'en'"))
    }
}
