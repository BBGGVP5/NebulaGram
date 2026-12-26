import UIKit
import NebulaSettingsContract

public final class NebulaLinkController: UITableViewController, UITextFieldDelegate {
    private let ru: Bool
    private let theme: NebulaLinkTheme?
    private let continueAction: (() -> Void)?
    private let overview = NebulaLinkOverviewView()
    private let introduction: UIView?
    private let introductionVisibility: ((Bool) -> Void)?
    private let header = UIStackView()
    private let input = UITextField()
    private var inputLens: NebulaEntryLens?
    private let explanation = UILabel()
    // Only the pre-login sheet receives these views; Settings owns its existing hero.
    private var orbit: NebulaLinkEntryArt?
    private weak var entryHint: UILabel?
    private var servers: [[String: Any]] = []
    private enum Page: Int { case servers, subscriptions, settings }
    private var pageMode: Page?
    private var isHome: Bool { continueAction == nil && pageMode == nil }
    private var needsRefresh = false
    private var menuTitles: [String] {
        [text("Серверы", "Servers"), text("Подписки", "Subscriptions"), text("Настройки соединения", "Connection settings")]
    }
    private func shows(_ section: Int) -> Bool {
        guard let pageMode else { return true }
        switch pageMode {
        case .subscriptions: return section == 0
        case .servers: return section == 1 || section == 2
        case .settings: return section == 3
        }
    }
    private func openPage(_ page: Page) {
        guard !busy else { return }
        let controller = NebulaLinkController(russian: ru, theme: theme)
        controller.pageMode = page
        needsRefresh = true
        navigationController?.pushViewController(controller, animated: true)
    }
    @objc private func more() {
        let sheet = UIAlertController(title: "NebulaLink", message: explanation.text, preferredStyle: .actionSheet)
        sheet.addAction(UIAlertAction(title: text("Добавить ключ или подписку", "Import key or subscription"), style: .default) { [weak self] _ in
            self?.openPage(.subscriptions)
        })
        sheet.addAction(UIAlertAction(title: text("Маршрутизация", "Routing"), style: .default) { [weak self] _ in
            guard let self else { return }
            self.navigationController?.pushViewController(NebulaRoutingController(russian: self.ru), animated: true)
        })
        sheet.addAction(UIAlertAction(title: text("Отмена", "Cancel"), style: .cancel))
        sheet.popoverPresentationController?.barButtonItem = navigationItem.rightBarButtonItem
        present(sheet, animated: true)
    }
    private func updateOverview() {
        let chosen = servers.first(where: { $0["id"] as? String == selected })?["name"] as? String
        let name = (service.activeServerName ?? chosen)?.trimmingCharacters(in: .whitespacesAndNewlines)
        overview.update(state: service.state, busy: busy, hasSelection: !selected.isEmpty || (autoEnabled && !servers.isEmpty),
                        russian: ru, serverName: name?.isEmpty == false ? name : nil)
    }
    private var selected = ""
    private var serverSort = "default"
    private var page = 1
    private var pages = 1
    private var busy = false
    private var message = ""
    private var probeText = ""
    private var probeRequestId: String?
    private var probeCancelling = false
    private var probeCompleted = 0
    private var probeTotal = 0
    private var urlProbeId: String?
    /// Last auto-select state from the core ("auto.status").
    private var autoState: [String: Any] = [:]
    private var autoEnabled: Bool { autoState["enabled"] as? Bool ?? false }
    private var componentVersions: [String: String] = [:]
    private let service = NebulaLinkService.shared

    public init(russian: Bool, theme: NebulaLinkTheme? = nil, introduction: UIView? = nil, introductionVisibility: ((Bool) -> Void)? = nil, continueAction: (() -> Void)? = nil) {
        ru = russian
        self.theme = theme
        self.introduction = introduction; self.introductionVisibility = introductionVisibility
        self.continueAction = continueAction
        super.init(style: .insetGrouped)
    }
    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }
    private func text(_ russian: String, _ english: String) -> String { ru ? russian : english }
    public override func viewDidLoad() {
        super.viewDidLoad()
        title = "NebulaLink"
        if let theme {
            overrideUserInterfaceStyle = theme.dark ? .dark : .light
            view.backgroundColor = theme.background
            tableView.backgroundColor = theme.background
            view.tintColor = theme.accent
            let appearance = UINavigationBarAppearance()
            appearance.configureWithOpaqueBackground()
            appearance.backgroundColor = theme.background
            appearance.titleTextAttributes = [.foregroundColor: theme.text]
            navigationItem.standardAppearance = appearance
            navigationItem.scrollEdgeAppearance = appearance
            navigationItem.compactAppearance = appearance
            navigationController?.navigationBar.tintColor = theme.accent
            input.textColor = theme.text
            overview.theme = theme
        }
        navigationItem.leftBarButtonItem = continueAction == nil
            ? UIBarButtonItem(barButtonSystemItem: .close, target: self, action: #selector(close))
            : UIBarButtonItem(title: text("Пропустить", "Skip"), style: .plain, target: self, action: #selector(close))
        if let pageMode {
            title = menuTitles[pageMode.rawValue]
            navigationItem.leftBarButtonItem = nil
        } else if isHome {
            navigationItem.rightBarButtonItem = UIBarButtonItem(image: UIImage(systemName: "ellipsis"), style: .plain, target: self, action: #selector(more))
            navigationItem.rightBarButtonItem?.accessibilityLabel = text("Ещё", "More")
        }
        input.placeholder = text("Подписка или ключ сервера", "Subscription or server key")
        input.autocapitalizationType = .none
        input.autocorrectionType = .no
        input.spellCheckingType = .no
        input.keyboardType = .URL
        input.clearButtonMode = .whileEditing
        input.textContentType = .none
        input.delegate = self
        input.accessibilityIdentifier = "NebulaLink.Subscription"
        explanation.numberOfLines = 0
        explanation.font = .preferredFont(forTextStyle: .subheadline)
        explanation.adjustsFontForContentSizeCategory = true
        explanation.textColor = .secondaryLabel
        explanation.text = text("Только трафик Telegram, без системного VPN. Вставьте свою подписку или ключ. Ссылку получает указанный вами сервер подписки; она не отправляется разработчикам NebulaGram.", "Telegram traffic only, without a system VPN. Paste your subscription or key. Subscription URLs are requested from the server you specify, not sent to NebulaGram developers.")
        refreshControl = UIRefreshControl()
        refreshControl?.addTarget(self, action: #selector(refreshSubscriptions), for: .valueChanged)
        tableView.keyboardDismissMode = .interactive
        tableView.rowHeight = UITableView.automaticDimension
        tableView.estimatedRowHeight = 60
        header.axis = .vertical; header.spacing = 0
        if let introduction { header.addArrangedSubview(introduction) }
        if continueAction != nil {
            let hero = NebulaLinkEntryArt()
            orbit = hero
            header.addArrangedSubview(hero)
            let heading = UILabel()
            heading.font = UIFontMetrics(forTextStyle: .title1).scaledFont(for: .systemFont(ofSize: 26, weight: .bold))
            heading.numberOfLines = 0
            heading.textAlignment = .center
            heading.adjustsFontForContentSizeCategory = true
            heading.textColor = theme?.text ?? .label
            heading.text = text("Подключите NebulaLink", "Connect NebulaLink")
            heading.accessibilityTraits = .header
            let optional = UILabel()
            entryHint = optional
            optional.textAlignment = .center
            input.font = .preferredFont(forTextStyle: .body)
            input.adjustsFontForContentSizeCategory = true
            input.accessibilityLabel = input.placeholder
            input.smartQuotesType = .no
            input.smartDashesType = .no
            input.smartInsertDeleteType = .no
            input.keyboardAppearance = .default
            input.returnKeyType = .done
            input.backgroundColor = .clear
            inputLens = NebulaEntryLens(surface: theme?.background ?? .secondarySystemGroupedBackground,
                                         accent: theme?.accent ?? view.tintColor ?? .systemBlue, first: input)
            input.leftView = UIView(frame: CGRect(x: 0, y: 0, width: 12, height: 1))
            input.leftViewMode = .always
            input.addTarget(self, action: #selector(entryFocused), for: .editingDidBegin)
            input.addTarget(self, action: #selector(entryEdited), for: .editingChanged)
            input.addTarget(self, action: #selector(entryDone), for: .editingDidEndOnExit)
            optional.text = text("Необязательный шаг · подключение можно настроить позже", "Optional step · set up a connection later")
            optional.font = .preferredFont(forTextStyle: .footnote)
            optional.adjustsFontForContentSizeCategory = true
            optional.numberOfLines = 0
            optional.textColor = .secondaryLabel
            optional.translatesAutoresizingMaskIntoConstraints = false
            let container = UIView()
            heading.translatesAutoresizingMaskIntoConstraints = false
            container.addSubview(heading)
            container.addSubview(optional)
            NSLayoutConstraint.activate([
                heading.topAnchor.constraint(equalTo: container.topAnchor),
                heading.leadingAnchor.constraint(equalTo: container.leadingAnchor, constant: 20),
                heading.trailingAnchor.constraint(equalTo: container.trailingAnchor, constant: -20),
                optional.leadingAnchor.constraint(equalTo: container.leadingAnchor, constant: 20),
                optional.trailingAnchor.constraint(equalTo: container.trailingAnchor, constant: -20),
                optional.topAnchor.constraint(equalTo: heading.bottomAnchor, constant: 6),
                optional.bottomAnchor.constraint(equalTo: container.bottomAnchor, constant: -4)
            ])
            header.addArrangedSubview(container)
        }
        if pageMode == nil {
            header.addArrangedSubview(overview)
            tableView.tableHeaderView = header
        }
        overview.onAction = { [weak self] in
            guard let self = self, !self.busy else { return }
            self.view.endEditing(true)
            if self.service.state == "connected" || self.service.state == "connecting" {
                self.request("tunnel.stop")
            } else if self.autoEnabled {
                // No id: the core measures the list and connects to the fastest.
                self.request("tunnel.start")
            } else if !self.selected.isEmpty {
                self.request("tunnel.start", ["id": self.selected])
            }
        }
        NotificationCenter.default.addObserver(self, selector: #selector(statusUpdated), name: NebulaLinkService.statusChanged, object: service)
        NotificationCenter.default.addObserver(self, selector: #selector(probeUpdated(_:)), name: NebulaLinkService.probeProgress, object: service)
        NotificationCenter.default.addObserver(self, selector: #selector(autoUpdated(_:)), name: NebulaLinkService.autoChanged, object: service)
        reloadServers()
        reloadAuto()
        if !isHome && shows(1) { reloadSort() }
        if !isHome && shows(3) { reloadVersions() }
    }
    @objc private func entryFocused() {
        tableView.scrollToRow(at: IndexPath(row: 0, section: 0), at: .middle, animated: !UIAccessibility.isReduceMotionEnabled)
    }
    @objc private func entryDone() { input.resignFirstResponder() }
    @objc private func entryEdited() {
        guard !busy, entryHint != nil else { return }
        entryHint?.textColor = .secondaryLabel
        entryHint?.text = entryCaption
        view.setNeedsLayout()
    }
    private var entryCaption: String {
        if servers.isEmpty {
            return text("Добавьте свою подписку или ключ. Настроить подключение можно и после входа.",
                        "Add your subscription or server key. You can also set this up after signing in.")
        }
        return text("Выберите сервер и нажмите «Подключить».", "Choose a server and tap Connect.")
    }
    private func reloadPresentation() {
        // Surface only the existing redacted local error, not the URL or core details.
        if let hint = entryHint {
            let failed = !busy && !message.isEmpty
            hint.text = failed ? message : entryCaption
            hint.textColor = failed ? .systemRed : .secondaryLabel
            orbit?.isHidden = !servers.isEmpty
        }
        updateOverview()
        tableView.reloadData()
        view.setNeedsLayout()
    }
    public override func viewDidLayoutSubviews() {
        super.viewDidLayoutSubviews()
        guard pageMode == nil else { return }
        let width = tableView.bounds.width
        guard width > 0 else { return }
        let size = header.systemLayoutSizeFitting(CGSize(width: width, height: 0),
                withHorizontalFittingPriority: .required, verticalFittingPriority: .fittingSizeLevel)
        if abs(header.frame.width - width) > 0.5 || abs(header.frame.height - size.height) > 0.5 {
            header.frame = CGRect(x: 0, y: 0, width: width, height: size.height)
            tableView.tableHeaderView = header
        }
    }
    deinit { NotificationCenter.default.removeObserver(self) }
    public override func viewWillAppear(_ animated: Bool) {
        super.viewWillAppear(animated)
        introductionVisibility?(true)
        orbit?.setPresented(true)
        if needsRefresh && !busy {
            needsRefresh = false
            reloadServers()
            reloadAuto()
        }
    }
    public override func viewWillDisappear(_ animated: Bool) { super.viewWillDisappear(animated); introductionVisibility?(false); orbit?.setPresented(false) }
    @objc private func statusUpdated() {
        // A proxy-state notification must not rebuild the subscription field while typing.
        updateOverview()
        view.setNeedsLayout()
        let continuation = IndexPath(row: 0, section: 4)
        if continueAction != nil, tableView.indexPathsForVisibleRows?.contains(continuation) == true {
            tableView.reloadRows(at: [continuation], with: .none)
        }
    }
    @objc private func close() {
        guard !busy else { return }
        abandonProbes()
        dismiss(animated: true)
    }
    public override func viewDidDisappear(_ animated: Bool) {
        super.viewDidDisappear(animated)
        abandonProbes()
    }
    private func finish() {
        abandonProbes()
        let action = continueAction
        dismiss(animated: true) { action?() }
    }
    public func textField(_ textField: UITextField, shouldChangeCharactersIn range: NSRange, replacementString string: String) -> Bool {
        guard let current = textField.text, let r = Range(range, in: current) else { return false }
        return current.replacingCharacters(in: r, with: string).utf8.count <= 65536
    }
    private func request(_ method: String, _ payload: [String: Any] = [:], after: ((Any) -> Void)? = nil) {
        guard !busy else { return }
        busy = true; input.isEnabled = false; isModalInPresentation = true
        if pageMode == nil { navigationController?.isModalInPresentation = true }
        else { navigationItem.setHidesBackButton(true, animated: false) }
        navigationItem.rightBarButtonItem?.isEnabled = false
        navigationItem.leftBarButtonItem?.isEnabled = false
        message = text("Подождите…", "Please wait…")
        reloadPresentation()
        service.call(method, payload: payload) { [weak self] result in
            guard let self = self else { return }
            self.refreshControl?.endRefreshing()
            self.busy = false; self.input.isEnabled = true; self.isModalInPresentation = false
            if self.pageMode == nil { self.navigationController?.isModalInPresentation = false }
            else { self.navigationItem.setHidesBackButton(false, animated: false) }
            self.navigationItem.rightBarButtonItem?.isEnabled = true
            self.navigationItem.leftBarButtonItem?.isEnabled = true
            switch result {
            case let .success(data):
                if method == "onboarding.import" { self.inputLens?.setInvalid(false) }
                self.message = ""
                after?(data)
            case .failure:
                if method == "onboarding.import" { self.inputLens?.setInvalid(true) }
                // Core errors may contain subscription credentials; never display or log them verbatim.
                self.message = self.text("Не удалось выполнить действие. Проверьте ключ, доступность сервера и поддерживаемый протокол.", "Could not complete the action. Check the key, server availability and supported protocol.")
            }
            self.reloadPresentation()
        }
    }
    @objc private func refreshSubscriptions() {
        guard !busy else { refreshControl?.endRefreshing(); return }
        view.endEditing(true)
        request("subscription.refreshAll") { [weak self] data in
            guard let self = self else { return }
            let results = data as? [[String: Any]] ?? []
            let failures = results.filter { $0["error"] != nil }.count
            let updated = results.count - failures
            self.probeText = failures == 0
                ? self.text("Обновлено подписок: \(updated)", "Subscriptions refreshed: \(updated)")
                : self.text("Обновлено: \(updated) · ошибок: \(failures)",
                            "Refreshed: \(updated) · failed: \(failures)")
            self.reloadServers()
        }
    }
    private func reloadServers() {
        request("servers.list", ["page": page, "per_page": 20]) { [weak self] data in
            guard let self = self, let data = data as? [String: Any] else { return }
            self.servers = data["servers"] as? [[String: Any]] ?? []
            self.selected = data["selected"] as? String ?? ""
            self.page = (data["page"] as? Int) ?? 1
            self.pages = (data["pages"] as? Int) ?? 1
        }
    }
    private func reloadAuto() {
        service.call("auto.status") { [weak self] result in
            guard let self = self, case let .success(data) = result, let state = data as? [String: Any] else { return }
            self.autoState = state
            self.reloadAutoRow()
        }
    }
    @objc private func autoUpdated(_ notification: Notification) {
        guard let state = notification.userInfo as? [String: Any] else { return }
        autoState = state
        if state["state"] as? String == "ready", let id = state["server_id"] as? String, !id.isEmpty, id != selected {
            // Auto moved the tunnel: the selection in the list follows it.
            selected = id
            if !busy && !isHome && shows(2) { tableView.reloadSections(IndexSet(integer: 2), with: .none) }
        }
        reloadAutoRow()
    }
    private func reloadAutoRow() {
        updateOverview()
        view.setNeedsLayout()
        guard !busy, shows(3), tableView.numberOfSections > 3 else { return }
        tableView.reloadRows(at: [IndexPath(row: 0, section: 3)], with: .none)
    }
    private var autoDetail: String {
        let phase = autoState["state"] as? String ?? "idle"
        if phase == "checking" {
            let measured = autoState["measured"] as? Int ?? 0
            let total = autoState["total"] as? Int ?? 0
            let progress = total > 0 && measured > 0 ? " \(measured)/\(total)" : ""
            return text("Проверяю серверы…", "Checking servers…") + progress
        }
        guard autoEnabled else {
            return text("Подключаться к серверу с наименьшим откликом", "Connect to the server with the lowest latency")
        }
        if phase == "no_answer" { return text("Ни один сервер не ответил", "No server answered") }
        if phase == "failed" { return text("Не удалось подключиться", "Could not connect") }
        let id = autoState["server_id"] as? String ?? ""
        guard !id.isEmpty, let name = autoState["server_name"] as? String else {
            return text("Выберет сервер при подключении", "Picks a server on connect")
        }
        let latency = NebulaLatency.format(autoState["latency_ms"] as? Int ?? 0,
                method: autoState["latency_method"] as? String ?? "",
                checkedAt: (autoState["checked_at"] as? NSNumber)?.int64Value ?? 0,
                unit: text("мс", "ms"), unknown: "—", failed: text("Нет ответа", "No reply"))
        let flag = autoState["flag"] as? String ?? ""
        return [flag.isEmpty ? name : flag + " " + name, latency].joined(separator: " · ")
    }
    private func chooseAuto(from cell: UIView?) {
        guard autoEnabled else {
            request("auto.set", ["enabled": true]) { [weak self] data in
                if let state = data as? [String: Any] { self?.autoState = state }
                self?.reloadServers()
            }
            return
        }
        let sheet = UIAlertController(title: text("Автовыбор", "Auto"), message: autoDetail, preferredStyle: .actionSheet)
        sheet.addAction(UIAlertAction(title: text("Проверить серверы сейчас", "Check servers now"), style: .default) { [weak self] _ in
            self?.request("auto.check") { [weak self] data in
                if let state = data as? [String: Any] { self?.autoState = state }
                self?.reloadServers()
            }
        })
        sheet.addAction(UIAlertAction(title: text("Выключить автовыбор", "Turn auto off"), style: .destructive) { [weak self] _ in
            self?.request("auto.set", ["enabled": false]) { [weak self] data in
                if let state = data as? [String: Any] { self?.autoState = state }
            }
        })
        sheet.addAction(UIAlertAction(title: text("Отмена", "Cancel"), style: .cancel))
        if let popover = sheet.popoverPresentationController, let cell = cell {
            popover.sourceView = cell
            popover.sourceRect = cell.bounds
        }
        present(sheet, animated: true)
    }
    private func reloadSort() {
        service.call("settings.get") { [weak self] result in
            guard let self = self, case let .success(data) = result,
                  let settings = data as? [String: Any] else { return }
            self.serverSort = settings["server_sort"] as? String == "latency" ? "latency" : "default"
            let path = IndexPath(row: 1, section: 1)
            if self.tableView.indexPathsForVisibleRows?.contains(path) == true {
                self.tableView.reloadRows(at: [path], with: .none)
            }
        }
    }
    private func reloadVersions() {
        service.call("core.versions") { [weak self] result in
            guard let self = self, case let .success(data) = result,
                  let raw = data as? [String: Any] else { return }
            var mapped: [String: String] = [:]
            for (k, v) in raw {
                if let s = v as? String, !s.isEmpty { mapped[k] = s }
            }
            self.componentVersions = mapped
            let path = IndexPath(row: 2, section: 3)
            if self.tableView.indexPathsForVisibleRows?.contains(path) == true {
                self.tableView.reloadRows(at: [path], with: .none)
            }
        }
    }
    private func componentLabel(_ key: String) -> String {
        switch key.lowercased() {
        case "nebulalink": return "NebulaLink"
        case "xray": return "Xray"
        case "singbox", "sing-box": return "sing-box"
        default: return key.prefix(1).uppercased() + key.dropFirst()
        }
    }
    private var sortedVersionPairs: [(String, String)] {
        componentVersions.sorted { lhs, rhs in
            if lhs.key == "nebulalink" { return true }
            if rhs.key == "nebulalink" { return false }
            return lhs.key.localizedCaseInsensitiveCompare(rhs.key) == .orderedAscending
        }
    }
    private var versionsSummary: String {
        let joined = sortedVersionPairs.map { "\(componentLabel($0.0)) \($0.1)" }.joined(separator: " · ")
        return joined.isEmpty ? text("Показать версии ядра и модулей", "Show core and engine versions") : joined
    }
    private func showComponentVersions() {
        let presentReport: () -> Void = { [weak self] in
            guard let self = self else { return }
            var lines: [String] = []
            if let appVer = Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String, !appVer.isEmpty {
                lines.append("NebulaGram: \(appVer)")
            }
            for (key, value) in self.sortedVersionPairs {
                lines.append("\(self.componentLabel(key)): \(value)")
            }
            let body = lines.isEmpty ? self.text("Данные недоступны", "Unavailable") : lines.joined(separator: "\n")
            let alert = UIAlertController(title: self.text("Версии компонентов", "Component versions"), message: body, preferredStyle: .alert)
            alert.addAction(UIAlertAction(title: self.text("Скопировать", "Copy"), style: .default) { _ in
                UIPasteboard.general.string = body
            })
            alert.addAction(UIAlertAction(title: "OK", style: .cancel))
            self.present(alert, animated: true)
        }
        if componentVersions.isEmpty {
            service.call("core.versions") { [weak self] result in
                if let self = self, case let .success(data) = result, let raw = data as? [String: Any] {
                    var mapped: [String: String] = [:]
                    for (k, v) in raw { if let s = v as? String, !s.isEmpty { mapped[k] = s } }
                    self.componentVersions = mapped
                }
                presentReport()
            }
        } else {
            presentReport()
        }
    }
    private func showDiagnostics() {
        let presentReport: () -> Void = { [weak self] in
            guard let self = self else { return }
            var lines: [String] = []
            if let appVer = Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String, !appVer.isEmpty {
                lines.append("NebulaGram: \(appVer)")
            }
            for (key, value) in self.sortedVersionPairs {
                lines.append("\(self.componentLabel(key)): \(value)")
            }
            lines.append(self.text("Состояние: \(self.service.state)", "State: \(self.service.state)"))
            lines.append(self.text("Автовыбор: \(self.autoEnabled ? "вкл" : "выкл")", "Auto: \(self.autoEnabled ? "on" : "off")"))
            lines.append(self.text("Серверов на странице: \(self.servers.count) (стр. \(self.page)/\(self.pages))", "Servers on page: \(self.servers.count) (page \(self.page)/\(self.pages))"))
            lines.append(self.text("Сортировка: \(self.serverSort)", "Sort: \(self.serverSort)"))
            let body = lines.joined(separator: "\n")
            let alert = UIAlertController(title: self.text("Диагностика", "Diagnostics"), message: body, preferredStyle: .alert)
            alert.addAction(UIAlertAction(title: self.text("Скопировать", "Copy"), style: .default) { _ in
                UIPasteboard.general.string = body
            })
            alert.addAction(UIAlertAction(title: "OK", style: .cancel))
            self.present(alert, animated: true)
        }
        if componentVersions.isEmpty {
            service.call("core.versions") { [weak self] result in
                if let self = self, case let .success(data) = result, let raw = data as? [String: Any] {
                    var mapped: [String: String] = [:]
                    for (k, v) in raw { if let s = v as? String, !s.isEmpty { mapped[k] = s } }
                    self.componentVersions = mapped
                }
                presentReport()
            }
        } else {
            presentReport()
        }
    }
    static func badgeIcon(_ symbol: String, color: UIColor, dark: Bool = UITraitCollection.current.userInterfaceStyle == .dark) -> UIImage? {
        guard let glyph = UIImage(systemName: symbol, withConfiguration: UIImage.SymbolConfiguration(pointSize: 15, weight: .semibold)) else {
            return nil
        }
        let material = NebulaExpressive.enabled
        let fill = material ? NebulaExpressive.badgeColor(color, dark: dark) : color
        let ink = material ? NebulaExpressive.ink(fill) : .white
        var hue: CGFloat = 0, sat: CGFloat = 0, bri: CGFloat = 0, alpha: CGFloat = 1
        color.getHue(&hue, saturation: &sat, brightness: &bri, alpha: &alpha)
        let top = UIColor(hue: hue, saturation: max(0, sat * 0.92), brightness: min(1, bri * 1.08), alpha: alpha)
        let bottom = UIColor(hue: hue, saturation: min(1, sat * 1.06), brightness: max(0, bri * 0.84), alpha: alpha)
        return UIGraphicsImageRenderer(size: CGSize(width: 29, height: 29)).image { context in
            let rect = CGRect(x: 0, y: 0, width: 29, height: 29)
            let path = material ? NebulaExpressive.badgePath(rect) : UIBezierPath(roundedRect: rect, cornerRadius: 8)
            path.addClip()
            if material {
                fill.setFill()
                path.fill()
            } else if let gradient = CGGradient(colorsSpace: CGColorSpaceCreateDeviceRGB(),
                                                colors: [top.cgColor, bottom.cgColor] as CFArray,
                                                locations: [0, 1]) {
                context.cgContext.drawLinearGradient(gradient, start: CGPoint(x: 0, y: 0), end: CGPoint(x: 29, y: 29), options: [])
            } else {
                color.setFill()
                path.fill()
            }
            let scale = min(17 / glyph.size.width, 17 / glyph.size.height)
            let size = CGSize(width: glyph.size.width * scale, height: glyph.size.height * scale)
            glyph.withTintColor(ink, renderingMode: .alwaysOriginal).draw(in:
                CGRect(x: (29 - size.width) / 2, y: (29 - size.height) / 2, width: size.width, height: size.height))
        }.withRenderingMode(.alwaysOriginal)
    }
    private func badgeIcon(_ symbol: String, color: UIColor) -> UIImage? {
        Self.badgeIcon(symbol, color: color, dark: theme?.dark ?? (traitCollection.userInterfaceStyle == .dark))
    }
    private func chooseSort() {
        let choice = NebulaServerSortController(russian: ru, selected: serverSort) { [weak self] value in
            guard let self = self, value != self.serverSort else { return }
            self.request("settings.set", ["server_sort": value]) { [weak self] _ in
                guard let self = self else { return }
                self.serverSort = value
                self.page = 1
                self.reloadServers()
            }
        }
        let sheet = UINavigationController(rootViewController: choice)
        sheet.modalPresentationStyle = .formSheet
        if #available(iOS 15.0, *) { sheet.sheetPresentationController?.detents = [.medium()] }
        present(sheet, animated: true)
    }
    private var probeActionTitle: String {
        guard probeRequestId != nil else { return text("Пинг серверов", "Ping servers") }
        return text(probeCancelling ? "Отмена… " : "Отменить · ",
                    probeCancelling ? "Cancelling… " : "Cancel · ") + "\(probeCompleted)/\(probeTotal)"
    }
    private func serverDetail(_ server: [String: Any]) -> String {
        let latency = NebulaLatency.format(server["latency_ms"] as? Int ?? 0,
                method: server["latency_method"] as? String ?? "",
                checkedAt: (server["checked_at"] as? NSNumber)?.int64Value ?? 0,
                unit: text("мс", "ms"), unknown: "—", failed: text("Нет ответа", "No reply"))
        let protocolName = (server["protocol"] as? String ?? "").uppercased()
        let description = (server["description"] as? String ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
        return [protocolName, description, latency].filter { !$0.isEmpty }.joined(separator: " · ")
    }
    private func probeVisibleServers() {
        guard probeRequestId == nil else { return }
        let ids = servers.compactMap { $0["id"] as? String }.filter { !$0.isEmpty }
        // An empty ids array means ALL backend servers; this action is page-scoped.
        guard !ids.isEmpty else { return }
        let requestId = UUID().uuidString
        probeRequestId = requestId; probeCancelling = false
        probeCompleted = 0; probeTotal = ids.count; probeText = ""
        reloadPresentation()
        service.call("probe.servers", payload: ["ids": ids, "method": "nimbo", "timeout": 5, "request_id": requestId]) { [weak self] result in
            guard let self = self, self.probeRequestId == requestId else { return }
            let cancelled = self.probeCancelling
            self.probeRequestId = nil; self.probeCancelling = false
            switch result {
            case .success:
                self.probeText = cancelled ? self.text("Проверка отменена", "Check cancelled") : self.text("Проверка завершена", "Check complete")
            case .failure:
                self.probeText = cancelled ? self.text("Проверка отменена", "Check cancelled") : self.text("Не удалось проверить серверы", "Could not check servers")
            }
            self.reloadPresentation()
            self.refreshLatencies()
        }
    }
    private func cancelProbe() {
        guard let requestId = probeRequestId, !probeCancelling else { return }
        probeCancelling = true
        reloadPresentation()
        service.call("probe.cancel", payload: ["request_id": requestId]) { _ in }
    }
    private func abandonProbes() {
        // The core owns the batch; navigating away must leave it running.
        probeRequestId = nil; probeCancelling = false; urlProbeId = nil
    }
    @objc private func probeUpdated(_ notification: Notification) {
        guard let progress = notification.userInfo, let requestId = probeRequestId,
              progress["request_id"] as? String == requestId else { return }
        if progress["cancelled"] as? Bool == true { probeCancelling = true }
        probeCompleted = progress["completed"] as? Int ?? probeCompleted
        probeTotal = progress["total"] as? Int ?? probeTotal
        var changed = [IndexPath(row: 0, section: 1)]
        if let id = progress["id"] as? String, let ms = progress["latency_ms"] as? Int,
           let index = servers.firstIndex(where: { $0["id"] as? String == id }) {
            servers[index]["latency_ms"] = ms
            servers[index]["latency_method"] = progress["latency_method"] as? String ?? ""
            servers[index]["checked_at"] = progress["checked_at"] as? NSNumber ?? 0
            changed.append(IndexPath(row: index, section: 2))
        }
        let visible = Set(tableView.indexPathsForVisibleRows ?? [])
        tableView.reloadRows(at: changed.filter { visible.contains($0) }, with: .none)
    }
    private func refreshLatencies() {
        let requestedPage = page
        service.call("servers.list", payload: ["page": page, "per_page": 20]) { [weak self] result in
            guard let self = self, self.page == requestedPage, self.probeRequestId == nil, case let .success(data) = result,
                  let object = data as? [String: Any], let latest = object["servers"] as? [[String: Any]] else { return }
            // Refresh measurement fields only; a concurrent selection stays selected.
            for index in self.servers.indices {
                guard let id = self.servers[index]["id"] as? String,
                      let server = latest.first(where: { $0["id"] as? String == id }) else { continue }
                for key in ["latency_ms", "latency_method", "checked_at"] { self.servers[index][key] = server[key] }
            }
            self.reloadPresentation()
        }
    }
    private func probeActiveConnection() {
        guard urlProbeId == nil else { return }
        let requestId = UUID().uuidString
        urlProbeId = requestId
        reloadPresentation()
        // Active-tunnel URL test is unscaled and does not lock connection controls.
        service.call("probe.url", payload: ["url": "https://telegram.org"]) { [weak self] result in
            guard let self = self, self.urlProbeId == requestId else { return }
            self.urlProbeId = nil
            if case let .success(data) = result, let ms = (data as? [String: Any])?["latency_ms"] as? Int {
                self.probeText = ms < 0 ? self.text("Нет ответа", "No reply") : self.text("\(ms) мс", "\(ms) ms")
            } else { self.probeText = self.text("Не удалось проверить соединение", "Could not test connection") }
            self.reloadPresentation()
        }
    }
    public override func numberOfSections(in tableView: UITableView) -> Int { isHome ? 1 : (continueAction == nil ? 4 : 5) }
    public override func tableView(_ tableView: UITableView, numberOfRowsInSection section: Int) -> Int {
        if isHome { return menuTitles.count }
        guard shows(section) else { return 0 }
        switch section {
        case 0: return 4
        case 1: return 4
        case 2: return max(1, servers.count + (pages > 1 ? 1 : 0))
        case 3: return 4
        default: return 1
        }
    }
    public override func tableView(_ tableView: UITableView, titleForHeaderInSection section: Int) -> String? {
        guard !isHome && shows(section) else { return nil }
        switch section {
        case 0: return text("Подписки и ключи", "Subscriptions and keys")
        case 1: return text("Действия с серверами", "Server actions")
        case 2: return text("Серверы", "Servers")
        case 3: return text("Автовыбор и маршрутизация", "Auto and routing")
        default: return nil
        }
    }
    public override func tableView(_ tableView: UITableView, titleForFooterInSection section: Int) -> String? {
        if isHome { return busy || message.isEmpty ? nil : message }
        guard shows(section) else { return nil }
        if pageMode != nil && !busy && !message.isEmpty && section != 2 { return message }
        if section == 0 { return explanation.text }
        if section == 1 {
            let status = message.isEmpty ? probeText : message
            return status.isEmpty ? nil : status
        }
        if section == 2 { return text("Выберите сервер, затем нажмите «Подключить». Работает внутри приложения. Фоновая работа зависит от ограничений iOS; уведомления доставляются отдельно через APNs.", "Select a server, then tap Connect. Runs inside the app. Background activity is subject to iOS limits; notifications use APNs separately.") }
        if section == 3 { return text("Авто сам выбирает самый быстрый сервер и меняет его, только когда другой заметно быстрее или текущий перестал отвечать. Выбор сервера вручную выключает авто.", "Auto picks the fastest server and moves only when another is clearly faster or the current one stops answering. Choosing a server by hand turns auto off.") }
        return nil
    }
    public override func tableView(_ tableView: UITableView, cellForRowAt indexPath: IndexPath) -> UITableViewCell {
        let cell = UITableViewCell(style: .subtitle, reuseIdentifier: nil)
        cell.textLabel?.numberOfLines = 0
        cell.textLabel?.font = .preferredFont(forTextStyle: .body)
        cell.textLabel?.adjustsFontForContentSizeCategory = true
        if let theme {
            cell.backgroundColor = theme.card
            cell.textLabel?.textColor = busy ? theme.secondaryText : theme.text
            cell.detailTextLabel?.textColor = theme.secondaryText
            cell.tintColor = theme.accent
            cell.imageView?.tintColor = theme.accent
        } else {
            cell.textLabel?.textColor = busy ? .secondaryLabel : .label
        }
        cell.selectionStyle = busy ? .none : .default
        if isHome {
            let symbols = ["globe", "folder.fill", "slider.horizontal.3"]
            let colors: [UIColor] = [.systemBlue, .systemPurple, .systemTeal]
            cell.textLabel?.text = menuTitles[indexPath.row]
            cell.imageView?.image = badgeIcon(symbols[indexPath.row], color: colors[indexPath.row])
            cell.accessoryType = .disclosureIndicator
            cell.contentView.heightAnchor.constraint(greaterThanOrEqualToConstant: 62).isActive = true
            return cell
        }
        if indexPath.section == 0 && indexPath.row == 0 {
            input.removeFromSuperview(); input.translatesAutoresizingMaskIntoConstraints = false
            cell.contentView.addSubview(input)
            if let lens = inputLens {
                // A sibling directly behind the field, not a row-sized blur or a snapshot of text.
                lens.removeFromSuperview()
                cell.contentView.insertSubview(lens, belowSubview: input)
                NSLayoutConstraint.activate([
                    lens.leadingAnchor.constraint(equalTo: input.leadingAnchor),
                    lens.trailingAnchor.constraint(equalTo: input.trailingAnchor),
                    lens.topAnchor.constraint(equalTo: input.topAnchor),
                    lens.bottomAnchor.constraint(equalTo: input.bottomAnchor)
                ])
            }
            NSLayoutConstraint.activate([
                input.leadingAnchor.constraint(equalTo: cell.contentView.layoutMarginsGuide.leadingAnchor),
                input.trailingAnchor.constraint(equalTo: cell.contentView.layoutMarginsGuide.trailingAnchor),
                input.topAnchor.constraint(equalTo: cell.contentView.topAnchor, constant: 12),
                input.bottomAnchor.constraint(equalTo: cell.contentView.bottomAnchor, constant: -12),
                input.heightAnchor.constraint(greaterThanOrEqualToConstant: continueAction == nil ? 28 : 48)
            ])
            cell.selectionStyle = .none
        } else if indexPath.section == 0 {
            cell.textLabel?.text = indexPath.row == 3 ? text("Из буфера", "From clipboard") : indexPath.row == 1
                ? text("Добавить подписку или ключ", "Add subscription or key")
                : text("Управление подписками", "Manage subscriptions")
            let symbol = indexPath.row == 3 ? "doc.on.clipboard" : indexPath.row == 1 ? "link" : "list.bullet.rectangle"
            let badgeColor = indexPath.row == 3
                ? UIColor(red: 0.62, green: 0.36, blue: 0.96, alpha: 1)
                : indexPath.row == 1
                    ? UIColor(red: 0.20, green: 0.56, blue: 0.98, alpha: 1)
                    : UIColor(red: 0.96, green: 0.56, blue: 0.14, alpha: 1)
            cell.imageView?.image = badgeIcon(symbol, color: badgeColor)
            if indexPath.row == 3 { cell.accessibilityIdentifier = "NebulaLink.Paste" }
            if indexPath.row == 2 { cell.accessoryType = .disclosureIndicator }
        } else if indexPath.section == 1 {
            cell.textLabel?.text = [probeActionTitle,
                                   text("Сортировка серверов", "Server sorting"),
                                   text("Обновить подписки", "Refresh subscriptions"),
                                   urlProbeId == nil ? text("Проверить соединение", "Test connection") : text("Проверяем соединение…", "Testing connection…")][indexPath.row]
            let actionSymbols = ["waveform.path.ecg", "line.3.horizontal.decrease", "arrow.clockwise", "network"]
            let actionColors = [
                UIColor(red: 0.16, green: 0.76, blue: 0.50, alpha: 1),
                UIColor(red: 0.44, green: 0.46, blue: 0.96, alpha: 1),
                UIColor(red: 0.16, green: 0.68, blue: 0.92, alpha: 1),
                UIColor(red: 0.96, green: 0.36, blue: 0.32, alpha: 1)
            ]
            cell.imageView?.image = badgeIcon(actionSymbols[indexPath.row], color: actionColors[indexPath.row])
            if indexPath.row == 0 { cell.accessibilityIdentifier = "NebulaLink.NimboPing" }
            if indexPath.row == 1 {
                cell.detailTextLabel?.text = serverSort == "latency"
                    ? text("По задержке", "By latency")
                    : text("По умолчанию (порядок подписки)", "Default (subscription order)")
                cell.accessoryType = .disclosureIndicator
            }
            if indexPath.row == 2 { cell.accessibilityIdentifier = "NebulaLink.RefreshSubscriptions" }
        } else if indexPath.section == 2 {
            if servers.isEmpty {
                cell.textLabel?.text = text("Добавьте подписку или ключ выше", "Add a subscription or key above")
                cell.selectionStyle = .none
            } else if indexPath.row == servers.count {
                cell.textLabel?.text = text("Страница \(page) из \(pages) · Далее", "Page \(page) of \(pages) · Next")
            } else {
                let server = servers[indexPath.row]
                cell.textLabel?.text = server["name"] as? String ?? "Server"
                cell.imageView?.image = badgeIcon("server.rack", color: UIColor(red: 0.22, green: 0.56, blue: 0.98, alpha: 1))
                cell.detailTextLabel?.text = serverDetail(server)
                cell.detailTextLabel?.numberOfLines = 0
                cell.detailTextLabel?.adjustsFontForContentSizeCategory = true
                // With auto on the checkmark belongs to the Auto row, which names the pick.
                cell.accessoryType = !autoEnabled && server["id"] as? String == selected ? .checkmark : .none
            }
        } else if indexPath.section == 3 {
            cell.detailTextLabel?.numberOfLines = 0
            cell.detailTextLabel?.adjustsFontForContentSizeCategory = true
            if indexPath.row == 0 {
                cell.textLabel?.text = text("Авто — самый быстрый", "Auto — the fastest")
                cell.imageView?.image = badgeIcon("bolt.horizontal", color: UIColor(red: 0.96, green: 0.62, blue: 0.14, alpha: 1))
                cell.detailTextLabel?.text = autoDetail
                cell.accessoryType = autoEnabled ? .checkmark : .none
                cell.accessibilityIdentifier = "NebulaLink.Auto"
            } else if indexPath.row == 1 {
                cell.textLabel?.text = text("Маршрутизация", "Routing")
                cell.imageView?.image = badgeIcon("arrow.triangle.branch", color: UIColor(red: 0.18, green: 0.74, blue: 0.54, alpha: 1))
                cell.detailTextLabel?.text = text("Что идёт напрямую, что через прокси, что блокируется", "What goes direct, through the proxy or nowhere")
                cell.accessoryType = .disclosureIndicator
                cell.accessibilityIdentifier = "NebulaLink.Routing"
            } else if indexPath.row == 2 {
                cell.textLabel?.text = text("Версии компонентов", "Component versions")
                cell.imageView?.image = badgeIcon("info.circle", color: UIColor(red: 0.34, green: 0.50, blue: 0.96, alpha: 1))
                cell.detailTextLabel?.text = versionsSummary
                cell.accessoryType = .disclosureIndicator
                cell.accessibilityIdentifier = "NebulaLink.Versions"
            } else {
                cell.textLabel?.text = text("Диагностика", "Diagnostics")
                cell.imageView?.image = badgeIcon("doc.text.magnifyingglass", color: UIColor(red: 0.92, green: 0.34, blue: 0.52, alpha: 1))
                cell.detailTextLabel?.text = text("Скопировать отчёт состояния и версий", "Copy status and versions report")
                cell.accessoryType = .disclosureIndicator
                cell.accessibilityIdentifier = "NebulaLink.Diagnostics"
            }
        } else {
            cell.textLabel?.text = service.state == "connected" ? text("Продолжить с NebulaLink", "Continue with NebulaLink") : text("Продолжить без NebulaLink", "Continue without NebulaLink")
        }
        if indexPath.section == 4 || (indexPath.section == 0 && indexPath.row > 0) {
            let rim = NebulaWinterEdge(color: theme?.accent ?? view.tintColor ?? .systemBlue)
            rim.frame = cell.contentView.bounds
            rim.autoresizingMask = [.flexibleWidth, .flexibleHeight]
            cell.contentView.addSubview(rim)
        }
        return cell
    }
    public override func tableView(_ tableView: UITableView, didSelectRowAt indexPath: IndexPath) {
        if !busy, let view = tableView.cellForRow(at: indexPath)?.contentView {
            (view.subviews.first(where: { $0 is NebulaWinterEdge }) as? NebulaWinterEdge)?.pulse()
        }
        tableView.deselectRow(at: indexPath, animated: true)
        guard !busy else { return }
        view.endEditing(true)
        if isHome, let page = Page(rawValue: indexPath.row) {
            openPage(page)
            return
        }
        switch (indexPath.section, indexPath.row) {
        case (0, 1):
            let value = (input.text ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
            guard !value.isEmpty else {
                input.becomeFirstResponder()
                if continueAction != nil {
                    inputLens?.setInvalid(true)
                    let notice = text("Добавьте ссылку или ключ сервера.", "Add a subscription URL or server key.")
                    entryHint?.text = notice
                    entryHint?.textColor = .systemRed
                    UIAccessibility.post(notification: .announcement, argument: notice)
                    view.setNeedsLayout()
                }
                return
            }
            request("onboarding.import", ["input": value]) { [weak self] _ in
                self?.input.text = ""; self?.page = 1; self?.reloadServers()
            }
        case (0, 2):
            let manager = NebulaSubscriptionsController(russian: ru)
            manager.onChange = { [weak self] in
                self?.page = 1
                self?.reloadServers()
            }
            navigationController?.pushViewController(manager, animated: true)
        case (0, 3):
            guard let value = UIPasteboard.general.string?.trimmingCharacters(in: .whitespacesAndNewlines),
                  !value.isEmpty, value.utf8.count <= 512 * 1024 else {
                message = text("В буфере нет текста для импорта", "No import text in the clipboard")
                tableView.reloadData(); return
            }
            input.text = value
            entryEdited()
            inputLens?.setInvalid(false)
            input.becomeFirstResponder()
        case (1, 0):
            if probeRequestId == nil { probeVisibleServers() } else { cancelProbe() }
        case (1, 1): chooseSort()
        case (1, 2): refreshSubscriptions()
        case (1, 3): probeActiveConnection()
        case (2, _):
            guard !servers.isEmpty else { return }
            if indexPath.row == servers.count { abandonProbes(); page = page % pages + 1; reloadServers() }
            else if let id = servers[indexPath.row]["id"] as? String {
                request("server.select", ["id": id]) { [weak self] _ in
                    self?.selected = id
                    // The core turns auto off on a manual pick; mirror it at once.
                    self?.autoState["enabled"] = false
                    if let self, self.pageMode == .servers, self.navigationController?.topViewController === self {
                        self.navigationController?.popViewController(animated: true)
                    }
                }
            }
        case (3, 0): chooseAuto(from: tableView.cellForRow(at: indexPath))
        case (3, 1): navigationController?.pushViewController(NebulaRoutingController(russian: ru), animated: true)
        case (3, 2): showComponentVersions()
        case (3, 3): showDiagnostics()
        case (4, _):
            if service.state == "connected" { finish() }
            else { request("tunnel.stop") { [weak self] _ in self?.finish() } }
        default: break
        }
    }
}

/// The Orbit pre-login plate is a local vector drawing. Only the small signal and
/// a one-time settling movement animate, not a second display clock or the table.
private final class NebulaLinkEntryArt: UIView {
    private let signal = CALayer()
    private var presented = false
    private var previousSize = CGSize.zero
    private var hasSettled = false
    private let sky = UIColor(red: 71/255, green: 212/255, blue: 231/255, alpha: 1)
    private let blue = UIColor(red: 50/255, green: 126/255, blue: 220/255, alpha: 1)
    private let deep = UIColor(red: 18/255, green: 65/255, blue: 143/255, alpha: 1)
    private let paper = UIColor(red: 238/255, green: 244/255, blue: 1, alpha: 1)

    init() {
        super.init(frame: .zero)
        isUserInteractionEnabled = false
        accessibilityElementsHidden = true
        isOpaque = false
        contentMode = .redraw
        signal.backgroundColor = paper.cgColor
        signal.borderColor = blue.cgColor
        signal.borderWidth = 1
        layer.addSublayer(signal)
        let center = NotificationCenter.default
        for event in [UIAccessibility.reduceMotionStatusDidChangeNotification,
                      Notification.Name.NSProcessInfoPowerStateDidChange,
                      UIApplication.willResignActiveNotification, UIApplication.didBecomeActiveNotification] {
            center.addObserver(self, selector: #selector(refresh(_:)), name: event, object: nil)
        }
    }
    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }
    deinit { NotificationCenter.default.removeObserver(self) }
    override var intrinsicContentSize: CGSize {
        CGSize(width: UIView.noIntrinsicMetric, height: traitCollection.verticalSizeClass == .compact ? 78 : 134)
    }
    override func traitCollectionDidChange(_ previousTraitCollection: UITraitCollection?) {
        super.traitCollectionDidChange(previousTraitCollection)
        invalidateIntrinsicContentSize()
        setNeedsDisplay()
    }
    override func tintColorDidChange() { super.tintColorDidChange(); setNeedsDisplay() }
    override func didMoveToWindow() { super.didMoveToWindow(); sync() }
    override var isHidden: Bool { didSet { sync() } }
    func setPresented(_ value: Bool) { presented = value; sync() }
    private var active = true
    @objc private func refresh(_ note: Notification) {
        if note.name == UIApplication.willResignActiveNotification { active = false }
        if note.name == UIApplication.didBecomeActiveNotification { active = true }
        sync()
    }
    override func layoutSubviews() {
        super.layoutSubviews()
        guard previousSize != bounds.size else { return }
        previousSize = bounds.size
        signal.removeAnimation(forKey: "orbit.route")
        sync()
    }
    private func sync() {
        let scale = min(bounds.width/288, bounds.height/148)
        guard scale > 0 else { signal.removeAllAnimations(); return }
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        signal.bounds = CGRect(x: 0, y: 0, width: 9*scale, height: 9*scale)
        signal.cornerRadius = 4.5*scale
        signal.position = CGPoint(x: bounds.midX, y: bounds.midY)
        CATransaction.commit()
        guard active && presented && window != nil && !isHidden &&
                !UIAccessibility.isReduceMotionEnabled && !ProcessInfo.processInfo.isLowPowerModeEnabled else {
            signal.removeAllAnimations()
            layer.removeAnimation(forKey: "orbit.settle")
            return
        }
        if !hasSettled {
            hasSettled = true
            let settle = CABasicAnimation(keyPath: "transform.scale")
            settle.fromValue = 0.79
            settle.toValue = 1
            settle.timingFunction = CAMediaTimingFunction(name: .easeOut)
            settle.duration = 0.62
            layer.add(settle, forKey: "orbit.settle")
        }
        guard signal.animation(forKey: "orbit.route") == nil else { return }
        let flight = UIBezierPath()
        let center = CGPoint(x: bounds.midX, y: bounds.midY)
        flight.move(to: center)
        for side in [CGFloat(1), CGFloat(-1)] {
            flight.addCurve(to: center,
                            controlPoint1: CGPoint(x: center.x + 98*scale*side, y: center.y - 65*scale*side),
                            controlPoint2: CGPoint(x: center.x + 115*scale*side, y: center.y + 24*scale*side))
        }
        let route = CAKeyframeAnimation(keyPath: "position")
        route.path = flight.cgPath
        route.calculationMode = .paced
        route.duration = 5.4
        route.repeatCount = .infinity
        signal.add(route, forKey: "orbit.route")
    }
    override func draw(_ rect: CGRect) {
        guard let c = UIGraphicsGetCurrentContext() else { return }
        let scale = min(bounds.width/288, bounds.height/148)
        guard scale > 0 else { return }
        c.saveGState()
        defer { c.restoreGState() }
        c.translateBy(x: bounds.midX, y: bounds.midY)
        c.scaleBy(x: scale, y: scale)
        c.rotate(by: -0.22)
        let orbit = UIBezierPath(ovalIn: CGRect(x: -125, y: -40, width: 250, height: 80))
        tintColor.withAlphaComponent(0.35).setStroke()
        orbit.lineWidth = 1.25
        orbit.stroke()
        func band(_ x: CGFloat, _ color: UIColor) {
            let frame = CGRect(x: x-48, y: -24, width: 96, height: 48)
            let outer = UIBezierPath(roundedRect: frame.offsetBy(dx: 0, dy: 3), cornerRadius: 24)
            outer.lineWidth = 19
            deep.setStroke()
            outer.stroke()
            let face = UIBezierPath(roundedRect: frame, cornerRadius: 24)
            face.lineWidth = 16
            color.setStroke()
            face.stroke()
            let edge = UIBezierPath(roundedRect: frame.insetBy(dx: -6, dy: -6), cornerRadius: 30)
            edge.lineWidth = 1
            paper.withAlphaComponent(0.72).setStroke()
            edge.stroke()
        }
        band(-36, blue)
        band(36, sky)
        c.saveGState()
        c.clip(to: CGRect(x: -10, y: -41, width: 35, height: 39))
        band(-36, blue)
        c.restoreGState()
        deep.setFill()
        UIBezierPath(roundedRect: CGRect(x: 21, y: 25, width: 43, height: 42), cornerRadius: 14).fill()
        let arc = UIBezierPath(arcCenter: CGPoint(x: 42.5, y: 42), radius: 7, startAngle: .pi, endAngle: 0, clockwise: true)
        arc.lineWidth = 3
        paper.setStroke()
        arc.stroke()
        paper.setFill()
        UIBezierPath(roundedRect: CGRect(x: 32, y: 41, width: 21, height: 15), cornerRadius: 4).fill()
        deep.setFill()
        UIBezierPath(ovalIn: CGRect(x: 40, y: 46, width: 5, height: 5)).fill()
    }
}

/// Decorative underlay shared by the two pre-login editors. Does not read text, change
/// input accessories, assign delegates, capture the screen or take part in hit testing.
public final class NebulaEntryLens: UIView {
    private let material = UIVisualEffectView(effect: nil)
    private let glint = CAGradientLayer()
    private let surface: UIColor
    private let accent: UIColor
    private weak var first: UITextField?
    private weak var second: UITextField?
    private var invalid = false

    public let frost: NebulaWinterEdge
    private let countryChevron = CAShapeLayer()

    public init(surface: UIColor, accent: UIColor, first: UITextField? = nil, second: UITextField? = nil) {
        self.frost = NebulaWinterEdge(color: accent)

        self.surface = surface
        self.accent = accent
        self.first = first
        self.second = second
        super.init(frame: .zero)
        isUserInteractionEnabled = false
        accessibilityElementsHidden = true
        translatesAutoresizingMaskIntoConstraints = false
        material.isUserInteractionEnabled = false
        material.clipsToBounds = true
        material.layer.cornerCurve = .continuous
        addSubview(material)
        addSubview(frost)
        if first == nil {
            countryChevron.fillColor = nil
            countryChevron.strokeColor = accent.cgColor
            countryChevron.lineWidth = 1.65
            countryChevron.lineCap = .round
            countryChevron.lineJoin = .round
            layer.addSublayer(countryChevron)
        }
        glint.startPoint = CGPoint(x: 0.06, y: 0)
        glint.endPoint = CGPoint(x: 0.94, y: 1)
        glint.locations = [0, 0.32, 0.70, 1]
        glint.cornerCurve = .continuous
        material.contentView.layer.addSublayer(glint)
        for field in [self.first, self.second].compactMap({ $0 }) {
            field.addTarget(self, action: #selector(updateEdge), for: [.editingDidBegin, .editingDidEnd])
            field.addTarget(frost, action: #selector(NebulaWinterEdge.pulse), for: .touchDown)
            field.addTarget(frost, action: #selector(NebulaWinterEdge.focusPulse), for: .editingDidBegin)
            field.addTarget(self, action: #selector(edited), for: .editingChanged)
        }
        for notification in [UIAccessibility.reduceTransparencyStatusDidChangeNotification,
                             UIAccessibility.reduceMotionStatusDidChangeNotification,
                             Notification.Name.NSProcessInfoPowerStateDidChange,
                             UIAccessibility.darkerSystemColorsStatusDidChangeNotification] {
            NotificationCenter.default.addObserver(self, selector: #selector(refresh), name: notification, object: nil)
        }
        refresh()
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }
    deinit { NotificationCenter.default.removeObserver(self) }

    public override func layoutSubviews() {
        super.layoutSubviews()
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        material.frame = bounds
        frost.frame = bounds
        updateWinterInput()
        if countryChevron.superlayer != nil {
            let rtl = effectiveUserInterfaceLayoutDirection == .rightToLeft
            let x = rtl ? bounds.minX + 21 : bounds.maxX - 21
            let y = bounds.midY
            let path = UIBezierPath()
            path.move(to: CGPoint(x: x - 5, y: y - 2.5))
            path.addLine(to: CGPoint(x: x, y: y + 2.5))
            path.addLine(to: CGPoint(x: x + 5, y: y - 2.5))
            CATransaction.begin()
            CATransaction.setDisableActions(true)
            countryChevron.frame = bounds
            countryChevron.path = path.cgPath
            CATransaction.commit()
        }
        material.layer.cornerRadius = min(21, bounds.height * 0.5)
        glint.frame = bounds
        glint.cornerRadius = material.layer.cornerRadius
        CATransaction.commit()
    }

    public override func traitCollectionDidChange(_ previousTraitCollection: UITraitCollection?) {
        super.traitCollectionDidChange(previousTraitCollection)
        if traitCollection.hasDifferentColorAppearance(comparedTo: previousTraitCollection) {
            refresh()
        }
    }

    public func setInvalid(_ value: Bool) {
        guard invalid != value else { return }
        invalid = value
        updateEdge()
    }
    private func updateWinterInput() {
        if first != nil {
            frost.setInputLength((first?.text?.utf16.count ?? 0) + (second?.text?.utf16.count ?? 0))
        }
    }
    @objc private func edited() { updateWinterInput(); setInvalid(false) }
    @objc private func updateEdge() {
        let focused = first?.isFirstResponder == true || second?.isFirstResponder == true
        let emphasized = invalid || focused || UIAccessibility.isDarkerSystemColorsEnabled
        let edge: UIColor = invalid ? .systemRed : accent
        material.layer.borderWidth = emphasized ? 1.5 : 0.8
        material.layer.borderColor = edge.resolvedColor(with: traitCollection)
            .withAlphaComponent(emphasized ? 1.0 : 0.24).cgColor
    }
    @objc private func refresh() {
        let solid = UIAccessibility.isReduceTransparencyEnabled || UIAccessibility.isDarkerSystemColorsEnabled
        let reduced = UIAccessibility.isReduceMotionEnabled || ProcessInfo.processInfo.isLowPowerModeEnabled
        if solid {
            material.effect = nil
        } else {
            if #available(iOS 26.0, *), !reduced {
                let lens = UIGlassEffect(style: .regular)
                lens.isInteractive = false
                material.effect = lens
            } else {
                material.effect = UIBlurEffect(style: reduced ? .systemMaterial : .systemThinMaterial)
            }
        }
        material.contentView.backgroundColor = solid ? surface : surface.withAlphaComponent(0.32)
        if countryChevron.superlayer != nil {
            countryChevron.strokeColor = accent.resolvedColor(with: traitCollection).cgColor
        }
        glint.isHidden = solid
        glint.colors = [UIColor.white.withAlphaComponent(0.08).cgColor, UIColor.clear.cgColor,
                        UIColor.clear.cgColor, accent.withAlphaComponent(0.07).cgColor]
        updateEdge()
    }
}
