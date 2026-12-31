<p align="center">
  <img src="docs/images/nebulagram.svg" width="100%" alt="NebulaGram · Telegram for Android and iOS">
</p>

<p align="center">
  <a href="https://github.com/BBGGVP5/NebulaGram/releases/latest"><img src="docs/images/download.svg" width="176" alt="Download APK or IPA"></a>
  <a href="https://t.me/ngram_official"><img src="docs/images/telegram.svg" width="176" alt="NebulaGram on Telegram"></a>
  <a href="https://nebulaguard.org/systems/nebulagram/#changes"><img src="docs/images/changes-en.svg" width="176" alt="What’s new"></a>
</p>

<p align="center">
  <a href="https://github.com/BBGGVP5/NebulaGram/releases/latest"><img src="https://img.shields.io/github/v/release/BBGGVP5/NebulaGram?label=release&amp;labelColor=132644&amp;color=2572e6" alt="NebulaGram release"></a>
  <a href="docs/BUILD-ANDROID.md"><img src="https://img.shields.io/badge/Android-7.0%2B-2572e6?labelColor=132644" alt="Android 7.0+"></a>
  <a href="platform/ios/BUILD-IPA.md"><img src="https://img.shields.io/badge/iOS_15%2B-unsigned_IPA-2572e6?labelColor=132644" alt="iOS 15+ · unsigned IPA"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-GPL--2.0%2B-2572e6?labelColor=132644" alt="GPL-2.0-or-later"></a>
</p>

<p align="center"><a href="README.md">Русский</a> · <b>English</b></p>

**NebulaGram** is an unofficial Telegram client for Android and iOS. Move folders within thumb’s reach, choose how chats open and connect through your own server from inside the app.

## Download

| Source | What you’ll find |
| --- | --- |
| [@ngram_releases](https://t.me/ngram_releases) | Android packages and release notes on Telegram |
| [GitHub Releases](https://github.com/BBGGVP5/NebulaGram/releases) | Published versions and release files |
| [Android builds](https://github.com/BBGGVP5/NebulaGram/actions/workflows/android-release-apks.yml) · [iOS builds](https://github.com/BBGGVP5/NebulaGram/actions/workflows/ios-ipa.yml) | Test builds. Sign in to GitHub, open a successful run and download the archive under **Artifacts** |

**Android 7.0 or later.** Choose `arm64-v8a` for most recent phones or `universal` if you’re unsure. NebulaGram installs alongside Telegram under the package name `app.nebulagram.messenger`.

**Android signing.** Install and update from **[GitHub Releases](https://github.com/BBGGVP5/NebulaGram/releases)**. Test APKs from Actions use a public test key. Release builds have a dedicated signing certificate. Switching from a test build requires a reinstall. Save local data and check access to your accounts before uninstalling. [Certificate fingerprint](docs/BUILD-ANDROID.md#подпись)

**iPhone and iPad running iOS or iPadOS 15 or later.** Sign `NebulaGram-unsigned.ipa` before installing it on your device. [iOS build guide](platform/ios/BUILD-IPA.md)

<details>
<summary>Which Android package should I download?</summary>

| Package | Device |
| --- | --- |
| `arm64-v8a` | Most modern ARM phones and tablets |
| `armeabi-v7a` | 32-bit ARM devices |
| `x86_64` | 64-bit x86 devices and emulators |
| `universal` | All of the above plus 32-bit x86. Larger download, no need to check your CPU |

All four APKs in a release have the same features. For [individual Android builds](https://github.com/BBGGVP5/NebulaGram/actions/workflows/android.yml), look for the `nebulagram-apk` artifact. GitHub Actions artifacts expire.

</details>

## Features

Open **Settings → NebulaGram Settings**. Available controls vary by platform.

- **Chats.** Move folders to the bottom, reorder tabs and choose which counters to show. Hide names, avatars and message previews in the chat list before sharing your screen. Open conversations and notifications remain visible.
- **Messages.** Pick the outline width and separate colors for incoming and outgoing bubbles. Customize the composer, message menu and double-tap action.
- **Profiles.** Use a photo as a banner, choose an avatar shape and adjust the width of action buttons. Glass effects extend to search, navigation and gift cards.
- **Video messages.** Pick a lens on supported Android devices with CameraX, or send an existing clip as a round video message.
- **Music.** Turn the cover into a vinyl record and choose gestures for switching tracks.

[What’s new](https://nebulaguard.org/systems/nebulagram/#changes) · [Differences from Telegram (Russian)](docs/USER-CHANGES.md)

### Connect with NebulaLink

1. Open **Settings → NebulaGram Settings → NebulaLink**.
2. Add a subscription or import a server configuration.
3. Check latency, choose a server and connect.

NebulaLink runs inside the messenger. Bring your own server or provider subscription. The project does not supply servers. The app stores configurations locally, contacts your provider when refreshing a subscription and connects to the server you select. Android uses Xray-core.

## Community

[News](https://t.me/ngram_official) · [Release channel](https://t.me/ngram_releases) · [Report a bug](https://github.com/BBGGVP5/NebulaGram/issues/new)

Include the build number, device, OS version and steps to reproduce. For visual issues, include a screenshot and the theme name. Redact private messages, phone numbers, keys and subscription URLs.

## Building and licensing

[Build for Android](docs/BUILD-ANDROID.md) · [Build for iOS](platform/ios/BUILD-IPA.md) · [Release template](docs/releases/TEMPLATE.md) · [Contributors](https://github.com/BBGGVP5/NebulaGram/graphs/contributors)

[BBGGVP5](https://github.com/BBGGVP5) maintains NebulaGram using the [Android](https://github.com/DrKLO/Telegram) and [iOS](https://github.com/TelegramMessenger/Telegram-iOS) Telegram sources. NebulaGram is independent of Telegram Messenger and uses its own name and logo.

NebulaGram’s own code is licensed under the [GNU GPL v2 or later](LICENSE). See [NOTICE.md](NOTICE.md) for attribution and third-party terms.
