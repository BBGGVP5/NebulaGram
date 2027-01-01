# Реестр хуков — ios

Каждый патч в `patches/ios/` обязан быть описан здесь.
Патч без записи не принимается: см. docs/UPSTREAM.md, раздел 4.

| Патч | Файл апстрима | Якорь | Назначение | Строк |
|---|---|---|---|---|
| 0216-attachment-camera-selection.patch | `MediaPickerScreen.swift`, `MediaPickerGridItem.swift`, `MediaPickerMediaGridHost.swift` | `cameraCellSubject`, `setup`, `tapped`, `openMedia` | Скрытая камера не запрашивает доступ и не занимает место во вложениях. При обновлении медиатеки обе сетки проверяют привязку фото перед выбором. | 40 |
| 0211-convex-glass-edge.patch | `GenerateMesh.swift`, `LegacyGlassView.swift`, `GlassBackgroundComponent.swift` | `computeDisplacement`, `update` | Линза только на фоне. Кэш учитывает форму кривой. На iOS 26+ системный эффект, на совместимых устройствах с iOS 17+ сетка Telegram. | 60 |
| 0212-chat-contrast-layout-and-video.patch | `PresentationTheme.swift`, `ReactionButtonListComponent.swift`, `ReactionListContextMenuContent.swift`, `ChatMessageReplyInfoNode.swift`, `MessageInlineBlockBackgroundView.swift`, `ChatTextInputActionButtonsNode.swift` | `reactionActiveForeground`, `drawContents`, `sendButtonGlassIcon` | Контраст реакций, предпросмотра, вкладок, цитат, значка и цены отправки. Отсев устаревших кадров счётчика. | 74 |
| 0212-chat-contrast-layout-and-video.patch | `HorizontalTabsComponent.swift`, `PeerInfoHeaderNode.swift`, `ChatMessageInteractiveMediaNode.swift` | `updateScrolling`, `subtitleOffset`, `nebulaSetBubbleVisibility` | Обводка и линза папки используют общую геометрию. У строки участников одна базовая линия. Отложенные события плеера привязаны к текущему видео. | 47 |
| 0145-home-screen-widgets.patch | `Telegram/WidgetKitWidget/TodayViewController.swift` | `AvatarItemView.body`; `WidgetView.body`, `chatBottomLine`, `chatsUpdateTimestampView`; `AvatarsWidgetView.body` | Компоненты NebulaWidgetSurface со штатными ссылками на аккаунт/чат, системным тоном и удаляемым фоном. Не меняет провайдеры, интенты и семейства WidgetKit. | 9 |
| 0001-nebula-settings-bootstrap.patch | `submodules/SettingsUI/BUILD` | `deps` | Зависимость нативного экрана от отдельного Foundation-модуля | 1 |
| 0001-nebula-settings-bootstrap.patch | `PeerInfoScreen/Sources/PeerInfoScreen.swift` | `PeerInfoSettingsSection.appearance` | Отдельная секция NebulaGram | 1 |
| 0001-nebula-settings-bootstrap.patch | `PeerInfoScreen/Sources/PeerInfoSettingsItems.swift` | `languageName` | Пункт NebulaGram, уникальный id 9700 | 4 |
| 0001-nebula-settings-bootstrap.patch | `PeerInfoScreen/Sources/PeerInfoScreenSettingsActions.swift` | `case .appearance` | Переход к нативному экрану | 2 |
| 0001-nebula-settings-bootstrap.patch | `ChatListFilterTabContainerNode/BUILD` | `deps` | Зависимость полосы папок от store | 1 |
| 0001-nebula-settings-bootstrap.patch | `ChatListFilterTabContainerNode/Sources/ChatListFilterTabContainerNode.swift` | `updateText`, `updateLayout`, конец `init` | Скрытие счётчиков и их ширины, наблюдение с освобождением токена. Настоящие числа и VoiceOver не меняются | 14 |
| 0038-folder-title-native.patch | `submodules/ChatListUI/Sources/ChatListController.swift` | `ChatListLocationContext.updateChatList` | Показывает выбранную папку в заголовке главной при совпадении ID с видимым списком; при быстром свайпе не подставляет название прежней папки | 17 |
| 0045-folder-outline.patch | `submodules/TelegramUI/Components/ChatList/ChatListFilterTabContainerNode/Sources/ChatListFilterTabContainerNode.swift` | `update` | Добавляет тонкий контур к выбранной папке в цветах текущей темы, обновляет его через существующее наблюдение настроек | 14 |
| 0046-hide-chat-list-search.patch | `submodules/ChatListUI/Sources/ChatListControllerNode.swift` | `ChatListNavigationBar.search` | Скрывает встроенную строку поиска по настройке, но возвращает её при активном поиске; отдельное действие поиска остаётся доступным | 3 |
| 0047-glass-highlights.patch | `submodules/TelegramUI/Components/GlassBackgroundComponent/Sources/GlassBackgroundComponent.swift` | `nebulaCustom` | Подключает настройку бликов к нашему материалу и старому стеклу; системный Liquid Glass остаётся под управлением iOS | 4 |
| 0048-glass-depth.patch | `submodules/TelegramUI/Components/GlassBackgroundComponent/Sources/GlassBackgroundComponent.swift` | `nebulaCustom` | Управляет тенью нашего стекла и старого материала через общие локальные настройки глубины и выключатель | 6 |
| 0049-glass-opacity.patch | `submodules/TelegramUI/Components/GlassBackgroundComponent/Sources/GlassBackgroundComponent.swift` | `nebulaCustom` | Применяет ползунок плотности к нашему материалу, сохраняя сплошной фон при Reduce Transparency | 1 |
| 0050-glass-blur.patch | `submodules/TelegramUI/Components/GlassBackgroundComponent/Sources/GlassBackgroundComponent.swift` | `NebulaGlassMaterialState` | Передаёт силу размытия в собственный материал; iOS выбирает доступный нативный уровень размытия | 1 |
| 0039-hide-attachment-camera.patch | `submodules/MediaPickerUI/Sources/MediaPickerScreen.swift` | `MediaPickerScreenImpl.Node.init` | Убирает камеру из первой ячейки обычной галереи вложений, сохраняя явную съёмку и создание аватара/стикера | 3 |
| 0040-chat-menu-search.patch | `submodules/TelegramUI/Sources/ChatController.swift` | `Conversation_Search` в меню аватара | Настройка поиска только в меню собеседника и темы, без отключения штатного поиска по сообщениям | 4 |
| 0041-topic-mute-menu.patch | `submodules/TelegramUI/Sources/ChatController.swift` | Меню аватара темы | Показывает существующее нативное действие отключения уведомлений темы по настройке `menu_mute` | 4 |
| 0042-call-menu.patch | `submodules/TelegramUI/Sources/ChatController.swift` | Меню аватара собеседника | Голосовой и видеозвонок обычному пользователю через штатный вызов Telegram по настройкам `menu_call`/`menu_video` | 20+ |
| 0043-hide-chat-dividers.patch | `submodules/ChatListUI/Sources/Node/ChatListItem.swift` | Раскладка ячейки чата | Скрывает штатную линию между чатами по настройке `hide_dividers` | 2 |
| 0019-profile-badge-interaction.patch | `PeerInfoScreen/Sources/PeerInfoHeaderNode.swift` | `nebulaBadgeTapped`, `updateNebulaBadge` | Анимация значка профиля, карточка с «Подробнее» и нативное окно с описанием; учитывает Reduce Motion и язык интерфейса | 50+ |
| 0020-ai-message-actions.patch | `TelegramUI/Sources/ChatInterfaceStateContextMenus.swift` | `Conversation_ContextMenuTranslate` | Направляет перевод в выбранный Nebula AI, добавляет пересказ и инструменты для разрешённого одиночного текста | 40+ |
| 0021-ai-draft-action.patch | `TelegramUI/Sources/ChatController.swift` | `Conversation_Search` | Добавляет ИИ-действие для черновика и вставляет подтверждённый результат обратно в поле ввода | 20+ |
| 0022-alternate-app-icons.patch | `Telegram/BUILD` | `alternate_icon_folders` | Включает 16 Nebula `.alticon` в пакет iPhone/iPad | 16 |
| 0022-alternate-app-icons.patch | `Telegram/Telegram-iOS/AlternateIcons.plist`, `AlternateIcons-iPad.plist` | `CFBundleAlternateIcons` | Регистрирует только реально включённые варианты для системного выбора иконки | 96+ |
| 0023-native-transition-style.patch | `submodules/Display/BUILD`, `Source/Navigation/NavigationController.swift` | `setViewControllers` | Переключает системную кривую анимации для переходов по настройке, учитывает Reduce Motion и сохраняет нативные жесты | 12 |
| 0024-chat-lock-gate.patch | `submodules/TelegramUI/Sources/ChatController.swift` | меню чата, `viewWillAppear`, `viewWillDisappear` | Настройка PIN/пароля и непрозрачный экран блокировки до показа защищённого чата и при уходе приложения в фон | 20 |
| 0025-welcome-language.patch | `submodules/AuthorizationUI/Sources/AuthorizationSequenceSplashController.swift` | `languageChanged` | Открывает собственный экран выбора языка обзора, сохраняя штатную локализацию при переходе к входу | 8 |
| 0026-badge-details-artwork.patch | `submodules/TelegramUI/Components/PeerInfo/PeerInfoScreen/Sources/PeerInfoHeaderNode.swift` | `nebulaBadgeTapped` | Показывает реальный значок в окне «Подробнее»; анимация учитывает Reduce Motion | 2 |
| 0027-badge-init-order.patch | `submodules/TelegramUI/Components/PeerInfo/PeerInfoScreen/Sources/PeerInfoHeaderNode.swift` | `init` | Подключает обработчик нажатия после `super.init()`, как требует Swift | 2 |
| 0028-primary-nebula-icon.patch | `Telegram/BUILD` | `composer_icon_folders` | Делает фирменную иконку NebulaGram основным ресурсом iOS до первого запуска | 1 |
| 0029-default-nebula-theme.patch | `submodules/TelegramUIPreferences/Sources/PresentationThemeSettings.swift` | `defaultSettings` | Использует фирменный синий акцент при первом запуске, сохраняя выбор темы существующих пользователей | 1 |
| 0030-round-video-zoom-slider.patch | `submodules/TelegramUI/Components/VideoMessageCameraScreen/Sources/VideoMessageCameraScreen.swift` | `Node` | Добавляет нативный ползунок зума с пределом активной камеры к записи круглого видео | 7 |
| 0146-nebulalink-widget.patch | `Telegram/WidgetKitWidget/TodayViewController.swift` | `AllWidgets.body` | Самостоятельная карточка NebulaLink рядом с прежними быстрыми действиями. Две ширины, один переход, без данных аккаунта и статуса подключения. | 1 |

| 0032-ai-home-chat.patch | `submodules/ChatListUI/Sources/ChatListController.swift`, `submodules/TelegramUI/Sources/TelegramRootController.swift` | `storyButton`, `addRootControllers`, icon rendering | Опциональная кнопка ИИ на месте камеры со штатным стеклом, живое обновление выбора и открытие UIKit-чата через уведомление, ограниченное текущим root controller | 30+ |
| 0033-navigation-parity.patch | `TelegramRootController.swift`, `PeerInfoScreen.swift`, `PeerInfoNavigationButtons.swift`, `PeerInfoNavigationItems.swift`, `ChatListController.swift`, `TabBarContollerNode.swift`, `TabBarComponent.swift` и Bazel `BUILD` | штатные контроллеры вкладок, кнопки шапки и компонент нижней панели | Отдельная вкладка профиля, скрытие профиля/настроек с запасным переходом, подписи и компактная ширина нижней панели, скрытие камеры и создания чата на главной; изменения применяются без перезапуска | 60+ |
| 0034-hide-send-as.patch | `ChatTextInputPanelNode.swift`, `ChatTextInputPanelNode/BUILD` | `hasSendAsButton`, `displaySendAsAvatarButton`, `requestLayout` | Скрывает аватар «Отправить от имени» в обоих проходах измерения и отрисовки, освобождает место в поле ввода и обновляет панель без смены отправителя | 15 |
| 0035-chat-title-alignment.patch | `ChatTitleView.swift`, `ChatTitleView/BUILD` | `titleFrame`, `activityFrame`, `requestUpdate` | Переключает положение заголовка и подзаголовка чата между штатным центром и выравниванием влево; обновляет открытый чат при смене настройки | 15 |
| 0162-media-reply-search.patch | `ChatPresentationInterfaceState.swift` | `ChatSearchData` | Хранит вид контента отдельно от автора и запроса; не теряет тип при обновлении результатов. | 16 |
| 0162-media-reply-search.patch | `SearchMessages.swift` | `fromInputPeer` | Если автор стал недоступен, не расширяет поиск до всего чата. | 4 |
| 0162-media-reply-search.patch | `ChatSearchNavigationContentNode.swift` | `updateLayout; update` | Меню типов сообщений в строке поиска обычного облачного чата. | 15 |
| 0162-media-reply-search.patch | `ReplyAccessoryPanelNode.swift` | `messageView; updateState` | Кнопка времени на исходном доступном медиа, проверка длины и актуального ответа, независимые жесты. | 53 |
| 0162-media-reply-search.patch | `ChatControllerLoadDisplayNode.swift` | `beginMessageSearch; toggleMembersSearch` | Возвращает исходный текст после выбора или отмены выбора автора. | 11 |
| 0162-media-reply-search.patch | `ChatControllerNode.swift` | `searchNavigationNode; loadMoreSearchResults` | Меняет фильтр, сбрасывает предыдущую страницу и отбрасывает запоздалую выдачу. | 15 |
| 0162-media-reply-search.patch | `ChatControllerUpdateSearch.swift` | `derivedSearchState` | Передаёт тип, автора и тему в штатный peer-поиск, в том числе без слова. | 8 |
| 0162-media-reply-search.patch | `ChatTagSearchInputPanelNode.swift` | `displaySearchMembers` | Выбор участника после ввода запроса в разрешённых группах. | 2 |
| 0036-next-channel-prompt.patch | `TelegramUI/Sources/ChatController.swift` | `updateNextChannelToReadVisibility`, `updateChatPresentationInterfaceState` | Отключает предложение перейти к следующему каналу без изменения счётчиков; пересчитывает открытый чат при смене навигации и формата времени | 15 |
| 0037-message-time-seconds.patch | `StringForMessageTimestampStatus.swift`, `ChatMessageDateAndStatusNode/BUILD` | `stringForMessageTimestamp` | Передаёт параметр `withSeconds` штатному форматтеру для обычных, отредактированных и импортированных сообщений | 6 |

Полные пути PeerInfoScreen: `submodules/TelegramUI/Components/PeerInfo/PeerInfoScreen/`.
Полные пути ChatListFilterTabContainerNode: `submodules/TelegramUI/Components/ChatList/ChatListFilterTabContainerNode/`.
База: `6ad963e5b62d354da79040f388ae2b9132fb17b8`, Telegram iOS 12.9.2.
Адаптер и сгенерированный модуль находятся в `platform/ios/overlay/`, не копируют
целиком изменённые классы Telegram. Статус: экспериментальная интеграция;
проверка применения/синтаксиса не заменяет сборку Telegram и проверку на iPhone.
# Onboarding and NebulaLink additions (2026-09-09)

- `0002-nebula-onboarding.patch`: AuthorizationUI BUILD + welcome controller and
  phone/code/password display nodes. New views come from the overlay; native
  account/code/password actions are unchanged. Compact layout still hides art.
- `0003-nebulalink-proxy-lifecycle.patch`: TelegramUI shared-context startup and
  two module dependencies. NebulaLink uses Telegram's public proxy preferences,
  not changes to TelegramCore or MTProto session logic.
- `platform/ios/build-patches/0001-explicit-unsigned-profile-embedding.patch` is
  **not** a Telegram source-series patch. The IPA tool applies it only to the
  verified nested rules_apple checkout in a disposable build tree, never vendor.
- `check_onboarding.py` compares native auth handlers to the pinned originals.
  `--swift` also SDK-typechecks the UIKit-only artwork/welcome views. Whole-module
  AuthorizationUI/NebulaLinkUI compilation belongs to the native/IPA build gates.

# Launch without an App Group (2026-09-10)

- `0013-app-group-fallback.patch`: `submodules/TelegramUI/Sources/AppDelegate.swift`.
  Anchors: the container lookup in `application(_:didFinishLaunchingWithOptions:)`
  and `sharedContainerIdentifier` on the background URLSession. 12 lines.

  Upstream needs `group.<bundle id>` and, without it, presents "Error 2" on a
  window it has not filled — a black screen. A sideloaded build normally has
  no such group: a personal Apple team cannot create App Groups at all, and a
  re-signing tool that rewrites the bundle id rarely registers a matching one.
  The lookup now falls back to the application's own Application Support
  container, and the background session only claims the group when it exists.

  Only the main app is patched. The nine other lookups belong to extensions
  (share, notification service/content, widget, Siri, broadcast upload), which
  a build without the group cannot run anyway; they keep failing as before.
  A properly provisioned build never reaches the fallback, so nothing about
  it changes — and data written to the private container does not migrate if
  the group later appears.


# Native tab-bar appearance (2026-09-13)

- `0015-native-tab-bar-appearance.patch`: `GlassBackgroundComponent.swift` and
  `TabBarComponent.swift`. Marks the existing native tab-bar container; its glass
  descendants retain upstream appearance even when Nebula adaptive quality reduces
  other surfaces. No tab/control replacement, custom dimensions, or new icons.
- `0011-bottom-navigation.patch` continues to filter/reorder native controllers,
  retaining selected controller identity. Search, liquid selection, badge and
  gesture implementations remain upstream. The bootstrap test compares the entire
  TabBarComponent against the pin after removing the single marker assignment.
- Other adaptive-glass fallback surfaces now explicitly clip their material.
  Verification on an iPhone (including low-power mode, hidden Contacts, reordered
  tabs, search and dark/light appearance) is still required; patch tests are not a
  UIKit/IPA compilation or device screenshot test.

# Chat entry points (2026-09-18)

- `0016-chat-interaction-entry-points.patch`: the expanded-input button in
  `ChatTextInputPanelNode.swift` follows the native rich-input capability, not
  `isAIEnabled`. The upstream multiline height/empty-text conditions, input-mode
  kill switch, editor handoff, draft synchronization and send validation remain.
- `ChatController.swift`: when no default reaction can be resolved, open the
  existing message context menu rather than silently consuming a double tap.
  Existing reaction eligibility, channel restrictions and paid-reaction flow
  are unchanged. This does not promise reactions in channels that disable them.
- `check-bootstrap.py` applies the full series against the pin and checks these
  anchors alongside the native-tab-bar invariant. iPhone interaction tests and
  an Apple SDK build remain required.

# Profile badges (2026-09-20)

- `0017-profile-badges.patch` adds the NebulaSettingsContract dependency and
  regular/expanded profile title badge views to PeerInfoScreen. Assignments are
  fetched only for opened user profiles (including own profile/settings), not
  groups, topics or Saved Messages. Native Premium/status/verification icons keep
  their layout and interactions; the new badge reserves its own title width.
- `NebulaBadges` reads the existing public HTTPS `/v1/badge/{id}` endpoint. It has
  no admin credentials or exposed server settings. Requests are coalesced, main
  queue delivery is guaranteed, the 256-entry memory cache stores assignments and
  empty results for 24 hours, and failures for 60 seconds. Reopening a profile
  after expiry refetches; there is no background polling or contact enumeration.
- `NebulaProfileBadgeImages.swift` embeds byte-identical Android supporter and
  user-selected Mira PNGs. Regenerate with `generate-badge-artwork.py` when changing
  either artwork; `--check` enforces cross-platform identity. Three other custom
  badge vectors are drawn by UIKit without emoji or SF Symbols substitutions.
- XCTest covers the service/cache contract without network access. Bootstrap
  checks preserve native icon code and SDK-typecheck the UIKit artwork. The full
  IPA build and physical-device checks (long names, avatar expansion, light/dark
  appearance, simultaneous Premium/status badges) remain separate validation.

# Wide posts (2026-09-21)

- `0018-wide-posts.patch` routes the opt-in `wide_posts` preference through
  ChatMessageBubbleItemNode's existing full-width layout for broadcast channels.
  Private chats and groups retain native widths. Share buttons,
  avatars, delivery failures and system message/media limits retain their
  native insets. Sponsored posts retain their native width policy.
- The shared store exposes a default-false editable/transferable boolean.
  Loaded bubble nodes observe changes and request a native message relayout;
  weak captures and SettingsObservation lifetime release subscriptions.
- Android uses the same preference key with cached reads, text cache invalidation
  and native full-width single photo/video/GIF measurement. Albums, stickers
  and round videos keep their existing native sizing paths.
- Geometry/default/import/cache regressions and bootstrap checks run in CI;
  scrolling, media aspect ratio and larger-font visual QA still need devices.

# Profile Premium/status visibility

- `0051-profile-premium-visibility.patch` observes the editable `hide_premium_status`
  setting from an open profile and recomputes its native status icon layout.
- `0052-chat-list-premium-visibility.patch` hides the same status icons in
  chat-list rows and relayouts visible rows when the value changes. Verification
  and NebulaGram assignment badges remain visible.
- `0053-chat-title-premium-visibility.patch` applies the same preference in the
  native legacy and component-based chat titles. Both refresh when the value
  changes. Other surfaces need separate consumers before global iOS parity.

# Folder tab styles

- `0054-folder-style.patch` renders native folder tabs as titles, icons, or
  icons with titles. Custom emoji entities and their UTF-16 offsets are kept
  intact, while VoiceOver reads the original folder name in icons-only mode.
- The existing tab-container observation applies style changes immediately.

# Experimental memory screen

- `0055-memory-warning-root.patch` installs the optional low-memory observer
  when the native root controller starts. The Settings screen samples process
  resident memory only while visible and stores the warning preference locally.

# Cherrygram story archive controls

- `0056-story-auto-archive.patch` listens to the real story-subscription stream
  and applies Telegram's native per-peer hidden-story action for the selected
  user/channel categories. Settings are local to the current account; peers
  are deduplicated for the lifetime of the chat-list controller. Changing the
  setting also processes currently visible subscriptions.
- The Chats screens expose story controls and a separate native archive
  visibility action. Hidden stories and chats retain Telegram's normal recovery
  routes.

# Chat interaction vibration

- `0057-chat-haptics-control.patch` gates native chat-controller, input-panel,
  and swipe-to-reply haptic calls behind a local switch in Chats → Chat behavior. The switch
  does not alter notification vibration or system accessibility feedback.

# Chat snowflakes

- `0058-chat-snowflakes.patch` adds a bounded emitter above the visible chat
  when enabled. It stops on navigation away and under Reduce Motion or Low
  Power Mode, and updates its width with the native chat layout.

# Active-camera zoom and recent UI parity

- `0060-camera-community-tools-profile-parity.patch` adds a Camera capture-queue
  bridge for the active device's neutral/minimum/maximum factors and virtual-lens
  stops. Round recording uses one virtual device so AVFoundation can switch its
  constituent lenses. The video screen reads that device, coalesces input, ramps
  only preset taps, and preserves pinch zoom after release. It keeps Telegram's
  native recorder/cancellation lifecycle.
- Message/draft/home AI entry points carry the current Telegram presentation
  theme. The native camera choice opens the shared centered dimmed popup.
  Message tools route to actual translation/summary requests, speech and local
  tasks; languages use Telegram's catalog with separate Russian/English choices.
- Profile channel, birthday, business details, cover and emoji pattern consumers
  live in PeerInfoScreen/PeerInfoCoverComponent. Photo expansion stays in the
  native gallery path. Reply background, author colors and emoji pattern are
  gated in ChatMessageReplyInfoNode, with chat layout invalidation on changes.
- The glass material cache includes the upstream tint color. Changing a custom
  theme updates the material; unchanged render state retains its effect instance.
- Community loading/rendering lives in the SettingsUI overlay. It follows the
  account's canonical `nebulaguard_channel` peer to its linked community,
  observes native cached peer data, and opens `makeCommunityViewScreen`.
  Native avatar binding is preserved across metadata updates. Non-community
  settings pages do not resolve or subscribe to that metadata.
- These are source hooks. See `platform/ios/PARITY.md` for compilation, packaging
  and physical-device acceptance evidence.


### 0061 — configurable AI translation and composer tools

- ChatController owns visible-chat request lifecycles and updates native translated message attributes through SettingsUI's bounded provider queue. Background/leave cancels work.
- ChatTextInputPanelNode reserves a real 40-point accessory slot; optional tools use the current draft, with stale-draft checks before Apply.
- Native translation language/hide/original actions update the per-chat opt-in. The `nebula-ai` source marker prevents native/Cocoon dispatch for pinned previews and labels the selected-provider mode correctly.
- Message tools and AI settings open the same themed configuration screen. Preferences are independent for incoming/draft languages and never exported with account/chat consent.

### 0072–0081 — October 8 non-camera port

- 0072 carries attributed text through draft/edit/caption and native message tools; strict source equality rejects stale Apply results.
- 0073 attaches NebulaBrowserCore to the ordinary browser WKWebView only; content rules retain ownership through navigation and recompile on preferences.
- 0074 hooks actual message labels/share eligibility/voice queue/profile rows; 0075 enables native rich pasteboard copying.
- 0076 masks presentation clones for account-scoped reversible filters. Original Postbox records, paging, read state and protected-content eligibility are preserved; reveal URLs include a process nonce.
- 0077 uses native gallery seeking and background pause without stopping active Picture in Picture, plus message effect opt-out.
- 0078 raises native account capacity and the actual add-account handler together; existing account authorization remains unchanged.
- 0079 adds a bounded in-memory ZIP entry reader (no extraction) and explicit SettingsUI Svg/ZipArchive dependencies; 0080 uses UUID-scoped imported template icons with native fallback.
- 0081 gates Premium sticker and reaction animation entry points while retaining onHit/completion callbacks and native reaction state.
- Previews, animated settings introductions, named services, roles and glass editor presentation are overlay sources. These patches do not add Android camera backends to iOS.

### 0082 — Instant View and eligible deletion defaults

- ChatController routes inline/external/explicit Instant View links through the native URL handling path when disabled. OpenResolvedUrl handles resolved Instant View pages with the existing browser preference.
- ChatControllerAdminBanUsers initializes the existing `.unsendPersonal` switch from the opt-in preference. Eligibility, confirmation, undo and separate delete-for-me/everyone actions remain native.
- Incomplete legacy AI recovery is an overlay/contract change, not an upstream patch. Opening a draft does not save or select it; credential migration only happens on explicit valid Save.

### 0085 — selection header and forwarding parity

- Adds native header selection actions with eligibility checks and opt-in bottom Without Author action. The optional panel callback avoids changing unrelated panel initializers.
- Carries explicit forwarding options into recipient preview and every direct/draft forwarding path. Ordinary forwarding retains native defaults.
- Moves ordinary selection cancellation to the left, including reply threads; report and message-option states remain native. Appends Go to beginning followed by retained-message cleanup to native history menu routes.


## 0086 — chat preferences, swipe actions and message menu consumers

- Native sticker timestamp positioning/hiding and channel forward-count metadata; no replacement media/reaction layouts.
- Native folder-tab unread pipeline observes `folder_unmuted_only`, disposes its preference observation and selects existing unmuted counts without editing filters.
- Four message item nodes reuse the native swipe recognizer and thresholds; the available order comes from ChatController and actions execute only on `.ended`. ChatController re-fetches and rechecks eligible message data; copy preserves entities and external tools reject protected/secret content. Follow-up overlay uses native `canSetupReply` for Reply.
- Drawing-only arithmetic hint on the native UITextView, with marked-text exclusion and bounds checks.
- Stable semantic ContextMenu action IDs connect real Telegram actions to local visibility choices. Native eligibility is evaluated first; compact rows retain 44-point targets, Edit/Delete/Select stay native. Preview uses the same filter.

## 0087 — account notifications, home title, profile IDs and branding

- Foreground notifications respect the account switch. APS registration filters disabled accounts; token removal follows the native inactive-account path. VoIP calls and native all-account settings are unchanged. Preference observer is disposed with its signal.
- Native root chat-list title responds to the Chats/NebulaGram preference without overriding folder/archive/connection titles.
- Profile ID row delegates numeric formatting to the tested Foundation helper; explicit tap copies. General contains a highlight-only Telegram/Bot API picker.
- Main application Info.plist uses NebulaGram as CFBundleDisplayName. Build 84 was inspected and still had Telegram.
- Related overlays add the nondestructive LocalAuthentication test and pull-to-refresh for both NebulaLink subscription surfaces, with busy and failure cleanup.
- Local ordered-patch/contract/driver checks pass; macOS native/device builds and runtime acceptance are tracked separately in PARITY.md.


## 0088 — actual home folder panel

- `ChatListControllerNode` constructs the current `HorizontalTabsComponent`, not the older peer-picker container. Pass folder title/icon style, outline and glass/solid/minimal panel policy at this call site.
- Optional bottom component uses the existing native tabs/actions; its measured height is reserved in chat-list insets above native bottom controls. Search, selection toolbar and inline-stack layouts retain header placement.
- `ChatListController` obtains interpolation/reordered IDs from the visible component, avoiding stale top-tab ownership.
- `HeaderPanelContainerComponent` and `HorizontalTabsComponent` accept optional presentation parameters with unchanged defaults elsewhere. Solid/minimal style reparents the native content/scroll view, retaining its gesture recognizers and hit tests.
- Settings expose validated `folder_panel_style` and local `folder_tabs_bottom`; store/behavior tests cover persistence and bounds. Physical layout/rotation/reordering remains unverified.


## 0089 — Bazel application display name

The device build consumes `TelegramInfoPlist` in `Telegram/BUILD`, not the Xcode plist changed in 0087. Set the actual generated main-app `CFBundleDisplayName` to NebulaGram. Keep executable/bundle names, identifiers and extension metadata unchanged. IPA validation rejects an incorrect display name before artifact publication. No Swift/native binary code changes.


## 0090 — local Saved Messages labels

One non-expired Saved Messages cloud message can open the label picker. Settings expose the local label browser; AccountContext's native navigation opens the original message. The Foundation index is user-ID scoped and stores only names/message IDs. No Premium flags, server reactions or remote sync are fabricated.


## 0091 — explicit audio transcription choice

An independently persisted audio switch controls the native Nebula recording-menu action. Legacy text-AI visibility is respected until an explicit audio choice is made. Audio setup always offers direct OpenAI/Gemini creation and selects the saved audio profile through a callback without activating it for text chat. Native recording protection/expiration checks remain effective.

## 0092–0093 — Apple local recording transcription

The actual Bazel main plist explains explicitly selected recording recognition; the Xcode plist gains the same Speech privacy key. IPA publication rejects a missing/empty key. Apple on-device recognition is an independent audio service and locale, with permission/runtime availability shown. Telegram's existing software decoder provides bounded mono PCM for OGG/MP4; <=55-second requests require local support and force on-device recognition. A final transcript requires every segment to complete. Background/leave/Stop cancel work and remove private temporary PCM. No Google Nano emulation or implicit cloud fallback.

The existing eligible native recording-menu action also covers normal videos, matching Android audio extraction. It retains copy protection, expiry, secret-chat and size guards. Camera capture/encoders remain untouched. Translation/summary/speech use the existing explicitly selected result tools.

## 0094 — message tool animation context

Pass the native account context into Message tools without changing text, entities or permissions. The swipe entry does the same in its overlay. Speech and Tasks receive that context and use Telegram's animated header renderer instead of the system-label fallback. Shared emoji now use native looping playback while visible, with existing pause/Reduce Motion/rewind ownership.

## 0095 — native recording transcription buttons

Existing voice/round-video buttons route to Nebula while its independent switch is on, and eligible recordings show the button regardless of native Premium trial availability. Native behavior remains when the switch is off or the recording is ineligible. An AccountContext protocol bridge keeps SettingsUI out of the recording-node module graph. The menu, button and Transcribe action share one gate: positive cloud message, bounded recording, no secret/temporary/protected/retained content. Native preview/view-once/layout guards remain. The opened sheet exposes the actual service and explicit Transcribe action; no paid generation or source-message mutation is implicit.

## 0096 — live transcription switch

Actual transcription-switch changes notify the existing owned chat observer list. Refresh visible voice/round-video rows after collecting their message IDs; returning to the chat also refreshes them. This covers settings inside a page sheet where the underlying controller may stay visible. Repeated values and unrelated speech/service changes do not emit the switch notification. Observer cleanup remains in the existing controller lifetime.

## 0097 — transcription bridge type import

The new AccountContext protocol methods reference Postbox.Message. AccountContext already declares the Bazel dependency but did not import that module in its protocol source. Add the explicit import; native run 38052113196 identified this compiler error, which earlier parser/standalone SDK checks cannot detect.

## 0109 — dynamic account entrypoints

Removes all client count checks from profile, settings search, logout and deactivation alternatives. Retains native beginNewAuth and testing-environment routing, account records, logout and session storage. Does not replace the old cap with another numeric constant. Bootstrap checks all five affected sources; full native and device acceptance remain required. Android account registries are a separate migration.

## 2026-10-29 — Telegram iOS 13.1.1 base

The series was rebuilt as commits on 13.0 and moved with `git rebase --onto` to `fb0e62ba` (13.1.1); every
patch still applies strictly and in order. Upstream rewrote the navigation bar into `NavigationBarComponent`
and deleted `NavigationButtonComponent`, `NavigationBarImpl`, `PeerInfoHeaderNavigationButton` and
`PeerInfoHeaderNavigationButtonContainerNode`, so the hooks that lived there moved or were dropped:

- 0033: the profile's Settings button is a `PeerInfoHeaderNavigationButtonKey.settings` in upstream's
  `PeerInfoNavigationButtons`/`PeerInfoNavigationItems`, shown through `PeerInfoNavigationFlags.showsSettingsButton`.
  Its resources have defaults, so upstream's own tests keep compiling.
- 0032: the home AI shortcut is upstream's `.image(UIImage)` button content (an `overflow` entry with `priority: nil`
  only for its VoiceOver label); the name-based icon override in the deleted component is gone.
- 0065/0100: the home title's position is upstream's `StoryPeerListTitleLayout`; `center_home` chooses between that
  and the leading edge. The text budget leaves the layout's 4 pt margins, so upstream never drops a long title.
- 0069/0101/0106: hiding the glass capsules behind header buttons is removed — they belong to the bar itself now.
  The single header glass (0106) stays, inside upstream's new `contentView`.
- 0081: `TelegramMediaResource` signatures from upstream; only our effect gates are added.
- 0082: `messageInCurrentHistoryView` returns `EngineMessage`; `openUrl` gets `._asMessage()`.
- 0108: the toolbar's clear-format runs the native rich-text engine's `.clearFormatting` first, so tables,
  headings and lists the input state cannot express are not rebuilt away.

## 0119 — Postbox clients after the 13.1.1 rebase

`submodules/Postbox/BUILD`, `package_group(name = "clients")`: explicitly permit
NebulaLinkUI's existing database adapter and ChatMessageItem's local retained-message
hook. Keep the upstream visibility boundary for every other package. The bootstrap
check asserts both entries; native and IPA builds enforce the dependency graph.

## 0120 — independent media sizes

`ChatMessageStickerItemNode.asyncLayout` and `ChatMessageAnimatedStickerItemNode.asyncLayout`:
scale sticker bounds before image layout, with a width cap; scale emoji fonts/animation
independently while retaining Telegram's animated-emoji multiplier. Never mutate the
captured base display size, so repeated layout cannot accumulate scale.
`ChatMessageInteractiveMediaNode.asyncLayout`: scale standalone nonsecret animated-file
native size before status/layout, excluding stickers and unconstrained album tiles.
Native minimum timestamp bounds and maximum chat width remain authoritative. Add its
NebulaSettingsContract Bazel dependency. SettingsUI exposes three sliders and previews;
Foundation tests cover independence, persistence, transfer, bounds and narrow layouts.

## 0121 — compact formatting toolbar and press feedback

`ChatTextInputPanelNode.updateLayout`: reserve 50 points, including a 44-point touch
target and 3-point top/bottom gaps. The overlay button gives transient scale/opacity
feedback, resets on release/reuse, and honors Reduce Motion. No selected-format chips.
`check_formatting_placement.py` executes the actual height/frame expressions rather
than duplicating the reserved height; selection tests exercise all feedback states.

## 0122 — split message menu, menu entrance, blurred bubbles, badge sheet

Port of Android 0294 / commit 25134250.

- `ChatInterfaceStateContextMenus.swift`: both native Edit actions get the identifier
  `NebulaMessageMenuSplit.editIdentifier`. Edit has no visibility switch; the identifier only lets
  `NebulaMessageMenuPresentation.split` move Reply, Copy, Edit, Forward and Copy link into a
  `ContextMenuCustomItem` icon row below the list. The rule matches Android: at least two icons and
  at least one action left in the list, otherwise the menu stays as it was. Each icon runs the
  original Telegram action, so eligibility and side effects stay native.
- `ContextControllerExtractedPresentationNode.swift`, `.animateIn` without liquid morph: for an
  extracted source (a message), the actions card grows from 72 % with a lighter spring (damping 88)
  and travels only the remaining 28 % from the message side (Android `NebulaMenuPop`). The switch is
  read from `nebula.messageMenu.cherryMotion` (default on); Reduce Motion keeps the native animation.
  Reference sources (buttons) and liquid morphs are untouched.
- `WallpaperBackgroundNode.swift`: with `nebula.messages.message_blur`, incoming/outgoing bubble
  backgrounds use the blurred wallpaper (`blurredBackgroundContents`, the same copy service
  messages use) under the bubble colour at 35/55/75 % (`message_blur_tint`). Plain colour wallpapers
  have nothing to blur and stay solid. Takes effect when a chat is opened again.
- `PeerInfoHeaderNode.nebulaBadgeTapped`: opens `NebulaBadgeSheet` directly (artwork, meaning, how to
  get it, all badges, Support for donation badges). This also replaces a `switch` that did not cover
  the new donor/sponsor/moderator cases.

Settings: Message menu page gains "Icon row below the list" and "Grow from message"; Messages and
media gains "Blurred messages" and tint density. The NebulaGram settings root is grouped into
Interface / Features / Accounts and security / NebulaGram, as on Android.

## 0123 — switch for the dust delete effect

`ChatHistoryListNode`: the dust effect for deleted messages additionally requires
`NebulaMessagePreferences.enabled("delete_dust")` (default on, Android `delete_effect`). Off takes
the same path as Telegram's own `ios_killswitch_disable_dust_effect`: the message just disappears.
Without a patch, "Select loaded" can drop its 100-message cap with the catalog key
`unlimited_selection` (Android `NebulaSelectionPolicy`); manual selection is not capped on iOS.

## 0124 — message tails switch ("Shape" page)

`ChatMessageBubbleImages.swift`: the four `drawTail = true` branches of `messageBubbleArguments`
and `messageBubbleImage` read `nebula.shape.message_tails` (default on, Android `message_tails`).
Off draws every bubble with its plain corners. Bubble graphics are cached per theme, so the change
applies after a restart. The former Avatars page becomes "Shape": avatar presets Circle / Squircle /
Rounded / Square set `avatar_round` (Android leaf and drop need per-corner radii the iOS avatar clip
does not take); Android's uniform roundness, section gap and separate rows style Android's own
cards and have no iOS counterpart in native inset-grouped lists.

## 0125 — chats as cards

`ChatListItemNode`: an extra `nebulaCardNode` above `backgroundNode` and below the content draws a
5 % tint of the primary text colour with 16-point corners, inset 8 × 3 points, when
`nebula.shape.chat_cards` is on (Android `NebulaChatCards`). The tint sits over whatever background
is there, so it reads the same in light, dark and custom themes. Separators are hidden with cards;
the archive row (`.groupReference`) keeps its native look. Row content and swipe geometry are not
moved. The switch lives on the Shape page and applies as rows lay out again.

## 0126 — profile tabs as buttons

`HorizontalTabsComponent` gains `nebulaTabButtons` (default off, so folder tabs are unchanged): each
regular tab view gets a 6 % primary-text tint capsule under its label. The liquid lens still marks
and animates the selected tab, so selection code is untouched. `PeerInfoPaneContainerNode` passes
`NebulaShapePreferences.profileTabButtons()` (Android `profile_tab_buttons`); the switch is on the
Shape page.

## 0127 — custom interface font

`Display/Font.swift`: `Font.with` (regular design only, before its cache) and `Font.regular`,
`medium`, `semibold`, `bold`, `light` first ask `NebulaCustomFont.font(size:weight:)` (overlay in
Display). It returns nil unless `nebula.font.custom` is on and the imported file registered at launch,
so the default path is unchanged. Bold and italic come from the font's own symbolic traits;
monospaced, serif and camera designs stay native. The file is validated by
`NebulaFontFile.validate` (sfnt directory with `cmap` and `head`, 8 MB limit, Android
`NebulaFontFile`), registered with `CTFontManagerRegisterGraphicsFont` and written atomically to
Application Support only after it registers. Applies after a restart. Settings: Appearance → Font.

## 0128 — registration month in the profile

`PeerInfoProfileItems.swift`, user section, before the birthday: a "Registered" row with the month
Telegram reported in `CachedUserData.peerStatusSettings.registrationDate`, formatted by
`NebulaRegistrationMonth` ("YYYY-MM" or "MM.YYYY"; anything else is shown as is). Unlike Android
0254 there are no ID-neighbour estimates and no history request: only Telegram's own value, no
extra network traffic. Switch: Profile information → Registration month (default on).

## 0129 — NebulaLink shortcut on the home screen

`ChatListController`, home header story slot: with `NebulaHomeLink` on and the AI shortcut off, the
slot shows a `network` symbol and posts `NebulaHomeLink.open` (Android `home_nebulalink`). The AI
shortcut keeps the slot when both are on; the camera returns when both are off. The header re-renders
through the existing `homeShortcutChanged` signal. `TelegramRootController.nebulaOpenLink` presents
the NebulaLink screen (`SettingsUI.nebulaLinkController`, now public) only for its own tab host;
presenting it starts no tunnel or probe. Switch: Navigation → NebulaLink on home.

## 0130 — glow behind photos in the media viewer

`ChatImageGalleryItemNode`: a `NebulaMediaAmbientView` (GalleryUI overlay) sits at the bottom of the
item view and shows an enlarged, blurred, dimmed copy of the photo `imageUpdated` delivers, when the
catalog key `media_ambient` is on (Android `NebulaMediaAmbient`). It samples nothing per frame and
does not touch zooming or dismissal. Videos keep the plain background. Switch: Appearance →
Glow behind photos in the viewer.

## 0131 — hide the bottom bar while scrolling chats

`ChatListControllerNode.contentOffsetChanged`, primary list only: `NebulaTabScroll` (contract, Android
`NebulaTabScroll`) hides the bar through Telegram's own `TabBarController.updateIsTabBarHidden` after a
steady 72-point drag down and shows it after a 32-point pull back or at the top; a change of
direction resets the distance and programmatic scrolling is ignored. Search keeps Telegram's own
hide/show; turning the switch off shows the bar again. Switch: Navigation → Hide the bar while
scrolling chats (default off).

## 0132 — floating formatting "A"

`ChatTextInputPanelNode`: with the formatting toolbar enabled, a `NebulaFormattingToggleButton` ("A")
sits in the message field between the text and the emoji button (the accessory slot after the Nebula
tools button; its 36 points are added to `accessoryButtonsWidth` in both measuring passes). The
toolbar is reserved only after the "A" is tapped (`nebulaFormattingExpanded`) and unfolds from the
button with a spring (`NebulaFormattingToolbar.setPresented(_:from:)`; Reduce Motion keeps the plain
fade). Losing focus or turning the setting off folds it again. Port of Android 0297's format button.
`check_formatting_placement.py` executes the eligibility with the folded state as a ninth bit.

## 0133 — masked phone number in profiles

`PeerInfoProfileItems.swift`: `hide_profile_phone` no longer removes the phone row. The number stays
in place with its middle digits replaced by `•` (`NebulaPhoneMask`: the first two and last two digits
remain); tapping or holding the row opens Telegram's own phone actions, which show the full number.
Android 0297 blurs the text and reveals it for 15 seconds; iOS uses the mask because the profile list
item has no per-row blur.

### Unit conversion while typing (no patch)

`NebulaArithmeticHint` (overlay) also shows `NebulaInlineUnits.result` when the catalog key
`inline_units` is on (default on, Android `NebulaInlineUnits`): a last line ending with "=" such as
"5 km =", "100 °F to °C =" or "90 min =" gets the converted value as the same grey hint. Length,
weight, temperature, speed and time; without a target the value moves to the other measurement
system (imperial when the device locale is not metric). Arithmetic keeps precedence. Switch: Chats →
Messages and gestures → Unit conversion while typing.

### Currency and time zones while typing (no patch)

The same hint follows Android `NebulaInlineResults.compute`: arithmetic, units with a named target,
then `NebulaInlineCurrency` ("100€ =", "$100 to euros =", "5k ₽ to $ ="), then `NebulaInlineTime`
("15:00 msk in tokyo =", "3pm est to utc+3 =", "now in london =", "токио ="), and last units moved to
the other measurement system. `NebulaInlineRates` keeps a day-long cache of fiat rates per dollar
from `open.er-api.com` (the Android source) in `UserDefaults`; only that public URL is fetched, never
the draft, at most every ten minutes, and the hint redraws on `NebulaInlineRates.didUpdate`. Without
a named target the amount goes to `inline_default_currency` (Auto = the device locale's currency;
Android also tries the account phone prefix), or USD/EUR when it already is that currency. Switches:
Chats → Messages and gestures → Currency conversion / Time zones while typing / Default currency
(`inline_currency`, `inline_timezones`, `inline_default_currency`, defaults as on Android).

### 0134 — Postbox в TelegramUI

`0134-telegramui-postbox-imports.patch`: Telegram iOS 13.1.1 убрал `import Postbox` из
`ApplicationContext.swift` и `SharedAccountContext.swift`, а наши хуки уведомлений и
расшифровки голосовых используют `Message`, `PeerGroupId` и транзакции Postbox. Патч
возвращает импорт; модуль уже зависит от `//submodules/Postbox`.

## 0135 — profile page colour (Cherrygram style)

`PeerInfoHeaderNode` computes `nebulaPageColor` on every header update: the profile colour that ends
the header cover (`getProfile(...).secondary ?? main`, or a star gift's outer colour) when Profile
background is on, otherwise — for a profile with a photo and Photo banner on — the photo's average
tone measured once per image (`NebulaProfilePage`, overlay) and clamped as on Android
(`NebulaProfilePagePolicy.photoTone`: saturation ≤ 0.42/0.38, lightness 0.12…0.22 at night, ≥ 0.86 by
day). The banner fade now fades into that colour. `PeerInfoScreenNode.updateBackgroundColor` shows a
full-screen `CAGradientLayer` behind the scroll node from the page colour to its blend with the list
background (30 % at night, 45 % by day, Android `PageBackground`), so the colour runs on under the
cards; `PeerInfoPaneContainerNode.nebulaPageColor` paints the media tabs with the lower colour.
Editing, Profile style off, or no colour/photo keep Telegram's own background. Android 0297/0302/0303.

## 0136 — the "A" over the voice button; the toolbar unfolds sideways

Supersedes 0132's placement (Android ddde6e0e/4be4c20a/ef54d403). The "A" leaves the message field
(the field gets its 36 points back) and floats as a round 40-point button in its own row above the
panel, centred on the round voice button — or on the send button while there is text — and clamped
inside the panel. The 50-point row is reserved as soon as the "A" shows (focused text input with the
formatting toolbar enabled), so the message list rises above it instead of being covered; tapping the
"A" unfolds `NebulaFormattingToolbar` in the same row sideways out of it (a 40-point strip centred on
the "A" grows leftwards to the full row with a spring) and folds it back into the "A". The toolbar's
right end stays under the "A" and `trailingReserve` keeps its last tiles clear of it. Reduce Motion
keeps the plain fade. `check_formatting_placement.py` now expects the row for both the folded and
the open state.

### Обновление до Telegram iOS 13.5 (`4334a025`)

- Все 136 патчей перенесены ребейзом на Telegram iOS 13.5.
- Апстрим вынес `PeerInfoPaneContainerNode.swift` из `PeerInfoScreen` в отдельный модуль `PeerInfoPanes`; хуки `0126-profile-tab-buttons.patch` (`nebulaTabButtons`) и `0135-profile-page-colour.patch` (`public var nebulaPageColor`) перенесены в `submodules/TelegramUI/Components/PeerInfo/PeerInfoPanes/` с добавлением зависимости на `//submodules/NebulaSettingsContract:NebulaSettingsContract`.
- `0033-navigation-parity.patch` переносит флаг `showsSettingsButton` в выделенный апстримом метод `PeerInfoScreenNode.updateNavigationButtonSets`.
- `0082-link-and-delete-defaults.patch` адаптирован под `AlertCheckComponent(initialValue:)` в `ChatControllerAdminBanUsers.swift`.
- `0113-local-chat-pins.patch` сохраняет новый параметр `unreadOnly`/`navigationCount` и переименованный `messageCounterKind`/`messageCounterResult`.

## 0138 — profile island masks on page colour and scroll-to-bottom clearance over «A»

`0138-profile-fullpage-bg-and-opener-nav.patch`:
- `PeerInfoPaneContainerNode.swift` (`nebulaPageColor`): прокидывает цвет страницы профиля через `updateIslandMaskColor` во все вкладки-островки (`PeerInfoMembersPaneNode`, `PeerInfoVisualMediaPaneNode`, `PeerInfoGroupsInCommonPaneNode`, `PeerInfoGiftsPaneNode`), чтобы под вкладками и вокруг списка участников/медиа не оставалась чёрная маска `blocksBackgroundColor`.
- `PeerInfoScreen.swift` (`updateBackgroundColor`): передаёт цвет страницы и в `expansionBackgroundView` / `backgroundColor`.
- `ChatTextInputPanelNode.swift` (`nebulaFormatToggleVisible`) + `ChatControllerNode.swift` (`navigateButtonsMinY`): гарантирует, что кнопка прокрутки вниз не накладывается на плавающую кнопку форматирования «A» даже при активном `floatingControlFrame`.
- `NebulaFormattingToolbar.swift` (`NebulaFormattingToggleButton`): при раскрытой панели кнопка «A» переключается на «✕» (`xmark`), как на Android.

## 0139 — сохранение подписи вложений при отправке и в предпросмотре

`0139-attach-caption-retention.patch` (порт Android `0410`):
- `submodules/LegacyComponents/Sources/TGMediaEditingContext.m`: `setForcedCaption:skipUpdate:` нормализует пустой `NSAttributedString` к `nil`, а `captionForItem:` и `setCaption:forItem:` проверяют `_forcedCaption.length > 0`, чтобы пустая строка из панели вложений (`textUpdated("")`) не перекрывала и не стирала подписи отдельных фото (`_captions[itemId]`).
- `submodules/TelegramUI/Components/ChatMediaSend/Sources/ChatMediaSendPlan.swift`: при планировании отправки `hasForcedCaption ? global.forcedCaption : item.caption` не позволяет пустой `forcedCaption` затереть `item.caption`.
- `submodules/TelegramUI/Components/ChatMediaEditorScreen/Sources/ChatMediaEditorLegacyGallery.swift`: `ChatMediaEditorLegacyCaptionAdapter.isForced` делегирует в `editingContext.isForcedCaption()` вместо проверки `value is NSAttributedString`.
- `submodules/TelegramUI/Components/ChatMediaEditorScreen/Sources/ChatMediaEditorScreen.swift`: перед `gallery.send(...)` коммитит непустую подпись из `captionPanelView`, даже если клавиатура уже была скрыта (например, после ИИ-инструментов подписи).
- Также в `0063-account-behavior-consumers.patch` убрано неиспользуемое самоперекрытие `var chatWallpaper = chatWallpaper` и исправлено переопределение `let presentationData` в `ChatController.swift` (устраняет краш `swiftc` `TypeCheckDecl.cpp:2766` при сборке `//submodules/TelegramUI:TelegramUI`).

## 0140 — анимация меню мини-приложений и чатов

- `WebAppController.swift` привязывает меню к кнопке «⋯» в обычном и полноэкранном режимах.
- `ChatController.swift` и `ChatAvatarNavigationNode.swift` открывают меню действий из позиции аватара в шапке. Исходное фото остаётся в шапке под меню. Для кнопки «⋯» в самом чате источником служит её собственный view.

## 0141 — чтение из кэша списка чатов и истории

- `ChatListView.swift` повторно использует уже загруженного связанного собеседника при построении списка и превью архива.
- `MessageHistoryTable.swift` пропускает повторные чтения связанных сообщений, медиа и участника темы в рамках одного сообщения. Порядок исходных ссылок на сообщения сохраняется.

## 0142–0143 — анимация загрузки и кнопки профиля

- `RadialStatusNode` и `SemanticStatusNode` применяют выбранный стиль к индикаторам медиа и файлов в чате. По умолчанию Telegram рисует штатную дугу. Предпросмотр четырёх дополнительных стилей использует тот же отрисовщик, что и чат.
- Стеклянные кнопки `PeerInfoHeaderButtonNode` получили круглые подложки с одинаковой заливкой. «Ещё» в профиле пользователя находится на верхней панели и открывает штатное меню профиля.

## 0144 — крупные кнопки и стекло карточек

- Дополнение 0175: в настройках материал поиска и шапки учитывает снижение прозрачности. В поле чата `NebulaWinterEdge` получает радиус подложки и симметрично обводит края под текстом, не меняя рамку ввода.
- Высота ряда профиля учитывает увеличенные круглые кнопки, включая разметку баланса и подарков.
- `PeerInfoScreenItemSectionContainerNode` использует общий `GlassBackgroundView` для карточек профилей, каналов и групп. Подложка следует штатным переходам секций и учитывает системные настройки прозрачности и движения.

### 0169 — иней на поле ввода
- ChatTextInputPanelNode передаёт NebulaWinterEdge длину текста при наборе, обновлении черновика и очистке. Декорация не перехватывает нажатия и не хранит текст.
- В настройках можно проверить таяние и восстановление инея на локальном примере.

### 0176 — повторная проверка разрешений на экспорт
- При копировании, выборе получателей и подготовке отредактированного сообщения заново проверяются права и полный набор исходных сообщений. Закрытая группа без запрета не считается защищённой.

### 0177 — кнопки профиля и недавние чаты

- В стеклянной шапке круги под именем выросли с 44 до 48 pt, ряд с 68 до 72 pt. Диаметр по-прежнему ограничен шириной и местом над подписью. Обычная шапка, аватар и навигация не меняются.
- В поиске чатов только строка недавних с действием очистки занимает 44 pt. Первая строка учитывает эту высоту. Цвета берутся из темы списка, размер действия измеряется до заголовка; видимая подпись и область нажатия разделены. Используются родные переводы и прежнее подтверждение очистки. У пассивных результатов и прочих разделов осталась прежняя высота.

### 0214 — раскрытие меню и плавающие панели

В ContextControllerImpl режим «Капля» использует системную анимацию LensTransition, когда кнопка её поддерживает. Для остальных кнопок начало движения определяется по referenceView. Выбор в настройках стекла также позволяет раскрывать меню плавно или по пунктам. Настройка движения учитывает Reduce Motion. ResizableSheetComponent на телефоне добавляет три высоты и матовый слой до полного раскрытия, сохраняя блокировку, ввод и жест закрытия. Для длинного выбора без поиска применяются системные detents начиная с iOS 15.

### 0217 — контраст галочки, список чатов и видеоплеер

PresentationThemeList при создании палитры проверяет цвет галочки на фоне значка. Прозрачная вырезка раскрытого профиля сохраняется. ChatListItemNode обновляет параметры отображения по уведомлению и пропускает отрисовку скрытых карточек. UniversalVideoGalleryItem обрабатывает возврат проигрывателя только у текущего видео и снимает обработчик перед заменой узла.

### 0218 — шапка и поиск списка чатов

ChatListNavigationBar оставляет один слой стекла для внутреннего поиска и пропускает перерасчёт скрытого размытия. GlassBackgroundView регулирует плотность тонировки шапки и поиска без тени и сохраняет крайние положения ползунков. Внешний поиск использует собственную поверхность.

### 0219 — описание и подарки в профиле

PeerInfoScreenLabeledValueItem резервирует место для кнопки раскрытия через TextNodeCutout. GiftsListView использует стекло GiftItemComponent для обычных подарков. Коллекционные фоны и выбор подарков сохраняют штатную логику.

### 0220 — поля входа и углы настроек

В оформлении NebulaGram поля облачного пароля и входа по слову или фразе скрывают штатную линию. В стандартном оформлении она остаётся. PeerInfoScreenItemSectionContainerNode обрезает всю секцию по форме её фона и отключает непрозрачные угловые изображения строк. Заголовки и пояснения остаются за пределами скругления.
