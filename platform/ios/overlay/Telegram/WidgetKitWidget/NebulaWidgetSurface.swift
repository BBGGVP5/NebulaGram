#if arch(arm64) || arch(x86_64)
import SwiftUI
import UIKit
import WidgetKit
import WidgetItems

// Keep content independent of the container: Smart Stacks, StandBy, the
// tinted Home Screen and the clear appearance may remove the entire surface.
@available(iOSApplicationExtension 14.0, iOS 14.0, *)
private struct NebulaMonochromeKey: EnvironmentKey {
    static let defaultValue = false
}

@available(iOSApplicationExtension 14.0, iOS 14.0, *)
private extension EnvironmentValues {
    var nebulaMonochrome: Bool {
        get { self[NebulaMonochromeKey.self] }
        set { self[NebulaMonochromeKey.self] = newValue }
    }
}

@available(iOSApplicationExtension 16.0, iOS 16.0, *)
private struct NebulaRenderingMode: ViewModifier {
    @Environment(\.widgetRenderingMode) private var mode

    @ViewBuilder func body(content: Content) -> some View {
        if #available(iOSApplicationExtension 17.0, iOS 17.0, *) {
            content.modifier(NebulaContainerMode(monochrome: mode != .fullColor))
        } else {
            content.environment(\.nebulaMonochrome, mode != .fullColor)
        }
    }
}

@available(iOSApplicationExtension 17.0, iOS 17.0, *)
private struct NebulaContainerMode: ViewModifier {
    @Environment(\.showsWidgetContainerBackground) private var showsBackground
    let monochrome: Bool

    func body(content: Content) -> some View {
        content.environment(\.nebulaMonochrome, monochrome || !showsBackground)
    }
}

@available(iOSApplicationExtension 14.0, iOS 14.0, *)
extension View {
    @ViewBuilder func nebulaWidgetSurface() -> some View {
        if #available(iOSApplicationExtension 16.0, iOS 16.0, *) {
            self.dynamicTypeSize(...DynamicTypeSize.xxLarge)
                .modifier(NebulaRenderingMode()).widgetBackground(NebulaWidgetBackdrop())
        } else if #available(iOSApplicationExtension 15.0, iOS 15.0, *) {
            self.dynamicTypeSize(...DynamicTypeSize.xxLarge).widgetBackground(NebulaWidgetBackdrop())
        } else {
            self.widgetBackground(NebulaWidgetBackdrop())
        }
    }

    @ViewBuilder func nebulaWidgetAccent() -> some View {
        if #available(iOSApplicationExtension 16.0, iOS 16.0, *) {
            self.widgetAccentable()
        } else {
            self
        }
    }

    @ViewBuilder func nebulaPrivatePeer() -> some View {
        if #available(iOSApplicationExtension 15.0, iOS 15.0, *) {
            self.privacySensitive()
        } else {
            self
        }
    }
}

@available(iOSApplicationExtension 14.0, iOS 14.0, *)
extension Image {
    @ViewBuilder func nebulaPortrait() -> some View {
        // Keep the luminance of the actual portrait in tinted mode, rather
        // than turning the whole image into the accent group's silhouette.
        if #available(iOSApplicationExtension 18.0, iOS 18.0, *) {
            self.resizable().widgetAccentedRenderingMode(.desaturated)
        } else {
            self.resizable()
        }
    }
}

@available(iOSApplicationExtension 14.0, iOS 14.0, *)
private struct NebulaWidgetBackdrop: View {
    @Environment(\.colorScheme) private var scheme

    var body: some View {
        let night = scheme == .dark
        let colors = night
            ? [Color(red: 0.095, green: 0.114, blue: 0.16), Color(red: 0.068, green: 0.15, blue: 0.27)]
            : [Color.white, Color(red: 0.90, green: 0.945, blue: 1)]
        return ZStack(alignment: .topTrailing) {
            LinearGradient(gradient: Gradient(colors: colors), startPoint: .topLeading, endPoint: .bottomTrailing)
            Circle()
                .stroke(Color.blue.opacity(night ? 0.13 : 0.072), lineWidth: 12)
                .frame(width: 124, height: 124)
                .offset(x: 48, y: -64)
        }
        .clipped()
        .accessibilityHidden(true)
    }
}

@available(iOSApplicationExtension 14.0, iOS 14.0, *)
private struct NebulaPalette {
    let monochrome: Bool
    let scheme: ColorScheme

    var accent: Color {
        if monochrome { return .primary }
        return scheme == .dark
            ? Color(red: 0.66, green: 0.81, blue: 1)
            : Color(red: 0.04, green: 0.32, blue: 0.78)
    }
}

@available(iOSApplicationExtension 14.0, iOS 14.0, *)
struct NebulaWidgetHeading: View {
    @Environment(\.nebulaMonochrome) private var monochrome
    @Environment(\.colorScheme) private var scheme
    let title: String

    var body: some View {
        HStack(spacing: 5) {
            Image(systemName: "paperplane.fill")
                .font(.system(size: 12, weight: .semibold))
                .accessibilityHidden(true)
            Text(title)
                .font(.system(.caption, design: .rounded))
                .fontWeight(.bold)
                .lineLimit(1)
                .minimumScaleFactor(0.75)
        }
        .foregroundColor(NebulaPalette(monochrome: monochrome, scheme: scheme).accent)
        .nebulaWidgetAccent()
    }
}

@available(iOSApplicationExtension 14.0, iOS 14.0, *)
private struct NebulaUnread: View {
    @Environment(\.nebulaMonochrome) private var monochrome
    @Environment(\.colorScheme) private var scheme
    let count: Int
    let muted: Bool

    var body: some View {
        let accent = NebulaPalette(monochrome: monochrome, scheme: scheme).accent
        let ink = muted ? Color.secondary : accent
        let amount = count > 99 ? "99+" : String(count)
        return Text(amount)
            .font(.system(size: 11, weight: .bold, design: .rounded))
            .lineLimit(1)
            .foregroundColor(monochrome ? .primary : ink)
            .padding(.horizontal, 5)
            .frame(minWidth: 19, minHeight: 18)
            .background(Capsule().fill(ink.opacity(monochrome ? 0.12 : 0.155)))
            .accessibilityLabel(Text(String(count)))
    }
}

@available(iOSApplicationExtension 14.0, iOS 14.0, *)
private struct NebulaContactFace: View {
    @Environment(\.nebulaMonochrome) private var monochrome
    @Environment(\.colorScheme) private var scheme
    let peer: ParsedPeer?
    let sample: String
    let size: CGFloat

    var body: some View {
        let radius = (peer?.peer.isForum ?? false) ? size * 0.25 : size / 2
        let edge = RoundedRectangle(cornerRadius: radius, style: .continuous)
        return ZStack {
            if let peer = peer {
                AvatarItemView(peer: peer, itemSize: size, placeholderColor: Color.secondary.opacity(0.12))
            } else {
                Image(sample).nebulaPortrait().aspectRatio(contentMode: .fill)
            }
        }
        .frame(width: size, height: size)
        .clipShape(edge)
        .padding(2)
        .overlay(
            RoundedRectangle(cornerRadius: radius + 2, style: .continuous)
                .stroke(NebulaPalette(monochrome: monochrome, scheme: scheme).accent.opacity(0.30), lineWidth: 1)
                .nebulaWidgetAccent()
        )
        .accessibilityHidden(true)
    }
}

@available(iOSApplicationExtension 14.0, iOS 14.0, *)
private struct NebulaNoSelection: View {
    let symbol: String
    let title: String
    let hint: String
    let home: URL?

    private var label: some View {
        VStack(spacing: 7) {
            Image(systemName: symbol)
                .font(.system(size: 24, weight: .medium))
                .nebulaWidgetAccent()
                .accessibilityHidden(true)
            Text(title).font(.headline).lineLimit(1)
            Text(hint).font(.footnote).foregroundColor(.secondary)
                .lineLimit(2).multilineTextAlignment(.center)
        }
        .foregroundColor(.primary)
        .minimumScaleFactor(0.78)
        .padding(10)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
    }

    @ViewBuilder var body: some View {
        if let url = home {
            Link(destination: url) { label }
        } else {
            label
        }
    }
}

@available(iOSApplicationExtension 14.0, iOS 14.0, *)
private func nebulaName(_ peer: ParsedPeer, saved: String) -> String {
    if peer.peer.id == peer.accountPeerId { return saved }
    return [peer.peer.name, peer.peer.lastName ?? ""].filter { !$0.isEmpty }.joined(separator: " ")
}

@available(iOSApplicationExtension 14.0, iOS 14.0, *)
private extension PeersWidgetData {
    var widgetPreview: Bool {
        if case .preview = self { return true }
        return false
    }

    var selected: [ParsedPeer] {
        if case let .peers(value) = self { return value.peers }
        return []
    }
}

@available(iOSApplicationExtension 14.0, iOS 14.0, *)
struct NebulaWidgetChats: View {
    let source: WidgetView
    let route: (Int64, Int64) -> String
    let home: URL?

    private var count: Int { source.data.widgetPreview ? 2 : min(2, source.data.selected.count) }

    private func chat(index: Int, peer: ParsedPeer?, height: CGFloat) -> some View {
        let title: String
        let date: String
        if let peer = peer {
            title = nebulaName(peer, saved: source.presentationData.chatSavedMessages)
            if let message = peer.peer.message {
                date = DateFormatter.localizedString(
                    from: Date(timeIntervalSince1970: Double(message.timestamp)), dateStyle: .none, timeStyle: .short)
            } else {
                date = ""
            }
        } else {
            title = index == 0 ? "Nebula" : "Rex"
            date = index == 0 ? "9:00" : "8:42"
        }
        let content: WidgetView.ChatContent = peer.map(WidgetView.ChatContent.peer) ?? .preview(index)
        let badge = peer?.peer.badge
        return HStack(spacing: 10) {
            NebulaContactFace(peer: peer, sample: index == 0 ? "Widget/AvatarChannel" : "Widget/Avatar1",
                              size: min(count == 1 ? 60 : 48, max(32, height - 10)))
            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .font(.system(.subheadline, design: .rounded))
                    .fontWeight(.semibold)
                    .foregroundColor(.primary)
                    .lineLimit(1)
                    .minimumScaleFactor(0.82)
                if peer == nil || peer?.peer.message != nil {
                    source.chatBottomLine(content)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            VStack(alignment: .trailing, spacing: 3) {
                if !date.isEmpty {
                    Text(date)
                        .font(.system(.caption2, design: .rounded))
                        .foregroundColor(.secondary)
                        .lineLimit(1)
                        .minimumScaleFactor(0.72)
                }
                if let badge = badge, badge.count > 0 {
                    NebulaUnread(count: badge.count, muted: badge.isMuted)
                } else if source.data.widgetPreview && index == 0 {
                    NebulaUnread(count: 2, muted: false)
                }
            }
            .layoutPriority(1)
        }
        .frame(maxWidth: .infinity, minHeight: height, maxHeight: height, alignment: .leading)
        .contentShape(Rectangle())
        .accessibilityElement(children: .combine)
    }

    @ViewBuilder private func row(_ index: Int, height: CGFloat) -> some View {
        if source.data.widgetPreview {
            chat(index: index, peer: nil, height: height)
        } else if source.data.selected.indices.contains(index) {
            let item = source.data.selected[index]
            if let url = URL(string: route(item.accountId, item.peer.id)) {
                Link(destination: url) {
                    chat(index: index, peer: item, height: height).nebulaPrivatePeer()
                }
            }
        }
    }

    var body: some View {
        GeometryReader { geo in
            if count > 0 {
                let height = max(1, (geo.size.height - 37) / CGFloat(max(1, count)))
                VStack(spacing: 0) {
                    HStack(spacing: 8) {
                        NebulaWidgetHeading(title: source.presentationData.widgetChatsGalleryTitle)
                        Spacer(minLength: 0)
                        source.chatsUpdateTimestampView(size: geo.size)
                            .lineLimit(1)
                            .minimumScaleFactor(0.72)
                    }
                    .frame(height: 20)
                    row(0, height: height)
                    if count > 1 {
                        Rectangle().fill(Color.primary.opacity(0.095)).frame(height: 1).padding(.leading, 56)
                        row(1, height: height)
                    }
                }
                .padding(.horizontal, 14)
                .padding(.vertical, 8)
            } else {
                NebulaNoSelection(symbol: "bubble.left.and.bubble.right.fill",
                                  title: source.presentationData.widgetChatsGalleryTitle,
                                  hint: source.presentationData.widgetLongTapToEdit, home: home)
            }
        }
        .nebulaWidgetSurface()
    }
}

@available(iOSApplicationExtension 14.0, iOS 14.0, *)
struct NebulaWidgetContacts: View {
    @Environment(\.nebulaMonochrome) private var monochrome
    let source: AvatarsWidgetView
    let route: (Int64, Int64) -> String
    let home: URL?

    private var count: Int { source.data.widgetPreview ? 8 : min(8, source.data.selected.count) }

    private func cell(peer: ParsedPeer?, index: Int, size: CGFloat, showName: Bool) -> some View {
        let title = peer.map { nebulaName($0, saved: source.presentationData.chatSavedMessages) } ?? ""
        let count = peer?.peer.badge?.count ?? 0
        let label = count > 0 ? "\(title), \(count)" : title
        return VStack(spacing: 4) {
            NebulaContactFace(peer: peer, sample: "Widget/Avatar\(index + 1)", size: size)
                .overlay(
                    Group {
                        if let badge = peer?.peer.badge, badge.count > 0 {
                            NebulaUnread(count: badge.count, muted: badge.isMuted)
                                .background(Capsule().fill(monochrome ? Color.clear : Color(.systemBackground).opacity(0.94)))
                                .offset(x: 5, y: -2)
                        }
                    }, alignment: .topTrailing
                )
            if showName && !title.isEmpty {
                Text(title)
                    .foregroundColor(.primary)
                    .font(.system(.caption, design: .rounded))
                    .fontWeight(.medium)
                    .lineLimit(1)
                    .minimumScaleFactor(0.76)
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .contentShape(Rectangle())
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(label))
    }

    @ViewBuilder private func item(_ index: Int, size: CGFloat, showName: Bool) -> some View {
        if source.data.widgetPreview {
            cell(peer: nil, index: index, size: size, showName: false)
        } else if source.data.selected.indices.contains(index) {
            let peer = source.data.selected[index]
            if let url = URL(string: route(peer.accountId, peer.peer.id)) {
                Link(destination: url) {
                    cell(peer: peer, index: index, size: size, showName: showName).nebulaPrivatePeer()
                }
            }
        } else {
            Color.clear.frame(maxWidth: .infinity, maxHeight: .infinity).accessibilityHidden(true)
        }
    }

    var body: some View {
        GeometryReader { geo in
            if count > 0 {
                let rows = count > 4 ? 2 : 1
                let cols = count > 4 ? (count + 1) / 2 : count
                let showNames = rows == 1 || geo.size.height >= 186
                let rowHeight = (geo.size.height - 38) / CGFloat(rows)
                let width = (geo.size.width - 22) / CGFloat(max(1, cols))
                let side = max(24, min(64, min(width - 13, rowHeight - (showNames ? 30 : 10))))
                VStack(alignment: .leading, spacing: 2) {
                    NebulaWidgetHeading(title: source.presentationData.widgetShortcutsGalleryTitle)
                        .frame(height: 18)
                        .padding(.leading, 4)
                    ForEach(0 ..< rows, id: \.self) { row in
                        HStack(spacing: 0) {
                            ForEach(0 ..< cols, id: \.self) { col in
                                item(row * cols + col, size: side, showName: showNames)
                            }
                        }
                    }
                }
                .padding(.horizontal, 11)
                .padding(.vertical, 8)
            } else {
                NebulaNoSelection(symbol: "person.2.fill",
                                  title: source.presentationData.widgetShortcutsGalleryTitle,
                                  hint: source.presentationData.widgetLongTapToEdit, home: home)
            }
        }
        .nebulaWidgetSurface()
    }
}

@available(iOSApplicationExtension 14.0, iOS 14.0, *)
struct NebulaWidgetShortcut: View {
    @Environment(\.nebulaMonochrome) private var monochrome
    @Environment(\.colorScheme) private var scheme
    let title: String
    let symbol: String
    let link: URL
    let primary: Bool

    var body: some View {
        let accent = NebulaPalette(monochrome: monochrome, scheme: scheme).accent
        let color = primary ? accent : Color.primary
        let shape = RoundedRectangle(cornerRadius: 19, style: .continuous)
        return Link(destination: link) {
            VStack(alignment: .leading, spacing: 4) {
                HStack(alignment: .top) {
                    Image(systemName: symbol)
                        .font(.system(size: 23, weight: .semibold))
                        .foregroundColor(color)
                        .nebulaWidgetAccent()
                    Spacer(minLength: 4)
                    Image(systemName: "arrow.up.right")
                        .font(.system(size: 13, weight: .semibold))
                        .foregroundColor(color.opacity(0.65))
                }
                Spacer(minLength: 0)
                Text(title)
                    .font(.system(.subheadline, design: .rounded))
                    .fontWeight(.semibold)
                    .foregroundColor(.primary)
                    .lineLimit(1)
                    .minimumScaleFactor(0.72)
            }
            .padding(.horizontal, 12)
            .padding(.vertical, 10)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
            .background(shape.fill(color.opacity(primary ? 0.125 : 0.055)))
            .overlay(shape.stroke(color.opacity(0.15), lineWidth: 1))
            .contentShape(shape)
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(Text(title))
        }
    }
}
#endif
