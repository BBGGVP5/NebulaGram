import Foundation
import UIKit
import CoreGraphics
import TelegramPresentationData
import MediaEditor

public enum NebulaVideoMessageMath {
    public static let maxDuration: Double = 60.0
    public static let minDuration: Double = 0.5

    public static func clampTrimRange(duration: Double, current: Range<Double>?) -> Range<Double> {
        guard duration.isFinite, duration > 0.0 else {
            return 0.0 ..< self.minDuration
        }
        let minSpan = min(self.minDuration, duration)
        let maxSpan = min(self.maxDuration, duration)
        var start = current?.lowerBound ?? 0.0
        var end = current?.upperBound ?? duration
        if !start.isFinite {
            start = 0.0
        }
        if !end.isFinite {
            end = duration
        }
        start = max(0.0, min(duration, start))
        end = max(0.0, min(duration, end))
        if end < start {
            swap(&start, &end)
        }
        if end - start > maxSpan {
            end = start + maxSpan
            if end > duration {
                end = duration
                start = max(0.0, end - maxSpan)
            }
        }
        if end - start < minSpan {
            end = min(duration, start + minSpan)
            if end - start < minSpan {
                start = max(0.0, end - minSpan)
            }
        }
        return start ..< end
    }

    public static func displayedSize(originalSize: CGSize, orientation: MediaCropOrientation?) -> CGSize {
        if orientation?.isSideward == true {
            return CGSize(width: max(1.0, originalSize.height), height: max(1.0, originalSize.width))
        }
        return CGSize(width: max(1.0, originalSize.width), height: max(1.0, originalSize.height))
    }

    public static func squareCropRect(
        originalSize: CGSize,
        orientation: MediaCropOrientation?,
        zoom: CGFloat,
        normalizedOffset: CGPoint
    ) -> CGRect {
        let safeW = max(1.0, originalSize.width.isFinite ? originalSize.width : 1.0)
        let safeH = max(1.0, originalSize.height.isFinite ? originalSize.height : 1.0)
        let safeZoom = max(1.0, min(4.0, zoom.isFinite ? zoom : 1.0))
        let baseSide = min(safeW, safeH)
        let side = max(1.0, baseSide / safeZoom)

        // normalizedOffset is in displayed coordinates (-0.5...0.5 relative to full dimension slack).
        let dispW = (orientation?.isSideward == true) ? safeH : safeW
        let dispH = (orientation?.isSideward == true) ? safeW : safeH
        let dispMaxX = max(0.0, dispW - side)
        let dispMaxY = max(0.0, dispH - side)

        let rawOffsetX = normalizedOffset.x.isFinite ? normalizedOffset.x : 0.0
        let rawOffsetY = normalizedOffset.y.isFinite ? normalizedOffset.y : 0.0
        let dx = max(-0.5, min(0.5, rawOffsetX)) * dispMaxX
        let dy = max(-0.5, min(0.5, rawOffsetY)) * dispMaxY

        let dispCenterX = dispW * 0.5 + dx
        let dispCenterY = dispH * 0.5 + dy

        let originX: CGFloat
        let originY: CGFloat
        if orientation?.isSideward == true {
            originX = max(0.0, min(safeW - side, dispCenterY - side * 0.5))
            originY = max(0.0, min(safeH - side, dispCenterX - side * 0.5))
        } else {
            originX = max(0.0, min(safeW - side, dispCenterX - side * 0.5))
            originY = max(0.0, min(safeH - side, dispCenterY - side * 0.5))
        }
        return CGRect(x: originX, y: originY, width: side, height: side)
    }

    public static func rotateCCW(_ orientation: MediaCropOrientation?) -> MediaCropOrientation {
        switch orientation ?? .up {
        case .up:
            return .right
        case .right:
            return .down
        case .down:
            return .left
        case .left:
            return .up
        }
    }

    public static func formatDuration(_ seconds: Double) -> String {
        let total = max(0, Int((seconds.isFinite ? seconds : 0.0).rounded()))
        let minutes = total / 60
        let remainder = total % 60
        return String(format: "%d:%02d", minutes, remainder)
    }

    public static func isRussian(_ presentationData: PresentationData) -> Bool {
        return presentationData.strings.baseLanguageCode.lowercased().hasPrefix("ru")
    }

    public static func sendAsVideoMessageTitle(_ presentationData: PresentationData) -> String {
        return self.isRussian(presentationData) ? "Отправить как видеосообщение" : "Send as video message"
    }

    public static func editorTitle(_ presentationData: PresentationData) -> String {
        return self.isRussian(presentationData) ? "Видеосообщение" : "Video message"
    }

    public static func rotateAccessibilityLabel(_ presentationData: PresentationData) -> String {
        return self.isRussian(presentationData) ? "Повернуть" : "Rotate"
    }

    public static func mirrorAccessibilityLabel(_ presentationData: PresentationData) -> String {
        return self.isRussian(presentationData) ? "Отразить" : "Mirror"
    }

    public static func muteAccessibilityLabel(_ presentationData: PresentationData, muted: Bool) -> String {
        if self.isRussian(presentationData) {
            return muted ? "Включить звук" : "Выключить звук"
        }
        return muted ? "Unmute" : "Mute"
    }

    public static func sendAccessibilityLabel(_ presentationData: PresentationData) -> String {
        return self.isRussian(presentationData) ? "Отправить" : "Send"
    }
}

func nebulaVideoMessageMenuIcon(color: UIColor) -> UIImage? {
    let size = CGSize(width: 24.0, height: 24.0)
    return UIGraphicsImageRenderer(size: size).image { ctx in
        let cg = ctx.cgContext
        cg.setStrokeColor(color.cgColor)
        cg.setLineWidth(1.8)
        let box = CGRect(x: 3.5, y: 3.5, width: 17.0, height: 17.0)
        let path = UIBezierPath(roundedRect: box, cornerRadius: 4.5)
        cg.addPath(path.cgPath)
        cg.strokePath()
        let circle = CGRect(x: 7.4, y: 7.4, width: 9.2, height: 9.2)
        cg.strokeEllipse(in: circle)
    }
}

private func nebulaBackIcon() -> UIImage? {
    return UIGraphicsImageRenderer(size: CGSize(width: 24.0, height: 24.0)).image { ctx in
        let cg = ctx.cgContext
        cg.setStrokeColor(UIColor.white.cgColor)
        cg.setLineWidth(2.0)
        cg.setLineCap(.round)
        cg.setLineJoin(.round)
        cg.move(to: CGPoint(x: 19.0, y: 12.0))
        cg.addLine(to: CGPoint(x: 6.0, y: 12.0))
        cg.move(to: CGPoint(x: 11.5, y: 6.5))
        cg.addLine(to: CGPoint(x: 6.0, y: 12.0))
        cg.addLine(to: CGPoint(x: 11.5, y: 17.5))
        cg.strokePath()
    }
}

private func nebulaRotateIcon(color: UIColor) -> UIImage? {
    return UIGraphicsImageRenderer(size: CGSize(width: 24.0, height: 24.0)).image { ctx in
        let cg = ctx.cgContext
        cg.setStrokeColor(color.cgColor)
        cg.setLineWidth(1.8)
        cg.setLineCap(.round)
        cg.setLineJoin(.round)
        let box = CGRect(x: 4.0, y: 4.0, width: 16.0, height: 16.0)
        cg.addPath(UIBezierPath(roundedRect: box, cornerRadius: 3.5).cgPath)
        cg.strokePath()
        let center = CGPoint(x: 12.0, y: 12.0)
        cg.addArc(center: center, radius: 4.2, startAngle: -.pi * 0.15, endAngle: .pi * 1.1, clockwise: false)
        cg.strokePath()
        cg.move(to: CGPoint(x: 14.5, y: 8.6))
        cg.addLine(to: CGPoint(x: 16.5, y: 10.6))
        cg.addLine(to: CGPoint(x: 14.0, y: 11.2))
        cg.strokePath()
    }
}

private func nebulaMirrorIcon(color: UIColor) -> UIImage? {
    return UIGraphicsImageRenderer(size: CGSize(width: 24.0, height: 24.0)).image { ctx in
        let cg = ctx.cgContext
        cg.setStrokeColor(color.cgColor)
        cg.setLineWidth(1.8)
        cg.setLineCap(.round)
        cg.setLineJoin(.round)
        cg.move(to: CGPoint(x: 12.0, y: 4.0))
        cg.addLine(to: CGPoint(x: 12.0, y: 20.0))
        cg.strokePath()
        cg.move(to: CGPoint(x: 9.0, y: 7.0))
        cg.addLine(to: CGPoint(x: 4.5, y: 12.0))
        cg.addLine(to: CGPoint(x: 9.0, y: 17.0))
        cg.closePath()
        cg.strokePath()
        cg.setLineDash(phase: 0.0, lengths: [2.0, 2.2])
        cg.move(to: CGPoint(x: 15.0, y: 7.0))
        cg.addLine(to: CGPoint(x: 19.5, y: 12.0))
        cg.addLine(to: CGPoint(x: 15.0, y: 17.0))
        cg.closePath()
        cg.strokePath()
    }
}

private func nebulaSpeakerIcon(color: UIColor, muted: Bool) -> UIImage? {
    return UIGraphicsImageRenderer(size: CGSize(width: 24.0, height: 24.0)).image { ctx in
        let cg = ctx.cgContext
        cg.setStrokeColor(color.cgColor)
        cg.setFillColor(color.cgColor)
        cg.setLineWidth(1.8)
        cg.setLineCap(.round)
        cg.setLineJoin(.round)
        let speaker = UIBezierPath()
        speaker.move(to: CGPoint(x: 4.5, y: 9.5))
        speaker.addLine(to: CGPoint(x: 8.0, y: 9.5))
        speaker.addLine(to: CGPoint(x: 12.5, y: 5.5))
        speaker.addLine(to: CGPoint(x: 12.5, y: 18.5))
        speaker.addLine(to: CGPoint(x: 8.0, y: 14.5))
        speaker.addLine(to: CGPoint(x: 4.5, y: 14.5))
        speaker.close()
        cg.addPath(speaker.cgPath)
        cg.fillPath()
        if muted {
            cg.move(to: CGPoint(x: 15.5, y: 9.5))
            cg.addLine(to: CGPoint(x: 20.0, y: 14.0))
            cg.move(to: CGPoint(x: 20.0, y: 9.5))
            cg.addLine(to: CGPoint(x: 15.5, y: 14.0))
            cg.strokePath()
        } else {
            cg.addArc(center: CGPoint(x: 13.0, y: 12.0), radius: 3.8, startAngle: -.pi * 0.35, endAngle: .pi * 0.35, clockwise: false)
            cg.strokePath()
            cg.addArc(center: CGPoint(x: 13.0, y: 12.0), radius: 6.8, startAngle: -.pi * 0.35, endAngle: .pi * 0.35, clockwise: false)
            cg.strokePath()
        }
    }
}

private func nebulaSendIcon() -> UIImage? {
    return UIGraphicsImageRenderer(size: CGSize(width: 24.0, height: 24.0)).image { ctx in
        let cg = ctx.cgContext
        cg.setFillColor(UIColor.white.cgColor)
        cg.move(to: CGPoint(x: 4.0, y: 11.8))
        cg.addLine(to: CGPoint(x: 20.5, y: 4.5))
        cg.addLine(to: CGPoint(x: 16.5, y: 20.0))
        cg.addLine(to: CGPoint(x: 11.5, y: 14.5))
        cg.closePath()
        cg.fillPath()
    }
}

final class NebulaVideoMessageEditorOverlayView: UIView {
    struct State {
        var orientation: MediaCropOrientation?
        var mirrored: Bool
        var muted: Bool
        var zoom: CGFloat
        var normalizedOffset: CGPoint
        var duration: Double
    }

    var state: State
    var onClose: (() -> Void)?
    var onCropChanged: ((MediaCropOrientation?, Bool, CGFloat, CGPoint) -> Void)?
    var onMuteToggled: ((Bool) -> Void)?
    var onTapTogglePlayback: (() -> Void)?
    var onSend: (() -> Void)?

    private let presentationData: PresentationData
    private let maskLayer = CAShapeLayer()
    private let ringLayer = CAShapeLayer()
    private let handleLayer = CALayer()

    private let backButton = UIButton(type: .system)
    private let titleLabel = UILabel()
    private let durationLabel = UILabel()
    private let toolsPill = UIView()
    private let rotateButton = UIButton(type: .custom)
    private let mirrorButton = UIButton(type: .custom)
    private let muteButton = UIButton(type: .custom)
    private let sendButton = UIButton(type: .custom)

    private var pinchStartZoom: CGFloat = 1.0
    private var lastPanPoint: CGPoint = .zero
    private var circleFrame: CGRect = .zero

    init(presentationData: PresentationData, initialState: State) {
        self.presentationData = presentationData
        self.state = initialState
        super.init(frame: .zero)

        self.backgroundColor = .clear

        self.maskLayer.fillRule = .evenOdd
        self.maskLayer.fillColor = UIColor(white: 0.0, alpha: 0.76).cgColor
        self.layer.addSublayer(self.maskLayer)

        self.ringLayer.fillColor = UIColor.clear.cgColor
        self.ringLayer.strokeColor = UIColor(white: 1.0, alpha: 0.45).cgColor
        self.ringLayer.lineWidth = 1.5
        self.layer.addSublayer(self.ringLayer)

        self.handleLayer.backgroundColor = UIColor(white: 1.0, alpha: 0.9).cgColor
        self.handleLayer.cornerRadius = 1.75
        self.layer.addSublayer(self.handleLayer)

        self.backButton.backgroundColor = UIColor(white: 0.22, alpha: 0.65)
        self.backButton.layer.cornerRadius = 22.0
        self.backButton.layer.borderColor = UIColor(white: 1.0, alpha: 0.14).cgColor
        self.backButton.layer.borderWidth = 0.5
        self.backButton.setImage(nebulaBackIcon()?.withRenderingMode(.alwaysOriginal), for: .normal)
        self.backButton.accessibilityLabel = presentationData.strings.Common_Back
        self.backButton.addTarget(self, action: #selector(self.backPressed), for: .touchUpInside)
        self.addSubview(self.backButton)

        self.titleLabel.font = UIFont.systemFont(ofSize: 18.0, weight: .semibold)
        self.titleLabel.textColor = .white
        self.titleLabel.textAlignment = .center
        self.titleLabel.text = NebulaVideoMessageMath.editorTitle(presentationData)
        self.addSubview(self.titleLabel)

        self.durationLabel.font = UIFont.monospacedDigitSystemFont(ofSize: 13.0, weight: .regular)
        self.durationLabel.textColor = UIColor(white: 1.0, alpha: 0.72)
        self.durationLabel.textAlignment = .center
        self.durationLabel.text = NebulaVideoMessageMath.formatDuration(initialState.duration)
        self.addSubview(self.durationLabel)

        self.toolsPill.backgroundColor = UIColor(red: 0.13, green: 0.14, blue: 0.15, alpha: 0.82)
        self.toolsPill.layer.cornerRadius = 24.0
        self.toolsPill.layer.borderColor = UIColor(white: 1.0, alpha: 0.15).cgColor
        self.toolsPill.layer.borderWidth = 0.5
        self.addSubview(self.toolsPill)

        self.rotateButton.accessibilityLabel = NebulaVideoMessageMath.rotateAccessibilityLabel(presentationData)
        self.rotateButton.addTarget(self, action: #selector(self.rotatePressed), for: .touchUpInside)
        self.toolsPill.addSubview(self.rotateButton)

        self.mirrorButton.accessibilityLabel = NebulaVideoMessageMath.mirrorAccessibilityLabel(presentationData)
        self.mirrorButton.addTarget(self, action: #selector(self.mirrorPressed), for: .touchUpInside)
        self.toolsPill.addSubview(self.mirrorButton)

        self.muteButton.addTarget(self, action: #selector(self.mutePressed), for: .touchUpInside)
        self.toolsPill.addSubview(self.muteButton)

        self.sendButton.backgroundColor = UIColor(red: 0.30, green: 0.66, blue: 0.90, alpha: 1.0)
        self.sendButton.layer.cornerRadius = 24.0
        self.sendButton.setImage(nebulaSendIcon()?.withRenderingMode(.alwaysOriginal), for: .normal)
        self.sendButton.accessibilityLabel = NebulaVideoMessageMath.sendAccessibilityLabel(presentationData)
        self.sendButton.addTarget(self, action: #selector(self.sendPressed), for: .touchUpInside)
        self.addSubview(self.sendButton)

        let pan = UIPanGestureRecognizer(target: self, action: #selector(self.handlePan(_:)))
        let pinch = UIPinchGestureRecognizer(target: self, action: #selector(self.handlePinch(_:)))
        let tap = UITapGestureRecognizer(target: self, action: #selector(self.handleTap(_:)))
        self.addGestureRecognizer(pan)
        self.addGestureRecognizer(pinch)
        self.addGestureRecognizer(tap)

        self.updateToolIcons()
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) {
        fatalError("init(coder:) has not been implemented")
    }

    func updateDuration(_ seconds: Double) {
        self.state.duration = seconds
        self.durationLabel.text = NebulaVideoMessageMath.formatDuration(seconds)
    }

    static func computeCircleFrame(size: CGSize, safeInsets: UIEdgeInsets) -> CGRect {
        let topSafe = safeInsets.top + 68.0
        let bottomSafe = size.height - safeInsets.bottom - 142.0
        let availableHeight = max(120.0, bottomSafe - topSafe)
        let diameter = max(120.0, min(size.width - 28.0, availableHeight - 16.0))
        return CGRect(
            x: floor((size.width - diameter) * 0.5),
            y: floor(topSafe + (availableHeight - diameter) * 0.5),
            width: diameter,
            height: diameter
        )
    }

    func updateLayout(size: CGSize, safeInsets: UIEdgeInsets) {
        self.frame = CGRect(origin: .zero, size: size)
        let circle = Self.computeCircleFrame(size: size, safeInsets: safeInsets)
        self.circleFrame = circle

        CATransaction.begin()
        CATransaction.setDisableActions(true)
        self.maskLayer.frame = self.bounds
        let path = UIBezierPath(rect: self.bounds)
        path.append(UIBezierPath(ovalIn: circle))
        self.maskLayer.path = path.cgPath

        self.ringLayer.frame = self.bounds
        self.ringLayer.path = UIBezierPath(ovalIn: circle).cgPath

        self.handleLayer.frame = CGRect(
            x: circle.midX - 16.0,
            y: circle.minY - 1.75,
            width: 32.0,
            height: 3.5
        )
        CATransaction.commit()

        let topY = safeInsets.top + 12.0
        self.backButton.frame = CGRect(x: 14.0, y: topY, width: 44.0, height: 44.0)
        self.titleLabel.frame = CGRect(x: 68.0, y: topY + 2.0, width: max(0.0, size.width - 136.0), height: 22.0)
        self.durationLabel.frame = CGRect(x: 68.0, y: topY + 25.0, width: max(0.0, size.width - 136.0), height: 18.0)

        let controlsY = size.height - safeInsets.bottom - 14.0 - 48.0
        let pillWidth: CGFloat = 164.0
        self.toolsPill.frame = CGRect(x: floor((size.width - pillWidth) * 0.5), y: controlsY, width: pillWidth, height: 48.0)
        self.rotateButton.frame = CGRect(x: 7.0, y: 0.0, width: 50.0, height: 48.0)
        self.mirrorButton.frame = CGRect(x: 57.0, y: 0.0, width: 50.0, height: 48.0)
        self.muteButton.frame = CGRect(x: 107.0, y: 0.0, width: 50.0, height: 48.0)
        self.sendButton.frame = CGRect(x: size.width - 14.0 - 48.0, y: controlsY, width: 48.0, height: 48.0)
    }

    private func updateToolIcons() {
        let activeColor = UIColor(red: 0.30, green: 0.66, blue: 0.90, alpha: 1.0)
        let rotated = (self.state.orientation ?? .up) != .up
        self.rotateButton.setImage(nebulaRotateIcon(color: rotated ? activeColor : .white), for: .normal)
        self.mirrorButton.setImage(nebulaMirrorIcon(color: self.state.mirrored ? activeColor : .white), for: .normal)
        self.muteButton.setImage(nebulaSpeakerIcon(color: self.state.muted ? activeColor : .white, muted: self.state.muted), for: .normal)
        self.muteButton.accessibilityLabel = NebulaVideoMessageMath.muteAccessibilityLabel(self.presentationData, muted: self.state.muted)
    }

    @objc private func backPressed() {
        self.onClose?()
    }

    @objc private func rotatePressed() {
        self.state.orientation = NebulaVideoMessageMath.rotateCCW(self.state.orientation)
        self.updateToolIcons()
        self.onCropChanged?(self.state.orientation, self.state.mirrored, self.state.zoom, self.state.normalizedOffset)
    }

    @objc private func mirrorPressed() {
        self.state.mirrored.toggle()
        self.updateToolIcons()
        self.onCropChanged?(self.state.orientation, self.state.mirrored, self.state.zoom, self.state.normalizedOffset)
    }

    @objc private func mutePressed() {
        self.state.muted.toggle()
        self.updateToolIcons()
        self.onMuteToggled?(self.state.muted)
    }

    @objc private func sendPressed() {
        self.onSend?()
    }

    @objc private func handleTap(_ recognizer: UITapGestureRecognizer) {
        guard recognizer.state == .ended else {
            return
        }
        let point = recognizer.location(in: self)
        if self.circleFrame.contains(point) {
            self.onTapTogglePlayback?()
        }
    }

    @objc private func handlePan(_ recognizer: UIPanGestureRecognizer) {
        let point = recognizer.translation(in: self)
        switch recognizer.state {
        case .began:
            self.lastPanPoint = point
        case .changed:
            let dx = point.x - self.lastPanPoint.x
            let dy = point.y - self.lastPanPoint.y
            self.lastPanPoint = point
            let denom = max(1.0, self.circleFrame.width * 0.5)
            let nextX = max(-0.5, min(0.5, self.state.normalizedOffset.x - dx / denom))
            let nextY = max(-0.5, min(0.5, self.state.normalizedOffset.y - dy / denom))
            self.state.normalizedOffset = CGPoint(x: nextX, y: nextY)
            self.onCropChanged?(self.state.orientation, self.state.mirrored, self.state.zoom, self.state.normalizedOffset)
        default:
            break
        }
    }

    @objc private func handlePinch(_ recognizer: UIPinchGestureRecognizer) {
        switch recognizer.state {
        case .began:
            self.pinchStartZoom = self.state.zoom
        case .changed:
            self.state.zoom = max(1.0, min(4.0, self.pinchStartZoom * recognizer.scale))
            self.onCropChanged?(self.state.orientation, self.state.mirrored, self.state.zoom, self.state.normalizedOffset)
        default:
            break
        }
    }
}
