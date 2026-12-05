import UIKit
import AccountContext
import TelegramCore
import Postbox
import SwiftSignalKit
import TelegramPresentationData
import NebulaSettingsContract

/// "What did I miss": text-only AI summary of recent messages in the chat (parity with Android `NebulaMissed`).
/// Media, files and voice notes are never read or sent.
public final class NebulaMissedSummaryController: UIViewController {
    private let context: AccountContext
    private let peerId: PeerId
    private let theme: PresentationTheme
    private let ru: Bool
    private let loadDisposable = MetaDisposable()
    private var task: Task<Void, Never>?
    private var summaryText = ""

    private lazy var header = NebulaAiPanelHeader(
        kind: .chat,
        title: text("Кратко о пропущенном", "What you missed"),
        detail: text("Только текст сообщений · без медиа", "Message text only · no media"),
        theme: theme
    )
    private let card = UIView()
    private let bodyStack = UIStackView()
    private let statusLabel = UILabel()
    private let copyButton = UIButton(type: .system)
    private let retryButton = UIButton(type: .system)

    public init(context: AccountContext, peerId: PeerId, russian: Bool, theme: PresentationTheme) {
        self.context = context
        self.peerId = peerId
        self.ru = russian
        self.theme = theme
        super.init(nibName: nil, bundle: nil)
        title = text("Сводка чата", "Chat summary")
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }
    private func text(_ ru: String, _ en: String) -> String { self.ru ? ru : en }

    public override func viewDidLoad() {
        super.viewDidLoad()
        NebulaSettingsStyle.apply(theme: theme, to: self)
        view.backgroundColor = theme.list.blocksBackgroundColor.withAlphaComponent(1)
        navigationItem.rightBarButtonItem = UIBarButtonItem(image: UIImage(systemName: "slider.horizontal.3"), style: .plain, target: self, action: #selector(openSettings))

        let scroll = UIScrollView()
        scroll.translatesAutoresizingMaskIntoConstraints = false
        view.addSubview(scroll)
        let stack = UIStackView()
        stack.axis = .vertical
        stack.spacing = 14
        stack.translatesAutoresizingMaskIntoConstraints = false
        scroll.addSubview(stack)

        NSLayoutConstraint.activate([
            scroll.leadingAnchor.constraint(equalTo: view.safeAreaLayoutGuide.leadingAnchor),
            scroll.trailingAnchor.constraint(equalTo: view.safeAreaLayoutGuide.trailingAnchor),
            scroll.topAnchor.constraint(equalTo: view.safeAreaLayoutGuide.topAnchor),
            scroll.bottomAnchor.constraint(equalTo: view.safeAreaLayoutGuide.bottomAnchor),
            stack.leadingAnchor.constraint(equalTo: scroll.contentLayoutGuide.leadingAnchor, constant: 16),
            stack.trailingAnchor.constraint(equalTo: scroll.contentLayoutGuide.trailingAnchor, constant: -16),
            stack.topAnchor.constraint(equalTo: scroll.contentLayoutGuide.topAnchor, constant: 8),
            stack.bottomAnchor.constraint(equalTo: scroll.contentLayoutGuide.bottomAnchor, constant: -20),
            stack.widthAnchor.constraint(equalTo: scroll.frameLayoutGuide.widthAnchor, constant: -32)
        ])

        stack.addArrangedSubview(header)
        NebulaAiPanelUi.card(card, theme: theme, radius: 18)
        bodyStack.axis = .vertical
        bodyStack.spacing = 10
        bodyStack.translatesAutoresizingMaskIntoConstraints = false
        card.addSubview(bodyStack)
        NSLayoutConstraint.activate([
            bodyStack.leadingAnchor.constraint(equalTo: card.leadingAnchor, constant: 16),
            bodyStack.trailingAnchor.constraint(equalTo: card.trailingAnchor, constant: -16),
            bodyStack.topAnchor.constraint(equalTo: card.topAnchor, constant: 14),
            bodyStack.bottomAnchor.constraint(equalTo: card.bottomAnchor, constant: -14)
        ])
        statusLabel.font = .preferredFont(forTextStyle: .body)
        statusLabel.adjustsFontForContentSizeCategory = true
        statusLabel.textColor = theme.list.itemPrimaryTextColor
        statusLabel.numberOfLines = 0
        bodyStack.addArrangedSubview(statusLabel)
        stack.addArrangedSubview(card)

        copyButton.setTitle(text("Скопировать сводку", "Copy summary"), for: .normal)
        NebulaAiPanelUi.button(copyButton, theme: theme, primary: true)
        copyButton.isHidden = true
        copyButton.addTarget(self, action: #selector(copySummary), for: .touchUpInside)
        stack.addArrangedSubview(copyButton)

        retryButton.setTitle(text("Обновить сводку", "Refresh summary"), for: .normal)
        NebulaAiPanelUi.button(retryButton, theme: theme, primary: false)
        retryButton.addTarget(self, action: #selector(run), for: .touchUpInside)
        stack.addArrangedSubview(retryButton)

        run()
    }

    public override func viewWillDisappear(_ animated: Bool) {
        super.viewWillDisappear(animated)
        task?.cancel(); task = nil
        loadDisposable.set(nil)
        header.setBusy(false)
    }

    deinit {
        task?.cancel()
        loadDisposable.dispose()
    }

    @objc private func run() {
        task?.cancel(); task = nil
        loadDisposable.set(nil)
        summaryText = ""
        copyButton.isHidden = true
        resetBody(text("Собираем текстовые сообщения…", "Loading text messages…"))

        guard peerId.namespace != Namespaces.Peer.SecretChat else {
            resetBody(text("Сводка недоступна для секретных чатов.", "Summary is unavailable for secret chats."))
            return
        }
        guard NebulaLiveTranslation.ready else {
            resetBody(text("Сначала подключите сервис ИИ в настройках.", "Connect an AI service in settings first."))
            return
        }

        header.setBusy(true)
        retryButton.isEnabled = false
        let peerId = self.peerId
        loadDisposable.set((context.account.postbox.transaction { transaction -> [NebulaMissedPrompt.Item] in
            var items: [NebulaMissedPrompt.Item] = []
            transaction.scanTopMessages(peerId: peerId, namespace: Namespaces.Message.Cloud, limit: NebulaMissedPrompt.maxMessages) { message in
                if message.media.contains(where: { $0 is TelegramMediaAction }) { return true }
                let trimmed = message.text.trimmingCharacters(in: .whitespacesAndNewlines)
                if trimmed.isEmpty { return true }
                let sender = message.author.map { EnginePeer($0).compactDisplayTitle } ?? ""
                items.append(NebulaMissedPrompt.Item(sender: sender, text: trimmed))
                return items.count < NebulaMissedPrompt.maxMessages
            }
            items.reverse()
            return items
        } |> deliverOnMainQueue).start(next: { [weak self] items in
            guard let self else { return }
            let request = NebulaMissedPrompt.build(items)
            guard request.used > 0 else {
                self.header.setBusy(false)
                self.retryButton.isEnabled = true
                self.resetBody(self.text("Текстовых сообщений для сводки не найдено.", "No text messages found to summarize."))
                return
            }
            self.resetBody(self.text("Анализируем \(request.used) сообщ.…", "Summarizing \(request.used) messages…"))
            let language = self.ru ? "ru" : "en"
            let instruction = NebulaMissedPrompt.instruction(language: language)
            self.task = Task { @MainActor [weak self] in
                guard let self else { return }
                do {
                    let service = NebulaAiService(instructions: instruction)
                    let answer = try await service.generate(input: request.input)
                    guard !Task.isCancelled else { return }
                    var bullets = NebulaMissedPrompt.bullets(answer)
                    if bullets.isEmpty {
                        let fallback = answer.trimmingCharacters(in: .whitespacesAndNewlines)
                        if !fallback.isEmpty { bullets = [fallback] }
                    }
                    self.renderBullets(bullets, request: request)
                } catch {
                    guard !Task.isCancelled else { return }
                    self.resetBody(NebulaAiService.message(for: error, russian: self.ru))
                }
                self.header.setBusy(false)
                self.retryButton.isEnabled = true
            }
        }))
    }

    private func resetBody(_ message: String) {
        for view in bodyStack.arrangedSubviews {
            bodyStack.removeArrangedSubview(view)
            view.removeFromSuperview()
        }
        statusLabel.text = message
        bodyStack.addArrangedSubview(statusLabel)
    }

    private func renderBullets(_ bullets: [String], request: NebulaMissedPrompt.Request) {
        for view in bodyStack.arrangedSubviews {
            bodyStack.removeArrangedSubview(view)
            view.removeFromSuperview()
        }
        for line in bullets {
            let label = UILabel()
            label.font = .preferredFont(forTextStyle: .body)
            label.adjustsFontForContentSizeCategory = true
            label.textColor = theme.list.itemPrimaryTextColor
            label.numberOfLines = 0
            label.text = "•  " + line
            bodyStack.addArrangedSubview(label)
        }
        if request.truncated {
            let note = UILabel()
            note.font = .preferredFont(forTextStyle: .footnote)
            note.adjustsFontForContentSizeCategory = true
            note.textColor = theme.list.itemSecondaryTextColor
            note.numberOfLines = 0
            note.text = text("Учтены последние \(request.used) из \(request.total) текстовых сообщений.", "Covers \(request.used) of \(request.total) text messages.")
            bodyStack.addArrangedSubview(note)
        }
        summaryText = bullets.map { "• " + $0 }.joined(separator: "\n")
        copyButton.isHidden = summaryText.isEmpty
    }

    @objc private func copySummary() {
        guard !summaryText.isEmpty else { return }
        UIPasteboard.general.string = summaryText
    }

    @objc private func openSettings() {
        navigationController?.pushViewController(NebulaAiController(russian: ru, theme: theme, account: String(context.account.peerId.toInt64()), peer: String(peerId.toInt64()), context: context), animated: true)
    }
}
