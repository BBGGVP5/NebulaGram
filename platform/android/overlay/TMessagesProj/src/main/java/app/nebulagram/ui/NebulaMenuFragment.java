package app.nebulagram.ui;

import android.content.Context;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.Components.EditTextBoldCursor;

import app.nebulagram.nebulalink.NebulaLink;

/**
 * Renders a NebulaLink screen from the schema the Go core returns.
 *
 * <p>There is no list of settings in this file. {@code menu.get} describes every
 * screen — its sections, rows, widget kinds, options and commands — and this
 * class turns that description into Material 3 views. A new option is therefore
 * added once, in Go, and appears on Android, iOS and desktop at the same time;
 * the core's own test refuses a row whose command does not exist, so a dead row
 * cannot reach a screen.
 */
public class NebulaMenuFragment extends BaseFragment {

    public static final String SCREEN_HOME = "nebulalink.home";
    public static final String SCREEN_ADVANCED = "nebulalink.advanced";

    private final String screenId;

    private JSONObject screen;
    private JSONObject settings;
    private LinearLayout content;
    private NebulaConnectionCard connectionCard;
    /** Текст ошибки последней загрузки схемы; null — всё в порядке. */
    private String failure;
    private boolean loading;

    public NebulaMenuFragment() {
        this(SCREEN_HOME);
    }

    public NebulaMenuFragment(String screenId) {
        this.screenId = screenId;
    }

    @Override
    public boolean onFragmentCreate() {
        load();
        return super.onFragmentCreate();
    }

    /**
     * Pulls the schema and the current values, then draws.
     *
     * <p>Неудачу видно на экране. Раньше отказ {@code menu.get} просто выходил
     * из обработчика: экран оставался пустым чёрным полем под своим
     * заголовком, без единой строки и без способа повторить — а повторной
     * загрузки не было даже при возврате на экран.
     */
    private void load() {
        if (loading) {
            return;
        }
        loading = true;
        NebulaLink.call("menu.get", null, menuResult -> {
            if (!menuResult.ok) {
                loading = false;
                failed(menuResult.error);
                return;
            }
            screen = findScreen(menuResult.array);
            if (screen == null) {
                loading = false;
                failed(LocaleController.getString(R.string.NebulaLinkNoScreen));
                return;
            }
            NebulaLink.call("settings.get", null, settingsResult -> {
                loading = false;
                if (settingsResult.ok) {
                    settings = settingsResult.data;
                    failure = null;
                } else {
                    failure = settingsResult.error;
                }
                rebuild();
            });
        });
    }

    private void failed(String message) {
        failure = message == null || message.isEmpty()
                ? LocaleController.getString(R.string.NebulaLinkUnavailable) : message;
        rebuild();
    }

    @Override
    public void onResume() {
        super.onResume();
        // Ядро могло подняться уже после того, как экран сдался.
        if (screen == null) {
            load();
        } else if (connectionCard != null) {
            connectionCard.refresh();
        }
    }

    private JSONObject findScreen(JSONArray screens) {
        if (screens == null) {
            return null;
        }
        for (int i = 0; i < screens.length(); i++) {
            JSONObject candidate = screens.optJSONObject(i);
            if (candidate != null && screenId.equals(candidate.optString("id"))) {
                return candidate;
            }
        }
        return null;
    }

    @Override
    public View createView(Context context) {
        NebulaTheme theme = NebulaTheme.of(context);

        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setAllowOverlayTitle(true);
        actionBar.setTitle(LocaleController.getString(R.string.NebulaLinkName));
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

        FrameLayout root = new FrameLayout(context);
        NebulaSettingsStyle.applyPageBackground(root);

        ScrollView scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        root.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(AndroidUtilities.dp(16), AndroidUtilities.dp(12),
                AndroidUtilities.dp(16), AndroidUtilities.dp(28));
        scroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        if (SCREEN_HOME.equals(screenId)) content.addView(new NebulaSettingsHero(context, "🛡️", "NebulaLink",
                NebulaText.text("Защищённый туннель, серверы и подписки.", "Encrypted tunnel, servers and subscriptions.")));

        rebuild();
        return fragmentView = NebulaSettingsLayout.wrap(context, actionBar, root, SCREEN_ADVANCED.equals(screenId) ? -14 : -100);
    }

    @Override
    public boolean isLightStatusBar() {
        return !NebulaTheme.of(getContext()).isDark();
    }

    @Override
    public int getNavigationBarColor() {
        return NebulaSettingsStyle.bottomPageColor(getContext());
    }

    /** Draws the screen from scratch; cheap enough to call after every change. */
    private void rebuild() {
        if (content == null) {
            return;
        }
        Context context = content.getContext();
        // Retain the attached introduction: a settings/schema response must not
        // destroy its decoder or restart the animation while the page is visible.
        int keep = SCREEN_HOME.equals(screenId) ? 1 : 0;
        while (content.getChildCount() > keep) content.removeViewAt(content.getChildCount() - 1);
        if (SCREEN_ADVANCED.equals(screenId)) NebulaLinkShortcut.addSettings(content);
        if (screen == null) {
            content.addView(unavailable(context));
            return;
        }
        actionBar.setTitle(localized(screen.optString("title_key"), screen.optString("title")));

        JSONArray sections = screen.optJSONArray("sections");
        if (sections == null) {
            return;
        }
        boolean quickActionsAdded = false;
        for (int s = 0; s < sections.length(); s++) {
            JSONObject section = sections.optJSONObject(s);
            if (section == null) {
                continue;
            }
            String header = localized(section.optString("title_key"), section.optString("title"));
            if (SCREEN_HOME.equals(screenId) && (header == null || header.isEmpty())) {
                header = s == 0 ? NebulaText.text("Сервер", "Server")
                        : NebulaText.text("Управление и сервис", "Management and service");
            }

            NebulaCard card = new NebulaCard(context);
            boolean hasSectionTitle = false;
            JSONArray rows = section.optJSONArray("rows");
            for (int r = 0; rows != null && r < rows.length(); r++) {
                View view = buildRow(context, rows.optJSONObject(r));
                if (view == null) continue;
                if (view instanceof NebulaConnectionCard) {
                    // Render the connection hero as its own standalone card — never double-nested inside NebulaCard.
                    LinearLayout.LayoutParams heroParams = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    heroParams.topMargin = AndroidUtilities.dp(4);
                    heroParams.bottomMargin = AndroidUtilities.dp(12);
                    content.addView(view, heroParams);
                    if (SCREEN_HOME.equals(screenId) && !quickActionsAdded) {
                        quickActionsAdded = true;
                        content.addView(buildQuickActions(context), quickActionsParams());
                    }
                    continue;
                }
                if (!hasSectionTitle && header != null && header.length() > 0) {
                    card.sectionTitle(header);
                    hasSectionTitle = true;
                }
                card.add(view);
            }
            if (!card.isEmpty()) {
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                params.topMargin = NebulaShape.gap(10);
                params.bottomMargin = AndroidUtilities.dp(4);
                content.addView(card, params);
            }
        }
    }

    private LinearLayout.LayoutParams quickActionsParams() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = AndroidUtilities.dp(4);
        return params;
    }

    /** 3-tile quick action strip directly under the connection hero on NebulaLink home. */
    private View buildQuickActions(Context context) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.addView(quickTile(context, R.drawable.msg_language,
                NebulaText.text("Серверы", "Servers"),
                v -> presentFragment(new NebulaServersFragment())), quickTileParams(false));
        row.addView(quickTile(context, R.drawable.files_folder,
                NebulaText.text("Подписки", "Subscriptions"),
                v -> presentFragment(new NebulaSubscriptionsFragment())), quickTileParams(true));
        row.addView(quickTile(context, R.drawable.msg_copy,
                NebulaText.text("Из буфера", "Paste link"),
                v -> {
                    String pasted = NebulaLinkClipboard.read(context);
                    if (pasted.isEmpty()) report(NebulaLinkClipboard.empty());
                    else askAndRun(context, NebulaText.text("Добавить из буфера", "Import from clipboard"),
                            "onboarding.import", "input", pasted);
                }), quickTileParams(true));
        return row;
    }

    private LinearLayout.LayoutParams quickTileParams(boolean marginStart) {
        // Keep all three tiles as tall as the longest localized two-line label.
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        if (marginStart) params.setMarginStart(AndroidUtilities.dp(8));
        return params;
    }

    private View quickTile(Context context, int iconRes, String title, View.OnClickListener click) {
        NebulaTheme theme = NebulaTheme.of(context);
        LinearLayout tile = new LinearLayout(context);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER_HORIZONTAL);
        tile.setPadding(AndroidUtilities.dp(8), AndroidUtilities.dp(14),
                AndroidUtilities.dp(8), AndroidUtilities.dp(12));
        tile.setBackground(NebulaSettingsStyle.cardBackgroundPx(context, NebulaShape.radius(18)));
        tile.setForeground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(NebulaTheme.stateLayer(theme.primary(), 0.12f)), null, null));
        tile.setClipToOutline(true);
        tile.setOnClickListener(click);

        android.widget.ImageView icon = new android.widget.ImageView(context);
        icon.setScaleType(android.widget.ImageView.ScaleType.CENTER_INSIDE);
        icon.setImageResource(NebulaSettingsIcons.resource(iconRes));
        NebulaSettingsStyle.styleRowIcon(icon, iconRes);
        tile.addView(icon, new LinearLayout.LayoutParams(AndroidUtilities.dp(36), AndroidUtilities.dp(36)));

        TextView label = new TextView(context);
        label.setText(title);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        label.setTypeface(AndroidUtilities.bold());
        label.setTextColor(theme.onSurface());
        label.setMaxLines(2);
        label.setEllipsize(android.text.TextUtils.TruncateAt.END);
        label.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = AndroidUtilities.dp(8);
        tile.addView(label, lp);
        return tile;
    }

    /** Экран не загрузился: объясняем и даём повторить, а не молчим. */
    private View unavailable(Context context) {
        NebulaCard card = new NebulaCard(context);
        TextView message = new TextView(context);
        message.setText(loading
                ? LocaleController.getString(R.string.NebulaLinkLoading)
                : failure == null ? LocaleController.getString(R.string.NebulaLinkUnavailable) : failure);
        message.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
        message.setTextColor(NebulaTheme.of(context).onSurfaceVariant());
        message.setGravity(Gravity.CENTER);
        message.setPadding(AndroidUtilities.dp(20), AndroidUtilities.dp(22),
                AndroidUtilities.dp(20), loading ? AndroidUtilities.dp(22) : AndroidUtilities.dp(6));
        card.add(message);
        if (!loading) {
            card.add(new NebulaRow(context).icon(R.drawable.msg_retry)
                    .title(LocaleController.getString(R.string.NebulaLinkRetry))
                    .withClick(v -> { failure = null; rebuild(); load(); }));
        }
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = AndroidUtilities.dp(6);
        card.setLayoutParams(params);
        return card;
    }

    private View buildRow(Context context, JSONObject row) {
        if (row == null) {
            return null;
        }
        String type = row.optString("type");
        String key = row.optString("key");
        String title = localized(row.optString("title_key"), row.optString("title"));
        String hint = localized(row.optString("subtitle_key"), row.optString("subtitle"));

        // A capability the platform does not have hides its row: VPN mode is
        // the current example, since proxy mode is what a sideloaded build gets.
        String requires = row.optString("visible_if");
        if ("vpn_supported".equals(requires)) {
            return null;
        }

        int rowIcon = iconFor(row.optString("icon"));
        if (SCREEN_HOME.equals(screenId)) {
            if ("source".equals(key)) rowIcon = R.drawable.msg_link2;
            else if ("guard".equals(key)) rowIcon = R.drawable.msg_fave;
        }
        NebulaRow view = new NebulaRow(context).icon(rowIcon).title(title);

        switch (type) {
            case "nav":
                view.subtitle(hint, false).trailing(NebulaRow.TRAIL_CHEVRON);
                String target = row.optString("screen");
                // Список правил не ложится в схему строк — у маршрутизации свой экран.
                view.setOnClickListener(v -> presentFragment("nebulalink.routing".equals(target)
                        ? new NebulaRoutingFragment() : new NebulaMenuFragment(target)));
                break;

            case "switch":
                view.subtitle(hint, false).trailing(NebulaRow.TRAIL_SWITCH)
                        .checked(settings != null && settings.optBoolean(key));
                view.setOnClickListener(v -> {
                    boolean enabled = view.toggleChecked();
                    updateSetting(key, enabled);
                });
                break;

            case "select":
                view.subtitle(optionTitle(row, currentValue(key)), true)
                        .trailing(NebulaRow.TRAIL_CHEVRON);
                view.setOnClickListener(v -> showOptions(context, row, key, view));
                break;

            case "text":
            case "number":
                view.subtitle(displayValue(key, hint), true).trailing(NebulaRow.TRAIL_CHEVRON);
                view.setOnClickListener(v -> showEditor(context, row, key, "number".equals(type), view));
                break;

            case "action":
                view.subtitle(hint, false);
                if (row.optBoolean("destructive")) {
                    view.destructive();
                }
                String command = row.optString("command");
                if ("core.versions".equals(command)) {
                    view.trailing(NebulaRow.TRAIL_CHEVRON);
                    loadVersionsSummary(view);
                }
                view.setOnClickListener(v -> {
                    // Часть команд без данных бессмысленна: подписку и ключ
                    // сначала надо куда-то вставить. Раньше строка молча
                    // отправляла пустой запрос, и было непонятно, куда вводить.
                    if ("subscription.add".equals(command)) {
                        askAndRun(context, title, command, "url");
                    } else if ("server.addLink".equals(command)) {
                        askAndRun(context, title, command, "link");
                    } else if ("clipboard.import".equals(command)) {
                        String pasted = NebulaLinkClipboard.read(context);
                        if (pasted.isEmpty()) report(NebulaLinkClipboard.empty());
                        else askAndRun(context, NebulaText.text("Добавить из буфера", "Import from clipboard"), "onboarding.import", "input", pasted);
                    } else if ("calls.stats".equals(command)) {
                        // Клиентская команда: о звонках знает устройство, а не ядро.
                        showCallState(context);
                    } else if ("core.versions".equals(command)) {
                        showComponentVersions(context, title);
                    } else if ("log.export".equals(command)) {
                        exportDiagnostics(context, title);
                    } else {
                        runCommand(command, title);
                    }
                });
                break;

            case "card":
                return buildCard(context, key, title);

            case "info":
            default:
                view.subtitle(hint, false);
                if ("versions".equals(key)) {
                    view.trailing(NebulaRow.TRAIL_CHEVRON);
                    loadVersionsSummary(view);
                    view.setOnClickListener(v -> showComponentVersions(context, title));
                }
                break;
        }
        return view;
    }

    /**
     * The two big cards on the home screen. They are rows in the schema like
     * any other, but the state they show — a live tunnel — deserves more than
     * a line of text.
     */
    private View buildCard(Context context, String key, String title) {
        if ("connection".equals(key)) {
            connectionCard = new NebulaConnectionCard(context, this);
            return connectionCard;
        }
        NebulaRow row = new NebulaRow(context)
                .icon(R.drawable.msg_speed)
                .title(title)
                .trailing(NebulaRow.TRAIL_CHEVRON);
        if ("selected_server".equals(key) || "server_list".equals(key)) {
            row.subtitle(NebulaText.text("Выбор сервера и проверка отклика", "Choose a server and check latency"), false);
            row.setOnClickListener(v -> presentFragment(new NebulaServersFragment()));
            NebulaLink.call("tunnel.status", null, result -> {
                if (!result.ok || result.data == null) return;
                JSONObject server = result.data.optJSONObject("server");
                if (server == null) return;
                String name = NebulaLinkRow.serverLabel(server);
                if (name == null || name.isEmpty()) return;
                int latency = server.optInt("latency_ms");
                String label = NebulaLatency.isMeasured(latency, server.optLong("checked_at"))
                        ? name + " · " + NebulaLatency.format(latency, server.optString("latency_method"),
                                server.optLong("checked_at"), LocaleController.getString(R.string.NebulaMs), "", "")
                        : name;
                row.subtitle(label, "connected".equals(result.data.optString("state")));
            });
        }
        return row;
    }

    // --- values -------------------------------------------------------------

    private String currentValue(String key) {
        String value = settings == null ? "" : settings.optString(key, "");
        return "ping_type".equals(key) && value.isEmpty() ? "nimbo" : value;
    }

    private String displayValue(String key, String fallback) {
        String value = currentValue(key);
        return value.isEmpty() ? fallback : value;
    }

    /** Resolves the label of the option a select row currently holds. */
    private String optionTitle(JSONObject row, String value) {
        JSONArray options = row.optJSONArray("options");
        for (int i = 0; options != null && i < options.length(); i++) {
            JSONObject option = options.optJSONObject(i);
            if (option != null && value.equals(option.optString("value"))) {
                return localized(option.optString("title_key"), option.optString("title"));
            }
        }
        return value;
    }

    private void showOptions(Context context, JSONObject row, String key, NebulaRow view) {
        JSONArray options = row.optJSONArray("options");
        if (options == null || options.length() == 0) {
            return;
        }
        CharSequence[] labels = new CharSequence[options.length()];
        String[] values = new String[options.length()];
        for (int i = 0; i < options.length(); i++) {
            JSONObject option = options.optJSONObject(i);
            labels[i] = localized(option.optString("title_key"), option.optString("title"));
            values[i] = option.optString("value");
        }

        NebulaDialog.Builder builder = new NebulaDialog.Builder(context);
        builder.setTitle(localized(row.optString("title_key"), row.optString("title")));
        builder.setSelectedIndex(java.util.Arrays.asList(values).indexOf(currentValue(key)));
        builder.setItems(labels, (dialog, which) -> {
            updateSetting(key, values[which]);
            view.subtitle(labels[which], true);
        });
        showDialog(builder.create());
    }

    private void showEditor(Context context, JSONObject row, String key, boolean numeric, NebulaRow view) {
        NebulaTheme theme = NebulaTheme.of(context);

        EditTextBoldCursor input = new EditTextBoldCursor(context);
        input.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
        input.setTextColor(theme.onSurface());
        input.setHintTextColor(theme.onSurfaceVariant());
        input.setBackground(null);
        input.setSingleLine();
        input.setText(currentValue(key));
        input.setInputType(numeric
                ? InputType.TYPE_CLASS_NUMBER
                : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        input.setPadding(AndroidUtilities.dp(24), AndroidUtilities.dp(8),
                AndroidUtilities.dp(24), AndroidUtilities.dp(8));

        NebulaDialog.Builder builder = new NebulaDialog.Builder(context);
        builder.setTitle(localized(row.optString("title_key"), row.optString("title")));
        builder.setView(input);
        builder.setPositiveButton(LocaleController.getString(R.string.OK), (dialog, which) -> {
            String typed = input.getText().toString().trim();
            if (numeric) {
                try {
                    updateSetting(key, Integer.parseInt(typed));
                } catch (NumberFormatException ignored) {
                    return;
                }
            } else {
                updateSetting(key, typed);
            }
            view.subtitle(typed, true);
        });
        builder.setNegativeButton(LocaleController.getString(R.string.Cancel), null);
        showDialog(builder.create());
    }

    // --- core calls ---------------------------------------------------------

    private void updateSetting(String key, Object value) {
        JSONObject payload = new JSONObject();
        try {
            payload.put(key, value);
        } catch (JSONException e) {
            return;
        }
        // settings.set takes a partial object, so only the field that changed
        // travels; an older client can never blank a field it does not know.
        NebulaLink.call("settings.set", payload, result -> {
            if (result.ok) {
                settings = result.data;
            } else {
                report(result.error);
            }
        });
    }

    /**
     * Спрашивает строку и отправляет её команде. Одно поле на оба случая:
     * ядро само разбирает, подписка это, ключ или целый конфиг.
     */
    private void askAndRun(Context context, String title, String command, String field) {
        askAndRun(context, title, "subscription.add".equals(command) ? "onboarding.import" : command,
                "subscription.add".equals(command) ? "input" : field, "");
    }

    private void askAndRun(Context context, String title, String command, String field, String initial) {
        NebulaTheme theme = NebulaTheme.of(context);

        EditTextBoldCursor field_ = new EditTextBoldCursor(context);
        field_.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
        field_.setTextColor(theme.onSurface());
        field_.setHintTextColor(theme.onSurfaceVariant());
        field_.setHint(LocaleController.getString(R.string.NebulaConnectHint));
        field_.setBackground(null);
        field_.setSingleLine();
        field_.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        field_.setPadding(AndroidUtilities.dp(24), AndroidUtilities.dp(8),
                AndroidUtilities.dp(24), AndroidUtilities.dp(8));
        field_.setText(initial);
        field_.setSelection(field_.length());
        LinearLayout editor = new LinearLayout(context);
        editor.setOrientation(LinearLayout.VERTICAL);
        editor.addView(field_);
        NebulaButton paste = new NebulaButton(context, NebulaButton.STYLE_TEXT);
        paste.setText(NebulaLinkClipboard.title());
        paste.setOnClickListener(v -> {
            String value = NebulaLinkClipboard.read(context);
            if (value.isEmpty()) report(NebulaLinkClipboard.empty());
            else { field_.setText(value); field_.setSelection(field_.length()); }
        });
        editor.addView(paste);

        NebulaDialog.Builder builder = new NebulaDialog.Builder(context);
        builder.setTitle(title);
        builder.setView(editor);
        builder.setPositiveButton(LocaleController.getString(R.string.OK), (dialog, which) -> {
            String typed = field_.getText().toString().trim();
            if (typed.isEmpty()) {
                return;
            }
            JSONObject payload = new JSONObject();
            try {
                payload.put(field, typed);
            } catch (JSONException e) {
                return;
            }
            NebulaLink.call(command, payload, result -> {
                report(result.ok ? LocaleController.getString(R.string.NebulaDone) : result.error);
                if (result.ok) {
                    load();
                }
            });
        });
        builder.setNegativeButton(LocaleController.getString(R.string.Cancel), null);
        showDialog(builder.create());
    }

    /**
     * «Состояние звонков». Ядро сюда не ходит: маршрут и счётчики живут на
     * устройстве, и запрос {@code calls.stats} возвращал «unknown method».
     */
    private void showCallState(Context context) {
        NebulaDialog.Builder builder = new NebulaDialog.Builder(context);
        builder.setTitle(NebulaCallState.title());
        builder.setMessage(NebulaCallState.report());
        builder.setPositiveButton(LocaleController.getString(R.string.OK), null);
        showDialog(builder.create());
    }

    private void loadVersionsSummary(NebulaRow row) {
        NebulaLink.call("core.versions", null, result -> {
            if (!result.ok || result.data == null) return;
            String summary = formatVersionsSummary(result.data);
            if (!summary.isEmpty()) {
                row.subtitle(summary, false);
            }
        });
    }

    private void showComponentVersions(Context context, String title) {
        NebulaLink.call("core.versions", null, result -> {
            if (!result.ok || result.data == null) {
                report(result.error != null && !result.error.isEmpty()
                        ? result.error : LocaleController.getString(R.string.NebulaLinkUnavailable));
                return;
            }
            String details = formatVersionsReport(context, result.data);
            NebulaDialog.Builder builder = new NebulaDialog.Builder(context);
            builder.setTitle(title);
            builder.setMessage(details);
            builder.setPositiveButton(LocaleController.getString(R.string.OK), null);
            builder.setNeutralButton(LocaleController.getString(R.string.Copy), (d, w) -> {
                AndroidUtilities.addToClipboard(details);
                report(NebulaText.text("Скопировано в буфер обмена", "Copied to clipboard"));
            });
            showDialog(builder.create());
        });
    }

    private void exportDiagnostics(Context context, String title) {
        NebulaLink.call("core.versions", null, versions -> {
            NebulaLink.call("tunnel.status", null, status -> {
                StringBuilder out = new StringBuilder();
                out.append(formatVersionsReport(context, versions.ok ? versions.data : null));
                if (status.ok && status.data != null) {
                    out.append("\n\nNebulaLink: ").append(status.data.optString("state", "unknown"));
                }
                CharSequence calls = NebulaCallState.report();
                if (calls != null && calls.length() > 0) {
                    out.append("\n\n").append(calls);
                }
                String text = out.toString().trim();
                AndroidUtilities.addToClipboard(text);
                NebulaDialog.Builder builder = new NebulaDialog.Builder(context);
                builder.setTitle(title);
                builder.setMessage(text);
                builder.setPositiveButton(LocaleController.getString(R.string.OK), null);
                builder.setNeutralButton(LocaleController.getString(R.string.Copy), (d, w) -> {
                    AndroidUtilities.addToClipboard(text);
                    report(NebulaText.text("Журнал скопирован в буфер", "Diagnostics copied to clipboard"));
                });
                showDialog(builder.create());
            });
        });
    }

    private static String formatVersionsSummary(JSONObject data) {
        java.util.List<String> keys = sortedKeys(data);
        StringBuilder sb = new StringBuilder();
        for (String key : keys) {
            String value = data.optString(key, "").trim();
            if (value.isEmpty()) continue;
            if (sb.length() > 0) sb.append(" · ");
            sb.append(componentLabel(key)).append(' ').append(value);
        }
        return sb.toString();
    }

    private static String formatVersionsReport(Context context, JSONObject data) {
        StringBuilder sb = new StringBuilder();
        try {
            android.content.pm.PackageInfo info = context.getPackageManager()
                    .getPackageInfo(context.getPackageName(), 0);
            if (info != null && info.versionName != null && !info.versionName.isEmpty()) {
                sb.append("NebulaGram: ").append(info.versionName).append('\n');
            }
        } catch (Exception ignored) {
        }
        sb.append("Telegram: ").append(org.telegram.messenger.BuildVars.BUILD_VERSION_STRING);
        if (data != null) {
            for (String key : sortedKeys(data)) {
                String value = data.optString(key, "").trim();
                if (value.isEmpty()) continue;
                sb.append('\n').append(componentLabel(key)).append(": ").append(value);
            }
        }
        return sb.toString();
    }

    private static java.util.List<String> sortedKeys(JSONObject data) {
        java.util.ArrayList<String> keys = new java.util.ArrayList<>();
        if (data == null) return keys;
        java.util.Iterator<String> it = data.keys();
        while (it.hasNext()) keys.add(it.next());
        java.util.Collections.sort(keys, (a, b) -> {
            if ("nebulalink".equals(a)) return -1;
            if ("nebulalink".equals(b)) return 1;
            return a.compareToIgnoreCase(b);
        });
        return keys;
    }

    private static String componentLabel(String key) {
        if ("nebulalink".equalsIgnoreCase(key)) return "NebulaLink";
        if ("xray".equalsIgnoreCase(key)) return "Xray";
        if ("singbox".equalsIgnoreCase(key) || "sing-box".equalsIgnoreCase(key)) return "sing-box";
        if (key == null || key.isEmpty()) return "";
        return Character.toUpperCase(key.charAt(0)) + key.substring(1);
    }

    private void runCommand(String command, String title) {
        if (command == null || command.isEmpty()) {
            return;
        }
        NebulaLink.call(command, null, result -> {
            if (!result.ok) {
                report(result.error);
                return;
            }
            // Команда, ответившая адресом, — это ссылка, а не действие: открываем
            // её вместо того, чтобы отчитаться «Готово» и никуда не повести.
            String url = result.data == null ? "" : result.data.optString("url");
            if (!url.isEmpty() && getParentActivity() != null) {
                org.telegram.messenger.browser.Browser.openUrl(getParentActivity(), url);
                return;
            }
            report(LocaleController.getString(R.string.NebulaDone));
            load();
        });
    }

    private void report(String message) {
        if (getParentActivity() == null || message == null) {
            return;
        }
        Toast.makeText(getParentActivity(), message, Toast.LENGTH_SHORT).show();
    }

    // --- presentation helpers ----------------------------------------------

    /**
     * Looks up the translation for a schema key, falling back to the English
     * text the core supplies. A row therefore renders even before its string
     * has been translated, which keeps adding an option to one Go file.
     */
    private String localized(String key, String fallback) {
        // Таблица в коде, а не поиск ресурса по имени: сборка Telegram уносит
        // строки в бинарную локализацию и помечает исходные ресурсы
        // tools:discard, шринкер их удаляет, и getIdentifier возвращает ноль —
        // экран целиком откатывался на английский из схемы.
        return NebulaMenuStrings.text(key, fallback);
    }

    /** Maps the schema's platform-neutral icon names onto Telegram's assets. */
    private int iconFor(String name) {
        if (name == null) {
            return 0;
        }
        switch (name) {
            case "shield":
                return R.drawable.nebula_link_shield;
            case "lock":
                return R.drawable.msg_secret;
            case "globe":
                return R.drawable.msg_language;
            case "folder":
                return R.drawable.files_folder;
            case "settings":
                return R.drawable.msg_settings;
            case "gauge":
                return R.drawable.msg_speed;
            case "refresh":
                return R.drawable.msg_retry;
            case "download":
                return R.drawable.msg_download;
            case "edit":
                return R.drawable.msg_edit;
            case "paste":
                return R.drawable.msg_copy;
            case "trash":
                return R.drawable.delete;
            case "chart":
                return R.drawable.msg_stats;
            case "list":
                return R.drawable.msg_list;
            case "search":
                return R.drawable.msg_search;
            case "filter":
                return R.drawable.msg_customize;
            case "route":
                return R.drawable.msg_forward;
            case "key":
                return R.drawable.msg_reset;
            case "info":
            default:
                return R.drawable.msg_info;
        }
    }

    /** A plain line of text, used where a card has nothing to show yet. */
    static TextView placeholder(Context context, CharSequence text) {
        NebulaTheme theme = NebulaTheme.of(context);
        TextView view = new TextView(context);
        view.setText(text);
        view.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        view.setTextColor(theme.onSurfaceVariant());
        view.setGravity(Gravity.CENTER);
        view.setPadding(0, AndroidUtilities.dp(16), 0, AndroidUtilities.dp(16));
        return view;
    }
}
