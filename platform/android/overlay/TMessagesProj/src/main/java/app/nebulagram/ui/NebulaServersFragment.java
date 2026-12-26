package app.nebulagram.ui;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;

import java.util.ArrayList;
import java.util.Locale;
import java.util.List;
import java.util.HashMap;

import app.nebulagram.nebulalink.NebulaLink;

/**
 * Список серверов: то, чего не хватало, чтобы туннелем можно было пользоваться.
 *
 * <p>Схема меню умеет показывать настройки, но не список из девяноста строк,
 * приходящий из ядра. Поэтому экран свой: он спрашивает у ядра servers.list,
 * рисует строки и отправляет обратно server.select.
 *
 * <p>Порядок подписки сохраняется по умолчанию. Сортировку по задержке
 * пользователь выбирает отдельно; ядро применяет её до разбивки на страницы.
 */
public class NebulaServersFragment extends BaseFragment {

    /** Серверов у подписки бывает под сотню, и все они нужны на одном экране. */
    private static final int PER_PAGE = 500;

    private LinearLayout content;
    private String selectedId = "";
    private NebulaRow probeAction;
    private final HashMap<String, NebulaRow> serverRows = new HashMap<>();
    private final NebulaProbeSession.Listener probeListener = this::onProbeProgress;
    private JSONObject lastData;
    /** Состояние автовыбора из ядра: включён ли он, кого выбрал, с каким откликом. */
    private JSONObject autoState;
    private NebulaRow autoRow;
    private boolean autoBusy;
    private final NebulaLink.AutoListener autoListener = state -> {
        autoState = state;
        updateAutoRow();
        // Автовыбор мог переключить сервер: подсветка строк должна это показать.
        if ("ready".equals(state.optString("state")) && !state.optString("server_id").equals(selectedId)) load();
    };
    private final NebulaLink.StatusListener statusListener = status -> {
        if (lastData != null) {
            render(lastData);
        }
    };

    @Override
    public void onResume() {
        super.onResume();
        NebulaLink.addStatusListener(statusListener);
        NebulaProbeSession.addListener(probeListener);
        NebulaLink.addAutoListener(autoListener);
        load();
    }

    @Override
    public void onPause() {
        // The core owns the batch. Leaving this view must not cancel a probe.
        stopPendingAnimation();
        NebulaLink.removeStatusListener(statusListener);
        NebulaProbeSession.removeListener(probeListener);
        NebulaLink.removeAutoListener(autoListener);
        super.onPause();
    }

    @Override
    public void onFragmentDestroy() {
        // Only the explicit Cancel action stops the process-owned batch.
        stopPendingAnimation();
        NebulaProbeSession.removeListener(probeListener);
        NebulaLink.removeStatusListener(statusListener);
        NebulaLink.removeAutoListener(autoListener);
        serverRows.clear();
        probeAction = null;
        autoRow = null;
        content = null;
        super.onFragmentDestroy();
    }

    @Override
    public View createView(Context context) {
        NebulaTheme theme = NebulaTheme.of(context);

        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setAllowOverlayTitle(true);
        actionBar.setTitle(LocaleController.getString(R.string.nl_servers));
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

        return fragmentView = NebulaSettingsLayout.wrap(context, actionBar, root);
    }

    private void load() {
        JSONObject payload = new JSONObject();
        try {
            payload.put("per_page", PER_PAGE);
            payload.put("page", 1);
        } catch (JSONException e) {
            return;
        }
        NebulaLink.call("auto.status", null, auto -> {
            if (auto.ok && auto.data != null) {
                autoState = auto.data;
                updateAutoRow();
            }
        });
        NebulaLink.call("servers.list", payload, result -> {
            if (result.ok && result.data != null) {
                selectedId = result.data.optString("selected", "");
                render(result.data);
            } else if (!result.ok) {
                report(result.error);
            }
        });
    }

    private void render(JSONObject data) {
        if (content == null) {
            return;
        }
        lastData = data;
        Context context = content.getContext();
        content.removeAllViews();
        serverRows.clear();

        List<JSONObject> servers = serverList(data.optJSONArray("servers"));

        NebulaCard actions = new NebulaCard(context);
        probeAction = new NebulaRow(context).icon(R.drawable.msg_speed)
                .subtitle(LocaleController.getString(R.string.NebulaProbeSub), false)
                .withClick(v -> { if (NebulaProbeSession.active()) cancelProbe(); else probe(); });
        updateProbeAction();
        actions.add(probeAction);
        boolean byLatency = "latency".equals(data.optString("sort", "default"));
        actions.add(new NebulaRow(context).icon(R.drawable.msg_customize)
                .title(LocaleController.getString(R.string.NebulaServerSort))
                .subtitle(LocaleController.getString(byLatency
                        ? R.string.NebulaSortLatency : R.string.NebulaSortDefault), true)
                .trailing(NebulaRow.TRAIL_CHEVRON)
                .withClick(v -> chooseSort()));
        actions.add(new NebulaRow(context).icon(R.drawable.msg_retry)
                .title(LocaleController.getString(R.string.nl_refresh))
                .subtitle(LocaleController.getString(R.string.nl_refresh_sub), false)
                .withClick(v -> refreshSubscriptions()));
        content.addView(actions, cardParams());

        if (servers.isEmpty()) {
            actions.add(new NebulaRow(context).icon(R.drawable.files_folder)
                    .title(NebulaText.text("Добавить подписку или ключ", "Add subscription or key"))
                    .trailing(NebulaRow.TRAIL_CHEVRON)
                    .withClick(v -> presentFragment(new NebulaSubscriptionsFragment())));
            content.addView(NebulaMenuFragment.placeholder(context,
                    LocaleController.getString(R.string.NebulaNoServers)));
            return;
        }

        NebulaCard auto = new NebulaCard(context);
        autoRow = new NebulaRow(context).icon(R.drawable.msg_speed)
                .title(NebulaText.text("Авто — самый быстрый", "Auto — the fastest"))
                .withClick(v -> toggleAuto());
        updateAutoRow();
        auto.add(autoRow);
        content.addView(auto, cardParams());

        int total = data.optInt("total", servers.size());
        content.addView(NebulaCard.header(context, LocaleController.formatString(
                R.string.NebulaShownOf, servers.size(), total)));

        // A single subscription can contain hundreds of rows. Keep the rounded
        // boundaries visible even when the first and last servers are off-screen.
        for (JSONObject server : servers) {
            NebulaCard card = new NebulaCard(context);
            card.add(buildRow(context, server));
            LinearLayout.LayoutParams params = cardParams();
            params.topMargin = 0;
            params.bottomMargin = AndroidUtilities.dp(8);
            content.addView(card, params);
        }
        if (NebulaProbeSession.active()) startPendingAnimation(NebulaProbeSession.pendingIds());
    }

    /** The core has already ordered the complete list before pagination. */
    private List<JSONObject> serverList(JSONArray raw) {
        List<JSONObject> servers = new ArrayList<>();
        if (raw == null) {
            return servers;
        }
        for (int i = 0; i < raw.length(); i++) {
            JSONObject server = raw.optJSONObject(i);
            if (server != null) {
                servers.add(server);
            }
        }
        return servers;
    }

    private void chooseSort() {
        if (getParentActivity() == null) {
            return;
        }
        showDialog(new NebulaDialog.Builder(getParentActivity())
                .setTitle(LocaleController.getString(R.string.NebulaServerSort))
                .setItems(new CharSequence[]{
                        LocaleController.getString(R.string.NebulaSortDefault),
                        LocaleController.getString(R.string.NebulaSortLatency)
                }, (dialog, which) -> {
                    JSONObject settings = new JSONObject();
                    try {
                        settings.put("server_sort", which == 1 ? "latency" : "default");
                    } catch (JSONException e) {
                        return;
                    }
                    NebulaLink.call("settings.set", settings, result -> {
                        if (result.ok) {
                            load();
                        } else {
                            report(result.error);
                        }
                    });
                }).create());
    }

    private void refreshSubscriptions() {
        NebulaLink.call("subscription.refreshAll", null, result -> {
            if (result.ok) {
                report(LocaleController.getString(R.string.NebulaSubsRefreshed));
                load();
            } else {
                // Core errors may contain a subscription URL with credentials.
                report(NebulaText.text("Не удалось обновить подписки", "Could not refresh subscriptions"));
            }
        });
    }

    private View buildRow(Context context, JSONObject server) {
        String id = server.optString("id");
        NebulaServerLabel label = new NebulaServerLabel(server.optString("name"),
                server.optString("address"), server.optString("flag"));

        NebulaRow row = new NebulaRow(context)
                .icon(R.drawable.msg_language)
                .emojiIcon(label.flag)
                .title(label.title);

        boolean selected = !id.isEmpty() && id.equals(selectedId);
        JSONObject status = NebulaLink.status();
        JSONObject active = status == null ? null : status.optJSONObject("server");
        boolean connected = active != null && "connected".equals(status.optString("state"))
                && id.equals(active.optString("id")) && NebulaLink.isRoutingThroughTunnel();
        row.subtitle(describe(server, connected), false);
        // При автовыборе отмечена строка «Авто», а выбранный ею сервер виден
        // по «Подключено» и по подписи строки «Авто».
        row.selection(selected && !autoEnabled());
        if (connected) {
            row.connected(true);
        }
        updateLatency(row, server);
        serverRows.put(id, row);
        row.withClick(v -> select(id));
        return row;
    }

    /** Идентификаторы серверов, ответа по которым в этом проходе ещё нет. */
    private final java.util.HashSet<String> pending = new java.util.HashSet<>();
    private static final float[] PENDING_PULSE = {0.45f, 0.68f, 0.85f, 1f, 0.85f, 0.68f};
    private int pendingFrame;
    private final Runnable pendingTick = new Runnable() {
        @Override public void run() {
            if (pending.isEmpty() || content == null) return;
            pendingFrame = (pendingFrame + 1) % PENDING_PULSE.length;
            NebulaTheme theme = NebulaTheme.of(content.getContext());
            float pulse = PENDING_PULSE[pendingFrame];
            for (String id : pending) {
                NebulaRow row = serverRows.get(id);
                if (row != null) row.badge("●", NebulaTheme.stateLayer(theme.primary(), pulse));
            }
            AndroidUtilities.runOnUIThread(this, 180);
        }
    };

    private void startPendingAnimation(java.util.Collection<String> ids) {
        pending.clear();
        pending.addAll(ids);
        pendingFrame = -1;
        AndroidUtilities.cancelRunOnUIThread(pendingTick);
        AndroidUtilities.runOnUIThread(pendingTick);
    }

    private void stopPendingAnimation() {
        if (pending.isEmpty()) return;
        java.util.ArrayList<String> stale = new java.util.ArrayList<>(pending);
        pending.clear();
        AndroidUtilities.cancelRunOnUIThread(pendingTick);
        // Вернуть строкам их настоящее значение: анимация подменяла только текст.
        if (lastData != null) {
            for (JSONObject server : serverList(lastData.optJSONArray("servers"))) {
                if (!stale.contains(server.optString("id"))) continue;
                NebulaRow row = serverRows.get(server.optString("id"));
                if (row != null) updateLatency(row, server);
            }
        }
    }

    private void updateLatency(NebulaRow row, JSONObject server) {
        NebulaTheme theme = NebulaTheme.of(row.getContext());
        int latency = server.optInt("latency_ms");
        String method = server.optString("latency_method");
        long checkedAt = server.optLong("checked_at");
        row.badge(NebulaLatency.format(latency, method, checkedAt,
                        LocaleController.getString(R.string.NebulaMs),
                        LocaleController.getString(R.string.NebulaLatencyUnknown),
                        LocaleController.getString(R.string.NebulaNoReply)),
                latency < 0 ? (theme.isDark() ? 0xFFFFB4AB : 0xFFBA1A1A)
                        : NebulaLatency.isMeasured(latency, checkedAt) && NebulaLatency.displayMillis(latency, method) < 300
                        ? theme.success() : theme.onSurfaceVariant());
    }

    /** Latency lives in the trailing badge; the subtitle names protocol and state. */
    private String describe(JSONObject server, boolean connected) {
        StringBuilder line = new StringBuilder();
        if (connected) {
            line.append(LocaleController.getString(R.string.NebulaConnected));
        }
        String protocol = server.optString("protocol");
        if (!protocol.isEmpty()) {
            if (line.length() > 0) {
                line.append(" · ");
            }
            line.append(protocol.toUpperCase(Locale.ROOT));
        }
        String description = server.optString("description").trim();
        if (!description.isEmpty()) {
            if (line.length() > 0) line.append(" · ");
            line.append(description);
        }
        return line.toString();
    }

    private void select(String id) {
        if (id.isEmpty()) {
            return;
        }
        JSONObject payload = new JSONObject();
        try {
            payload.put("id", id);
        } catch (JSONException e) {
            return;
        }
        NebulaLink.call("server.select", payload, result -> {
            if (result.ok) {
                selectedId = id;
                load();
            } else {
                report(result.error);
            }
        });
    }

    private boolean autoEnabled() {
        return autoState != null && autoState.optBoolean("enabled");
    }

    /** Подпись строки «Авто»: кого выбрал и с каким откликом, или что он сейчас делает. */
    private void updateAutoRow() {
        if (autoRow == null) return;
        boolean enabled = autoEnabled();
        String line;
        String phase = autoState == null ? "" : autoState.optString("state");
        if (autoBusy || "checking".equals(phase)) {
            int measured = autoState == null ? 0 : autoState.optInt("measured");
            int total = autoState == null ? 0 : autoState.optInt("total");
            line = NebulaText.text("Проверяю серверы…", "Checking servers…")
                    + (total > 0 && measured > 0 ? " " + measured + "/" + total : "");
        } else if (!enabled) {
            line = NebulaText.text("Подключаться к серверу с наименьшим откликом",
                    "Connect to the server with the lowest latency");
        } else if ("no_answer".equals(phase)) {
            line = NebulaText.text("Ни один сервер не ответил", "No server answered");
        } else if ("failed".equals(phase)) {
            line = NebulaText.text("Не удалось подключиться", "Could not connect");
        } else if (!autoState.optString("server_id").isEmpty()) {
            NebulaServerLabel label = new NebulaServerLabel(autoState.optString("server_name"),
                    "", autoState.optString("flag"));
            String ping = NebulaLatency.format(autoState.optInt("latency_ms"), autoState.optString("latency_method"),
                    autoState.optLong("checked_at"), LocaleController.getString(R.string.NebulaMs),
                    LocaleController.getString(R.string.NebulaLatencyUnknown),
                    LocaleController.getString(R.string.NebulaNoReply));
            line = (label.flag.isEmpty() ? "" : label.flag + " ") + label.title + " · " + ping;
        } else {
            line = NebulaText.text("Выберет сервер при подключении", "Picks a server on connect");
        }
        autoRow.subtitle(line, false);
        autoRow.selection(enabled);
    }

    /** Первое нажатие включает автовыбор, следующие — проверяют серверы заново. */
    private void toggleAuto() {
        if (autoBusy) return;
        autoBusy = true;
        updateAutoRow();
        JSONObject payload = new JSONObject();
        try {
            payload.put("enabled", true);
        } catch (JSONException e) {
            autoBusy = false;
            return;
        }
        NebulaLink.call(autoEnabled() ? "auto.check" : "auto.set", payload, result -> {
            autoBusy = false;
            if (result.ok && result.data != null) {
                autoState = result.data;
            } else if (!result.ok) {
                report(NebulaText.text("Автовыбор не смог проверить серверы", "Auto could not check the servers"));
            }
            load();
        });
    }

    private void updateProbeAction() {
        if (probeAction == null) return;
        probeAction.title(NebulaProbeSession.active()
                ? NebulaText.text(NebulaProbeSession.cancelling() ? "Отмена… " : "Отменить проверку · ",
                        NebulaProbeSession.cancelling() ? "Cancelling… " : "Cancel check · ")
                        + NebulaProbeSession.completed() + "/" + NebulaProbeSession.total()
                : LocaleController.getString(R.string.NebulaProbe));
    }

    private void onProbeProgress(JSONObject progress) {
        updateProbeAction();
        if (progress == null) {
            if (!NebulaProbeSession.active()) {
                stopPendingAnimation();
                if (NebulaProbeSession.failed()) report(NebulaText.text("Не удалось проверить серверы", "Could not check servers"));
                if (content != null && lastData != null) load();
            }
            return;
        }
        String id = progress.optString("id");
        if (lastData == null || id.isEmpty() || !progress.has("latency_ms")) return;
        for (JSONObject server : serverList(lastData.optJSONArray("servers"))) {
            if (!id.equals(server.optString("id"))) continue;
            try {
                server.put("latency_ms", progress.optInt("latency_ms"));
                server.put("latency_method", progress.optString("latency_method"));
                server.put("checked_at", progress.optLong("checked_at"));
            } catch (JSONException ignored) { return; }
            pending.remove(id);
            NebulaRow row = serverRows.get(id);
            if (row != null) updateLatency(row, server);
            break;
        }
    }

    private void probe() {
        if (NebulaProbeSession.active() || lastData == null) return;
        JSONArray ids = new JSONArray();
        for (JSONObject server : serverList(lastData.optJSONArray("servers"))) {
            String id = server.optString("id");
            if (!id.isEmpty()) ids.put(id);
        }
        // Empty ids means all servers to the backend; never send it for an empty page.
        if (ids.length() == 0) return;
        if (NebulaProbeSession.start(ids)) {
            startPendingAnimation(NebulaProbeSession.pendingIds());
            updateProbeAction();
        }
    }

    private void cancelProbe() {
        NebulaProbeSession.cancel();
    }

    private void report(String message) {
        if (getParentActivity() != null && message != null) {
            Toast.makeText(getParentActivity(), message, Toast.LENGTH_SHORT).show();
        }
    }

    private LinearLayout.LayoutParams cardParams() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = AndroidUtilities.dp(6);
        return params;
    }
}
