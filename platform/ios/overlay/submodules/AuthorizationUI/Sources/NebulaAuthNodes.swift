import UIKit
import AsyncDisplayKit
import Display
import TelegramPresentationData
import NebulaLinkUI

final class NebulaAuthArtNode: ASDisplayNode {
    init(kind: NebulaAuthArtView.Kind, accent: UIColor) {
        super.init()
        setViewBlock { NebulaAuthArtView(kind: kind, accent: accent) }
        isUserInteractionEnabled = false
    }
}

final class NebulaAuthBackdropNode: ASDisplayNode {
    private let fieldTint: UIColor
    private let fieldSurface: UIColor
    private weak var phoneLens: NebulaEntryLens?
    private weak var countryLens: NebulaEntryLens?
    init(theme: PresentationTheme) {
        self.fieldTint = theme.list.itemAccentColor
        self.fieldSurface = theme.list.plainBackgroundColor
        super.init()
        setViewBlock { NebulaAuthBackdropView(accent: theme.list.itemAccentColor, surface: theme.list.plainBackgroundColor) }
        isUserInteractionEnabled = false
    }
    func setFieldFrame(_ frame: CGRect, phoneRow: ASDisplayNode? = nil, code: UITextField? = nil, number: UITextField? = nil, country: ASControlNode? = nil, glyph: ASImageNode? = nil) {
        guard let row = phoneRow, let code = code, let number = number else {
            (view as? NebulaAuthBackdropView)?.setFieldFrame(frame)
            return
        }
        guard !isHidden else {
            phoneLens?.removeFromSuperview()
            countryLens?.removeFromSuperview()
            glyph?.isHidden = false
            return
        }
        // Separate non-interactive lenses: the system picker, masks and hit areas stay native.
        (view as? NebulaAuthBackdropView)?.setFieldFrame(.zero)
        let container: UIView = row.view
        if let country, countryLens?.superview !== country.view {
            if let old = countryLens { old.removeFromSuperview() }
            if let control = country as? ASButtonNode, country.view.effectiveUserInterfaceLayoutDirection == .rightToLeft {
                control.contentHorizontalAlignment = .right
                control.contentEdgeInsets = UIEdgeInsets(top: 0, left: 44, bottom: 0, right: 28)
            }
            let plate = NebulaEntryLens(surface: fieldSurface, accent: fieldTint)
            plate.translatesAutoresizingMaskIntoConstraints = false
            country.view.insertSubview(plate, at: 0)
            NSLayoutConstraint.activate([
                plate.leadingAnchor.constraint(equalTo: country.view.leadingAnchor),
                plate.trailingAnchor.constraint(equalTo: country.view.trailingAnchor),
                plate.topAnchor.constraint(equalTo: country.view.topAnchor, constant: 2),
                plate.bottomAnchor.constraint(equalTo: country.view.bottomAnchor, constant: -2)
            ])
            glyph?.isHidden = true
            country.addTarget(plate.frost, action: #selector(NebulaWinterEdge.pulse), forControlEvents: .touchDown)
            countryLens = plate
        }
        if phoneLens?.superview === container { return }
        phoneLens?.removeFromSuperview()
        let lens = NebulaEntryLens(surface: fieldSurface, accent: fieldTint, first: code, second: number)
        container.insertSubview(lens, at: 0)
        phoneLens = lens
        NSLayoutConstraint.activate([
            lens.leadingAnchor.constraint(equalTo: container.leadingAnchor, constant: -10),
            lens.trailingAnchor.constraint(equalTo: container.trailingAnchor, constant: 10),
            lens.topAnchor.constraint(equalTo: container.topAnchor, constant: 1),
            lens.bottomAnchor.constraint(equalTo: container.bottomAnchor, constant: -1)
        ])
    }
}
