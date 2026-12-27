package app.nebulagram.ui;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;

import java.util.ArrayList;
import java.util.List;

import app.nebulagram.nebulalink.NebulaLink;

/**
 * Раздел настроек NebulaGram: внешний вид, чаты, панели, о программе.
 *
 * <p>Один класс на все разделы, а не четыре почти одинаковых фрагмента:
 * различаются они только набором строк, а обвязка — панель заголовка,
 * прокрутка, карточки — у всех одна.
 *
 * <p>Каждый раздел, который что-то меняет во внешнем виде, начинается с
 * превью: переключатель "поле ввода в стиле iOS" сам по себе ничего не
 * показывает, и раньше проверять приходилось выходом в чат и обратно.
 */
public class NebulaSectionFragment extends BaseFragment {

    public static final int SECTION_APPEARANCE = 0;
    public static final int SECTION_CHATS = 1;
    public static final int SECTION_TABS = 2;
    public static final int SECTION_ABOUT = 3;
    public static final int SECTION_GENERAL = 4;

    public static final int SECTION_FOLDERS = 5, SECTION_MESSAGES = 6, SECTION_PROFILE = 7,
            SECTION_SWITCHES = 8, SECTION_CHAT_ACTIONS = 9,
            SECTION_CHAT_SETTINGS = 10, SECTION_NAVIGATION = 11, SECTION_GLASS = 12;
    private String focusTitle;
    private int focusIndex = -1;
    public NebulaSectionFragment focus(String title) { focusTitle = title; return this; }
    public NebulaSectionFragment focusRowIndex(int index) { focusIndex = Math.max(0, index); return this; }
    private void focusRowIndex(View view, int[] index, int target) {
        if (view instanceof NebulaRow) {
            int pinned = ((NebulaRow) view).settingsLinkIndex;
            if ((pinned >= 0 ? pinned : index[0]++) == target) focusView(view);
        } else if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount() && index[0] <= target; i++) {
                focusRowIndex(group.getChildAt(i), index, target);
            }
        }
    }
    private void focusView(View view) {
        android.graphics.Rect rect = new android.graphics.Rect(); view.getDrawingRect(rect);
        content.offsetDescendantRectToMyCoords(view, rect);
        scroll.smoothScrollTo(0, Math.max(0, rect.top - AndroidUtilities.dp(32)));
        View row = view;
        while (!(row instanceof NebulaRow) && row.getParent() instanceof View) row = (View) row.getParent();
        if (row instanceof NebulaRow) ((NebulaRow) row).highlight();
    }
    private void focusRow(View view) {
        if (view instanceof android.widget.TextView && focusTitle != null && focusTitle.contentEquals(((android.widget.TextView) view).getText())) {
            focusView(view);
        } else if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) focusRow(group.getChildAt(i));
        }
    }
    private NebulaFoldersPreview folderPreview;
    private NebulaRow folderPresetRow;
    private final int section;
    private LinearLayout content;
    private FrameLayout root;
    private ScrollView scroll;
    private int paletteSurface, palettePrimary;
    private long styleSignature;
    /** Превью раздела: их перерисовываем после каждого переключателя. */
    private final List<NebulaPreview> previews = new ArrayList<>();
    private final List<NebulaWallpaperPreview> wallpaperPreviews = new ArrayList<>();

    public NebulaSectionFragment(int section) {
        this.section = section;
    }

    @Override
    public View createView(Context context) {
        NebulaTheme theme = NebulaTheme.of(context);
        paletteSurface = theme.surface();
        palettePrimary = theme.primary();

        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setAllowOverlayTitle(true);
        actionBar.setTitle(section == SECTION_GLASS ? NebulaText.text("Стекло", "Glass")
                : section == SECTION_NAVIGATION ? NebulaText.text("Навигация", "Navigation")
                : LocaleController.getString(titleKey()));
        actionBar.setBackgroundColor(NebulaSettingsStyle.topPageColor(context));
        actionBar.setTitleColor(theme.onSurface());
        actionBar.setItemsColor(theme.onSurface(), false);
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    finishFragment();
                }
            }
        });

        root = new FrameLayout(context);
        styleSignature = NebulaSettingsStyle.signature(context);
        NebulaSettingsStyle.applyPageBackground(root);

        scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setFillViewport(true);
        root.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(AndroidUtilities.dp(16), AndroidUtilities.dp(12),
                AndroidUtilities.dp(16), AndroidUtilities.dp(28));
        scroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        build(context, theme);
        if (focusIndex >= 0) content.post(() -> focusRowIndex(content, new int[]{0}, focusIndex));
        else if (focusTitle != null) content.post(() -> focusRow(content));
        return fragmentView = section == SECTION_ABOUT
                ? NebulaSettingsLayout.wrapWithVisibleTitle(context, actionBar, root, section)
                : NebulaSettingsLayout.wrap(context, actionBar, root, section);
    }

    private int titleKey() {
        switch (section) {
            case SECTION_FOLDERS: return R.string.NebulaSectionFolders;
            case SECTION_MESSAGES: return R.string.NebulaSectionMessages;
            case SECTION_PROFILE: return R.string.NebulaSectionProfile;
            case SECTION_SWITCHES: return R.string.NebulaSwitches;
            case SECTION_CHAT_ACTIONS: return R.string.NebulaMenuActions;
            case SECTION_CHAT_SETTINGS:
            case SECTION_CHATS:
                return R.string.NebulaSectionChats;
            case SECTION_TABS:
                return R.string.NebulaSectionPanel;
            case SECTION_ABOUT:
                return R.string.NebulaSectionAbout;
            case SECTION_GENERAL:
                return R.string.NebulaSectionGeneral;
            default:
                // The same localized name is used in navigation and the section title.
                return R.string.NebulaAppearanceTitle;
        }
    }

    private void build(Context context, NebulaTheme theme) {
        content.removeAllViews();
        String introTitle = actionBar.getTitle().toString();
        String introEmoji;
        String introDescription;
        switch (section) {
            case SECTION_ABOUT: introEmoji = "🚀"; introTitle = "NebulaGram"; introDescription = NebulaText.text("Общение, перевод и NebulaLink в одном приложении.", "Messaging, translation and NebulaLink in one app."); break;
            case SECTION_GENERAL: introEmoji = "🧰"; introDescription = NebulaText.text("Настройте подключение и поведение приложения.", "Customize connection and app behavior."); break;
            case SECTION_APPEARANCE: case SECTION_GLASS: introEmoji = "🎨"; introDescription = NebulaText.text("Настройте цвета, стекло и значки.", "Customize colors, glass and icons."); break;
            case SECTION_CHATS: case SECTION_MESSAGES: introEmoji = "💬"; introDescription = NebulaText.text("Внешний вид и действия в переписке.", "Appearance and actions in conversations."); break;
            case SECTION_PROFILE: introEmoji = "😎"; introDescription = NebulaText.text("Внешний вид страниц профиля.", "The appearance of profile pages."); break;
            case SECTION_FOLDERS: introEmoji = "🗂"; introDescription = NebulaText.text("Оформление папок и счётчики чатов.", "Folder appearance and chat counters."); break;
            case SECTION_TABS: case SECTION_NAVIGATION: introEmoji = "🧭"; introDescription = NebulaText.text("Панель, переходы и расположение разделов.", "The bar, transitions and section order."); break;
            default: introEmoji = "✈️"; introDescription = NebulaText.text("NebulaGram и информация о приложении.", "NebulaGram and app information."); break;
        }
        NebulaSettingsHero introduction = new NebulaSettingsHero(context, introEmoji, introTitle, introDescription);
        if (section == SECTION_ABOUT) {
            try {
                android.content.pm.PackageInfo info = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
                introduction.setStatus(NebulaText.text("Версия ", "Version ") + info.versionName + " · " + info.versionCode);
            } catch (Exception ignored) { }
        }
        content.addView(introduction);
        previews.clear();
        wallpaperPreviews.clear();
        composerPreview = null;
        switch (section) {
            case SECTION_CHAT_SETTINGS:
                buildChatSections(context); break;
            case SECTION_GLASS: NebulaGlassSettings.add(content); break;
            case SECTION_NAVIGATION:
                buildNavigationSections(context); break;
            case SECTION_FOLDERS: buildFolders(context); break;
            case SECTION_MESSAGES: buildMessages(context); break;
            case SECTION_PROFILE: buildProfile(context); break;
            case SECTION_SWITCHES: buildSwitches(context); break;
            case SECTION_CHAT_ACTIONS: buildChatActions(context); break;
            case SECTION_CHATS:
                buildChats(context);
                break;
            case SECTION_TABS:
                buildTabs(context);
                break;
            case SECTION_ABOUT:
                buildAbout(context);
                break;
            case SECTION_GENERAL:
                buildGeneral(context);
                break;
            default:
                buildAppearance(context, theme);
                break;
        }
        if (section == SECTION_GENERAL) NebulaFeatureControls.general(this, content);
        else if (section == SECTION_APPEARANCE) NebulaFeatureControls.appearance(content);
        else if (section == SECTION_CHATS) NebulaFeatureControls.chats(this, content);
    }

    // --- разделы ------------------------------------------------------------

    private void buildChatSections(Context context) {
        NebulaCard card = new NebulaCard(context);
        card.add(link(context, R.drawable.msg_palette, R.string.NebulaSectionChats, R.string.NebulaChatHeaderSection, SECTION_CHATS));
        card.add(link(context, R.drawable.msg_msgbubble, R.string.NebulaSectionMessages, R.string.NebulaSectionMessages, SECTION_MESSAGES));
        card.add(link(context, R.drawable.msg_openprofile, R.string.NebulaSectionProfile, R.string.NebulaSectionProfile, SECTION_PROFILE));
        content.addView(card, cardParams());
    }

    private void buildNavigationSections(Context context) {
        NebulaCard card = new NebulaCard(context);
        card.add(new NebulaRow(context).title(NebulaText.text("Нижняя панель", "Bottom bar"))
                .trailing(NebulaRow.TRAIL_CHEVRON).withClick(v -> presentFragment(new NebulaSectionFragment(SECTION_TABS))));
        card.add(new NebulaRow(context).title(NebulaText.text("Папки", "Folders"))
                .trailing(NebulaRow.TRAIL_CHEVRON).withClick(v -> presentFragment(new NebulaSectionFragment(SECTION_FOLDERS))));
        content.addView(card, cardParams());
    }

    private void buildAppearance(Context context, NebulaTheme theme) {
        NebulaExpressivePicker.add(content, getParentActivity(), this::refreshPalette);
        if (!NebulaExpressive.enabled()) {
            NebulaCard glass = new NebulaCard(context);
            glass.add(new NebulaRow(context).icon(R.drawable.msg_theme)
                    .title(NebulaText.text("Стекло", "Glass"))
                    .subtitle(NebulaText.text("Материал, прозрачность и качество", "Material, transparency and quality"), false)
                    .trailing(NebulaRow.TRAIL_CHEVRON)
                    .withClick(v -> presentFragment(new NebulaSectionFragment(SECTION_GLASS))));
            content.addView(glass, cardParams());
        }
        NebulaExtras.appearance(this, content);
        content.addView(NebulaCard.header(context, NebulaText.text("Оформление интерфейса", "Interface appearance")));
        NebulaCard card = new NebulaCard(context);
        card.add(new NebulaRow(context).icon(R.drawable.msg_calls)
                .title(NebulaText.text("Звонки", "Calls"))
                .subtitle(NebulaText.text("Слайдер, аватар, морфинг, стекло и превью", "Slider, avatar, morphing, glass and preview"), false)
                .trailing(NebulaRow.TRAIL_CHEVRON).withClick(v -> presentFragment(new NebulaCallSettingsFragment())));
        card.add(new NebulaRow(context).icon(R.drawable.msg_edit)
                .title(NebulaText.text("Шрифты", "Fonts")).subtitle(NebulaFont.title(), true)
                .trailing(NebulaRow.TRAIL_CHEVRON).withClick(v -> presentFragment(new NebulaFontFragment())));
        card.add(link(context, R.drawable.msg_customize, R.string.NebulaSwitches, R.string.NebulaSwitchesInfo, SECTION_SWITCHES));

        // Material You имеет смысл только там, где система отдаёт палитру;
        // на Android 11 и старше строка была бы обманом.
        if (NebulaTheme.supportsDynamic()) {
            card.add(toggle(context, R.drawable.nebula_ai_spark,
                    R.string.NebulaMaterialYou, R.string.NebulaMaterialYouSub,
                    NebulaTheme.materialYouEnabled(),
                    value -> {
                        NebulaTheme.setMaterialYouEnabled(value);
                        NebulaTheme.applyMaterialYou(context);
                        refreshPalette();
                    }));
        }
        addPictureAccent(context, card);
        card.add(toggle(context, R.drawable.msg_edit,
                R.string.NebulaLoginStyleTitle, R.string.NebulaLoginStyleSub,
                NebulaLoginStyle.enabled(), NebulaLoginStyle::setEnabled));
        card.add(toggle(context, R.drawable.msg_list,
                R.string.NebulaHideDividers, R.string.NebulaHideDividersSub,
                NebulaAppearance.hideDividers(), NebulaAppearance::setHideDividers));
        card.add(NebulaExtras.toggle(context, R.drawable.msg_list,
                NebulaText.text("Секции в стиле iOS", "iOS-style sections"),
                NebulaText.text("Больше отступы и скругления в настройках и профилях", "Wider margins and rounder corners in settings and profiles"),
                NebulaShape.iosSections(), enabled -> {
                    NebulaShape.setIosSections(enabled);
                    refreshPalette();
                }));
        NebulaTransitionSample sample = new NebulaTransitionSample(context);
        card.add(new NebulaRow(context).icon(R.drawable.msg_speed)
                .title(NebulaText.text("Анимация переходов", "Transition animation"))
                .value(transitionName(NebulaTransitions.style()))
                .trailing(NebulaRow.TRAIL_CHEVRON)
                .withClick(v -> new NebulaDialog.Builder(context)
                        .setTitle(NebulaText.text("Анимация переходов", "Transition animation"))
                        .setSelectedIndex(NebulaTransitions.style()).setItems(new CharSequence[]{
                                NebulaText.text("Стандартная", "Standard"),
                                NebulaText.text("Системная AOSP", "AOSP system"),
                                "iOS · Spring"
                        }, (dialog, which) -> {
                            context.getSharedPreferences("nebulagram", Context.MODE_PRIVATE)
                                    .edit().putInt("fragment_transition_style", which).apply();
                            ((NebulaRow) v).value(transitionName(which));
                            dialog.dismiss();
                            sample.post(sample::play);
                        }).setNegativeButton(NebulaText.text("Отмена", "Cancel"), null).show()));
        if (NebulaNavigationAnimation.enabled()) card.add(sample);
        content.addView(card, cardParams());
        buildMotion(context);

        content.addView(NebulaCard.header(context,
                LocaleController.getString(R.string.NebulaListSection)));
        NebulaCard list = new NebulaCard(context);
        list.add(toggle(context, R.drawable.msg_search,
                R.string.NebulaHideSearchField, R.string.NebulaHideSearchFieldSub,
                NebulaAppearance.hideSearchField(), NebulaAppearance::setHideSearchField));
        content.addView(list, cardParams());
        content.addView(NebulaMenuFragment.placeholder(context,
                LocaleController.getString(R.string.NebulaRestartHint)));
    }

    /** Анимации загрузки и смены папок. Обе уважают «уменьшение движения». */
    private void buildMotion(Context context) {
        content.addView(NebulaCard.header(context, NebulaText.text("Анимации", "Animations")));
        NebulaCard motion = new NebulaCard(context);
        NebulaRow progress = new NebulaRow(context).icon(R.drawable.msg_download)
                .title(NebulaText.text("Анимация загрузки", "Loading animation"))
                .value(NebulaShapeProgress.selected().label())
                .trailing(NebulaRow.TRAIL_CHEVRON);
        NebulaProgressPicker.Preview sample = new NebulaProgressPicker.Preview(context, NebulaTheme.of(context).primary());
        sample.setMinimumHeight(AndroidUtilities.dp(80));
        progress.withClick(v -> NebulaProgressPicker.show(context, style -> {
            progress.value(style.label());
            sample.restart();
        }));
        motion.add(sample);
        motion.add(progress);

        String title = NebulaText.text("Переход между папками", "Folder switch");
        NebulaRow folders = new NebulaRow(context).icon(R.drawable.msg_folders).title(title)
                .value(NebulaFolderSwitch.names()[NebulaFolderSwitch.style()])
                .trailing(NebulaRow.TRAIL_CHEVRON);
        folders.withClick(v -> new NebulaDialog.Builder(context).setTitle(title)
                .setSelectedIndex(NebulaFolderSwitch.style())
                .setItems(NebulaFolderSwitch.names(), (dialog, which) -> {
                    NebulaFolderSwitch.setStyle(which);
                    folders.value(NebulaFolderSwitch.names()[which]);
                    dialog.dismiss();
                }).setNegativeButton(NebulaText.text("Отмена", "Cancel"), null).show());
        motion.add(folders);
        TextView speedLabel = new TextView(context);
        speedLabel.setTextSize(14);
        speedLabel.setTextColor(NebulaTheme.of(context).primary());
        speedLabel.setPadding(AndroidUtilities.dp(20), AndroidUtilities.dp(10), AndroidUtilities.dp(20), 0);
        speedLabel.setText(NebulaText.text("Скорость анимаций: ", "Animation speed: ")
                + String.format(java.util.Locale.US, "%.2f×", NebulaTransitions.speedMultiplier()));
        motion.add(speedLabel);
        android.widget.SeekBar speedSlider = new NebulaMaterialSlider(context,
                step -> String.format(java.util.Locale.US, "%.2f×", (NebulaTransitions.MIN_SPEED + step * 5) / 100f));
        speedSlider.setMax((NebulaTransitions.MAX_SPEED - NebulaTransitions.MIN_SPEED) / 5);
        speedSlider.setProgress((NebulaTransitions.speedPercent() - NebulaTransitions.MIN_SPEED) / 5);
        speedSlider.setPadding(AndroidUtilities.dp(20), AndroidUtilities.dp(4), AndroidUtilities.dp(20), AndroidUtilities.dp(12));
        speedSlider.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(android.widget.SeekBar bar, int progress, boolean fromUser) {
                if (!fromUser) return;
                int pct = NebulaTransitions.MIN_SPEED + progress * 5;
                NebulaTransitions.setSpeedPercent(pct);
                speedLabel.setText(NebulaText.text("Скорость анимаций: ", "Animation speed: ")
                        + String.format(java.util.Locale.US, "%.2f×", pct / 100f));
            }
            @Override public void onStartTrackingTouch(android.widget.SeekBar bar) { }
            @Override public void onStopTrackingTouch(android.widget.SeekBar bar) { }
        });
        motion.add(speedSlider);
        content.addView(motion, cardParams());
    }

    /**
     * «Цвета из аватарки / обоев»: another accent source next to Material You.
     * The preview under the row repaints as soon as Palette has an answer.
     */
    private void addPictureAccent(Context context, NebulaCard card) {
        String title = NebulaText.text("Цвета из аватарки / обоев", "Colours from avatar / wallpaper");
        NebulaRow row = new NebulaRow(context).icon(R.drawable.msg_photos).title(title)
                .value(NebulaPictureTheme.names()[NebulaPictureTheme.source()])
                .trailing(NebulaRow.TRAIL_CHEVRON);
        NebulaPictureAccentPreview preview = new NebulaPictureAccentPreview(context);
        preview.setOnChanged(() -> {
            if (NebulaTheme.of(context).primary() != palettePrimary) refreshPalette();
        });
        row.withClick(v -> new NebulaDialog.Builder(context).setTitle(title)
                .setSelectedIndex(NebulaPictureTheme.source())
                .setItems(NebulaPictureTheme.names(), (dialog, which) -> {
                    NebulaPictureTheme.setSource(context, which);
                    row.value(NebulaPictureTheme.names()[which]);
                    dialog.dismiss();
                    refreshPalette(); // shows or hides the preview
                }).setNegativeButton(NebulaText.text("Отмена", "Cancel"), null).show());
        card.add(row);
        if (NebulaPictureTheme.source() != NebulaPictureTheme.OFF) card.add(preview);
    }

    private static String blurTintLabel(int[] values, String[] labels) {
        for (int i = 0; i < values.length; i++) if (values[i] == NebulaMessageBlur.tintPercent()) return labels[i];
        return labels[1];
    }

    private static String transitionName(int style) {
        return style == NebulaTransitions.AOSP ? NebulaText.text("Системная AOSP", "AOSP system")
                : style == NebulaTransitions.SPRING ? "iOS · Spring" : NebulaText.text("Стандартная", "Standard");
    }

    private void buildChats(Context context) {
        NebulaCard header = new NebulaCard(context);
        final NebulaRow iosCount = toggle(context, R.drawable.msg_customize,
                R.string.NebulaUnreadIos, R.string.NebulaUnreadIosInfo,
                NebulaAppearance.iosUnread(), NebulaAppearance::setIosUnread);
        if (!NebulaExpressive.enabled()) {
            // Centring and capsule width only describe the adaptive header, so they
            // appear with it instead of sitting next to it as dead switches.
            final NebulaRow centered = toggle(context, R.drawable.msg_customize,
                    R.string.NebulaCenterHeader, R.string.NebulaCenterHeaderInfo,
                    NebulaAppearance.centeredHeader(), NebulaAppearance::setCenteredHeader);
            final NebulaRow capsuleWidth = toggle(context, R.drawable.msg_photo_settings,
                    R.string.NebulaAdaptiveHeader, R.string.NebulaAdaptiveHeaderInfo,
                    NebulaAppearance.adaptiveHeader(), NebulaAppearance::setAdaptiveHeader);
            header.add(toggle(context, R.drawable.msg_customize,
                    R.string.NebulaFloatingHeader, R.string.NebulaFloatingHeaderInfo,
                    NebulaAppearance.chatHeader(), value -> {
                        NebulaAppearance.setChatHeader(value);
                        centered.setVisibility(value ? View.VISIBLE : View.GONE);
                        capsuleWidth.setVisibility(value ? View.VISIBLE : View.GONE);
                        iosCount.setVisibility(value && NebulaAppearance.headerUnread() ? View.VISIBLE : View.GONE);
                    }));
            centered.setVisibility(NebulaAppearance.chatHeader() ? View.VISIBLE : View.GONE);
            capsuleWidth.setVisibility(NebulaAppearance.chatHeader() ? View.VISIBLE : View.GONE);
            header.add(centered);
            header.add(capsuleWidth);
        }
        header.add(toggle(context, R.drawable.msg_msgbubble,
                R.string.NebulaUnread, R.string.NebulaUnreadInfo,
                NebulaAppearance.headerUnread(), value -> {
                    NebulaAppearance.setHeaderUnread(value);
                    iosCount.setVisibility(value && NebulaAppearance.chatHeader() ? View.VISIBLE : View.GONE);
                }));
        iosCount.setVisibility(NebulaAppearance.headerUnread() && NebulaAppearance.chatHeader() ? View.VISIBLE : View.GONE);
        header.add(iosCount);
        if (!NebulaExpressive.enabled()) {
            header.add(toggle(context, R.drawable.msg_customize,
                    R.string.NebulaHighlights, R.string.NebulaHighlightsInfo,
                    NebulaAppearance.glassHighlights(), value -> {
                        NebulaAppearance.setGlassHighlights(value);
                        org.telegram.ui.ActionBar.Theme.reloadAllResources(context);
                    }));
        }
        expandablePreview(context, "header", R.string.NebulaChatHeaderSection, headerPreview(context), header);

        content.addView(NebulaCard.header(context, NebulaText.text("Пузыри сообщений", "Message bubbles")));
        NebulaCard bubbles = new NebulaCard(context);
        final int[] tintValues = {35, 55, 75};
        final String[] tintLabels = {NebulaText.text("Слабый", "Light"), NebulaText.text("Средний", "Medium"), NebulaText.text("Плотный", "Dense")};
        final NebulaRow tintRow = new NebulaRow(context).icon(R.drawable.msg_customize)
                .title(NebulaText.text("Цвет поверх размытия", "Colour over the blur"))
                .value(blurTintLabel(tintValues, tintLabels)).trailing(NebulaRow.TRAIL_CHEVRON);
        tintRow.withClick(v -> {
            int selected = 1;
            for (int i = 0; i < tintValues.length; i++) if (tintValues[i] == NebulaMessageBlur.tintPercent()) selected = i;
            showDialog(new NebulaDialog.Builder(context)
                    .setTitle(NebulaText.text("Цвет поверх размытия", "Colour over the blur"))
                    .setSelectedIndex(selected)
                    .setItems(tintLabels, (dialog, which) -> {
                        NebulaMessageBlur.setTintPercent(tintValues[which]);
                        tintRow.value(tintLabels[which]);
                    }).create());
        });
        bubbles.add(new NebulaRow(context).icon(R.drawable.msg_photo_settings)
                .title(NebulaText.text("Стеклянные сообщения", "Glass messages"))
                .subtitle(NebulaText.text("Блики и преломление по контуру пузыря", "Highlights and refraction along bubble edges"), false)
                .trailing(NebulaRow.TRAIL_SWITCH).checked(NebulaMessageBlur.enabled())
                .withClick(v -> {
                    boolean enabled = ((NebulaRow) v).toggleChecked();
                    NebulaMessageBlur.setEnabled(enabled);
                    tintRow.setVisibility(enabled ? View.VISIBLE : View.GONE);
                }));
        tintRow.setVisibility(NebulaMessageBlur.enabled() ? View.VISIBLE : View.GONE);
        bubbles.add(tintRow);
        addBubbleOutline(context, bubbles);

        composerPreview = new NebulaComposerPreview(context);
        NebulaCard composer = new NebulaCard(context);
        if (!NebulaExpressive.enabled()) {
            String[] composerStyles = {"Telegram", NebulaText.text("Expressive", "Expressive"),
                    NebulaText.text("Кнопки", "Buttons"), "iOS"};
            NebulaRow composerStyle = new NebulaRow(context).icon(R.drawable.msg_edit)
                    .title(NebulaText.text("Поле ввода", "Composer"))
                    .value(NebulaComposer.title()).trailing(NebulaRow.TRAIL_CHEVRON);
            composerStyle.withClick(v -> showDialog(new NebulaDialog.Builder(context)
                    .setTitle(NebulaText.text("Поле ввода", "Composer"))
                    .setSelectedIndex(NebulaComposer.style())
                    .setItems(composerStyles, (dialog, which) -> {
                        NebulaComposer.setStyle(which);
                        composerStyle.value(NebulaComposer.title());
                        if (composerPreview != null) composerPreview.refresh();
                    }).create()));
            composer.add(composerStyle);
        } else {
            composer.add(new NebulaRow(context).icon(R.drawable.msg_edit)
                    .title(NebulaText.text("Поле ввода", "Composer"))
                    .subtitle("Material 3 Expressive", true));
        }
        composer.add(new NebulaRow(context).icon(R.drawable.msg_edit)
                .title(NebulaText.text("Панель форматирования", "Formatting toolbar"))
                .subtitle(NebulaText.text("Нажмите «Aa» или выделите текст, чтобы выбрать оформление", "Tap Aa or select text to choose a format"), false)
                .trailing(NebulaRow.TRAIL_SWITCH).checked(NebulaFormattingToolbar.enabled())
                .withClick(v -> {
                    boolean enabled = !NebulaFormattingToolbar.enabled();
                    NebulaFormattingToolbar.setPreferenceEnabled(enabled);
                    if (composerPreview != null) composerPreview.refresh();
                    ((NebulaRow) v).checked(enabled);
                }));
        composer.add(toggle(context, R.drawable.msg_photo_settings,
                R.string.NebulaHideCameraTitle, R.string.NebulaHideCameraSub,
                NebulaAppearance.hideAttachCamera(), NebulaAppearance::setHideAttachCamera));
        composer.add(toggle(context, R.drawable.msg_channel,
                R.string.NebulaHideSendAs, R.string.NebulaHideSendAsSub,
                NebulaAppearance.hideSendAs(), NebulaAppearance::setHideSendAs));
        NebulaRow quickSend = preference(context, R.drawable.msg_sticker, NebulaQuickSend.KEY, false,
                "Быстрая отправка удержанием", "Hold to quick-send");
        quickSend.subtitle(NebulaText.text("Удержание скрепки — последние фото, кнопки эмодзи — недавние стикеры. Проведите пальцем и отпустите",
                "Hold the attach button for recent photos, the emoji button for recent stickers. Slide and release"), false);
        composer.add(quickSend);
        expandablePreview(context, "composer", R.string.NebulaComposerSection, composerPreview, composer);

        content.addView(NebulaCard.header(context,
                LocaleController.getString(R.string.NebulaChatBehaviour)));
        NebulaCard behaviour = new NebulaCard(context);
        behaviour.add(toggle(context, R.drawable.msg_discussion,
                R.string.NebulaNoNextChannel, R.string.NebulaNoNextChannelSub,
                NebulaAppearance.disableNextChannel(), NebulaAppearance::setDisableNextChannel));
        behaviour.add(toggle(context, R.drawable.msg_customize,
                R.string.NebulaWidePosts, R.string.NebulaWidePostsSub,
                NebulaWidePosts.enabled(), NebulaWidePosts::setEnabled));
        behaviour.add(NebulaExtras.toggle(context, R.drawable.msg_fave,
                NebulaText.text("Стрики общения", "Chat streaks"),
                NebulaText.text("Счётчик дней подряд, статистика 7 дней и восстановление в профиле",
                        "Consecutive day counter, 7-day chart and restore in private profiles"),
                NebulaStreaks.enabled(), NebulaStreaks::setEnabled));
        behaviour.add(new NebulaRow(context).icon(R.drawable.msg_stats)
                .title(NebulaText.text("Предпросмотр стриков", "Preview streaks"))
                .subtitle(NebulaText.text("Открыть статистику, уровни 10/20/50/100 и защиту сброса",
                        "Open stats, 10/20/50/100 tiers and 5s hold-to-break"), false)
                .trailing(NebulaRow.TRAIL_CHEVRON)
                .withClick(v -> NebulaStreakSheet.showPreview(context)));
        NebulaRow shareImage = preference(context, R.drawable.msg_photos, NebulaMessageImage.KEY, false,
                "Поделиться картинкой", "Share as image");
        shareImage.subtitle(NebulaText.text("Пункт в меню сообщения: пузыри на градиенте, отправка фото, сохранение или «Поделиться»",
                "A message menu item: bubbles on a gradient, sent as a photo, saved or shared"), false);
        behaviour.add(shareImage);
        if (NebulaProgressiveBlur.supported()) {
            NebulaRow headerBlur = new NebulaRow(context).icon(R.drawable.msg_photo_settings)
                    .title(NebulaText.text("Размытие под шапкой", "Header blur"))
                    .value(NebulaProgressiveBlur.titles()[NebulaProgressiveBlur.style()]).trailing(NebulaRow.TRAIL_CHEVRON);
            headerBlur.withClick(v -> showDialog(new NebulaDialog.Builder(context)
                    .setTitle(NebulaText.text("Размытие под шапкой", "Header blur"))
                    .setSelectedIndex(NebulaProgressiveBlur.style())
                    .setItems(NebulaProgressiveBlur.titles(), (dialog, which) -> {
                        NebulaProgressiveBlur.setStyle(which);
                        headerBlur.value(NebulaProgressiveBlur.titles()[NebulaProgressiveBlur.style()]);
                    }).create()));
            behaviour.add(headerBlur);
        }
        behaviour.add(link(context, R.drawable.msg_list, R.string.NebulaMenuActions, R.string.NebulaMenuActionsInfo, SECTION_CHAT_ACTIONS));
        content.addView(behaviour, cardParams());

        content.addView(NebulaMenuFragment.placeholder(context,
                LocaleController.getString(R.string.NebulaRestartHint)));
    }

    private void buildTabs(Context context) {
        content.addView(NebulaCard.header(context, NebulaText.text("Кнопки на экране чатов", "Chat list buttons")));
        NebulaCard home = new NebulaCard(context);
        home.add(toggle(context, R.drawable.outline_fab_story_24,
                R.string.NebulaHideHomeCamera, R.string.NebulaHideHomeCameraInfo,
                NebulaAppearance.hideHomeCamera(), NebulaAppearance::setHideHomeCamera));
        home.add(toggle(context, R.drawable.filled_fab_compose_32,
                R.string.NebulaHideHomeCompose, R.string.NebulaHideHomeComposeInfo,
                NebulaAppearance.hideHomeCompose(), NebulaAppearance::setHideHomeCompose));
        content.addView(home, cardParams());

        content.addView(NebulaCard.header(context,
                LocaleController.getString(R.string.NebulaTabsSection)));
        NebulaCard card = new NebulaCard(context);
        card.add(toggle(context, R.drawable.msg_customize,
                R.string.NebulaBottomBarTitle, R.string.NebulaBottomBarSub,
                NebulaBottomBar.enabled(), value -> {
                    NebulaBottomBar.setEnabled(value);
                    refreshPalette();
                }));
        content.addView(card, cardParams());

        if (!NebulaBottomBar.enabled()) return;
        NebulaDockStyle.add(content, this::refreshPalette);
        content.addView(NebulaCard.header(context,
                LocaleController.getString(R.string.NebulaAppearanceTitle)));
        NebulaTabsEditor editor = new NebulaTabsEditor(context);
        NebulaCard appearance = new NebulaCard(context);
        appearance.add(editor);
        appearance.add(feature(context, R.drawable.msg_customize, "tab_springs",
                "Пружинные анимации", "Spring animations",
                "Выбор и нажатие вкладок с лёгким отскоком", "Tab selection and presses settle with a light bounce"));
        appearance.add(feature(context, R.drawable.msg_list, "tabs_hide_on_scroll",
                "Скрывать при прокрутке", "Hide on scroll",
                "Только после заметной прокрутки вниз; лёгкое касание панель не прячет", "Only after a deliberate scroll down; a light touch keeps the bar"));
        appearance.add(toggle(context, R.drawable.msg_photo_settings,
                R.string.NebulaTabLabels, R.string.NebulaTabLabelsSub,
                NebulaBottomBar.tabLabels(), value -> {
                    NebulaBottomBar.setTabLabels(value);
                    editor.refresh();
                }));
        content.addView(appearance, cardParams());
        content.addView(NebulaFormUi.note(context, LocaleController.getString(R.string.NebulaTabsEditorHint)));

        content.addView(NebulaCard.header(context, NebulaText.text("Видимые вкладки", "Visible tabs")));
        NebulaCard visibleTabs = new NebulaCard(context);
        NebulaRow newsRow = new NebulaRow(context)
                .icon(R.drawable.msg_channel)
                .title(NebulaText.text("Лента", "Feed"))
                .subtitle(NebulaText.text("Новости и рекомендации; при скрытии возвращаются контакты", "News feed; restores Contacts when hidden"), false)
                .trailing(NebulaRow.TRAIL_SWITCH)
                .checked(NebulaBottomBar.tabEnabled(NebulaBottomBar.TAB_NEWS));
        NebulaRow contactsRow = tabToggle(context, NebulaBottomBar.TAB_CONTACTS, R.drawable.msg_contacts, R.string.MainTabsContacts);
        NebulaRow settingsRow = tabToggle(context, NebulaBottomBar.TAB_SETTINGS, R.drawable.msg_settings, R.string.Settings);
        NebulaRow profileRow = tabToggle(context, NebulaBottomBar.TAB_PROFILE, R.drawable.msg_openprofile, R.string.MainTabsProfile);
        Runnable syncTabRows = () -> {
            newsRow.checked(NebulaBottomBar.tabEnabled(NebulaBottomBar.TAB_NEWS));
            contactsRow.checked(NebulaBottomBar.tabEnabled(NebulaBottomBar.TAB_CONTACTS));
            settingsRow.checked(NebulaBottomBar.tabEnabled(NebulaBottomBar.TAB_SETTINGS));
            profileRow.checked(NebulaBottomBar.tabEnabled(NebulaBottomBar.TAB_PROFILE));
            editor.refresh();
        };
        newsRow.setOnClickListener(v -> {
            NebulaBottomBar.setTabEnabled(NebulaBottomBar.TAB_NEWS, newsRow.toggleChecked());
            editor.refresh();
        });
        contactsRow.setOnClickListener(v -> {
            NebulaBottomBar.setTabEnabled(NebulaBottomBar.TAB_CONTACTS, contactsRow.toggleChecked());
            editor.refresh();
        });
        settingsRow.setOnClickListener(v -> {
            NebulaBottomBar.setTabEnabled(NebulaBottomBar.TAB_SETTINGS, settingsRow.toggleChecked());
            editor.refresh();
        });
        profileRow.setOnClickListener(v -> {
            NebulaBottomBar.setTabEnabled(NebulaBottomBar.TAB_PROFILE, profileRow.toggleChecked());
            editor.refresh();
        });
        editor.setOnChanged(syncTabRows);
        visibleTabs.add(newsRow);
        visibleTabs.add(contactsRow);
        visibleTabs.add(settingsRow);
        visibleTabs.add(profileRow);
        content.addView(visibleTabs, cardParams());
    }

    private NebulaRow link(Context context, int icon, int title, int subtitle, int target) {
        return new NebulaRow(context).icon(icon).title(LocaleController.getString(title))
                .subtitle(LocaleController.getString(subtitle), false).settingsLandingSize().trailing(NebulaRow.TRAIL_CHEVRON)
                .withClick(v -> presentFragment(new NebulaSectionFragment(target)));
    }

    private NebulaControlsPreview profilePreview;

    private void sample(Context context, int kind) {
        if (kind == NebulaControlsPreview.PROFILE) {
            // Профиль рисует собственную скруглённую страницу целиком.
            content.addView(profilePreview = new NebulaControlsPreview(context, kind), cardParams());
            return;
        }
        NebulaWallpaperPreview wallpaper = new NebulaWallpaperPreview(context);
        NebulaControlsPreview sample = new NebulaControlsPreview(context, kind);
        if (kind == NebulaControlsPreview.MESSAGE) {
            sample.setContentDescription(NebulaText.text("Попробовать меню сообщения", "Try the message menu"));
            NebulaMenuPreview.bind(sample, this);
        }
        wallpaper.addView(sample);
        wallpaperPreviews.add(wallpaper);
        content.addView(wallpaper, cardParams());
    }

    private void buildSwitches(Context context) {
        String[] styles = {"Material", "iOS", "One UI", "Android", NebulaText.text("Компактный", "Compact")};
        content.addView(new NebulaChoiceGrid(context, styles, NebulaAppearance.switchStyle(), 2, 78, style -> {
            NebulaSwitch sample = new NebulaSwitch(context);
            sample.setPreviewStyle(style);
            return new View(context) {
                @Override protected void onDraw(android.graphics.Canvas canvas) {
                    int width = Math.min(AndroidUtilities.dp(44), (getWidth() - AndroidUtilities.dp(20)) / 2);
                    if (width <= 0) return;
                    canvas.save();
                    canvas.translate(getWidth() / 2f - width - AndroidUtilities.dp(4), AndroidUtilities.dp(30));
                    sample.drawNative(canvas, 0, width, AndroidUtilities.dp(32));
                    canvas.translate(width + AndroidUtilities.dp(8), 0);
                    sample.drawNative(canvas, 1, width, AndroidUtilities.dp(32));
                    canvas.restore();
                }
            };
        }, style -> {
            NebulaAppearance.setSwitchStyle(style);
            refreshPalette();
        }));
    }

    private void buildFolders(Context context) {
        NebulaCard preset = new NebulaCard(context);
        folderPresetRow = new NebulaRow(context).icon(R.drawable.msg_customize)
                .title(NebulaText.text("Как на iOS", "Like iOS"))
                .radio(iosFolderPresetSelected()).withClick(v -> {
                    NebulaAppearance.setFolderOutline(false);
                    NebulaFolderTabs.setPanelStyle(NebulaFolderTabs.GLASS);
                    NebulaFolderTabs.setBottom(true);
                    refreshPalette();
                });
        updateFolderPresetState();
        preset.add(folderPresetRow);
        content.addView(preset, cardParams());
        // Превью показывает те же вкладки, что и список чатов: стиль, обводку и
        // счётчики видно сразу, без ухода на главный экран и обратно.
        folderPreview = new NebulaFoldersPreview(context);
        LinearLayout.LayoutParams previewParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        previewParams.bottomMargin = AndroidUtilities.dp(10);
        previewParams.topMargin = AndroidUtilities.dp(10);
        content.addView(folderPreview, previewParams);
        NebulaCard card = new NebulaCard(context);
        card.add(toggle(context, R.drawable.nebula_cupertino_archive, R.string.NebulaHideAllChats, R.string.NebulaHideAllChatsInfo,
                NebulaAppearance.hideAllChats(), NebulaAppearance::setHideAllChats));
        card.add(toggle(context, R.drawable.nebula_cupertino_bell, R.string.NebulaHideTabCounters, R.string.NebulaHideTabCountersSub,
                NebulaAppearance.hideTabCounters(), NebulaAppearance::setHideTabCounters));
        card.add(toggle(context, R.drawable.msg_mute, R.string.NebulaMutedInTabCounters, R.string.NebulaMutedInTabCountersInfo,
                NebulaAppearance.mutedInTabCounters(), value -> {
                    NebulaAppearance.setMutedInTabCounters(value);
                    // Счётчики считает база; попросим её пересчитать сразу, а не
                    // ждать следующего события, иначе настройка выглядит мёртвой.
                    org.telegram.messenger.MessagesStorage.getInstance(currentAccount).nebulaRecountFilters();
                }));
        int[] styles = {R.string.NebulaFolderLabels, R.string.NebulaFolderIcons, R.string.NebulaFolderBoth};
        NebulaRow style = new NebulaRow(context).icon(R.drawable.files_folder).title(LocaleController.getString(R.string.NebulaFolderStyle))
                .value(LocaleController.getString(styles[NebulaAppearance.folderStyle()])).trailing(NebulaRow.TRAIL_CHEVRON);
        style.setOnClickListener(v -> new NebulaDialog.Builder(context)
                .setTitle(LocaleController.getString(R.string.NebulaFolderStyle))
                .setSelectedIndex(NebulaAppearance.folderStyle()).setItems(new CharSequence[] {LocaleController.getString(styles[0]), LocaleController.getString(styles[1]), LocaleController.getString(styles[2])},
                    (d, which) -> { NebulaAppearance.setFolderStyle(which); refreshPalette(); }).show());
        card.add(style);
        card.add(toggle(context, R.drawable.nebula_cupertino_edit, R.string.NebulaFolderOutline, R.string.NebulaFolderOutlineInfo,
                NebulaAppearance.folderOutline(), NebulaAppearance::setFolderOutline));
        card.add(toggle(context, R.drawable.nebula_cupertino_list, R.string.NebulaFolderTitle, R.string.NebulaFolderTitleSub,
                NebulaAppearance.folderTitle(), NebulaAppearance::setFolderTitle));
        card.add(toggle(context, R.drawable.nebula_cupertino_download, R.string.NebulaFolderTabsBottom, R.string.NebulaFolderTabsBottomInfo,
                NebulaFolderTabs.bottom(), value -> {
                    NebulaFolderTabs.setBottom(value);
                    refreshPreviews();
                }));
        NebulaRow panelStyle = new NebulaRow(context).icon(R.drawable.msg_customize)
                .title(NebulaText.text("Оформление папок", "Folder appearance"))
                .value(NebulaFolderTabs.panelStyleTitle(NebulaFolderTabs.panelStyle()))
                .trailing(NebulaRow.TRAIL_CHEVRON);
        panelStyle.setOnClickListener(v -> new NebulaDialog.Builder(context)
                .setTitle(NebulaText.text("Оформление папок", "Folder appearance"))
                .setSelectedIndex(NebulaFolderTabs.panelStyle()).setItems(new CharSequence[] {NebulaFolderTabs.panelStyleTitle(0),
                        NebulaFolderTabs.panelStyleTitle(1), NebulaFolderTabs.panelStyleTitle(2)},
                        (d, which) -> { NebulaFolderTabs.setPanelStyle(which); refreshPalette(); }).show());
        card.add(panelStyle);
        card.add(new NebulaRow(context).icon(R.drawable.files_folder).title(LocaleController.getString(R.string.Filters))
                .trailing(NebulaRow.TRAIL_CHEVRON).withClick(v -> presentFragment(new org.telegram.ui.FiltersSetupActivity())));
        content.addView(card, cardParams());
    }

    private void addBubbleOutline(Context context, NebulaCard bubbles) {
        NebulaCard options = new NebulaCard(context);
        NebulaBubblePreview preview = new NebulaBubblePreview(context);
        options.add(preview);
        String[] widths = {"0.5 dp", "1 dp", "1.5 dp", "2 dp", "2.5 dp", "3 dp"};
        String title = NebulaText.text("Толщина линии", "Line width");
        NebulaRow thickness = new NebulaRow(context).icon(R.drawable.msg_customize).title(title)
                .value(widths[NebulaBubbleOutline.steps() - 1]).trailing(NebulaRow.TRAIL_CHEVRON);
        thickness.withClick(v -> showDialog(new NebulaDialog.Builder(context).setTitle(title)
                .setSelectedIndex(NebulaBubbleOutline.steps() - 1)
                .setItems(widths, (d, index) -> {
                    NebulaMessagePreferences.set(NebulaBubbleOutline.WIDTH, index + 1);
                    thickness.value(widths[index]);
                    preview.invalidate();
                }).create()));
        options.add(thickness);
        options.add(outlineColorRow(context, false, preview));
        options.add(outlineColorRow(context, true, preview));
        options.setVisibility(NebulaBubbleOutline.enabled() ? View.VISIBLE : View.GONE);
        bubbles.add(new NebulaRow(context).icon(R.drawable.msg_msgbubble)
                .title(NebulaText.text("Обводка пузырей", "Bubble outlines"))
                .trailing(NebulaRow.TRAIL_SWITCH).checked(NebulaBubbleOutline.enabled())
                .withClick(v -> {
                    boolean enabled = ((NebulaRow) v).toggleChecked();
                    NebulaMessagePreferences.set(NebulaBubbleOutline.ENABLED, enabled);
                    options.setVisibility(enabled ? View.VISIBLE : View.GONE);
                    preview.invalidate();
                }));
        content.addView(bubbles, cardParams());
        content.addView(options, cardParams());
    }

    private static String outlineHex(int color) {
        return String.format(java.util.Locale.ROOT, "#%06X", color & 0xffffff);
    }

    private NebulaRow outlineColorRow(Context context, boolean out, View preview) {
        String title = out ? NebulaText.text("Исходящие", "Outgoing") : NebulaText.text("Входящие", "Incoming");
        NebulaRow row = new NebulaRow(context).icon(R.drawable.msg_palette).title(title)
                .value(outlineHex(NebulaBubbleOutline.color(out))).trailing(NebulaRow.TRAIL_CHEVRON);
        int[] colors = {0xffffffff, 0xff000000, 0xff969ba4, 0xff71caff, 0xffb49aff, 0xffff90b3, 0xff76dfa7, 0xffffba67};
        CharSequence[] names = {NebulaText.text("Белый", "White"), NebulaText.text("Чёрный", "Black"),
                NebulaText.text("Серый", "Grey"), NebulaText.text("Голубой", "Blue"),
                NebulaText.text("Сиреневый", "Lilac"), NebulaText.text("Розовый", "Pink"),
                NebulaText.text("Мятный", "Mint"), NebulaText.text("Оранжевый", "Orange"),
                NebulaText.text("Свой цвет…", "Custom colour…")};
        for (int i = 0; i < colors.length; i++) {
            android.text.SpannableString sample = new android.text.SpannableString("●  " + names[i]);
            sample.setSpan(new android.text.style.ForegroundColorSpan(colors[i]), 0, 1, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            names[i] = sample;
        }
        org.telegram.messenger.Utilities.Callback<Integer> save = color -> {
            NebulaMessagePreferences.set(out ? NebulaBubbleOutline.OUT : NebulaBubbleOutline.IN, color.intValue());
            row.value(outlineHex(color));
            preview.invalidate();
        };
        row.withClick(v -> {
            int current = NebulaBubbleOutline.color(out);
            int selected = colors.length;
            for (int i = 0; i < colors.length; i++) if (colors[i] == current) selected = i;
            showDialog(new NebulaDialog.Builder(context).setTitle(title).setSelectedIndex(selected)
                    .setItems(names, (d, i) -> {
                        if (i < colors.length) {
                            save.run(colors[i]);
                        } else {
                            ask(context, title, NebulaText.text("Цвет в формате #RRGGBB", "Colour in #RRGGBB format"),
                                    outlineHex(current), value -> {
                                        String hex = value.trim().replaceFirst("^#", "");
                                        if (hex.matches("[0-9a-fA-F]{6}")) {
                                            save.run(0xff000000 | Integer.parseInt(hex, 16));
                                        } else {
                                            Toast.makeText(context, NebulaText.text("Введите цвет в формате #RRGGBB",
                                                    "Enter a colour in #RRGGBB format"), Toast.LENGTH_SHORT).show();
                                        }
                                    });
                        }
                    }).create());
        });
        return row;
    }

    private void buildMessages(Context context) {
        content.addView(NebulaCard.header(context, NebulaText.text("Пузыри сообщений", "Message bubbles")));
        addBubbleOutline(context, new NebulaCard(context));
        NebulaExtras.messages(this, content);
        NebulaMediaControls.add(this, content);
        NebulaCard camera = new NebulaCard(context);
        camera.add(new NebulaRow(context).icon(R.drawable.msg_videocall)
                .title(NebulaText.text("Камера кружка", "Round video camera"))
                .subtitle(NebulaRoundCamera.title(), true)
                .trailing(NebulaRow.TRAIL_CHEVRON)
                .withClick(v -> presentFragment(new NebulaCameraFragment())));
        content.addView(camera, cardParams());
        sample(context, NebulaControlsPreview.MESSAGE);
        content.addView(NebulaCard.header(context, NebulaText.text("Сообщения и ответы", "Messages and replies")));
        NebulaCard card = new NebulaCard(context);
        card.add(toggle(context, R.drawable.msg_recent, R.string.NebulaSeconds, R.string.NebulaSecondsSub,
                NebulaAppearance.secondsInTime(), NebulaAppearance::setSecondsInTime));
        card.add(toggle(context, R.drawable.msg_customize, R.string.NebulaHidePremium, R.string.NebulaHidePremiumInfo,
                NebulaAppearance.hidePremiumStatus(), NebulaAppearance::setHidePremiumStatus));
        card.add(toggle(context, R.drawable.menu_reply, R.string.NebulaReplyBackground, R.string.NebulaReplyBackgroundInfo,
                NebulaAppearance.replyBackground(), NebulaAppearance::setReplyBackground));
        card.add(toggle(context, R.drawable.nebula_cupertino_sliders, R.string.NebulaReplyColors, R.string.NebulaReplyColorsInfo,
                NebulaAppearance.replyColors(), NebulaAppearance::setReplyColors));
        card.add(toggle(context, R.drawable.msg_emoji_smiles, R.string.NebulaReplyEmoji, R.string.NebulaReplyEmojiInfo,
                NebulaAppearance.replyEmoji(), NebulaAppearance::setReplyEmoji));
        content.addView(card, cardParams());
        content.addView(NebulaCard.header(context, NebulaText.text("Меню сообщения", "Message menu")));
        NebulaCard menu = new NebulaCard(context);
        menu.add(new NebulaRow(context).icon(R.drawable.msg_list).title(NebulaText.text("Настроить меню", "Customize menu"))
                .trailing(NebulaRow.TRAIL_CHEVRON).withClick(v -> presentFragment(new NebulaMessageMenuFragment())));
        NebulaRow below = toggle(context, R.drawable.msg_list, R.string.NebulaMenuBelow, R.string.NebulaMenuBelowInfo,
                NebulaAppearance.messageMenuBelow(), NebulaAppearance::setMessageMenuBelow);
        below.setVisibility(NebulaAppearance.messageMenuBlur() ? View.VISIBLE : View.GONE);
        menu.add(toggle(context, R.drawable.msg_customize, R.string.NebulaMenuBlur, R.string.NebulaMenuBlurInfo,
                NebulaAppearance.messageMenuBlur(), value -> {
                    NebulaAppearance.setMessageMenuBlur(value);
                    NebulaVisibility.animate(below, value);
                }));
        menu.add(below);
        content.addView(menu, cardParams());
    }

    /** С какой камеры открывается запись видеосообщения. */
    private void roundCamera(Context context) {
        CharSequence[] titles = {
                NebulaText.text("Как в прошлый раз", "Last used"),
                NebulaText.text("Фронтальная", "Front"),
                NebulaText.text("Основная", "Rear"),
                NebulaText.text("Спрашивать", "Ask"),
        };
        new NebulaDialog.Builder(context)
                .setTitle(NebulaText.text("Камера кружка", "Round video camera"))
                .setSelectedIndex(NebulaRoundCamera.mode()).setItems(titles, (d, which) -> { NebulaRoundCamera.setMode(which); refreshPalette(); })
                .show();
    }

    /**
     * Как в Cherrygram: сверху живой профиль, ниже группы переключателей.
     * Любой переключатель сразу перерисовывает превью.
     */
    private void buildProfile(Context context) {
        sample(context, NebulaControlsPreview.PROFILE);
        NebulaCard awards = new NebulaCard(context);
        awards.add(new NebulaRow(context).icon(R.drawable.msg_gift_premium).title(NebulaText.text("Достижения", "Achievements"))
                .trailing(NebulaRow.TRAIL_CHEVRON).withClick(v -> presentFragment(new NebulaAwards(currentAccount))));
        content.addView(awards, cardParams());
        content.addView(NebulaCard.header(context, NebulaText.text("Анимация профиля", "Profile transition")));
        NebulaCard transition = new NebulaCard(context);
        transition.add(new NebulaProfileTransitionPreview(context));
        NebulaRow reveal = preference(context, R.drawable.msg_openprofile, NebulaProfileTransition.KEY, false,
                "Разворачивать профиль из имени или аватарки", "Expand profile from name or avatar");
        reveal.subtitle(NebulaText.text("Если выключено, используется стандартная анимация Telegram.",
                "When off, Telegram’s standard transition is used."), false);
        transition.add(reveal);
        content.addView(transition.noDividers(), cardParams());
        content.addView(NebulaCard.header(context, NebulaText.text("Оформление", "Appearance")));
        NebulaCard card = new NebulaCard(context);
        NebulaRow style = toggle(context, R.drawable.msg_openprofile, R.string.NebulaProfileStyle, R.string.NebulaProfileStyleInfo,
                NebulaAppearance.profileStyle(), NebulaAppearance::setProfileStyle);
        style.subtitle(LocaleController.getString(R.string.NebulaProfileStyleInfo), false);
        card.add(style);
        card.add(toggle(context, R.drawable.nebula_cupertino_photo, R.string.NebulaProfileBackground, R.string.NebulaProfileBackgroundInfo,
                NebulaAppearance.profileBackground(), NebulaAppearance::setProfileBackground));
        card.add(toggle(context, R.drawable.msg_emoji_smiles, R.string.NebulaProfileEmoji, R.string.NebulaProfileEmojiInfo,
                NebulaAppearance.profileEmoji(), NebulaAppearance::setProfileEmoji));
        card.add(toggle(context, R.drawable.msg_photo_settings, R.string.NebulaProfilePhotoBanner, R.string.NebulaProfilePhotoBannerInfo,
                NebulaAppearance.profilePhotoBanner(), NebulaAppearance::setProfilePhotoBanner));
        card.add(preference(context, R.drawable.msg_customize, "profile_m3_buttons", false,
                "Кнопки Material 3", "Material 3 buttons"));
        card.add(preference(context, R.drawable.msg_openprofile, "profile_ios", true,
                "Профиль как в iOS", "iOS-style profile"));
        card.add(preference(context, R.drawable.msg_customize, "profile_wide_actions", false,
                "Широкие кнопки профиля", "Wide profile buttons"));
        card.add(preference(context, R.drawable.msg_gift_premium, NebulaGiftOrbit.KEY, true,
                "Подарки на орбите", "Orbiting gifts"));
        final String[] ornaments = NebulaProfileDecor.titles();
        NebulaRow decor = new NebulaRow(context).icon(R.drawable.msg_gift_premium)
                .title(NebulaText.text("Украшения моего профиля", "My profile ornaments"))
                .value(ornaments[NebulaExpressive.gift()]).trailing(NebulaRow.TRAIL_CHEVRON);
        decor.withClick(v -> showDialog(new NebulaDialog.Builder(context)
                .setTitle(NebulaText.text("Только на этом устройстве", "Only on this device"))
                .setSelectedIndex(NebulaExpressive.gift())
                .setItems(ornaments, (dialog, which) -> {
                    NebulaExpressive.set(NebulaExpressive.GIFT, which);
                    decor.value(ornaments[which]);
                }).create()));
        decor.settingsLinkIndex = 1001;
        card.add(decor);
        NebulaRow defaultTab = new NebulaRow(context).icon(R.drawable.msg_media)
                .title(NebulaText.text("Вкладка по умолчанию", "Default tab"))
                .value(NebulaProfileTabs.title()).trailing(NebulaRow.TRAIL_CHEVRON);
        defaultTab.withClick(v -> showDialog(new NebulaDialog.Builder(context)
                .setTitle(NebulaText.text("Вкладка по умолчанию", "Default tab"))
                .setSelectedIndex(NebulaProfileTabs.mode())
                .setItems(NebulaProfileTabs.titles(), (dialog, which) -> {
                    NebulaProfileTabs.setMode(which);
                    defaultTab.value(NebulaProfileTabs.title());
                }).create()));
        card.add(defaultTab);
        card.add(preference(context, R.drawable.msg_photos, NebulaPhotoCounter.KEY, false,
                "Стеклянный счётчик фото", "Glass photo counter"));
        content.addView(card, cardParams());
        content.addView(NebulaCard.header(context, NebulaText.text("Информация", "Info")));
        card = new NebulaCard(context);
        card.add(toggle(context, R.drawable.nebula_cupertino_chat, R.string.NebulaProfileChannel, R.string.NebulaProfileChannelInfo,
                NebulaAppearance.profileChannel(), NebulaAppearance::setProfileChannel));
        card.add(preference(context, R.drawable.msg_calls, "hide_profile_phone", false, "Размывать номера телефонов", "Blur phone numbers"));
        card.add(preference(context, R.drawable.msg_calendar2, "profile_dc", true, "Дата-центр под ID", "Data center under ID"));
        card.add(toggle(context, R.drawable.msg_calendar, R.string.NebulaProfileBirthday, R.string.NebulaProfileBirthdayInfo,
                NebulaAppearance.profileBirthday(), NebulaAppearance::setProfileBirthday));
        card.add(toggle(context, R.drawable.nebula_cupertino_globe, R.string.NebulaProfileBusiness, R.string.NebulaProfileBusinessInfo,
                NebulaAppearance.profileBusiness(), NebulaAppearance::setProfileBusiness));
        content.addView(card, cardParams());
        buildDonation(context);
    }

    /** Переключатель из общих настроек сообщений, который тоже обновляет превью. */
    private NebulaRow preference(Context context, int icon, String key, boolean fallback, String ru, String en) {
        NebulaRow row = new NebulaRow(context).icon(icon).title(NebulaText.text(ru, en))
                .settingsLandingSize().trailing(NebulaRow.TRAIL_SWITCH).checked(NebulaMessagePreferences.enabled(key, fallback));
        row.setOnClickListener(v -> {
            NebulaMessagePreferences.set(key, row.toggleChecked());
            refreshPreviews();
        });
        return row;
    }

    /**
     * Значки NebulaGram. Кому какой — знает сервер; клиент спрашивает про одного
     * человека, того, чей профиль открыли, и списком наружу ничего не отдаётся.
     */
    private void buildDonation(Context context) {
        String own = NebulaBadges.own();
        NebulaCard card = new NebulaCard(context);
        card.add(new NebulaRow(context)
                .artwork(own == null ? R.drawable.nebula_badge_star : NebulaBadges.iconResource(own))
                .title(NebulaText.text("Мой значок", "My badge"))
                .subtitle(own != null ? NebulaBadges.title(own)
                        : NebulaText.text("Пока нет", "None yet"), own != null));
        card.add(new NebulaRow(context).icon(R.drawable.msg_link2)
                .title(NebulaText.text("Поддержать проект", "Support the project"))
                .subtitle(NebulaText.text("Значок и способы поддержки", "Badge and support options"), false)
                .trailing(NebulaRow.TRAIL_CHEVRON)
                .withClick(v -> presentFragment(new NebulaSupportFragment())));
        content.addView(card, cardParams());
        buildBadgeAdmin(context);
    }

    /** Provisioned administrators keep issuance tools; normal profiles have no service setup. */
    private void buildBadgeAdmin(Context context) {
        if (!NebulaBadges.admin()) return;
        NebulaCard card = new NebulaCard(context);
        card.add(new NebulaRow(context).artwork(R.drawable.nebula_badge_dev)
                .title(NebulaText.text("Выдать значок", "Grant a badge"))
                .subtitle(NebulaText.text("По идентификатору пользователя", "By user id"), false)
                .trailing(NebulaRow.TRAIL_CHEVRON)
                .withClick(v -> grantBadge(context)));
        content.addView(card, cardParams());
    }

    private void grantBadge(Context context) {
        ask(context, NebulaText.text("Кому", "To whom"),
                NebulaText.text("Идентификатор пользователя. Его же показывает «Скопировать ID» в профиле.",
                        "The user id. The profile menu's Copy ID gives the same number."),
                "", value -> {
                    final long id;
                    try {
                        id = Long.parseLong(value.trim());
                    } catch (NumberFormatException ignored) {
                        Toast.makeText(context, NebulaText.text("Это не идентификатор", "Not an id"), Toast.LENGTH_SHORT).show();
                        return;
                    }
                    String[] kinds = NebulaBadges.kinds();
                    CharSequence[] titles = new CharSequence[kinds.length + 1];
                    for (int i = 0; i < kinds.length; i++) {
                        titles[i] = NebulaBadges.label(kinds[i]);
                    }
                    titles[kinds.length] = NebulaText.text("Снять значок", "Remove badge");
                    new NebulaDialog.Builder(context)
                            .setTitle(NebulaText.text("Какой значок", "Which badge"))
                            .setItems(titles, (d, which) -> NebulaBadges.grant(id,
                                    which == kinds.length ? "" : kinds[which],
                                    error -> Toast.makeText(context, error != null ? error
                                            : NebulaText.text("Готово", "Done"), Toast.LENGTH_SHORT).show()))
                            .show();
                });
    }

    /** Однострочный ввод в диалоге: адрес, токен, идентификатор. */
    private void ask(Context context, String title, String message, String current,
                     org.telegram.messenger.Utilities.Callback<String> done) {
        final android.widget.EditText input = new android.widget.EditText(context);
        input.setText(current);
        input.setSingleLine(true);
        input.setTextColor(NebulaTheme.of(context).onSurface());
        input.setHintTextColor(NebulaTheme.of(context).onSurfaceVariant());
        input.setPadding(AndroidUtilities.dp(22), AndroidUtilities.dp(8), AndroidUtilities.dp(22), AndroidUtilities.dp(8));
        new NebulaDialog.Builder(context)
                .setTitle(title)
                .setMessage(message)
                .setView(input)
                .setNegativeButton(NebulaText.text("Отмена", "Cancel"), null)
                .setPositiveButton(NebulaText.text("Сохранить", "Save"),
                        (d, w) -> done.run(input.getText().toString()))
                .show();
    }

    private void buildChatActions(Context context) {
        NebulaCard card = new NebulaCard(context);
        card.add(toggle(context, R.drawable.msg_calls, R.string.NebulaMenuCall, R.string.NebulaMenuActionHint,
                NebulaAppearance.menuCall(), NebulaAppearance::setMenuCall));
        card.add(toggle(context, R.drawable.msg_calls, R.string.NebulaMenuVideo, R.string.NebulaMenuActionHint,
                NebulaAppearance.menuVideo(), NebulaAppearance::setMenuVideo));
        card.add(toggle(context, R.drawable.msg_search, R.string.NebulaMenuSearch, R.string.NebulaMenuActionHint,
                NebulaAppearance.menuSearch(), NebulaAppearance::setMenuSearch));
        card.add(toggle(context, R.drawable.msg_notifications, R.string.NebulaMenuMute, R.string.NebulaMenuActionHint,
                NebulaAppearance.menuMute(), NebulaAppearance::setMenuMute));
        content.addView(card, cardParams());
    }

    /**
     * Настройки самого Telegram, у которых нет своего экрана. Код ими
     * пользуется, а включить их было негде — поэтому это не наши выдумки, а
     * доступ к тому, что уже написано.
     */
    private void buildGeneral(Context context) {
        NebulaCard accountTools = new NebulaCard(context);
        accountTools.sectionTitle(NebulaText.text("Аккаунт и инструменты", "Account and tools"));
        accountTools.add(new NebulaRow(context).artwork(R.drawable.nebula_set_accounts)
                .title(NebulaText.text("Аккаунты", "Accounts"))
                .subtitle(org.telegram.messenger.UserConfig.getActivatedAccountsCount()
                        + NebulaText.text(" · поиск и переключение", " · search and switch"), false)
                .trailing(NebulaRow.TRAIL_CHEVRON)
                .withClick(v -> presentFragment(new NebulaAccountsFragment())));
        accountTools.add(new NebulaRow(context).artwork(R.drawable.nebula_set_link)
                .title("NebulaLink")
                .subtitle(NebulaText.text("Серверы, подписка и подключение", "Servers, subscription and connection"), false)
                .trailing(NebulaRow.TRAIL_CHEVRON)
                .withClick(v -> presentFragment(new NebulaMenuFragment())));
        accountTools.add(new NebulaRow(context).artwork(R.drawable.nebula_set_bots)
                .title(NebulaText.text("Мои боты", "My bots"))
                .subtitle(NebulaText.text("Профиль, переводы и управление", "Profiles, translations and management"), false)
                .trailing(NebulaRow.TRAIL_CHEVRON)
                .withClick(v -> presentFragment(new NebulaBotsFragment(currentAccount))));
        accountTools.add(new NebulaRow(context).artwork(R.drawable.nebula_set_stories)
                .title(NebulaText.text("Отложенные истории", "Scheduled stories"))
                .subtitle(NebulaText.text("Публикует телефон в выбранное время", "Published by this phone at the chosen time"), false)
                .trailing(NebulaRow.TRAIL_CHEVRON)
                .withClick(v -> presentFragment(new NebulaScheduledStoriesFragment())));
        content.addView(accountTools, cardParams());

        NebulaCard browser = new NebulaCard(context);
        browser.add(new NebulaRow(context).icon(R.drawable.msg_language).title(NebulaText.text("Браузер и блокировка рекламы", "Browser and ad blocking"))
                .subtitle(NebulaText.text("Фильтры и исключения сайтов", "Filters and site exceptions"), false)
                .trailing(NebulaRow.TRAIL_CHEVRON).withClick(v -> presentFragment(new NebulaBrowserSettingsFragment())));
        content.addView(browser, cardParams());
        NebulaCard sync = new NebulaCard(context);
        sync.add(new NebulaRow(context).icon(R.drawable.msg_saved)
                .title(NebulaText.text("Синхронизация настроек", "Settings sync"))
                .trailing(NebulaRow.TRAIL_CHEVRON)
                .withClick(v -> presentFragment(new NebulaSyncFragment())));
        content.addView(sync, cardParams());
        NebulaCard tablet = new NebulaCard(context);
        NebulaRow tabletMode = new NebulaRow(context).icon(R.drawable.msg_media)
                .title(NebulaText.text("Раскладка планшета", "Tablet layout"))
                .value(NebulaTabletMode.titles()[NebulaTabletMode.mode()]).trailing(NebulaRow.TRAIL_CHEVRON);
        tabletMode.withClick(v -> showDialog(new NebulaDialog.Builder(context)
                .setTitle(NebulaText.text("Раскладка планшета", "Tablet layout"))
                .setSelectedIndex(NebulaTabletMode.mode())
                .setItems(NebulaTabletMode.titles(), (dialog, which) -> {
                    NebulaTabletMode.setMode(which);
                    tabletMode.value(NebulaTabletMode.titles()[NebulaTabletMode.mode()]);
                }).create()));
        tablet.add(tabletMode);
        tablet.add(new NebulaRow(context).icon(R.drawable.msg_stats)
                .title(NebulaText.text("Пилюли в поиске", "Pill Stack"))
                .subtitle(NebulaText.text("Свои виджеты с данными из любого API в поле поиска", "Own widgets with data from any API in the search field"), false)
                .trailing(NebulaRow.TRAIL_CHEVRON).withClick(v -> presentFragment(new NebulaPillsFragment())));
        tablet.add(new NebulaRow(context).icon(R.drawable.msg_saved)
                .title(NebulaText.text("Экспорт данных", "Export data"))
                .subtitle(NebulaText.text("Чаты, медиа и аккаунт в HTML или JSON, как в Telegram Desktop", "Chats, media and account as HTML or JSON, like Telegram Desktop"), false)
                .trailing(NebulaRow.TRAIL_CHEVRON).withClick(v -> presentFragment(new NebulaExportFragment())));
        content.addView(tablet, cardParams());
        content.addView(NebulaMenuFragment.placeholder(context, NebulaText.text(
                "«В широких окнах» включает две панели, когда окно приложения не уже 640 dp: раскрытый складной телефон, режим рабочего стола (DeX) или большое свободное окно. Повёрнутый обычный телефон остаётся в телефонной раскладке. Применяется при возврате в приложение или изменении окна.",
                "\"In wide windows\" switches to two panes when the app's window is at least 640 dp wide: an unfolded phone, a desktop mode such as DeX, or a large free-form window. A regular phone turned sideways keeps the phone layout. Applies when you return to the app or the window changes.")));
        content.addView(NebulaCard.header(context, NebulaText.text("Идентификаторы", "Identifiers")));
        NebulaCard ids = new NebulaCard(context);
        String[] formats = {NebulaText.text("Telegram", "Telegram"), NebulaText.text("Bot API", "Bot API")};
        NebulaRow format = new NebulaRow(context).icon(R.drawable.msg_copy)
                .title(NebulaText.text("Формат ID", "ID format"))
                .value(formats[NebulaIds.format()])
                .trailing(NebulaRow.TRAIL_CHEVRON);
        format.setOnClickListener(v -> showDialog(new NebulaDialog.Builder(context)
                .setTitle(NebulaText.text("Формат ID", "ID format"))
                .setSelectedIndex(NebulaIds.format()).setItems(formats, (dialog, which) -> {
                    NebulaIds.setFormat(which);
                    format.value(formats[NebulaIds.format()]);
                }).create()));
        ids.add(format);
        content.addView(ids, cardParams());
        TextView idsNote = new TextView(context);
        idsNote.setText(NebulaText.text(
                "Bot API добавляет префикс −100 каналам и супергруппам; группам — минус.",
                "Bot API prefixes channels and supergroups with -100, and groups with a minus sign."));
        idsNote.setTextSize(13);
        idsNote.setTextColor(NebulaTheme.of(context).onSurfaceVariant());
        idsNote.setPadding(AndroidUtilities.dp(16), AndroidUtilities.dp(10), AndroidUtilities.dp(16), AndroidUtilities.dp(4));
        content.addView(idsNote);

        content.addView(NebulaCard.header(context, NebulaText.text("Поиск настроек", "Settings search")));
        NebulaCard searchHistory = new NebulaCard(context);
        NebulaRow historyToggle = new NebulaRow(context).icon(R.drawable.msg_recent)
                .title(NebulaText.text("История поиска настроек", "Settings search history"))
                .subtitle(NebulaText.text("Недавно открытые пункты", "Recently opened settings"), false)
                .trailing(NebulaRow.TRAIL_SWITCH).checked(NebulaAppearance.settingsSearchHistory());
        historyToggle.setOnClickListener(v -> NebulaAppearance.setSettingsSearchHistory(historyToggle.toggleChecked()));
        searchHistory.add(historyToggle);
        NebulaRow clearHistory = new NebulaRow(context).icon(R.drawable.msg_delete)
                .title(NebulaText.text("Очистить историю поиска настроек", "Clear settings search history"))
                .subtitle(NebulaText.text("Не затрагивает поиск чатов и сообщения", "Does not affect chat search or messages"), false);
        clearHistory.setOnClickListener(v -> showDialog(new NebulaDialog.Builder(context)
                .setTitle(NebulaText.text("Очистить историю поиска настроек?", "Clear settings search history?"))
                .setMessage(NebulaText.text("Список недавно открытых настроек будет удалён для всех аккаунтов на этом устройстве.", "Recently opened settings will be removed for all accounts on this device."))
                .setNegativeButton(LocaleController.getString(R.string.Cancel), null)
                .setPositiveButton(LocaleController.getString(R.string.ClearButton), (dialog, which) -> {
                    NebulaSettingsHistory.clear();
                    clearHistory.subtitle(NebulaText.text("История очищена", "History cleared"), false);
                }).create()));
        searchHistory.add(clearHistory);
        content.addView(searchHistory, cardParams());
        content.addView(NebulaMenuFragment.placeholder(context, NebulaText.text(
                "Отключение не удаляет сохранённую историю.",
                "Turning this off keeps existing history.")));
        NebulaCard stories = new NebulaCard(context);
        NebulaRow storyToggle = new NebulaRow(context).icon(R.drawable.msg_photo_settings)
                .title(NebulaText.text("Истории в списке чатов", "Stories in the chat list"))
                .subtitle(NebulaText.text("Показывать ленту историй на главной и в архиве", "Show the story strip on home and in the archive"), false)
                .trailing(NebulaRow.TRAIL_SWITCH).checked(NebulaAppearance.showStories());
        storyToggle.setEnabled(!NebulaPresentationPrivacy.enabled());
        if (NebulaPresentationPrivacy.enabled()) storyToggle.subtitle(NebulaText.text("Скрыты при показе списка чатов", "Hidden while chat rows are masked"), false);
        storyToggle.setOnClickListener(v -> NebulaAppearance.setShowStories(storyToggle.toggleChecked()));
        stories.add(storyToggle);
        content.addView(stories, cardParams());
        content.addView(NebulaCard.header(context,
                LocaleController.getString(R.string.NebulaTextSection)));
        NebulaCard text = new NebulaCard(context);
        text.add(toggle(context, R.drawable.msg_emoji_smiles,
                R.string.NebulaSystemEmoji, R.string.NebulaSystemEmojiSub,
                NebulaAppearance.systemEmoji(), NebulaAppearance::setSystemEmoji));
        text.add(toggle(context, R.drawable.msg_edit,
                R.string.NebulaSystemFont, R.string.NebulaSystemFontSub,
                NebulaAppearance.systemBoldFont(), NebulaAppearance::setSystemBoldFont));
        text.add(toggle(context, R.drawable.msg_emoji_smiles,
                R.string.NebulaBigEmoji, R.string.NebulaBigEmojiSub,
                org.telegram.messenger.SharedConfig.allowBigEmoji,
                value -> org.telegram.messenger.SharedConfig.toggleBigEmoji()));
        content.addView(text, cardParams());

        content.addView(NebulaCard.header(context,
                LocaleController.getString(R.string.NebulaMediaSection)));
        NebulaCard media = new NebulaCard(context);
        media.add(toggle(context, R.drawable.msg_voice_unmuted,
                R.string.NebulaRaiseToSpeak, R.string.NebulaRaiseToSpeakSub,
                org.telegram.messenger.SharedConfig.raiseToSpeak,
                value -> org.telegram.messenger.SharedConfig.toggleRaiseToSpeak()));
        media.add(toggle(context, R.drawable.msg_played,
                R.string.NebulaPauseOnRecord, R.string.NebulaPauseOnRecordSub,
                org.telegram.messenger.SharedConfig.pauseMusicOnRecord,
                value -> org.telegram.messenger.SharedConfig.togglePauseMusicOnRecord()));
        media.add(toggle(context, R.drawable.msg_played,
                R.string.NebulaNextMediaTap, R.string.NebulaNextMediaTapSub,
                org.telegram.messenger.SharedConfig.nextMediaTap,
                value -> org.telegram.messenger.SharedConfig.toggleNextMediaTap()));
        media.add(toggle(context, R.drawable.msg_download,
                R.string.NebulaStreamMedia, R.string.NebulaStreamMediaSub,
                org.telegram.messenger.SharedConfig.streamMedia,
                value -> org.telegram.messenger.SharedConfig.toggleStreamMedia()));
        content.addView(media, cardParams());
        content.addView(NebulaMenuFragment.placeholder(context,
                LocaleController.getString(R.string.NebulaRestartHint)));
    }

    private void buildAbout(Context context) {
        NebulaCard support = new NebulaCard(context);
        support.add(new NebulaRow(context).icon(R.drawable.nebula_settings_support).title(NebulaText.text("Поддержать проект", "Support the project"))
                .subtitle(NebulaText.text("Донат и значок за поддержку", "Donation and a supporter badge"), false)
                .trailing(NebulaRow.TRAIL_CHEVRON).withClick(v -> presentFragment(new NebulaSupportFragment())));
        NebulaFormUi.group(content, NebulaText.text("Поддержка", "Support"), support);
        NebulaCard identity = new NebulaCard(context);
        content.addView(NebulaCard.header(context, NebulaText.text("Информация", "Information")));
        String version = org.telegram.messenger.BuildVars.BUILD_VERSION_STRING;
        try { version = context.getPackageManager().getPackageInfo(context.getPackageName(), 0).versionName; } catch (Exception ignored) { }
        identity.add(new NebulaRow(context).icon(R.drawable.msg_info).title("NebulaGram · " + version)
                .subtitle(NebulaText.text("Модификация Telegram для Android: настройка интерфейса, NebulaLink и инструменты ИИ.",
                        "A Telegram for Android modification with interface customization, NebulaLink and AI tools."), false));
        identity.add(new NebulaRow(context).icon(R.drawable.msg_download).title(NebulaText.text("Обновления", "Updates"))
                .subtitle(NebulaText.text("Проверить, скачать и установить новую версию", "Check, download and install a new version"), false)
                .trailing(NebulaRow.TRAIL_CHEVRON).withClick(v -> NebulaUpdateSettingsSheet.show(this)));
        content.addView(identity, cardParams());
        NebulaCard build = new NebulaCard(context);
        content.addView(NebulaCard.header(context, NebulaText.text("Сборка", "Build information")));
        String abi = android.os.Build.SUPPORTED_ABIS.length == 0 ? "unknown" : android.os.Build.SUPPORTED_ABIS[0];
        String appCode = "";
        try { appCode = String.valueOf(context.getPackageManager().getPackageInfo(context.getPackageName(), 0).versionCode); } catch (Exception ignored) { }
        String buildDetails = NebulaText.text(
                "Тип сборки: ", "Build type: ") + NebulaAboutFragment.channel(context) + "\n" + NebulaText.text(
                "На основе Telegram v" + org.telegram.messenger.BuildVars.BUILD_VERSION_STRING + " (" + org.telegram.messenger.BuildConfig.TELEGRAM_VERSION_CODE + ")\nОбновления: @" + NebulaRelease.CHANNEL + "\nДата сборки: " + org.telegram.messenger.BuildConfig.NEBULA_BUILD_DATE + (appCode.isEmpty() ? "" : "\nКод сборки: " + appCode),
                "Based on Telegram v" + org.telegram.messenger.BuildVars.BUILD_VERSION_STRING + " (" + org.telegram.messenger.BuildConfig.TELEGRAM_VERSION_CODE + ")\nUpdates: @" + NebulaRelease.CHANNEL + "\nBuild date: " + org.telegram.messenger.BuildConfig.NEBULA_BUILD_DATE + (appCode.isEmpty() ? "" : "\nBuild number: " + appCode));
        build.add(new NebulaRow(context).icon(R.drawable.msg_info)
                .title("NebulaGram v" + version + " (" + abi + ")")
                .subtitle(buildDetails, false));
        content.addView(build, cardParams());
        NebulaCard links = new NebulaCard(context);
        links.add(new NebulaCommunityCard(context, this));
        content.addView(links, cardParams());
        NebulaCard components = new NebulaCard(context);
        content.addView(NebulaCard.header(context, NebulaText.text("Компоненты", "Components")));
        components.add(new NebulaRow(context).icon(R.drawable.msg_settings).title("Telegram " + org.telegram.messenger.BuildVars.BUILD_VERSION_STRING)
                .subtitle(versions(), false));
        components.add(new NebulaRow(context).icon(R.drawable.msg_theme).title("Solar Icon Set").subtitle("Design480 · CC BY 4.0", false));
        content.addView(components, cardParams());
        content.addView(NebulaMenuFragment.placeholder(context, NebulaText.text("На основе Telegram для Android. Версии компонентов указаны для установленной сборки.", "Based on Telegram for Android. Component versions refer to the installed build.")));
    }

    private String versions() {
        try {
            return "NebulaLink " + NebulaLink.version();
        } catch (Throwable e) {
            return "NebulaLink";
        }
    }

    // --- строительные блоки -------------------------------------------------

    /** Действие переключателя: значение уже новое, остаётся его сохранить. */
    private interface Setter {
        void apply(boolean value);
    }

    private NebulaRow toggle(Context context, int icon, int title, int subtitle,
                             boolean checked, Setter setter) {
        NebulaRow row = new NebulaRow(context)
                .icon(icon)
                .title(LocaleController.getString(title))
                .subtitle(section == SECTION_PROFILE ? null : LocaleController.getString(subtitle), false)
                .settingsLandingSize().trailing(NebulaRow.TRAIL_SWITCH)
                .checked(checked);
        row.setOnClickListener(v -> {
            setter.apply(row.toggleChecked());
            refreshPreviews();
        });
        return row;
    }

    /** Переключатель из {@link NebulaFeatureSettings} со своими строками. */
    private NebulaRow feature(Context context, int icon, String key, String ru, String en, String infoRu, String infoEn) {
        NebulaRow row = new NebulaRow(context).icon(icon).title(NebulaText.text(ru, en))
                .subtitle(NebulaText.text(infoRu, infoEn), false)
                .settingsLandingSize().trailing(NebulaRow.TRAIL_SWITCH).checked(NebulaFeatureSettings.enabled(key));
        row.setOnClickListener(v -> {
            NebulaFeatureSettings.set(key, row.toggleChecked());
            refreshPreviews();
        });
        return row;
    }

    private NebulaRow tabToggle(Context context, String tab, int icon, int title) {
        NebulaRow row = new NebulaRow(context)
                .icon(icon)
                .title(LocaleController.getString(title))
                .settingsLandingSize().trailing(NebulaRow.TRAIL_SWITCH)
                .checked(NebulaBottomBar.tabEnabled(tab));
        row.setOnClickListener(v -> {
            NebulaBottomBar.setTabEnabled(tab, row.toggleChecked());
            refreshPreviews();
        });
        return row;
    }

    private View headerPreview(Context context) {
        NebulaPreview view = new NebulaPreview(context);
        previews.add(view);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = AndroidUtilities.dp(6);
        params.bottomMargin = AndroidUtilities.dp(2);
        view.setLayoutParams(params);
        return view;
    }

    private boolean iosFolderPresetSelected() {
        return NebulaFolderTabs.bottom() && NebulaFolderTabs.panelStyle() == NebulaFolderTabs.GLASS
                && !NebulaAppearance.folderOutline();
    }

    private void updateFolderPresetState() {
        if (folderPresetRow == null) return;
        boolean selected = iosFolderPresetSelected();
        folderPresetRow.radio(selected).subtitle(selected
                ? NebulaText.text("Выбрано · Папки снизу, жидкое стекло", "Selected · Bottom folders, Liquid Glass")
                : NebulaText.text("Применить: папки снизу, жидкое стекло", "Apply: bottom folders, Liquid Glass"), selected);
    }

    private void refreshPreviews() {
        updateFolderPresetState();
        if (profilePreview != null) { profilePreview.requestLayout(); profilePreview.invalidate(); }
        if (folderPreview != null) folderPreview.refresh();
        for (NebulaWallpaperPreview view : wallpaperPreviews) {
            view.invalidate();
            for (int i = 0; i < view.getChildCount(); i++) view.getChildAt(i).invalidate();
        }
        if (composerPreview != null) composerPreview.refresh();
        for (NebulaPreview view : previews) {
            view.refresh();
        }
    }

    private NebulaComposerPreview composerPreview;

    private void refreshPalette() {
        if (root == null || content == null) return;
        int y = scroll.getScrollY();
        Context context = root.getContext();
        NebulaTheme theme = NebulaTheme.of(context);
        paletteSurface = theme.surface();
        palettePrimary = theme.primary();
        styleSignature = NebulaSettingsStyle.signature(context);
        NebulaSettingsStyle.applyPageBackground(root);
        if (fragmentView != null) NebulaSettingsStyle.applyPageBackground(fragmentView);
        actionBar.setTitleColor(theme.onSurface());
        actionBar.setItemsColor(theme.onSurface(), false);
        build(context, theme);
        NebulaSettingsLinks.bind(content, section);
        scroll.post(() -> scroll.scrollTo(0, y));
    }

    @Override
    public boolean isLightStatusBar() {
        return !NebulaTheme.of(getContext()).isDark();
    }

    @Override
    public int getNavigationBarColor() {
        return NebulaSettingsStyle.bottomPageColor(getContext());
    }

    private final java.util.Map<String, Boolean> expandedPreviews = new java.util.HashMap<>();

    private void expandablePreview(Context context, String key, int title, View preview, View settings) {
        LinearLayout group = new LinearLayout(context);
        group.setOrientation(LinearLayout.VERTICAL);
        NebulaCard heading = new NebulaCard(context);
        NebulaRow row = new NebulaRow(context).icon(R.drawable.msg_customize)
                .title(LocaleController.getString(title)).trailing(NebulaRow.TRAIL_CHEVRON);
        View chevron = row.getChildAt(row.getChildCount() - 1);
        heading.add(row);
        group.addView(heading);
        LinearLayout details = new LinearLayout(context);
        details.setOrientation(LinearLayout.VERTICAL);
        NebulaWallpaperPreview wallpaper = new NebulaWallpaperPreview(context);
        wallpaperPreviews.add(wallpaper);
        wallpaper.addView(preview, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                AndroidUtilities.dp(72)));
        LinearLayout.LayoutParams previewParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        previewParams.topMargin = previewParams.bottomMargin = AndroidUtilities.dp(12);
        details.addView(wallpaper, previewParams);
        details.addView(settings);
        boolean expanded = focusTitle != null || (expandedPreviews.containsKey(key) ? expandedPreviews.get(key) : "header".equals(key));
        details.setVisibility(expanded ? View.VISIBLE : View.GONE);
        chevron.setRotation(expanded ? -90 : 90);
        row.setSelected(expanded);
        row.setOnClickListener(v -> {
            boolean open = !row.isSelected();
            expandedPreviews.put(key, open);
            NebulaVisibility.animate(details, open);
            chevron.animate().rotation(open ? -90 : 90).setDuration(220).start();
            row.setSelected(open);
        });
        group.addView(details);
        content.addView(group, cardParams());
    }

    @Override
    public void onResume() {
        super.onResume();
        if (root == null) return;
        NebulaTheme theme = NebulaTheme.of(root.getContext());
        long nextSignature = NebulaSettingsStyle.signature(root.getContext());
        if (paletteSurface != theme.surface() || palettePrimary != theme.primary() || styleSignature != nextSignature) refreshPalette();
        else refreshPreviews();
    }

    private LinearLayout.LayoutParams cardParams() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = AndroidUtilities.dp(6);
        return params;
    }
}
