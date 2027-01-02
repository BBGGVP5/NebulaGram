import UIKit
import AccountContext
import TelegramPresentationData

/// Values shown here come from the installed application and the pinned iOS
/// source revision. No Android version or CI run time is substituted for them.
public final class NebulaBuildInfoController: UITableViewController {
    private let russian: Bool
    private let context: AccountContext
    private let theme: PresentationTheme
    private lazy var hero = NebulaSettingsHero(symbol: "info.circle", title: russian ? "Обновления" : "Updates",
        summary: russian ? "Версия приложения и новости выпусков" : "Installed version and release news", context: context, theme: theme)
    private let sourceVersion = "13.5"
    private let sourceRevision = "4334a025cfdfcbf10ed5d98d5f07914797e7c19f"

    private var updateTask: URLSessionDataTask?
    private var checkOnOpen: Bool
    private lazy var refreshButton = UIBarButtonItem(barButtonSystemItem: .refresh, target: self, action: #selector(refresh))

    public init(context: AccountContext, russian: Bool, checkOnOpen: Bool = false) {
        self.checkOnOpen = checkOnOpen
        self.context = context
        self.theme = context.sharedContext.currentPresentationData.with { $0 }.theme
        self.russian = russian
        super.init(style: .insetGrouped)
    }
    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }

    public override func viewDidLoad() {
        super.viewDidLoad()
        navigationItem.rightBarButtonItem = refreshButton
        title = russian ? "О сборке" : "Build information"
        NebulaSettingsStyle.apply(theme: theme, to: self)
        navigationItem.leftBarButtonItem = UIBarButtonItem(barButtonSystemItem: .close, target: self, action: #selector(close))
        tableView.rowHeight = UITableView.automaticDimension
        tableView.estimatedRowHeight = 56
    }
    public override func viewDidLayoutSubviews() { super.viewDidLayoutSubviews(); hero.fit(in: tableView) }
    public override func viewWillAppear(_ animated: Bool) { super.viewWillAppear(animated); hero.setPageVisible(true) }
    public override func viewWillDisappear(_ animated: Bool) { super.viewWillDisappear(animated); hero.setPageVisible(false) }
    @objc private func close() { dismiss(animated: true) }

    private func checkForUpdates() {
        guard updateTask == nil else { return }
        #if targetEnvironment(simulator)
        let current = Bundle.main.object(forInfoDictionaryKey: "CFBundleVersion") as? String ?? ""
        #endif
        let activity = UIActivityIndicatorView(style: .medium)
        activity.startAnimating()
        navigationItem.rightBarButtonItem = UIBarButtonItem(customView: activity)
        let task = URLSession.shared.dataTask(with: NebulaUpdateCheck.request()) { [weak self] data, response, _ in
            var result: NebulaUpdateCheck.Result?
            if let data, (response as? HTTPURLResponse)?.statusCode == 200 {
                #if targetEnvironment(simulator)
                result = NebulaUpdateCheck.simulatorResult(data, current: Int(current) ?? 0)
                #else
                result = NebulaUpdateCheck.releaseResult(data, current: NebulaUpdateCheck.productVersion)
                #endif
            }
            DispatchQueue.main.async { [weak self, result] in
                guard let self, self.viewIfLoaded?.window != nil else { return }
                self.updateTask = nil
                self.navigationItem.rightBarButtonItem = self.refreshButton
                self.showResult(result)
            }
        }
        updateTask = task
        task.resume()
    }

    @objc private func refresh() { checkForUpdates() }

    private func showResult(_ result: NebulaUpdateCheck.Result?) {
        let ru = russian
        let title: String
        let detail: String
        if let result {
            title = result.newer ? (ru ? "Доступно обновление" : "Update available") : (ru ? "Установлена актуальная версия" : "Up to date")
            detail = NebulaUpdateCheck.channel(ru) + " · " + result.version
        } else {
            title = ru ? "Не удалось проверить обновления" : "Could not check for updates"
            detail = ru ? "Проверьте подключение или повторите попытку позже" : "Check your connection or try again later"
        }
        let alert = UIAlertController(title: title, message: detail, preferredStyle: .alert)
        alert.addAction(UIAlertAction(title: "OK", style: .cancel))
        if let result, let url = URL(string: result.page) {
            alert.addAction(UIAlertAction(title: ru ? "Открыть на GitHub" : "Open on GitHub", style: .default) { _ in
                UIApplication.shared.open(url)
            })
        }
        present(alert, animated: true)
    }

    public override func viewDidAppear(_ animated: Bool) {
        super.viewDidAppear(animated)
        if checkOnOpen {
            checkOnOpen = false
            checkForUpdates()
        }
    }

    deinit { updateTask?.cancel() }

    private var rows: [(String, String)] {
        let info = Bundle.main.infoDictionary ?? [:]
        let version = info["CFBundleShortVersionString"] as? String ?? sourceVersion
        let number = info["CFBundleVersion"] as? String ?? "—"
        #if arch(arm64)
        let architecture = "arm64"
        #elseif arch(x86_64)
        let architecture = "x86_64"
        #else
        let architecture = "unknown"
        #endif
        var values = [
            (russian ? "Приложение" : "Application", "NebulaGram \(NebulaUpdateCheck.productVersion)"),
            (russian ? "Канал сборки" : "Release channel", NebulaUpdateCheck.channel(russian)),
            (russian ? "Номер сборки" : "Build number", number),
            (russian ? "Архитектура" : "Architecture", architecture),
            (russian ? "Основа" : "Based on", "Telegram iOS \(version)"),
            (russian ? "Версия исходного кода" : "Source revision", sourceRevision)
        ]
        if let date = info["NebulaBuildDate"] as? String, !date.isEmpty {
            values.append((russian ? "Дата сборки" : "Build date", date))
        }
        values.append((russian ? "Новости и обновления" : "Release news", "@ngram_releases"))
        return values
    }

    public override func numberOfSections(in tableView: UITableView) -> Int { 1 }
    public override func tableView(_ tableView: UITableView, numberOfRowsInSection section: Int) -> Int { rows.count }
    public override func tableView(_ tableView: UITableView, cellForRowAt indexPath: IndexPath) -> UITableViewCell {
        let cell = tableView.dequeueReusableCell(withIdentifier: "detail") ?? UITableViewCell(style: .subtitle, reuseIdentifier: "detail")
        let row = rows[indexPath.row]
        cell.textLabel?.text = row.0
        cell.detailTextLabel?.text = row.1
        cell.detailTextLabel?.numberOfLines = 0
        cell.selectionStyle = .default
        cell.accessoryType = indexPath.row == rows.count - 1 ? .disclosureIndicator : .none
        NebulaSettingsStyle.finish(cell, theme: theme)
        return cell
    }
    public override func tableView(_ tableView: UITableView, didSelectRowAt indexPath: IndexPath) {
        tableView.deselectRow(at: indexPath, animated: true)
        if indexPath.row == rows.count - 1 {
            if let url = URL(string: "https://t.me/ngram_releases") { UIApplication.shared.open(url) }
        } else {
            UIPasteboard.general.string = rows[indexPath.row].1
        }
    }
}
