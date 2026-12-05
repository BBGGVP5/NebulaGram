import UIKit
import Display
import Postbox
import TelegramCore
import TelegramPresentationData
import NebulaSettingsContract

/// "Share it beautifully": renders a message on a selectable day/night gradient card
/// ready to share, copy or save to Photos (native iOS parity with Android `NebulaMessageImage`).
public final class NebulaMessageImageController: UIViewController {
    private static let dayPairs: [(UIColor, UIColor)] = [
        (UIColor(rgb: 0x8FCB9B), UIColor(rgb: 0xE3E7A1)),
        (UIColor(rgb: 0xB5E48C), UIColor(rgb: 0x52B69A)),
        (UIColor(rgb: 0x89C2FF), UIColor(rgb: 0xB8F2E6)),
        (UIColor(rgb: 0xC3B1E1), UIColor(rgb: 0x9ADCFF)),
        (UIColor(rgb: 0x56CCF2), UIColor(rgb: 0x6FCF97)),
        (UIColor(rgb: 0xFFAFBD), UIColor(rgb: 0xFFC3A0)),
        (UIColor(rgb: 0xE0AAFF), UIColor(rgb: 0xFF9A9E)),
        (UIColor(rgb: 0xFFD86F), UIColor(rgb: 0xFC6262))
    ]

    private let russian: Bool
    private let theme: PresentationTheme
    private let authorName: String
    private let messageText: String
    private let timeText: String

    private var selected = 0
    private var dark: Bool
    private var hideText = false
    private var hideTime = false

    private let previewCard = UIView()
    private let previewGradient = CAGradientLayer()
    private let bubbleView = UIView()
    private let authorLabel = UILabel()
    private let bodyLabel = UILabel()
    private let spoilerOverlay = UIVisualEffectView(effect: UIBlurEffect(style: .regular))
    private let timeLabel = UILabel()
    private let watermarkLabel = UILabel()
    private var swatchButtons: [UIButton] = []
    private let hideTextButton = UIButton(type: .system)
    private let hideTimeButton = UIButton(type: .system)
    private let statusLabel = UILabel()

    public init(message: Message?, fallbackText: String, russian: Bool, theme: PresentationTheme) {
        self.russian = russian
        self.theme = theme
        self.dark = theme.overallDarkAppearance
        if let message {
            self.authorName = message.author.map { EnginePeer($0).compactDisplayTitle } ?? ""
            let raw = message.text.trimmingCharacters(in: .whitespacesAndNewlines)
            self.messageText = raw.isEmpty ? fallbackText : raw
            let formatter = DateFormatter()
            formatter.timeStyle = .short
            formatter.dateStyle = .none
            self.timeText = formatter.string(from: Date(timeIntervalSince1970: TimeInterval(message.timestamp)))
        } else {
            self.authorName = ""
            self.messageText = fallbackText
            let formatter = DateFormatter()
            formatter.timeStyle = .short
            formatter.dateStyle = .none
            self.timeText = formatter.string(from: Date())
        }
        super.init(nibName: nil, bundle: nil)
        title = russian ? "Поделиться красиво" : "Share it beautifully"
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }
    private func text(_ ru: String, _ en: String) -> String { russian ? ru : en }

    private static func nightColor(_ color: UIColor) -> UIColor {
        var r: CGFloat = 0, g: CGFloat = 0, b: CGFloat = 0, a: CGFloat = 1
        color.getRed(&r, green: &g, blue: &b, alpha: &a)
        return UIColor(red: r * 0.4, green: g * 0.4, blue: b * 0.4, alpha: 1)
    }

    private func gradientColors(at index: Int) -> [UIColor] {
        let pair = Self.dayPairs[max(0, min(Self.dayPairs.count - 1, index))]
        return dark ? [Self.nightColor(pair.0), Self.nightColor(pair.1)] : [pair.0, pair.1]
    }

    public override func viewDidLoad() {
        super.viewDidLoad()
        NebulaSettingsStyle.apply(theme: theme, to: self)
        view.backgroundColor = theme.list.blocksBackgroundColor.withAlphaComponent(1)
        navigationItem.rightBarButtonItem = UIBarButtonItem(image: UIImage(systemName: dark ? "sun.max" : "moon"), style: .plain, target: self, action: #selector(toggleNight))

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
            stack.topAnchor.constraint(equalTo: scroll.contentLayoutGuide.topAnchor, constant: 14),
            stack.bottomAnchor.constraint(equalTo: scroll.contentLayoutGuide.bottomAnchor, constant: -20),
            stack.widthAnchor.constraint(equalTo: scroll.frameLayoutGuide.widthAnchor, constant: -32)
        ])

        previewCard.layer.cornerRadius = 22
        previewCard.layer.cornerCurve = .continuous
        previewCard.clipsToBounds = true
        previewGradient.startPoint = CGPoint(x: 0, y: 0)
        previewGradient.endPoint = CGPoint(x: 1, y: 1)
        previewCard.layer.insertSublayer(previewGradient, at: 0)

        bubbleView.layer.cornerRadius = 18
        bubbleView.layer.cornerCurve = .continuous
        bubbleView.translatesAutoresizingMaskIntoConstraints = false
        previewCard.addSubview(bubbleView)

        authorLabel.font = .systemFont(ofSize: 14, weight: .semibold)
        authorLabel.numberOfLines = 1
        authorLabel.text = authorName
        authorLabel.isHidden = authorName.isEmpty

        bodyLabel.font = .systemFont(ofSize: 16, weight: .regular)
        bodyLabel.numberOfLines = 12
        bodyLabel.text = messageText.isEmpty ? text("Пустое сообщение", "Empty message") : messageText

        spoilerOverlay.layer.cornerRadius = 10
        spoilerOverlay.clipsToBounds = true
        spoilerOverlay.translatesAutoresizingMaskIntoConstraints = false

        let bodyContainer = UIView()
        bodyLabel.translatesAutoresizingMaskIntoConstraints = false
        bodyContainer.addSubview(bodyLabel)
        bodyContainer.addSubview(spoilerOverlay)
        NSLayoutConstraint.activate([
            bodyLabel.leadingAnchor.constraint(equalTo: bodyContainer.leadingAnchor),
            bodyLabel.trailingAnchor.constraint(equalTo: bodyContainer.trailingAnchor),
            bodyLabel.topAnchor.constraint(equalTo: bodyContainer.topAnchor),
            bodyLabel.bottomAnchor.constraint(equalTo: bodyContainer.bottomAnchor),
            spoilerOverlay.leadingAnchor.constraint(equalTo: bodyContainer.leadingAnchor, constant: -4),
            spoilerOverlay.trailingAnchor.constraint(equalTo: bodyContainer.trailingAnchor, constant: 4),
            spoilerOverlay.topAnchor.constraint(equalTo: bodyContainer.topAnchor, constant: -2),
            spoilerOverlay.bottomAnchor.constraint(equalTo: bodyContainer.bottomAnchor, constant: 2)
        ])

        timeLabel.font = .systemFont(ofSize: 11.5, weight: .medium)
        timeLabel.textAlignment = .right
        timeLabel.text = timeText

        let bubbleStack = UIStackView(arrangedSubviews: [authorLabel, bodyContainer, timeLabel])
        bubbleStack.axis = .vertical
        bubbleStack.spacing = 6
        bubbleStack.translatesAutoresizingMaskIntoConstraints = false
        bubbleView.addSubview(bubbleStack)

        watermarkLabel.text = "NebulaGram"
        watermarkLabel.font = .systemFont(ofSize: 12, weight: .semibold)
        watermarkLabel.textColor = UIColor.white.withAlphaComponent(0.9)
        watermarkLabel.textAlignment = .center
        watermarkLabel.backgroundColor = UIColor.black.withAlphaComponent(0.22)
        watermarkLabel.layer.cornerRadius = 11
        watermarkLabel.clipsToBounds = true
        watermarkLabel.translatesAutoresizingMaskIntoConstraints = false
        previewCard.addSubview(watermarkLabel)

        NSLayoutConstraint.activate([
            bubbleView.leadingAnchor.constraint(equalTo: previewCard.leadingAnchor, constant: 18),
            bubbleView.trailingAnchor.constraint(lessThanOrEqualTo: previewCard.trailingAnchor, constant: -18),
            bubbleView.topAnchor.constraint(equalTo: previewCard.topAnchor, constant: 22),
            bubbleStack.leadingAnchor.constraint(equalTo: bubbleView.leadingAnchor, constant: 14),
            bubbleStack.trailingAnchor.constraint(equalTo: bubbleView.trailingAnchor, constant: -14),
            bubbleStack.topAnchor.constraint(equalTo: bubbleView.topAnchor, constant: 12),
            bubbleStack.bottomAnchor.constraint(equalTo: bubbleView.bottomAnchor, constant: -10),
            watermarkLabel.topAnchor.constraint(equalTo: bubbleView.bottomAnchor, constant: 14),
            watermarkLabel.centerXAnchor.constraint(equalTo: previewCard.centerXAnchor),
            watermarkLabel.bottomAnchor.constraint(equalTo: previewCard.bottomAnchor, constant: -16),
            watermarkLabel.widthAnchor.constraint(equalToConstant: 102),
            watermarkLabel.heightAnchor.constraint(equalToConstant: 22)
        ])
        stack.addArrangedSubview(previewCard)

        let swatchScroll = UIScrollView()
        swatchScroll.showsHorizontalScrollIndicator = false
        let swatchRow = UIStackView()
        swatchRow.axis = .horizontal
        swatchRow.spacing = 10
        swatchRow.translatesAutoresizingMaskIntoConstraints = false
        swatchScroll.addSubview(swatchRow)
        for index in 0..<Self.dayPairs.count {
            let swatch = UIButton(type: .custom)
            swatch.tag = index
            swatch.layer.cornerRadius = 21
            swatch.clipsToBounds = true
            swatch.accessibilityLabel = text("Фон ", "Background ") + "\(index + 1)"
            swatch.addTarget(self, action: #selector(pickSwatch(_:)), for: .touchUpInside)
            swatch.translatesAutoresizingMaskIntoConstraints = false
            NSLayoutConstraint.activate([
                swatch.widthAnchor.constraint(equalToConstant: 42),
                swatch.heightAnchor.constraint(equalToConstant: 42)
            ])
            swatchRow.addArrangedSubview(swatch)
            swatchButtons.append(swatch)
        }
        NSLayoutConstraint.activate([
            swatchRow.leadingAnchor.constraint(equalTo: swatchScroll.contentLayoutGuide.leadingAnchor),
            swatchRow.trailingAnchor.constraint(equalTo: swatchScroll.contentLayoutGuide.trailingAnchor),
            swatchRow.topAnchor.constraint(equalTo: swatchScroll.contentLayoutGuide.topAnchor, constant: 2),
            swatchRow.bottomAnchor.constraint(equalTo: swatchScroll.contentLayoutGuide.bottomAnchor, constant: -2),
            swatchRow.heightAnchor.constraint(equalToConstant: 42),
            swatchScroll.heightAnchor.constraint(equalToConstant: 46)
        ])
        stack.addArrangedSubview(swatchScroll)

        hideTextButton.addTarget(self, action: #selector(toggleHideText), for: .touchUpInside)
        hideTimeButton.addTarget(self, action: #selector(toggleHideTime), for: .touchUpInside)
        hideTextButton.heightAnchor.constraint(greaterThanOrEqualToConstant: 40).isActive = true
        hideTimeButton.heightAnchor.constraint(greaterThanOrEqualToConstant: 40).isActive = true
        let chips = UIStackView(arrangedSubviews: [hideTextButton, hideTimeButton])
        chips.axis = .horizontal
        chips.spacing = 8
        chips.distribution = .fillEqually
        stack.addArrangedSubview(chips)

        let copyButton = UIButton(type: .system)
        copyButton.setTitle(text("Скопировать", "Copy"), for: .normal)
        NebulaAiPanelUi.button(copyButton, theme: theme, primary: false)
        copyButton.addTarget(self, action: #selector(copyImage), for: .touchUpInside)

        let saveButton = UIButton(type: .system)
        saveButton.setTitle(text("Сохранить", "Save"), for: .normal)
        NebulaAiPanelUi.button(saveButton, theme: theme, primary: false)
        saveButton.addTarget(self, action: #selector(saveImage), for: .touchUpInside)

        let secondaryRow = UIStackView(arrangedSubviews: [copyButton, saveButton])
        secondaryRow.axis = .horizontal
        secondaryRow.spacing = 8
        secondaryRow.distribution = .fillEqually
        stack.addArrangedSubview(secondaryRow)

        let shareButton = UIButton(type: .system)
        shareButton.setTitle(text("Поделиться картинкой", "Share image"), for: .normal)
        NebulaAiPanelUi.button(shareButton, theme: theme, primary: true)
        shareButton.addTarget(self, action: #selector(shareImage), for: .touchUpInside)
        stack.addArrangedSubview(shareButton)

        statusLabel.font = .preferredFont(forTextStyle: .footnote)
        statusLabel.textColor = theme.list.itemSecondaryTextColor
        statusLabel.textAlignment = .center
        statusLabel.numberOfLines = 0
        statusLabel.isHidden = true
        stack.addArrangedSubview(statusLabel)

        rebuild()
    }

    public override func viewDidLayoutSubviews() {
        super.viewDidLayoutSubviews()
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        previewGradient.frame = previewCard.bounds
        CATransaction.commit()
    }

    private func rebuild() {
        let colors = gradientColors(at: selected)
        previewGradient.colors = colors.map(\.cgColor)
        bubbleView.backgroundColor = dark ? UIColor(rgb: 0x1E222B, alpha: 0.94) : UIColor.white.withAlphaComponent(0.95)
        authorLabel.textColor = theme.list.itemAccentColor
        bodyLabel.textColor = dark ? .white : UIColor(rgb: 0x15181E)
        timeLabel.textColor = (dark ? UIColor.white : UIColor.black).withAlphaComponent(0.5)
        spoilerOverlay.isHidden = !hideText
        timeLabel.isHidden = hideTime
        navigationItem.rightBarButtonItem?.image = UIImage(systemName: dark ? "sun.max" : "moon")

        hideTextButton.setTitle((hideText ? "✓ " : "") + text("Скрыть текст", "Hide text"), for: .normal)
        hideTimeButton.setTitle((hideTime ? "✓ " : "") + text("Скрыть время", "Hide time"), for: .normal)
        NebulaAiPanelUi.button(hideTextButton, theme: theme, primary: hideText, constrainHeight: false)
        NebulaAiPanelUi.button(hideTimeButton, theme: theme, primary: hideTime, constrainHeight: false)

        for (index, swatch) in swatchButtons.enumerated() {
            let pair = gradientColors(at: index)
            swatch.backgroundColor = pair[0]
            swatch.layer.borderWidth = index == selected ? 3 : 1
            swatch.layer.borderColor = (index == selected ? theme.list.itemAccentColor : NebulaAiPanelUi.hairline(theme: theme)).cgColor
        }
        view.setNeedsLayout()
    }

    private func renderImage() -> UIImage {
        previewCard.layoutIfNeeded()
        let renderer = UIGraphicsImageRenderer(bounds: previewCard.bounds)
        return renderer.image { context in
            previewCard.layer.render(in: context.cgContext)
        }
    }

    @objc private func pickSwatch(_ sender: UIButton) { selected = sender.tag; rebuild() }
    @objc private func toggleNight() { dark.toggle(); rebuild() }
    @objc private func toggleHideText() { hideText.toggle(); rebuild() }
    @objc private func toggleHideTime() { hideTime.toggle(); rebuild() }

    @objc private func copyImage() {
        UIPasteboard.general.image = renderImage()
        showStatus(text("Картинка скопирована в буфер", "Image copied to clipboard"))
    }

    @objc private func saveImage() {
        UIImageWriteToSavedPhotosAlbum(renderImage(), nil, nil, nil)
        showStatus(text("Сохранено в Фото", "Saved to Photos"))
    }

    @objc private func shareImage() {
        let activity = UIActivityViewController(activityItems: [renderImage()], applicationActivities: nil)
        if let popover = activity.popoverPresentationController {
            popover.sourceView = view
            popover.sourceRect = CGRect(x: view.bounds.midX, y: view.bounds.midY, width: 1, height: 1)
        }
        present(activity, animated: true)
    }

    private func showStatus(_ message: String) {
        statusLabel.text = message
        statusLabel.isHidden = false
    }
}
