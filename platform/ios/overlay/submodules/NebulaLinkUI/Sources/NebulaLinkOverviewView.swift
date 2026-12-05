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

/// A static, self-sizing status surface. No blur snapshots or display-link work.
final class NebulaLinkOverviewView: UIView {
    private let card = UIView()
    private let gradient = CAGradientLayer()
    private let badge = UIView()
    private let status = UILabel()
    private let detail = UILabel()
    private let action = UIButton(type: .system)
    private let symbol = UIImageView(image: UIImage(systemName: "shield.fill"))
    private var connected = false
    private var connecting = false
    var theme: NebulaLinkTheme? { didSet { setNeedsLayout() } }
    var onAction: (() -> Void)?

    override init(frame: CGRect) {
        super.init(frame: frame)
        card.layer.cornerRadius = 24
        card.layer.cornerCurve = .continuous
        card.clipsToBounds = true
        card.layer.insertSublayer(gradient, at: 0)
        card.translatesAutoresizingMaskIntoConstraints = false
        addSubview(card)
        status.font = UIFontMetrics(forTextStyle: .title3).scaledFont(for: .systemFont(ofSize: 20, weight: .bold))
        detail.font = .preferredFont(forTextStyle: .subheadline)
        detail.textColor = .secondaryLabel
        for label in [status, detail] {
            label.numberOfLines = 0
            label.adjustsFontForContentSizeCategory = true
        }
        status.accessibilityTraits = .header
        badge.layer.cornerRadius = 22
        badge.layer.cornerCurve = .continuous
        badge.translatesAutoresizingMaskIntoConstraints = false
        symbol.contentMode = .scaleAspectFit
        symbol.isAccessibilityElement = false
        symbol.translatesAutoresizingMaskIntoConstraints = false
        badge.addSubview(symbol)
        NSLayoutConstraint.activate([
            badge.widthAnchor.constraint(equalToConstant: 44),
            badge.heightAnchor.constraint(equalToConstant: 44),
            symbol.centerXAnchor.constraint(equalTo: badge.centerXAnchor),
            symbol.centerYAnchor.constraint(equalTo: badge.centerYAnchor),
            symbol.widthAnchor.constraint(equalToConstant: 22),
            symbol.heightAnchor.constraint(equalToConstant: 22)
        ])
        let labels = UIStackView(arrangedSubviews: [status, detail])
        labels.axis = .vertical
        labels.spacing = 4
        let heading = UIStackView(arrangedSubviews: [badge, labels])
        heading.spacing = 14
        heading.alignment = .center
        action.titleLabel?.font = UIFontMetrics(forTextStyle: .headline).scaledFont(for: .systemFont(ofSize: 16, weight: .semibold))
        action.titleLabel?.adjustsFontForContentSizeCategory = true
        action.titleLabel?.numberOfLines = 0
        action.titleLabel?.textAlignment = .center
        var configuration = UIButton.Configuration.plain()
        configuration.contentInsets = NSDirectionalEdgeInsets(top: 13, leading: 18, bottom: 13, trailing: 18)
        action.configuration = configuration
        action.layer.cornerRadius = 25
        action.layer.cornerCurve = .continuous
        action.clipsToBounds = true
        action.accessibilityIdentifier = "NebulaLink.ConnectionAction"
        action.addTarget(self, action: #selector(pressed), for: .touchUpInside)
        let stack = UIStackView(arrangedSubviews: [heading, action])
        stack.axis = .vertical
        stack.spacing = 18
        stack.translatesAutoresizingMaskIntoConstraints = false
        card.addSubview(stack)
        NSLayoutConstraint.activate([
            card.leadingAnchor.constraint(equalTo: leadingAnchor, constant: 16),
            card.trailingAnchor.constraint(equalTo: trailingAnchor, constant: -16),
            card.topAnchor.constraint(equalTo: topAnchor, constant: 10),
            card.bottomAnchor.constraint(equalTo: bottomAnchor, constant: -12),
            stack.leadingAnchor.constraint(equalTo: card.leadingAnchor, constant: 18),
            stack.trailingAnchor.constraint(equalTo: card.trailingAnchor, constant: -18),
            stack.topAnchor.constraint(equalTo: card.topAnchor, constant: 18),
            stack.bottomAnchor.constraint(equalTo: card.bottomAnchor, constant: -18),
            action.heightAnchor.constraint(greaterThanOrEqualToConstant: 50)
        ])
    }
    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }

    func update(state: String, busy: Bool, hasSelection: Bool, russian: Bool) {
        connected = state == "connected"
        let connecting = state == "connecting"
        self.connecting = connecting
        symbol.image = UIImage(systemName: connected ? "lock.shield.fill" : connecting ? "arrow.triangle.2.circlepath" : "shield.fill")
        status.text = connected ? (russian ? "Подключено" : "Connected")
            : connecting ? (russian ? "Подключение…" : "Connecting…")
            : (russian ? "Не подключено" : "Not connected")
        detail.text = connected
            ? (russian ? "Прокси включён для Telegram. Это не системный VPN." : "Proxy enabled for Telegram. Not a system VPN.")
            : (russian ? "Добавьте подписку и выберите сервер ниже." : "Add a subscription and choose a server below.")
        let title = busy ? (russian ? "Подождите…" : "Please wait…")
            : connected || connecting ? (russian ? "Отключить" : "Disconnect")
            : (russian ? "Подключить" : "Connect")
        action.setTitle(title, for: .normal)
        action.isEnabled = !busy && (connected || connecting || hasSelection)
        action.alpha = action.isEnabled ? 1.0 : 0.48
        setNeedsLayout()
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        let baseAccent = theme?.accent ?? tintColor ?? UIColor.systemBlue
        let stateAccent = connected ? UIColor.systemGreen : connecting ? UIColor.systemOrange : baseAccent
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        gradient.frame = card.bounds
        gradient.startPoint = CGPoint(x: 0, y: 0)
        gradient.endPoint = CGPoint(x: 1, y: 1)
        gradient.colors = [stateAccent.withAlphaComponent(connected ? 0.14 : 0.08).resolvedColor(with: traitCollection).cgColor,
                           stateAccent.withAlphaComponent(0.02).resolvedColor(with: traitCollection).cgColor]
        CATransaction.commit()
        card.backgroundColor = theme?.card ?? .secondarySystemGroupedBackground
        card.layer.borderWidth = 1.0 / UIScreen.main.scale
        card.layer.borderColor = (connected ? UIColor.systemGreen.withAlphaComponent(0.32) : (theme?.text ?? .label).withAlphaComponent(0.08))
            .resolvedColor(with: traitCollection).cgColor
        badge.backgroundColor = stateAccent.withAlphaComponent(0.16)
        status.textColor = connected ? .systemGreen : (theme?.text ?? .label)
        detail.textColor = theme?.secondaryText ?? .secondaryLabel
        symbol.tintColor = stateAccent
        if connected || connecting {
            action.backgroundColor = UIColor.systemRed.withAlphaComponent(0.16)
            action.setTitleColor(.systemRed, for: .normal)
        } else {
            action.backgroundColor = baseAccent
            action.setTitleColor(theme?.onAccent ?? .white, for: .normal)
        }
    }
    override func traitCollectionDidChange(_ previousTraitCollection: UITraitCollection?) {
        super.traitCollectionDidChange(previousTraitCollection)
        setNeedsLayout()
    }
    @objc private func pressed() { onAction?() }
}
