# Реестр хуков — android

### 0428 — повторное связывание домашних виджетов

`0428-home-screen-widget-account.patch` применяется после `0427-home-screen-widgets.patch`.

- `ChatsWidgetProvider.java` (+15 / −38) и `ContactsWidgetProvider.java` (+16 / −39), `updateWidget` и `onDeleted`: привязка адаптера к текущему локальному аккаунту, нейтральная подложка и отмена старых касаний до чтения списка. Без настроек предлагается штатный выбор, а не текущий активный аккаунт.
- `ChatsWidgetService.java` и `ContactsWidgetService.java` (по +35 / −23), фабрики `onCreate`, `getCount`, `getViewAt` и `onDataSetChanged`: проверка поколения до и после чтения данных, правильный аккаунт для аватара. При смене владельца, выходе или недоступной конфигурации старые строки не выдаются. Механизм входа и содержимое базы не меняются.

### 0163 — читаемый ИИ-редактор и собственная геометрия заголовка

- `BottomSheet.java`, `onCreate`: перед стеклянной обёрткой проверяется `useNebulaSheetGlass()`; по умолчанию возвращает `true`, поэтому настройки остальных панелей сохраняются.
- `AIEditorAlert.java`, конструктор и переопределение `useNebulaSheetGlass()`: редактор использует непрозрачный фон из активной темы Telegram и такой же фон шапки; заголовок резервирует 62dp для кнопки закрытия. Запросы, стили, применение и отправка текста не меняются.
- `ActionBar.java`, `nebulaCenterTitle`: шапки без родительского фрагмента сохраняют собственное позиционирование. Настройка центрирования главной страницы больше не сдвигает текст заголовка внутри скользящей шапки редактора.
- Проверки: `check-editor-surface.py` исполняет реальные методы выбора поверхности и положения заголовка; `check-style-layout.py` различает шапку панели и фрагмента настроек.

### 15 октября: отключённое преломление

`0211-disabled-refraction-lifecycle.patch` — `Components/blur3/LiquidGlassEffect.java`, `setEnabled` / `update`: не восстанавливает RenderEffect во время отключённого режима и откладывает его создание до включения. Сохраняет актуальные uniforms и кэш неизменных параметров. `check-render-hot-path.py` воспроизводит исходный баг и проверяет 10 000 обновлений без создания GPU-эффектов, затем восстановление последнего состояния.

Каждый патч в `patches/android/` описан здесь.
Патч без записи не принимается: см. docs/UPSTREAM.md, раздел 4.

Текущий апстрим: `DrKLO/Telegram` 13.2.2 (7303), `21f7d109da6ab3506c9e9577f98c6a38771ab335`. Таблица ниже хранит историю хуков, включая первоначальную базу 12.10.1.

| Патч | Файл апстрима | Якорь | Назначение | Добавлено / удалено |
|---|---|---|---|---|
| `0427-home-screen-widgets.patch` | `ChatsWidgetService.java` | `ChatsRemoteViewsFactory.getViewAt` | Цвет подписи, тихая и обычная метки, разделитель последней строки; размеры и действие задают штатные RemoteViews | +8 / −8 |
| `0427-home-screen-widgets.patch` | `ContactsWidgetService.java` | `ContactsRemoteViewsFactory.getViewAt` | Центрирование состояний настройки и выхода в строке высотой 86 dp | +2 / −2 |
| `0001-gradle-link-nebulalink-core.patch` | `TMessagesProj/build.gradle` | dependencies | Подключает Go-ядро | +9 / −0 |
| `0002-application-loader-start-core.patch` | `ApplicationLoader.java` | onCreate | Инициализирует NebulaLink | +2 / −0 |
| `0003-standalone-abi-splits.patch` | `TMessagesProj_AppStandalone/build.gradle` | перед defaultConfig.versionCode | Сохраняет подписанный sideload-пакет, собирает единый APK для всех ABI и держит снятие ресурсов в паре с минификацией | +17 / −0 |
| `0004-launch-show-welcome.patch` | `LaunchActivity.java` | перед return new IntroActivity() | Показывает приветствие NebulaGram | +3 / −0 |
| `0005-hide-managed-proxy.patch` | `ProxyListActivity.java` | updateRows; ListAdapter | Скрывает служебный прокси и его настройки при активном туннеле | +30 / −2 |
| `0006-login-typography.patch` | `LoginActivity.java; OutlineTextContainerView.java; CodeFieldContainer.java` | создание экранов и нижней кнопки | Оформляет номер, код и пароль поверх нативной логики Telegram | +50 / −15 |
| `0007-settings-nebulagram-entry.patch` | `ProfileActivity.java` | строки рядом с languageRow | Вход в NebulaGram из прежних настроек | +11 / −2 |
| `0008-dialogs-bottom-bar.patch` | `MainTabsActivity.java; DialogsActivity.java` | onResume; `canParentTabsSlide`; checkUi_callTabVisible; checkUi_tabsPosition; checkUi_fadeView; checkUi_menuItems | Настраивает штатные вкладки, запуск свайпа на списке чатов, вход в боковую панель и отступы | +27 / −6 |
| `0009-call-permission-prompt.patch` | `DialogsActivity.java` | после успешного startActivity в запросах разрешения | Запоминает переход в настройки полноэкранных звонков Android и экрана блокировки MIUI | +3 / −0 |
| `0010-main-settings-nebulagram-entry.patch` | `SettingsActivity.java` | fillItems; onClick | Первый пункт «Настройки NebulaGram» в новой вкладке настроек | +4 / −0 |
| `0011-chat-chrome.patch` | `ChatActivity.java; ChatActivityEnterView.java; ChatInputViewsContainer.java; ChatAvatarContainer.java; ActionBar.java` | создание/измерение поля ввода; фон action bar; размещение аватара и заголовка | Добавляет переключаемые iOS-панель сообщения и центрированную шапку чата на штатном Liquid Glass | +159 / −3 |
| `0026-ios-chat-chrome-repair.patch` | `ChatActivity.java; ChatActivityEnterView.java; ChatAvatarContainer.java; ActionBar.java` | `headerItem`; `onLayout`; `setNebulaCenteredTitle`; `setNebulaFloatingChatHeader` | Переносит знак «Избранного» в правое меню, не даёт iOS-шапке дублировать его рядом с заголовком и раскладывает «Отправить как» рядом с полем | +26 / −6 |
| `0013-info-pages.patch` | `ProfileActivity.java; ChatEditActivity.java; ChatUsersActivity.java; ThemeActivity.java; SharedMediaLayout.java; SectionsScrollView.java; ProfileActionsView.java` | создание секций и карточек действий | Обновляет экраны информации и редактирования чата без замены адаптеров и обработчиков; под своими карточками `SectionsScrollView` закрашивает фон страницы целиком | +76 / −24 |
| `0014-main-tabs-swipe.patch` | `MainTabsActivity.java` | `canScrollForward`; `canScrollBackward` | Не даёт жесту открыть отключённую вкладку нижней панели | +5 / −2 |
| `0034-profile-row.patch` | `SettingsActivity.java` | `fillItems`; обработчик `0x4e43` | Добавляет вход в профиль при скрытой вкладке; иконка `settings_account` на бирюзово-зелёном градиенте как в Cherrygram | +15 / −0 |
| `0040-chat-reference-layout.patch` | `ActionBar.java; ChatAvatarContainer.java; ChatActivityEnterView.java; ChatInputViewsContainer.java; ChatActivityChannelButtonsLayout.java; ChatActivity.java` | измерение шапки; `dispatchDraw`; создание скрепки; `onLayout`; `updateColors`; `updateBottomOverlay` | Центрирует динамическую плашку и отделяет аватар; разделяет панель ввода, сохраняет скрепку, AI и разворачивание, возвращает акцентную отправку с анимацией Telegram; размещает пересылку и действия канала | +108 / −50 |
| `0041-chat-rendering-fixes.patch` | `ChatActivity.java; ChatAvatarContainer.java; ChatActivityEnterView.java; ChatAttachAlertPhotoLayout.java` | создание фонов; onMeasure/onLayout; checkActionBar; адаптер и декорация галереи | Независимые RenderNode-фоны, измерение текста по ширине капсулы, компактное меню бота и полное скрытие плитки камеры | +94 / −52 |
| `0042-header-profile-folder-colors.patch` | `ActionBar.java; SimpleTextView.java; ChatAvatarContainer.java; ChatActivity.java; DialogsActivity.java; DialogStoriesCell.java; ProfileActivity.java` | измерение/рисование; ThemeDelegate; завершение свайпа; фон профиля | Центрирует премиум-эмодзи, сохраняет скрытие меню, исправляет контраст, выводит названия папок штатным текстом и продлевает баннер под действия | +45 / −18 |
| `0043-package-selected-abis.patch` | `TMessagesProj_AppStandalone/build.gradle` | afat.ndk.abiFilters | Применяет общий список архитектур и к нативным библиотекам из AAR-зависимостей при упаковке APK | +3 / −1 |
| `0044-tab-avatar-alignment.patch` | `GlassTabView.java` | createAvatar; nebulaApplyLabel | Применяет положение значка без подписи к видимой аватарке вкладки, включая превью навигации | +2 / −2 |
| `0045-navigation-settings.patch` | 7 файлов навигации и настроек | MainTabsLayout, MainTabsActivity, ViewPagerFixed, ViewPagerActivity, DialogsActivity, SettingsActivity, GlassTabView | Компактная панель, жест от левого края, нативные меню удержания, группы настроек и скрытый номер | +147 / −72 |
| `0046-theme-header-followup.patch` | DialogStoriesCell, ActionBar, ChatAvatarContainer, ChatActivity | Заголовки папок и топиков | Плавная смена папок, исчезновение статуса, общая геометрия и настройки пилюли, шапка топиков | +12 / −10 |
| `0047-ios-icons-subtitle.patch` | ApplicationLoader, LaunchActivity, BackDrawable, GlassTabView, ChatActivityEnterViewAnimatedIconView, ChatAvatarContainer | Загрузка иконок и вторичная строка шапки | Переключаемые контурные значки, стрелка iOS, компактный приглушённый статус | +49 / −2 |
| `0048-message-panel-spacing.patch` | ChatMessageCell, ChatActivityTopPanelLayout | getExtraTextX; checkBoundsAndClipping | Отступы текста внутри сообщений и скругление верхней панели темы | +4 / −4 |
| `0429-nebulalink-widget.patch` | `AndroidManifest.xml` | перед `ChatsWidgetProvider` | Отдельный неэкспортируемый провайдер NebulaLink для домашнего экрана. Без периодического обновления, настроек учётной записи или сетевых данных. | +10 / −0 |
| `0429-nebulalink-widget.patch` | `LaunchActivity.java` | `handleIntent` перед открытием ссылок настроек | Переход на штатный экран NebulaLink после блокировки и инициализации; без переключения профиля, подключения и повторов из истории. | +5 / −0 |

Java-файлы находятся в `TMessagesProj/src/main/java/org/telegram/ui/`,
кроме `ApplicationLoader.java` — он находится в `org/telegram/messenger/`.

**Самые уязвимые патчи — 0011 и 0013.** `ChatActivity` и `ProfileActivity`
крупные и часто меняются в апстриме. Ночная проверка поймает поломку в день
выхода новой версии; при обновлении надо перенести только вызовы оформителя,
ориентируясь на соседние штатные блоки, а не копировать в них собственную
логику Telegram.

Логика новых экранов остаётся в оверлее. Патч навигации управляет штатными
вкладками Telegram: в DialogsActivity больше не вставляется вторая панель.
Боковая панель включается в «Настройки → Настройки NebulaGram → Навигация» и открывается
кнопкой меню на основном экране чатов. Скрытие нижней панели включает боковую,
чтобы сохранить доступ к настройкам. Отключение боковой панели возвращает все
нижние вкладки. Когда нижняя панель включена, горизонтальный жест на списке
чатов открывает только соседнюю включённую вкладку; поиск, шторки и режим
редактирования папок его блокируют. Изменения применяются при возврате в чаты.

Строка NebulaLink находится в «Настройки → Настройки NebulaGram» и подписана
фактически подключённым сервером из `tunnel.status`, с зелёным акцентом подключения.
В настройках прокси перехода в NebulaLink нет. При активном туннеле вместо
служебного адреса и переключателей показано пояснение, где управлять подключением.
При отключении служебный SOCKS-прокси удаляется перед обновлением списка.
Выбранный для следующего подключения сервер и действующий сервер различаются.

Патч разрешений сохраняет существующие флаги только после успешного открытия
системных настроек. Проверка разрешения Android сохраняется. См.
[Android 14: full-screen intents](https://developer.android.com/about/versions/14/behavior-changes-14#secure-fsi).

Про экраны входа отдельно. `PhoneView` и `LoginActivitySmsView` остаются
внутренними классами `LoginActivity`, поэтому оформление получает уже
собранные поля, OTP, пароль, кнопку и клавиатуру. Оно меняет только вёрстку:
все слушатели, SMS-retriever, автозаполнение, повторная отправка, восстановление
пароля и завершение авторизации остаются в Telegram. Хук включается лишь для
обычного входа и поддерживаемых шагов; остальные сценарии используют штатный
экран. Если апстрим перестроит разметку, это ограничит внешний вид, а не
доступ к авторизации.

Панель сообщения не подменяет `ChatActivityEnterView`: новая отрисовка
создаёт независимые штатные размытые фоны для скрепки, поля ввода и правой
кнопки. Каждый фон получает собственный RenderNode через фабрику Telegram;
его границы и прозрачность сохраняются до воспроизведения кадра.
AI, разворачивание и закрытие пересылки получают отдельные малые круги,
которые следуют видимости и анимациям исходных кнопок. При наборе текста
скрепка остаётся слева, а штатная анимация меняет микрофон на акцентную
отправку с самолётиком. Короткое нажатие на микрофон всё ещё переключает видео,
а удержание, отмена и блокировка записи остаются в исходном обработчике.
Стиль пропускает запись, редактирование и расширенный редактор;
переключатель в «Настройках NebulaGram» возвращает стандартный вид.

Шапка чата не рисует непрозрачный прямоугольник поверх Telegram. Включённый
стиль меняет размещение штатного `ChatAvatarContainer`: заголовок остаётся по
центру внутри настоящей стеклянной капсулы Telegram, а аватар — отдельной
кнопкой справа. На выключенном стиле исходные размеры и отступы контейнера
восстанавливаются.

Карточки информации также используют исходные списки, действия, роли,
переходы к медиа и проверки прав. В оверлее находятся только фон, заголовок
и акценты; на экранах чата и настроек можно вернуть стандартный вид отдельными
переключателями.

Оформление строки NebulaLink и её подписка на состояние остаются в оверлее
`NebulaLinkRow`; добавление пунктов внутри «Настроек NebulaGram» не требует
дополнительных изменений в Telegram.

Про приветствие: вставка проверяет `NebulaIntroFragment.shouldShow()`, поэтому
после первого прохода управление возвращается штатному интро Telegram, и наш
код перестаёт участвовать в этом пути вообще.

Про третий патч: приложение выпускается одним APK. На обычный push он
содержит arm64-v8a, при ручном запуске — все четыре ABI в универсальном файле.
Один список `NEBULA_ABIS` задаёт архитектуры Telegram и ядра NebulaLink. Патч только сохраняет
идентификатор NebulaGram и настраиваемую минификацию для подписанного
`standalone`-варианта; существующие `applicationVariants.all` апстрима не
меняются.

## Чего здесь намеренно нет

* **Сеть.** Прокси включается через `ConnectionsManager.setProxySettings` и
  `SharedConfig.ProxyInfo` — публичный путь, которым пользуется штатный экран
  прокси. Патчей в `ConnectionsManager` или tgnet нет и не будет.
* **Звонки.** `VoIPService` сам читает настройку `proxy_enabled_calls`, поэтому
  «звонки через NebulaLink» — это запись в SharedPreferences, а не правка кода.
* **Экраны.** Наши фрагменты живут в оверлее (`app.nebulagram.*`) и не
  пересекаются с файлами Telegram.

Класс `app.nebulagram.nebulalink.NebulaLink` вызывается по полному имени, чтобы
не трогать блок импортов апстрима: это экономит ещё одну строку патча и одно
место возможного конфликта.

## Значок уведомлений

`platform/android/overlay/TMessagesProj/src/main/res/drawable-anydpi-v21/notification.xml`
содержит белый силуэт `design/icon/mark.svg` на прозрачном фоне. Он заменяет
`R.drawable.notification`, используемый для сообщений и их групповых уведомлений.
Плотность `anydpi` имеет приоритет над растровыми `notification.webp` апстрима;
патчи к `NotificationsController` для этого не нужны. См.
[Android: альтернативные ресурсы](https://developer.android.com/guide/topics/resources/providing-resources).

## Меню главного экрана и иконки

Патч `0049-main-menu-navigation.patch` заменяет боковую панель меню в трёх
точках. С `0479-profile-qr-menu.patch` создание группы и канала доступно
в «Новом чате» (FAB; запасной вход в меню только при скрытых кнопках).
Вместо пунктов QR в списке чатов `NebulaQrMenu` открывается из настроек
и своего профиля: сканер с запросом доступа, локальное создание и свой
QR-код. Карточка профиля сохраняет баннер и группирует круглые действия
по центру. Маршруты проверяются в `scripts/check-profile-qr-menu.py`.
`NebulaBottomBar.settingsInOverflow` сохраняет доступ к настройкам, если
нижняя панель или вкладка настроек скрыта либо её место занимают звонки.
Настройка старой боковой панели больше не используется.

Набор Solar подключён через `NebulaIcons` и `NebulaIconResources` с сохранением
переключателя. Галочки доставки/прочтения не подменяются. `GlassTabView`
использует штатные анимированные значки Telegram; логотип настроек остаётся
NebulaGram. Атрибуция иконок включена в `assets/nebula-icon-notices.txt`.

## Время смены названия папки

Патч `0050-folder-title-timing.patch` обновляет обе шапки при подготовке
следующей страницы в `switchToCurrentSelectedMode(true)`, до завершения
свайпа. При отмене жеста исходный заголовок возвращается вместе со списком;
заблокированная папка не меняет название. Обычное обновление без анимации
сохраняет прежнее поведение, включая удаление папок.

`scripts/check-folder-title-timing.py` выполняет методы из собранного
`DialogsActivity` с моделью страниц и проверяет обновление заголовка до
загрузки списка. Проверка воспроизводит ошибку на версии до исправления.


## Настройки оформления и соответствие превью

`0051-appearance-controls.patch` связывает переключатели с нативными компонентами:
шапка с аватаром слева или отдельно справа, счётчик на кнопке назад, отражения
стекла, альтернативные тумблеры, стили вкладок папок, видимость полей профиля,
оформление ответов и действия меню чата. При скрытии «Все чаты» выбирается
первая незаблокированная папка, логический идентификатор общей ленты сохраняется.

Меню сообщения использует существующий scrim/blur Telegram. Настройка расположения
под сообщением действует только с размытием; масштабирование и сдвиг относятся
к выделенному слою, а не к ячейкам списка. Альбомы перемещаются группой. Во
вложенных контейнерах остаётся нативное позиционирование с учётом их координат.

Таб настроек использует фотографию аккаунта, когда она есть, иначе штатную
шестерёнку. Для ботов-вложений скрытие подписей применяется к BackupImageView.
`NebulaIcons` заменяет только именованные кнопки собственными векторами;
статусы файлов, галочки и анимированные кнопки эмодзи/стикеров остаются нативными.

Проверки: `check-appearance-controls.py` (границы меню и исключения иконок),
`check-chat-layout.py`, `check-chat-native.py`, `check-navigation.py`; полная
компиляция Java и применение всей последовательности патчей к чистой базе.


## Стеклянные меню iOS и переходы

`0059-ios-menu-and-navigation.patch` использует `NebulaMenuStyle`: скругление 24 dp,
общая палитра поверхности и текста, штатный blur3 и преломление при доступном
Liquid Glass. Стиль применяется при включённом iOS-поле ввода или плавающей
шапке; движение дополнительно зависит от «Жидких анимаций». При выключенном
размытии используется непрозрачная читаемая поверхность.

Раскрытие меню имеет один аниматор масштаба и прозрачности на полноразмерном
фоне. Переходы вложенных меню завершаются от текущего положения жеста.
Нажатие текстовой пилюли открывает профиль обычным переходом, аватар сохраняет
свой переход. Поиск учитывает собственную высоту и при скрытом поисковом слоте.
Отступ под альбомом рассчитывается по границам пузырей, а запас панели реакций
в нижнем расположении сокращён до 6 dp.

## Продолжение меню и панели — 0062

`0062-menu-touch-and-panel-state.patch` сохраняет восстановленные изменения
14 нативных файлов Telegram. Overlay остаётся источником классов NebulaGram;
правки в подготовленном Gradle-дереве не являются отдельным источником истины.

- Меню проверяет контраст при отрисовке, включая TextView/SimpleTextView,
  и передаёт касания общему раскрытию без перехвата штатного выбора.
- Материал раскрывается из сохранённой точки; повторное открытие и detach
  сбрасывают старую геометрию и пружины.
- Меню сообщения использует общий аниматор; исходное сообщение/альбом скрыто,
  а нижнее расположение не зависит от включённого размытия.
- Ширина кнопки назад зависит от фактического непрочитанного счётчика;
  его обновление также пересчитывает отступ аватара «Избранного».
- Нижняя панель и её вкладки получают ширину из одного перехода; перетаскивание
  линзы папок выбирает папку при отпускании и сбрасывается при detach.
- Параметры стекла подключены к материалу меню и EmojiView, сила отклика
  ограничена безопасным диапазоном параметров Android API.

Проверки: `check-menu-state.py <tree>`, `check-menu-colors.py`,
`check-appearance-controls.py <tree>` и остальные проверки Android workflow.
Полная Java-компиляция с ресурсами выполнена локально; APK и устройство
на этом этапе не проверялись.

Иконки записи видеокружка `input_video` и `input_video_pressed` исключены из
подмены `NebulaIcons`: все наборы используют стандартные ресурсы Telegram.
`check-navigation.py` проверяет оба состояния во всех комбинациях активного
набора/превью, включая вложенные обёртки ресурсов. Видеозвонки не затронуты.

## 0071 — первый кадр стеклянных секций

- `ChatAttachAlert.java`, `drawNebulaSection`: одна строка регистрации списка
  перед проверкой готовности источника. Логика условной перерисовки находится
  в оверлее `NebulaSheetSurface`, проверяется `check-input-controls.py`.

## 0072 — компоновка шапки независимо от Material You

- `ChatActivity.java`, `avatarContainer.onAvatarClick`: удалена зависимость
  меню аватара от палитры; сохранены проверки режима чата/поиска/preview.
- `ChatActivity.java`, создание `audioCallIconItem`: отдельная кнопка звонка
  зависит от отключённой плавающей шапки, а не от источника цветов.
- Оверлей `NebulaChatStyle.header` выбирает normal/saved-компоновку независимо
  от Material You. Проверки: `check-chat-layout.py`, `check-input-controls.py`.

## 0073 — границы длинного текста в шапке

- `ChatAvatarContainer.java`, `drawChild`: ограничение только текста и его
  анимационных копий фактической областью основной строки, включая классическую
  шапку. Аватар, таймеры и остальные дочерние элементы не обрезаются.
- Сохраняются прокрутка/градиент длинного названия и отдельный bounce плавающей
  пилюли. Проверка: `check-header-text-clip.py` (15 сценариев записываемого Canvas),
  `check-chat-native.py`; визуальную проверку устройства тесты не заменяют.

## 0074 — источник стекла панели эмодзи и области касания

- `ChatActivity.java`, `createNebulaEmojiBackground`: источник стекла чата
  вместо фабрики плоского слоя обоев. Захват остаётся `contentView::drawList`,
  сама панель не попадает в свой фон; используются штатные ограничения blur/LiteMode.
- `EmojiView.java`, конструктор: прозрачный режим выбирается до создания детей,
  включая фоны поиска и категорий. Внутренний захват под нижними кнопками рисует
  этот же внешний фон, а не непрозрачную цветную заливку.
- `PagerSlidingTabStrip.java`: отдельные полные ячейки попадания `hitBounds`,
  не меняющие геометрию рисуемого пузыря. Оверлей `NebulaTabGesture` допускает
  небольшой вертикальный дрейф при отпускании уже начатого горизонтального жеста.
  Обычные клики, запреты вкладок, отмена и мультитач сохраняют прежнее поведение.
- Проверки: `check-emoji-panel.py`, `check-discussion-input.py`,
  `check-input-controls.py`, Java-компиляция; тестирование на телефоне обязательно.

### 0075 — search history, story strip and pager selection
- ProfileActivity.SearchAdapter: clear/reload recent settings idempotently; suppress loading and new writes while history is disabled. Existing updateSearchSettings notification refreshes all open adapters.
- DialogsActivity.updateStoriesVisibility: gate both full strip and self-only stories; server story state is untouched.
- MainTabsActivity/MainTabsLayout: feed current/next view and actual pager fraction to the liquid lens; draw directly without a second 280ms tween, snap on completion/cancel. Native pointer drag retains priority.
- General settings: independent history show/save, confirmed clear, and chat-list story strip visibility controls. New search entries appended to preserve positional history IDs.
- Validation: scripts/check-search-stories-pager.py, contract checks and Java compilation. Device visual acceptance remains separate.

### 0076 — adaptive centered title without stories
- ActionBar measurement: measure native text/spans and status drawable in the full usable interval before selecting the centered slot. Do not mirror a large right menu into unused left space.
- ActionBar layout: clamp that slot between the existing start inset and real menu boundary; include title margin and the stories title-container translation. Both animated title views use the same calculation.
- NebulaHomeTitleGeometry keeps short titles centered, shifts only when necessary, and leaves native ellipsis for genuinely oversized titles. Center-home preference, stories gate, search/selection and chat-header behavior stay intact.
- Validation: scripts/check-home-title.py (2016 production geometry combinations + native hooks), story/pager/style checks, ordered patch application and Java compilation; device rendering remains a separate check.

### 0085 — original NebulaGram launcher choices
- `LauncherIconController.LauncherIcon`: six original palettes and localized titles; stable component keys preserve the installed selection across updates. Original artwork does not require Telegram Premium.
- Main and standalone manifests: alias icon/roundIcon resources match the native selector's backgrounds and foregrounds. Default standalone application icon matches the blue variant.
- `scripts/gen-launcher-variants.py`: deterministic assets derived from the existing NebulaGram mark, five legacy/foreground densities, adaptive and monochrome layers. Launcher shape masking remains the system's responsibility.
- `scripts/check-launcher-icons.py`: actual controller compiled against a fake PackageManager; all 36 selection transitions, choice preservation, all-disabled recovery and free availability. Checks manifest/preview agreement, localized titles, dimensions and palette uniqueness. Launcher cache refresh and OEM visual behavior still require device testing.

### 0086 — заголовок чата растёт под действие собеседника
- `ChatAvatarContainer.measureNebulaHeaderWidth`: меряем обе подписи, а не первую существующую. «Печатает» и «выбирает стикер» живут на обычной подписи вместе со своим значком, спокойный статус — на анимированной; учёт только одной оставлял капсулу узкой, и строка обрезалась с двух сторон.
- `ChatAvatarContainer.setTypingAnimation`: в конце `checkActionBar(true)`. Ширина капсулы кэшируется в `nebulaHeaderWidth`, а действие собеседника приходит и уходит само, без смены заголовка, — пересчитать её было некому.
- Ширина может только вырасти относительно прежнего расчёта, так что правило «капсула облегает содержимое» не меняется.
- Проверка: применение всей цепочки из семнадцати патчей по этому файлу; поведение на устройстве — отдельно.

### Защита содержимого (0087 удалён, 0091 обновлён)
- Сохраняются штатные проверки Telegram для копирования, пересылки и защищённых окон. Старый флаг разрешения игнорируется.
- Перед отправкой проверяется вся выборка, включая исходные сообщения после редактирования и быстрый переход к выбранному получателю.

### 0088 — «Скопировать ID» в меню профиля
- `ProfileActivity`: константа пункта меню `nebula_copy_id = 9701`, сам пункт рядом с «Скопировать ссылку» и его обработчик. Три вставки, ни одна строка апстрима не переписана.
- Значение форматирует `NebulaIds` по настройке «Формат ID» из общего раздела. У человека форматы совпадают; канал и супергруппа в Bot API получают приставку −100, обычная группа — знак минуса. Канал от группы отличаем через `ChatObject.isChannel`.
- Проверка: применение всей цепочки патчей по `ProfileActivity.java`; копирование на устройстве — отдельно.

### 0093 — своё имя у подключения через NebulaLink
- `LaunchActivity.updateCurrentConnectionState`: при соединении через собственный туннель заголовок берёт `NebulaConnection.connectingKey/connectingId`, и нажатие ведёт в экран NebulaLink, а не в чужой список прокси.
- `ActionBar.setTitleOverlayText` и `DialogStoriesCell.setTitleOverlayText`: подпись «настроить прокси» показывается только для настоящего прокси — решает `NebulaConnection.offersProxySettings(titleId)`.
- `ActionBar.onLayout`: контейнер подписи-оверлея встаёт по той же геометрии, что и заголовок (`NebulaHomeTitleGeometry.left`). С центрированным заголовком подпись оставалась у левого края и висела в углу сама по себе.
- `ChatAvatarContainer` и `ProfileActivity`: те же слова в шапке чата и в профиле.
- `NebulaConnection.throughLink()` спрашивает `NebulaLink.isRoutingThroughTunnel()`; настоящий прокси пользователя ничем не затронут.
- Проверка: применение всей цепочки по каждому файлу; поведение на устройстве — отдельно.

### 0094 — папки сохранений называются NebulaGram
- `ImageLoader.createMediaPaths`, `MediaController.saveFile`/`saveFileInternal`, `SharedConfig.checkSaveToGalleryFiles`, `AndroidUtilities`, `FilesMigrationService`: каждое место, где имя каталога было записано строкой, зовёт `NebulaFolders.dir(parent, "Telegram")`.
- `NebulaFolders` переименовывает: «Telegram» → «NebulaGram», «Telegram Images» → «NebulaGram Images» и так далее. Существующий каталог со старым именем переносится переименованием в пределах того же родителя, если нового ещё нет; ничего не копируется, и прежние сохранения не разъезжаются по двум папкам.
- Относительный родитель — это путь для MediaStore (`RELATIVE_PATH`), а не место на диске: там файловая система не трогается.
- Проверка: применение цепочки, компиляция `:TMessagesProj:compileStandaloneJavaWithJavac`; проверка на устройстве с реальными разрешениями — отдельно.

### 0095 — стекло у панели выделения текста
- `FloatingToolbar.createContentContainer`: без внешней фабрики размытия панель получает `NebulaMenuBackdrop.attachFlat` — тот же снимок окна-источника, что и остальные всплывающие меню.
- Именно `attachFlat`, а не `attach`: `View.setBackground` спрашивает у фона его отступы и применяет их к самому виду. Обычным меню это на руку, а панель выделения считает ширину и высоту заранее и про такой отступ не знает — строка получалась узкой и обрезанной, а всплывающий список рисовался с пустотой вместо пунктов.
- `STYLE_BLACK` (поверх фотографии) остаётся плоским: под панелью там не обои, а сама фотография.
- Проверка: применение цепочки; рендер и ширина на устройстве — отдельно.
### 0096 — капсула шапки в режиме выделения и цвет статуса
- `ActionBar.showActionMode`/`hideActionMode`: плавающая шапка чата гасится вместе с заголовком. Она такой же ребёнок панели, и «Выбрано 1» ложилось прямо на название канала.
- `ActionBar.draw`: ветка центрированной капсулы больше не требует нулевого коэффициента режима выделения — ширина и левый край линейно переходят между капсулой и полной панелью. Раньше всё затухание рисовалась полная ширина и в последний кадр схлопывалась в капсулу: «раздувает шапку и потом обратно в пилюлю».
- `ChatAvatarContainer.nebulaHeaderColor`: цвет надписей в шапке приводится `NebulaChatColors` сразу при создании вида и при каждом обновлении подписи, а не только в `updateColors`. При входе в чат статус успевал мигнуть белым.
- `ChatAvatarContainer.getVisualWidth`: учитывает и анимированную подпись — как и расчёт капсулы.
- Проверка: применение цепочки по обоим файлам, компиляция; анимация на устройстве — отдельно.

### Камера кружка
- `InstantCameraView.resetCameraFrom`: камера кружка выбирается настройкой `NebulaRoundCamera` — как в прошлый раз, фронтальная или основная. Camera1 всегда начинал с фронтальной, Camera2 — с прошлой, и повлиять было нельзя.
- `InstantCameraView.switchCamera`: разворот запоминается, для режима «как в прошлый раз».
- Проверка: применение цепочки, компиляция; отрисовка и камера на устройстве — отдельно.

### Апстрим 12.10.3 (7089)

- `SharedConfig.ProxyInfo` больше не хранит адрес и порт полями: всё лежит в
  `ProxySettings`, а `ConnectionsManager.setProxySettings` принимает этот объект
  вместо шести аргументов. `NebulaLink` переписан под новый вид; раскладку по
  ключам настроек теперь делает сам `ProxySettings.toSharedPreferences`, а не мы.
- `LocaleController.getStringInternal` берёт облачную строку через
  `localizationExternal`. Наш короткий ответ для `AppName` встал перед ним —
  смысл прежний: имя форка не должно приходить из чужого языкового пакета.
- `TMessagesProj_AppStandalone` включает `shrinkResources` у сборки standalone.
  Снятие ресурсов требует включённого R8, поэтому диагностическая сборка
  `-PnebulaMinify=false` падала при настройке; теперь флаги идут в паре.
- У Telegram появился одиннадцатый сабмодуль — `TMessagesProj_Modules/media`.
  `settings.gradle` применяет его `core_settings.gradle` при настройке, так что
  без него проект не конфигурируется вовсе.

### Settings localization and layout (2026-09-18)

- `0098-settings-localization-inputs.patch` extends the existing buildSrc string
  inputs from `strings.xml` to `strings*.xml` for both default/translated binary
  dictionaries and language discovery. Nebula strings remain in separate overlay
  XML files; no fallback masks `LOC_ERR`, and the native stable-ID/shrinker path
  is retained. `scripts/check-settings-localization.py` checks every overlay file.
- All nine Nebula settings fragment types use `NebulaSettingsLayout`: the existing
  ActionBar is embedded once, and the body is measured below its actual height.
  Login, onboarding, Telegram's profile/settings page and the composer are not
  wrapped. A JVM layout-contract test covers narrow/wide/short/tall sizes and a
  hidden bar; this is not an Android device rendering test.
- Shared cards/rows/introductions/buttons use compact native-style spacing,
  SP-sized text, sentence-case section headers and theme-aware surfaces. Existing
  routes, preference keys, switch-style choices and server probe behavior remain.

### 0099 — «Спрашивать» у кружка, значок поддержавшего и беззвучные в счётчиках
- `ChatActivityEnterView`: короткое нажатие, переключающее голос/кружок, — единственное место, где у пользователя можно что-то спросить. Запись кружка начинается в то же мгновение, когда палец ложится на кнопку, и вопрос там съел бы жест. При переходе в режим кружка и режиме «Спрашивать» `NebulaRoundCamera.ask` спрашивает камеру; ответ применяется к ближайшей записи.
- `ProfileActivity.updateProfileData`: имя проходит через `NebulaDonation.decorate`. Значок дописывается эмодзи-спаном, а не занимает место справа от имени: там живут отметка проверенного аккаунта и эмодзи-статус Telegram. Значок ставится только на собственный профиль и только при включённой настройке; сервер о нём не знает.
- `MessagesStorage.calcUnreadCounters`: при включённой настройке признак `DIALOG_FILTER_FLAG_EXCLUDE_MUTED` снимается на время подсчёта. Состав папки не меняется — меняется одно число на вкладке.
- `MessagesStorage.nebulaRecountFilters`: пересчёт по требованию. Счётчики считаются один раз и лежат готовыми, поэтому без него переключатель выглядел бы мёртвым до следующего события от сервера.
- Проверка: применение всей цепочки, компиляция `:TMessagesProj_AppStandalone:compileAfatStandaloneJavaWithJavac`; жест, значок и счётчики на устройстве — отдельно.

### 0100 — вкладки папок снизу
- `DialogsActivity`: панель вкладок добавляется с `Gravity.BOTTOM`, когда включена настройка. Снизу до неё достаёт большой палец — это и есть вся причина.
- Стопка верхних панелей: внизу вкладки из неё выходят. Их высота больше не двигает ни поиск, ни истории, ни список, а сама панель поднимается ровно на нижнюю панель NebulaGram, если та включена.
- `getTopOffset`: высота вкладок не считается, когда они внизу.
- `additionNavigationBarHeight` и `additionFloatingButtonOffset`: к тому, что резервирует нижняя панель, прибавляется `NebulaFolderTabs.reserved()`. Без этого последний чат оказался бы под вкладками, а кнопка записи — на них.
- Место панели выбирается при разметке списка чатов, поэтому настройка применяется при следующем его открытии; строка настройки об этом говорит.
- Проверка: применение всей цепочки, компиляция `:TMessagesProj_AppStandalone:compileAfatStandaloneJavaWithJavac`; поведение при прокрутке, свайпе между папками и вместе с нижней панелью — на устройстве отдельно.

### 0101 — положение папок и плавность фона аватарки
- `DialogsActivity.onLayout`: нижние вкладки получают координату от нижнего края с учётом системной навигации и главной панели. Высота шапки к ней больше не прибавляется. Верхние вкладки сохраняют верхнюю стопку.
- Нижние вкладки не оставляют отступ сверху списка; место снизу резервируется только для видимых вкладок, с учётом анимации поиска. Обновление работает через существующий слушатель настройки и при возвращении на экран.
- `ActionBar`: круг аватарки меняет прозрачность вместе с поиском, режимом выделения и самой аватаркой вместо включения на последнем кадре.
- Overlay: интерактивное превью показывает положение папок; значки профиля используют пять собственных векторов и `ReplacementSpan`. Адрес сервиса и токен убраны из обычных настроек.
- `scripts/check-settings-runtime.py <patched-tree>` исполняет проверки геометрии, резервирования отступов, анимации и выравнивания значков. Проверки JVM не заменяют проверку жестов и отрисовки на телефоне.
# Bottom-folder live glass (2026-09-20)

- `0106-bottom-folder-live-glass.patch` extends DialogsActivity's existing second
  blur capture region to the actual translated folder bounds, with a 48dp margin.
  This applies with or without the main navigation bar. Only the existing chat
  list capture is used; the glass never captures itself. Bottom folders no longer
  inflate the top blur area.
- `NebulaFolderGlass` supplies a translucent tint and edge highlights specifically
  for bottom folders. Top tabs retain their original material; ordinary/minimal
  styles and reduced-effects fallbacks remain available.
- The settings folder preview records its sample chat content into a RenderNode,
  updating on content/size changes rather than running a perpetual capture loop.
  No screenshot/bitmap readback or additional screen-wide blur source is added.
- `scripts/check-folder-glass.py` exercises the production capture block for 432
  combinations, including hidden bars, hidden tabs, display density, and translated
  tabs. Full device rendering/scrolling remains a separate acceptance check.

### 0109 — папки в окне пересылки

- В выборе получателя нижние вкладки остаются снизу, но поднимаются над полем
  комментария. Отступ списка учитывает высоту вкладок и их новый нижний зазор,
  чтобы последний чат не оказывался под панелью.

### 0110 — высота папок без поля пересылки

- Панель папок поднимается только когда показано поле комментария. При пустом
  поле она остаётся у нижнего края; отступ списка пересчитывается при анимации.

### 0111 — видимый ID профиля

- В профилях людей, групп и каналов, а также в своём профиле и настройках
  аккаунта, ID показан отдельной строкой. Нажатие копирует его. Формат для
  групп и каналов совпадает с выбранным в настройках Telegram/Bot API.

### 0112 — медиаменю, стекло и инструменты сообщений

- PhotoViewer передаёт меню собственный источник размытия. ActionBarMenuItem
  сохраняет уже назначенную фабрику вместо повторной записи всего окна.
- BottomSheet оборачивает фон материалом NebulaSheetSurface с сохранением
  исходных отступов и запасным обычным фоном. Эффект требует API 31+ и включённого
  размытия LiteMode. MainTabsLayout не кеширует живой фон hardware-слоем и
  сбрасывает состояние на detach.
- LaunchActivity обрабатывает ссылки `tg://settings/nebula` после проверки
  блокировки приложения. Ссылки выполняют только навигацию.
- ChatActivity открывает инструменты выбранного сообщения и отменяет очередь
  автоперевода на pause. TranslateController использует отдельный добровольно
  включаемый перевод; штатное выключение и выбор языка также обслуживают его.
- ChatMessageCell показывает раскрываемую заглушку фильтра, включая доступность.
  UserConfig возвращает десять аккаунтов без зависимости от Premium.
- Manifest регистрирует внутренний приёмник напоминаний, восстанавливающий
  расписание после перезагрузки. Подробнее: `docs/ANDROID-CHAT-TOOLS.md`.

### 0114 — скрытие NebulaLink на вложенных экранах

- Значок NebulaLink добавляется в шапку списка чатов. Когда поверх него
  открывается список тем или другой вложенный экран, значок скрывается на время
  перехода и возвращается после закрытия. Состояние и подключение NebulaLink не
  затрагиваются.

### 0122 — фирменные цвета темы по умолчанию

- Для стандартной дневной темы при отсутствии сохранённого выбора акцента
  выбирается синий Nebula; для ночной используется светлый синий акцент.
- Сохранённые пользователем темы и акценты остаются выбранными. Палитра исходного
  экрана выбора тем при этом не удаляется.

### 0123 — ползунок зума круглого видео

- Во время записи показывается компактный ползунок с реальным пределом активной
  камеры (до 8×). Жест увеличения остаётся доступным; при остановке записи
  ползунок скрывается.

### 0129 — подписи иконок приложения

- Названия встроенных иконок в системном селекторе и уведомлении о смене
  читаются из ресурсов приложения с выбранным языком Telegram. Это устраняет
  `LOC_ERR:null` и сохраняет совпадение с отдельным селектором NebulaGram.

### 0130 — стеклянные кнопки профиля

- Верхняя панель профиля в фирменном оформлении использует тот же живой источник
  размытия, что меню профиля. Кнопки редактирования и дополнительных действий
  получают отдельные круглые поверхности.
- ActionBar переносит стеклянный режим и на меню, созданное после настройки
  панели; это также исправляет позднее создание кнопок на главном экране.

### 0131 — тонкие разделители меню

- Разделители перед действиями NebulaGram в меню чата и нижних вкладок теперь
  являются строками содержимого высотой 9 dp с линией 1 dp. Они двигаются
  вместе с пунктами при прокрутке и анимации; прежний `GapView` высотой 8 dp
  рисовался отдельным слоем и оставался на месте.

### 0132 — главная шапка по iOS-референсу

- В главном списке чатов заголовок «Чаты» с текущим значком статуса стоит
  свободно и по центру; слева находится компактная стеклянная кнопка «Изм.»
  для редактора папок, а видимые действия справа объединены одной капсулой.
- При поиске шапка и NebulaLink уходят вместе с действиями, не просвечивая за
  полем и кнопкой закрытия. Выбор видимости строки поиска сохраняется.
- Профиль по-прежнему использует отдельные круглые кнопки: новый режим
  ограничен домашним экраном.

### 0133 — отступы главной шапки и ширина меню

- Кнопка «Изм.» размещается внутри актуальной высоты ActionBar при каждом layout,
  после определения отступа строки состояния. Создание панели до получения
  системных отступов больше не помещает кнопку поверх часов.
- Обычный разделитель меню имеет нулевую собственную ширину на первом измерении
  и заполняет ширину пунктов на втором. Он больше не растягивает popup до ширины
  экрана и не сдвигает меню от правой кнопки влево. Разделители главного меню
  унифицированы; стеклянное меню открывается под своей кнопкой.
- NebulaLink использует общую капсулу действий без второго круглого контура.
- Основной заголовок по умолчанию — NebulaGram. Тумблер «„Чаты“ вместо NebulaGram»
  в оформлении независимо от стекла меняет только основной заголовок; названия
  выбранных папок и значок статуса сохраняются.

### 0134 — редактирование чатов в главной шапке

- «Изменить» в главном списке теперь включает выбор чатов обычным нажатием на
  строки, а не открывает настройки папок. Режим остаётся открытым при пустом
  выборе; действия заблокированы до выбора чата, выход — через кнопку назад.
- Кнопка стала шире, а измерение и размещение заголовка используют одинаковый
  левый отступ. Трёхточечное меню отсутствует только в новой главной шапке;
  NebulaLink и поиск остаются справа.

### 0146 — геометрия шапки при редактировании и в профиле

- Название на главной сохраняет центрирование в течение перехода в режим «Изм.»;
  его затухание больше не начинается с внезапного сдвига влево.
- В профиле стеклянная кнопка назад получает такой же круг диаметром 46 dp,
  как отдельные действия справа. Обе стороны используют существующий источник
  жидкого стекла профиля.

### 0147 — выравнивание панели выбора на главной

- Режим выбора чатов сохраняет ожидаемый счётчик «0», но домашняя стеклянная
  панель больше не наследует сдвиг всей строки на 10 dp влево.
- Крестик располагается по центру той же левой области, что и кнопка «Изм.»;
  геометрия режимов выбора на других экранах не меняется.

### 0148–0151 — действия, аватар «Избранного», первый кадр и скорость

- В режиме выбора крестик и группа действий получают отдельные поверхности
  штатного жидкого стекла. Пустой выбор и счётчик сохраняются.
- Аватар своего аккаунта в «Избранном» вызывает штатный переход в MediaActivity;
  меню чата остаётся доступным через правую кнопку.
- Загрузка обоев инвалидирует сохранённые RenderNode стекла, а изменение
  размеров пересчитывает области захвата без необходимости прокрутки.
- Скорость 1× применяется явно при запуске голосовых и кружков; настройки
  музыки и голосовых применяются только к соответствующему активному плееру.
- Ширина увеличенного названия профиля ограничена доступной шириной до
  вычисления центрирования, включая вспомогательный текст при переходе.

### 0152 — настройки поведения Cherrygram

- Переходы и системный жест назад читают отдельные переключатели; обычное
  действие «назад» остаётся доступным при выключенном Predictive Back.
- Уведомления незнакомых пользователей сохраняются без звука, а выбранные
  упоминания исключаются из уведомлений и счётчика. Исходные сообщения не меняются.
- Новые истории скрываются штатной синхронизируемой операцией Telegram;
  скрытый архив можно открыть из настроек.
- Отклик жестов в чате, локальные обои, цитата ответа и снежинки читают
  собственные настройки. Цитата ограничена серверным лимитом Telegram.
- Перед окнами удаления чатов и очистки истории может запрашиваться системная
  биометрия или пароль устройства. При отмене операция прекращается.
- Системное сообщение о нехватке памяти показывается не чаще одного раза
  за запуск и только при включённом экспериментальном переключателе.
- Команда сохранения сообщения открывает штатную панель пересылки в выбранном
  чате с обычными проверками прав и подтверждением отправки.

### 0153 — реальный диапазон зума и актуальная подсказка скорости

- Camera2 использует доступный на Android 11+ диапазон `CONTROL_ZOOM_RATIO_RANGE`
  вместе с `CONTROL_ZOOM_RATIO`; это позволяет 0,9× на совместимых логических
  камерах. На старых устройствах остаётся штатный безопасный кроп.
- Шкала видеокружка получает нижнюю и верхнюю границы активной камеры; метки
  вне доступного диапазона не выдаются за поддерживаемые.
- При быстром переключении скорости предыдущая подсказка закрывается, а новая
  читает текущее значение скорости в `MediaController`. Возврат к 1× тоже показывает актуальную
  скорость, чтобы старое сообщение 2× не оставалось на экране.

### 0154 — классификация скорости голосовых

- Активные голосовые и видеокружки всегда относятся к скорости сообщений,
  даже если вложение дополнительно имеет музыкальные метаданные. Изменение
  скорости музыки не меняет уже воспроизводимое голосовое сообщение.

### 0155 — объективы и полный диапазон видеокружков

- `NebulaCameraZoom` обнаруживает доступные для записи Camera2 ID и физические
  фокусные расстояния. Главная камера выбирается по объективу, а не пропорциям
  сенсора; логическая камера с Zoom Ratio имеет приоритет.
- `InstantCameraView` переводит общий коэффициент в локальный зум объектива.
  Отдельные доступные модули переключаются существующим переходом превью,
  сохраняя энкодер записи. Конкурентный режим отключается, когда нужны открытия
  отдельных камер. Неоткрывшийся модуль исключается до закрытия рекордера;
  выполняется возврат к предыдущему модулю.
- Camera1 использует фактическую таблицу `getZoomRatios()`, а не выдуманный 2×.
  Шкала принимает полный диапазон камеры, включая значения ниже 0,5× и выше 10×.
- Компактная панель показывает оптические позиции, текущий коэффициент и боковые
  кнопки. При удержании/перетаскивании раскрывается линейка с читаемыми делениями.
  Увеличение сохраняется после щипка; новый жест начинается с текущего значения.
- Производитель может скрывать камеры от сторонних приложений. У логической
  камеры физический объектив выбирает HAL с учётом освещения и фокусировки;
  недоступные ID не заявляются как переключаемые объективы.


### 0164 — configurable AI translation and composer tools

TranslateButton uses a scoped top-anchor entrance and a truthful selected-provider footer. ChatActivityEnterView reserves an optional right tools slot, suspends draft translation during recording/editing/pauses and invalidates responses when text or chat changes. The existing incoming translation queue remains opt-in; configuration now shares language pickers and independent incoming/draft switches with the composer. New request-gate tests cover deduplication and late responses.

## 0165 — Composer popup and home glass

Measure the AI shortcut before the editor; reserve emoji/gift hit areas, remove layout-time inset changes, open tools in a bounded native attached sheet. Preserve a readable home title when stories collapse and render the complete home header through the existing liquid-glass factory.

## 0172 — Separate selection actions from the counter

`ActionBar.dispatchDraw(Canvas)` keeps the chat/Saved Messages selection count inside its own bounds and draws independent glass for each visible action and the close control. Normal header controls remain unchanged. `NebulaSelectionGlass` uses laid-out native children and preserves their union for ActionBar touch dispatch. The hook changes one native file (19 additions, 8 removals); visibility, child alpha and the native selection factor govern all surfaces.


## 0178 — AI services, editor and summaries

`AIEditorAlert` captures the selected Nebula connection and generation options, streams plain-text edits, and cancels work on dismissal. Rich articles report an unsupported operation in this mode. `TranslateController` intercepts enabled Nebula summaries before the Telegram RPC, preserving the native result shape and request cancellation. With these switches off, stock routes remain available.

## 0179 — Browser ad blocking

Both `BotWebViewContainer` interception overloads consult a browser-only immutable rules snapshot after the native TON proxy path. Modern interception does not delegate to the legacy overload, so main-frame requests stay excluded. Navigation resets page scope; page completion inserts bounded CSS. Mini Apps are excluded by the constructor's native bot flag.

## 0180 — Navigation physics

`ActionBarLayout.startLayoutAnimation` uses one owned animator for AOSP/full-width movement or AndroidX `SpringAnimation` with stiffness 900, damping 1 and scale 0.85→1. Its existing completion path cancels and resets the owner. Native preview and back gesture paths remain intact.

## 0181 — Chat preferences

`ChatMessageCell` supports opt-in sticker time placement and channel forward counts. `ChatActivityEnterView` updates a bounded arithmetic hint after text changes without editing the draft. `NotificationsController` honors notification settings by account identity. `MessagesStorage` applies the unmuted-only flag to full and incremental folder counts and invalidates cached pending counts on setting changes; folder membership is unchanged.

## 0182 — Swipe actions

`ChatActivity` selects an ordered action from vertical movement after the existing horizontal swipe starts. It renders the selected native glyph and dispatches reply/copy/tools/translation on release, preserving native gesture restrictions and protected-message checks. The translation action opens the existing selected-engine tool directly.

## 0188 — Message menu preview handoff

`ItemOptions.keepScrimOpaque()` keeps a lifted view opaque while its original is hidden. The settings message preview opts in when the menu moves below the card, preventing the close animation from fading the copy out before abruptly restoring the original. Background dimming and native anchor restoration retain their existing lifecycle; other menus keep their default fade behavior.


## 0189–0190 — Selection toolbar and history navigation

The selection counter centers within its independent capsule, using the action menu's actual translation. Rounded line icons and a bounded loaded-message selection action follow the supplied reference; native eligibility/counters, action visibility and permission checks remain authoritative. The menu offers Go to beginning through native `jumpToDate(1)` before Clear deleted messages in cloud default/saved histories.

Bottom actions remain native by default. `selection_without_author` is an opt-in Chats setting. Its destination picker captures the attribution choice locally and routes it through native multi-send/paid confirmation or either preview-draft branch. It does not send on the toolbar tap, mutate source messages, or retain a flag across cancelled pickers. Captions are kept. Both native Reply/Forward icon positions are restored when the setting is off.


## 0191 — generated speech export

Add a narrow FileProvider cache path for explicit generated-audio sharing. Audio tools reuse named Keystore services, independent audio models and voice settings, protected-recording checks and cancelled/stale-result guards. Remote speech/transcription supports OpenAI and Gemini; system speech is an explicit separate choice. No Telegram Premium entitlement or server quota is changed.


## 0192 — local Saved Messages labels

Only positive cloud-message IDs in the account's own Saved Messages expose local label actions. Assign/rename/remove controls and a label browser use real user-ID scoping, bounded metadata and native ChatActivity message navigation. No stored text/media, cloud reactions or changed Premium flags.


## 0193 — discoverable transcription and chat control materials

The explicit audio switch rebinds voice/round-video cells on resume using the native forceUpdate path. An eligible recording's context menu routes to Nebula tools or audio setup. Chat back/avatar controls draw the original GlassDrawable with their existing bounds and search/selection alpha; home/shared-header and other header action drawing stay unchanged. Settings-link binding is a fallback and preserves each row's own long-press handler.


## 0194 — local voice/video transcription

Pin ML Kit Speech Recognition alpha1 alongside the existing Prompt API and coroutine BOM. Local audio settings expose separate Advanced Gemini Nano and Basic Android choices, per-language readiness and explicit download. Existing recording-button/menu routes use the selected local worker. The OGG/MP4 audio track is decoded to bounded PCM16 mono 16 kHz and fed through a paced descriptor pipe; partial results remain provisional. Cancellation closes pipes, stops/closes the model, deletes temporary PCM and releases the shared inference gate. No microphone input, API-key read, provider upload or silent mode/cloud fallback is introduced.


## 0195 — guarded local speech manifest compatibility

Add the speech AAR package to the existing ML Kit manifest override for the library and standalone app. Local speech entry points require API 31 before SDK construction; Advanced additionally checks documented device families and runtime feature status. The pinned speech AAR introduces no startup provider/service/receiver. This does not lower the API requirements of recognition itself.


## 2026-10-15 — Telegram 13.0.2 baseline

The 205 ordered patches target official `f32ffeec763f0bdbf4bec25b52d654f77bff733d` (7175).
Rebased 0011, 0045, 0052, 0055, 0060, 0062, 0092, 0105, 0113, 0155 and 0186.
Preserve the upstream `drawGlassTitle` gate, wallet settings/actions and moved attachment-bot section.
The rich editor and Nebula camera action precede the single native attachment-bot section.
Round-video warm camera requests use that selection's characteristics/recording size; cached selection
activation refreshes Nebula capability options. Keep upstream null-session diagnostics and wallet-effect
exclusion alongside Nebula's effect setting. The later 0200–0210 recording/header patches remain intact.
Source compatibility is checked separately from full CI compilation and physical-device acceptance.
# 2026-10-15: composer accessory and folder material

`0212-formatting-toolbar.patch` connects an opt-in native-selection formatting bar below the text composer. Its height participates in the native input island and reply-preview geometry; recording and rich-editor modes retain their own controls. `0213-unified-folder-glass.patch` applies the chosen folder style at both positions and separates static glass appearance from motion preferences. Neither patch changes sending, cloud entitlements or account limits.

## 0214 — client library refresh

Updates 16 compatible published dependencies, with explicit version inventory in docs/ANDROID-DEPENDENCIES-2026-10-15.json. Leaves native payment/push API and AGP major migrations separate. Ordered patch replay passes; full APK is the compatibility gate.

## 0215 — explicit AndroidX nullability

Use AndroidX Nullable in the three upstream files that depended on Guava bringing JSR-305 transitively. No runtime behavior change; keeps the updated Guava graph independent of legacy javax.annotation. WebKit in 0214 is capped at 1.15.0 to preserve API 23 support.

## 2026-10-22 — Telegram 13.0.3 (7183) baseline

Все 233 упорядоченных патча ложатся на официальный `0aae959806c57be8ad457980f2a5c6277ff18635`.

Перенос затронул один патч. В 13.0.3 пакет записи кружка переименован:
`org/telegram/utils/camera/roundvideo/` → `org/telegram/utils/recorder/round/`,
содержимое девяти файлов не изменилось, кроме строки `package`. Поэтому
`0186-camera-menu-media-controls.patch` переадресован на новые пути для
`RoundVideoCameraController`, `RoundVideoCodecRecorder` и `RoundVideoSession`;
сами хуки (экспозиция, ultrawide-зум, стереозвук кружка) не менялись. Тот же
импорт обновлён в оверлее `NebulaCameraFragment.java`.

`0214-client-library-refresh.patch` падал только следом за `0186`: зависимости
CameraX добавляет `0186`, а `0214` поднимает их версию. После переноса патч
ложится без изменений.

Апстрим 13.0.3 добавил собственную запись звука (`utils/recorder/audio/`,
`AudioRecorderSettingsActivity`, два поля в `SharedSettings`) — только
дополнения, ни один используемый нами символ не удалён.

## 0239 — заголовок-оверлей делит кадр с кольцами историй

`ActionBar.setTitleOverlayText` — перекличка заголовков. Пока она идёт, живы оба
`titleTextView`, и `nebulaHomeTitleWidth()` возвращает максимум из них. Кольца
историй читают `getNebulaHomeStoriesLeft()` в каждом `dispatchDraw`, а положение
заголовка задаётся только вёрсткой, и единственный `requestLayout()` здесь стоит
до того, как входящий заголовок измерен. Поэтому длинное «Подключение к
NebulaLink…» сдвигало группу влево, а заголовок оставался на месте — кольца
наезжали на текст.

Входящий заголовок получает `setUpdateListener`, который зовёт
`updateNebulaHomeTitleLayout()` покадрово, и ещё один вызов стоит там, где
уходящий заголовок перестаёт считаться. Ровно так уже устроен соседний путь
`setTitleAnimated`; оверлейный его не получил. Поведение вне `nebulaHomeLayout`
не меняется. Покрытие — `check-home-title.py`.

## 2026-10-27 — Telegram 13.1.1 (7237) baseline

Все 234 патча ложатся на официальный `3de37c8cfb039452be7398909461da6288babf15`.
Переход минорный: 54 коммита, 250 файлов, +31 248 / −9 662.

Строгий `git apply` не принимал 114 патчей из 234, но это счёт сдвинувшегося
контекста, а не работы. Серия разложена в цепочку коммитов на 13.0.3 и
перенесена `git rebase --onto`; трёхстороннее слияние разобрало всё, кроме
**одного** конфликта:

`0013-info-pages.patch`, `SharedMediaLayout.java`. Апстрим вынес раскладку
`progressView` в `updateProgressViewLayout(mediaPages[a])`. Взята апстримная
функция, поверх неё возвращена наша ветка `sections && viewType ==
VIEW_TYPE_PROFILE_ACTIVITY` с `NebulaProfileStyle.sections`.

Отдельно — оверлей. 13.1.1 удалил `org.telegram.ui.QrActivity` вместе с
3D-картой кошелька и заменил его сценой `org.telegram.ui.QrShare`. Пункт «мой
QR» в `NebulaMainMenu` переведён на `QrShareActivity.self(account)` — штатную
фабрику для собственного кода, она сама берёт текущий аккаунт. Других ссылок на
удалённые классы в оверлее нет.

## 0240 — сцена QrShare на наш реестр аккаунтов

13.1.1 держит по-аккаунтные кэши новой сцены фиксированными массивами на
`UserConfig.MAX_ACCOUNT_COUNT`. Этой константы у нас нет с перехода на
динамические аккаунты (`0216`): такие массивы заменены на
`AccountInstanceRegistry`. Переведены `QrBackdrops.instances` и
`QrShareServer.localThemes` — оба и так читались только через аксессор, так
что меняется объявление, а не места использования.

Там же пришлось переписать `0045-navigation-settings.patch`: 13.1.1 завёл
собственный `SettingsActivity.onResume`, и трёхстороннее слияние положило наш
рядом — два переопределённых метода не компилируются. Обновление подписи
переехало внутрь апстримного метода.

Обе ошибки видны только полной сборкой: локальные проверки их не ловят, а
`javac` в CI — ловит.

## 0241 — хвосты у сообщений

`ChatMessageCell`, после вычисления `drawPinnedBottom`. Хвост рисуется там,
где пузырь не примыкает к соседнему снизу, поэтому «без хвостов» — не отдельная
картинка, а тот же примыкающий вариант, применённый ко всем сообщениям подряд.
Одна строка после обеих веток — и одиночные, и сгруппированные сообщения.

Заодно `0052` переведён с одного радиуса фото профиля на четыре угла:
`ImageReceiver.setRoundRadius` принимал их и раньше, так что формы профиля
(круг, сквиркл, скруглённый, квадрат, лепесток, капля) не потребовали нового
механизма. Углы считаются в переиспользуемый массив — это вызывается на каждый
кадр каждого фото. Покрытие обоих — `scripts/check-shape.py`.

## 0242 — размеры стикеров, эмодзи и GIF

`ChatMessageCell`, три разных места — иначе это один ползунок под тремя
подписями.

Стикеры и анимированные эмодзи считаются в одном блоке, но разными ветками: у
эмодзи есть собственный множитель `animatedEmojisZoom`, и настройка множит
именно его. Коробка стикера считается в локальных переменных, а не правкой
`maxWidth`/`maxHeight`: те нужны дальше неизменными.

GIF делят расчёт с фотографиями и видео, поэтому их доля множится отдельно и
только при `MessageObject.TYPE_GIF` — до потолков `getPhotoSize()`, чтобы
увеличенная гифка осталась в их пределах. Уменьшение ограничено собственным
полом Telegram (`minWidth`): под ним поверх гифки не помещаются время и
проценты загрузки.

Везде множится доля стороны экрана, а не пиксели, поэтому размер одинаков на
телефоне и планшете. Покрытие — `scripts/check-shape.py`.

## 0243 — характер движения

`ApplicationLoader.onCreate`, рядом с инициализацией стекла. Кривая движения
(`NebulaMenuMotion.response`) настроек не читает: её вызывают на каждом кадре
каждого открытого меню, и она же компилируется в проверочных фикстурах без
Android вокруг. Поэтому выбор не вытягивается из настроек, а проталкивается в
неё — здесь на старте и из `NebulaMotion.setExpressive` при изменении.

По умолчанию остаётся прежнее поведение (Expressive, перелёт до 2,5 %), иначе
менялся бы вид приложения у тех, кто настройку не трогал. «Стандарт» — то же
время и те же концы, но кубический выход без перелёта. Покрытие —
`scripts/check-motion-style.py`.

## 0244 — список чатов карточками

`DialogCell.onDraw`, сразу после проверки видимости и до всей отрисовки
строки: выделение, свайп и архив рисуют поверх подложки теми же координатами,
что и раньше.

Подложка — оттенок поверх того фона, который уже под строкой, а не свой цвет.
В списке чатов может стоять тёмная тема, светлая или обои; собственный цвет
совпал бы с фоном в одних темах и выбился бы в других. Строка архива
пропускается: у неё своя анимация вытягивания.

Содержимое строки не сдвигается — карточка именно подложка. Сдвигать ради неё
аватарки и текст значило бы переверстать строку, у которой размеры и анимации
свайпа считаются от нынешних координат. Покрытие — `scripts/check-shape.py`.

## 0245 — вкладки профиля кнопками

`ScrollSlidingTextTabStrip.dispatchDraw`, перед `super.dispatchDraw`: подложки
ложатся под подписи вкладок, а полоса выделения рисуется позже и остаётся
сверху. Поэтому подложкам не нужно знать, где выделение, и анимация
переключения не меняется.

Оттенок, а не цвет: профиль идёт поверх обоев и градиента шапки, где свой цвет
совпал бы с фоном или выбился. Покрытие — `scripts/check-shape.py`.

## 0246 — эффект удаления

`ChatActivity.supportsThanosEffect` и `getChatThanosEffect`. Распыление у
Telegram уже написано — писать его не нужно, нужно убрать замок. Замков два, и
оба спрашивают `LiteMode.FLAG_CHAT_THANOS`: флаг экономии энергии, который
живёт в чужом экране и гасит распыление заодно с десятком других анимаций.

«Пыль» отменяет только этот флаг. Проверка `ThanosEffect.supports()` остаётся:
эффект считается на GPU, и на железе, которое его не тянет, включать нечего.
«Нет» работает в обе стороны и гасит эффект даже там, где Telegram разрешает.

Проверка требует, чтобы настройку спрашивали **оба** замка: один забытый — и
эффект по-прежнему не появится. Покрытие — `scripts/check-shape.py`.

## 0247 — сжатие у краёв

`DialogsActivity`: `onScrolled` списка чатов и `DialogsRecyclerView.onLayout`.
Двух мест мало по отдельности — прокрутка покрывает движение, вёрстка первый
кадр и возврат на экран; с одной прокруткой список открывался бы с нетронутыми
строками, сжимающимися только после касания.

Эффект применяется преобразованием самой строки, а не правкой её отрисовки:
`DialogCell.onDraw` считает десятки координат и имеет несколько ранних выходов,
и оборачивать всё это в масштаб канвы значило бы влезть в самый горячий путь
списка ради эффекта по краю.

Выключение возвращает строки в исходное состояние явно: список переиспользует
виды, и сжатая до выключения строка иначе осталась бы такой навсегда. Снизу
эффекта нет намеренно — там кончается список, а не экран. Покрытие —
`scripts/check-shape.py`.

## 0248 — выбор шрифта

`AndroidUtilities.getTypeface` — одна воронка, через которую Telegram берёт все
начертания. Подмена здесь охватывает весь интерфейс сразу, а не те экраны, до
которых дошли руки.

Начертание восстанавливается по имени ресурса: его же читает и сам Telegram,
когда собирает свой шрифт. Моноширинные остаются моноширинными — ими набран код
в сообщениях, и обычный шрифт сломал бы выравнивание, ради которого их и
выбирают.

Патч добавляет `nebulaClearTypefaces()`: кэш держит начертания по имени ресурса,
и без сброса смена шрифта подействовала бы только на то, что ещё не нарисовано.
Покрытие — `scripts/check-shape.py`.

### 0249 — многоточие в длинном статусе шапки

`0249-header-status-ellipsis.patch` включает штатное сокращение с многоточием
для `subtitleTextView` в шапке NebulaGram. `SimpleTextView` отводит место
значку записи до сокращения текста: начало строки и значок остаются внутри
капсулы, короткий статус сохраняет центрирование. При отключении шапки
возвращается прежнее затухание Telegram; бегущая строка заголовка не меняется.

Исправлен boolean-setter `setEllipsizeByGradient`: он сравнивал запрошенное
значение с флагом бегущей строки, поэтому отключение затухания игнорировалось.
Теперь проверяется собственный флаг и направление затухания, а изменение
запрашивает повторное измерение текста. `scripts/check-header-status.py`
исполняет реальные фрагменты Java и проверяет переключение режима, резерв
для значка и короткие/длинные подписи с детерминированными метриками текста.
Это проверка логики, а не визуальный тест Android.

### 0250 — обновление историй после разметки шапки

`0250-home-stories-layout-invalidation.patch` вызывает существующий
`updateNebulaHomeTitleLayout()` после размещения текста в `ActionBar.onLayout`.
Метод сначала устанавливает итоговые координаты заголовка, затем уведомляет
`DialogStoriesCell` через уже подключённый callback. Это обновляет отдельный
display list историй при загрузке/повторном измерении шапки без ожидания
следующей анимации или прокрутки. Повторное измерение из callback не запускается.

`scripts/check-home-title-motion.py` воспроизводит отсутствие уведомления на
прежнем коде и проверяет первый проход, загрузку и возврат к прежней геометрии,
порядок обновления координат и отсутствие рекурсивного запроса разметки.

### 0251 — инструменты истории и выделение

`0251-chat-history-and-selection.patch` добавляет вход в `NebulaChatHistoryFragment`
из меню обычного облачного чата. `NebulaHistorySession` читает страницы через
getHistory/getReplies, сохраняет границы темы и аккаунта и поддерживает отмену.
Действия: ИИ-поиск/сводка выбранного числа сообщений, JSON выбранного объёма,
потоковый TXT всей доступной истории и подтверждаемое удаление своих сообщений
пакетами до 100. Защищённые чаты/сообщения не передаются ИИ и не экспортируются.
Медиафайлы не скачиваются. Для ИИ есть отдельное подтверждение передачи данных.

Опциональное снятие лимита выделения касается обычного чата, не режима жалоб.
Нативная пересылка сохраняет разбиение пакетов по 100. Проверки:
`check-selection-actions.py`, `check-chat-history-policy.py`, `check-history-session.py`.

### 0252 — текстовая очередь медленного режима

`0252-slowmode-text-queue.patch` сохраняет штатную отправку и метаданные текста,
но при включённой настройке назначает время отправки через native scheduled
messages. Интервал учитывает серверное ограничение и последнюю резервированную
позицию для пары владелец аккаунта/чат, общей для тем. Очередь доступна в обычном
экране отложенных сообщений. Медиа, пересылки, платные/эфемерные сообщения и
расширенный редактор используют прежнее поведение. Серверные запреты не обходятся.
После отмены отложенного сообщения может остаться свободный интервал в очереди.

### 0253 — края сообщений и подсветка просмотрщика

`0253-message-edges-and-media-ambient.patch` оборачивает рисование одиночного
сообщения в сбалансированное преобразование Canvas (Android 13+), не изменяя
alpha/scale самого View. Альбомы и активные ItemAnimator исключены. Опциональная
подсветка просмотрщика берёт цвета изображения или маленького кадра TextureView
не чаще двух раз в секунду. Для SurfaceView/недоступного bitmap остаётся
подсветка по превью либо отсутствует; редактирование и переходы исключены.

### 0254 — сведения о дате регистрации

`0254-profile-registration-date.patch` добавляет пункт профиля обычного пользователя.
Сначала используется registration_month из Telegram, затем локальный кэш/диапазон
соседних известных ID. Если данных мало, ранняя доступная переписка даёт только
верхнюю границу даты, что явно написано в интерфейсе. Сторонним сервисам ID не
передаётся. Закрытие диалога отменяет запрос; смена владельца аккаунта отсекает ответ.

### 0255 — аккаунт экрана звёзд бота

`0255-bot-stars-explicit-account.patch` добавляет конструктор, назначающий аккаунт
до загрузки статистики. Старый конструктор сохраняет прежний default. Это позволяет
открывать звёзды из новых настроек бота без обращения к другому выбранному аккаунту.

### 0256 — Material 3 и появление текста

`0256-material-header-and-text-fade.patch` добавляет opt-in шапку Android 12+ на
существующем обычном blur-провайдере, без преломления Liquid Glass, с углами 28 dp.
Общая геометрия историй/заголовка сохранена. Отдельная opt-in анимация текста
длится 160 мс, уважает системное отключение анимаций и не накладывается на нативный
переход изменения текста. Canvas восстанавливается при любом выходе из рисования.

Дополнения overlay: импорт TTF/OTF до 8 МБ с проверкой и атомарной заменой,
варианты Monet, настройки ботов и переводов профиля, запрос бизнес-подключения
по ID, явный сброс переносимых настроек. Новые ключи зарегистрированы в каталоге.
Методы ботов сериализуются по публичной MTProto-схеме; `check-bot-api.py` проверяет
порядок полей и варианты ответов, но не заменяет проверку авторизованным ботом.

### 0257 — цвет профиля на всю страницу

`0257-profile-page-color-cards.patch`, `ProfileActivity.java`: после установки фона
списка, в `updatedPeerColor` и при смене темы вызывается
`NebulaProfileStyle.page(listView, peerColor, …)`. При включённом стиле профиля цвет
профиля или коллекционного подарка продолжается ниже шапки на всю страницу, карточки
секций и кнопки действий становятся полупрозрачными плашками этого цвета, фотобаннер
перетекает в него же. Без цвета фон остаётся `windowBackgroundGray`. Строка ID
показывает «ID: 1 694 811 956» и дата-центр («DC: 2, Venus, NLD (Amsterdam)»), по
значку календаря открывается дата регистрации; настройка `profile_dc` теперь включена
по умолчанию. `TextDetailCell`, `ProfileHoursCell`, `ProfileLocationCell`: флаг
`nebulaNoDivider` гасит линию-разделитель на карточках профиля, в остальных списках
поведение прежнее. `AboutLinkCell`: на такой карточке не рисуются сплошная заливка под «ещё»
и нижняя тень текста — на полупрозрачном фоне они проступали тёмной полосой.
Проверка: `check-profile-banner.py` компилирует шапку и кнопки.

поведение прежнее. Проверка: `check-profile-banner.py` компилирует шапку и кнопки.

### Результаты в поле ввода (без нового патча)

Порт «inline results» exteraGram 13.1.1 обходится существующими хуками `0181`
в `ChatActivityEnterView.java`: `nebulaMathHint.update(charSequence)` в
`onTextChanged` и `nebulaMathHint.draw(this, canvas)` в `onDraw` поля ввода.
Номера 0260–0269 зарезервированы за этой работой, но не заняты.
`NebulaMathHint` при первой отрисовке сам вешает свой `TextWatcher` на то же
поле: пробел сразу после «=» заменяется серым результатом, Backspace сразу после
вставки возвращает выражение вместе со спанами. Движок чистый Java:
`NebulaMath` (скобки, степени, функции, проценты, 5k/2m, hex/bin/oct/dec),
`NebulaInlineCurrency` (курсы open.er-api.com раз в сутки, без крипты и звёзд),
`NebulaInlineUnits`, `NebulaInlineTime`. Главный переключатель остаётся
`inline_math`, новые ключи `inline_*` есть в каталоге. Экран
`NebulaInlineResultsFragment` открывается из «Чатов» и из поиска (раздел -62).
Проверка: `check-inline-results.py` исполняет движок и подсказку на реальных примерах.

Две опции из exteraGram, обе выключены по умолчанию, хуков не добавляют:

- `inline_superscript` «Степени надстрочными». `NebulaMath.readSuperscript` читает «2³»,
  «10⁻²», «(1+2)²» как `^(n)`, только если перед ними цифра или «)». Результат в
  экспоненциальной записи показывается как «1,2×10³⁰». При вставке пробелом
  `NebulaMathHint.superscriptPowers` заменяет `^3` на `³` прямо в Editable, с конца строки,
  поэтому остальные спаны не сдвигаются. Backspace возвращает исходное выражение с `^`.
- `inline_world_zones` «Все города и страны», показывается под «Часовыми поясами».
  `NebulaWorldZones` подключается после встроенного списка и смещений UTC. Знает любой
  город из `TimeZone.getAvailableIDs()` и страны по названию на английском и русском
  (`Locale.getDisplayCountry`). Страна с несколькими поясами берёт пояс столицы или главного
  города, например США — Нью-Йорк.

### 0270 — фильтры медиа в поиске по чату

`0270-chat-search-media-filters.patch`. `MediaDataController.searchMessagesInChat`:
оба `messages.search` (основной и счётчик объединённого диалога) берут фильтр из
`NebulaSearchMediaFilters.filter(currentAccount, guid)` вместо
`TL_inputMessagesFilterEmpty`. `ChatActivity.createSearchContainer` (кроме
`MODE_SEARCH`) добавляет в `chatInputViewsContainer` ряд чипов «Фото и видео /
Файлы / Ссылки / Музыка / Голосовые / GIF»; он сам держится над панелью поиска через
pre-draw и повторяет её видимость и прозрачность. Выбор — один фильтр (схема
принимает один `MessagesFilter`): `PhotoVideo`, `Document`, `Url`, `Music`,
`RoundVoice`, `Gif`. Он сочетается с «от пользователя» и с текстом запроса; без
текста поиск идёт по одному фильтру. Состояние привязано к паре аккаунт + `classGuid`,
так что поиск в другом чате того же аккаунта его не наследует; `onSearchCollapse`
сбрасывает его без запроса. Проверка: `check-exera-features.py`.

### Ответы с таймкодом и поиск по отправителю

| Патч | Файл апстрима | Якорь | Назначение | Добавлено / удалено |
|---|---|---|---|---|
| `0442-media-reply-search.patch` | `MediaDataController.java` | `searchMessagesInChat; nebulaEndSearch` | Отменяет предыдущий поиск этого экрана и не принимает запоздалый результат старого фильтра/автора на границе миграции группы. | +22 / −1 |
| `0442-media-reply-search.patch` | `MessageObject.java` | `applyTimestampsHighlightForReplyMsg` | Разрешает штатные ссылки времени для ответов на обычные видеосообщения-кружки. | +1 / −1 |
| `0442-media-reply-search.patch` | `ChatActivity.java` | `replyLayout; searchUserMessages; onCaptionCleared; video/audio seek` | Вставляет время в ответ на доступное медиа. Кнопка автора сохраняет тип, текст, область поиска; выбор пользователя не становится текстом запроса. | +97 / −28 |

### 0271 — поиск по картинке во встроенном браузере

`0271-photo-viewer-image-search.patch`, `PhotoViewer.java`: пункт меню
`gallery_menu_nebula_image_search` (id 270) «Поиск по картинке», виден для фото
(не видео) с загруженным кадром — проверка в `onShowSubMenu`. Своего поиска по
картинке до этого не было. `NebulaImageSearch` спрашивает Google Lens или Яндекс
Картинки, только после выбора пережимает показанный кадр в JPEG ≤1280 px, закрывает
просмотрщик и загружает: Lens — multipart `encoded_image` на `/v3/upload`, берётся
`Location` редиректа (только https-хосты google.com); Яндекс — сырой JPEG на
`images-apphost/image-download`, из JSON берутся `url` и `cbir_id`. Результат
открывается через `Browser.openInTelegramBrowser`. Это неофициальные эндпоинты; с
машины разработки их ответ проверить не удалось, поэтому при любом отказе
открывается страница загрузки самого сервиса. Разбор ответов —
`NebulaImageSearchLinks`, его проверяет `check-exera-features.py`.

### 0272 — наборы эмодзи из реакций и кнопок

`0272-message-menu-emoji-packs.patch`, `ChatActivity.createMenu`: строка «Сообщение
содержит эмодзи из N наборов» теперь учитывает и кастомные реакции сообщения, и
иконки (`KeyboardButtonStyle.icon`) его инлайн- и обычных кнопок —
`NebulaEmojiPacks.addExtra` после наборов из текста, без дублей. Берутся только уже
загруженные документы (`AnimatedEmojiDrawable.findDocument`), меню ничего не
запрашивает. Долгое нажатие на строку — список «Обновить все наборы» и по набору:
`messages.getStickerSet` с `hash = 0` и `putStickerSet`, итог в булетине.

### «Отправлено с» для голосовых и кружков (без патча)

Полностью в overlay: `NebulaMessageDetails` (Инструменты Nebula → Подробности)
добавляет поле «Отправлено с» для голосовых и кружков. Платформы в протоколе нет,
`NebulaSentFromRules` смотрит только атрибуты документа, как их собирают исходники
на нашем пине: кружок Android — `supports_streaming` и нет имени файла; кружок iOS —
`FileName "video.mp4"` и нет `supports_streaming`; остальное — «не определить».
Голосовые Android и iOS одинаковы (`audio/ogg`, waveform, без имени файла), поэтому
различаем лишь «запись в приложении Telegram» и «нестандартную загрузку» (нет
waveform, есть имя файла или не ogg — боты, скрипты, сторонние клиенты). Форки
наследуют отпечаток своего приложения; Desktop и Web не сверялись. Проверка:
`check-exera-features.py`.

### 0280 — плеер Material 3 Expressive

`0280-expressive-music-player.patch`, `AudioPlayerAlert.java`: в конце конструктора
`NebulaMusicPlayer.install(this, containerView, optionsButton, repeatButton, account)`
кладёт поверх листа полноэкранный слой, если включена настройка
`expressive_player` (`nebula_media_settings`, по умолчанию выключена). Возвращает
`null`, если настройка выключена, — тогда лист Telegram не меняется. В `onMeasure`
слой получает тот же отрицательный отступ, что и `blurredView`; в
`onInterceptTouchEvent` касание по слою не считается касанием вне листа; `dismiss()`
снимает подписки слоя. Воспроизведение, очередь, меню «Ещё» и порядок треков остаются
у Telegram: кнопки слоя вызывают `MediaController` и открывают `optionsButton` /
`repeatButton`. Кнопка «Очередь» показывает исходный лист с плашкой «Плеер» для
возврата.

Слой: фон-градиент из `Palette` обложки с анимацией 650 мс между треками, обложка во
всю ширину с углами 28 dp (сжимается на паузе), волновая шкала
`NebulaWaveSeekBar` (волна только во время игры), кнопка воспроизведения меняет
форму квадрат ↔ пилюля. Тексты: `NebulaMusicService` → lrclib.net (`/api/get` по
исполнителю, названию и длительности, затем `/api/search`), синхронный LRC
разбирает `NebulaLrc`, `NebulaLyricsView` центрирует и подсвечивает текущую строку,
нажатие на строку перематывает. Обложки: iTunes Search API, совпадение по названию,
исполнителю и длительности (±10 с), 1200×1200. **Живые обложки Apple Music не
реализованы:** анимированная обложка доступна только через Apple Music API с
токеном разработчика, поэтому используется статичная обложка высокого разрешения.
Оба сетевых запроса — отдельные тумблеры `player_lyrics` и `player_apple_covers`,
выключены по умолчанию, в настройках указано, куда уходит запрос; ответы и промахи
(промах — на 3 дня) кэшируются в `cacheDir/nebula_music`.
Проверка: `check-music-lyrics.py` (LRC, смещения, запросы и ответы lrclib, выбор обложки iTunes).

### 0281 — встроенный просмотр PDF

`0281-pdf-viewer.patch`, `AndroidUtilities.java`: `openDocument`,
`openForView(MessageObject, …)` и `openForView(File, …)` сначала вызывают
`NebulaPdfViewer.open(…)`. Он берёт файл, только если включена настройка
`pdf_viewer` (по умолчанию включена), имя или MIME говорят о PDF и файл начинается с
`%PDF-`; иначе возвращает `false` и Telegram открывает файл как раньше.
`NebulaPdfViewerFragment`: `PdfRenderer` на одном фоновом потоке, страницы в
`RecyclerView` рендерятся лениво в `LruCache` (1/6 памяти), щипок и двойное касание
масштабируют до 4×, после приближения страницы перерисовываются в двойном разрешении,
счётчик страниц внизу, в шапке «Поделиться» и «Открыть в другом приложении». Для
сообщений с `noforwards` эти кнопки скрыты и окно получает `FLAG_SECURE`. Защищённый
паролем или повреждённый PDF открывается внешним приложением, как раньше.

### Перевод через Google, Microsoft и Яндекс (без патча)

Только overlay: `NebulaWebTranslation` подключён в `NebulaTranslationClient` как ещё три
движка живого перевода (`live_translation_web`). Google получает каждый стилевой
отрезок отдельно; Microsoft (`textType=html`) и Яндекс (`format=html`) — одно
сообщение с отрезками в `<span id="nN">`, которое переводится целиком с контекстом.
Сущности (жирный, курсив, ссылки, премиум-эмодзи) переносятся через
`NebulaTranslationFormat`; если сервис переставил или потерял `span`, перевод
повторяется по отрезкам. Проверка: `check-web-translation.py`.

### 0290–0293 — возможности exteraGram 13.1.1

`0290-menu-drag-select.patch`: `ActionBarPopupWindow` после каждого показа
(`showAsDropDown` ×2, `showAtLocation`) зовёт `NebulaMenuDrag.shown(this)`;
`LaunchActivity.dispatchTouchEvent` отдаёт касание `NebulaMenuDrag.intercept`.
Если меню показано, пока палец на экране (удержание сообщения, `ItemOptions`,
долгое нажатие на кнопку), сдвиг дальше 10 dp отменяет касание экрана под меню,
подсвечивает `ActionBarMenuSubItem` под пальцем и нажимает его при отпускании
обычным `performClick`. Отпускание без сдвига оставляет меню открытым, как раньше.
`ActionBarMenuItem`: протяжка вниз от кнопки с подменю открывает его для всех
кнопок, а не только с `showSubmenuByMove`. Настройка `menu_drag_select` (вкл.).

`0291-tab-bar-springs-and-scroll.patch`: `GlassTabView` масштабирует подложку
выбора и нажатую вкладку пружинами `SpringAnimation` (`NebulaTabSpring`,
настройка `tab_springs`, вкл.); цвет по-прежнему ведёт аниматор Telegram.
`DialogsActivity`: прокрутка первой страницы списка идёт в `NebulaTabScroll`,
а `checkUi_mainTabsVisible` учитывает его. В апстриме 13.1.1 панель при прокрутке
не прячется вовсе, поэтому скрытие — опция `tabs_hide_on_scroll` (выкл.) с порогом:
72 dp непрерывно вниз, чтобы спрятать, 32 dp назад или начало списка — чтобы
показать; смена направления обнуляет путь. Подписи вкладок (`tab_labels`) не тронуты.

`0292-tablet-resizable-panes.patch`: `AndroidUtilities.getTabletLeftFragmentSize`
передаёт свою ширину в `NebulaTabletPanes.leftWidth`; без сохранённой доли она не
меняется. Корневая раскладка планшета в `LaunchActivity` перехватывает касание в
10 dp от границы панелей и тянет её (`NebulaTabletPanes.Divider`), рисуя ручку.
Хранится доля ширины содержимого (`tablet_left_fraction`), зажатая в 0.22–0.62 и
так, чтобы левая панель была не уже 280 dp, а правая — 360 dp.

`0293-round-camera2-zoom-slider.patch`: в Telegram 13.1.1 новый движок кружков
`InstantCameraView2` (`RoundVideoSession`) сделан на Camera2, не на CameraX;
зависимость CameraX у NebulaGram своя и прежний движок уже ходит через
`NebulaCameraXSession`. Экспозиция в новом движке уже была; теперь у него и
`NebulaZoomSlider`: диапазон 1…`getMaximumZoomRatio()`, значение уходит в
`session.setZoom` долей, щипок Telegram синхронизирует ползунок.

Без патчей, в overlay: кнопки профиля пилюлями Material 3 с тональной заливкой
(`profile_m3_buttons`, выкл.; поверх тона цвета профиля из `NebulaProfileArt.Actions`)
и лента выбранных каналов (`NebulaFeed*`): вкладки категорий, порядок
перетаскиванием, глазок скрытия, выбор каналов; хранится на устройстве.
Проверка: `check-extera-ui.py`.

### 0258 — панель форматирования по требованию

`0258-formatting-toolbar-on-demand.patch`, `ChatActivityEnterView.java`: рядом с созданием
`NebulaFormattingToolbar` в `messageEditTextContainer` добавляется кнопка «Aa»;
`ChatActivityEditTextCaption.onSelectionChanged` сообщает панели о выделении;
`updateFieldRight` ставит «Aa» сразу за текстом и сужает поле на её ширину, только пока она
видна. Панель больше не стоит постоянно над открытой клавиатурой: она выезжает, когда
выделен текст, или по нажатию «Aa». Ручное открытие сбрасывается после отправки и при
скрытии клавиатуры. Уже применённые к выделению форматы подсвечены.

### 0259 — тон страницы из фотобаннера

`0259-profile-banner-page-tone.patch`, `ProfileActivity.java`, инициализатор шапки
`NebulaProfileArt.Hero`: шапка передаёт снимок баннера в
`NebulaProfileStyle.bannerPage`. У профиля без своего цвета, но с фотобаннером, страница,
карточки и переход баннера берут тон из среднего цвета снимка (ночью затемнённый, днём
высветленный). Пересчёт идёт только при смене снимка; цвет профиля всегда главнее.

### 0294 — адаптивная шапка везде, разделённое меню, размытые сообщения

`0294-adaptive-header-split-menu-message-blur.patch`:

- `ChatActivity.java`, аватар чата: при адаптивной шапке нажатие на аватар открывает меню
  чата и в «Избранном». `NebulaChatStyle.header` включает плавающую шапку для «Избранного»
  (классическая остаётся только без адаптивной шапки). Комментарии, подчаты «Избранного» и
  отложенные сообщения передают `avatarContainer` в `setChatAvatarContainer` — компактная
  центрированная капсула названия между отдельными «назад» и меню, как в треде комментариев.
- `ChannelAdminLogActivity.java`: журнал действий получает ту же капсулу названия.
- `ChatActivity.java`, нижняя панель канала: центральная кнопка открывает обсуждение, только
  пока на ней написано «Обсуждение» (`nebulaDiscussionShown`). Раньше данные чата могли
  прийти между раскладкой и нажатием, и «Выключить звук» уводил в комментарии.
- `ChatActivity.java`, меню сообщения: `NebulaMessageMenuSplit.row` выносит «Ответить»,
  «Копировать», «Изменить», «Переслать» и «Копировать ссылку» в строку иконок под списком
  (минимум две иконки и хотя бы один пункт в списке, иначе меню прежнее). Пропущенные ячейки
  `scrimPopupWindowItems` теперь допускают `null` при смене темы. `NebulaMenuPop` —
  появление в стиле Cherrygram: масштаб 0.72→1 с лёгкой пружиной от края, ближайшего к
  сообщению, и проявление; при нём жидкий морф выключен. Оба переключаются в «Меню сообщения».
- `MessageDrawable.draw`: при включённых «Размытых сообщениях» заливка пузыря заменяется
  размытыми обоями (`Theme.getNebulaServiceBitmap()` — та же размытая копия, что у служебных
  плашек) и полупрозрачным цветом пузыря. Без обоев-картинки/градиента или в Lite-режиме
  копии нет, и пузыри остаются сплошными. Быстрый путь с кэшированным фоном в этом режиме
  пропускается.

`NebulaBadgeSheet` — нижний лист значка вместо диалога; добавлены значки «Донатер»,
«Спонсор», «Модератор» (`design/badges/roles.json`, Android и iOS генерируются вместе).

## 2026-11-08 — Telegram 13.2.1 (7291)

Пин `vendor/telegram-android` переведён с `3de37c8c` (13.1.1) на `7be672ea` (13.2.1).
Серия собрана коммитами поверх 13.1.1 и перенесена `git rebase --onto` с трёхсторонним
слиянием; файлы патчей сгенерированы заново из перебазированных коммитов.

Что изменил апстрим и как это учтено:

- «Стекло» переписано: `blur3/source/*` и `BlurredBackgroundDrawableRenderNode` удалены,
  источники теперь `org.telegram.utils.glass.source.GlassSource*`, обводку рисует `GlassRim`.
  Оверлей переведён на `GlassSourceColor` / `GlassSourceRenderNode` (API совпадает).
  `0080-reuse-blur-effects` и хук силы размытия из `0062`/`0083` перенесены в новый
  `0295-glass-blur-settings-13-2.patch` (`GlassSourceRenderNode.setBlur`: своя сила, лимит
  облегчённого стекла, кэш эффекта). Защита от обводки нулевой ширины из `0202` не нужна:
  `GlassRim.hasStroke` сам пропускает ширину ≤ 0,05.
- `0138-home-glass-initial-capture` удалён: апстрим перестроил захват главного экрана.
- `SectionsScrollView` переписан (интервалы, маска углов): в `0013` заново добавлены
  `setSectionRadius` и `setSectionBackground`; при своей отрисовке секций маска углов не рисуется.
- `ActionBar.dispatchDraw` получил ветку `centerTitleAndGlass` (простые экраны на стекле);
  вся наша логика стеклянной капсулы шапки живёт в её `else`.
- В профиле `nameTextView`/`onlineTextView` больше не массивы; хуки значков, ширины имени
  и цвета страницы перенесены на одиночные виды, цвета темы — в `themeDelegateThemeColors`.
- Цвета привязаны через `ThemeBind`: наши цвета применяются поверх.
- `LiquidGlassEffect` держит пул эффектов по фазе пикселя: при выключенном преломлении
  обновляются только униформы, эффект публикуется один раз при включении.

`0296-telegram-13-2-adaptations.patch` — правки, которые нельзя было вписать в старые патчи
без каскада конфликтов: потерянные при слиянии скобки (`ChatActivity`, `ProfileActivity`,
`PopupSwipeBackLayout`, `BlurredBackgroundDrawable`), блок захвата нижних папок перед
`setupRenderNodes`, ветка стеклянной капсулы шапки целиком, `nameTextView[...]` → вид.
Регрессии обновлены под новые сигнатуры (`ChatMessageTransitionParams`, `LiquidGlassEffect.update`,
ширина статьи с боковым меню `SIDE_MENU_WIDTH + 4`).


### 0297 — размытый номер в профиле

`ProfileActivity`: строки «Телефон» (`phoneRow`) и «Номер» (`numberRow`) больше не убираются
настройкой `hide_profile_phone` («Размывать номера телефонов»): номер стоит на месте и размыт
(`NebulaPhoneBlur`: `RenderEffect` на Android 12+, `BlurMaskFilter` раньше). Первое нажатие
показывает номер на 15 секунд, следующее работает как обычно. Перед привязкой любой
`TextDetailCell` размытие снимается, чтобы переиспользованная ячейка не осталась размытой.

Без патча: кнопка «A» форматирования ставится между текстом и смайликом в поле «как в iOS»
(`NebulaComposerStyle.prepare` находит её через `registerFormatToggle`);
раньше она стояла по родному отступу поля и ложилась на смайлик. Ролевые значки нарисованы
заново в одном стиле (печать с волнистым краем, цвет роли, белый символ), описания значков —
без точки в конце.

### 0298 — компиляция на 13.2.1

Первая полная сборка 13.2.1 нашла обращения к удалённому API: обновление размытия в
`ChatActivity` и `DialogsActivity` идёт через `GlassEngine.invalidate()` (вместо
`invalidateMergedVisibleBlurredPositionsAndSources` и `blur3_InvalidateBlur`), стеклянные кнопки
профиля берут `scrimBlur3Factory` (фабрики `iBlur3FactoryLiquidGlass` в профиле больше нет),
`MediaActivity` — полное имя `Canvas`, в `RecyclerListView` возвращён открытый `setSections`
с собственной отрисовкой секций для карточек профиля. Оверлей: движок кружков читает
`InstantCameraViewBase.isCamera2Enabled`, флага `roundVideoRecorder2Allowed` больше нет.
`buildSrc/settings.gradle.kts` (оверлей) берёт инструменты Kotlin из Maven Central.

### 0299 — свои углы у карточек профиля

В 13.2.1 профиль переведён на `BitmapSectionsItemDecoration`: она закрашивает углы секций
цветом фона темы, а под окрашенной страницей NebulaGram это давало чёрные квадраты за
скруглением карточки. При включённом стиле профиля список остаётся на прежней отрисовке
секций (`setLegacySections(true)`), где скругление рисует сама карточка `NebulaProfileArt.Surface`.

Без патча: значок у имени в профиле стал крупнее (20 dp) и получил фон, как в exteraGram, —
мягкое «дышащее» свечение цвета значка и три искорки на медленной орбите; при выключенных
системных анимациях рисуется неподвижно.

Без патча (8 ноября, позже): «A» больше не стоит в поле ввода. Это круглая плавающая
кнопка над правым краем поля (`NebulaFormattingToolbar.FloatingOpener`, живёт в
`SizeNotifierFrameLayout` экрана чата и на каждом кадре встаёт над полем ввода). По нажатию
панель форматирования раскрывается из-под кнопки влево с лёгкой пружиной (скруглённая
маска растёт от правого края), кнопка становится «✕»; повторное нажатие сворачивает панель
обратно. Полю ввода больше не нужно уступать место кнопке.

### 0300 — заголовок профиля в границах экрана

`0300-profile-title-bounds.patch`, `ProfileActivity.java`: центрирование названия и подписи в
`needLayout` и в расчёте после анимации открытия не даёт им уйти левее 16 dp от края экрана;
во втором расчёте ширина текста ограничена экраном так же, как в первом. Раньше заголовок
группы с длинной подписью мог съехать влево и обрезаться.

### 0301 — «A» над кнопкой голосового

`0301-formatting-opener-anchor.patch`, `ChatActivityEnterView.java`: рядом с созданием панели
форматирования передаёт ей `sendButtonContainer` как опору. Плавающая «A» встаёт ровно по
центру над кнопкой отправки/голосового, а не со сдвигом от края поля.

### 0302 — медиа на цвете страницы профиля

`0302-profile-media-on-page-colour.patch`, `SharedMediaLayout.java`, `MediaPage.drawPageBackground`:
сплошная заливка `windowBackgroundGray` пропускается, когда страница профиля окрашена
(`NebulaProfileStyle.pageColor` не ноль). Цвет профиля идёт под вкладками и сеткой медиа без
перехода в чёрный; на обычном профиле заливка прежняя.

### 0303 — стекло профиля видит цвет страницы

`0303-profile-glass-sees-page-colour.patch`, `ProfileActivity.java`: в снимок для стекла шапки
сначала рисуется цветной фон страницы (`NebulaProfileStyle.PageBackground`), а заливки перехода
к медиа (`gapPaint`, `captureFillPaint`) берут цвет страницы вместо `windowBackgroundGray`. Раньше
стекло над цветной страницей размывало пустоту и резко темнело при прокрутке.

### 0304 — общая подложка кнопок выбора

`0304-selection-actions-solid.patch`, `ActionBar.java`, после `nebulaSelectionGlass.drawActions`:
поверх стекла кнопок действий рисуется плотная подложка цвета меню (`NebulaMenuPalette.surface`,
86 %). Кнопки «изменить / скопировать / удалить» больше не перекрашиваются в цвет того, что под
ними, и не чернеют над тёмными обоями.

### 0305 — ряд плавающей «A»

`0305-formatting-opener-row.patch`, `ChatActivityEnterView.java`: `calculateIslandTotalHeight` и
`getNebulaFormattingHeight` добавляют `NebulaFormattingToolbar.openerRow()` — ряд «A» над полем,
ещё не занятый самой панелью. Список сообщений поднимается на эту высоту, и кнопка не ложится
поверх последнего сообщения. Отступ поля (`nebulaFormattingHeight`) и проверка анимации вылета
текста от ряда не зависят.

## 2026-11-12 — Telegram 13.2.2 (7303)

Пин `vendor/telegram-android` переведён с `7be672ea` (13.2.1) на `21f7d109` (13.2.2).
Серия из 273 патчей собрана коммитами на 13.2.1 и перенесена ребейзом; все файлы
патчей перегенерированы из этой истории. Апстрим вынес исходники `twidget` и
`widget-sandbox` в подмодули, добавил отдельный процесс движка виджетов и анимацию
заголовка профиля из шапки чата. Конфликты:

- 0002 — `NebulaLink.init` стоит после нового раннего выхода для процесса
  `WidgetEngineService`: ядро не запускается в изолированном процессе.
- 0013 — масштаб имени при открытии профиля идёт от размера заголовка чата
  (`getPreviousHeaderTextScale`) к `NebulaProfileStyle.titleScale(1f, …)`,
  в остальное время — `titleScale(diff, …)`.
- 0062, 0176, 0294 — после `showAtLocation` меню сообщения сохраняется новый
  `keepScrimPopupAboveKeyboard`, наши анимации появления остаются следом.
- 0186 — в `RoundVideoCameraController` апстрим убрал `previewSize`; поле и
  присваивание выпали, `nebulaOptions` остался.
- 0239 — анимация входящего заголовка берёт новую `titleAlpha` апстрима.

### 0310 — акцент из аватарки или обоев

`0310-picture-accent-watch.patch`, `LaunchActivity.java`, `onCreate`, сразу после
`NebulaTheme.applyMaterialYou(this)`: вызов `NebulaPictureTheme.start()`. Он подписывается на
`didSetNewWallpapper`, `activeAccountChanged` и на `updateInterfaces` / `mainUserInfoChanged` /
`fileLoaded` аккаунтов, чтобы при смене аватарки или обоев заново прогнать androidx Palette и
обновить акцент. Сам акцент передаётся Telegram прежним путём Material You
(`NebulaTheme.applyMaterialYou` → `ThemeAccent.accentColor`), только источником выступает
картинка; выбор цвета — `NebulaPictureAccent`, проверка — `scripts/check-picture-accent.py`.

### 0320 — повтор отложенного сообщения не теряется

`0320-schedule-repeat-survives-callers.patch`. В 13.2.1 окно даты (`AlertsCreator.createScheduleDatePickerDialog`)
уже предлагает повтор, и сервер принимает его в `schedule_repeat_period` (только Premium — замок в окне
остаётся штатным). Но стикеры, геопозиция, опросы, контакты, фото из пикера, голосовые и ответы инлайн-ботов
передают дальше только дату. `AlertsCreator.java`, перед `didSelectDate`: выбор запоминается в
`NebulaScheduleRepeat.remember` (0, если чип повтора не показан). `SendMessagesHelper.sendMessage(SendMessageParams)`:
`scheduleRepeatPeriod` берётся из `NebulaScheduleRepeatNotice.forSend` — запомненный выбор, если вызывающий передал 0,
а сообщение идёт в тот же диалог на ту же секунду в течение 10 минут после выбора. У `messages.sendMultiMedia` поля
повтора в схеме нет: для элементов альбома (`params.groupId`) повтор обнуляется, чтобы на них не рисовался значок
повтора, и всплывает сообщение, что альбом уйдёт один раз. Проверка: `check-schedule-repeat.py`.

### 0321 — кнопка «Запланировать публикацию»

`0321-story-schedule-sheet.patch`, `StoryPrivacyBottomSheet.java`: в `Page` под кнопками добавлена
`nebulaScheduleButton`; она видна на странице `PAGE_TYPE_SHARE`, если `nebulaAllowSchedule(true)`, и не в правке
и не в эфире. Нажатие открывает окно даты (`NebulaStorySchedule.pick`) и затем вызывает тот же `onButton1Click`,
что и «Опубликовать». Обычная кнопка сначала вызывает `NebulaStorySchedulePlan.disarm()`.

### 0322 — StoryRecorder откладывает вместо отправки

`0322-story-schedule-recorder.patch`, `StoryRecorder.java`: в цепочке окна публикации
`.nebulaAllowSchedule(NebulaStorySchedule.schedulable(outputEntry))`; в `uploadInternal` выбранное время
(`NebulaStorySchedulePlan.take`) отдаёт каждую историю в `NebulaStorySchedule.schedule` вместо `uploadStory`.
У `stories.sendStory` в схеме нет `schedule_date`, поэтому история хранится черновиком Telegram и публикуется телефоном.

### 0323 — черновики отложенных историй отдельно

`0323-story-schedule-drafts.patch`, `DraftsController.load`: черновик, записанный в очередь, забирает
`NebulaStorySchedule.adopt` и не показывает в общем списке; после чтения базы — `NebulaStorySchedule.draftsLoaded`.

### 0324 — будильник публикации

`0324-story-schedule-wake.patch`: `AndroidManifest.xml` — `SCHEDULE_EXACT_ALARM` и приёмник
`NebulaStoryScheduleReceiver` (свой будильник, `BOOT_COMPLETED`, `MY_PACKAGE_REPLACED`);
`LaunchActivity.onResume` — `NebulaStorySchedule.onWake()` переставляет будильник и публикует пропущенное.
Проверка: `check-story-schedule.py`.

### 0330 — локальные заметки в профиле

`0330-profile-local-notes.patch`, `ProfileActivity.java`: строка `nebulaNoteRow` после родной
`noteRow` у пользователей и после `nebulaIdRow` у групп и каналов (`NebulaNotes.row`). Заметка
хранится на устройстве для каждого аккаунта отдельно и по желанию синхронизируется страницами
`#NebulaGramNotesV1` в «Избранном» (`NebulaNoteDocument`, своя метка, не пересекается с
`#NebulaGramSettingsV1`). Контакты используют родную заметку Telegram: пустая строка открывает
`ContactAddActivity` с `focus_notes`, а при уже заданной родной заметке своя строка не показывается.
Тип ячейки, привязка, клик, долгое нажатие и `fillPositions` повторяют родную `noteRow`.

### 0331 — «Кратко о пропущенном»

`0331-chat-missed-summary.patch`, `ChatActivity.java`: после `floatingDateView` создаётся
`NebulaMissed.attach` — плашка над сообщениями при 30+ непрочитанных (состояние диалога
снимается при открытии). `updateChatListViewTopPadding` ставит её на высоту плавающей даты и
прячет, пока дата видна; `onFragmentDestroy` отменяет запросы. Функция выключена по умолчанию
(`missed_summary` в настройках ИИ), отправляет только текст и подписи — не медиа — не больше
200 сообщений и 12 000 символов (`NebulaMissedPrompt`) через `NebulaAiReplacements.request`, а без
настроенного сервиса открывает настройки ИИ.

### 0340 — пересылка: смена получателя, список чатов, поиск

`0340-forward-recipient-and-search.patch`:

- `ChatActivity.nebulaDidSelectDialogs`: когда «Изменить получателя» открывает другой чат и
  `nebulaShowForwardDraft` переносит туда черновик, исходный чат вызывает
  `nebulaDropMovedForwardDraft()` — `updateForward(null, dialog_id)` и `fallbackFieldPanel()`, как
  кнопка «Отменить пересылку». Раньше исходный чат оставался в стеке с той же пересылкой. Если
  выбран тот же чат или несколько получателей, работает прежний код.
- `MessagesController.sortDialogs`: архивные чаты (`folder_id == 1`, `canAddToForward`) идут в
  `dialogsForward` после основных. Telegram брал в список пересылки только `folder_id == 0`, а
  `ShareAlert` — и архив; из одного окна чат находился, из другого — нет. Папки (`dialogFilter.dialogsForward`)
  не меняются.
- `DialogsActivity`: настройка «Скрыть Все чаты» (`hide_all_chats`) не действует при `onlySelect` —
  в окне выбора без вкладки «Все чаты» видны только папки.
- `DialogsSearchAdapter`: строки `NebulaSettingsSearch` больше не добавляются в глобальный поиск
  чатов. Поиск в настройках (`ProfileActivity`, `NebulaSettingsSearch.append`) их показывает, как раньше.

Проверка: `check-forward-archive-fixes.py`.

### Запуск NebulaLink

Если туннель в прошлый раз поднимался сам
(`tunnel_autostart`), записанный прокси при запуске не снимается — ядро поднимет тот же порт, и
Telegram не переподключается дважды. Прокси снимается, если ядро не стартовало, автоподключение
выключено, порт другой, `tunnel.start` не удался или туннель не подключился за 30 секунд.

Проверку выполняет `check-sync-hot-path.py`.

`0350-feed-subtitle-home-stories-profile-band.patch`:

- `ActionBar.onLayout`: подпись (`subtitleTextView`) под центрированным заголовком
  (`nebulaCenterTitle()`) ставится по той же геометрии `NebulaHomeTitleGeometry.left`, что и сам
  заголовок. Раньше она оставалась у `textLeft` — «2 канала» в «Ленте» висело под кнопкой «назад».
- Стопка аватарок у заголовка списка чатов не шире, чем оставляет текущий текст заголовка.
  `ActionBar.dispatchDraw` начинается с `nebulaClampHomeStories()`: `nebulaHomeLiveStories()`
  меряет полный текст заголовка (`measureText`) и при нехватке места уменьшает
  `nebulaHomeVisibleStories`, после чего зовёт `updateNebulaHomeTitleLayout()`. Кроме того,
  `setTitleOverlayText` при смене текста без анимации на главном экране вызывает
  `requestLayout()`. Раньше текст «Подключение к NebulaLink…» менялся без нового замера, и
  стопка из трёх аватарок закрывала его начало. Методы, которые вырезают
  `check-home-title-motion.py` и `check-reference-home-header.py`, не менялись.
- `ProfileActivity.TopView.onDraw`: если у страницы профиля есть тон из фото
  (`NebulaProfileStyle.pageColor(listView) != 0`), а шапка залита обычным серым фоном окна,
  свёрнутая шапка заливается этим тоном. Раньше под заголовком и кнопками «Чат/Звук/Звонок/Видео»
  появлялась чёрная полоса, и при сворачивании фото шапка «мигала» в чёрное. Чёрный фон
  раскрытой галереи (`Color.BLACK`) не трогается.

Без патча: лента (`NebulaFeedFragment`) склеивает альбом (общий `grouped_id`) в один пост с
превью и меткой «N медиа», показывает превью видео и GIF с меткой длительности и не выводит под
превью голые подписи «Видео»/«Альбом». Плавающая «A» (`NebulaFormattingToolbar.FloatingOpener`)
считает свёрнутое положение от поля ввода (`+ reservedHeight`), а не от верха композера, который
во время сворачивания панели ещё выше на её ряд: кнопка больше не подпрыгивает на последнее
сообщение. Остаток панели гаснет под «A», значок меняется без поворота на 90°.
Когда «A» должна пропасть (клавиатура убрана), она скрывается сразу, без затухания: ряд под ней
в списке сообщений освобождается в тот же кадр, и гаснущая кнопка ложилась поверх последнего
сообщения. Подписи «Ленты» дополнительно задано центрирование текста (`setGravity(CENTER)`).

`0351-home-stories-follow-row-profile-settle.patch`:

- `DialogStoriesCell.dispatchDraw` (главный экран): начальная точка подъёма кольца историй — ряд
  там, где он сейчас (`getY() + recyclerListView.getTop() + …`), без прежней поправки
  `+ dp(HEIGHT_IN_DP) * progress`, которая держала старт на месте ряда до прокрутки. Из-за неё
  собранная маленькая стопка висела над уехавшими под неё чатами, а заголовок уже сдвигался под
  стопку, которой рядом с ним ещё не было. Чтобы кольцо, едущее вместе с рядом, не задело
  заголовок и «Изм.», центр проходит через `NebulaHomeTitleGeometry.clearCenterY`: пока кольцо
  по горизонтали заходит на заголовок (или на «Изм.»), оно плавно (за 3 dp до касания) удерживается под
  полосой шапки; у собранной стопки запас около 5 dp, так что в покое удержание выключено. Модель в `check-home-header-motion.py` считает тот же путь.
- `ProfileActivity.settleHeader`: доводка шапки после отпускания до ряда кнопок идёт ровным
  `EASE_OUT` за 360 мс (до полного сворачивания — 260 мс) вместо `EASE_OUT_QUINT` с длительностью
  по расстоянию, который проходил почти весь путь за первые ~100 мс.

Без патча: плавающая «A» на время отправки (поле очистилось одним изменением с длины больше
одного символа) гаснет за 90 мс и возвращается через 380 мс, чтобы не ложиться поверх
улетающего сообщения (`FloatingOpener.stepAside`).

### 0360 — анимация загрузки медиа

`0360-expressive-media-progress.patch`:

- `MediaActionDrawable.draw`: обе дуги прогресса (у значка отмены и у `ICON_EMPTY`/`ICON_CANCEL_PERCENT`)
  идут через `NebulaShapeProgress.draw(canvas, rect, animatedDownloadProgress, downloadRadOffset, paint,
  isMini, exit, check)`. При выборе Telegram метод возвращает `false`, и дугу рисует Telegram.
  Это исходный вариант. В «Оформлении» доступен живой предпросмотр всех пяти стилей: Telegram,
  Expressive, «Сегменты», «Орбита» и «Волна». Expressive меняет форму контура через `NebulaMotionShapes`.
- Финал Expressive: переход `ICON_CANCEL → ICON_NONE` держится `NebulaShapeProgress.finishDuration` (560 мс вместо
  220), фигура за это время расправляется в круг с лёгким «вдохом», а на фото и видео поверх рисуется
  галочка и гаснет. Переход в `ICON_CHECK`, `ICON_PLAY` и прочие — без галочки, у них своя иконка.
- Процент Expressive: `NebulaShapeProgress.drawPercent` — плашка «42%» под кругом, только когда
  `nebulaOnMedia`. Флаг выставляет `RadialProgress2.draw` по цвету круга
  (`key_chat_mediaLoaderPhoto` — значок поверх фото или видео); у файлов размер уже подписан.
- «Уменьшение движения» (`NebulaGlass.reduced()`): фигура стоит одна, без перетекания и «вдоха».
- Неопределённый прогресс (меньше 2%: «Соединение…», очередь): дорожка рисуется ярче (55%), а поверх
  бежит «дышащий» отрезок 12–34% оборота (`NebulaMotionShapes.sweep`). Раньше светился отрезок 1,5% —
  на экране была крутящаяся точка.

### 0361 — стили смены папок

`0361-folder-switch-styles.patch`: `DialogsActivity.ViewPage.setTranslationX` после выставленного
сдвига зовёт `NebulaFolderSwitch.apply(this, translationX)`. Логический `translationX`, который пейджер
читает при свайпе, не меняется; стиль накладывается матрицей анимации (Android 10+), прозрачностью и
клипом: «Карточки» (страницы уменьшаются и скругляются по ходу), «Наплыв» (сдвиг 12% и проявление),
«Глубина» (левая страница отстаёт втрое и обрезается по краю правой, поэтому порядок отрисовки
неважен), «Мгновенно» (страница меняется на середине). В покое и при «уменьшении движения» всё
сбрасывается, остаётся сдвиг Telegram.

Настройки: Оформление → Анимации. Проверка: `check-media-motion.py`.

### 0370 — истории в шапке как на iOS

`0370-home-stories-ios-motion.patch` (главный экран, `DialogStoriesCell`):

- `dispatchDraw`: высота кольца — `NebulaHomeTitleGeometry.avatarCenterY(rowCenter, toolbarCenter,
  progress, density)`. Кольцо едет со своим рядом (центр ряда при текущей прокрутке), но не выше
  центра шапки (переход к полу сглажен на 6 dp); при табах ряд притягивается к шапке через `lift`.
  Высота одна на всю стопку. Удержание `clearCenterY` из 0351 убрано: оно опускало кольца,
  заходившие на заголовок, по одному, и при оттягивании стопка вставала треугольником.
- Разъезд стопки в ряд, рост колец, сдвиг заголовка к центру, проявление остального ряда
  (`recyclerListView.setAlpha`) и подписей (`StoryCell.setProgressToCollapsed`) — один параметр
  `gather` с окном 0,18 прокрутки. Раньше под шапкой нет места: кольцо, уходящее под заголовок,
  задело бы текст.
- Слушатель смены вёрстки заголовка (`setNebulaHomeTitleLayoutChangedListener`) перерисовывает и
  `listViewMini`: собранную стопку рисует он сам, и без этого после «Подключение к NebulaLink…»
  три аватарки из закешированного кадра оставались поверх начала текста.

Проверка: `check-home-header-motion.py` (все позы колец без пересечений с заголовком и «Изм.»,
кольцо не ниже своего ряда, путь монотонный).

### 0342 — тайминги загрузки в журнале

`0342-load-timings.patch`: `ApplicationLoader.onCreate` — `NebulaTimings.processStart()` сразу после
`applicationLoaderInstance = this` и `NebulaTimings.step(…)` после наших инициализаторов
(`NebulaLink.init`, `NebulaGlassRuntime.init`, `NebulaMotion.apply`); `LaunchActivity.onResume` —
`NebulaTimings.onResume()` после `NebulaStorySchedule.onWake()`; `ChatActivity.onFragmentCreate` —
`NebulaTimings.chatOpened(currentAccount, classGuid)`.

`NebulaTimings` пишет строки `NebulaTimings:` в журнал Telegram только при `BuildVars.LOGS_ENABLED`.
Без журнала `onResume`/`chatOpened` сразу выходят, а `processStart`/`step` лишь запоминают время.
В журнал попадают: наши шаги старта дольше 15 мс; переходы состояния соединения каждого аккаунта
с длительностью (все выходы из «Соединение…», «Обновление…», «Ожидание сети», а также «подключено»
дольше 1,5 с); первый `dialogsNeedReload` после показа; ожидание очереди базы аккаунта дольше 250 мс
(проба на каждом показе и открытии чата); зависания UI-потока дольше 700 мс (сторож кадров
останавливается в фоне); время от открытия чата до первых сообщений из кэша и с сервера
(`messagesDidLoad` с тем же `classGuid`). Текстов, id чатов и пользователей в строках нет.

Проверка: `check-load-timings.py`.

Плавающая «A» (`NebulaFormattingToolbar.FloatingOpener`) — 36 dp и заходит нижним краем на 4 dp в
прозрачный верх поля ввода (над кнопкой голосового — зазор 2 dp). `openerRow()` поднимает список
сообщений ровно на выступающую часть кнопки (32 dp), а не на высоту панели (47 dp): раньше «A»
висела высоко над полем, а сообщения — заметно выше неё.

Плавающая «A» лежит поверх переписки: `openerRow()` больше не поднимает список сообщений (сдвиг
списка при показе и скрытии «A» выглядел как задержка сообщений). Горизонтальный свайп по «A»
вправо сворачивает её к правому краю экрана (видна полоска 14 dp, настройка
`formatting_opener_tucked`), влево — возвращает. Нажатие и на обычную, и на свёрнутую «A»
открывает панель; «✕» стоит в конце панели, при закрытии кнопка уезжает обратно к краю.
Свёрнутая «A» не гаснет при отправке (`stepAside`).

### 0371 — подарки на орбите вокруг аватарки

`0371-profile-gift-orbit.patch`:

- `Stars/ProfileGiftsView.java`: у `Gift` поле `nebulaBubble` (`NebulaGiftOrbit.Bubble`, цвет — фон
  подарка), переносится в `copy`. `dispatchDraw` при включённой настройке `profile_gift_orbit`
  (по умолчанию да) уходит в `nebulaDrawOrbit`: подарки летят по эллипсу вокруг аватарки (оборот
  28 с, у каждого своё покачивание), дальние рисуются первыми и мельче, каждый — в стеклянном
  «жидком» пузыре со свечением, бликом и ободком; эмодзи подарка внутри, градиентный квадрат
  Telegram скрыт. Сворачивание шапки и появление новых подарков — как у Telegram (сходятся к центру
  аватарки). `onAttached/onDetached` — `NebulaGiftOrbit.attach/detach`.
- Пузыри — упругие тела (`NebulaGiftOrbit.Field`): пружина к точке орбиты с покачиванием,
  соседи расталкиваются. Пузырь можно схватить (движение дальше touch slop): он раздувается в
  1,45 раза, идёт за пальцем, распихивает остальных, тянется вдоль движения; после отпускания
  летит со скоростью жеста (не быстрее 3200 dp/с) и пружинит обратно. Тап без движения открывает
  подарок, как раньше. Погасшие при сворачивании пузыри касания не ловят.
- `ProfileActivity.java`, сразу после `addView(giftsView, 0, …)`: поверх шапки добавляется
  `giftsView.nebulaFrontLayer(context)` — ближняя половина орбиты и схваченный пузырь рисуются
  перед аватаркой и именем, дальняя — за ними. Слой передаёт касания в `ProfileGiftsView`.
- `messenger/MediaController.java`, делегат анализатора `audioPlayer`: значения спектра
  дополнительно уходят в `NebulaGiftOrbit.onVisualizer`, а `needUpdate` истинно и пока открыт профиль
  с подарками. Когда играет песня профиля (или любая музыка), пузыри раздуваются и светятся на
  ударах: громкость выше 0,38 и полоса спектра своего пузыря, быстрая атака 45 мс, спад 240 мс.
  Без звука — покой.
- Переключатель «Подарки на орбите» — Настройки NebulaGram → Профиль → Оформление.

Профиль как в iOS-бете (настройка `profile_ios`, по умолчанию да, работает при стиле профиля NebulaGram):

- `ProfileActionsView.updateBounds`: верх значка проходит через новый хук `actionIconTop(top, rect)`.
  `NebulaProfileArt.Actions` в режиме iOS ставит значок в круг 56 dp у верха ячейки
  (`drawActionIconBackground` — светлое стекло тона профиля или стекло фотобаннера, тонкий ободок),
  подпись — под кругом (`actionTextY`), прямоугольная плашка не рисуется.
- `ProfileActivity`: все 74 dp ряда кнопок (создание, `updatePosition` кнопок и музыки,
  `getActionsExtraHeight`) берутся из `NebulaProfileArt.actionsHeight()` — 98 dp в режиме iOS.
- `ProfileGiftsView`: стеклянный ободок аватарки пользователя (`NebulaGiftOrbit.Ring`) — ореол в
  `dispatchDraw` за аватаркой, край линзы в переднем слое поверх неё. Гаснет при раскрытии фото,
  у маленькой аватарки в шапке и под панелью действий.
- `NebulaProfileStyle.header`: подписи секций в режиме iOS — обычный текст капсом без плашки.
- `ProfileMusicView` (режим iOS): плашка 26 dp, текст 13 sp; вместо нот — четыре полоски, которые
  прыгают по спектру плеера (`NebulaGiftOrbit.target`), пока играет песня этого профиля
  (`setNebulaDialog`, сравнение с `currentSavedMusicList.dialogId`); заливка прогресса
  `audioProgress`; на ударах плашка чуть дышит. Добавлено долгое нажатие (`performLongClick`).
- `ProfileActivity`, клик по плашке: в режиме iOS тап — пуск/пауза прямо в профиле, без плеера;
  долгое нажатие — как раньше, полноэкранный `AudioPlayerAlert`. Полоса плашек — `pillsHeight()`
  (31 dp в iOS вместо 25).
- `ProfileActivity`, анонимный `SimpleActionBar`: `onTouchEvent` сначала отдаёт касание в
  `ProfileGiftsView.nebulaForwardTouch` — стеклянная шапка лежит поверх верхней половины орбиты, и
  пузыри над аватаркой нельзя было схватить (старый `actionBar` в профиле невидим и касаний не
  получает). Кнопки шапки забирают свои касания раньше. Перетаскивание запрещает перехват и
  родителям шапки.
- Ореол аватарки дышит под песню профиля (`Ring.drawHalo(..., pulse)`), даже без подарков.
- Движение как в iOS: вместо орбиты `NebulaGiftOrbit.wander` — у каждого подарка своя зона вокруг
  аватарки (золотой угол), точка в ней блуждает по сумме синусов. Пружина мягкая и
  недодемпфированная; пузырь 24 dp. Шапка — стенки (`Field.bounds`: от строки состояния до кнопок),
  брошенный пузырь летит почти свободно, отскакивает от стенок и за пару секунд снова плывёт в своей
  зоне (`Field.calm`). Свечение пузырей плотнее и шире (неон).
- Ободок аватарки в цвете страницы профиля (`NebulaProfileStyle.pageColorAround`), без него — в
  цвете первого подарка; тёмный цвет страницы поднимается до яркого насыщенного тона.
- В режиме iOS фотобаннер за шапкой не рисуется (`NebulaProfileArt.Hero`): шапка в цвете профиля,
  кнопки — светлое стекло.
- `SharedMediaLayout`, полоса плеера над вкладками медиа: в режиме iOS скрыта, пока играет песня
  этого профиля (`currentSavedMusicList.dialogId == dialog_id`) — она управляется плашкой в шапке.
- `ProfileActionsView`, режим пользователя в iOS: ряд «Чат · Звонок · Звук».
  В верхнем меню профиля доступен «Видеозвонок» (`video_call_item`), если пользователь его поддерживает.
- `NebulaProfileArt.Hero.iosExpandFade`: при раскрытии фото в режиме iOS низ снимка растворяется в
  цвете страницы над именем (от 130 dp над именем до его верха), дальше сплошной цвет — имя, плашки
  и кнопки лежат на цвете профиля, как в iOS.
- Баннер из фото (`profilePhotoBanner`) в режиме iOS не отключается: включён — шапка с баннером.
- `ProfileGiftsView`: на ударах песни `NebulaGiftOrbit.Ring.drawBackdrop` даёт вспышку цвета
  ореола по всей шапке от аватарки; ореол в тишине на 70 % яркости и на ударе разгорается.
- `ProfileMusicView`: в iOS плашка песни на 14 dp ниже подписей кнопок (`pillsHeight()` 44 dp).
- Статус-эмодзи у имени при стиле профиля 19 dp вместо 24: имя увеличено ×1.42.
- `getHeaderOnlyExtraHeight` минус `NebulaProfileArt.headerTrim()` (22 dp в iOS): кнопки ближе к «в сети».
- `nebulaOnlineExpanded`: сдвиги раскрытого фото у строки статуса после открытия берутся из
  `currentExpandAnimatorValue`, а не навсегда 1 при `playProfileAnimation == 2` («в сети» правее центра).
- `ProfileMusicView`: в iOS содержимое (и баланса) центрируется по плашке, а не по полосе.
- `NebulaProfileArt.Hero.drawPhotoBanner` возвращает `drawRegion` фото аватарки: баннер рисует его тем же
  `ImageReceiver`, а PhotoViewer по этой области анимирует открытие и закрытие фото.
- `AudioPlayerAlert.onCustomOpenAnimation/onCustomCloseAnimation` + `NebulaSheetCollapse.morph`: плеер, открытый
  из профиля в iOS-режиме, вырастает из плашки песни и сворачивается в неё — скруглённый контур листа
  (`clipToOutline`) переходит из `ProfileMusicView.nebulaPillRect()` в полный лист. `ProfileActivity` задаёт цель
  перед `showDialog`, закрытие её сбрасывает.
- `0415-remove-duplicate-profile-more.patch` убирает дублирующий пункт «Ещё» из ряда. Меню открывается из верхней панели.
- `NebulaProfileArt.Actions` рисует круглые подложки в `iconCircle` с одинаковой заливкой для всех действий.
  Подписи сохраняют исходную геометрию ячейки.
- `updateActionsPosition`: ряд кнопок кончается над полосой плашек высотой `pillsHeight()` (в iOS 44 dp), а не над
  жёсткими 25 dp — плашки песни и баланса больше не налезают на подписи кнопок.

Голосовое → текст без панели (только оверлей, нативный код Aa из 0200/0206 не менялся):
`NebulaDraftVoiceInlineHost` теперь `FieldHost` — над записью мерцает строка с распознаваемыми
словами (`NebulaVoiceReveal.Pill`), готовый текст сразу заменяет голосовое в поле ввода и
проявляется по словам из размытого акцентного цвета (`NebulaVoiceReveal.play`). Голосовое
удаляется только после успешного распознавания; ошибка — плашка, запись остаётся. Повторное
нажатие Aa или тап по строке отменяет распознавание.

Проверка: `check-gift-orbit.py`.

### 0372 — имя в шапке по центру и аватарка при выделении

Шапка чата (центрированная стеклянная капсула):
- `SimpleTextView.setNebulaCenterVisibleWidth` + `nebulaApplyVisibleCenter()` в начале `onDraw`: при
  `CENTER_HORIZONTAL` смещение берётся по тому, что реально рисуется — левый значок внутри, текст,
  премиум/эмодзи-статус и значок «без звука»/галочка (`rightDrawableOutside`). Считается в момент
  отрисовки, а не из `calcOffset` при measure, поэтому значок, который появился или пропал после
  последнего measure, больше не уводит «Имя ★» левее «в сети». Если текст не влезает — начало
  строки (бегущая строка, как раньше).
- `ChatAvatarContainer`: флаг включается в `setNebulaCenteredTitle` вместе с gravity;
  `setTitle` и `setTitleIcons` зовут `nebulaRemeasureCenteredTitle()` → `requestLayout()`, иначе ширина
  капсулы и gravity из `onMeasure` оставались от прошлого заголовка (`SimpleTextView` пересобирает
  только себя).

Выделение сообщений («Выбрано N»):
- `ChatMessageCell.nebulaLimitCheckBoxTranslation`: широкое rich-сообщение (`TYPE_ARTICLE`, таблицы от
  ботов) раньше целиком отказывалось от сдвига 35 dp, если не влезало. Теперь сдвигается, насколько
  позволяет край экрана, и помечает сдвиг как урезанный (`isNebulaCheckBoxTranslationLimited`).
- `ChatActivity`: `canUpdateTx` не берёт сдвиг предыдущего сообщения того же отправителя для урезанной
  ячейки — аватарка идёт за своим пузырём, а не наезжает на начало подписи («ebulaGuard Bot»).

Проверка: `check-header-center-selection.py`.

### 0013 — фон страницы под карточками экрана «Изменить»

`SectionsScrollView.dispatchDraw`: когда экран рисует карточки сам (`setSectionBackground`,
сейчас это `NebulaProfileStyle.editor` в `ChatEditActivity`), апстримный
`drawOptimizedBackground` отключён — он закрашивает только зазоры между прямоугольными
секциями. Раньше вместо него не рисовалось ничего, и в зазорах, под подписями
(`TextInfoPrivacyCell`) и под скруглёнными углами оставались прошлые кадры: при прокрутке
и анимации секций («Темы») карточки, обводки и подписи размножались со сдвигом. Теперь при
`drawBackground` видимый прямоугольник сначала заливается `backgroundPaint`, потом
рисуются карточки. Экраны без своих карточек идут прежним путём.

Проверка: `check-editor-page-background.py`.

### Экраны «О NebulaGram» и «Иконка приложения» (без патча, только оверлей)

Новых хуков в апстрим нет: оба экрана — фрагменты оверлея, смена значка идёт через уже
пропатченный `LauncherIconController` (`0085`, `0090`) и его `activity-alias`.

- `NebulaAboutFragment` — значок на градиенте его цвета, плашки «версия · Telegram 13.2.2 ·
  Dev/Beta/Release», кнопка «Обновления» (`NebulaUpdateSettingsSheet`), секции «Сообщество»
  и «Проект» только с существующими ссылками, внизу «Лицензия» и «Telegram». Подробная карточка
  сборки осталась в `NebulaSectionFragment.SECTION_ABOUT` и открывается строкой «О сборке».
  Открывается из строки «О приложении» в настройках и из поиска (маршрут `-63`).
- `NebulaIconPickerFragment` — карусель (`RecyclerView` + `LinearSnapHelper`), соседние значки
  уменьшены и полупрозрачны, лента миниатюр и кнопка «Применить». Фон и кнопка плавно смешивают
  цвета двух значков, между которыми стоит карусель. Свайп «назад» над каруселью и лентой
  выключен через `isSwipeBackEnabled`.
- `NebulaBrandPalette` берёт цвет из самой картинки значка, `NebulaBrandBackdrop` рисует фон,
  `NebulaIconArt` — значок как в лаунчере (видимая середина 72 из 108 dp), `NebulaBrandUi` —
  круглая стеклянная кнопка «назад» и шапка.

Проверка: `check-about-icon-screens.py` — маршруты, порядок элементов, RU/EN-тексты, ссылки,
а палитра компилируется и прогоняется на фонах всех 16 значков (контраст кнопки и заголовка).

### 0373 — шаги зума по объективам в новом движке кружков

`0373-round-camera2-lens-stops.patch`. В прежнем движке кружков (`InstantCameraView`)
оптические шаги и «Начинать с широкоугольной» уже были. Новый движок Camera2
(`InstantCameraView2`) рисовал шкалу 1×…макс с одним делением 1×. При этом с широкоугольным
стартом `RoundVideoCameraController.applyZoom` начинал примерно с 0,6×, и подписи шкалы не
совпадали с картинкой.

- `RoundVideoCameraController.applyZoom`: после расчёта начального коэффициента
  (`NebulaCameraPolicy.startZoom`) передаёт его в `NebulaRoundZoom.publish(front, minimum)`.
  Слушатель на UI-потоке вызывается только при изменении значения.
- `InstantCameraView2.updateNebulaZoomSlider` / `syncNebulaZoomSlider` / `applyNebulaZoom`:
  шкала идёт от реального начала до максимума. Значение и прогресс контроллера переводятся
  друг в друга через `NebulaRoundZoom.factor` / `progress`. Без широкоугольного старта
  начало остаётся 1×, и поведение прежнее.
- Переключатель `lens_stops` «Шаги по объективам» (камера, только для нового движка,
  по умолчанию выключен): деления шкалы ставятся на объективы, которые нашёл
  `NebulaCameraZoom.discover` по фокусным расстояниям (0,6×, 1×, 3×). Видны только шаги
  внутри диапазона. Без переключателя деление одно, 1×.

Проверка: `check-round-lens-stops.py` исполняет `NebulaRoundZoom` и сверяет хуки 0373.

### 0374 — вкладка профиля по умолчанию

`0374-profile-default-tab.patch`, конструктор `SharedMediaLayout`. Сначала Telegram выбирает
вкладку целиком: главная вкладка владельца, публикации, подарки, первая непустая медиа. Затем
`NebulaProfileTabs.initial` может заменить `this.initialTab` выбором из «Профиль → Вкладка по
умолчанию» (`profile_default_tab` в `nebula_message_preferences`). Варианты: «Автоматически»
(по умолчанию, поведение Telegram), «Медиа», «Публикации», «Подарки», «Файлы», «Ссылки»,
«Музыка», «Голосовые», GIF.

Замена срабатывает только для экрана профиля (`VIEW_TYPE_PROFILE_ACTIVITY`) вне тем форума.
Явно запрошенную вкладку (кнопка подарков, общие группы, похожие каналы, сохранённые
диалоги) она не трогает. Выбранная вкладка ставится, только если она у профиля есть: медиа по
счётчикам (`-1`, ещё не загружено, считается как есть, как и в Telegram), публикации по
`stories_pinned_available`, подарки по `stargifts_count`. Иначе остаётся выбор Telegram. Если
счётчик потом окажется нулевым, штатный `checkCurrentTabValid` переключит на первую вкладку.

Проверка: `check-profile-default-tab.py` прогоняет выбор на профилях и сверяет хук 0374.

### Просмотр SVG (без нового патча)

Использует хуки `0281`. Все три точки входа в `AndroidUtilities` (`openDocument`, два
`openForView`) уже вызывают `NebulaPdfViewer.open`, а он теперь первым спрашивает
`NebulaSvgViewer.open`. Векторный рисунок открывается в `NebulaSvgViewerFragment`, только
если включена настройка `svg_viewer` (`nebula_media_settings`, по умолчанию выключена,
переключатель в «Медиа → Документы»). Остальные условия: имя `.svg` или MIME
`image/svg+xml`, размер до 8 МБ и корневой элемент `<svg>` в первых 4 КБ. Иначе файл
открывается как раньше.

Рисунок показывает WebView с выключенными JavaScript, доступом к файлам, к content:// и к
сети. `shouldInterceptRequest` отвечает пустотой на любой запрос, переходы по ссылкам
запрещены, CSP страницы `default-src 'none'`. С `viewBox` рисунок масштабируется по экрану,
без него остаётся в своём размере. Щипок увеличивает до 8×, в шапке есть переключатель
шахматного фона прозрачности. В чатах с `noforwards` кнопки «Поделиться» и «Открыть в
другом приложении» скрыты, а окно получает `FLAG_SECURE`.

Проверка: `check-svg-viewer.py`.

### 0375 — быстрая отправка удержанием

`0375-hold-to-quick-send.patch`, `ChatActivityEnterView`:

- `attachButton.setOnLongClickListener` → `NebulaQuickSend.photos`. Над скрепкой появляется
  ряд из восьми последних фото галереи (`MediaController.allPhotosAlbumEntry`, без видео).
  Фото отправляет штатный `ChatActivity.sendMedia(entry, …)`: подтверждение платных
  сообщений и ответ работают как при отправке из меню вложений.
- `emojiButton.setOnLongClickListener` → `NebulaQuickSend.stickers`. Ряд из восьми недавних
  стикеров. Стикер отправляет штатный `onStickerSelected(…, "recent", …)`: медленный режим,
  подтверждение и список недавних работают как обычно. В режиме форматирования кнопка
  эмодзи ведёт себя как раньше.
- Обе кнопки получают `setOnTouchListener(NebulaQuickSend::touch)`. Пока ряд открыт, тот же
  палец скользит по нему: миниатюра под пальцем увеличивается, отпускание на ней отправляет.
  Если отпустить палец не сдвигая, ряд остаётся открытым для нажатия. Отпускание после
  сдвига мимо ряда закрывает его. Само отпускание доходит до кнопки: нажатие снимается, а
  уже сработавшее долгое нажатие не превращается в клик.

Ряд не появляется, если выключена настройка `quick_send_hold` (`nebula_message_preferences`,
по умолчанию выключена, «Чаты → Поле ввода → Быстрая отправка удержанием»). Также его нет
в режиме отложенных, в медленном режиме, при редактировании, без права на фото или стикеры
и без доступа к галерее. Если галерея ещё не загружена, первое удержание запускает загрузку
и ничего не показывает. Окно ряда не забирает фокус, поэтому клавиатура остаётся открытой.

Проверка: `check-quick-send.py`.

### 0376 — стеклянный счётчик фото в профиле

`0376-profile-glass-photo-counter.patch`, `ProfileActivity.PagerIndicatorView`. Telegram
показывает плоскую плашку «3/25» над раскрытым фото, только если фото больше 20. Если
включить «Профиль → Стеклянный счётчик фото» (`profile_photo_counter` в
`nebula_message_preferences`, по умолчанию выключен):

- `refreshVisibility` показывает плашку в любой раскрытой галерее из двух и больше фото
  (`NebulaPhotoCounter.visible`). Выключенная настройка оставляет правило Telegram.
- `invalidateIndicatorRect` передаёт подпись в `NebulaPhotoCounter.setText`. Цифры
  прокручиваются через штатный `AnimatedTextView.AnimatedTextDrawable`, но только при
  смене страницы видимой плашки. Ширина берётся по новому тексту плюс поля.
- `onDraw` рисует стеклянную пилюлю: полупрозрачная заливка, блик сверху, светлая обводка.
  Плашка Telegram в этом случае не рисуется.

Проверка: `check-photo-counter.py`.

### 0377 — раскладка планшета в широких окнах

`0377-tablet-layout-in-wide-windows.patch`, `AndroidUtilities.isTabletForce`: значение
`R.bool.isTablet` (класс устройства, sw600dp) проходит через `NebulaTabletMode.tablet`.
Варианты в «Общие → Раскладка планшета» (`tablet_mode` в `nebulagram`):

- «Как в Telegram», по умолчанию: возвращает значение без изменений;
- «В широких окнах»: включает две панели, если окно приложения шириной от 640 dp
  (минимумы `NebulaTabletPanes`: 280 + 360) и его меньшая сторона от 480 dp. Это раскрытый
  складной телефон, DeX или большое свободное окно. Повёрнутый телефон (около 860×392)
  остаётся телефоном. Размер окна берётся из `AndroidUtilities.displaySize`: Telegram
  обновляет его по конфигурации самой активити, а конфигурация приложения в многооконном
  режиме описывает весь экран.

Переключение раскладки делает сам Telegram. `ApplicationLoader` и `LaunchActivity` на каждое
изменение конфигурации зовут `resetTabletFlag`, а `invalidateTabletMode` переносит открытые
чаты между панелями. Новый выбор в настройках тоже вызывает `resetTabletFlag` и
применяется при возврате в приложение или изменении окна.

Проверка: `check-tablet-mode.py`.

### Каскад в стеклянных меню (без нового патча)

Работает через хук `ActionBarPopupWindow.startAnimation` → `NebulaMenuStyle.opening`.
Меню Telegram без жидкого морфа уже показывает пункты волной. Морф NebulaGram раньше
показывал их все сразу. С настройкой «Общие → Каскад в стеклянных меню» (`menu_cascade` в
`nebulagram`, по умолчанию выключена):

- `NebulaMenuCascade.prepare` после `nebulaReveal.begin()` прячет пункты и сдвигает их
  на 8 dp. Каждому `ActionBarMenuSubItem` ставится пружинящий `ScaleStateListAnimator`:
  при нажатии пункт сжимается на 4 % и отскакивает обратно.
- на каждом кадре морфа `NebulaMenuCascade.step` проявляет пункты по очереди. Волна
  укладывается в первые 70 % открытия, поэтому последний пункт встаёт на место раньше,
  чем успокоится форма.
- конец или отмена анимации (`settle`) возвращают всем пунктам место и прозрачность.

Прогрессивное размытие шапки из того же пункта exteraGram — см. `0381`.

Проверка: `check-menu-cascade.py`.

### Пословная синхронизация, дуэты, транслитерация и источники текстов (без нового патча)

Дополняет плеер `0280`. Три новые настройки в «Медиа → Музыкальный плеер»; все по умолчанию
выключены или оставляют прежнее поведение.

- `player_word_sync` «Пословная синхронизация». `NebulaLrc.parse(text, true)` сохраняет
  время слов из enhanced LRC (`<00:12.34>слово`) и метки дуэта (`v1:`/`v2:`/`v3:`,
  `M:`/`F:`/`D:`). Без настройки разбор прежний: теги слов вырезаются, метки остаются
  текстом. `NebulaLyricsView` дорисовывает спетую часть текущей строки в полную яркость
  поверх приглушённой, обрезая по ширине. Внутри слова заливка идёт пропорционально его
  длительности, позиция между обновлениями плеера интерполируется. Бэк-вокал (текст в скобках)
  мельче и тусклее. Второй голос выравнивается по противоположному краю, общий — по центру.
- `player_transliteration` «Транслитерация», Android 10+: латиница через ICU
  `Any-Latin; Latin-ASCII` под строками с буквами не латинского алфавита
  (`NebulaLyricsText.needsReading`).
- `player_lyrics_source` «Источники текстов»: lrclib.net (по умолчанию, как раньше); файл,
  затем lrclib.net; lrclib.net, затем файл; только файл. Текст из файла — это кадр USLT в
  MP3 или атом ©lyr в M4A, Telegram уже читает его в `AudioInfo.getLyrics()`. Если в нём
  есть метки времени LRC, он синхронный. Вариант «Только файл» в сеть не ходит.

Видеофон за плеером. Настоящий Spotify Canvas и живые обложки Apple Music отдаются только
через закрытые API с токеном пользователя, поэтому вместо них есть `player_live_background`
«Живой фон» (по умолчанию выключен). В стиле Expressive за плеером ставится тот же
`NebulaAppleBackdrop`, что в стиле Apple: размытая обложка с плывущими пятнами её цветов.
Анимация идёт только во время воспроизведения, на паузе кадры не перерисовываются.

`player_translation` «Перевод текстов» (по умолчанию выключен): `NebulaMusicService.translate`
переводит строки на язык приложения тем же веб-переводчиком, что выбран для чатов (по
умолчанию Google). Строки отправляются кусками по `chunkLimit` провайдера
(`NebulaLyricsText.chunks`). Если в переводе куска изменилось число строк, кусок
отбрасывается (`split`). Перевод, совпадающий с оригиналом, не показывается. Результат
кэшируется рядом с текстами. В `NebulaLyricsView` он идёт под строкой, после транслитерации.

Проверка: `check-lyrics-sync.py`.

### 0378 — поделиться сообщением как картинкой

`0378-share-message-as-image.patch`, `ChatActivity`. В меню сообщения появляется пункт
«Поделиться картинкой» (`NebulaMessageImage.OPTION` = 7931), если включена настройка «Чаты →
Поделиться картинкой» (`share_beautifully` в `nebula_message_preferences`, по умолчанию
выключена). Пункта нет при запрете пересылки, у эфемерных и платных медиа. Обработчик открывает
`NebulaMessageImage.show(this, selectedObject, selectedObjectGroup)`.

В листе настоящие пузыри `ChatMessageCell` (до 10 сообщений альбома). Каждый пузырь строится
по свежей копии `MessageObject`, поэтому состояние сообщения в чате не трогается. Под пузырями
выбор из 8 градиентов, ночной режим (`DarkThemeResourceProvider` для пузырей и затемнённый
фон) и подпись NebulaGram. Рамка рисуется в PNG с двойным разрешением, но не больше 4096 px по
стороне. Кнопки: «Отправить в этот чат» (`SendMessagesHelper.prepareSendingPhoto`),
«Сохранить» (`MediaController.saveFile` в галерею) и «Поделиться» (системный лист через
FileProvider).

Дополнения (`0382-share-image-hide-time.patch`, `ChatMessageCell`): публичный флаг
`nebulaHideTime`. С ним `drawTime` сразу выходит, и время, просмотры и статус не рисуются.
В листе:

- «Скрыть время» ставит этот флаг на пузыри предпросмотра;
- «Скрыть текст» прячет весь текст или подпись под спойлером Telegram. Спойлер ставится на
  отдельную копию сообщения (`detached`: сериализация и чтение обратно), поэтому сообщение в
  чате не меняется;
- нажатие на сообщение альбома убирает его с картинки (полупрозрачное в превью, скрыто
  при отрисовке). Убрать все сообщения нельзя;
- «Отправить файлом» отправляет PNG документом. «Отправить стикером» рисует одни пузыри без
  фона в webp 512 px: `SendMessagesHelper` сам добавляет атрибут стикера к webp не больше
  800 px.

Проверка: `check-message-image.py`.

### 0379 — пилюли в поле поиска (Pill Stack)

`0379-pill-stack.patch`, `DialogsActivity`: после значка скорости в поле поиска главной (только
`DIALOGS_TYPE_DEFAULT`) вызывается `NebulaPills.attach(this, fragmentSearchField)`. Ряд пилюль
встаёт через штатный `FragmentSearchField.addAdditionalIcon`. Он скрыт, пока выключено «Общие →
Пилюли в поиске → Показывать пилюли» (`pills_enabled` в `nebula_pills`, по умолчанию выключено),
пока поле в фокусе или в нём есть текст.

- `NebulaPill` — модель: название, значок, цвет, веб-запрос (GET/POST, заголовки, тело,
  интервал от «вручную» до суток), текст с `{значениями}`, до 16 условий (первое совпавшее
  меняет цвет или текст) и действие по нажатию (подробности, ссылка, копирование,
  обновление). Восемь шаблонов: пустой, Bitcoin (CoinGecko), курс доллара (open.er-api.com),
  звёзды GitHub, статус сервера, погода (Open-Meteo по `{lat}`/`{lon}`), баланс TON
  (toncenter), обратный отсчёт без запросов.
- `NebulaPillFormat` — без Android: путь по JSON (`data[0].price`, `list[-1]`, `.length`),
  встроенные `{code}`, `{latency}`, `{time}`, `{body}`, `{countdown:дата}`, фильтры `fixed`,
  `round`, `short`, `upper`, `lower`, `default`, `prefix`, `suffix`, `date`, `max`; условия
  `> >= < <= = != contains empty`. Код не исполняется: значение ищется, форматируется и
  вставляется.
- `NebulaPills` — хранение (до 12 пилюль), запросы (таймаут 10 с, ответ до 256 КБ, только
  пока открыт главный экран и только у включённых пилюль) и ряд в поле. Удержание открывает
  меню «Обновить / Копировать / Изменить».
- Подстановки `{lang}`, `{currency}`, `{lat}`, `{lon}`, `{secret.name}`. Секреты хранятся
  только на устройстве и не попадают в скопированную пилюлю. По обычному HTTP они уходят
  только на localhost и частные адреса (`NebulaPillFormat.secretsAllowed`).
- Импорт из буфера (`NebulaPillShare.parse`) открывает пилюлю в редакторе. Адрес видно до
  сохранения, id каждый раз новый.

Проверка: `check-pill-stack.py` (с минимальным org.json внутри, потому что в JDK его нет).

### Экспорт данных (без патча, только оверлей)

«Общие → Экспорт данных» открывает `NebulaExportFragment`, похожий на экран Telegram Desktop:

- «Что экспортировать»: Аккаунт (информация профиля, контакты, активные сеансы), Чаты
  (личные, боты, Избранное, частные группы, публичные группы, каналы), Медиа (фото, видео,
  голосовые, кружки, стикеры, GIF, файлы). У каждой секции счётчик и раскрытие. Переключатель
  справа включает или выключает всю секцию. По умолчанию как в Desktop: аккаунт, личные чаты, фото.
- «Лимит размера»: логарифмический ползунок от 1 МБ до 4 ГБ, округление до 1, 2, 3, 5, 8.
  Файл больше лимита пропускается, на странице остаётся пометка.
- «Сохранение»: формат (HTML, JSON как в Telegram Desktop или оба), период (всё время, год,
  месяц, неделя), папка «Загрузки/NebulaGram/NebulaGram Export <дата>» (MediaStore на
  Android 10+, до этого — общий каталог загрузок с разрешением на запись).

`NebulaExport` работает в отдельном потоке, одновременно идёт только один экспорт. Чаты
листаются через `messages.getDialogs`, история — через `messages.getHistory` по 100 сообщений
до начала периода. На `FLOOD_WAIT` экспорт ждёт столько, сколько просит сервер. Медиа уже на
устройстве копируется сразу, остальное скачивает штатный `FileLoader` с прогрессом из
`ImageLoader.getFileProgressSizes`. Сообщения в файлах идут от старых к новым. `result.json`
повторяет структуру Desktop (`personal_information`, `contacts`, `chats.list[].messages[]` с
`date`, `date_unixtime`, `from`, `from_id`, `file`, `text`). HTML — это `export_results.html`,
`account.html` и `chats/chat_NNN/messages.html` со ссылками на медиа.

Лист прогресса показывает процент, «Чаты · N из M», текущий чат («40 из 7 441») и файл
(«0 KB из 381.2 KB»). «Продолжить в фоне» закрывает лист, экспорт продолжается, и строка
«Экспорт идёт» возвращает к листу. «Остановить экспорт» прерывает работу и отменяет загрузку.

Раздел «Другое» (по умолчанию выключен): фото профиля через `photos.getUserPhotos(self)`,
крупнейший размер в пределах лимита, загрузка тем же `FileLoader` в `profile_pictures/`;
наборы стикеров из `MediaDataController.getStickerSets(TYPE_IMAGE)` со ссылками
`t.me/addstickers/…`. В JSON это `profile_pictures` и `sticker_sets`, в HTML — `other.html`
со ссылкой из `export_results.html`. Истории профиля берутся через `stories.getPinnedStories(self)`
постранично: фото или видео в пределах лимита идут в `stories/`, подпись и дата — в `stories`
JSON и в `other.html`. Форматирование текста в HTML не переносится.

Проверка: `check-data-export.py`.

### 0380 — фон страницы под карточками в «Настройках чатов» и участниках

`0380-sections-page-background.patch`, `ThemeActivity` (только `THEME_TYPE_BASIC`) и `ChatUsersActivity`.
В стиле NebulaGram карточки рисуются только при выключенном `setSectionsDrawBackground`,
иначе декорация Telegram подменила бы их плоскими прямоугольниками. Но тогда серый фон между
карточками не рисовал никто: в зазорах и по краям оставались прошлые кадры, края карточек и
голубая обводка размножались при прокрутке (тот же класс, что 0013 в `SectionsScrollView`).
Сразу после `NebulaProfileStyle.sections` экран ставит `NebulaProfileStyle.sectionsPage`:
фоном списка становится непрозрачный `windowBackgroundGray`, цвет читается при каждой отрисовке.
Тот же патч оборачивает `ThemeDescription` с `FLAG_CELLBACKGROUNDCOLOR` в
`NebulaProfileStyle.cellBackgrounds()`. При смене темы он заливал видимые строки непрозрачным
`windowBackgroundWhite`, и строка выделялась на карточке другим тоном. Без стиля NebulaGram оба
экрана работают как в Telegram.

Проверка: `check-sections-page-background.py`.

### 0381 — «Иконка приложения» в «Настройках чатов»

`0381-chat-settings-app-icon-row.patch`, `ThemeActivity`. Вместо нативной ленты иконок Telegram
(`AppIconsSelectorCell`) в секции стоит одна строка `NebulaAppIconRow` (оверлей): превью текущей
иконки лаунчера (`NebulaIconArt`), подпись «Иконка приложения», название иконки и шеврон.
Отдельный заголовок секции (`appIconHeaderRow`) убран, строка называет себя сама. Нажатие
открывает `NebulaIconPickerFragment`, при привязке строка перечитывает текущую иконку.
`onResume` → `updateRows(true)` перепривязывает список, так что после карусели строка
показывает выбранную иконку. Список и текущая иконка берутся из `LauncherIconController`
NebulaGram (`NebulaBrandPalette.current()`), как в карусели.

Проверка: `check-chat-settings-app-icon.py` сверяет хуки и компилирует строку против `android.jar`.

### 0383 — прогрессивное размытие под шапкой чата

`0383-chat-header-progressive-blur.patch`, `ChatActivity`, анонимный `chatListView`: существующий
`dispatchDraw` оборачивается записью, второй метод не добавляется — в 13.2.2 список уже рисуется
через свой `dispatchDraw`. Если выбран стиль в «Чаты → Размытие под шапкой» (`header_blur_style` в
`nebulagram`: «Выключено» по умолчанию, «Мягкое», «Сильное»; пункт виден только на
Android 12+), `NebulaProgressiveBlur.begin` даёт `RecordingCanvas`. Список один раз
записывается в `RenderNode` и рисуется как обычно. Затем на полосе от верха до
`chatListViewPaddingTop` + 40 или 56 dp поверх рисуется размытая копия того же узла
(`RenderEffect.createBlurEffect`, 9 или 18 dp; эффект пересоздаётся только при смене
радиуса) через `saveLayer` с маской `DST_IN`. Под шапкой размытие полное и к низу полосы
плавно сходит на нет. В режиме предпросмотра, без аппаратного ускорения или со стилем
«Выключено» запись не начинается, и список рисуется в исходный canvas без изменений.

Проверка: `check-header-blur.py`.

### Обновление до Telegram Android 13.4.3 (7403) (`ac44f6f26`)

- Удалены три патча, затрагивавшие исключительно удалённый в 13.4.3 устаревший `InstantCameraView.java`: `0123-round-video-zoom-slider.patch`, `0140-round-zoom-ruler-follows-pinch.patch`, `0159-active-camera-theme-and-smooth-zoom.patch`. Современный движок кружков (`InstantCameraView2.java`, `RoundVideoCameraController.java`, `RoundVideoSession.java`) сохранён.
- `0055-in-app-updates.patch` адаптирован под AGP 9 (`androidComponents.onVariants`) для проброса `-PnebulaVersionCode`.
- `NebulaAttachmentButton` больше не `final`, чтобы анонимный подкласс диктовки 13.4.3 в `ChatActivityEnterView` мог наследовать `attachButton`.
- Встроенный оверлей живой транскрибации Telegram 13.4.3 (`VoiceLive` / `VoiceFieldOverlay`) сохранён нативно, а `NebulaDraftVoiceInlineHost` + `NebulaVoiceReveal.Pill` приведены к тому же визуальному стилю (тёмная стеклянная карточка с неоновой рамкой, верхним затуханием, подсветкой последних слов с курсором и верхним рядом пилюль: настройки, язык, отправка).

### 0402 — защита от повторных уведомлений

`0402-deduplicate-repeated-notifications.patch` + оверлей `org.telegram.messenger.AccountNotificationDedupe`:
- `NotificationsController.processNewMessages()`: после проверки обновления существующего `oldMessageObject` пропускает уже прочитанные (`dialog.read_inbox_max_id >= mid`), ранее смахнутые (`date <= max(dismissDate, dismissDate<dialogId>)`) и уже показанные/виденные в открытом чате сообщения через потокобезопасный пер-аккаунтный LRU-кэш `AccountNotificationDedupe` (ключ `(did, mid)` и `randomId`, до 512 записей на аккаунт).
- `NotificationsController.scheduleNotificationRepeat()` и `NotificationsSettingsActivity.java`: значение `repeat_messages` по умолчанию изменено с `60` минут на `0` («Никогда»), чтобы Telegram не переотправлял непрочитанные уведомления повторно каждый час без явного выбора пользователя.
- `NotificationsController.dismissNotification()`, `processDismissed(long dialogId, int maxDate)` и `NotificationDismissReceiver.java`: при смахивании уведомления очищают соответствующие сообщения из `pushMessages`/`pushMessagesDict`/`delayedPushMessages`, помечают их в `AccountNotificationDedupe`, обновляют `personalCount` и отменяют/перепланируют повтор.
- `NotificationsController.showExtraNotifications()`: исправляет баг с `oldIdsWear` для сторис (`oldIdsWear.remove(dialogId)` при `dialogKey.story`), чтобы уведомления сторис не отменялись и не перепубликовывались повторно с новым звуком/вибрацией.
- `NotificationsController.cleanup()`: очищает кэш дедупликации аккаунта при выходе/сбросе.

Проверка: `check-account-notifications.py`.

### 0403 — исправления компиляции под Telegram Android 13.4.3

`0403-telegram-1343-compile-fixes.patch`:
- `BlurredBackgroundDrawable.java`: удалён дубликат `getColorProvider()` (добавлен в 13.4.3 апстримом).
- `ProfileActivity.java`: объединён дублирующий `drawChild` внутри `avatarContainer2` с новым `headerTitlesAlpha` из 13.4.3.
- `ChatActivityEnterView.java`: убран вызов удалённого в 13.4.3 `onFinishInitCameraRunnable`.
- `ChatActivity.java`: `getMessagesController().quoteLengthMax` → `getMessagesController().config.quoteLengthMax.get()`.
- `MainTabsActivity.java`: `POSITION_CHATS` → `positionChats()`.
- `ChatAttachAlertPhotoLayout.java`: убрана ветка удалённого `Camera2Session`.
- `FeedReports.java`, `GramWalletStaking.java`, `GramEarningsWithdraw.java`, `SpeechSettingsActivity.java`, `WidgetConformanceActivity.java`: новые классы 13.4.3 переведены с удалённого `UserConfig.MAX_ACCOUNT_COUNT` на `AccountDirectory.ids()`, `AccountInstanceRegistry` и `SparseArray`/`SparseBooleanArray`.
- Оверлей: удалён неиспользуемый `NebulaCameraXSession.java` (наследовал удалённый `Camera2Session`), `NebulaQuickSend.java` переведён на `GalleryStore`/`GalleryPhotoPool`, `NebulaCameraFragment.java` адаптирован под постоянный Camera2-движок кружков 13.4.3.

### 0404 — вкладка «Лента» (News) в нижней панели и органайзере

`0404-main-tabs-news-organizer-fixes.patch` + оверлей (`NebulaBottomBar`, `NebulaTabsEditor`, `NebulaSectionFragment`):
- Исправлена адресация 6-элементного массива `tabs[]` из Telegram 13.4.3 (`INDEX_CHATS=0, INDEX_NEWS=1, INDEX_CONTACTS=2, INDEX_SETTINGS=3, INDEX_CALLS=4, INDEX_PROFILE=5`) в `NebulaBottomBar.applyTabs(...)` — у Ленты теперь отображается её собственная иконка `TabAnimation.NEWS` (`R.raw.tab_news`), а не иконка Контактов, а порядок всех вкладок включая Профиль соблюдается корректно.
- `NebulaBottomBar.positionEnabled/nextEnabledPosition/redirectPosition` учитывают `newsTabShown` (когда Лента на позиции 0, а Чаты на позиции 1 — свайпы и открытие Чатов больше не перебрасывают на скрытые Контакты/Настройки).
- `MainTabsActivity.onViewPagerTabAnimationUpdate` пропускает неактивные слоты (`INDEX_NEWS`/`INDEX_CONTACTS` и `INDEX_SETTINGS`/`INDEX_CALLS`), чтобы линза выделения не перепрыгивала на скрытую вкладку.
- В `NebulaBottomBar`, `NebulaTabsEditor` (превью) и `NebulaSectionFragment` (органайзер нижних вкладок) добавлена вкладка `TAB_NEWS` («Лента»): возможность скрыть (с автоматическим возвратом классической раскладки через `checkOptionalTabs()`), переставить в превью и скрыть по долгому нажатию на саму вкладку (`openNewsSelector`).

Проверка: `check-navigation.py`, `check-settings-tab-icon.py`, `check-tab-release.py`.

### 0411 — кликабельные ссылки в «О себе»

`0411-profile-bio-clickable-links.patch`, `ProfileActivity.java`: ссылки, @упоминания и
хэштеги в «О себе» разбираются у любого пользователя, а не только у Premium и ботов;
в описании канала и группы разбор включён всегда. Сам разбор и открытие остаются
нативными (`AboutLinkCell`, `MessageObject.addLinks`, `ProfileActivity.openUrl`),
внешний вид карточки не меняется. Проверка: `check-upstream-series.py android`
(патч ложится на закреплённую ревизию вместе со всей серией).

### 0412. Меню мини-приложения и аватар чата

- `BotFullscreenButtons.getMenuIconBounds`, `BotWebViewSheet.openOptions` и `ItemOptions.show` передают координаты нарисованной кнопки в анимацию полноэкранного меню.
- `ActionBarMenuItem.toggleSubMenu` передаёт аватар в `SimpleActionBarMenuOverlay`. Меню использует его координаты, а фото продолжает рисоваться в шапке под меню.

### 0413. Загрузка чатов и сообщений из кэша

- `MessagesStorage.getMessagesInternal`, `getDialogs` и `loadFilterCachedDialogsInternal` собирают уникальные идентификаторы пользователей, чатов и эмодзи в порядке обнаружения. Те же коллекции передаются загрузчику ответов и секретных чатов.

### 0414. Совместимость с Telegram 13.4.6

- `SimBindController`, `NewsHints`, `NewsSettings` и `NewsTranslator` используют разреженные идентификаторы аккаунтов NebulaGram вместо массивов с фиксированным лимитом.
- `DialogsActivity.ContentView` хранит отдельный drawable для стеклянной шапки списка чатов.

### 0416. Первый вход в профиль и стекло секций

- `ProfileActivity` обновляет отступ незакрытой прокруткой шапки при поздней загрузке баланса или музыки и сверяет положение списка после завершения перехода. Загрузка видимого аватара получает повышенный приоритет.
- `ProfileActionsView` позволяет увеличить круглые кнопки и их иконки в оформлении NebulaGram.
- `NebulaSectionGlass` использует один фон на список для видимых карточек профилей, каналов, участников, общих списков и редакторов. Появление стеклянной подложки учитывает экономию ресурсов и системные анимации.

### 0422. Стекло и отклик в основных настройках Telegram

- Включённый эффект использует общий рендерер скруглённых секций вместо непрозрачной заливки декоратора. При отключении возвращается штатная отрисовка списка.
- Иконки пунктов в Telegram и NebulaGram кратко реагируют на нажатие без перехвата касания. Повторная привязка и отсоединение сбрасывают состояние.
- Дополнение 0471: `RecyclerListView.useNebulaSettingsMaterial()` включает отрисовку секций в «Настройках чатов» и остальных подключённых списках. Штатный декоратор возвращается при выключении стекла. `NebulaComposerStyle` рисует иней из 0463 по границам капсулы, а не всего контейнера кнопок.

### 0423. Размер быстрых реакций

- Увеличение по выбору пользователя применяется только к эмодзи обычной панели реакций. Размеры областей нажатия и платные звёзды не меняются.

### 0424. Цитата для выделенных сообщений

- Необязательная кнопка в шапке открывает предпросмотр не более десяти сообщений одного диалога. Право экспорта проверяется повторно при формировании файла.
- В секретных чатах, для защищённых, платных и временных сообщений экспорт недоступен. Вместо скрытых данных отправителя отрисовывается нейтральная маска.

### 0425. Материал панели ИИ

- Внешний контейнер не перекрывает размытие диалога, только если связанная панель действительно может его нарисовать. При экономии ресурсов, без окна чата или на Android до 12 сохраняется штатный фон.

### 0426. Границы статусов в заголовке

- Для центрированного заголовка смещение учитывается до ограничения по правому краю. В расчёт входят текущие размеры обоих значков, включая промежуточный масштаб во время анимации. Обычный заголовок сохраняет штатное размещение.

### 0461. Переход между темами и поиск чатов

- `ChatActivity.onBottomItemsVisibilityChanged` передаёт прогресс штатного перехода в `NebulaComposerStyle`. Фон поля расширяется на ширину подсказки, а после отмены возвращается в исходное состояние.
- `DialogsActivity` учитывает высоту панели при раскрытии поля поиска. Отступ применяется и при открытой боковой панели. Размеры списка и координаты касаний остаются штатными.

### 0462 — повторная проверка защиты содержимого
- ChatActivity повторно проверяет запрет перед копированием, пересылкой и экспортом. Двойное нажатие, меню и множественный выбор используют состояние исходного чата.

### 0463 — иней на поле ввода
- ChatActivityEnterView связывает край поля сообщения с длиной текста. Trim отписывается при отсоединении и выключении инея. Встроенное превью работает локально.

### 0472 — защита копирования и пересылки
- Проверка исходного чата при выборе текста, копировании блоков кода, свайпе и выборе адресата. Пустая или устаревшая ссылка на исходную группу не даёт разрешения.

### 0475 — Общая подложка меню вложений

`0475-attachment-tray-surface.patch`:

- `ChatAttachAlert.java` (+13/−2), `usesNebulaTray`, `dispatchDraw`, `getShadowDrawableColor(boolean)`: выбор общей подложки обычных вкладок, включая опрос и контакты. Резервный цвет приподнимает только почти чёрные оттенки. Отдельные фоны, боты и сетка галереи не получают размытую подложку.
- `AttachSheetChrome.java` (+6/−2), `drawBehind`: стекло в границах панели до рисования ручки. Используется тот же захват, что у карточек; при недоступности размытия остаётся штатный фон. Затемнение чата, жесты, IME и отступы не меняются.

### 0473 — кнопки действий в профиле
- В стиле iOS круги `ProfileActionsView` вырастают с 48 до 52 dp, значки с 24 до 26 dp. Верхнее поле компенсирует разницу, подписи и высота ряда остаются на прежних местах. Другие стили используют прежнюю геометрию.

### 0474 — строка недавнего поиска
- `DialogsSearchAdapter` привязывает `NebulaRecentHeader` только к истории поиска. В строке сохранены штатные надписи и подтверждение очистки; кнопка учитывает тему и направление письма.

### 0478. Message menu optional actions

The local settings preview is independent from real chat permissions. The private-reply and text-selection settings only hide an otherwise available action; native eligibility and export restrictions stay in place.

### 0503 — загрузка истории при открытии чата

- В `ChatActivity` запрос первой страницы опережает чтение администраторов и полной информации о чате. Для обычной истории при временной ошибке первой загрузки доступен повтор.
- При промахе мимо первого непрочитанного сообщения `MessagesController` запрашивает историю с нужной позиции. Для открытой группы или канала с известным верхним сообщением он использует сведения из списка диалогов. При отсутствии этих данных остаётся запрос `getPeerDialogs`. Если запрос вернул пустой список, загрузка продолжается через `getHistory`.
- В разделе «О приложении» → «Загрузка чатов» можно запустить замер пяти открытий групп и каналов. Время считается от входа в экран до поступления первой страницы в интерфейс. Отдельно видны ожидание очереди, чтение базы, запросы и обработка ответа. Результаты хранятся в памяти. Закрытие экрана до ответа отмечается отдельно.
- Убраны патчи перехвата удалений, обработки таймеров, выделения и хранения удалённых сообщений. Приложение больше не открывает файлы старого архива. Настройки архива исключены из резервных копий, их номера в истории поиска зарезервированы.
- Регрессии проверяют `check-history-loading.py`, `check-deleted-retention.py`, `check-settings-routes.py` и `check-render-hot-path.py`.

### 0524 — подарки профиля перед аватаркой и обход аватара

`0524-profile-gifts-front-and-avoid-avatar.patch` + `NebulaGiftOrbit.Field` + `NebulaProfileArt.Actions`:
- `NebulaGiftOrbit.Field`: добавлены `avoid(cx, cy, radius)` и `clearTarget(...)`, чтобы целевые точки орбиты сдвигались за границу аватара, а свободные и брошенные пузыри упруго отскакивали и не перекрывали аватар (схваченный пальцем пузырь свободно переносится поверх него).
- `ProfileGiftsView`: массив `nebulaFrontOf` держит свободные и схваченные пузыри в `nebulaFrontLayer` поверх аватара (за аватар они уходят только при активном сворачивании шапки `collapse < 0.85`). В iOS-профиле нижняя граница ограничена `-dp(2)` от нижнего края аватара, `getGiftUnder` проверяет `nebulaOrder` сверху вниз.
- `NebulaProfileArt.Actions`: единый диаметр круглых кнопок (`preferred = dp(60)`, `actionIconSize = dp(30)`, `actionCircleRadius` со смещением `-2 dp` вместо `-4 dp`) — и в своём профиле, и в чужих/групповых профилях круги теперь одного размера `56 dp` (высокие широкие кнопки `wideButtons` сохраняют `46 dp`).

Проверки: `check-gift-orbit.py`, `check-profile-banner.py`, `tests/android/check-profile-card-anchor-and-buttons.py`.

### 0532-profile-awards.patch

`ProfileActivity`: вход в локальные достижения рядом со своим аватаром. Эффект «В корзину» использует существующую точку подключения 0488.

### 0531-banner-damage.patch

`ProfileActivity.avatarImage.invalidate`: при обновлении видео или GIF перерисовать весь контейнер баннера и кнопки до записи кадра. `Hero` выбирает готовый кадр до рисования аватара.

### 0530-live-banner.patch

`ProfileActivity.avatarImage.onDraw`: обновление шапки и стекла при смене кадра видео/GIF. `NebulaProfileStyle` сохраняет тон страницы на время показа одного источника. `NebulaSegments` не рисует подложки неактивных вкладок.

### 0529-header-and-bot-motion.patch
ActionBar: снег и прокрутка счётчика; ProfileActivity, ProfileActionsView: раскрытие аватара и масштаб кнопок бота.

### 0536-round-camerax-manual-lenses.patch

В кружках CameraX перечисляет физические модули активной задней камеры. RoundVideoCameraController назначает выбранный модуль выходу Camera2 на существующей поверхности записи. При отказе или отсутствии первого кадра возвращается в AUTO. Проверка — scripts/check-camera-lenses.py.

### 0537-profile-avatar-transition.patch

Открытие профиля из аватарки автора сообщения включается отдельно в настройках профиля. По умолчанию используется штатный переход Telegram. При возврате кнопкой или свайпом NebulaProfileTransition ищет видимую аватарку по диалогу и сообщению в заново подключённом списке. Проверка — scripts/check-profile-avatar.py.

### 0549-clear-profile-controls.patch

В режиме «Профиль как в iOS» верхние кнопки и ряд действий используют один размытый кадр баннера. При сворачивании шапки Telegram снова подставляет фон списка. У кнопок остаётся преломление по краю без блика, тени и обводки. Обычная аватарка не светится. Ореол появляется только при выборе украшения собственного профиля.

Круги диаметром 54 dp и интервалы между ними соответствуют ProfileHeaderLayout в Telegram для iOS. На узких экранах сначала сокращаются интервалы. Режим широких кнопок занимает доступную ширину. Карточки сведений получают однотонную заливку в цвет страницы.

Проверки выполняют `scripts/check-profile-banner.py` и `tests/android/check-profile-card-anchor-and-buttons.py`.

### 0554-stable-profile-subtitle.patch

В `ProfileActivity.java` обычная прокрутка, растягивание шапки и возврат из раскрытой фотографии используют одинаковый отступ между названием и статусом. Высота аватарки вычисляется в одной системе координат. В портретном режиме с увеличенным заголовком сохраняются дополнительные 8 dp.

`scripts/check-profile-avatar.py` проверяет положение обеих строк при переходе через порог растягивания и обратно для девяти плотностей экрана, двух ориентаций и обоих стилей профиля.

### 0555-reaction-counter-contrast.patch

В `ReactionsLayoutInBubble.java` цвет числа и превью при удержании выбирается после смешивания цветов плашки. Для полупрозрачной реакции учитывается фон сообщения. При смене счётчика анимация начинается с исходного цвета темы, чтобы контрастная цифра не мигала.

В `ReactionTabHolderView.java` список поставивших реакцию использует один расчёт при выборе вкладки и обновлении темы. Проверки в `scripts/check-render-hot-path.py` охватывают обычный и компактный режимы, служебные сообщения, смену количества и переходы между вкладками.

### 0556-convex-glass-edge.patch

На Android 13 и выше оба шейдера стекла преломляют фон вдоль нормали к контуру. Максимум смещения приходится на первые 18% ширины края. Центр остаётся неподвижным, а обратный наклон ограничен, чтобы изображение не переворачивалось. Ширина зоны учитывается и при расчёте стрелки меню. Проверка в `scripts/check-glass-edge.py` охватывает все значения ползунка и отключение эффекта.

### 0557-glass-menu-tip.patch

К центру стрелки всплывающего меню направление преломления плавно сходится к оси стрелки. Фон на стыке граней остаётся непрерывным. Обе стороны используют одну выборку на пиксель.

### 0558-readable-media-selection.patch

В сетке галереи цвет номера и галочки проверяется по заливке выбранного кружка. Градиентные заливки и вырезанные галочки остаются прежними. Номера центрируются по метрикам шрифта и границам индикатора. В полноэкранном просмотре и на счётчике вложений действует та же проверка контраста.

### 0559-adaptive-chat-title-spring.patch

Ширина адаптивной капсулы зависит от более длинной строки шапки. Короткие статусы меняют ширину начиная с 76 dp внешнего размера. Пружина сохраняет скорость при смене статуса и учитывает границы соседних кнопок. На время расширения текст ограничен текущими границами стекла. При смене ширины окна или отключённых анимациях новый размер применяется сразу.

### 0560-unread-divider-topic-inset.patch

В чате разделитель непрочитанных учитывает видимую ширину боковой панели тем при анимации, привязке и возврате ячейки на экран. При плавающей шапке фон, текст и стрелка образуют одну капсулу. В обычном и компактном режимах полоса ограничена областью переписки. Высота строки и логика прочтения сохранены.

### 0561-floating-sheet-and-menu-surface.patch

ActionBarPopupWindow рисует единую маску кнопки и панели. В стандартных списках BottomSheet и формах ScrollView без клавиатуры перетаскивание передаётся NebulaFloatingSheet. Вложенная прокрутка доступна в верхнем положении. Для собственных контроллеров камеры, редакторов и галереи сохраняются их обработчики жестов.

### 0562-profiles-menu-and-followups.patch

LaunchActivity проверяет расписание при возвращении. DialogCell применяет вид текущей папки. В ChatActivity удержание меню открывает редактор. Для отправленных сообщений доступно «Жду ответа». Прямые ответы попадают в MessagesController и отменяют локальное напоминание. Формат NG1 проверяется scripts/check-nebula-look.py.

### 0564-round-video-shape-motion.patch

При записи видеосообщения панель выбора формы раскрывается по центру, а кнопки камеры плавно уступают ей место. Контур записи повторяет форму маски при смене фигуры. Проверка scripts/check-round-shape-motion.py охватывает повторные переключения, разные частоты кадров, отключение анимации и зоны нажатия.

### 0565-media-selection-round-contrast.patch

В галерее номер фотографии вычисляется по фактическому началу списка у каждого адаптера. Скрытая камера не сдвигает фотографии. При касании проверяются привязка ячейки и соответствие текущему объекту из GalleryPhotoPool. В NebulaZoomSlider цвет цифр зависит от заливки выбранного масштаба и оттенка стекла. Проверки находятся в scripts/check-chat-native.py и scripts/check-camera-zoom-colors.py.

### 0566-rounded-recipient-sections.patch

В GiftRecipientSheet и UsernameAssign.TargetsSheet после подключения стеклянной шапки вызывается BottomSheetWithRecyclerListView.configureNebulaRecipientSections. Края строк обрезаются по скруглению карточек. Секции получают штатный фон темы без второго полупрозрачного слоя и чёрной маски в углах. Поиск, выбор получателей и поведение списков без стекла сохраняются.

### 0567-isolate-chat-list-weather.patch

В DialogsActivity погода рисуется в отдельном слое поверх списка. Кадры частиц обновляют только этот слой. Шапка и стеклянные панели больше не получают вызов ContentView.dispatchDraw от таймера снега. При выключенной погоде слой скрыт.

### 0568-composite-message-video-in-viewer.patch

В PhotoViewer.createVideoTextureView для видео из сообщений при аппаратном ускорении выбирается TextureView. Видео и элементы просмотра находятся в одном окне с момента привязки проигрывателя. Меню не переключает поверхность и не перезапускает проигрывание. Редактор, передача готовой текстуры и вариант без аппаратного ускорения сохраняют прежний выбор. Проверка в scripts/check-gallery-video.py.

### 0569-verified-badge-contrast.patch

Theme разрешает цвет галочки канала относительно фона значка для общей и локальной палитры. ProfileActivity.updateVerifiedBadgeColors проверяет оба цвета после интерполяции при открытии профиля, смене оформления, цвета канала и переходе к медиа. Развёрнутая шапка сохраняет штатный значок verified_profile.

### 0570-home-and-search-glass.patch

DialogsActivity использует общий матовый слой для шапки, строки поиска и вкладок. Световые полосы, обводка и тень отключены только у этих поверхностей. FragmentSearchField сохраняет степень раскрытия при смене темы и пропускает полностью прозрачные слои.

### 0571-gif-message-actions.patch

ChatMessageCell убирает троеточие с GIF и пропускает касания в его бывшей области, в том числе при повторном использовании ячейки видео. Сохранены долгое нажатие, действия специальных возможностей и меню обычного видео.

### 0572-profile-bio-and-gift-glass.patch

AboutLinkCell плавно скрывает конец последней строки внутри слоя текста. Вкладки и кнопка подарков используют стекло профиля. Карточки обычных подарков получают собственную линзу и общий фон страницы без захвата содержимого списка. При отсоединении карточка освобождает ссылку на фон. Коллекционные подарки сохраняют рисунок.
