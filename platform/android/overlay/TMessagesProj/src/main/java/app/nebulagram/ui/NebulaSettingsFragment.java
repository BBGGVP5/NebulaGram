package app.nebulagram.ui;

import android.content.Context;
import android.graphics.PorterDuff;
import android.graphics.drawable.Drawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;

/** Pinned search, live appearance shortcuts and the complete settings directory. */
public class NebulaSettingsFragment extends BaseFragment {

    private LinearLayout content, searchHeader;
    private ScrollView scroll;
    private NebulaSettingsShortcuts shortcuts;
    private int directoryOffset;
    private LinearLayout sections;
    private LinearLayout searchResults;
    private View searchChips;
    private android.widget.EditText search;
    private ImageView searchClear;
    private FrameLayout root;
    private long styleSignature;
    private final NebulaSettingsTransfer transfer = new NebulaSettingsTransfer();
    private org.telegram.ui.ActionBar.ActionBarMenuItem overflowMenu;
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
                if (id >= NebulaSettingsTransfer.EXPORT) { transfer.action(NebulaSettingsFragment.this, id); return; }
                if (id == -1) {
                    if (!clearSearch(true)) finishFragment();
                }
            }
        });

        overflowMenu = NebulaSettingsTransfer.menu(this);
        root = new FrameLayout(context);
        styleSignature = NebulaSettingsStyle.signature(context);
        NebulaSettingsStyle.applyPageBackground(root);

        LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        root.addView(column, new FrameLayout.LayoutParams(-1, -1));
        searchHeader = new LinearLayout(context);
        searchHeader.setOrientation(LinearLayout.VERTICAL);
        searchHeader.setPadding(AndroidUtilities.dp(14), AndroidUtilities.dp(6),
                AndroidUtilities.dp(14), AndroidUtilities.dp(6));
        column.addView(searchHeader, new LinearLayout.LayoutParams(-1, -2));
        scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setFillViewport(true);
        column.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(AndroidUtilities.dp(14), AndroidUtilities.dp(5),
                AndroidUtilities.dp(14), AndroidUtilities.dp(28));
        scroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        build(context);
        View wrapped = NebulaSettingsLayout.wrap(context, actionBar, root, -1);
        NebulaSettingsStyle.applyPageBackground(wrapped);
        return fragmentView = wrapped;
    }

    @Override public void onActivityResultFragment(int request, int result, android.content.Intent data) {
        if (!transfer.result(this, request, result, data)) super.onActivityResultFragment(request, result, data);
        else if (root != null) build(root.getContext());
    }

    private void build(Context context) {
        if (pendingSearch != null) AndroidUtilities.cancelRunOnUIThread(pendingSearch);
        final String restore = search == null ? "" : search.getText().toString();
        final int offset = scroll.getScrollY();
        searchHeader.removeAllViews();
        displayedQuery = null;
        content.removeAllViews();
        NebulaTheme theme = NebulaTheme.of(context);

        FrameLayout searchBox = new FrameLayout(context);
        NebulaWinter.Trim searchWinter = new NebulaWinter.Trim(searchBox);
        searchBox.setBackground(NebulaSettingsStyle.searchBackground(context, false));
        searchHeader.addView(searchBox, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        search = new android.widget.EditText(context) {
            @Override public boolean onTouchEvent(android.view.MotionEvent event) {
                searchWinter.touch(event);
                return super.onTouchEvent(event);
            }
        };
        searchWinter.bind(search);
        search.setSingleLine(true);
        search.setMinimumHeight(AndroidUtilities.dp(48));
        search.setOnEditorActionListener((v, action, event) -> {
            if (action != android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH) return false;
            AndroidUtilities.hideKeyboard(v);
            return true;
        });
        search.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        search.setHint(NebulaText.text("Поиск по настройкам", "Search settings"));
        search.setContentDescription(NebulaText.text("Поиск настроек", "Search settings"));
        search.setTextColor(theme.onSurface());
        search.setHintTextColor(theme.onSurfaceVariant());
        search.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
        search.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        search.setBackground(null);
        search.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.msg_search, 0, 0, 0);
        search.setCompoundDrawablePadding(AndroidUtilities.dp(10));
        Drawable searchIcon = search.getCompoundDrawablesRelative()[0];
        if (searchIcon != null) {
            searchIcon.mutate().setColorFilter(theme.onSurfaceVariant(), PorterDuff.Mode.SRC_IN);
        }
        search.setPaddingRelative(AndroidUtilities.dp(16), AndroidUtilities.dp(12), AndroidUtilities.dp(52), AndroidUtilities.dp(12));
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
            search.clearFocus();
            AndroidUtilities.hideKeyboard(search);
        });
        FrameLayout.LayoutParams clearParams = new FrameLayout.LayoutParams(
                AndroidUtilities.dp(44), AndroidUtilities.dp(44), Gravity.CENTER_VERTICAL | Gravity.END);
        clearParams.setMarginEnd(AndroidUtilities.dp(6));
        searchBox.addView(searchClear, clearParams);

        searchChips = buildSearchChips(context);
        searchChips.setVisibility(View.GONE);
        searchHeader.addView(searchChips, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        search.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) searchWinter.focus();
            searchBox.setBackground(NebulaSettingsStyle.searchBackground(context, hasFocus));
            Drawable icon = search.getCompoundDrawablesRelative()[0];
            if (icon != null) {
                icon.mutate().setColorFilter(hasFocus ? NebulaSettingsStyle.accent(context) : theme.onSurfaceVariant(),
                        PorterDuff.Mode.SRC_IN);
            }
            updateSearchChipsVisibility();
        });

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
                updateSearchChipsVisibility();
                scheduleSearch(context, s.toString());
            }
            @Override public void afterTextChanged(android.text.Editable s) { }
        });
        buildSections(context);
        if (!restore.isEmpty()) {
            search.setText(restore);
            search.setSelection(restore.length());
            showSearch(context, restore);
        }
        scroll.post(() -> scroll.scrollTo(0, offset));
    }

    private boolean clearSearch(boolean invoked) {
        if (search == null || (!search.hasFocus() && search.length() == 0)) return false;
        if (invoked) {
            search.setText("");
            search.clearFocus();
            AndroidUtilities.hideKeyboard(search);
        }
        return true;
    }

    @Override public boolean onBackPressed(boolean invoked) {
        return super.onBackPressed(invoked) && !clearSearch(invoked);
    }

    private View buildSearchChips(Context context) {
        NebulaTheme theme = NebulaTheme.of(context);
        android.widget.HorizontalScrollView scroller = new android.widget.HorizontalScrollView(context);
        scroller.setHorizontalScrollBarEnabled(false);
        scroller.setPadding(0, AndroidUtilities.dp(8), 0, AndroidUtilities.dp(2));
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        String[] suggestions = {
                NebulaText.text("Стекло", "Glass"),
                NebulaText.text("Иконки", "Icons"),
                NebulaText.text("Перевод", "Translate"),
                NebulaText.text("Папки", "Folders"),
                NebulaText.text("Аккаунты", "Accounts")
        };
        for (int i = 0; i < suggestions.length; i++) {
            final String term = suggestions[i];
            android.widget.TextView chip = new android.widget.TextView(context);
            chip.setText(term);
            chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            chip.setTypeface(AndroidUtilities.bold());
            chip.setTextColor(NebulaSettingsStyle.headerTextColor(context));
            chip.setPadding(AndroidUtilities.dp(13), AndroidUtilities.dp(7),
                    AndroidUtilities.dp(13), AndroidUtilities.dp(7));
            android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
            bg.setCornerRadius(AndroidUtilities.dp(16));
            bg.setColor(NebulaSettingsStyle.cardFillColor(context));
            int stroke = NebulaSettingsStyle.cardStrokeColor(context);
            if (android.graphics.Color.alpha(stroke) > 0) {
                bg.setStroke(Math.max(1, AndroidUtilities.dp(0.5f)), stroke);
            }
            chip.setBackground(bg);
            chip.setOnClickListener(v -> {
                search.setText(term);
                search.setSelection(term.length());
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) lp.setMarginStart(AndroidUtilities.dp(6));
            row.addView(chip, lp);
        }
        scroller.addView(row, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return scroller;
    }

    private void updateSearchChipsVisibility() {
        if (searchChips == null || search == null) return;
        boolean show = search.hasFocus() && search.getText().toString().trim().length() < 2;
        searchChips.setVisibility(show ? View.VISIBLE : View.GONE);
    }

    private void scheduleSearch(Context context, String query) {
        if (pendingSearch != null) AndroidUtilities.cancelRunOnUIThread(pendingSearch);
        pendingSearch = () -> { pendingSearch = null; showSearch(context, query); };
        AndroidUtilities.runOnUIThread(pendingSearch, query.trim().length() < 2 ? 0 : 90);
    }

    @Override public void onFragmentDestroy() {
        if (pendingSearch != null) AndroidUtilities.cancelRunOnUIThread(pendingSearch);
        pendingSearch = null;
        transfer.cancelExport();
        overflowMenu = null;
        super.onFragmentDestroy();
    }

    private void showSearch(Context context, String query) {
        String normalized = query.trim().toLowerCase(java.util.Locale.ROOT);
        if (normalized.equals(displayedQuery)) return;
        displayedQuery = normalized;
        boolean searching = query.trim().length() >= 2;
        boolean wasSearching = searchResults.getVisibility() == View.VISIBLE;
        if (searching && !wasSearching) directoryOffset = scroll.getScrollY();
        if (searching || wasSearching) {
            int target = searching ? 0 : directoryOffset;
            scroll.post(() -> scroll.scrollTo(0, target));
        }
        sections.setVisibility(searching ? View.GONE : View.VISIBLE);
        searchResults.setVisibility(searching ? View.VISIBLE : View.GONE);
        searchResults.removeAllViews();
        if (!searching) return;
        java.util.ArrayList<NebulaSettingsSearch.Entry> matches = NebulaSettingsSearch.match(query);
        NebulaCard results = new NebulaCard(context);
        if (matches.isEmpty()) {
            results.sectionTitle(NebulaText.text("Ничего не найдено", "No settings found"));
            android.widget.TextView hint = new android.widget.TextView(context);
            hint.setText(NebulaText.text(
                    "Попробуйте другое слово — например, «стекло», «папки» или «иконки».",
                    "Try another word such as glass, folders, or icons."));
            hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            hint.setTextColor(NebulaTheme.of(context).onSurfaceVariant());
            hint.setPadding(AndroidUtilities.dp(18), AndroidUtilities.dp(6),
                    AndroidUtilities.dp(18), AndroidUtilities.dp(16));
            results.add(hint);
        } else {
            results.sectionTitle(NebulaText.text("Найдено · ", "Results · ") + matches.size());
            for (NebulaSettingsSearch.Entry entry : matches) {
                results.add(new NebulaRow(context).icon(entry.icon).title(entry.title)
                        .subtitle(entry.info, false).settingsLandingSize()
                        .trailing(NebulaRow.TRAIL_CHEVRON)
                        .withClick(v -> {
                            AndroidUtilities.hideKeyboard(search);
                            if (entry.section == -1 && overflowMenu != null) {
                                // Import and export are actions of this page, not another settings page.
                                if (!overflowMenu.isSubMenuShowing()) overflowMenu.toggleSubMenu();
                            } else {
                                entry.open(this);
                            }
                        }));
            }
        }
        searchResults.addView(results, cardParams());
    }

    private void buildSections(Context context) {
        shortcuts = new NebulaSettingsShortcuts(context,
                () -> presentFragment(new NebulaIconPickerFragment()),
                () -> presentFragment(new NebulaSectionFragment(NebulaSectionFragment.SECTION_CHATS)),
                () -> presentFragment(new NebulaSectionFragment(NebulaSectionFragment.SECTION_TABS)));
        sections.addView(shortcuts, new LinearLayout.LayoutParams(-1, -2));
        NebulaCard main = new NebulaCard(context);
        sections.addView(NebulaCard.header(context, NebulaText.text("Подключение и аккаунт", "Connection and account")));
        main.add(new NebulaRow(context).icon(R.drawable.nebula_link_shield)
                .title("NebulaLink").subtitle(NebulaText.text("Серверы и подключение", "Servers and connection"), false)
                .settingsLandingSize().trailing(NebulaRow.TRAIL_CHEVRON)
                .withClick(v -> presentFragment(new NebulaMenuFragment())));
        main.add(hub(context, R.drawable.nebula_set_general, "Основные", "General",
                "Аккаунты, боты и истории", "Accounts, bots, stories and behavior", NebulaSettingsHubFragment.GENERAL));
        sections.addView(main, new LinearLayout.LayoutParams(-1, -2));

        sections.addView(NebulaCard.header(context, NebulaText.text("Интерфейс", "Interface")));
        main = new NebulaCard(context);
        main.add(hub(context, R.drawable.nebula_set_appearance, "Внешний вид", "Appearance",
                "Тема, стекло, иконки и анимации", "Theme, glass, icons and motion", NebulaSettingsHubFragment.APPEARANCE));
        main.add(hub(context, R.drawable.nebula_set_chats, "Чаты", "Chats",
                "Шапка, сообщения и поле ввода", "Header, bubbles, composer and message menu", NebulaSettingsHubFragment.CHATS));
        main.add(hub(context, R.drawable.nebula_set_navigation, "Навигация", "Navigation",
                "Нижняя панель и папки", "Bottom bar and folders", NebulaSettingsHubFragment.NAVIGATION));
        sections.addView(main, new LinearLayout.LayoutParams(-1, -2));

        sections.addView(NebulaCard.header(context, NebulaText.text("Медиа и помощники", "Media and assistants")));
        main = new NebulaCard(context);
        main.add(hub(context, R.drawable.msg_filled_data_music, "Медиа", "Media",
                "Плеер, камера и загрузки", "Player, downloads, camera and documents", NebulaSettingsHubFragment.MEDIA));
        main.add(hub(context, R.drawable.nebula_set_ai, "ИИ и перевод", "AI and translation",
                "Модели, перевод и озвучивание", "Assistant, local models, translation and voices", NebulaSettingsHubFragment.TOOLS));
        sections.addView(main, new LinearLayout.LayoutParams(-1, -2));

        sections.addView(NebulaCard.header(context, NebulaText.text("О NebulaGram", "About NebulaGram")));
        NebulaCard about = new NebulaCard(context);
        about.add(new NebulaRow(context).artwork(R.drawable.nebula_set_about).title(NebulaText.text("О приложении", "About"))
                .settingsLandingSize().trailing(NebulaRow.TRAIL_CHEVRON)
                .withClick(v -> presentFragment(new NebulaAboutFragment())));
        about.add(new NebulaRow(context).artwork(R.drawable.nebula_set_channel)
                .title(NebulaText.text("Канал", "Channel"))
                .subtitle("@ngram_official", true).settingsLandingSize()
                .withClick(v -> org.telegram.messenger.browser.Browser.openUrl(
                        context, "https://t.me/ngram_official")));
        sections.addView(about, new LinearLayout.LayoutParams(-1, -2));
    }

    private NebulaRow hub(Context context, int artwork, String titleRu, String titleEn,
                          String detailRu, String detailEn, int category) {
        NebulaRow row = new NebulaRow(context);
        if (category == NebulaSettingsHubFragment.MEDIA) row.icon(artwork);
        else row.artwork(artwork);
        row.subtitle(NebulaText.text(detailRu, detailEn), false);
        return row.title(NebulaText.text(titleRu, titleEn)).settingsLandingSize().trailing(NebulaRow.TRAIL_CHEVRON)
                .withClick(v -> {
                    if (category == NebulaSettingsHubFragment.GENERAL) {
                        presentFragment(new NebulaSectionFragment(NebulaSectionFragment.SECTION_GENERAL));
                    } else if (category == NebulaSettingsHubFragment.APPEARANCE) {
                        presentFragment(new NebulaSectionFragment(NebulaSectionFragment.SECTION_APPEARANCE));
                    } else if (category == NebulaSettingsHubFragment.CHATS) {
                        presentFragment(new NebulaSettingsHubFragment(NebulaSettingsHubFragment.CHATS));
                    } else if (category == NebulaSettingsHubFragment.NAVIGATION) {
                        presentFragment(new NebulaSettingsHubFragment(NebulaSettingsHubFragment.NAVIGATION));
                    } else {
                        presentFragment(new NebulaSettingsHubFragment(category));
                    }
                });
    }

    @Override
    public void onResume() {
        super.onResume();
        if (root == null) return;
        Context context = root.getContext();
        long nextSignature = NebulaSettingsStyle.signature(context);
        if (styleSignature == nextSignature) {
            if (shortcuts != null) shortcuts.refresh();
            return;
        }
        styleSignature = nextSignature;
        NebulaTheme theme = NebulaTheme.of(context);
        NebulaSettingsStyle.applyPageBackground(root);
        if (fragmentView != null) NebulaSettingsStyle.applyPageBackground(fragmentView);
        actionBar.setTitleColor(theme.onSurface());
        actionBar.setItemsColor(theme.onSurface(), false);
        if (overflowMenu != null) overflowMenu.setBackground(NebulaSettingsStyle.headerCircleBackground(context));
        if (actionBar.getBackButton() != null) actionBar.getBackButton().setBackground(NebulaSettingsStyle.headerCircleBackground(context));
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
        params.topMargin = NebulaShape.gap(12);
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
