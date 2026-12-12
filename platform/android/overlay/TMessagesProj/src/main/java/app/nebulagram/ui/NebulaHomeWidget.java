package app.nebulagram.ui;

import android.content.Context;
import android.os.Build;
import android.widget.RemoteViews;

import org.telegram.messenger.R;

/** Resolve the snippet's color in the widget host on Android 12+, including night-mode reinflation. */
public final class NebulaHomeWidget {
    private NebulaHomeWidget() {}

    public static void messageColor(RemoteViews row, Context context, int colorResource) {
        int id = R.id.shortcut_widget_item_message;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            row.setColor(id, "setTextColor", colorResource);
        } else {
            row.setTextColor(id, context.getResources().getColor(colorResource));
        }
    }
}
