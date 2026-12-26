import UIKit

/// Lightweight visual palette passed from the host app so NebulaLinkUI stays decoupled from TelegramPresentationData.
public struct NebulaLinkTheme {
    public let background: UIColor
    public let card: UIColor
    public let text: UIColor
    public let secondaryText: UIColor
    public let accent: UIColor
    public let onAccent: UIColor
    public let dark: Bool

    public init(background: UIColor, card: UIColor, text: UIColor, secondaryText: UIColor,
                accent: UIColor, onAccent: UIColor, dark: Bool) {
        self.background = background
        self.card = card
        self.text = text
        self.secondaryText = secondaryText
        self.accent = accent
        self.onAccent = onAccent
        self.dark = dark
    }
}

/// The same live status and action are used on the dashboard and during setup.
final class NebulaLinkOverviewView: UIView {
    private let halo = UIView()
    private let symbol = UIImageView()
    private let status = UILabel()
    private let detail = UILabel()
    private let action = UIButton(type: .system)
    private var connected = false
    private var connecting = false
    var theme: NebulaLinkTheme? { didSet { setNeedsLayout() } }
    var onAction: (() -> Void)?

    override init(frame: CGRect) {
        super.init(frame: frame)
        halo.layer.cornerRadius = 81
        halo.isAccessibilityElement = false
        symbol.contentMode = .scaleAspectFit
        symbol.isAccessibilityElement = false
        symbol.translatesAutoresizingMaskIntoConstraints = false
        halo.addSubview(symbol)
        status.font = UIFontMetrics(forTextStyle: .title1).scaledFont(for: .systemFont(ofSize: 28, weight: .bold))
        status.accessibilityTraits = .header
        detail.font = .preferredFont(forTextStyle: .subheadline)
        for label in [status, detail] {
            label.adjustsFontForContentSizeCategory = true
            label.numberOfLines = 0
            label.textAlignment = .center
        }
        action.titleLabel?.font = .preferredFont(forTextStyle: .headline)
        action.titleLabel?.adjustsFontForContentSizeCategory = true
        action.titleLabel?.numberOfLines = 0
        action.titleLabel?.textAlignment = .center
        action.accessibilityIdentifier = "NebulaLink.ConnectionAction"
        action.addTarget(self, action: #selector(pressed), for: .touchUpInside)
        let stack = UIStackView(arrangedSubviews: [halo, status, detail, action])
        stack.axis = .vertical
        stack.alignment = .center
        stack.setCustomSpacing(28, after: halo)
        stack.setCustomSpacing(10, after: status)
        stack.setCustomSpacing(36, after: detail)
        stack.translatesAutoresizingMaskIntoConstraints = false
        addSubview(stack)
        NSLayoutConstraint.activate([
            stack.leadingAnchor.constraint(equalTo: leadingAnchor, constant: 24),
            stack.trailingAnchor.constraint(equalTo: trailingAnchor, constant: -24),
            stack.topAnchor.constraint(equalTo: topAnchor, constant: 32),
            stack.bottomAnchor.constraint(equalTo: bottomAnchor, constant: -12),
            halo.widthAnchor.constraint(equalToConstant: 162),
            halo.heightAnchor.constraint(equalTo: halo.widthAnchor),
            symbol.widthAnchor.constraint(equalToConstant: 70),
            symbol.heightAnchor.constraint(equalTo: symbol.widthAnchor),
            symbol.centerXAnchor.constraint(equalTo: halo.centerXAnchor),
            symbol.centerYAnchor.constraint(equalTo: halo.centerYAnchor),
            status.widthAnchor.constraint(equalTo: stack.widthAnchor),
            detail.widthAnchor.constraint(equalTo: stack.widthAnchor),
            action.widthAnchor.constraint(equalTo: stack.widthAnchor),
            action.heightAnchor.constraint(greaterThanOrEqualToConstant: 60)
        ])
    }
    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }

    func update(state: String, busy: Bool, hasSelection: Bool, russian: Bool, serverName: String?) {
        let changed = connected != (state == "connected") || connecting != (state == "connecting")
        connected = state == "connected"
        connecting = state == "connecting"
        let name = connected ? "checkmark.shield" : connecting ? "arrow.triangle.2.circlepath" : "shield"
        symbol.image = UIImage(systemName: name)
        status.text = connected ? (russian ? "Подключено" : "Connected")
            : connecting ? (russian ? "Подключение…" : "Connecting…")
            : (russian ? "Не подключено" : "Not connected")
        detail.text = serverName ?? (hasSelection || connected || connecting
            ? (russian ? "Только для Telegram" : "Telegram only")
            : (russian ? "Добавьте подписку и выберите сервер" : "Add a subscription and choose a server"))
        action.setTitle(busy ? (russian ? "Подождите…" : "Please wait…")
            : connected || connecting ? (russian ? "Отключить" : "Disconnect")
            : (russian ? "Подключить" : "Connect"), for: .normal)
        action.isEnabled = !busy && (connected || connecting || hasSelection)
        action.alpha = action.isEnabled ? 1 : 0.48
        if changed && window != nil && !UIAccessibility.isReduceMotionEnabled {
            symbol.transform = CGAffineTransform(scaleX: 0.82, y: 0.82)
            UIView.animate(withDuration: 0.22, delay: 0, options: [.beginFromCurrentState, .curveEaseOut], animations: {
                self.symbol.transform = .identity
            })
        }
        setNeedsLayout()
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        let dark = theme?.dark ?? (traitCollection.userInterfaceStyle == .dark)
        let mint = UIColor(red: 0.52, green: 1, blue: 0.86, alpha: 1)
        let teal = UIColor(red: 0, green: 0.43, blue: 0.36, alpha: 1)
        let accent = connected ? (dark ? mint : teal) : connecting ? UIColor.systemOrange : (theme?.accent ?? .systemBlue)
        halo.backgroundColor = accent.withAlphaComponent(dark ? 0.15 : 0.12)
        symbol.tintColor = accent
        status.textColor = theme?.text ?? .label
        detail.textColor = theme?.secondaryText ?? .secondaryLabel
        action.layer.cornerRadius = action.bounds.height / 2
        action.backgroundColor = mint
        action.setTitleColor(UIColor(red: 0.03, green: 0.12, blue: 0.12, alpha: 1), for: .normal)
    }
    @objc private func pressed() { onAction?() }
}
