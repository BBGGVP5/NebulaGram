import Display
import ComponentFlow
import GlassBackgroundComponent
import UIKit
import NebulaSettingsContract
import TelegramPresentationData

/// Presentation only. Native controls, previews and their state remain owned by callers.
public enum NebulaSettingsStyle {
    private static var usesGlass: Bool {
        !NebulaExpressive.enabled && NebulaSettingsStore.shared.liquidAnimations && NebulaSettingsStore.shared.glassQuality != 2 &&
            !UIAccessibility.isReduceTransparencyEnabled
    }

    static func applySectionInsets(to table: UITableView) {
        guard table.style == .insetGrouped else { return }
        let margin: CGFloat = NebulaExpressive.iosSections ? 23 : 20
        table.directionalLayoutMargins = NSDirectionalEdgeInsets(top: 0, leading: margin, bottom: 0, trailing: margin)
    }

    static func apply(theme: PresentationTheme?, to controller: UIViewController) {
        guard let theme else { return }
        if let list = controller as? UITableViewController {
            applySectionInsets(to: list.tableView)
        }
        controller.overrideUserInterfaceStyle = theme.overallDarkAppearance ? .dark : .light
        controller.view.backgroundColor = theme.list.blocksBackgroundColor.withAlphaComponent(1)
        controller.view.tintColor = theme.list.itemAccentColor
        let appearance = UINavigationBarAppearance()
        if usesGlass {
            appearance.configureWithTransparentBackground()
            appearance.backgroundEffect = UIBlurEffect(style: theme.overallDarkAppearance ? .systemThinMaterialDark : .systemThinMaterialLight)
            appearance.backgroundColor = theme.list.blocksBackgroundColor.withAlphaComponent(theme.overallDarkAppearance ? 0.53 : 0.67)
            appearance.shadowColor = theme.list.itemAccentColor.withAlphaComponent(0.10)
        } else {
            appearance.configureWithOpaqueBackground()
            appearance.backgroundColor = theme.list.blocksBackgroundColor.withAlphaComponent(1)
        }
        appearance.titleTextAttributes = [.foregroundColor: theme.list.itemPrimaryTextColor]
        // At the scroll edge match the actual list pixel-for-pixel. A second blur
        // over empty inset space was tinting the title strip even before scrolling.
        let edge = UINavigationBarAppearance()
        edge.configureWithOpaqueBackground()
        edge.backgroundColor = theme.list.blocksBackgroundColor.withAlphaComponent(1)
        edge.shadowColor = .clear
        edge.titleTextAttributes = appearance.titleTextAttributes
        controller.navigationItem.standardAppearance = appearance
        controller.navigationItem.scrollEdgeAppearance = edge
        controller.navigationItem.compactAppearance = appearance
        if #available(iOS 15.0, *) { controller.navigationItem.compactScrollEdgeAppearance = edge }
        controller.navigationController?.navigationBar.tintColor = theme.list.itemAccentColor
        if let search = controller.navigationItem.searchController?.searchBar {
            search.overrideUserInterfaceStyle = theme.overallDarkAppearance ? .dark : .light
            search.tintColor = theme.list.itemAccentColor
            search.searchTextField.textColor = theme.list.itemPrimaryTextColor
            glassControl(search.searchTextField, theme: theme, radius: 16)
        }
    }

    static func accent(for symbol: String) -> UIColor {
        switch symbol {
        case "shield": return UIColor(red: 0.20, green: 0.56, blue: 0.98, alpha: 1)
        case "hand.raised": return UIColor(red: 0.16, green: 0.68, blue: 0.88, alpha: 1)
        case "lock.shield", "lock": return UIColor(red: 0.18, green: 0.78, blue: 0.48, alpha: 1)
        case "paintpalette": return UIColor(red: 0.96, green: 0.56, blue: 0.14, alpha: 1)
        case "slider.horizontal.3": return UIColor(red: 0.18, green: 0.76, blue: 0.52, alpha: 1)
        case "square.on.square": return UIColor(red: 0.16, green: 0.72, blue: 0.92, alpha: 1)
        case "rectangle.on.rectangle.angled": return UIColor(red: 0.96, green: 0.64, blue: 0.14, alpha: 1)
        case "photo": return UIColor(red: 0.94, green: 0.36, blue: 0.30, alpha: 1)
        case "textformat": return UIColor(red: 0.42, green: 0.44, blue: 0.96, alpha: 1)
        case "bubble.left": return UIColor(red: 0.18, green: 0.76, blue: 0.46, alpha: 1)
        case "bubble.left.and.bubble.right": return UIColor(red: 0.22, green: 0.56, blue: 0.98, alpha: 1)
        case "sparkles", "text.alignleft": return UIColor(red: 0.62, green: 0.36, blue: 0.96, alpha: 1)
        case "character.bubble": return UIColor(red: 0.20, green: 0.58, blue: 0.98, alpha: 1)
        case "folder": return UIColor(red: 0.98, green: 0.56, blue: 0.12, alpha: 1)
        case "rectangle.bottomthird.inset.filled": return UIColor(red: 0.20, green: 0.66, blue: 0.96, alpha: 1)
        case "arrow.up.arrow.down": return UIColor(red: 0.44, green: 0.48, blue: 0.96, alpha: 1)
        case "person.crop.circle", "person.2": return UIColor(red: 0.95, green: 0.34, blue: 0.54, alpha: 1)
        case "person.crop.rectangle": return UIColor(red: 0.58, green: 0.38, blue: 0.96, alpha: 1)
        case "waveform": return UIColor(red: 0.16, green: 0.72, blue: 0.78, alpha: 1)
        case "heart": return UIColor(red: 0.96, green: 0.26, blue: 0.42, alpha: 1)
        case "gearshape", "memorychip": return UIColor(red: 0.92, green: 0.34, blue: 0.28, alpha: 1)
        case "number": return UIColor(red: 0.44, green: 0.42, blue: 0.96, alpha: 1)
        case "info.circle": return UIColor(red: 0.32, green: 0.52, blue: 0.96, alpha: 1)
        case "app": return UIColor(red: 0.24, green: 0.54, blue: 0.98, alpha: 1)
        case "square.grid.2x2": return UIColor(red: 0.66, green: 0.38, blue: 0.96, alpha: 1)
        case "switch.2": return UIColor(red: 0.94, green: 0.34, blue: 0.54, alpha: 1)
        case "globe": return UIColor(red: 0.16, green: 0.62, blue: 0.96, alpha: 1)
        case "arrow.triangle.2.circlepath": return UIColor(red: 0.16, green: 0.74, blue: 0.56, alpha: 1)
        case "square.and.arrow.up": return UIColor(red: 0.96, green: 0.56, blue: 0.16, alpha: 1)
        case "bell.badge": return UIColor(red: 0.98, green: 0.33, blue: 0.30, alpha: 1)
        case "checkmark.circle": return UIColor(red: 0.18, green: 0.76, blue: 0.46, alpha: 1)
        case "bolt.circle": return UIColor(red: 0.96, green: 0.54, blue: 0.14, alpha: 1)
        case "hand.tap": return UIColor(red: 0.14, green: 0.72, blue: 0.74, alpha: 1)
        case "circle.dotted.circle": return UIColor(red: 0.76, green: 0.34, blue: 0.88, alpha: 1)
        case "line.3.horizontal.decrease.circle": return UIColor(red: 0.94, green: 0.66, blue: 0.12, alpha: 1)
        case "rectangle.stack": return UIColor(red: 0.42, green: 0.46, blue: 0.96, alpha: 1)
        case "tag": return UIColor(red: 0.16, green: 0.68, blue: 0.92, alpha: 1)
        case "pin": return UIColor(red: 0.84, green: 0.34, blue: 0.72, alpha: 1)
        case "eye.slash": return UIColor(red: 0.38, green: 0.49, blue: 0.95, alpha: 1)
        case "clock.arrow.circlepath": return UIColor(red: 0.94, green: 0.58, blue: 0.14, alpha: 1)
        default: return UIColor(red: 0.22, green: 0.55, blue: 0.96, alpha: 1)
        }
    }

    public static func icon(symbol: String, color: UIColor? = nil) -> UIImage? {
        return icon(symbol: symbol, color: color, prominent: false)
    }

    static func icon(symbol: String, color: UIColor? = nil, prominent: Bool) -> UIImage? {
        let pack = NebulaSettingsStore.shared.iconPack
        let side: CGFloat = prominent ? 32 : 30
        let size = CGSize(width: side, height: side)
        let material = NebulaExpressive.enabled
        if !material, pack == 0, let native = nativeSettingsIcon(symbol: symbol) {
            guard prominent && native.size.width < side else { return native }
            return UIGraphicsImageRenderer(size: size).image { _ in
                native.draw(in: CGRect(origin: .zero, size: size))
            }.withRenderingMode(.alwaysOriginal)
        }
        let packed = material ? nil : NebulaIconPackArtwork.image(symbol: symbol, pack: pack)
        let glyph = packed == nil && (material || pack == 1) ? NebulaSettingsSymbols.path(for: symbol) : nil
        let fallback = packed ?? UIImage(systemName: symbol,
            withConfiguration: UIImage.SymbolConfiguration(pointSize: 17, weight: .semibold))
        guard glyph != nil || fallback != nil else { return nil }
        let base = color ?? self.accent(for: symbol)
        let dark = UITraitCollection.current.userInterfaceStyle == .dark
        let accent = material ? NebulaExpressive.badgeColor(base, dark: dark) : base
        let ink = material ? NebulaExpressive.ink(accent) : UIColor.white
        var hue: CGFloat = 0, sat: CGFloat = 0, bri: CGFloat = 0, alpha: CGFloat = 1
        accent.getHue(&hue, saturation: &sat, brightness: &bri, alpha: &alpha)
        let top = UIColor(hue: hue, saturation: max(0, sat * 0.92), brightness: min(1, bri * 1.08), alpha: alpha)
        let bottom = UIColor(hue: hue, saturation: min(1, sat * 1.06), brightness: max(0, bri * 0.84), alpha: alpha)
        return UIGraphicsImageRenderer(size: size).image { context in
            // Draw the artwork directly at the target screen scale, not a scaled 30 pt bitmap.
            context.cgContext.scaleBy(x: side / 30.0, y: side / 30.0)
            let rect = CGRect(x: 0, y: 0, width: 30, height: 30)
            let path = material ? NebulaExpressive.badgePath(rect) : UIBezierPath(roundedRect: rect, cornerRadius: 9)
            path.addClip()
            if material {
                accent.setFill()
                path.fill()
            } else if let gradient = CGGradient(colorsSpace: CGColorSpaceCreateDeviceRGB(),
                                                colors: [top.cgColor, bottom.cgColor] as CFArray,
                                                locations: [0, 1]) {
                context.cgContext.drawLinearGradient(gradient, start: CGPoint(x: 0, y: 0), end: CGPoint(x: 30, y: 30), options: [])
            } else {
                accent.setFill()
                UIBezierPath(roundedRect: rect, cornerRadius: 9).fill()
            }
            if let glyph = glyph {
                context.cgContext.translateBy(x: 5, y: 5)
                context.cgContext.scaleBy(x: 20.0 / 24.0, y: 20.0 / 24.0)
                ink.setStroke()
                glyph.stroke()
            } else if let image = fallback {
                let scale = min(19 / image.size.width, 19 / image.size.height)
                let size = CGSize(width: image.size.width * scale, height: image.size.height * scale)
                image.withTintColor(ink, renderingMode: .alwaysOriginal).draw(in:
                    CGRect(x: (30 - size.width) / 2, y: (30 - size.height) / 2, width: size.width, height: size.height))
            }
        }.withRenderingMode(.alwaysOriginal)
    }

    private static func nativeSettingsIcon(symbol: String) -> UIImage? {
        switch symbol {
        case "person.crop.circle": return PresentationResourcesSettings.myProfile
        case "bookmark": return PresentationResourcesSettings.savedMessages
        case "phone": return PresentationResourcesSettings.recentCalls
        case "desktopcomputer": return PresentationResourcesSettings.devices
        case "folder": return PresentationResourcesSettings.chatFolders
        case "bell": return PresentationResourcesSettings.notifications
        case "lock.shield", "lock": return PresentationResourcesSettings.security
        case "globe": return PresentationResourcesSettings.language
        case "photo": return PresentationResourcesSettings.photos
        case "video": return PresentationResourcesSettings.videos
        case "briefcase": return PresentationResourcesSettings.business
        case "wallet.pass": return PresentationResourcesSettings.money
        case "person.2": return PresentationResourcesSettings.contacts
        default: return nil
        }
    }

    static func glassControl(_ view: UIView, theme: PresentationTheme?, radius: CGFloat) {
        let fill = theme?.list.itemBlocksBackgroundColor ?? .secondarySystemGroupedBackground
        view.layer.cornerRadius = radius
        view.layer.cornerCurve = .continuous
        // The same search field can survive multiple theme/appearance changes.
        let installed = view.subviews.first { $0 is NebulaSettingsGlass } as? NebulaSettingsGlass
        guard usesGlass else {
            installed?.removeFromSuperview()
            view.backgroundColor = fill
            return
        }
        let material = installed ?? NebulaSettingsGlass(frame: .zero)
        material.dark = theme?.overallDarkAppearance ?? (view.traitCollection.userInterfaceStyle == .dark)
        material.tint = fill
        material.radius = radius
        material.setNeedsLayout()
        view.backgroundColor = .clear
        guard installed == nil else { return }
        material.translatesAutoresizingMaskIntoConstraints = false
        view.insertSubview(material, at: 0)
        NSLayoutConstraint.activate([
            material.leadingAnchor.constraint(equalTo: view.leadingAnchor), material.trailingAnchor.constraint(equalTo: view.trailingAnchor),
            material.topAnchor.constraint(equalTo: view.topAnchor), material.bottomAnchor.constraint(equalTo: view.bottomAnchor)
        ])
    }

    static func finish(_ cell: UITableViewCell, theme: PresentationTheme? = nil) {
        let glass = usesGlass
        let inset = NebulaExpressive.iosSections
        let rowRadius: CGFloat = inset ? 26 : 16
        let margin: CGFloat = inset ? 19 : 16
        let fill = theme?.list.itemBlocksBackgroundColor ?? .secondarySystemGroupedBackground
        if glass {
            let surface = (cell.backgroundView as? NebulaSettingsGlass) ?? NebulaSettingsGlass(frame: .zero)
            surface.tint = fill
            surface.radius = rowRadius
            surface.dark = theme?.overallDarkAppearance ?? (cell.traitCollection.userInterfaceStyle == .dark)
            surface.setNeedsLayout()
            cell.backgroundView = surface
            cell.backgroundColor = .clear
        } else {
            if cell.backgroundView is NebulaSettingsGlass { cell.backgroundView = nil }
            cell.backgroundColor = fill
        }
        if let theme {
            cell.textLabel?.textColor = theme.list.itemPrimaryTextColor
            cell.detailTextLabel?.textColor = theme.list.itemSecondaryTextColor
            cell.tintColor = theme.list.itemAccentColor
            if let toggle = cell.accessoryView as? NebulaSwitchControl {
                toggle.onTintColor = theme.list.itemSwitchColors.contentColor
                toggle.tintColor = theme.list.itemSwitchColors.frameColor
                toggle.thumbTintColor = theme.list.itemSwitchColors.handleColor
            }
        }
        // Only mask the state layer. Never clip a title, an accessory or the 44 pt hit area.
        let selection = cell.selectedBackgroundView as? NebulaSettingsSelection ?? NebulaSettingsSelection(frame: .zero)
        selection.layer.cornerRadius = rowRadius
        selection.backgroundColor = (theme?.list.itemAccentColor ?? .systemBlue).withAlphaComponent(0.12)
        cell.selectedBackgroundView = selection
        cell.directionalLayoutMargins = NSDirectionalEdgeInsets(top: 11, leading: margin, bottom: 11, trailing: margin)
        cell.textLabel?.font = UIFontMetrics(forTextStyle: .body).scaledFont(for: .systemFont(ofSize: 16, weight: .semibold))
        cell.textLabel?.adjustsFontForContentSizeCategory = true
        cell.textLabel?.numberOfLines = 0
        cell.detailTextLabel?.font = .preferredFont(forTextStyle: .footnote)
        cell.detailTextLabel?.adjustsFontForContentSizeCategory = true
        cell.detailTextLabel?.numberOfLines = 0
        if cell.accessoryView is NebulaSwitchControl { cell.imageView?.image = nil }
        cell.separatorInset = UIEdgeInsets(top: 0, left: cell.imageView?.image == nil ? margin : margin + 48, bottom: 0, right: margin)
    }
}

private final class NebulaSettingsSelection: UIView {
    override init(frame: CGRect) {
        super.init(frame: frame)
        isUserInteractionEnabled = false
        isAccessibilityElement = false
        layer.cornerCurve = .continuous
        layer.masksToBounds = true
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }
}

private final class NebulaSettingsGlass: UIView {
    var tint: UIColor = .secondarySystemGroupedBackground
    var dark = false
    var radius: CGFloat = 0
    private let glass = GlassBackgroundView(frame: .zero)

    override init(frame: CGRect) {
        super.init(frame: frame)
        isUserInteractionEnabled = false
        addSubview(glass)
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }

    override func layoutSubviews() {
        super.layoutSubviews()
        guard !bounds.isEmpty else { return }
        glass.frame = bounds
        glass.drawsMaterialBorder = NebulaSettingsStore.shared.glassHighlights
        glass.update(size: bounds.size, cornerRadius: min(radius, bounds.height * 0.5), isDark: dark,
            tintColor: .init(kind: .custom(style: .default, color: tint.withAlphaComponent(dark ? 0.48 : 0.72))),
            isInteractive: false, isVisible: true, transition: .immediate)
    }
}
