package app.nebulagram.ui;

import android.content.Context;
import android.graphics.PorterDuff;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.BuildVars;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.LauncherIconController;

/**
 * Настройки NebulaGram: входная страница.
 *
 * <p>Раньше это был один длинный список, в котором туннель, цвета, шапка чата
 * и вкладки шли подряд. Разделы решают ту же задачу, что и в самом Telegram:
 * искать нужное глазами по трём строкам быстрее, чем по пятнадцати, а каждый
 * раздел может начинаться с превью — на общем списке для них нет места.
 */
public class NebulaSettingsFragment extends BaseFragment {

    private LinearLayout content;
    private LinearLayout sections;
    private LinearLayout searchResults;
    private android.widget.EditText search;
    private ImageView searchClear;
    private FrameLayout root;
    private long styleSignature;
    private NebulaRow accountsRow;
    private Runnable pendingSearch;
    private String displayedQuery;

    @Override
    public View createView(Context context) {
        NebulaTheme theme = NebulaTheme.of(context);

        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setAllowOverlayTitle(true);
        actionBar.setTitle(LocaleController.getString(R.string.NebulaSettings));
        actionBar.setBackgroundColor(NebulaSettingsStyle.topPageColor(context));
        actionBar.setTitleColor(theme.onSurface());
        actionBar.setItemsColor(theme.onSurface(), false);
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id >= NebulaSettingsTransfer.EXPORT) { NebulaSettingsTransfer.action(NebulaSettingsFragment.this, id); return; }
                if (id == -1) {
                    finishFragment();
                }
            }
        });

        NebulaSettingsTransfer.menu(this);
        root = new FrameLayout(context);
        styleSignature = NebulaSettingsStyle.signature(context);
        NebulaSettingsStyle.applyPageBackground(root);

        ScrollView scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setFillViewport(true);
        root.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(AndroidUtilities.dp(16), AndroidUtilities.dp(8),
                AndroidUtilities.dp(16), AndroidUtilities.dp(32));
        scroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        build(context);
        View wrapped = NebulaSettingsLayout.wrap(context, actionBar, root, -1);
        NebulaSettingsStyle.applyPageBackground(wrapped);
        return fragmentView = wrapped;
    }

    @Override public void onActivityResultFragment(int request, int result, android.content.Intent data) {
        if (!NebulaSettingsTransfer.result(this, request, result, data)) super.onActivityResultFragment(request, result, data);
        else if (root != null) build(root.getContext());
    }

    private void build(Context context) {
        if (pendingSearch != null) AndroidUtilities.cancelRunOnUIThread(pendingSearch);
        displayedQuery = null;
        content.removeAllViews();
        NebulaTheme theme = NebulaTheme.of(context);

        content.addView(buildBanner(context, theme), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        FrameLayout searchBox = new FrameLayout(context);
        searchBox.setBackground(NebulaSettingsStyle.searchBackground(context));
        LinearLayout.LayoutParams searchBoxParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        searchBoxParams.topMargin = AndroidUtilities.dp(12);
        content.addView(searchBox, searchBoxParams);

        search = new android.widget.EditText(context);
        search.setSingleLine(true);
        search.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        search.setHint(NebulaText.text("Поиск настроек", "Search settings"));
        search.setContentDescription(NebulaText.text("Поиск настроек", "Search settings"));
        search.setTextColor(theme.onSurface());
        search.setHintTextColor(theme.onSurfaceVariant());
        search.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
        search.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        search.setBackground(null);
        search.setCompoundDrawablesWithIntrinsicBounds(R.drawable.msg_search, 0, 0, 0);
        search.setCompoundDrawablePadding(AndroidUtilities.dp(10));
        Drawable searchIcon = search.getCompoundDrawables()[0];
        if (searchIcon != null) {
            searchIcon.mutate().setColorFilter(theme.primary(), PorterDuff.Mode.SRC_IN);
        }
        search.setPadding(AndroidUtilities.dp(16), AndroidUtilities.dp(12), AndroidUtilities.dp(44), AndroidUtilities.dp(12));
        searchBox.addView(search, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        searchClear = new ImageView(context);
        searchClear.setImageResource(R.drawable.ic_close_white);
        searchClear.setColorFilter(theme.onSurfaceVariant(), PorterDuff.Mode.SRC_IN);
        searchClear.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        searchClear.setPadding(AndroidUtilities.dp(8), AndroidUtilities.dp(8), AndroidUtilities.dp(8), AndroidUtilities.dp(8));
        searchClear.setVisibility(View.GONE);
        searchClear.setContentDescription(NebulaText.text("Очистить поиск", "Clear search"));
        searchClear.setOnClickListener(v -> {
            search.setText("");
            AndroidUtilities.hideKeyboard(search);
        });
        FrameLayout.LayoutParams clearParams = new FrameLayout.LayoutParams(
                AndroidUtilities.dp(36), AndroidUtilities.dp(36), Gravity.CENTER_VERTICAL | Gravity.END);
        clearParams.setMarginEnd(AndroidUtilities.dp(6));
        searchBox.addView(searchClear, clearParams);

        searchResults = new LinearLayout(context);
        searchResults.setOrientation(LinearLayout.VERTICAL);
        searchResults.setVisibility(View.GONE);
        content.addView(searchResults, new LinearLayout.LayoutParams(-1, -2));

        sections = new LinearLayout(context);
        sections.setOrientation(LinearLayout.VERTICAL);
        content.addView(sections, new LinearLayout.LayoutParams(-1, -2));

        search.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (searchClear != null) {
                    searchClear.setVisibility(s.length() > 0 ? View.VISIBLE : View.GONE);
                }
                scheduleSearch(context, s.toString());
            }
            @Override public void afterTextChanged(android.text.Editable s) { }
        });
        buildSections(context);
    }

    /** Compact identity banner echoing the installed launcher icon and active theme. */
    private View buildBanner(Context context, NebulaTheme theme) {
        LinearLayout banner = new LinearLayout(context);
        banner.setOrientation(LinearLayout.HORIZONTAL);
        banner.setGravity(Gravity.CENTER_VERTICAL);
        banner.setPadding(AndroidUtilities.dp(14), AndroidUtilities.dp(14),
                AndroidUtilities.dp(14), AndroidUtilities.dp(14));
        banner.setBackground(NebulaSettingsStyle.bannerBackground(context));
        banner.setClipToOutline(true);
        banner.setOnClickListener(v -> presentFragment(new NebulaAboutFragment()));

        LauncherIconController.LauncherIcon currentIcon = NebulaBrandPalette.current();
        NebulaIconArt art = new NebulaIconArt(context);
        art.setIcon(currentIcon);
        art.setElevation(AndroidUtilities.dp(4));
        art.setContentDescription(NebulaText.text("Иконка приложения", "App icon"));
        art.setOnClickListener(v -> presentFragment(new NebulaIconPickerFragment()));
        LinearLayout.LayoutParams artParams = new LinearLayout.LayoutParams(
                AndroidUtilities.dp(50), AndroidUtilities.dp(50));
        artParams.setMarginEnd(AndroidUtilities.dp(14));
        banner.addView(art, artParams);

        LinearLayout info = new LinearLayout(context);
        info.setOrientation(LinearLayout.VERTICAL);

        TextView title = new TextView(context);
        title.setText("NebulaGram");
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        title.setTypeface(AndroidUtilities.bold());
        title.setTextColor(theme.onSurface());
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        info.addView(title, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout meta = new LinearLayout(context);
        meta.setOrientation(LinearLayout.HORIZONTAL);
        meta.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams metaParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        metaParams.topMargin = AndroidUtilities.dp(4);

        TextView versionChip = new TextView(context);
        versionChip.setText(NebulaAboutFragment.versionName(context));
        versionChip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        versionChip.setTypeface(AndroidUtilities.bold());
        versionChip.setTextColor(theme.primary());
        versionChip.setSingleLine(true);
        versionChip.setPadding(AndroidUtilities.dp(8), AndroidUtilities.dp(2),
                AndroidUtilities.dp(8), AndroidUtilities.dp(2));
        versionChip.setBackground(NebulaSettingsStyle.chipBackground(context));
        meta.addView(versionChip, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView tgVersion = new TextView(context);
        tgVersion.setText("TG " + BuildVars.BUILD_VERSION_STRING);
        tgVersion.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tgVersion.setTextColor(theme.onSurfaceVariant());
        tgVersion.setSingleLine(true);
        LinearLayout.LayoutParams tgParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tgParams.setMarginStart(AndroidUtilities.dp(8));
        meta.addView(tgVersion, tgParams);

        info.addView(meta, metaParams);
        banner.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        ImageView chevron = new ImageView(context);
        chevron.setImageResource(R.drawable.msg_arrowright);
        chevron.setColorFilter(theme.onSurfaceVariant(), PorterDuff.Mode.SRC_IN);
        chevron.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        banner.addView(chevron, new LinearLayout.LayoutParams(
                AndroidUtilities.dp(22), AndroidUtilities.dp(22)));

        return banner;
    }

    private void scheduleSearch(Context context, String query) {
        if (pendingSearch != null) AndroidUtilities.cancelRunOnUIThread(pendingSearch);
        pendingSearch = () -> { pendingSearch = null; showSearch(context, query); };
        AndroidUtilities.runOnUIThread(pendingSearch, query.trim().length() < 2 ? 0 : 120);
    }

    @Override public void onFragmentDestroy() {
        if (pendingSearch != null) AndroidUtilities.cancelRunOnUIThread(pendingSearch);
        pendingSearch = null;
        super.onFragmentDestroy();
    }

    private void showSearch(Context context, String query) {
        String normalized = query.trim().toLowerCase(java.util.Locale.ROOT);
        if (normalized.equals(displayedQuery)) return;
        displayedQuery = normalized;
        boolean searching = query.trim().length() >= 2;
        sections.setVisibility(searching ? View.GONE : View.VISIBLE);
        searchResults.setVisibility(searching ? View.VISIBLE : View.GONE);
        searchResults.removeAllViews();
        if (!searching) return;
        java.util.ArrayList<NebulaSettingsSearch.Entry> matches = NebulaSettingsSearch.match(query);
        searchResults.addView(NebulaCard.header(context, matches.isEmpty()
                ? NebulaText.text("Ничего не найдено", "No settings found")
                : NebulaText.text("Результаты поиска", "Search results")));
        NebulaCard results = new NebulaCard(context);
        for (NebulaSettingsSearch.Entry entry : matches) {
            results.add(new NebulaRow(context).icon(entry.icon).title(entry.title)
                    .subtitle(entry.info, false).trailing(NebulaRow.TRAIL_CHEVRON)
                    .withClick(v -> { AndroidUtilities.hideKeyboard(search); entry.open(this); }));
        }
        if (!matches.isEmpty()) searchResults.addView(results, cardParams());
    }

    private void buildSections(Context context) {
        sections.addView(NebulaCard.header(context, NebulaText.text("Подключение", "Connection")));
        NebulaCard connection = new NebulaCard(context);
        connection.add(new NebulaRow(context).artwork(R.drawable.nebula_set_link)
                .title("NebulaLink")
                .subtitle(NebulaText.text("Серверы и подписка", "Servers and subscription"), false)
                .trailing(NebulaRow.TRAIL_CHEVRON)
                .withClick(v -> presentFragment(new NebulaMenuFragment())));
        sections.addView(connection, cardParams());

        // Каждая группа отвечает на один вопрос: как выглядит, что умеет,
        // чьё это и кто мы. Раньше всё шло одним списком вперемешку.
        sections.addView(NebulaCard.header(context, NebulaText.text("Интерфейс", "Interface")));
        NebulaCard look = new NebulaCard(context);
        look.add(hub(context, R.drawable.nebula_set_appearance, "Внешний вид", "Appearance",
                "Тема, стекло, иконки и анимации", "Theme, glass, icons and motion", NebulaSettingsHubFragment.APPEARANCE));
        look.add(hub(context, R.drawable.nebula_set_chats, "Чаты", "Chats",
                "Шапка, пузыри, поле ввода и меню сообщений", "Header, bubbles, composer and message menu", NebulaSettingsHubFragment.CHATS));
        look.add(hub(context, R.drawable.nebula_set_navigation, "Навигация", "Navigation",
                "Нижняя панель и папки", "Bottom bar and folders", NebulaSettingsHubFragment.NAVIGATION));
        sections.addView(look, cardParams());

        sections.addView(NebulaCard.header(context, NebulaText.text("Функции", "Features")));
        NebulaCard features = new NebulaCard(context);
        features.add(hub(context, R.drawable.nebula_set_ai, "ИИ и перевод", "AI and translation",
                "Ассистент, локальные модели, перевод и голоса", "Assistant, local models, translation and voices", NebulaSettingsHubFragment.TOOLS));
        features.add(new NebulaRow(context).artwork(R.drawable.nebula_set_bots).title(NebulaText.text("Мои боты", "My bots"))
                .subtitle(NebulaText.text("Профиль, переводы и управление", "Profiles, translations and management"), false)
                .trailing(NebulaRow.TRAIL_CHEVRON).withClick(v -> presentFragment(new NebulaBotsFragment(currentAccount))));
        features.add(new NebulaRow(context).artwork(R.drawable.nebula_set_stories).title(NebulaText.text("Отложенные истории", "Scheduled stories"))
                .subtitle(NebulaText.text("Публикует телефон в выбранное время", "Published by this phone at the chosen time"), false)
                .trailing(NebulaRow.TRAIL_CHEVRON).withClick(v -> presentFragment(new NebulaScheduledStoriesFragment())));
        sections.addView(features, cardParams());

        sections.addView(NebulaCard.header(context, NebulaText.text("Аккаунты и безопасность", "Accounts and security")));
        NebulaCard security = new NebulaCard(context);
        accountsRow = new NebulaRow(context).artwork(R.drawable.nebula_set_accounts).title(NebulaText.text("Аккаунты", "Accounts"))
                .subtitle(accountSummary(), false).trailing(NebulaRow.TRAIL_CHEVRON)
                .withClick(v -> presentFragment(new NebulaAccountsFragment()));
        security.add(accountsRow);
        security.add(hub(context, R.drawable.nebula_set_privacy, "Конфиденциальность", "Privacy",
                "Удалённые сообщения, пароли чатов и защита", "Deleted messages, chat passwords and protection", NebulaSettingsHubFragment.PRIVACY));
        security.add(hub(context, R.drawable.nebula_set_general, "Основные", "General",
                "Поведение приложения и копия настроек", "App behavior and settings backup", NebulaSettingsHubFragment.GENERAL));
        sections.addView(security, cardParams());

        sections.addView(NebulaCard.header(context, "NebulaGram"));
        NebulaCard about = new NebulaCard(context);
        about.add(new NebulaRow(context).artwork(R.drawable.nebula_set_about).title(NebulaText.text("О приложении", "About"))
                .subtitle(NebulaText.text("Версия, обновления, значки и поддержка", "Version, updates, badges and support"), false)
                .trailing(NebulaRow.TRAIL_CHEVRON).withClick(v -> presentFragment(new NebulaAboutFragment())));

        // Здесь только то, что существует. Канал у проекта один; бета-канал,
        // форум и аккаунт разработчика появятся, когда появятся сами, а не
        // ссылками в никуда.
        about.add(new NebulaRow(context).artwork(R.drawable.nebula_set_channel)
                .title(NebulaText.text("Канал", "Channel"))
                .subtitle("@ngram_official", true).trailing(NebulaRow.TRAIL_CHEVRON)
                .withClick(v -> org.telegram.messenger.browser.Browser.openUrl(
                        context, "https://t.me/ngram_official")));
        sections.addView(about, cardParams());
    }

    private String accountSummary() {
        return org.telegram.messenger.UserConfig.getActivatedAccountsCount()
                + NebulaText.text(" · поиск и переключение", " · search and switch");
    }

    private NebulaRow hub(Context context, int artwork, String titleRu, String titleEn,
                          String detailRu, String detailEn, int category) {
        return new NebulaRow(context).artwork(artwork).title(NebulaText.text(titleRu, titleEn))
                .subtitle(NebulaText.text(detailRu, detailEn), false)
                .trailing(NebulaRow.TRAIL_CHEVRON)
                .withClick(v -> {
                    if (category == NebulaSettingsHubFragment.GENERAL) {
                        presentFragment(new NebulaSectionFragment(NebulaSectionFragment.SECTION_GENERAL));
                    } else if (category == NebulaSettingsHubFragment.APPEARANCE) {
                        presentFragment(new NebulaSectionFragment(NebulaSectionFragment.SECTION_APPEARANCE));
                    } else if (category == NebulaSettingsHubFragment.CHATS) {
                        presentFragment(new NebulaSettingsHubFragment(NebulaSettingsHubFragment.CHATS));
                    } else if (category == NebulaSettingsHubFragment.NAVIGATION) {
                        presentFragment(new NebulaSettingsHubFragment(NebulaSettingsHubFragment.NAVIGATION));
                    } else if (category == NebulaSettingsHubFragment.PRIVACY) {
                        presentFragment(new NebulaPrivacyFragment());
                    } else {
                        presentFragment(new NebulaSettingsHubFragment(category));
                    }
                });
    }

    @Override
    public void onResume() {
        super.onResume();
        if (root == null) return;
        if (accountsRow != null) accountsRow.subtitle(accountSummary(), false);
        Context context = root.getContext();
        long nextSignature = NebulaSettingsStyle.signature(context);
        if (styleSignature == nextSignature) return;
        styleSignature = nextSignature;
        NebulaTheme theme = NebulaTheme.of(context);
        NebulaSettingsStyle.applyPageBackground(root);
        if (fragmentView != null) NebulaSettingsStyle.applyPageBackground(fragmentView);
        if (!NebulaProfileGlass.supported()) {
            actionBar.setBackgroundColor(NebulaSettingsStyle.topPageColor(context));
        }
        actionBar.setTitleColor(theme.onSurface());
        actionBar.setItemsColor(theme.onSurface(), false);
        build(context);
    }

    private NebulaRow section(Context context, int icon, int title, int subtitle, int id) {
        return new NebulaRow(context)
                .icon(icon)
                .title(LocaleController.getString(title))
                .subtitle(sectionSubtitle(id, subtitle), false)
                .trailing(NebulaRow.TRAIL_CHEVRON)
                .withClick(v -> presentFragment(new NebulaSectionFragment(id)));
    }

    private CharSequence sectionSubtitle(int id, int fallback) {
        switch (id) {
            case NebulaSectionFragment.SECTION_GENERAL:
                return NebulaText.text("Поведение приложения", "App behavior");
            case NebulaSectionFragment.SECTION_APPEARANCE:
                return NebulaText.text("Цвета, стекло и анимации", "Colors, glass and motion");
            case NebulaSectionFragment.SECTION_TABS:
                return NebulaText.text("Нижняя панель", "Bottom bar");
            case NebulaSectionFragment.SECTION_FOLDERS:
                return NebulaText.text("Вкладки и названия", "Tabs and titles");
            case NebulaSectionFragment.SECTION_CHATS:
                return NebulaText.text("Список и шапка", "List and header");
            case NebulaSectionFragment.SECTION_MESSAGES:
                return NebulaText.text("Меню и ответы", "Menus and replies");
            case NebulaSectionFragment.SECTION_PROFILE:
                return NebulaText.text("Обложка и действия", "Cover and actions");
            case NebulaSectionFragment.SECTION_ABOUT:
                return NebulaText.text("Версия и исходный код", "Version and source");
            default:
                return LocaleController.getString(fallback);
        }
    }

    private LinearLayout.LayoutParams cardParams() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = AndroidUtilities.dp(6);
        return params;
    }

    @Override
    public boolean isLightStatusBar() {
        return !NebulaTheme.of(getContext()).isDark();
    }

    @Override
    public int getNavigationBarColor() {
        return NebulaSettingsStyle.bottomPageColor(getContext());
    }
}
