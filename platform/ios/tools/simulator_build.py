"""Build the full x86_64 iOS Simulator client from a fresh verified checkout."""
import argparse
import hashlib
import importlib.util
import json
from pathlib import Path
import plistlib
import tempfile
import zipfile

spec = importlib.util.spec_from_file_location('ipa_build', Path(__file__).with_name('ipa-build.py'))
ipa = importlib.util.module_from_spec(spec)
spec.loader.exec_module(ipa)
native = ipa.native


def preflight():
    native.select_xcode('27.1')
    sdk = native.output('xcrun', '--sdk', 'iphonesimulator', '--show-sdk-path')
    with tempfile.TemporaryDirectory() as work:
        source = Path(work) / 'Probe.swift'
        source.write_text('import UIKit\nprint(UIView.self)\n', encoding='utf-8')
        native.run('xcrun', '--sdk', 'iphonesimulator', 'swiftc', '-sdk', sdk, '-target',
                   'x86_64-apple-ios15.0-simulator', source, '-o', Path(work) / 'Probe')
        native.run('file', Path(work) / 'Probe')


def prepare_simulator(tree):
    info = tree / 'submodules/NebulaLinkCore/NebulaLink.xcframework/Info.plist'
    slices = plistlib.loads(info.read_bytes())['AvailableLibraries']
    if not any(lib.get('SupportedPlatformVariant') == 'simulator' and lib['SupportedPlatform'] == 'ios'
               and 'x86_64' in lib['SupportedArchitectures'] for lib in slices):
        raise ValueError('Missing x86_64 simulator slice in NebulaLink')
    # Includes explicit Void tasks to avoid the optional async completion
    # context mismatch on Intel Simulator after authorization.
    patch = native.ROOT / 'platform/ios/build-patches/simulator-x86_64.patch'
    native.run('git', '-C', tree, 'apply', '--check', patch)
    native.run('git', '-C', tree, 'apply', patch)


def configure(command):
    command.set_configuration('release_sim_arm64')
    i = command.configuration_args.index('--ios_multi_cpus=sim_arm64')
    command.configuration_args[i] = '--ios_multi_cpus=x86_64'
    command.common_build_args += [
        '--features=dead_strip', '--features=swift.opt_uses_osize',
        # WebRTC selects these implementations at runtime. Keep the rest of the
        # x86_64 app on the baseline instruction set, including the dispatcher.
        '--per_file_copt=third-party/webrtc/webrtc/.*_avx2[.]cc$@-mavx2,-mfma',
    ]


def package(archive, destination, bundle_id, build_number, versions):
    with zipfile.ZipFile(archive) as z:
        plists = [n for n in z.namelist() if n.startswith('Payload/') and n.endswith('.app/Info.plist') and n.count('/') == 2]
        if len(plists) != 1 or z.testzip() is not None:
            raise ValueError('Invalid application archive')
        info = plistlib.loads(z.read(plists[0]))
        if info['CFBundleIdentifier'] != bundle_id or info.get('CFBundleSupportedPlatforms') != ['iPhoneSimulator']:
            raise ValueError('Not a NebulaGram simulator bundle')
        if any(n.endswith('.mobileprovision') for n in z.namelist()):
            raise ValueError('Unexpected device provisioning profile')
    with tempfile.TemporaryDirectory() as work:
        native.run('ditto', '-x', '-k', archive, work)
        app = Path(work) / Path(plists[0]).parent
        exe = app / info['CFBundleExecutable']
        native.run('lipo', '-verify_arch', 'x86_64', exe)
        output = native.output('xcrun', 'vtool', '-show-build', exe)
        if 'IOSSIMULATOR' not in output:
            raise ValueError('Executable does not target iOS Simulator')
        native.run('codesign', '--force', '--deep', '--sign', '-', app)
        native.run('codesign', '--verify', '--deep', app)
        destination.mkdir(parents=True)
        result = destination / ipa.output_filename(versions, build_number, simulator=True)
        native.run('ditto', '-c', '-k', '--keepParent', app, result)
        report = dict(filename=result.name, source_revision=native.output('git', '-C', native.ROOT, 'rev-parse', 'HEAD'),
                      upstream_revision=native.pin(), bundle_id=bundle_id, build_number=build_number,
                      target=ipa.TARGET, platform='iOS Simulator', arch='x86_64', versions=versions,
                      sha256=hashlib.sha256(result.read_bytes()).hexdigest())
        (destination / 'build-result.json').write_text(json.dumps(report, indent=2) + '\n', encoding='utf-8')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--preflight', action='store_true')
    parser.add_argument('--tree', type=Path)
    parser.add_argument('--output', type=Path)
    parser.add_argument('--build-number', default='1')
    args = parser.parse_args()
    if args.preflight:
        preflight()
    elif args.tree and args.output:
        ipa.build(args.tree, args.output, 3, 'app.nebulagram', args.build_number, simulator=True)
    else:
        parser.error('Expected --preflight or both --tree and --output')
