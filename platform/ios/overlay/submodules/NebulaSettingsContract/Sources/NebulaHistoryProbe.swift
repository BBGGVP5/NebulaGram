import Foundation

/// A manually armed sample of the next five chat openings. No identifiers,
/// message contents, persistent storage, timers or network requests.
public final class NebulaHistoryProbe {
    public static let shared = NebulaHistoryProbe()
    public struct Snapshot {
        public let active: Bool
        public let milliseconds: [Int]
    }
    public struct Ticket {
        fileprivate let generation: UInt
        fileprivate let started: TimeInterval
    }

    private let lock = NSLock()
    private var active = false
    private var generation: UInt = 0
    private var milliseconds: [Int] = []

    public func setEnabled(_ enabled: Bool) {
        lock.lock(); defer { lock.unlock() }
        generation &+= 1
        active = enabled
        if enabled { milliseconds.removeAll() }
    }

    public func snapshot() -> Snapshot {
        lock.lock(); defer { lock.unlock() }
        return Snapshot(active: active, milliseconds: milliseconds)
    }

    public func begin() -> Ticket? {
        lock.lock(); defer { lock.unlock() }
        guard active else { return nil }
        return Ticket(generation: generation, started: ProcessInfo.processInfo.systemUptime)
    }

    public func finish(_ ticket: Ticket) {
        let elapsed = ProcessInfo.processInfo.systemUptime - ticket.started
        lock.lock(); defer { lock.unlock() }
        guard active, ticket.generation == generation else { return }
        milliseconds.append(Int(max(0, elapsed * 1000).rounded()))
        if milliseconds.count == 5 { active = false }
    }
}
