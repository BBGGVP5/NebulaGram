package app.nebulagram.ui;

import static app.nebulagram.ui.NebulaText.text;

import android.content.Context;
import android.os.SystemClock;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.MessagesController;
import org.telegram.tgnet.ConnectionsManager;

import java.util.ArrayList;

import app.nebulagram.nebulalink.NebulaLink;

/** One opt-in, memory-only sample of up to five group/channel opens.
 * No dialog IDs, message data, IP addresses, files or background polling. */
public final class NebulaHistoryProbe {
    private static final int LIMIT = 5;
    private static final ArrayList<Sample> samples = new ArrayList<>();
    private static int owner = -1;
    private static boolean active;

    private NebulaHistoryProbe() { }

    private static final class Sample {
        final int guid;
        final long start = SystemClock.elapsedRealtime();
        final String route;
        long queued = -1, reading = -1, read = -1, peer = -1, history = -1, response = -1, end = -1;
        String result;

        Sample(int account, int guid) {
            this.guid = guid;
            String proxy = NebulaLink.isRoutingThroughTunnel() ? "NebulaLink"
                    : MessagesController.getGlobalMainSettings().getBoolean("proxy_enabled", false)
                    ? text("Прокси", "Proxy") : text("Без прокси Telegram", "No Telegram proxy");
            int state = ConnectionsManager.getInstance(account).getConnectionState();
            route = proxy + (state == ConnectionsManager.ConnectionStateConnected ? ""
                    : state == ConnectionsManager.ConnectionStateUpdating ? text(" · обновление", " · updating")
                    : state == ConnectionsManager.ConnectionStateWaitingForNetwork ? text(" · нет сети", " · offline")
                    : text(" · подключение", " · connecting"));
        }

        long now() { return SystemClock.elapsedRealtime() - start; }

        void finish(String outcome) {
            result = outcome;
            end = now();
            if (samples.size() == LIMIT) {
                for (Sample s : samples) if (s.end < 0) return;
                active = false;
            }
        }

        void describe(StringBuilder out) {
            long until = end < 0 ? now() : end;
            out.append(route).append(" · ").append(until).append(text(" мс", " ms"))
                    .append(" · ").append(result == null ? text("ожидание", "pending") : result);
            stage(out, text("до запроса", "before request"), 0, queued >= 0 ? queued : peer >= 0 ? peer : history, until);
            if (queued >= 0) stage(out, text("очередь", "queue"), queued, reading, until);
            if (reading >= 0) stage(out, text("база", "database"), reading, read, until);
            if (read >= 0) stage(out, text("после базы", "after database"), read, peer >= 0 ? peer : history, until);
            if (peer >= 0) stage(out, text("диалог", "peer"), peer, history, until);
            if (history >= 0) stage(out, text("история", "history"), history, response, until);
            if (response >= 0) stage(out, text("после ответа", "after response"), response, until, until);
        }

        void stage(StringBuilder out, String name, long from, long to, long until) {
            if (to == from) return;
            out.append("\n").append(name).append(" ").append(Math.max(0, (to < 0 ? until : to) - from))
                    .append(text(" мс", " ms"));
        }
    }

    private static synchronized void reset(int account) {
        samples.clear();
        owner = account;
        active = account >= 0;
    }

    private static synchronized void stop(int account) {
        if (account != owner) return;
        active = false;
        for (Sample s : samples) {
            if (s.end < 0) s.finish(text("замер остановлен", "stopped"));
        }
    }

    public static synchronized void open(int account, int guid) {
        if (active && account == owner && samples.size() < LIMIT) samples.add(new Sample(account, guid));
    }

    private static Sample current(int guid) {
        if (active) {
            for (int i = samples.size() - 1; i >= 0; --i) {
                Sample s = samples.get(i);
                if (s.guid == guid) return s.end < 0 ? s : null;
            }
        }
        return null;
    }

    public static synchronized void queued(int guid) {
        Sample s = current(guid);
        if (s != null) s.queued = s.now();
    }

    public static synchronized void reading(int guid) {
        Sample s = current(guid);
        if (s != null) s.reading = s.now();
    }

    public static synchronized void read(int guid) {
        Sample s = current(guid);
        if (s != null) s.read = s.now();
    }

    public static synchronized void peer(int guid) {
        Sample s = current(guid);
        if (s != null) s.peer = s.now();
    }

    public static synchronized void history(int guid) {
        Sample s = current(guid);
        if (s != null) s.history = s.now();
    }

    public static synchronized void response(int guid, boolean ok) {
        Sample s = current(guid);
        if (s != null) {
            s.response = s.now();
            if (!ok) failed(guid);
        }
    }

    public static synchronized void failed(int guid) {
        Sample s = current(guid);
        if (s != null) s.finish(text("ошибка", "error"));
    }

    public static synchronized void delivered(int guid, boolean cache, int size) {
        Sample s = current(guid);
        if (s != null) s.finish(size == 0 ? text("пусто", "empty")
                : cache ? text("кэш", "cache") : text("сервер", "server"));
    }

    public static synchronized void close(int guid) {
        Sample s = current(guid);
        if (s != null) s.finish(text("закрыт до загрузки", "closed before loading"));
    }

    private static synchronized String report(int account) {
        StringBuilder out = new StringBuilder();
        if (account == owner) {
            for (Sample s : samples) {
                if (out.length() > 0) out.append("\n\n");
                s.describe(out);
            }
        }
        return out.toString();
    }

    public static void show(Context context, int account) {
        String data = report(account);
        boolean measuring;
        synchronized (NebulaHistoryProbe.class) {
            measuring = account == owner && active;
        }
        String help = measuring
                ? text("Откройте группы или каналы и вернитесь сюда. Замер остановится после пяти открытий.",
                       "Open groups or channels and return here. Recording stops after five opens.")
                : text("Замерим время до получения сообщений в пяти группах или каналах. Результаты останутся в памяти до закрытия приложения. Названия и сообщения не записываются.",
                       "Measure time to the first page in five groups or channels. Results stay in memory until the app exits. Names and messages are never recorded.");
        NebulaDialog.Builder dialog = new NebulaDialog.Builder(context)
                .setTitle(text("Загрузка чатов", "Chat loading"))
                .setMessage(data.isEmpty() ? help : data)
                .setNegativeButton(text("Закрыть", "Close"), null);
        if (measuring) {
            dialog.setPositiveButton(text("Остановить", "Stop"), (d, w) -> stop(account));
        } else {
            dialog.setPositiveButton(data.isEmpty() ? text("Начать замер", "Start") : text("Заново", "Restart"),
                    (d, w) -> reset(account));
        }
        if (!data.isEmpty()) dialog.setNeutralButton(text("Скопировать", "Copy"), (d, w) -> AndroidUtilities.addToClipboard(data));
        dialog.show();
    }
}
