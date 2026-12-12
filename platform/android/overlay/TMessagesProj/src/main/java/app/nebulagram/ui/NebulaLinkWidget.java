package app.nebulagram.ui;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.util.SizeF;
import android.widget.RemoteViews;

import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.LaunchActivity;

import java.util.LinkedHashMap;
import java.util.Map;

/** An account-independent launcher shortcut, not a tunnel switch or a status indicator. */
public final class NebulaLinkWidget extends AppWidgetProvider {
    public static final String ACTION = "app.nebulagram.widget.OPEN_NEBULA_LINK";
    private static final String DESTINATION = "tg://settings/nebula?section=-65";

    // Called from LaunchActivity only after its existing passcode and startup handling.
    public static void open(BaseFragment host) {
        if (host == null || !UserConfig.isValidAccount(host.getCurrentAccount())) return;
        if (!(host instanceof NebulaMenuFragment)) {
            NebulaSettingsLinks.open(host, DESTINATION);
        }
    }

    @Override public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        for (int id : ids) update(context, manager, id, manager.getAppWidgetOptions(id));
    }

    @Override public void onAppWidgetOptionsChanged(Context context, AppWidgetManager manager,
                                                     int id, Bundle options) {
        update(context, manager, id, options);
    }

    private static void update(Context context, AppWidgetManager manager, int id, Bundle options) {
        Intent launch = new Intent(context, LaunchActivity.class).setAction(ACTION)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent tap = PendingIntent.getActivity(context, id, launch,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        RemoteViews card;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            card = Responsive.create(context, tap);
        } else {
            // Size pairs, not the min/min combination: that is not a real orientation.
            int shortWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 120);
            int longWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, shortWidth);
            int shortHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110);
            int longHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, shortHeight);
            card = new RemoteViews(view(context, tap, layout(longWidth, shortHeight)),
                    view(context, tap, layout(shortWidth, longHeight)));
        }
        manager.updateAppWidget(id, card);
    }

    private static int layout(int width, int height) {
        if (width >= 260 && height >= 150) return R.layout.ngw_link_expanded;
        if (width >= 224 && height >= 80) return R.layout.ngw_link_wide;
        return height >= 110 ? R.layout.ngw_link_small : R.layout.ngw_link_slim;
    }

    private static RemoteViews view(Context context, PendingIntent tap, int layout) {
        RemoteViews views = new RemoteViews(context.getPackageName(), layout);
        views.setOnClickPendingIntent(R.id.ngw_link_target, tap);
        return views;
    }

    @android.annotation.TargetApi(31)
    private static final class Responsive {
        static RemoteViews create(Context context, PendingIntent tap) {
            Map<SizeF, RemoteViews> sizes = new LinkedHashMap<>();
            sizes.put(new SizeF(100, 48), view(context, tap, R.layout.ngw_link_slim));
            sizes.put(new SizeF(100, 110), view(context, tap, R.layout.ngw_link_small));
            sizes.put(new SizeF(224, 80), view(context, tap, R.layout.ngw_link_wide));
            sizes.put(new SizeF(260, 150), view(context, tap, R.layout.ngw_link_expanded));
            return new RemoteViews(sizes);
        }
    }
}
