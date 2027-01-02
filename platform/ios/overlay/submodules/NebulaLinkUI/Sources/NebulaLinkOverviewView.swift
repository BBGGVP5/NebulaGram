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

private final class NebulaConnectionButton: UIButton {
    override func layoutSubviews() {
        super.layoutSubviews()
        // The parent stack can still have the previous size during a header resize.
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        clipsToBounds = true
        layer.cornerRadius = min(bounds.width, bounds.height) * 0.5
        CATransaction.commit()
    }
}

/// The same live status and action are used on the dashboard and during setup.
final class NebulaLinkOverviewView: UIView {
    private let halo = UIView()
    private let symbol = UIImageView()
    private let status = UILabel()
    private let detail = UILabel()
    private let action = NebulaConnectionButton(type: .custom)
    private var connected = false
    private var connecting = false
    var theme: NebulaLinkTheme? { didSet { setNeedsLayout() } }
    var onAction: (() -> Void)?

    init(compact: Bool) {
        super.init(frame: .zero)
        let diameter: CGFloat = compact ? 88 : 162
        halo.layer.cornerRadius = diameter / 2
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
        stack.setCustomSpacing(compact ? 12 : 28, after: halo)
        stack.setCustomSpacing(10, after: status)
        stack.setCustomSpacing(compact ? 16 : 36, after: detail)
        stack.translatesAutoresizingMaskIntoConstraints = false
        addSubview(stack)
        NSLayoutConstraint.activate([
            stack.leadingAnchor.constraint(equalTo: leadingAnchor, constant: 24),
            stack.trailingAnchor.constraint(equalTo: trailingAnchor, constant: -24),
            stack.topAnchor.constraint(equalTo: topAnchor, constant: compact ? 12 : 32),
            stack.bottomAnchor.constraint(equalTo: bottomAnchor, constant: -12),
            halo.widthAnchor.constraint(equalToConstant: diameter),
            halo.heightAnchor.constraint(equalTo: halo.widthAnchor),
            symbol.widthAnchor.constraint(equalToConstant: compact ? 42 : 70),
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
        action.setTitle(connecting ? (russian ? "Отменить" : "Cancel")
            : busy ? (russian ? "Подождите…" : "Please wait…")
            : connected ? (russian ? "Отключить" : "Disconnect")
            : (russian ? "Подключить" : "Connect"), for: .normal)
        action.isEnabled = connecting || (!busy && (connected || hasSelection))
        action.alpha = action.isEnabled ? 1 : 0.48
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
        action.backgroundColor = mint
        action.setTitleColor(UIColor(red: 0.03, green: 0.12, blue: 0.12, alpha: 1), for: .normal)
    }
    @objc private func pressed() { onAction?() }
}
