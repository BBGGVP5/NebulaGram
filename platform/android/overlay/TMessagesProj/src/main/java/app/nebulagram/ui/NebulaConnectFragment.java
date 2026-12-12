package app.nebulagram.ui;

import android.content.Context;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.Components.EditTextBoldCursor;

import app.nebulagram.nebulalink.NebulaLink;

/** Optional connection before login; content and actions scroll together under IME. */
public class NebulaConnectFragment extends BaseFragment {
    /** Сколько серверов показывать на первом экране: остальное — в настройках. */
    private static final int VISIBLE_SERVERS = 100;

    private NebulaOrbitAuthView art;
    private boolean dark;
    private EditTextBoldCursor input;
    private NebulaButton connect;
    private NebulaButton another;
    private TextView status;
    private TextView title;
    private TextView subtitle;
    private LinearLayout field;
    private NebulaOrbitAuthView.EntryGlass inputGlass;
    private NebulaWinter.Trim winterInput;
    private boolean inputInvalid;
    private void markInput(boolean invalid) {
        inputInvalid = invalid;
        inputGlass.state(invalid, input.hasFocus());
    }
    private TextView hint;
    private LinearLayout servers;
    private boolean busy;
    private boolean destroyed;
    private boolean loginOpened;
    private int requestGeneration;
    /** Выбранный сервер и общее их число, пока экран в режиме выбора. */
    private String selected;
    private int total;

    @Override
    public View createView(Context context) {
        destroyed = false;
        busy = false;
        loginOpened = false;
        final int initialRequest = ++requestGeneration;
        NebulaTheme theme = NebulaTheme.of(context);
        actionBar.setAddToContainer(false);
        actionBar.setVisibility(View.GONE);
        NebulaOnboardingLayout root = new NebulaOnboardingLayout(context);

        dark = theme.isDark();
        art = new NebulaOrbitAuthView(context, false, dark);
        root.addView(art.backdrop(), 0, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        LinearLayout.LayoutParams badgeParams = NebulaIntroFragment.width();
        badgeParams.bottomMargin = NebulaLoginStyle.compact(10);
        root.content.addView(art, badgeParams);

        root.content.setGravity(Gravity.TOP);
        root.content.setPadding(0, NebulaLoginStyle.compact(4), 0, NebulaLoginStyle.compact(12));
        // Тот же вид, что у приветствия и шагов входа: всё по центру, без
        // надписи над заголовком. Что шаг необязательный, говорит подпись.
        title = NebulaIntroFragment.text(context, 28, NebulaOrbitAuthView.title(dark), true);
        title.setGravity(Gravity.CENTER_HORIZONTAL);
        title.setLetterSpacing(-0.035f);
        if (android.os.Build.VERSION.SDK_INT >= 28) title.setAccessibilityHeading(true);
        title.setText(NebulaIntroFragment.highlight(
                LocaleController.getString(R.string.NebulaAuthLinkTitle), "NebulaLink", NebulaOrbitAuthView.accent(dark)));
        root.content.addView(title, NebulaIntroFragment.width());
        subtitle = NebulaIntroFragment.text(context, 15, NebulaOrbitAuthView.copy(dark), false);
        subtitle.setGravity(Gravity.CENTER_HORIZONTAL);
        subtitle.setMaxLines(6);
        subtitle.setText(NebulaText.text("Добавьте свою подписку или ключ сервера. Через NebulaLink идёт только трафик мессенджера.",
                "Add your subscription or server key. NebulaLink only carries messenger traffic."));
        LinearLayout.LayoutParams subtitleParams = NebulaIntroFragment.width();
        subtitleParams.topMargin = AndroidUtilities.dp(8);
        root.content.addView(subtitle, subtitleParams);

        field = new LinearLayout(context);
        field.setOrientation(LinearLayout.VERTICAL);
        // Keep the label and paste control outside the optical edge of the editor.
        field.setPadding(0, AndroidUtilities.dp(4), 0, AndroidUtilities.dp(4));
        inputGlass = new NebulaOrbitAuthView.EntryGlass(dark);
        inputInvalid = false;
        TextView label = NebulaIntroFragment.text(context, 13, NebulaOrbitAuthView.accent(dark), true);
        label.setText(LocaleController.getString(R.string.NebulaAuthLinkField));
        label.setPadding(AndroidUtilities.dp(14), 0, AndroidUtilities.dp(14), AndroidUtilities.dp(7));
        field.addView(label, NebulaIntroFragment.width());

        input = new EditTextBoldCursor(context) {
            @Override public boolean onTouchEvent(android.view.MotionEvent event) {
                if (winterInput != null) winterInput.touch(event);
                return super.onTouchEvent(event);
            }
        };
        winterInput = new NebulaWinter.Trim(input);
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        input.setTextColor(NebulaOrbitAuthView.title(dark));
        input.setTextDirection(View.TEXT_DIRECTION_LTR);
        input.setOnFocusChangeListener((v, focused) -> {
            inputGlass.state(inputInvalid, focused);
            if (focused) winterInput.focus();
            if (focused) field.post(() -> {
                if (field.isAttachedToWindow() && input.hasFocus()) field.requestRectangleOnScreen(
                        new android.graphics.Rect(0, 0, field.getWidth(), field.getHeight()), true);
            });
        });
        input.setHintTextColor(NebulaOrbitAuthView.copy(dark));
        input.setCursorColor(NebulaOrbitAuthView.accent(dark));
        input.setHint(LocaleController.getString(R.string.NebulaAuthLinkHint));
        input.setContentDescription(LocaleController.getString(R.string.NebulaAuthLinkField));
        input.setSingleLine();
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        int imeFlags = EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_EXTRACT_UI;
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            imeFlags |= EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING;
            input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        }
        input.setImeOptions(imeFlags);
        input.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence value, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence value, int start, int before, int count) {}
            @Override public void afterTextChanged(android.text.Editable value) {
                if (status == null || busy || destroyed || loginOpened || field.getVisibility() != View.VISIBLE) return;
                if (status.getVisibility() == View.VISIBLE) {
                    status.setVisibility(View.GONE);
                    markInput(false);
                }
            }
        });
        input.setBackground(inputGlass);
        input.setPadding(AndroidUtilities.dp(17), AndroidUtilities.dp(13), AndroidUtilities.dp(17), AndroidUtilities.dp(13));
        input.setMinimumHeight(AndroidUtilities.dp(54));
        input.setOnEditorActionListener((view, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submit();
                return true;
            }
            return false;
        });
        field.addView(input, NebulaIntroFragment.width());
        NebulaButton clipboard = new NebulaButton(context, NebulaButton.STYLE_TEXT);
        clipboard.setTextColor(NebulaOrbitAuthView.accent(dark));
        clipboard.setBackground(NebulaOrbitAuthView.field(dark, false, false));
        clipboard.setGravity(Gravity.CENTER);
        clipboard.setText(NebulaText.text("Вставить из буфера", "Paste from clipboard"));
        clipboard.setOnClickListener(v -> {
            if (busy || destroyed || loginOpened) return;
            android.content.ClipboardManager manager = (android.content.ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
            android.content.ClipData clip = manager == null ? null : manager.getPrimaryClip();
            CharSequence value = clip != null && clip.getItemCount() > 0 ? clip.getItemAt(0).getText() : null;
            if (value == null || value.length() == 0) {
                fail(NebulaText.text("В буфере нет текста", "No text in clipboard"));
            } else if (value.length() > 1024 * 1024) {
                fail(NebulaText.text("Текст слишком большой. Вставьте ссылку на подписку", "Text is too large. Paste a subscription URL"));
            } else {
                input.setText(value);
                input.setSelection(input.length());
                status.setVisibility(View.GONE);
                markInput(false);
            }
        });
        LinearLayout.LayoutParams pasteParams = NebulaIntroFragment.width();
        pasteParams.topMargin = AndroidUtilities.dp(8);
        field.addView(clipboard, pasteParams);
        LinearLayout.LayoutParams fieldParams = NebulaIntroFragment.width();
        fieldParams.topMargin = NebulaLoginStyle.compact(18);
        root.content.addView(field, fieldParams);

        hint = NebulaIntroFragment.text(context, 12, NebulaOrbitAuthView.copy(dark), false);
        hint.setText(NebulaText.text("Поддерживаются VLESS, VMess, Trojan, Shadowsocks, Hysteria2 и TUIC",
                "Supports VLESS, VMess, Trojan, Shadowsocks, Hysteria2 and TUIC"));
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(AndroidUtilities.dp(6),0,AndroidUtilities.dp(6),0);
        LinearLayout.LayoutParams hintParams = NebulaIntroFragment.width();
        hintParams.topMargin = AndroidUtilities.dp(12);
        root.content.addView(hint, hintParams);

        // Список серверов подписки живёт на том же экране, а не на отдельном
        // шаге: индикатор прогресса рассчитан на четыре шага, и вставка пятого
        // сдвинула бы нумерацию во всём входе, включая экраны Telegram.
        servers = new LinearLayout(context);
        servers.setOrientation(LinearLayout.VERTICAL);
        servers.setVisibility(View.GONE);
        LinearLayout.LayoutParams serverParams = NebulaIntroFragment.width();
        serverParams.topMargin = AndroidUtilities.dp(20);
        root.content.addView(servers, serverParams);

        status = NebulaIntroFragment.text(context, 14, NebulaOrbitAuthView.copy(dark), false);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        status.setGravity(Gravity.CENTER);
        status.setVisibility(View.GONE);
        LinearLayout.LayoutParams statusParams = NebulaIntroFragment.width();
        statusParams.topMargin = AndroidUtilities.dp(12);
        root.content.addView(status, statusParams);

        connect = new NebulaButton(context, NebulaButton.STYLE_FILLED);
        connect.setText(LocaleController.getString(R.string.NebulaConnect));
        connect.setOnClickListener(v -> submit());
        NebulaOnboardingLayout.action(connect);
        NebulaOrbitAuthView.action(connect, dark);
        root.actions.addView(connect);
        another = new NebulaButton(context, NebulaButton.STYLE_TEXT);
        another.setText(LocaleController.getString(R.string.NebulaAuthPickAnother));
        another.setVisibility(View.GONE);
        another.setOnClickListener(v -> paste());
        NebulaOnboardingLayout.action(another);
        another.setTextColor(NebulaOrbitAuthView.accent(dark));
        root.actions.addView(another);
        NebulaButton skip = new NebulaButton(context, NebulaButton.STYLE_TEXT);
        skip.setText(LocaleController.getString(R.string.NebulaAuthDirectAction));
        skip.setOnClickListener(v -> openLogin());
        NebulaOnboardingLayout.action(skip);
        skip.setTextColor(NebulaOrbitAuthView.copy(dark));
        root.actions.addView(skip);

        TextView optional = NebulaIntroFragment.text(context, 12, NebulaOrbitAuthView.copy(dark), false);
        optional.setGravity(Gravity.CENTER);
        optional.setText(NebulaText.text("Настроить можно и после входа", "You can set this up after signing in"));
        root.actions.addView(optional, NebulaIntroFragment.width());
        LinearLayout.LayoutParams connectionParams = NebulaIntroFragment.width();
        connectionParams.topMargin = AndroidUtilities.dp(14);
        root.actions.addView(new NebulaAuthStatus(context, false), connectionParams);
        root.actions.addView(NebulaProgress.build(context, 4, 1));
        fragmentView = root;
        // Серверы могли остаться от прошлого запуска или прошлой попытки: тогда
        // вставлять ссылку заново незачем, сразу показываем выбор.
        NebulaLink.call("servers.list", page(), result -> {
            if (acceptsRequest(initialRequest) && !busy && !input.hasFocus() && input.length() == 0
                    && result.ok && result.data != null && result.data.optInt("total") > 0) {
                choose(result.data);
            }
        });
        return root;
    }

    private JSONObject page() {
        JSONObject payload = new JSONObject();
        try {
            payload.put("page", 1);
            payload.put("per_page", VISIBLE_SERVERS);
        } catch (JSONException e) {
            return null;
        }
        return payload;
    }

    /**
     * Главная кнопка. В режиме вставки — импорт подписки, в режиме выбора —
     * подключение выбранным сервером.
     */
    private void submit() {
        if (busy || destroyed || loginOpened) return;
        if (servers.getVisibility() == View.VISIBLE) {
            start();
            return;
        }
        String pasted = input.getText().toString().trim();
        if (pasted.isEmpty()) {
            // Пустое поле — это не согласие пропустить шаг: для пропуска рядом
            // стоит своя кнопка. Раньше «Подключить» молча уводила дальше, и
            // выглядело это так, будто подключение прошло.
            fail(LocaleController.getString(R.string.NebulaAuthLinkEmpty));
            AndroidUtilities.shakeView(input);
            input.requestFocus();
            return;
        }
        JSONObject payload = new JSONObject();
        try {
            payload.put("input", pasted);
        } catch (JSONException e) { return; }
        // onboarding.import, а не onboarding.connect: connect сразу поднимал
        // туннель через первый сервер подписки, и выбрать другой было негде —
        // список серверов на первом экране вообще не показывался.
        final int request = begin(LocaleController.getString(R.string.NebulaConnecting));
        NebulaLink.call("onboarding.import", payload, added -> {
            if (!acceptsRequest(request)) return;
            if (!added.ok) {
                end();
                fail(added.error);
                return;
            }
            NebulaLink.call("servers.list", page(), listed -> {
                if (!acceptsRequest(request)) return;
                end();
                if (!listed.ok) fail(listed.error);
                else if (listed.data == null || listed.data.optInt("total") == 0) {
                    fail(LocaleController.getString(R.string.NebulaAuthPickEmpty));
                } else choose(listed.data);
            });
        });
    }

    /** Поднимает туннель выбранным сервером; он же становится выбранным в ядре. */
    private void start() {
        if (busy || destroyed || loginOpened) return;
        JSONObject payload = new JSONObject();
        try {
            if (selected != null && !selected.isEmpty()) payload.put("id", selected);
        } catch (JSONException e) { return; }
        final int request = begin(LocaleController.getString(R.string.NebulaConnecting));
        NebulaLink.call("tunnel.start", payload, result -> {
            if (!acceptsRequest(request)) return;
            end();
            if (result.ok) openLogin();
            else fail(result.error);
        });
    }

    /** Показывает серверы подписки вместо поля ввода. */
    private void choose(JSONObject data) {
        if (destroyed || servers == null) return;
        JSONArray list = data.optJSONArray("servers");
        if (list == null || list.length() == 0) {
            fail(LocaleController.getString(R.string.NebulaAuthPickEmpty));
            return;
        }
        selected = data.optString("selected");
        total = data.optInt("total", list.length());
        art.setVisibility(View.GONE);
        title.setText(LocaleController.getString(R.string.NebulaAuthPickTitle));
        subtitle.setText(LocaleController.getString(R.string.NebulaAuthPickSubtitle));
        field.setVisibility(View.GONE);
        hint.setVisibility(View.GONE);
        status.setVisibility(View.GONE);
        another.setVisibility(View.VISIBLE);
        servers.setVisibility(View.VISIBLE);
        AndroidUtilities.hideKeyboard(input);
        render(list);
    }

    /** Возврат к полю: подписка уже сохранена, но добавить можно и вторую. */
    private void paste() {
        if (busy || destroyed || loginOpened) return;
        title.setText(NebulaIntroFragment.highlight(
                LocaleController.getString(R.string.NebulaAuthLinkTitle), "NebulaLink",
                NebulaOrbitAuthView.accent(dark)));
        subtitle.setText(NebulaText.text("Добавьте свою подписку или ключ сервера. Через NebulaLink идёт только трафик мессенджера.",
                "Add your subscription or server key. NebulaLink only carries messenger traffic."));
        art.setVisibility(View.VISIBLE);
        servers.setVisibility(View.GONE);
        another.setVisibility(View.GONE);
        status.setVisibility(View.GONE);
        field.setVisibility(View.VISIBLE);
        markInput(false);
        hint.setVisibility(View.VISIBLE);
        input.setText("");
        input.requestFocus();
    }

    private void render(JSONArray list) {
        Context context = servers.getContext();
        servers.removeAllViews();
        NebulaCard card = new NebulaCard(context);
        for (int i = 0; i < list.length(); i++) {
            JSONObject server = list.optJSONObject(i);
            if (server != null) card.add(row(context, server, list));
        }
        servers.addView(card, NebulaIntroFragment.width());
        int rest = total - list.length();
        if (rest > 0) {
            TextView more = NebulaIntroFragment.text(context, 12,
                    NebulaTheme.of(context).onSurfaceVariant(), false);
            more.setText(LocaleController.formatString(R.string.NebulaAuthPickMore, rest));
            LinearLayout.LayoutParams params = NebulaIntroFragment.width();
            params.topMargin = AndroidUtilities.dp(10);
            servers.addView(more, params);
        }
    }

    /** Строка сервера: та же, что в настройках NebulaLink, чтобы список узнавался. */
    private View row(Context context, JSONObject server, JSONArray list) {
        String id = server.optString("id");
        NebulaServerLabel label = new NebulaServerLabel(server.optString("name"),
                server.optString("address"), server.optString("flag"));
        NebulaRow row = new NebulaRow(context)
                .icon(R.drawable.msg_language)
                .emojiIcon(label.flag)
                .title(label.title);
        boolean active = !id.isEmpty() && id.equals(selected);
        String protocol = server.optString("protocol").toUpperCase(java.util.Locale.ROOT);
        String line = LocaleController.getString(R.string.NebulaSelected);
        String description = server.optString("description").trim();
        String summary = active ? (protocol.isEmpty() ? line : line + " · " + protocol) : protocol;
        if (!description.isEmpty()) summary += (summary.isEmpty() ? "" : " · ") + description;
        row.subtitle(summary, active);
        row.selection(active);
        row.setSelected(active);
        NebulaTheme theme = NebulaTheme.of(context);
        int latency = server.optInt("latency_ms");
        String method = server.optString("latency_method");
        long checkedAt = server.optLong("checked_at");
        row.badge(NebulaLatency.format(latency, method, checkedAt,
                        LocaleController.getString(R.string.NebulaMs),
                        LocaleController.getString(R.string.NebulaLatencyUnknown),
                        LocaleController.getString(R.string.NebulaNoReply)),
                latency < 0 ? (theme.isDark() ? 0xFFFFB4AB : 0xFFBA1A1A)
                        : NebulaLatency.isMeasured(latency, checkedAt) && NebulaLatency.displayMillis(latency, method) < 300
                        ? theme.success() : NebulaOrbitAuthView.copy(dark));
        row.withClick(v -> {
            if (busy || destroyed || loginOpened || id.isEmpty() || id.equals(selected)) return;
            selected = id;
            render(list);
        });
        return row;
    }

    private int begin(String message) {
        busy = true;
        input.setEnabled(false);
        connect.setEnabled(false);
        connect.setText(message);
        show(message);
        return ++requestGeneration;
    }

    private boolean acceptsRequest(int request) {
        return request == requestGeneration && !destroyed && !loginOpened;
    }

    private void end() {
        busy = false;
        input.setEnabled(true);
        connect.setEnabled(true);
        connect.setText(LocaleController.getString(R.string.NebulaConnect));
    }

    private void fail(String message) {
        show(message);
        status.setTextColor(org.telegram.ui.ActionBar.Theme.getColor(org.telegram.ui.ActionBar.Theme.key_text_RedBold));
        if (field.getVisibility() == View.VISIBLE)
            markInput(true);
    }

    private void show(String message) {
        status.setVisibility(View.VISIBLE);
        status.setText(message);
        status.setTextColor(NebulaOrbitAuthView.copy(dark));
    }

    private void openLogin() {
        if (destroyed || loginOpened) return;
        loginOpened = true;
        ++requestGeneration;
        end();
        AndroidUtilities.hideKeyboard(input);
        // Без удаления предыдущего экрана: с параметром true стек оставался
        // пустым, и с ввода номера некуда было вернуться — ни кнопкой, ни
        // жестом от края. Приветствие остаётся позади, как и ожидается.
        if (!presentFragment(new org.telegram.ui.LoginActivity())) loginOpened = false;
    }

    @Override
    public void onResume() {
        super.onResume();
        loginOpened = false;
        if (art != null) art.setVisible(true, false);
    }

    @Override
    public void onPause() {
        if (art != null) art.setVisible(false, false);
        super.onPause();
    }

    @Override
    public void onFragmentDestroy() {
        destroyed = true;
        ++requestGeneration;
        if (art != null) art.detach();
        art = null;
        super.onFragmentDestroy();
    }

    @Override
    public boolean isLightStatusBar() { return !NebulaTheme.of(getContext()).isDark(); }
}
