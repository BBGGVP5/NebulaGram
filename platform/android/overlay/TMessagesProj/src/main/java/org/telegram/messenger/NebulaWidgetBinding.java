package org.telegram.messenger;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.SparseArray;
import android.widget.RemoteViews;

import org.telegram.ui.ChatsWidgetConfigActivity;
import org.telegram.ui.ContactsWidgetConfigActivity;
import org.telegram.ui.EditWidgetActivity;
import org.telegram.ui.LaunchActivity;

import java.util.Map;
import java.util.UUID;

/**
 * An adapter belongs to one widget, one login and one account slot. The launcher
 * keys adapters by Intent.filterEquals (which ignores extras). Never reuse an
 * adapter, a pending tap or loaded rows across a change of identity.
 */
final class NebulaWidgetBinding {
    private static final SparseArray<NebulaWidgetBinding> active = new SparseArray<>();
    private final int id;
    private final int slot;
    private final long owner;
    private final Uri uri;

    private NebulaWidgetBinding(int id, int slot, long owner) {
        this.id = id;
        this.slot = slot;
        this.owner = owner;
        // Only a random generation goes to the host. No account or peer id in the URI.
        this.uri = Uri.parse("nebula-widget://adapter/" + UUID.randomUUID());
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("shortcut_widget", Context.MODE_PRIVATE);
    }

    private static int selected(Map<String, ?> values, int id) {
        Object deleted = values.get("deleted" + id);
        Object value = values.get("account" + id);
        if ((deleted != null && !Boolean.FALSE.equals(deleted)) || !(value instanceof Integer)) {
            return -1;
        }
        int slot = (Integer) value;
        return known(slot) ? slot : -1;
    }

    static boolean known(int slot) {
        try {
            return AccountDirectory.contains(slot);
        } catch (IllegalStateException | ClassCastException unavailable) {
            return false;
        }
    }

    private static long owner(int slot) {
        if (slot < 0) return 0;
        UserConfig config = UserConfig.getInstance(slot);
        return config.isClientActivated() ? config.getClientUserId() : 0;
    }

    private static PendingIntent template(Context context, int id, int flags) {
        Intent intent = new Intent(context, LaunchActivity.class);
        intent.setAction("com.tmessages.openchat.widget." + id);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
        intent.addCategory(Intent.CATEGORY_LAUNCHER);
        return PendingIntent.getActivity(context, id, intent, flags | PendingIntent.FLAG_MUTABLE);
    }

    private static PendingIntent configure(Context context, int id, boolean contacts, int flags) {
        Intent edit = new Intent(context, contacts ? ContactsWidgetConfigActivity.class : ChatsWidgetConfigActivity.class);
        edit.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
        return PendingIntent.getActivity(context, id, edit, flags | PendingIntent.FLAG_IMMUTABLE);
    }

    static synchronized void forget(Context context, int id) {
        active.remove(id);
        PendingIntent old = template(context, id, PendingIntent.FLAG_NO_CREATE);
        if (old != null) old.cancel();
        PendingIntent chats = configure(context, id, false, PendingIntent.FLAG_NO_CREATE);
        if (chats != null) chats.cancel();
        PendingIntent contacts = configure(context, id, true, PendingIntent.FLAG_NO_CREATE);
        if (contacts != null) contacts.cancel();
    }

    private static void cover(Context context, AppWidgetManager manager, int id, boolean locked) {
        forget(context, id);
        // A separate root without a ListView also evicts the host's cached fill-in intents.
        RemoteViews neutral = new RemoteViews(context.getPackageName(), R.layout.ngw_cover);
        if (locked) {
            neutral.setTextViewText(R.id.widget_deleted_text, LocaleController.getString(R.string.WidgetLoggedOff));
        }
        neutral.setViewVisibility(R.id.widget_edititem, locked ? android.view.View.VISIBLE : android.view.View.GONE);
        manager.updateAppWidget(id, neutral);
    }

    static synchronized NebulaWidgetBinding begin(Context context, AppWidgetManager manager, int id,
                                                  int type, Intent adapter) {
        SharedPreferences store = prefs(context);
        Map<String, ?> values = store.getAll();
        NebulaWidgetBinding previous = active.get(id);
        // configuration_optional: a newly pinned widget has no binding. Offer
        // the native wizard, never silently select the foreground account.
        if (previous == null && !values.containsKey("account" + id)
                && !values.containsKey("type" + id) && !values.containsKey("deleted" + id)) {
            forget(context, id);
            boolean contacts = type == EditWidgetActivity.TYPE_CONTACTS;
            RemoteViews setup = new RemoteViews(context.getPackageName(), R.layout.ngw_setup);
            setup.setTextViewText(R.id.widget_edititem_text, LocaleController.getString(
                    contacts ? R.string.TapToEditWidgetShort : R.string.TapToEditWidget));
            setup.setOnClickPendingIntent(R.id.widget_edititem, configure(context, id, contacts, PendingIntent.FLAG_UPDATE_CURRENT));
            manager.updateAppWidget(id, setup);
            return null;
        }
        int slot = selected(values, id);
        long owner = owner(slot);
        if (owner <= 0) {
            cover(context, manager, id, true);
            return null;
        }
        if (previous == null || previous.slot != slot || previous.owner != owner) {
            cover(context, manager, id, false);
            previous = new NebulaWidgetBinding(id, slot, owner);
            active.put(id, previous);
        }
        adapter.setData(previous.uri);
        return previous;
    }

    static synchronized NebulaWidgetBinding attach(Context context, int id, Uri uri, boolean contacts) {
        NebulaWidgetBinding binding = active.get(id);
        if (binding == null && id > 0 && selected(prefs(context).getAll(), id) >= 0) {
            // A service may be recreated after process death. Rebind the provider
            // from private configuration; never adopt a generation sent by the host.
            new Handler(Looper.getMainLooper()).post(() -> {
                if (needsRebind(context, id)) {
                    AppWidgetManager manager = AppWidgetManager.getInstance(context);
                    if (contacts) ContactsWidgetProvider.updateWidget(context, manager, id);
                    else ChatsWidgetProvider.updateWidget(context, manager, id);
                }
            });
        }
        return binding != null && binding.uri.equals(uri) && binding.valid(context) ? binding : null;
    }

    private static synchronized boolean needsRebind(Context context, int id) {
        return active.get(id) == null && selected(prefs(context).getAll(), id) >= 0;
    }

    // A previous generation can still receive a last callback while the host
    // is attaching its replacement. Show a neutral row, not a false logout.
    static synchronized boolean switching(Context context, int id) {
        NebulaWidgetBinding binding = active.get(id);
        return binding != null && binding.valid(context);
    }

    boolean valid(Context context) {
        synchronized (NebulaWidgetBinding.class) {
            return active.get(id) == this && selected(prefs(context).getAll(), id) == slot && owner(slot) == owner;
        }
    }

    AccountInstance account() {
        return AccountInstance.getInstance(slot);
    }

    void publish(Context context, AppWidgetManager manager, RemoteViews views) {
        synchronized (NebulaWidgetBinding.class) {
            // An earlier storage query may finish after a later logout or rebind.
            if (active.get(id) != this) return;
            if (!valid(context)) {
                cover(context, manager, id, true);
                return;
            }
            views.setPendingIntentTemplate(R.id.list_view, template(context, id, PendingIntent.FLAG_UPDATE_CURRENT));
            manager.updateAppWidget(id, views);
            manager.notifyAppWidgetViewDataChanged(id, R.id.list_view);
        }
    }
}
