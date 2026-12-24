import UIKit
import AccountContext
import TelegramCore
import TelegramPresentationData
import SwiftSignalKit

public func nebulaAwards(context: AccountContext) -> UIViewController {
    return UINavigationController(rootViewController: NebulaAwardsController(context: context))
}

private final class NebulaAwardsController: UITableViewController {
    private let goals = [[1,5,10,25,50,100,250,500], [1,50,250,1000,2500,5000,10000,50000], [1,3,7,14,30,60,180,365], [1,5,20,50,100,250,500,1000]]
    private let context: AccountContext
    private let ru: Bool
    private let work = MetaDisposable()
    private var counts: [Int] = []
    private var dates: [String: Date] = [:]
    private var names: [String] { ru ? ["👋 Новые знакомства", "💬 Красноречие", "🔥 На связи", "⭐ В избранном"] : ["👋 New connections", "💬 Eloquence", "🔥 In touch", "⭐ Saved"] }
    private var units: [String] { ru ? ["Личные чаты с исходящими", "Отправленные сообщения", "Дни отправки (UTC)", "Сообщения в избранном"] : ["Private chats messaged", "Messages sent", "Days active (UTC)", "Saved messages"] }
    init(context: AccountContext) {
        self.context = context
        self.ru = context.sharedContext.currentPresentationData.with { $0.strings.baseLanguageCode.hasPrefix("ru") }
        super.init(style: .insetGrouped)
    }
    required init?(coder: NSCoder) { fatalError() }
    deinit { work.dispose() }
    override func viewDidLoad() {
        super.viewDidLoad()
        navigationItem.leftBarButtonItem = UIBarButtonItem(barButtonSystemItem: .close, target: self, action: #selector(closeAwards))
        title = ru ? "Достижения" : "Achievements"
        let spinner = UIActivityIndicatorView(style: .medium)
        spinner.startAnimating()
        tableView.backgroundView = spinner
        let account = context.account
        let key = "nebula.awards.\(account.testingEnvironment).\(account.peerId.toInt64())"
        work.set((account.nebulaAwardCounts() |> deliverOnMainQueue).start(next: { [weak self] values in
            guard let self, values.count == 4 else { return }
            self.counts = values
            self.dates = UserDefaults.standard.dictionary(forKey: key) as? [String: Date] ?? [:]
            var unlocked = false
            for group in self.goals.indices {
                for stage in self.goals[group].indices where values[group] >= self.goals[group][stage] {
                    let id = String(group * 8 + stage)
                    if self.dates[id] == nil { self.dates[id] = Date(); unlocked = true }
                }
            }
            UserDefaults.standard.set(self.dates, forKey: key)
            self.tableView.backgroundView = nil
            self.navigationItem.prompt = (self.ru ? "Получено: " : "Unlocked: ") + "\(self.dates.count) / 32"
            self.tableView.reloadData()
            if unlocked { self.celebrate() }
        }))
    }
    @objc private func closeAwards() { dismiss(animated: true) }
    override func numberOfSections(in tableView: UITableView) -> Int { counts.count }
    override func tableView(_ tableView: UITableView, numberOfRowsInSection section: Int) -> Int { goals[section].count }
    override func tableView(_ tableView: UITableView, titleForHeaderInSection section: Int) -> String? { names[section] }
    override func tableView(_ tableView: UITableView, titleForFooterInSection section: Int) -> String? {
        section == 3 ? (ru ? "По локальной истории. Дата — первое обнаружение награды." : "Local history. Dates show first discovery.") : nil
    }
    override func tableView(_ tableView: UITableView, cellForRowAt path: IndexPath) -> UITableViewCell {
        let cell = UITableViewCell(style: .subtitle, reuseIdentifier: nil)
        let goal = goals[path.section][path.row]
        let date = dates[String(path.section * 8 + path.row)]
        let medal = date == nil ? "🔒" : ["🥉","🥉","🥈","🥈","🥇","🥇","🏅","🏆"][path.row]
        cell.textLabel?.text = "\(medal)  \(units[path.section]) · \(goal)"
        cell.textLabel?.numberOfLines = 0
        cell.detailTextLabel?.text = date.map { DateFormatter.localizedString(from: $0, dateStyle: .medium, timeStyle: .none) } ?? "\(counts[path.section]) / \(goal)"
        let bar = UIProgressView(progressViewStyle: .default)
        bar.frame.size.width = 66
        bar.progressTintColor = .systemPurple
        bar.progress = date == nil ? min(1, Float(counts[path.section]) / Float(goal)) : 1
        cell.accessoryView = bar
        cell.selectionStyle = .none
        return cell
    }
    override func tableView(_ tableView: UITableView, didSelectRowAt path: IndexPath) {
        let goal = goals[path.section][path.row]
        let date = dates[String(path.section * 8 + path.row)]
        let detail = date.map { DateFormatter.localizedString(from: $0, dateStyle: .long, timeStyle: .none) } ?? (ru ? "Ещё: \(goal - counts[path.section])" : "Remaining: \(goal - counts[path.section])")
        let alert = UIAlertController(title: names[path.section], message: "\(units[path.section]): \(counts[path.section]) / \(goal)\n\(detail)", preferredStyle: .alert)
        alert.addAction(UIAlertAction(title: "OK", style: .default))
        present(alert, animated: true)
        if date != nil { celebrate() }
    }
    private func celebrate() {
        guard !UIAccessibility.isReduceMotionEnabled, let host = navigationController?.view else { return }
        for i in 0..<36 {
            let piece = UIView(frame: CGRect(x: CGFloat.random(in: 0...host.bounds.width), y: -15, width: 6, height: 11))
            piece.isUserInteractionEnabled = false
            piece.backgroundColor = [UIColor.systemOrange, .systemPink, .systemPurple, .systemTeal][i % 4]
            host.addSubview(piece)
            UIView.animate(withDuration: 1.45, delay: Double(i % 9) * 0.05, options: [.curveEaseIn], animations: {
                piece.center.y = host.bounds.height + 15
                piece.transform = CGAffineTransform(rotationAngle: CGFloat.random(in: -3...3))
            }, completion: { _ in piece.removeFromSuperview() })
        }
    }
}
