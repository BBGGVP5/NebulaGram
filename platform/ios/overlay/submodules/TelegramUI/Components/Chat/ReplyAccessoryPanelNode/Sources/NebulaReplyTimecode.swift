import Foundation
import UIKit
import Display
import AsyncDisplayKit
import AccessoryPanelNode
import TelegramPresentationData
import ChatPresentationInterfaceState

final class NebulaReplyGestureGate: NSObject, UIGestureRecognizerDelegate {
    weak var button: UIView?

    func gestureRecognizer(_ gestureRecognizer: UIGestureRecognizer, shouldReceive touch: UITouch) -> Bool {
        guard let button = self.button, !button.isHidden else { return true }
        return !button.bounds.contains(touch.location(in: button))
    }
}

extension ReplyAccessoryPanelNode {
    func updateTimecodeImage() {
        self.timecodeButton.accessibilityLabel = self.strings.baseLanguageCode.lowercased().hasPrefix("ru") ? "Вставить таймкод" : "Insert timestamp"
        if #available(iOS 13.0, *) {
            self.timecodeButton.setImage(UIImage(systemName: "clock")?.withTintColor(self.theme.chat.inputPanel.panelControlAccentColor, renderingMode: .alwaysOriginal), for: [])
        }
    }

    @objc private func timecodeChanged(_ field: UITextField) {
        self.timecodeAction?.isEnabled = self.timecodeEnabled && NebulaPlaybackStamp.parse(field.text ?? "", duration: self.timecodeDuration ?? 0) != nil
    }

    @objc func insertTimecode() {
        guard self.timecodeEnabled, let duration = self.timecodeDuration, self.view.window != nil else { return }
        var responder: UIResponder? = self.view
        while let current = responder, !(current is UIViewController) { responder = current.next }
        guard let host = responder as? UIViewController, host.presentedViewController == nil else { return }

        let ru = self.strings.baseLanguageCode.lowercased().hasPrefix("ru")
        let last = NebulaPlaybackStamp.format(Int(ceil(min(360000.0, duration))) - 1)
        let hint = (ru ? "Секунды или время" : "Seconds or time") + " · 0:00 – " + last
        let alert = UIAlertController(title: self.timecodeButton.accessibilityLabel, message: hint, preferredStyle: .alert)
        alert.addTextField { [weak self] field in
            field.keyboardType = .numbersAndPunctuation
            field.autocorrectionType = .no
            field.placeholder = "0:00"
            field.textAlignment = .center
            field.addTarget(self, action: #selector(ReplyAccessoryPanelNode.timecodeChanged(_:)), for: .editingChanged)
        }
        let insert = UIAlertAction(title: ru ? "Вставить" : "Insert", style: .default) { [weak self, weak alert] _ in
            guard let self, self.view.window != nil, self.timecodeEnabled, let current = self.timecodeDuration,
                  let text = alert?.textFields?.first?.text, let value = NebulaPlaybackStamp.parse(text, duration: current) else { return }
            // Use the ordinary rich/flat composer, preserving the existing reply subject and quote.
            self.interfaceInteraction?.insertText(NSAttributedString(string: " " + NebulaPlaybackStamp.format(value) + " "))
        }
        self.timecodeAction = insert
        insert.isEnabled = false
        alert.addAction(UIAlertAction(title: self.strings.Common_Cancel, style: .cancel))
        alert.addAction(insert)
        alert.preferredAction = insert
        host.present(alert, animated: true)
    }
}
