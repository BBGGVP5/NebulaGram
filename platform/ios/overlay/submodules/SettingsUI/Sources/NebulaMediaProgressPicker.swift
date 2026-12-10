import UIKit
import RadialStatusNode
import TelegramPresentationData

final class NebulaMediaProgressPicker: UITableViewController {
    private let russian: Bool
    private let theme: PresentationTheme
    private let apply: (NebulaMediaProgressStyle) -> Void
    private let styles = NebulaMediaProgressStyle.allCases
    private var selected = NebulaMediaProgressStyle.current
    private let preview = MediaProgressPreview(frame: .zero)

    init(russian: Bool, theme: PresentationTheme, apply: @escaping (NebulaMediaProgressStyle) -> Void) {
        self.russian = russian
        self.theme = theme
        self.apply = apply
        super.init(style: .insetGrouped)
    }

    required init?(coder: NSCoder) {
        fatalError("init(coder:) has not been implemented")
    }

    override func viewDidLoad() {
        super.viewDidLoad()
        title = russian ? "Анимация загрузки" : "Loading animation"
        NebulaSettingsStyle.apply(theme: theme, to: self)
        tableView.backgroundColor = theme.list.blocksBackgroundColor
        tableView.rowHeight = UITableView.automaticDimension
        tableView.estimatedRowHeight = 48.0
        navigationItem.leftBarButtonItem = UIBarButtonItem(
            title: russian ? "Отмена" : "Cancel", style: .plain, target: self, action: #selector(close))
        navigationItem.rightBarButtonItem = UIBarButtonItem(
            title: russian ? "Применить" : "Apply", style: .done, target: self, action: #selector(commit))

        let header = UIView(frame: CGRect(x: 0.0, y: 0.0, width: tableView.bounds.width, height: 100.0))
        let surface = UIView()
        surface.backgroundColor = theme.list.itemBlocksBackgroundColor
        surface.layer.cornerRadius = 18.0
        surface.translatesAutoresizingMaskIntoConstraints = false
        header.addSubview(surface)

        let caption = UILabel()
        caption.text = russian ? "Предпросмотр" : "Preview"
        caption.font = .preferredFont(forTextStyle: .footnote)
        caption.adjustsFontForContentSizeCategory = true
        caption.textColor = theme.list.itemSecondaryTextColor
        caption.numberOfLines = 0
        let media = UILabel()
        media.text = russian ? "Загрузка медиа" : "Media download"
        media.font = .preferredFont(forTextStyle: .body)
        media.adjustsFontForContentSizeCategory = true
        media.textColor = theme.list.itemPrimaryTextColor
        media.numberOfLines = 0
        let labels = UIStackView(arrangedSubviews: [caption, media])
        labels.axis = .vertical
        labels.spacing = 3.0
        labels.translatesAutoresizingMaskIntoConstraints = false
        surface.addSubview(labels)

        preview.translatesAutoresizingMaskIntoConstraints = false
        preview.isUserInteractionEnabled = false
        preview.tintColor = theme.list.itemAccentColor
        preview.select(selected)
        surface.addSubview(preview)
        NSLayoutConstraint.activate([
            surface.leadingAnchor.constraint(equalTo: header.layoutMarginsGuide.leadingAnchor),
            surface.trailingAnchor.constraint(equalTo: header.layoutMarginsGuide.trailingAnchor),
            surface.topAnchor.constraint(equalTo: header.topAnchor, constant: 12.0),
            surface.bottomAnchor.constraint(equalTo: header.bottomAnchor, constant: -4.0),
            preview.leadingAnchor.constraint(equalTo: surface.leadingAnchor, constant: 10.0),
            preview.centerYAnchor.constraint(equalTo: surface.centerYAnchor),
            preview.topAnchor.constraint(greaterThanOrEqualTo: surface.topAnchor, constant: 8.0),
            preview.widthAnchor.constraint(equalToConstant: 60.0),
            preview.heightAnchor.constraint(equalTo: preview.widthAnchor),
            labels.leadingAnchor.constraint(equalTo: preview.trailingAnchor, constant: 4.0),
            labels.trailingAnchor.constraint(equalTo: surface.trailingAnchor, constant: -16.0),
            labels.centerYAnchor.constraint(equalTo: surface.centerYAnchor),
            labels.topAnchor.constraint(greaterThanOrEqualTo: surface.topAnchor, constant: 12.0)
        ])
        tableView.tableHeaderView = header
    }

    override func viewDidLayoutSubviews() {
        super.viewDidLayoutSubviews()
        guard let header = tableView.tableHeaderView else { return }
        let target = CGSize(width: tableView.bounds.width, height: UIView.layoutFittingCompressedSize.height)
        let height = ceil(header.systemLayoutSizeFitting(target, withHorizontalFittingPriority: .required,
            verticalFittingPriority: .fittingSizeLevel).height)
        if abs(header.frame.height - height) > 0.5 {
            header.frame.size.height = height
            tableView.tableHeaderView = header
        }
    }

    override func tableView(_ tableView: UITableView, numberOfRowsInSection section: Int) -> Int {
        styles.count
    }

    override func tableView(_ tableView: UITableView, cellForRowAt indexPath: IndexPath) -> UITableViewCell {
        let style = styles[indexPath.row]
        let cell = UITableViewCell(style: .default, reuseIdentifier: nil)
        cell.textLabel?.text = style.title(russian: russian)
        NebulaSettingsStyle.finish(cell, theme: theme)
        cell.accessoryType = style == selected ? .checkmark : .none
        if style == selected {
            cell.accessibilityTraits.insert(.selected)
        }
        return cell
    }

    override func tableView(_ tableView: UITableView, didSelectRowAt indexPath: IndexPath) {
        selected = styles[indexPath.row]
        preview.select(selected)
        tableView.reloadData()
    }

    @objc private func close() {
        dismiss(animated: true)
    }

    @objc private func commit() {
        NebulaMediaProgressStyle.current = selected
        apply(selected)
        close()
    }
}

private final class MediaProgressPreview: UIView {
    private final class DisplayTarget: NSObject {
        weak var preview: MediaProgressPreview?

        @MainActor @objc func tick() {
            preview?.setNeedsDisplay()
        }
    }

    private let displayTarget = DisplayTarget()
    private var displayLink: CADisplayLink?
    private var started = CACurrentMediaTime()
    private var style = NebulaMediaProgressStyle.telegram

    func select(_ style: NebulaMediaProgressStyle) {
        self.style = style
        started = CACurrentMediaTime()
        setNeedsDisplay()
    }

    override func didMoveToWindow() {
        super.didMoveToWindow()
        displayLink?.invalidate()
        displayLink = nil
        isOpaque = false
        guard window != nil, !UIAccessibility.isReduceMotionEnabled else { return }
        displayTarget.preview = self
        let link = CADisplayLink(target: displayTarget, selector: #selector(DisplayTarget.tick))
        link.preferredFramesPerSecond = 30
        link.add(to: .main, forMode: .common)
        displayLink = link
    }

    deinit {
        displayLink?.invalidate()
    }

    override func draw(_ rect: CGRect) {
        guard let context = UIGraphicsGetCurrentContext() else { return }
        let reduced = UIAccessibility.isReduceMotionEnabled
        let elapsed = reduced ? 0.0 : CACurrentMediaTime() - started
        let progress = reduced ? 0.66 : min(1.0, elapsed.truncatingRemainder(dividingBy: 3.2) / 2.8)
        let rotation = CGFloat(elapsed.truncatingRemainder(dividingBy: 2.5) / 2.5) * 2.0 * .pi
        context.setStrokeColor(tintColor.cgColor)
        style.draw(in: context, center: CGPoint(x: bounds.midX, y: bounds.midY),
                   radius: 19.0, lineWidth: 3.0, progress: CGFloat(progress),
                   startAngle: rotation - .pi / 2.0, motion: CGFloat(elapsed))
    }
}
