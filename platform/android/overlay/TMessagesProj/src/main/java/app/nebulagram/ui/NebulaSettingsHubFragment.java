package app.nebulagram.ui;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;

/** Short category pages keep the settings entry screen easy to scan. */
public final class NebulaSettingsHubFragment extends BaseFragment {
    public static final int GENERAL = 0;
    public static final int APPEARANCE = 1;
    public static final int CHATS = 2;
    public static final int NAVIGATION = 3;
    public static final int TOOLS = 4;
    public static final int MEDIA = 5;

    private final int category;
    private ScrollView scroll;
    private LinearLayout content;
    private long signature;

    public NebulaSettingsHubFragment(int category) {
        this.category = category;
    }

    @Override public View createView(Context context) {
        NebulaTheme theme = NebulaTheme.of(context);
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setAllowOverlayTitle(true);
        actionBar.setTitle(title());
        actionBar.setBackgroundColor(NebulaSettingsStyle.topPageColor(context));
        actionBar.setTitleColor(theme.onSurface());
        actionBar.setItemsColor(theme.onSurface(), false);
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override public void onItemClick(int id) { if (id == -1) finishFragment(); }
        });

        scroll = new ScrollView(context);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        NebulaSettingsStyle.applyPageBackground(scroll);
        content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(AndroidUtilities.dp(16), AndroidUtilities.dp(12),
                AndroidUtilities.dp(16), AndroidUtilities.dp(28));
        scroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        build(context);
        return fragmentView = NebulaSettingsLayout.wrap(context, actionBar, scroll, -1);
    }

    @Override public void onResume() {
        super.onResume();
        if (content == null || signature == NebulaSettingsStyle.signature(content.getContext())) return;
        int y = scroll.getScrollY();
        NebulaSettingsStyle.applyPageBackground(scroll);
        actionBar.setBackgroundColor(NebulaSettingsStyle.topPageColor(content.getContext()));
        actionBar.setTitleColor(NebulaTheme.of(content.getContext()).onSurface());
        actionBar.setItemsColor(NebulaTheme.of(content.getContext()).onSurface(), false);
        content.removeAllViews();
        build(content.getContext());
        NebulaSettingsLinks.bind(content, -1);
        scroll.post(() -> scroll.scrollTo(0, y));
    }

    private void build(Context context) {
        signature = NebulaSettingsStyle.signature(context);
        NebulaCard card = new NebulaCard(context);
        switch (category) {
            case GENERAL:
                card.add(section(context, R.drawable.msg_settings, "Основные", "General",
                        NebulaSectionFragment.SECTION_GENERAL));
                card.add(row(context, R.drawable.msg_saved, "Синхронизация", "Settings sync", "Копия настроек", "Settings backup",
                        () -> presentFragment(new NebulaSyncFragment())));
                break;
            case APPEARANCE:
                card.add(row(context, R.drawable.msg_customize, "Профили оформления","Appearance profiles",
                        "Расписание, вид папок и обмен","Schedule, folders and sharing", () -> presentFragment(new NebulaLooksFragment())));
                card.add(section(context, R.drawable.msg_customize, "Оформление", "Appearance",
                        NebulaSectionFragment.SECTION_APPEARANCE));
                card.add(row(context, R.drawable.msg_palette, "Форма", "Shape", "Скругления и фото профиля", "Corners and profile photos",
                        () -> presentFragment(new NebulaShapeFragment())));
                card.add(row(context, R.drawable.nebula_settings_app_icon, "Иконка приложения", "App icon", "Значки NebulaGram", "NebulaGram icons",
                        () -> presentFragment(new NebulaIconPickerFragment())));
                card.add(row(context, R.drawable.msg_calls, "Звонки", "Calls", "Слайдер ответа, морфинг, стекло и превью", "Answer slider, morphing, glass and preview",
                        () -> presentFragment(new NebulaCallSettingsFragment())));
                break;
            case CHATS:
                card.add(section(context, R.drawable.msg_palette, "Оформление чата", "Chat appearance",
                        NebulaSectionFragment.SECTION_CHATS));
                card.add(section(context, R.drawable.msg_msgbubble, "Сообщения", "Messages",
                        NebulaSectionFragment.SECTION_MESSAGES));
                card.add(row(context, R.drawable.msg_list, "Меню сообщения", "Message menu", "Быстрые действия, анимация и пункты", "Quick actions, animation and items",
                        () -> presentFragment(new NebulaMessageMenuFragment())));
                card.add(row(context, R.drawable.msg_emoji_smiles, "Быстрые реакции", "Quick reactions", "Выбор и порядок эмодзи", "Choose and arrange emoji",
                        () -> presentFragment(new NebulaQuickReactions())));
                card.add(row(context, R.drawable.nebula_settings_text_tools, "Анимация текста", "Text animation", "Появление и удаление букв", "Typing and deletion",
                        () -> presentFragment(new NebulaChatDetails(false))));
                card.add(row(context, R.drawable.msg_photos, "Цитаты", "Quotes", "Фон и данные на картинке", "Wallpaper and details to include",
                        () -> presentFragment(new NebulaChatDetails(true))));
                card.add(section(context, R.drawable.msg_openprofile, "Профиль", "Profile",
                        NebulaSectionFragment.SECTION_PROFILE));
                break;
            case NAVIGATION:
                card.add(section(context, R.drawable.msg_list, "Нижняя панель", "Bottom bar",
                        NebulaSectionFragment.SECTION_TABS));
                card.add(section(context, R.drawable.files_folder, "Папки", "Folders",
                        NebulaSectionFragment.SECTION_FOLDERS));
                card.add(row(context, R.drawable.msg_pin, "Локальные закрепления", "Local pins", "Только на этом устройстве", "Only on this device",
                        () -> presentFragment(new NebulaLocalPinsFragment(currentAccount))));
                break;
            case TOOLS:
                break;
            default:
                break;
        }
        if (!card.isEmpty()) NebulaFormUi.group(content, category == CHATS ? NebulaText.text("Оформление", "Appearance") : title().toString(), card);
        if (category == TOOLS) {
            NebulaCard ai = new NebulaCard(context);
            ai.add(row(context, R.drawable.msg_msgbubble, "Чат с ИИ", "AI chat", "Вопрос, текст или фото", "Ask about text or an image", () -> presentFragment(new NebulaAiFragment())));
            ai.add(row(context, R.drawable.nebula_ai_spark, "Nebula AI", "Nebula AI", "Чат, модель и инструкции", "Chat, model and instructions", () -> presentFragment(new NebulaAiSettingsFragment())));
            ai.add(row(context, R.drawable.msg_settings, "Сервисы ИИ", "AI services", "Подключения и ключи", "Connections and keys", () -> presentFragment(new NebulaAiServicesFragment())));
            ai.add(row(context, R.drawable.msg_customize, "Дополнения и MCP", "Add-ons and MCP",
                    "Свои команды, оформление и подключение агентов", "Custom commands, appearance and agents",
                    () -> presentFragment(new NebulaAddonsFragment())));
            ai.add(row(context, R.drawable.msg_translate, "Переводчик", "Translator", "На устройстве или через выбранный сервис", "On device or through your selected service", () -> presentFragment(new NebulaTranslationFragment(currentAccount, 0))));
            ai.add(row(context, R.drawable.msg_voicechat, "Аудио и голоса", "Audio and voices", "Расшифровка, перевод голосовых и озвучивание", "Transcription, voice translation and speech", () -> presentFragment(new NebulaAudioSettingsFragment())));
            NebulaFormUi.group(content, NebulaText.text("ИИ и аудио", "AI and audio"), ai);
        }
        if (category == MEDIA) {
            NebulaCard media = new NebulaCard(context);
            NebulaMiniPlayer sample = NebulaMiniPlayer.preview(context, null, 0);
            android.widget.FrameLayout preview = new android.widget.FrameLayout(context);
            preview.setContentDescription(NebulaText.text("Настроить мини-плеер", "Customize mini player"));
            preview.setOnClickListener(v -> presentFragment(new NebulaPlayerSettings(NebulaPlayerSettings.MINI_PAGE)));
            sample.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            preview.addView(sample, new android.widget.FrameLayout.LayoutParams(-1, -1));
            content.addView(preview, new LinearLayout.LayoutParams(-1, AndroidUtilities.dp(58)));
            media.add(row(context, R.drawable.msg_filled_data_music, "Мини-плеер", "Mini player",
                "Капсула в чате, обложка и прогресс", "Chat capsule, artwork and progress",
                () -> presentFragment(new NebulaPlayerSettings(NebulaPlayerSettings.MINI_PAGE))));
            media.add(row(context, R.drawable.msg_list, "Плеер", "Player",
                "Обложка, фон, очередь и управление", "Artwork, background, queue and controls",
                () -> presentFragment(new NebulaPlayerSettings(NebulaPlayerSettings.FULL_PAGE))));
            media.add(row(context, R.drawable.msg_customize, "Жесты плеера", "Player gestures",
                "Свайпы и двойное касание", "Swipes and double tap",
                () -> presentFragment(new NebulaPlayerSettings(NebulaPlayerSettings.GESTURES))));
            NebulaFormUi.group(content, NebulaText.text("Музыка", "Music"), media);
            NebulaCard files = new NebulaCard(context);
            files.add(row(context, R.drawable.msg_videocall, "Камера", "Camera", "Съёмка и кружки", "Capture and round videos", () -> presentFragment(new NebulaCameraFragment())));
            files.add(row(context, R.drawable.msg_filled_data_music, "Музыка и документы", "Music and documents", "Плеер, тексты песен и просмотр PDF", "Player, lyrics and PDF viewer", () -> presentFragment(new NebulaMediaFeaturesFragment())));
            NebulaFormUi.group(content, NebulaText.text("Камера и файлы", "Camera and files"), files);
            NebulaProgressPicker.addControls(content);
        }
        if (category == CHATS) {
            NebulaCard tools = new NebulaCard(context);
            tools.add(row(context, R.drawable.nebula_settings_text_tools, "Инструменты текста", "Text tools", "Перевод, сокращение, озвучивание и задачи", "Translation, summaries, speech and tasks", () -> presentFragment(new NebulaMessageToolsFragment(null))));
            tools.add(row(context, R.drawable.msg_instant, "Быстрые ответы", "Quick replies", "Личные шаблоны для текущего аккаунта", "Personal templates for this account", () -> presentFragment(new NebulaQuickRepliesFragment(currentAccount, null, null))));
            tools.add(row(context, R.drawable.msg_calendar, "Список дел", "Tasks", "Задачи и напоминания", "Tasks and reminders", () -> presentFragment(new NebulaTasksFragment())));
            tools.add(row(context, R.drawable.msg_saved, "Метки в Избранном", "Saved Messages labels", "Ваши метки и сохранённые сообщения", "Your labels and saved messages", () -> presentFragment(new NebulaSavedTagsFragment(currentAccount, 0, null))));
            tools.add(row(context, R.drawable.msg_edit, "История правок", "Edit history", "Предыдущие версии сообщений", "Previous message versions", () -> presentFragment(new NebulaEditHistoryFragment(currentAccount, null))));
            tools.add(row(context, R.drawable.nebula_settings_chat_lock, "Пароли чатов", "Chat passwords", "Локальная защита", "Local protection", () -> presentFragment(new NebulaLockedChatsFragment())));
            NebulaFormUi.group(content, NebulaText.text("Инструменты сообщений", "Message tools"), tools);
            NebulaFeatureControls.chatListAndDeletion(this, content);
        }
    }

    @Override
    public boolean isLightStatusBar() {
        return !NebulaTheme.of(getContext()).isDark();
    }

    @Override
    public int getNavigationBarColor() {
        return NebulaSettingsStyle.bottomPageColor(getContext());
    }

    private CharSequence title() {
        switch (category) {
            case GENERAL: return NebulaText.text("Основные", "General");
            case APPEARANCE: return NebulaText.text("Внешний вид", "Appearance");
            case CHATS: return NebulaText.text("Чаты", "Chats");
            case MEDIA: return NebulaText.text("Медиа", "Media");
            case NAVIGATION: return NebulaText.text("Навигация", "Navigation");
            default: return NebulaText.text("ИИ и перевод", "AI and translation");
        }
    }

    private NebulaRow row(Context context, int icon, String titleRu, String titleEn,
                          String detailRu, String detailEn, Runnable open) {
        NebulaRow row = new NebulaRow(context).icon(icon).title(NebulaText.text(titleRu, titleEn));
        row.subtitle(NebulaText.text(detailRu, detailEn), false);
        return row.settingsLandingSize().trailing(NebulaRow.TRAIL_CHEVRON).withClick(v -> open.run());
    }

    private NebulaRow section(Context context, int icon, String titleRu, String titleEn, int id) {
        return new NebulaRow(context).icon(icon).title(NebulaText.text(titleRu, titleEn)).settingsLandingSize()
                .trailing(NebulaRow.TRAIL_CHEVRON)
                .withClick(v -> presentFragment(new NebulaSectionFragment(id)));
    }
}
