<p align="center">
  <img src="docs/images/nebulagram.svg" width="100%" alt="NebulaGram · Telegram для Android и iOS">
</p>

<p align="center">
  <a href="https://github.com/BBGGVP5/NebulaGram/releases/latest"><img src="docs/images/download.svg" width="176" alt="Скачать APK или IPA"></a>
  <a href="https://t.me/ngram_official"><img src="docs/images/telegram.svg" width="176" alt="Канал NebulaGram"></a>
  <a href="https://nebulaguard.org/systems/nebulagram/#changes"><img src="docs/images/changes.svg" width="176" alt="Что нового"></a>
</p>

<p align="center">
  <a href="https://github.com/BBGGVP5/NebulaGram/releases/latest"><img src="https://img.shields.io/github/v/release/BBGGVP5/NebulaGram?label=release&amp;labelColor=132644&amp;color=2572e6" alt="NebulaGram · последняя версия"></a>
  <a href="docs/BUILD-ANDROID.md"><img src="https://img.shields.io/badge/Android-7.0%2B-2572e6?labelColor=132644" alt="Android 7.0+"></a>
  <a href="platform/ios/BUILD-IPA.md"><img src="https://img.shields.io/badge/iOS_15%2B-unsigned_IPA-2572e6?labelColor=132644" alt="iOS 15+ · unsigned IPA"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-GPL--2.0%2B-2572e6?labelColor=132644" alt="GPL-2.0-or-later"></a>
</p>

<p align="center"><b>Русский</b> · <a href="README.en.md">English</a></p>

**NebulaGram** — неофициальный клиент Telegram для Android и iOS. Перенесите папки под большой палец, выберите, как открывается чат, и настройте подключение через свой сервер прямо в мессенджере.

## Скачать

| Где найти | Что внутри |
| --- | --- |
| [@ngram_releases](https://t.me/ngram_releases) | APK и список изменений в Telegram |
| [GitHub Releases](https://github.com/BBGGVP5/NebulaGram/releases) | Опубликованные версии и файлы выпусков |
| [Android в Actions](https://github.com/BBGGVP5/NebulaGram/actions/workflows/android-release-apks.yml) · [iOS в Actions](https://github.com/BBGGVP5/NebulaGram/actions/workflows/ios-ipa.yml) | Проверочные сборки. Войдите в GitHub, откройте успешный запуск и скачайте архив из **Artifacts** |

**Android 7.0 и новее.** Для большинства телефонов подойдёт `arm64-v8a`. Если не знаете архитектуру, берите `universal`. NebulaGram устанавливается рядом с Telegram и использует пакет `app.nebulagram.messenger`.

**Подпись Android.** Для установки и обновлений используйте **[GitHub Releases](https://github.com/BBGGVP5/NebulaGram/releases)**. Проверочные APK из Actions подписаны общедоступным тестовым ключом. У релизных APK отдельная подпись. Перед переходом с тестовой сборки сохраните локальные данные и проверьте доступ к аккаунтам. Понадобится переустановка. [Проверить сертификат](docs/BUILD-ANDROID.md#подпись)

**iPhone и iPad с iOS или iPadOS 15 и новее.** Файл IPA, например `NebulaGram-1.0.0-TG-13.5-b204-unsigned.ipa`, нужно подписать перед установкой. [Как устроена сборка iOS](platform/ios/BUILD-IPA.md)

<details>
<summary>Чем отличаются четыре APK</summary>

| Файл | Для каких устройств |
| --- | --- |
| `arm64-v8a` | Большинство современных телефонов и планшетов на ARM |
| `armeabi-v7a` | Устройства с 32-битной системой ARM |
| `x86_64` | Устройства и эмуляторы с 64-битным процессором x86 |
| `universal` | Все эти архитектуры и 32-битная x86. Файл больше, выбрать можно без проверки процессора |

В одном выпуске у всех четырёх APK одинаковые функции. Для [отдельных сборок Android](https://github.com/BBGGVP5/NebulaGram/actions/workflows/android.yml) ищите архив `nebulagram-apk`. Срок хранения файлов в Actions ограничен.

</details>

## Возможности

Откройте **Настройки → Настройки NebulaGram**. Набор параметров зависит от платформы.

- **Чаты.** Переместите папки вниз, оставьте нужные вкладки и выберите, что показывать на счётчиках. Включите маскировку имён, аватарок и превью перед демонстрацией экрана. Открытый чат и уведомления остаются видны.
- **Сообщения.** Выберите толщину обводки и отдельные цвета для входящих и исходящих. Настройте поле ввода, меню сообщения и действие по двойному нажатию.
- **Профили.** Включите баннер из фотографии, выберите форму аватара и ширину кнопок. Настройки стекла влияют на панели, поиск и карточки подарков.
- **Кружки.** На Android с CameraX можно выбрать объектив из доступных на телефоне. Готовое видео тоже можно отправить кружком.
- **Музыка.** Превратите обложку в пластинку и назначьте жесты для смены трека.

[Посмотреть изменения на сайте](https://nebulaguard.org/systems/nebulagram/#changes) · [Отличия от Telegram](docs/USER-CHANGES.md)

### Подключить NebulaLink

1. Откройте **Настройки → Настройки NebulaGram → NebulaLink**.
2. Добавьте подписку или импортируйте конфигурацию своего сервера.
3. Проверьте задержку, выберите сервер и включите подключение.

NebulaLink работает внутри мессенджера. Для подключения нужен свой сервер или подписка провайдера. Проект не предоставляет серверы. Конфигурации хранятся в каталоге приложения. При обновлении подписки клиент обращается к провайдеру, при подключении — к выбранному серверу. На Android используется Xray-core.

## Сообщество

[Новости](https://t.me/ngram_official) · [Канал релизов](https://t.me/ngram_releases) · [Сообщить об ошибке](https://github.com/BBGGVP5/NebulaGram/issues/new)

В отчёте укажите версию сборки, устройство, версию ОС и шаги, после которых возникает проблема. Если дело в оформлении, приложите скриншот и название темы. Скройте переписку, номера телефонов, ключи и ссылки на подписки.

## Сборка и лицензия

[Сборка Android](docs/BUILD-ANDROID.md) · [Сборка iOS](platform/ios/BUILD-IPA.md) · [Шаблон выпуска](docs/releases/TEMPLATE.md) · [Участники](https://github.com/BBGGVP5/NebulaGram/graphs/contributors)

Проект [BBGGVP5](https://github.com/BBGGVP5) основан на исходниках [Telegram для Android](https://github.com/DrKLO/Telegram) и [Telegram для iOS](https://github.com/TelegramMessenger/Telegram-iOS). NebulaGram не связан с Telegram Messenger и использует собственные название и логотип.

Код NebulaGram распространяется под [GNU GPL v2 или более поздней версии](LICENSE). Авторство и условия для сторонних компонентов указаны в [NOTICE.md](NOTICE.md).
