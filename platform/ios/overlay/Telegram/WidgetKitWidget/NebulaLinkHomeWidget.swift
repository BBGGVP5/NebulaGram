#if arch(arm64) || arch(x86_64)
import Foundation
import BuildConfig
import SwiftUI
import WidgetKit

// There is intentionally no connection state or account data in this extension.
// The app's normal settings router resolves the current session when opened.
private enum LinkWidgetCopy {
    static var russian: Bool { Locale.preferredLanguages.first?.hasPrefix("ru") == true }
    static var action: String { russian ? "Открыть настройки" : "Open settings" }
    static var label: String { russian ? "Открыть NebulaLink" : "Open NebulaLink" }
    static var description: String {
        russian ? "Быстрый переход к настройкам NebulaLink в NebulaGram."
            : "Quick access to NebulaLink settings in NebulaGram."
    }
    static var url: URL? {
        guard let identifier = Bundle.main.bundleIdentifier,
              let separator = identifier.lastIndex(of: ".") else { return nil }
        let appId = String(identifier[..<separator])
        let scheme = BuildConfig(baseAppBundleId: appId).appSpecificUrlScheme
        return URL(string: "\(scheme)://settings/nebula/link")
    }
}

@available(iOSApplicationExtension 14.0, iOS 14.0, *)
private struct LinkWidgetEntry: TimelineEntry {
    let date = Date()
}

@available(iOSApplicationExtension 14.0, iOS 14.0, *)
private struct LinkWidgetProvider: TimelineProvider {
    func placeholder(in context: Context) -> LinkWidgetEntry {
        LinkWidgetEntry()
    }

    func getSnapshot(in context: Context, completion: @escaping (LinkWidgetEntry) -> Void) {
        completion(LinkWidgetEntry())
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<LinkWidgetEntry>) -> Void) {
        completion(Timeline(entries: [LinkWidgetEntry()], policy: .never))
    }
}

@available(iOSApplicationExtension 14.0, iOS 14.0, *)
private struct LinkShield: Shape {
    func path(in rect: CGRect) -> Path {
        let scale = min(rect.width, rect.height) / 24
        func point(_ x: CGFloat, _ y: CGFloat) -> CGPoint {
            CGPoint(x: rect.midX + (x - 12) * scale, y: rect.midY + (y - 12) * scale)
        }
        var p = Path()
        p.move(to: point(12, 2.5))
        p.addCurve(to: point(20.5, 6), control1: point(14.5, 4.3), control2: point(17.5, 5.3))
        p.addLine(to: point(20.5, 11.5))
        p.addCurve(to: point(12, 21.5), control1: point(20.5, 16), control2: point(17.1, 19.6))
        p.addCurve(to: point(3.5, 11.5), control1: point(6.9, 19.6), control2: point(3.5, 16))
        p.addLine(to: point(3.5, 6))
        p.addCurve(to: point(12, 2.5), control1: point(6.5, 5.3), control2: point(9.5, 4.3))
        p.closeSubpath()
        return p
    }
}

@available(iOSApplicationExtension 14.0, iOS 14.0, *)
private struct LinkWidgetBackdrop: View {
    @Environment(\.colorScheme) private var colorScheme

    var body: some View {
        let dark = colorScheme == .dark
        let colors = dark
            ? [Color(red: 0.09, green: 0.18, blue: 0.34), Color(red: 0.06, green: 0.11, blue: 0.22)]
            : [Color(red: 0.12, green: 0.39, blue: 0.85), Color(red: 0.03, green: 0.24, blue: 0.62)]
        return LinearGradient(gradient: Gradient(colors: colors), startPoint: .topLeading, endPoint: .bottomTrailing)
            .overlay(
                Path { path in
                    path.move(to: CGPoint(x: 6, y: 166))
                    path.addCurve(to: CGPoint(x: 202, y: 19), control1: CGPoint(x: 29, y: 34), control2: CGPoint(x: 162, y: 111))
                    path.move(to: CGPoint(x: 48, y: 169))
                    path.addCurve(to: CGPoint(x: 203, y: 64), control1: CGPoint(x: 69, y: 89), control2: CGPoint(x: 159, y: 129))
                    path.move(to: CGPoint(x: 99, y: 173))
                    path.addCurve(to: CGPoint(x: 206, y: 107), control1: CGPoint(x: 115, y: 132), control2: CGPoint(x: 178, y: 146))
                }
                .stroke(Color.white.opacity(dark ? 0.12 : 0.18), lineWidth: 1)
                .frame(width: 192, height: 160),
                alignment: .bottomTrailing
            )
            .clipped()
    }
}

@available(iOSApplicationExtension 14.0, iOS 14.0, *)
private struct LinkWidgetCard: View {
    @Environment(\.widgetFamily) private var family
    @Environment(\.colorScheme) private var colorScheme
    let systemInk: Bool

    private var wide: Bool { family == .systemMedium }
    private var ink: Color { systemInk ? .primary : .white }
    private var secondaryInk: Color {
        if systemInk { return .secondary }
        return colorScheme == .dark ? Color(red: 0.68, green: 0.81, blue: 1.0) : .white.opacity(0.90)
    }

    private var glyph: some View {
        GeometryReader { proxy in
            let side = min(proxy.size.width, proxy.size.height * 1.12)
            ZStack {
                Ellipse()
                    .stroke(ink.opacity(0.23), lineWidth: 1)
                    .frame(width: side * 0.92, height: side * 0.27)
                    .rotationEffect(.degrees(-23))
                LinkShield()
                    .fill(ink.opacity(0.12))
                    .overlay(
                        LinkShield().stroke(ink, style: StrokeStyle(lineWidth: side * 0.035, lineJoin: .round))
                    )
                    .frame(width: side * 0.67, height: side * 0.67)
                Ellipse()
                    .trim(from: 0.015, to: 0.475)
                    .stroke(ink.opacity(0.65), lineWidth: 1.1)
                    .frame(width: side * 0.94, height: side * 0.25)
                    .rotationEffect(.degrees(-23))
                Image(systemName: "sparkle")
                    .font(.system(size: side * 0.135))
                    .offset(x: side * 0.29, y: side * 0.03)
                Image(systemName: "sparkle")
                    .font(.system(size: side * 0.08))
                    .offset(x: -side * 0.31, y: -side * 0.23)
            }
            .foregroundColor(ink)
            .frame(width: proxy.size.width, height: proxy.size.height)
        }
    }

    @ViewBuilder private var shield: some View {
        if #available(iOSApplicationExtension 16.0, iOS 16.0, *) {
            glyph.widgetAccentable()
        } else {
            glyph
        }
    }

    private var arrow: some View {
        Image(systemName: "arrow.up.right")
            .font(.system(size: 15, weight: .semibold))
            .foregroundColor(ink)
            .frame(width: wide ? 30 : 26, height: wide ? 30 : 26)
            .background(Circle().fill(ink.opacity(systemInk ? 0.10 : 0.14)))
    }

    private var name: some View {
        Text(verbatim: "NebulaLink")
            .font(.system(size: wide ? 23 : 21, weight: .semibold, design: .rounded))
            .foregroundColor(ink)
            .lineLimit(1)
            .minimumScaleFactor(0.66)
    }

    @ViewBuilder var body: some View {
        if wide {
            HStack(spacing: 9) {
                shield.frame(width: 77, height: 77)
                VStack(alignment: .leading, spacing: 3) {
                    name
                    Text(verbatim: LinkWidgetCopy.action)
                        .font(.subheadline)
                        .foregroundColor(secondaryInk)
                        .lineLimit(1)
                        .minimumScaleFactor(0.75)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                arrow
            }
        } else {
            VStack(spacing: 3) {
                ZStack(alignment: .topTrailing) {
                    shield.padding(.top, 9)
                    arrow
                }
                name
            }
        }
    }
}

@available(iOSApplicationExtension 17.0, iOS 17.0, *)
private struct LinkWidgetContainer: View {
    @Environment(\.showsWidgetContainerBackground) private var showsBackground
    @Environment(\.widgetRenderingMode) private var mode

    var body: some View {
        LinkWidgetCard(systemInk: !showsBackground || mode != .fullColor)
    }
}

@available(iOSApplicationExtension 16.0, iOS 16.0, *)
private struct LinkWidgetLegacyTint: View {
    @Environment(\.widgetRenderingMode) private var mode

    var body: some View {
        LinkWidgetCard(systemInk: mode != .fullColor).padding(14)
    }
}

@available(iOSApplicationExtension 14.0, iOS 14.0, *)
struct NebulaLinkHomeWidget: Widget {
    @ViewBuilder private var card: some View {
        if #available(iOSApplicationExtension 17.0, iOS 17.0, *) {
            LinkWidgetContainer()
        } else if #available(iOSApplicationExtension 16.0, iOS 16.0, *) {
            LinkWidgetLegacyTint()
        } else {
            LinkWidgetCard(systemInk: false).padding(14)
        }
    }

    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "NebulaLinkHomeWidget", provider: LinkWidgetProvider()) { _ in
            card
                .widgetBackground(LinkWidgetBackdrop())
                .widgetURL(LinkWidgetCopy.url)
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(Text(verbatim: LinkWidgetCopy.label))
                .accessibilityAddTraits(.isButton)
        }
        .configurationDisplayName("NebulaLink")
        .description(Text(verbatim: LinkWidgetCopy.description))
        .supportedFamilies([.systemSmall, .systemMedium])
    }
}
#endif
