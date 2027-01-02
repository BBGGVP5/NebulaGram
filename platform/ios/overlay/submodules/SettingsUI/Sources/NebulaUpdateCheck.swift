import Foundation

enum NebulaUpdateCheck {
    // CFBundleShortVersionString tracks the upstream Telegram client.
    static let productVersion = Bundle.main.object(forInfoDictionaryKey: "NebulaVersion") as? String ?? "1.0.0"
    private static let repository = "BBGGVP5/NebulaGram"
    static func channel(_ ru: Bool) -> String {
        #if targetEnvironment(simulator)
        return ru ? "Сборки для симулятора" : "Simulator builds"
        #else
        return ru ? "Стабильные выпуски iOS" : "Stable iOS releases"
        #endif
    }

    struct Result {
        let version: String
        let newer: Bool
        let page: String
    }
    private struct Runs: Decodable {
        struct Run: Decodable { let run_number: Int; let id: Int }
        let workflow_runs: [Run]
    }
    private struct Release: Decodable {
        struct Asset: Decodable { let name: String }
        let tag_name: String
        let assets: [Asset]
    }

    static func simulatorResult(_ data: Data, current: Int) -> Result? {
        guard let run = (try? JSONDecoder().decode(Runs.self, from: data))?.workflow_runs.first,
              run.id > 0, run.run_number > 0, current > 0 else { return nil }
        return Result(version: "#\(run.run_number)", newer: run.run_number > current,
                      page: "https://github.com/\(repository)/actions/runs/\(run.id)")
    }

    static func releaseResult(_ data: Data, current: String) -> Result? {
        guard let release = try? JSONDecoder().decode(Release.self, from: data),
              release.assets.contains(where: { $0.name.lowercased().hasSuffix(".ipa") }) else { return nil }
        let name = release.tag_name
        let version = name.hasPrefix("v") ? String(name.dropFirst()) : name
        func numbers(_ value: String) -> [Int]? {
            let parts = value.split(separator: ".", omittingEmptySubsequences: false)
            let result = parts.compactMap { Int($0) }
            return parts.count == 3 && result.count == 3 && result.allSatisfy({ $0 >= 0 }) ? result : nil
        }
        guard let installed = numbers(current), let latest = numbers(version) else { return nil }
        return Result(version: version, newer: installed.lexicographicallyPrecedes(latest),
                      page: "https://github.com/\(repository)/releases/tag/\(name)")
    }

    static func request() -> URLRequest {
        #if targetEnvironment(simulator)
        let path = "actions/workflows/ios-simulator.yml/runs?status=success&branch=main&per_page=1"
        #else
        let path = "releases/latest"
        #endif
        var request = URLRequest(url: URL(string: "https://api.github.com/repos/\(repository)/\(path)")!,
                                 cachePolicy: .reloadIgnoringLocalCacheData, timeoutInterval: 15)
        request.setValue("application/vnd.github+json", forHTTPHeaderField: "Accept")
        request.setValue("NebulaGram-iOS", forHTTPHeaderField: "User-Agent")
        request.httpShouldHandleCookies = false
        return request
    }
}
