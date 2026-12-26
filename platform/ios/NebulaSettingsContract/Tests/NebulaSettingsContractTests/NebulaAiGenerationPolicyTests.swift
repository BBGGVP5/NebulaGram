import XCTest
@testable import NebulaSettingsContract

final class NebulaAiGenerationPolicyTests: XCTestCase {
    func testOptionalThinkingFieldsAreModelScoped() {
        XCTAssertNil(NebulaAiGenerationPolicy.claudeThinking("claude-3-5-haiku-latest"))
        XCTAssertNil(NebulaAiGenerationPolicy.claudeThinking("unknown-future-model"))
        XCTAssertEqual(NebulaAiGenerationPolicy.claudeThinking("claude-sonnet-4-5-20250929"), "enabled")
        XCTAssertEqual(NebulaAiGenerationPolicy.claudeThinking("claude-opus-4-8"), "adaptive")
        for name in ["models/gemini-4-neon", "gemini-4-carbon", "gemini-helium", "gemini-4-hydrogen"] {
            let config = NebulaAiGenerationPolicy.geminiConfiguration(name, temperature: 0.7, reasoning: true)
            XCTAssertNil(config["temperature"])
            XCTAssertEqual((config["thinkingConfig"] as? [String: String])?["thinkingLevel"], "MEDIUM")
            XCTAssertTrue(NebulaAiGenerationPolicy.geminiConfiguration(name, temperature: 0.7, reasoning: false).isEmpty)
        }
        for name in ["gemini-4-image", "gemini-3-live", "gemini-2.5-flash-tts"] {
            XCTAssertNil(NebulaAiGenerationPolicy.geminiThinking(name))
        }
        XCTAssertEqual(NebulaAiGenerationPolicy.geminiConfiguration("gemini-3-flash", temperature: 0.6, reasoning: false)["temperature"] as? Double, 0.6)
        XCTAssertNil(NebulaAiGenerationPolicy.geminiThinking("gemini-2.0-flash"))
        XCTAssertNil(NebulaAiGenerationPolicy.geminiThinking("gemini-2.5-flash-image"))
        XCTAssertEqual(NebulaAiGenerationPolicy.geminiThinking("models/gemini-3-pro-preview")?["thinkingLevel"] as? String, "HIGH")
        XCTAssertEqual(NebulaAiGenerationPolicy.geminiThinking("gemini-2.5-flash")?["thinkingBudget"] as? Int, 1024)
        XCTAssertFalse(NebulaAiGenerationPolicy.supportsReasoning(provider: .custom, model: "anything"))
        XCTAssertFalse(NebulaAiGenerationPolicy.supportsReasoning(provider: .openAI, model: "gpt-4.1"))
        XCTAssertTrue(NebulaAiGenerationPolicy.supportsReasoning(provider: .openAI, model: "o3"))
    }
}
