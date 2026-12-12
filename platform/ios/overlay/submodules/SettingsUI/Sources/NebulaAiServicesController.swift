import UIKit
import AccountContext
import TelegramPresentationData
import NebulaSettingsContract

final class NebulaAiServicesController: UITableViewController {
    private let ru: Bool
    private let theme: PresentationTheme?
    private let context: AccountContext?
    private let store = NebulaAiSettings.shared.services
    private var recovery: [NebulaAiConnection] = []
    private var recoveryFailed = false
    private lazy var hero = NebulaSettingsHero(symbol: "🌐", title: ru ? "Сервисы" : "Services",
        summary: ru ? "Ваши провайдеры, модели и подключения" : "Your providers, models and connections", context: context, theme: theme)
    init(russian: Bool, theme: PresentationTheme?, context: AccountContext?) {
        self.ru = russian; self.theme = theme; self.context = context; super.init(style: .insetGrouped)
        title = russian ? "Сервисы" : "Services"
    }
    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }
    override func viewDidLoad() {
        super.viewDidLoad(); NebulaSettingsStyle.apply(theme: theme, to: self)
        tableView.rowHeight = UITableView.automaticDimension; tableView.estimatedRowHeight = 64
        navigationItem.rightBarButtonItem = UIBarButtonItem(barButtonSystemItem: .add, target: self, action: #selector(add))
        do { try store.migrateLegacy(secrets: .shared) } catch { report() }
    }
    override func viewDidLayoutSubviews() { super.viewDidLayoutSubviews(); hero.fit(in: tableView) }
    override func viewWillAppear(_ animated: Bool) {
        super.viewWillAppear(animated); hero.setPageVisible(true)
        do { recovery = try store.recoverableLegacy(secrets: .shared); recoveryFailed = false }
        catch { recovery = []; recoveryFailed = true }
        tableView.reloadData()
    }
    override func viewWillDisappear(_ animated: Bool) { super.viewWillDisappear(animated); hero.setPageVisible(false) }
    @objc private func add() {
        guard #available(iOS 15.0, *) else { open(nil); return }
        let choice = UIAlertController(title: ru ? "Подключить сервис" : "Connect service", message: nil, preferredStyle: .actionSheet)
        choice.popoverPresentationController?.barButtonItem = navigationItem.rightBarButtonItem
        choice.addAction(UIAlertAction(title: "NeuroDeck", style: .default) { [weak self] _ in self?.signIn() })
        choice.addAction(UIAlertAction(title: self.ru ? "Другой сервис" : "Other service", style: .default) { [weak self] _ in self?.open(nil) })
        choice.addAction(UIAlertAction(title: ru ? "Отмена" : "Cancel", style: .cancel))
        present(choice, animated: true)
    }

    @available(iOS 15.0, *)
    private func signIn() {
        let login = UIAlertController(title: "NeuroDeck", message: ru ? "Вход на neurodeck.dev" : "Sign in to neurodeck.dev", preferredStyle: .alert)
        login.addTextField { field in
            field.placeholder = "Email"
            field.keyboardType = .emailAddress
            field.autocapitalizationType = .none
        }
        login.addTextField { field in
            field.placeholder = self.ru ? "Пароль" : "Password"
            field.isSecureTextEntry = true
        }
        login.addAction(UIAlertAction(title: ru ? "Отмена" : "Cancel", style: .cancel))
        login.addAction(UIAlertAction(title: ru ? "Войти" : "Sign in", style: .default) { [weak self, weak login] _ in
            guard let self, let fields = login?.textFields, fields.count == 2,
                  let email = fields[0].text, let password = fields[1].text else { return }
            fields[1].text = nil
            self.navigationItem.rightBarButtonItem?.isEnabled = false
            Task { @MainActor [weak self] in
                defer { self?.navigationItem.rightBarButtonItem?.isEnabled = true }
                do {
                    let token = try await NebulaAiModelCatalog.signIn(email: email, password: password)
                    guard let self, self.view.window != nil else { return }
                    let service = NebulaAiConnection(name: "NeuroDeck", provider: .custom, model: "auto", endpoint: NebulaAiModelCatalog.neuroDeck)
                    try self.store.save(service, apiKey: token, secrets: .shared)
                    try self.store.select(service.id)
                    self.tableView.reloadData()
                } catch {
                    guard let self, self.view.window != nil else { return }
                    let failure = UIAlertController(title: self.ru ? "Не удалось подключить NeuroDeck" : "Could not connect NeuroDeck", message: nil, preferredStyle: .alert)
                    failure.addAction(UIAlertAction(title: "OK", style: .default))
                    self.present(failure, animated: true)
                }
            }
        })
        present(login, animated: true)
    }
    private func open(_ value: NebulaAiConnection?, recovering: Bool = false) { navigationController?.pushViewController(NebulaAiConnectionController(connection: value, russian: ru, theme: theme, recovering: recovering), animated: true) }
    override func numberOfSections(in tableView: UITableView) -> Int { recovery.isEmpty && !recoveryFailed ? 1 : 2 }
    override func tableView(_ tableView: UITableView, numberOfRowsInSection section: Int) -> Int { section == 0 ? store.connections.count : recovery.count }
    override func tableView(_ tableView: UITableView, titleForHeaderInSection section: Int) -> String? { section == 1 ? (ru ? "Восстановить прежние подключения" : "Recover previous connections") : nil }
    override func tableView(_ tableView: UITableView, titleForFooterInSection section: Int) -> String? {
        if section == 1 { return recoveryFailed ? (ru ? "Не удалось прочитать прежние ключи. Разблокируйте устройство и откройте страницу снова." : "Could not read previous keys. Unlock the device and reopen this page.") : (ru ? "Заполните недостающие поля и сохраните. Прежние данные и ключи сохраняются; подключение не выбирается автоматически." : "Fill in missing fields and save. Previous data and keys are retained; the connection is not selected automatically.") }
        return store.hasLoadError ? (ru ? "Не удалось прочитать подключения. Сохранённые данные не изменены." : "Could not read connections. Stored data was not changed.")
            : (ru ? "Нажмите, чтобы выбрать. Кнопка справа открывает настройки подключения." : "Tap to select. The button on the right opens connection settings.")
    }
    override func tableView(_ tableView: UITableView, cellForRowAt indexPath: IndexPath) -> UITableViewCell {
        if indexPath.section == 1 {
            let cell = UITableViewCell(style: .subtitle, reuseIdentifier: nil)
            cell.textLabel?.text = recovery[indexPath.row].provider.title
            cell.detailTextLabel?.text = ru ? "Завершить настройку сервиса" : "Complete service setup"
            cell.accessoryType = .disclosureIndicator; NebulaSettingsStyle.finish(cell, theme: theme); return cell
        }
        let value = store.connections[indexPath.row]
        let cell = UITableViewCell(style: .subtitle, reuseIdentifier: nil)
        cell.textLabel?.text = value.name; cell.detailTextLabel?.text = value.provider.title + (value.model.isEmpty ? "" : " · " + value.model)
        cell.accessoryType = .detailButton; NebulaSettingsStyle.finish(cell, theme: theme)
        if value.id == store.active?.id { cell.backgroundColor = (theme?.list.itemAccentColor ?? .systemBlue).withAlphaComponent(0.16); cell.accessibilityTraits.insert(.selected) }
        return cell
    }
    override func tableView(_ tableView: UITableView, accessoryButtonTappedForRowWith indexPath: IndexPath) { open(store.connections[indexPath.row]) }
    override func tableView(_ tableView: UITableView, didSelectRowAt indexPath: IndexPath) {
        if indexPath.section == 1 { open(recovery[indexPath.row], recovering: true); return }
        do { try store.select(store.connections[indexPath.row].id); tableView.reloadData() } catch { report() }
    }
    private func report() {
        let alert = UIAlertController(title: ru ? "Не удалось сохранить подключение" : "Could not save the connection", message: ru ? "Проверьте доступ к связке ключей и повторите." : "Check Keychain access and try again.", preferredStyle: .alert)
        alert.addAction(UIAlertAction(title: "OK", style: .default)); present(alert, animated: true)
    }
}

final class NebulaAiConnectionController: UITableViewController {
    private let ru: Bool
    private let theme: PresentationTheme?
    private let isNew: Bool
    private let recovering: Bool
    private let audioSpeech: Bool?
    private let savedCallback: ((NebulaAiConnection) -> Void)?
    private var catalogTask: Task<Void, Never>?
    private var catalogRevision = 0
    private var value: NebulaAiConnection
    private let nameField = UITextField()
    private let modelField = UITextField()
    private let endpointField = UITextField()
    private let geminiField = UITextField()
    private let geminiProxy = UISwitch()
    private let keyField = UITextField()
    init(connection: NebulaAiConnection?, russian: Bool, theme: PresentationTheme?, recovering: Bool = false, audioSpeech: Bool? = nil, audioProvider: NebulaAiProvider = .openAI, savedCallback: ((NebulaAiConnection) -> Void)? = nil) {
        var initial = connection ?? NebulaAiConnection(name: "", provider: .openAI)
        if let audioSpeech, connection == nil { initial.provider = audioProvider; initial.name = audioProvider.title + (russian ? " · аудио" : " · audio"); initial.model = Self.audioModel(provider: audioProvider, speech: audioSpeech) }
        value = initial; self.audioSpeech = audioSpeech; self.savedCallback = savedCallback
        isNew = connection == nil || recovering; ru = russian; self.theme = theme; self.recovering = recovering
        super.init(style: .insetGrouped)
        title = russian ? (connection == nil ? "Новый сервис" : "Настройки сервиса") : (connection == nil ? "New service" : "Service settings")
        if recovering { title = russian ? "Восстановление сервиса" : "Recover service" }
    }
    private var providers: [NebulaAiProvider] { audioSpeech == nil ? NebulaAiProvider.allCases : [.openAI, .gemini] }
    private static func audioModel(provider: NebulaAiProvider, speech: Bool) -> String { provider == .openAI ? (speech ? "gpt-4o-mini-tts" : "gpt-4o-mini-transcribe") : (speech ? "gemini-3.8-flash-tts" : "gemini-3.8-flash") }
    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }
    override func viewDidLoad() {
        super.viewDidLoad(); NebulaSettingsStyle.apply(theme: theme, to: self)
        tableView.keyboardDismissMode = .interactive; tableView.rowHeight = UITableView.automaticDimension; tableView.estimatedRowHeight = 60
        nameField.text = value.name; modelField.text = value.model; endpointField.text = value.endpoint
        let labels = ru ? ["Название сервиса", "ID модели", "HTTPS-адрес API", "Новый API-ключ"] : ["Service name", "Model ID", "HTTPS API address", "New API key"]
        for (field, label) in zip([nameField, modelField, endpointField, keyField], labels) {
            field.placeholder = label; field.accessibilityLabel = label
            field.font = .preferredFont(forTextStyle: .body); field.adjustsFontForContentSizeCategory = true
            field.autocapitalizationType = .none; field.autocorrectionType = .no
            field.textColor = theme?.list.itemPrimaryTextColor ?? .label
            field.addTarget(self, action: #selector(cancelCatalog), for: .editingChanged)
        }
        keyField.isSecureTextEntry = true; endpointField.keyboardType = .URL
        geminiField.keyboardType = .URL
        geminiField.autocorrectionType = .no; geminiField.autocapitalizationType = .none
        geminiField.font = .preferredFont(forTextStyle: .body); geminiField.adjustsFontForContentSizeCategory = true
        geminiField.textColor = theme?.list.itemPrimaryTextColor ?? .label
        geminiField.placeholder = ru ? "Base URL · пусто для Google" : "Base URL · blank for Google"
        geminiField.accessibilityLabel = geminiField.placeholder
        geminiField.addTarget(self, action: #selector(geminiChanged), for: .editingChanged)
        geminiProxy.accessibilityLabel = ru ? "Требовать системный прокси" : "Require a system proxy"
        geminiProxy.addTarget(self, action: #selector(cancelCatalog), for: .valueChanged)
        if #unavailable(iOS 17.0) { geminiProxy.isEnabled = false }
        if value.provider == .gemini, let previous = try? existingGemini(),
           let route = try? NebulaGeminiRoute(record: previous) {
            if route.base.absoluteString != NebulaGeminiRoute.google { geminiField.text = route.base.absoluteString }
            geminiProxy.isOn = route.requireProxy
            if route.requireProxy { geminiProxy.isEnabled = true } // Allow reset after a device downgrade.
        }
        navigationItem.rightBarButtonItem = UIBarButtonItem(title: ru ? "Сохранить" : "Save", style: .done, target: self, action: #selector(save))
    }
    @objc private func geminiChanged() {
        keyField.text = ""
        cancelCatalog()
    }
    private func existingGemini() throws -> String? {
        guard value.provider == .gemini else { return nil }
        if recovering {
            guard value.id == "legacy-\(NebulaAiProvider.gemini.rawValue)" else { return nil }
            return try NebulaAiSecrets.shared.key(for: .gemini)
        }
        guard NebulaAiSettings.shared.services.connections.contains(where: {
            $0.id == value.id && $0.provider == .gemini
        }) else { return nil }
        return try NebulaAiSecrets.shared.serviceKey(id: value.id)
    }
    private func geminiCredential() throws -> String {
        try NebulaGeminiRoute.updated(saved: existingGemini(), entered: keyField.text ?? "",
            address: geminiField.text ?? "", requireProxy: geminiProxy.isOn)
    }
    override func numberOfSections(in tableView: UITableView) -> Int { isNew ? 3 : 4 }
    private var fields: [UITextField] { value.provider == .appleIntelligence ? [nameField] : value.provider == .custom ? [nameField, endpointField, modelField, keyField] : value.provider == .gemini ? [nameField, geminiField, modelField, keyField] : [nameField, modelField, keyField] }
    override func tableView(_ tableView: UITableView, numberOfRowsInSection section: Int) -> Int { section == 0 ? providers.count : section == 1 ? fields.count + (value.provider == .gemini ? 1 : 0) : section == 2 && value.provider == .appleIntelligence ? 0 : 1 }
    override func tableView(_ tableView: UITableView, titleForFooterInSection section: Int) -> String? {
        if section == 1 && value.provider == .gemini {
            return ru
                ? "Для зеркала укажите доверенный HTTPS-адрес, например https://ai.example/v1beta, и отдельный ключ. Туда уйдут запросы этого сервиса, включая переводы и аудио. Для возврата очистите адрес и введите ключ Google. Обязательный HTTP-прокси работает с iOS 17; если он не настроен, запрос не начнётся."
                : "Use a trusted HTTPS mirror, e.g. https://ai.example/v1beta, with its own key. It receives this service’s requests, including translations and audio. Clear the address and enter a Google key to reset. Requiring a system HTTP proxy needs iOS 17 and blocks requests if none is set."
        }
        return section == 1 ? (ru ? "Пустое поле ключа сохраняет прежний ключ. Он хранится только в связке ключей." : "An empty key field keeps the existing key. Keys are stored only in Keychain.") : nil
    }
    override func tableView(_ tableView: UITableView, cellForRowAt indexPath: IndexPath) -> UITableViewCell {
        let cell = UITableViewCell(style: .default, reuseIdentifier: nil); NebulaSettingsStyle.finish(cell, theme: theme)
        if indexPath.section == 0 {
            let provider = providers[indexPath.row]
            cell.textLabel?.text = provider == .custom ? (ru ? "Свой сервис" : "Custom service") : provider.title
            if provider == value.provider { cell.backgroundColor = (theme?.list.itemAccentColor ?? .systemBlue).withAlphaComponent(0.16); cell.accessibilityTraits.insert(.selected) }
        } else if indexPath.section == 1 && value.provider == .gemini && indexPath.row == fields.count {
            cell.textLabel?.text = geminiProxy.accessibilityLabel
            cell.textLabel?.numberOfLines = 0; cell.accessoryView = geminiProxy; cell.selectionStyle = .none
        } else if indexPath.section == 1 {
            let field = fields[indexPath.row]; field.translatesAutoresizingMaskIntoConstraints = false
            cell.contentView.addSubview(field)
            NSLayoutConstraint.activate([field.leadingAnchor.constraint(equalTo: cell.contentView.leadingAnchor, constant: 16), field.trailingAnchor.constraint(equalTo: cell.contentView.trailingAnchor, constant: -16), field.topAnchor.constraint(equalTo: cell.contentView.topAnchor, constant: 8), field.bottomAnchor.constraint(equalTo: cell.contentView.bottomAnchor, constant: -8)])
            cell.contentView.heightAnchor.constraint(greaterThanOrEqualToConstant: 56).isActive = true
            cell.selectionStyle = .none
        } else if indexPath.section == 2 { cell.textLabel?.text = catalogTask == nil ? (ru ? "Выбрать модель из списка" : "Choose a model from the list") : (ru ? "Остановить загрузку моделей" : "Stop loading models"); cell.accessoryType = .disclosureIndicator
        } else { cell.textLabel?.text = ru ? "Удалить сервис" : "Delete service"; cell.textLabel?.textColor = .systemRed }
        return cell
    }
    override func tableView(_ tableView: UITableView, didSelectRowAt indexPath: IndexPath) {
        if indexPath.section == 0 {
            cancelCatalog(); view.endEditing(true)
            let provider = providers[indexPath.row]
            if provider != value.provider { keyField.text = "" }
            if let audioSpeech, provider != value.provider { keyField.text = ""; modelField.text = Self.audioModel(provider: provider, speech: audioSpeech); nameField.text = provider.title + (ru ? " · аудио" : " · audio") }
            value.provider = provider; tableView.reloadData()
        } else if indexPath.section == 2 { chooseModel()
        } else if indexPath.section == 3 {
            let alert = UIAlertController(title: ru ? "Удалить сервис и его ключ?" : "Delete this service and its key?", message: nil, preferredStyle: .alert)
            alert.addAction(UIAlertAction(title: ru ? "Отмена" : "Cancel", style: .cancel))
            alert.addAction(UIAlertAction(title: ru ? "Удалить" : "Delete", style: .destructive) { [weak self] _ in
                guard let self else { return }
                do { try NebulaAiSettings.shared.services.remove(self.value.id, secrets: .shared); self.navigationController?.popViewController(animated: true) } catch { self.report() }
            }); present(alert, animated: true)
        }
    }
    override func viewWillDisappear(_ animated: Bool) { super.viewWillDisappear(animated); cancelCatalog() }
    deinit { catalogTask?.cancel() }
    @objc private func cancelCatalog() {
        catalogRevision += 1; catalogTask?.cancel(); catalogTask = nil
        if isViewLoaded, value.provider != .appleIntelligence { tableView.reloadRows(at: [IndexPath(row: 0, section: 2)], with: .none) }
    }
    private func chooseModel() {
        if catalogTask != nil { cancelCatalog(); return }
        guard #available(iOS 15.0, *) else { reportCatalog(); return }
        view.endEditing(true)
        var connection = value; connection.endpoint = value.provider == .gemini ? "" : (endpointField.text ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
        var key = (keyField.text ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
        do {
            if connection.provider == .gemini {
                key = try geminiCredential()
            } else if key.isEmpty, let original = NebulaAiSettings.shared.services.connections.first(where: { $0.id == connection.id }), original.provider == connection.provider, original.url?.host == connection.url?.host {
                key = try NebulaAiSecrets.shared.serviceKey(id: connection.id) ?? ""
            } else if key.isEmpty, recovering, let original = try NebulaAiSettings.shared.services.recoverableLegacy(secrets: .shared).first(where: { $0.id == connection.id }), original.provider == connection.provider, let host = original.url?.host, host == connection.url?.host {
                key = try NebulaAiSecrets.shared.key(for: original.provider) ?? ""
            }
        } catch { reportCatalog(); return }
        guard !key.isEmpty, connection.url != nil else { reportCatalog(); return }
        catalogRevision += 1; let revision = catalogRevision
        catalogTask = Task { @MainActor [weak self] in
            do {
                let models = try await NebulaAiModelCatalog.load(connection: connection, key: key)
                guard let self, !Task.isCancelled, revision == self.catalogRevision, self.view.window != nil else { return }
                self.catalogTask = nil; self.tableView.reloadRows(at: [IndexPath(row: 0, section: 2)], with: .none)
                NebulaChoiceController.show(from: self, title: self.ru ? "Модель" : "Model", choices: models, selected: models.firstIndex(of: self.modelField.text ?? ""), russian: self.ru, theme: self.theme, searchable: true, searchPlaceholder: self.ru ? "Поиск модели" : "Search models") { [weak self] index in self?.modelField.text = models[index] }
            } catch {
                guard let self, !Task.isCancelled, revision == self.catalogRevision else { return }
                self.catalogTask = nil; self.tableView.reloadRows(at: [IndexPath(row: 0, section: 2)], with: .none); self.reportCatalog()
            }
        }
        tableView.reloadRows(at: [IndexPath(row: 0, section: 2)], with: .none)
    }
    private func reportCatalog() {
        guard presentedViewController == nil else { return }
        let alert = UIAlertController(title: ru ? "Не удалось загрузить модели" : "Could not load models", message: ru ? "Проверьте ключ и адрес API. Сервис должен поддерживать список моделей; ID можно ввести вручную. Загрузка списка доступна с iOS 15." : "Check the API key and address. The service must support model listing; you can enter the ID manually. Loading the list requires iOS 15.", preferredStyle: .alert)
        alert.addAction(UIAlertAction(title: "OK", style: .default)); present(alert, animated: true)
    }
    @objc private func save() {
        value.name = (nameField.text ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
        value.model = (modelField.text ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
        value.endpoint = value.provider == .gemini ? "" : (endpointField.text ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
        var key = (keyField.text ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
        if value.provider == .gemini {
            do { key = try geminiCredential() } catch { report(); return }
        }
        if audioSpeech != nil && isNew && key.isEmpty {
            let alert = UIAlertController(title: ru ? "Добавьте API-ключ" : "Add an API key", message: ru ? "Для этого аудиосервиса нужен ваш ключ OpenAI или Gemini." : "This audio service needs your OpenAI or Gemini key.", preferredStyle: .alert)
            alert.addAction(UIAlertAction(title: "OK", style: .default)); present(alert, animated: true); return
        }
        do {
            if recovering { try NebulaAiSettings.shared.services.recoverLegacy(value, apiKey: key.isEmpty ? nil : key, secrets: .shared) }
            else { try NebulaAiSettings.shared.services.save(value, apiKey: key.isEmpty ? nil : key, secrets: .shared) }
            savedCallback?(value)
            navigationController?.popViewController(animated: true)
        } catch { report() }
    }
    private func report() {
        let alert = UIAlertController(title: ru ? "Проверьте данные сервиса" : "Check service details", message: ru ? "Нужны название, модель и корректный HTTPS-адрес. При смене провайдера или адреса введите новый ключ." : "Enter a name, model and valid HTTPS address. When changing provider or address, enter a new key.", preferredStyle: .alert)
        alert.addAction(UIAlertAction(title: "OK", style: .default)); present(alert, animated: true)
    }
}
