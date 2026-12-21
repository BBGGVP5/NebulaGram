import UIKit
import TelegramPresentationData

/// Recording choice only. The input-frame provider follows the native composer.
@MainActor
public func nebulaPresentRecordingCamera(from host: UIViewController, russian: Bool,
                                        theme: PresentationTheme, inputFrame: @escaping () -> CGRect?,
                                        choose: @escaping (Int) -> Void) {
    guard host.presentedViewController == nil, host.viewIfLoaded?.window != nil else { return }
    let controller = NebulaRoundCameraController(host: host, russian: russian, theme: theme,
        inputFrame: inputFrame) { [weak host] index in
        guard let host, host.viewIfLoaded?.window != nil else { return }
        choose(index)
    }
    controller.modalPresentationStyle = .overFullScreen
    host.present(controller, animated: false)
}

private final class NebulaRoundCameraController: UIViewController {
    private weak var host: UIViewController?
    private let ru: Bool
    private let theme: PresentationTheme
    private let inputFrame: () -> CGRect?
    private let choose: (Int) -> Void
    private let backdrop = UIButton(type: .custom)
    private let card = UIScrollView()
    private let stack = UIStackView()
    private let choices = UIStackView()
    private var didChoose = false
    private var closing = false
    private var displayLink: CADisplayLink?
    private static let lastFrontKey = "nebula.round.last_front"

    init(host: UIViewController, russian: Bool, theme: PresentationTheme,
         inputFrame: @escaping () -> CGRect?, choose: @escaping (Int) -> Void) {
        self.host = host; ru = russian; self.theme = theme; self.inputFrame = inputFrame; self.choose = choose
        super.init(nibName: nil, bundle: nil)
    }
    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }
    override func viewDidLoad() {
        super.viewDidLoad()
        overrideUserInterfaceStyle = theme.overallDarkAppearance ? .dark : .light
        view.backgroundColor = .clear; view.accessibilityViewIsModal = true
        backdrop.backgroundColor = UIColor.black.withAlphaComponent(0.10)
        backdrop.accessibilityLabel = ru ? "Закрыть выбор камеры" : "Close camera choice"
        backdrop.accessibilityIdentifier = "nebula.camera.backdrop"
        backdrop.addTarget(self, action: #selector(dismissChoice), for: .touchUpInside)
        view.addSubview(backdrop)
        card.backgroundColor = theme.list.blocksBackgroundColor.withAlphaComponent(1)
        card.layer.cornerRadius = 16; card.layer.cornerCurve = .continuous; card.clipsToBounds = true; card.showsVerticalScrollIndicator = false
        card.accessibilityIdentifier = "nebula.camera.card"; view.addSubview(card)
        stack.axis = .vertical; stack.spacing = 0; stack.translatesAutoresizingMaskIntoConstraints = false; card.addSubview(stack)
        NSLayoutConstraint.activate([
            stack.leadingAnchor.constraint(equalTo: card.contentLayoutGuide.leadingAnchor),
            stack.trailingAnchor.constraint(equalTo: card.contentLayoutGuide.trailingAnchor),
            stack.topAnchor.constraint(equalTo: card.contentLayoutGuide.topAnchor, constant: 4),
            stack.bottomAnchor.constraint(equalTo: card.contentLayoutGuide.bottomAnchor, constant: -4),
            stack.widthAnchor.constraint(equalTo: card.frameLayoutGuide.widthAnchor)
        ])
        choices.axis = .vertical
        choices.spacing = 0
        choices.distribution = .fillEqually
        let front = UserDefaults.standard.object(forKey: Self.lastFrontKey) as? Bool ?? true
        for index in 0..<2 {
            let name = ru ? (index == 0 ? "Фронтальная" : "Основная") : (index == 0 ? "Front camera" : "Rear camera")
            let checked = front == (index == 0)
            let button = UIButton(type: .system)
            var style = UIButton.Configuration.plain()
            style.title = name
            style.image = UIImage(systemName: index == 0 ? "person.crop.circle" : "photo.circle")
            style.imagePadding = 12
            style.titleLineBreakMode = .byWordWrapping
            style.baseForegroundColor = theme.list.itemPrimaryTextColor
            style.contentInsets = NSDirectionalEdgeInsets(top: 10, leading: 16, bottom: 10, trailing: 12)
            style.titleTextAttributesTransformer = UIConfigurationTextAttributesTransformer { incoming in
                var result = incoming
                result.font = UIFontMetrics(forTextStyle: .body).scaledFont(for: .systemFont(ofSize: 15))
                return result
            }
            button.configuration = style
            button.contentHorizontalAlignment = .leading
            button.titleLabel?.numberOfLines = 0
            button.titleLabel?.adjustsFontForContentSizeCategory = true
            button.isSelected = checked; button.accessibilityTraits = checked ? [.button, .selected] : [.button]
            button.tag = index; button.accessibilityIdentifier = index == 0 ? "nebula.camera.front" : "nebula.camera.rear"
            button.heightAnchor.constraint(greaterThanOrEqualToConstant: 48).isActive = true
            button.addTarget(self, action: #selector(pick(_:)), for: .touchUpInside); choices.addArrangedSubview(button)
        }
        stack.addArrangedSubview(choices)
    }
    override func viewDidAppear(_ animated: Bool) {
        super.viewDidAppear(animated)
        let observer = FrameObserver(); observer.controller = self
        let link = CADisplayLink(target: observer, selector: #selector(FrameObserver.update))
        link.add(to: .main, forMode: .common); displayLink = link
        positionCard()
        if !UIAccessibility.isReduceMotionEnabled {
            card.alpha = 0; backdrop.alpha = 0
            UIView.animate(withDuration: 0.18) { self.card.alpha = 1; self.backdrop.alpha = 1 }
        }
        UIAccessibility.post(notification: .screenChanged, argument: stack)
    }
    override func viewDidDisappear(_ animated: Bool) { displayLink?.invalidate(); displayLink = nil; super.viewDidDisappear(animated) }
    override func viewDidLayoutSubviews() { super.viewDidLayoutSubviews(); positionCard() }
    private func positionCard() {
        backdrop.frame = view.bounds
        guard !closing, let host, host.viewIfLoaded?.window != nil, let input = inputFrame() else {
            if isViewLoaded && view.window != nil && !closing { dismissChoice() }; return
        }
        let anchor = host.view.convert(input, to: view)
        let top = anchor.minY - 8
        let minX = view.safeAreaInsets.left + 10
        let maxX = view.bounds.width - view.safeAreaInsets.right - 10
        let preferred = UIFontMetrics(forTextStyle: .body).scaledValue(for: 188)
        let width = max(0, min(maxX - minX, max(188, preferred)))
        let left = max(minX, min(maxX, anchor.maxX) - width)
        let height = ceil(stack.systemLayoutSizeFitting(CGSize(width: width, height: 0),
            withHorizontalFittingPriority: .required, verticalFittingPriority: .fittingSizeLevel).height) + 8
        let available = max(0, top - view.safeAreaInsets.top - 8)
        card.frame = CGRect(x: left, y: top - min(height, available), width: width, height: min(height, available))
    }
    @objc private func dismissChoice() { finish(nil) }
    override func accessibilityPerformEscape() -> Bool { dismissChoice(); return true }
    @objc private func pick(_ sender: UIControl) {
        guard !didChoose, !closing, view.window != nil, (0..<2).contains(sender.tag) else { return }
        didChoose = true; UserDefaults.standard.set(sender.tag == 0, forKey: Self.lastFrontKey); finish(sender.tag)
    }
    private func finish(_ index: Int?) {
        guard !closing else { return }; closing = true
        displayLink?.invalidate(); displayLink = nil
        let completion = { [weak self] in
            guard let self else { return }; let action = self.choose
            self.dismiss(animated: false) { if let index { action(index) } }
        }
        if UIAccessibility.isReduceMotionEnabled { completion() }
        else { UIView.animate(withDuration: 0.16, animations: { self.card.alpha = 0; self.backdrop.alpha = 0 }, completion: { _ in completion() }) }
    }
    @MainActor private final class FrameObserver: NSObject {
        weak var controller: NebulaRoundCameraController?
        @objc func update() { controller?.positionCard() }
    }
}
