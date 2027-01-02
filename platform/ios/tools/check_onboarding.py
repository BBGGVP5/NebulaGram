"""Integration guards for real patched sources. Not a native build/device test."""
from pathlib import Path
import re
import subprocess


def function(source, name):
    match = re.search(r'\bfunc ' + re.escape(name) + r'\(', source)
    assert match, name
    start = source.index('{', match.start())
    depth = 1
    end = start + 1
    while depth and end < len(source):
        depth += (source[end] == '{') - (source[end] == '}')
        end += 1
    assert depth == 0
    return source[match.start():end]


def check(temp, vendor, revision, swift=False):
    folder = 'submodules/AuthorizationUI/Sources/'
    def original(name):
        return subprocess.check_output(['git', '-C', str(vendor), 'show', revision + ':' + folder + name], text=True, encoding='utf-8')
    def patched(name): return (temp / folder / name).read_text(encoding='utf-8')
    name = 'AuthorizationSequenceSplashController.swift'
    welcome = patched(name)
    assert 'NebulaWelcomeController(' in welcome
    assert 'NebulaLinkController(' in welcome
    assert function(welcome, 'pressNext') == function(original(name), 'pressNext')
    activation = function(welcome, 'activateLocalization')
    assert 'downloadAndApplyLocalization(' in activation
    assert 'timeout(' in activation and 'alternate: .complete()' in activation
    error = activation.split('.start(error:', 1)[1].split('completed:', 1)[0]
    assert 'controller.isEnabled = true' in error and 'pressNext(strings: nil)' in error
    for step in ['Phone', 'Code', 'Password']:
        name = f'AuthorizationSequence{step}EntryControllerNode.swift'
        old, new = original(name), patched(name)
        assert 'private let nebulaStyleEnabled = NebulaSettingsStore.shared.loginStyle' in new
        assert 'AuthorizationLayoutItem(node: self.nebulaStyleEnabled ? self.nebulaArtwork : self.animationNode,' in new
        assert 'self.nebulaBackdrop.isHidden = !self.nebulaStyleEnabled' in new
        # 13.2 decides the illustration's visibility after the fit check (items.first); NebulaGram gates it by style.
        assert 'if self.nebulaStyleEnabled {' in new, step
        assert 'self.nebulaArtwork.isHidden = items.first?.node !== self.nebulaArtwork' in new, step
        assert 'let animationShown = items.first?.node === self.animationNode' in new, step
        assert 'self.animationNode.visibility = animationShown' in new, step
        assert 'transition.updateFrame(node: self.nebulaBackdrop' in new
        assert 'self.nebulaBackdrop.setFieldFrame(' in new
        assert 'self.nebulaArtwork.isHidden = true' in new  # compact/keyboard constraints retained
        for handler in ['activateInput', 'animateError']:
            assert function(old, handler) == function(new, handler), (step, handler)
        # Native code delivery, recovery, password input, errors and accessibility remain native.
        for identifier in re.findall(r'"Auth\.[^"]+"', old): assert identifier in new
        for handler in ['textField', 'textDidChange', 'passwordIsInvalid', 'resetPressed', 'forgotPressed']:
            if re.search(r'\bfunc ' + handler + r'\(', old):
                assert function(old, handler) == function(new, handler), (step, handler)
    code = patched('AuthorizationSequenceCodeEntryControllerNode.swift')
    password = patched('AuthorizationSequencePasswordEntryControllerNode.swift')
    # The standard sign-in still uses the line. A frosted field already has its own edge.
    assert 'self.codeSeparatorNode.isHidden = self.nebulaStyleEnabled' in password
    assert 'self.codeField.textField.isSecureTextEntry = true' in password
    assert 'self.codeField.textField.accessibilityLabel = self.strings.Login_VoiceOver_Password' in password
    assert 'self.textSeparatorNode.isHidden = self.nebulaStyleEnabled' in code
    assert 'self.textSeparatorNode.isHidden = false' not in code
    for label in ['Login_EnterWordTitle', 'Login_EnterPhraseTitle', 'Login_EnterCodeTelegramTitle', 'Login_EnterCodeSMSTitle']:
        assert label in code
    presentation = patched('NebulaAuthPresentation.swift')
    assert 'isUserInteractionEnabled = false' in presentation
    assert 'reduceTransparencyStatusDidChangeNotification' in presentation
    assert 'CGPoint(x: 148, y: 52)' in presentation
    welcome_ui = patched('NebulaWelcomeController.swift')
    assert 'scroll.contentSize' in welcome_ui and 'view.safeAreaInsets.bottom' in welcome_ui
    assert 'isReduceMotionEnabled' in welcome_ui
    assert 'languageChanged?(selectedLanguage)' in welcome_ui
    assert 'UserDefaults.standard.set(code, forKey: Self.languageKey)' in welcome_ui
    assert 'UserDefaults.standard.string(forKey: NebulaWelcomeController.languageKey)' in welcome_ui
    assert 'UISwipeGestureRecognizer(target: self' in welcome_ui
    assert 'previousButton' in welcome_ui and 'requestLanguagePicker?()' in welcome_ui
    assert 'self.controller.requestLanguagePicker' in patched('AuthorizationSequenceSplashController.swift')
    assert 'NebulaWelcomeLanguageController(selected:' in patched('AuthorizationSequenceSplashController.swift')
    # A direct login and the optional connection setup are separate actions.
    assert 'self.controller.configureLink' in welcome and 'self?.openNebulaLink()' in welcome
    start = welcome.split('self.startButton.pressed =', 1)[1].split('self.controller.languageChanged', 1)[0]
    assert 'self.activateLocalization(self.controller.selectedLanguage)' in start
    assert 'openNebulaLink' not in start
    assert 'CADisplayLink' not in welcome_ui and 'Timer(' not in presentation
    assert 'self.codeInputView.isHidden ? self.textField.frame.insetBy(dx: -20, dy: -5) : .zero' in code
    phone = patched('AuthorizationSequencePhoneEntryControllerNode.swift')
    assert 'self.phoneBackground.image = nebulaFields ? nil : phoneInputBackground' in phone
    assert 'aboveSubview: self.nebulaBackdrop.view' in phone
    assert 'self.codeField.frame.insetBy(dx: -16, dy: -5)' in password
    if swift:
        layout = welcome_ui[welcome_ui.index('struct NebulaWelcomeLayout'):welcome_ui.index('final class NebulaWelcomeController')]
        copy = presentation[presentation.index('struct NebulaAuthCopy'):presentation.index('enum NebulaAuthTypography')]
        fixture = temp / 'welcome-layout.swift'
        fixture.write_text('''import Foundation
import CoreGraphics
''' + layout + copy + '''
for language in ["ru", "en"] {
    let copy = NebulaAuthCopy(language)
    precondition(copy.tourTitle(0) == "NebulaGram" && copy.tourTitle(4) == "NebulaLink")
    for page in 0..<NebulaAuthCopy.pageCount {
        precondition(!copy.tourTitle(page).isEmpty && !copy.tourSubtitle(page).isEmpty)
    }
}
let screens: [[CGFloat]] = [
    [320, 568, 20, 0, 0, 0], [375, 667, 20, 0, 0, 0], [393, 852, 59, 34, 0, 0],
    [430, 932, 59, 34, 0, 0], [844, 390, 0, 21, 47, 47], [667, 375, 0, 0, 0, 0],
    [768, 1024, 24, 20, 0, 0], [1194, 834, 24, 20, 0, 0], [375, 760, 40, 20, 20, 0]
]
for s in screens {
    for rtl in [true, false] {
        let v = NebulaWelcomeLayout(width: s[0], height: s[1], topInset: s[2], bottomInset: s[3],
                                    left: s[4], right: s[5], rtl: rtl)
        precondition(v.columnX >= s[4] && v.columnX + v.width <= s[0] - s[5])
        precondition(v.primaryY + 100 <= s[1] - s[3])
        precondition(v.viewportY >= s[2] + 44 && v.viewportY + v.viewportHeight <= v.primaryY - 44)
        if v.split {
            precondition(abs(v.artX - v.columnX) >= v.width + 24)
            precondition((v.artX > v.columnX) == rtl)
        }
        for height: CGFloat in [96, 123, 216, 520, 800] {
            let stack = v.stack(textHeight: height)
            precondition(stack.titleY + height <= stack.contentHeight)
            precondition(v.split || stack.artY + stack.artHeight < stack.titleY)
            if height <= 123 { precondition(stack.contentHeight == v.viewportHeight) }
            if height > v.viewportHeight { precondition(stack.contentHeight > v.viewportHeight) }
        }
    }
}
print("OK: 90 welcome layouts, RU/EN copy, compact, large text, split and RTL")
''', encoding='utf-8')
        subprocess.run(['swift', str(fixture)], check=True)
    service = (temp / 'submodules/NebulaLinkUI/Sources/NebulaLinkService.swift').read_text(encoding='utf-8')
    for required in ['NebulalinkCall(method, json)', 'updateProxySettingsInteractively', '127.0.0.1',
                     'kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly', 'current.activeServer == owned',
                     'enqueueRoute', 'isExcludedFromBackup = true']:
        assert required in service, required
    assert 'NEPacketTunnelProvider' not in service
    assert 'self.connectionID == id' in service and 'self.connectionQueue.async' in service
    stop = service.split('if method == "tunnel.stop" {', 1)[1].split('return', 1)[0]
    assert stop.index('set(false, forKey: "nebula.link.wanted")') < stop.index('queue.async')
    assert 'self.restoreProxy' in stop
    ui = (temp / 'submodules/NebulaLinkUI/Sources/NebulaLinkController.swift').read_text(encoding='utf-8')
    assert 'NebulaLink.SignIn' in ui and 'isModalInPresentation = true' not in ui
    assert 'pendingRequest === deadline' in ui and 'guard !servers.isEmpty || autoEnabled' in ui
    assert 'if indexPath.section == 4 { finish(); return }' in ui
    assert 'navigationItem.leftBarButtonItem?.isEnabled = false' not in ui
    for command in ['onboarding.import', 'servers.list', 'server.select', 'tunnel.start', 'tunnel.stop', 'probe.url', 'subscription.refreshAll']:
        assert '"' + command + '"' in ui
    for command in ['auto.status', 'auto.set', 'auto.check']:
        assert '"' + command + '"' in ui, command
    routing_ui = (temp / 'submodules/NebulaLinkUI/Sources/NebulaRoutingController.swift').read_text(encoding='utf-8')
    for command in ['routing.get', 'routing.set', 'routing.preset']:
        assert '"' + command + '"' in routing_ui, command
    assert 'telegram_follows_rules' in routing_ui and 'NebulaRoutingController(russian: ru)' in ui
    assert 'String(describing: error)' not in service + ui
    shared = (temp / 'submodules/TelegramUI/Sources/SharedAccountContext.swift').read_text(encoding='utf-8')
    assert 'NebulaLinkService.shared.configure(accountManager: accountManager)' in shared
    print('OK: Nebula onboarding, native auth handlers, proxy lifecycle and privacy integration guards')
