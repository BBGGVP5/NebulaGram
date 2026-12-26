import AccountContext
import NebulaLinkUI

public func nebulaLinkController(context: AccountContext, russian: Bool) -> NebulaLinkController {
    let theme = context.sharedContext.currentPresentationData.with { $0 }.theme
    let linkTheme = NebulaLinkTheme(
        background: theme.list.blocksBackgroundColor.withAlphaComponent(1),
        card: theme.list.itemBlocksBackgroundColor,
        text: theme.list.itemPrimaryTextColor,
        secondaryText: theme.list.itemSecondaryTextColor,
        accent: theme.list.itemAccentColor,
        onAccent: theme.list.itemCheckColors.foregroundColor,
        dark: theme.overallDarkAppearance
    )
    return NebulaLinkController(russian: russian, theme: linkTheme)
}
