import Foundation
import UIKit
import Security
import NebulaLink
import Postbox
import TelegramCore
import SwiftSignalKit

// App-scoped SOCKS5 bridge. No VPN, credential-field interception or Telegram session export.
public final class NebulaLinkService: NSObject {
    public static let shared = NebulaLinkService()
    private let queue = DispatchQueue(label: "app.nebulagram.nebulalink")
    private let probeQueue = DispatchQueue(label: "app.nebulagram.nebulalink.probes")
    private var progressSink: NebulaProbeProgressSink?
    private var accountManager: AccountManager<TelegramAccountManagerTypes>?
    private var initialized = false
    private let connectionQueue = DispatchQueue(label: "app.nebulagram.nebulalink.connection")
    // Intent lives on main. A slow start may finish after the user chose direct login.
    private var wanted = UserDefaults.standard.bool(forKey: "nebula.link.wanted")
    private var connectionID = 0
    private var starting = false
    private var timer: DispatchSourceTimer?
    private var owned: ProxyServerSettings?
    private var previous: ProxySettings?
    private let proxyDisposable = MetaDisposable()
    private var routing = false
    private var routeActions: [(@escaping () -> Void) -> Void] = []
    public static let probeProgress = Notification.Name("NebulaLinkProbeProgress")
    public static let statusChanged = Notification.Name("NebulaLinkStatusChanged")
    /// Auto-select state from the core: picked server, its latency, progress.
    public static let autoChanged = Notification.Name("NebulaLinkAutoChanged")
    // Updated/read on main only. 'connected' means local proxy enabled, not APNs delivery.
    public private(set) var state = "disconnected"

    public private(set) var activeServerName: String?

    private override init() {
        super.init()
        NotificationCenter.default.addObserver(self, selector: #selector(resume), name: UIApplication.didBecomeActiveNotification, object: nil)
    }

    public func configure(accountManager: AccountManager<TelegramAccountManagerTypes>) {
        dispatchPrecondition(condition: .onQueue(.main))
        guard self.accountManager == nil else { return }
        self.accountManager = accountManager
        if let data = Self.readLease(), let lease = try? JSONDecoder().decode(Lease.self, from: data) {
            owned = lease.owned
            previous = lease.previous
        }
        // Restore only our stale loopback lease; never disable a manually selected proxy.
        enqueueRoute { done in
            self.restoreProxy { done(); self.resume() }
        }
    }

    private struct Lease: Codable { let owned: ProxyServerSettings; let previous: ProxySettings }
    private static var keychainQuery: [String: Any] {
        [kSecClass as String: kSecClassGenericPassword, kSecAttrService as String: "app.nebulagram.proxy-lease", kSecAttrAccount as String: "previous-proxy"]
    }
    private static func readLease() -> Data? {
        var query = keychainQuery
        query[kSecReturnData as String] = true
        var result: CFTypeRef?
        return SecItemCopyMatching(query as CFDictionary, &result) == errSecSuccess ? result as? Data : nil
    }
    private static func writeLease(_ data: Data) -> Bool {
        let values: [String: Any] = [kSecValueData as String: data, kSecAttrAccessible as String: kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly]
        let status = SecItemUpdate(keychainQuery as CFDictionary, values as CFDictionary)
        if status == errSecSuccess { return true }
        guard status == errSecItemNotFound else { return false }
        return SecItemAdd(keychainQuery.merging(values) { _, b in b } as CFDictionary, nil) == errSecSuccess
    }

    private func initializeCore() throws {
        if initialized { return }
        var directory = try FileManager.default.url(for: .applicationSupportDirectory, in: .userDomainMask, appropriateFor: nil, create: true).appendingPathComponent("NebulaLink", isDirectory: true)
        try FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true,
                                               attributes: [.protectionKey: FileProtectionType.completeUntilFirstUserAuthentication, .posixPermissions: 0o700])
        var resourceValues = URLResourceValues(); resourceValues.isExcludedFromBackup = true
        try directory.setResourceValues(resourceValues)
        _ = try Self.raw("core.init", ["dir": directory.path, "os": "iOS", "os_version": ProcessInfo.processInfo.operatingSystemVersionString, "model": "iPhone/iPad", "user_agent": "NebulaGram/iOS"])
        _ = try Self.raw("settings.set", ["mode": "proxy"])
        let sink = NebulaProbeProgressSink()
        progressSink = sink
        NebulalinkSetEventSink(sink)
        initialized = true
    }
    private enum Failure: Error { case core, input, unavailable }
    private static func raw(_ method: String, _ payload: [String: Any] = [:]) throws -> Any {
        let data = try JSONSerialization.data(withJSONObject: payload)
        guard let json = String(data: data, encoding: .utf8) else { throw Failure.input }
        let response = NebulalinkCall(method, json)
        guard let bytes = response.data(using: .utf8),
              let object = try JSONSerialization.jsonObject(with: bytes) as? [String: Any], object["ok"] as? Bool == true else { throw Failure.core }
        return object["data"] ?? [:]
    }

    @objc private func resume() {
        guard accountManager != nil else { return }
        if wanted && !starting && state != "connected" {
            call("tunnel.start") { _ in }
            let attempt = connectionID
            DispatchQueue.main.asyncAfter(deadline: .now() + 60) { [weak self] in
                guard let self, self.connectionID == attempt, self.starting else { return }
                self.call("tunnel.stop") { _ in }
            }
        }
        queue.async { [weak self] in
            guard let self else { return }
            do {
                try self.initializeCore()
                self.refreshStatus()
            } catch { self.publish("failed") }
            if self.timer == nil {
                let timer = DispatchSource.makeTimerSource(queue: self.queue)
                timer.schedule(deadline: .now() + 3, repeating: 3)
                timer.setEventHandler { [weak self] in self?.refreshStatus() }
                self.timer = timer; timer.resume()
            }
        }
    }

    public func call(_ method: String, payload: [String: Any] = [:], completion: @escaping (Result<Any, Error>) -> Void) {
        dispatchPrecondition(condition: .onQueue(.main))
        guard accountManager != nil else { completion(.failure(Failure.unavailable)); return }
        if method == "tunnel.stop" {
            connectionID &+= 1
            wanted = false
            starting = false
            UserDefaults.standard.set(false, forKey: "nebula.link.wanted")
            queue.async {
                if self.initialized {
                    self.connectionQueue.async { _ = try? Self.raw("tunnel.stop") }
                }
            }
            // Restore Telegram's route without waiting behind a slow probe.
            enqueueRoute { done in
                self.restoreProxy { self.publish("disconnected"); completion(.success([:])); done() }
            }
            return
        }
        if method == "tunnel.start" || method == "onboarding.connect" {
            guard !starting else { completion(.failure(Failure.unavailable)); return }
            connectionID &+= 1
            let id = connectionID
            starting = true
            wanted = true
            UserDefaults.standard.set(false, forKey: "nebula.link.wanted")
            publish("connecting")
            let finished: (Result<Any, Error>) -> Void = { result in
                DispatchQueue.main.async {
                    guard self.connectionID == id else { completion(.failure(Failure.unavailable)); return }
                    self.starting = false
                    switch result {
                    case let .success(value):
                        self.queue.async {
                            self.refreshStatus { installed in
                                guard self.connectionID == id else { completion(.failure(Failure.unavailable)); return }
                                completion(installed ? .success(value) : .failure(Failure.core))
                            }
                        }
                    case .failure:
                        self.wanted = false
                        self.publish("failed")
                        completion(.failure(Failure.core))
                    }
                }
            }
            queue.async {
                do { try self.initializeCore() } catch { finished(.failure(error)); return }
                self.connectionQueue.async {
                    finished(Result { try Self.raw(method, payload) })
                }
            }
            return
        }
        queue.async {
            do {
                try self.initializeCore()
                // Initialization is serialized above. A synchronous probe must never occupy
                // the control queue used by stop, selection, status or probe.cancel.
                // Auto measures the whole list and can take a minute: it gets the
                // probe queue too, so stop and status stay responsive meanwhile.
                if method == "probe.servers" || method == "probe.url" || method == "auto.set" || method == "auto.check" {
                    self.probeQueue.async {
                        do {
                            let result = try Self.raw(method, payload)
                            DispatchQueue.main.async { completion(.success(result)) }
                        } catch {
                            DispatchQueue.main.async { completion(.failure(Failure.core)) }
                        }
                    }
                    return
                }
                let result = try Self.raw(method, payload)
                if method.hasPrefix("tunnel.") {
                    self.refreshStatus { routed in completion(routed ? .success(result) : .failure(Failure.core)) }
                } else { DispatchQueue.main.async { completion(.success(result)) } }
            } catch {
                self.refreshStatus()
                DispatchQueue.main.async { completion(.failure(Failure.core)) }
            }
        }
    }

    private func publish(_ value: String, serverName: String? = nil) {
        DispatchQueue.main.async {
            let name = value == "connected" ? serverName : nil
            guard self.state != value || self.activeServerName != name else { return }
            self.activeServerName = name
            self.state = value
            NotificationCenter.default.post(name: Self.statusChanged, object: self)
        }
    }
    private func refreshStatus(completion: ((Bool) -> Void)? = nil) {
        guard initialized, let status = (try? Self.raw("tunnel.status")) as? [String: Any] else {
            DispatchQueue.main.async { completion?(false) }; return
        }
        let value = (status["state"] as? String) ?? "failed"
        let name = (status["server"] as? [String: Any])?["name"] as? String
        let port = (status["socks_port"] as? Int) ?? 0
        let settings = (try? Self.raw("settings.get")) as? [String: Any]
        let routeCalls = (settings?["route_calls"] as? Bool) ?? false
        DispatchQueue.main.async {
            self.enqueueRoute { done in
                guard self.wanted, !self.starting else { completion?(false); done(); return }
                if value == "connected", (1...65535).contains(port) {
                    let id = self.connectionID
                    self.installProxy(port: Int32(port), routeCalls: routeCalls) { ok in
                        guard self.connectionID == id else { completion?(false); done(); return }
                        if ok && !UserDefaults.standard.bool(forKey: "nebula.link.wanted") {
                            UserDefaults.standard.set(true, forKey: "nebula.link.wanted")
                        }
                        self.publish(ok ? "connected" : "failed", serverName: name); completion?(ok); done()
                    }
                } else {
                    self.restoreProxy { self.publish(value); completion?(false); done() }
                }
            }
        }
    }
    private func enqueueRoute(_ action: @escaping (@escaping () -> Void) -> Void) {
        routeActions.append(action)
        drainRoutes()
    }
    private func drainRoutes() {
        guard !routing, !routeActions.isEmpty else { return }
        routing = true
        let action = routeActions.removeFirst()
        action { self.routing = false; self.drainRoutes() }
    }
    private func installProxy(port: Int32, routeCalls: Bool, completion: @escaping (Bool) -> Void) {
        guard let manager = accountManager else { completion(false); return }
        let proxy = ProxyServerSettings(host: "127.0.0.1", port: port, connection: .socks5(username: nil, password: nil))
        if owned == proxy {
            var active = false
            proxyDisposable.set((updateProxySettingsInteractively(accountManager: manager) { current in
                active = current.effectiveActiveServer == proxy
                return current
            } |> deliverOnMainQueue).start(completed: { completion(active) }))
            return
        }
        // AccountManager serializes native settings updates. Only public proxy preferences are touched.
        var saved: ProxySettings?
        let former = owned
        let original = previous
        proxyDisposable.set((updateProxySettingsInteractively(accountManager: manager) { current in
            let restore = former != nil && current.activeServer == former ? (original ?? current) : current
            guard let data = try? JSONEncoder().encode(Lease(owned: proxy, previous: restore)), Self.writeLease(data) else { return current }
            saved = restore
            var updated = current
            if let former = former, original?.servers.contains(former) != true { updated.servers.removeAll { $0 == former } }
            if !updated.servers.contains(proxy) { updated.servers.append(proxy) }
            updated.enabled = true; updated.activeServer = proxy
            updated.useForCalls = routeCalls
            return updated
        } |> deliverOnMainQueue).start(completed: {
            if let saved = saved { self.previous = saved; self.owned = proxy }
            completion(saved != nil)
        }))
    }
    private func restoreProxy(completion: @escaping () -> Void) {
        guard let manager = accountManager, let owned = owned else { completion(); return }
        let previous = self.previous
        proxyDisposable.set((updateProxySettingsInteractively(accountManager: manager) { current in
            guard current.activeServer == owned else { return current }
            var updated = current
            updated.enabled = previous?.enabled ?? false
            updated.activeServer = previous?.activeServer
            updated.useForCalls = previous?.useForCalls ?? current.useForCalls
            if previous?.servers.contains(owned) != true { updated.servers.removeAll { $0 == owned } }
            return updated
        } |> deliverOnMainQueue).start(completed: {
            self.owned = nil; self.previous = nil
            SecItemDelete(Self.keychainQuery as CFDictionary)
            completion()
        }))
    }
}

// gomobile emits an ObjC class and protocol named NebulalinkEventSink;
// Swift imports the protocol as NebulalinkEventSinkProtocol.
private final class NebulaProbeProgressSink: NSObject, NebulalinkEventSinkProtocol {
    func onEvent(_ json: String?) {
        guard let bytes = json?.data(using: .utf8),
              let event = (try? JSONSerialization.jsonObject(with: bytes)) as? [String: Any],
              let name = event["event"] as? String,
              let progress = event["data"] as? [String: Any] else { return }
        if name == "auto.status" {
            DispatchQueue.main.async {
                NotificationCenter.default.post(name: NebulaLinkService.autoChanged,
                                                object: NebulaLinkService.shared, userInfo: progress)
            }
            return
        }
        guard name == "probe.progress" else { return }
        // No payload logging: other core events may contain subscription credentials.
        DispatchQueue.main.async {
            NotificationCenter.default.post(name: NebulaLinkService.probeProgress,
                                            object: NebulaLinkService.shared, userInfo: progress)
        }
    }
}
