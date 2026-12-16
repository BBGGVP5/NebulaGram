import UIKit

/// Local to the chat input's clipping view. No character, snapshot, keyboard
/// mutation, delayed edit or display link: six dots share one Core Animation burst.
final class NebulaComposerParticles: NSObject {
    private var bursts: [CALayer] = []

    override init() {
        super.init()
        for name in [UIAccessibility.reduceMotionStatusDidChangeNotification, UIApplication.willResignActiveNotification, Notification.Name.NSProcessInfoPowerStateDidChange] {
            NotificationCenter.default.addObserver(self, selector: #selector(self.cancel(_:)), name: name, object: nil)
        }
    }

    deinit {
        NotificationCenter.default.removeObserver(self)
    }

    @objc private func cancel(_ notification: Notification) {
        self.stop()
    }

    func stop() {
        for burst in self.bursts {
            burst.removeFromSuperlayer()
        }
        self.bursts.removeAll(keepingCapacity: true)
    }

    // The rich editor may put first-responder status on its canvas instead of its
    // wrapper. Look only inside the mounted composer, never in the app's windows.
    private func focusedInput(_ view: UIView) -> UITextInput? {
        if view.isFirstResponder, let input = view as? UITextInput {
            return input
        }
        for child in view.subviews {
            if let input = self.focusedInput(child) { return input }
        }
        return nil
    }

    func canRender(in host: UIView, editor: UIView) -> Bool {
        guard !UIAccessibility.isReduceMotionEnabled, !ProcessInfo.processInfo.isLowPowerModeEnabled,
              UIView.areAnimationsEnabled, !host.isHidden, host.alpha > 0.01,
              host.window?.windowScene?.activationState == .foregroundActive,
              editor.isDescendant(of: host), let input = self.focusedInput(editor),
              input.isSecureTextEntry != true, input.markedTextRange == nil else { return false }
        return true
    }

    func show(in host: UIView, caret: CGRect, tint: UIColor, deleting: Bool) {
        guard caret.midX.isFinite, caret.midY.isFinite, caret.height > 0,
              host.bounds.insetBy(dx: -1, dy: 0).contains(CGPoint(x: caret.midX, y: caret.midY)) else { return }
        if self.bursts.count >= 3 { self.bursts.removeFirst().removeFromSuperlayer() }

        let burst = CALayer()
        self.bursts.append(burst)
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        CATransaction.setCompletionBlock { [weak self, weak burst] in
            guard let burst else { return }
            burst.removeFromSuperlayer()
            self?.bursts.removeAll(where: { $0 === burst })
        }
        burst.frame = host.bounds
        burst.masksToBounds = true
        host.layer.addSublayer(burst)
        let origin = CGPoint(x: caret.midX - host.bounds.minX, y: caret.midY - host.bounds.minY)
        for index in 0 ..< 6 {
            let sign: CGFloat = index.isMultiple(of: 2) ? 1 : -1
            let reach = CGFloat(index / 2)
            let radius: CGFloat = index == 2 || index == 5 ? 1.5 : 1
            let start = CGPoint(x: origin.x + sign * 2, y: origin.y + (reach - 1) * 3)
            let end = CGPoint(x: start.x + sign * (5 + reach * 3), y: start.y + (deleting ? 1 : -1) * (10 - reach * 3))
            let dot = CALayer()
            dot.bounds = CGRect(x: 0, y: 0, width: radius * 2, height: radius * 2)
            dot.position = end
            dot.cornerRadius = radius
            dot.backgroundColor = tint.resolvedColor(with: host.traitCollection).cgColor
            dot.opacity = 0
            burst.addSublayer(dot)
            let move = CABasicAnimation(keyPath: "position")
            move.fromValue = NSValue(cgPoint: start)
            move.toValue = NSValue(cgPoint: end)
            move.timingFunction = CAMediaTimingFunction(name: .easeOut)
            let fade = CAKeyframeAnimation(keyPath: "opacity")
            fade.values = [0.0, 0.95, 0.65, 0.0]
            fade.keyTimes = [0.0, 0.12, 0.50, 1.0]
            let group = CAAnimationGroup()
            group.duration = 0.24 + 0.025 * Double(reach)
            move.duration = group.duration
            fade.duration = group.duration
            group.animations = [move, fade]
            dot.add(group, forKey: "nebula.caret")
        }
        CATransaction.commit()
    }
}
