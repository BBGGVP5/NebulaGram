package app.nebulagram.ui;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.SystemClock;
import androidx.core.app.NotificationCompat;
import java.util.HashMap;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;

/** Android 16 uses the same ongoing service notification when promotion isn't available. */
public final class NebulaLiveUpdates {
    // AndroidX notification extras, also understood by the platform builder.
    private static final String REQUEST = "android.requestPromotedOngoing";
    private static final String SHORT_TEXT = "android.shortCriticalText";
    private static final String DOWNLOADS = "nebula_manual_downloads";

    private static boolean allowed() {
        if (Build.VERSION.SDK_INT < 36) return false;
        NotificationManager manager = ApplicationLoader.applicationContext.getSystemService(NotificationManager.class);
        return manager != null && manager.areNotificationsEnabled() && manager.canPostPromotedNotifications();
    }

    public static void ongoing(NotificationCompat.Builder builder) {
        if (!allowed()) return;
        builder.setOngoing(true).setOnlyAlertOnce(true);
        builder.getExtras().putBoolean(REQUEST, true);
    }

    public static void transfer(NotificationCompat.Builder builder, int percent) {
        if (Build.VERSION.SDK_INT >= 36 && builder.getExtras().getBoolean(REQUEST)) {
            builder.getExtras().putString(SHORT_TEXT, percent + "%");
        }
    }

    public static void call(Notification.Builder builder) {
        if (!allowed()) return;
        builder.setOngoing(true).setColorized(false).setOnlyAlertOnce(true);
        builder.getExtras().putBoolean(REQUEST, true);
    }

    /** Per-account, main-thread state. Only files explicitly put in Downloads qualify.
     * Keep names, users, thumbnails and chat titles out of the system chip. */
    public static final class Downloads {
        private final HashMap<String, Long> starts = new HashMap<>();
        private String visible;
        private long nextUpdate;
        private NotificationManager manager;
        private Notification.Builder card;

        public void start(String file) {
            if (Build.VERSION.SDK_INT >= 36 && file != null && !file.isEmpty()) {
                starts.putIfAbsent(file, SystemClock.uptimeMillis());
            }
        }

        public void progress(int account, String file, long done, long total) {
            if (starts.isEmpty() || total <= 0) return;
            Long since = starts.get(file);
            if (since == null) return;
            if (done >= total) {
                finish(account, file);
                return;
            }
            long now = SystemClock.uptimeMillis();
            if (done <= 0 || now - since < 1500 || now < nextUpdate) return;
            // Keep the first active transfer in view. Resume another if this one stalls.
            if (visible != null && !file.equals(visible) && now < nextUpdate + 4000) return;
            nextUpdate = now + 1000;
            if (!allowed()) {
                clear(account);
                return;
            }
            Context context = ApplicationLoader.applicationContext;
            if (card == null) {
                manager = context.getSystemService(NotificationManager.class);
                String title = LocaleController.getString(R.string.Downloading);
                manager.createNotificationChannel(new NotificationChannel(DOWNLOADS, title, NotificationManager.IMPORTANCE_LOW));
                card = new Notification.Builder(context, DOWNLOADS)
                        .setSmallIcon(android.R.drawable.stat_sys_download)
                        .setContentTitle(title).setOnlyAlertOnce(true).setOngoing(true)
                        .setShowWhen(false).setTimeoutAfter(45000);
                Intent intent = context.getPackageManager().getLaunchIntentForPackage(context.getPackageName());
                if (intent != null) card.setContentIntent(PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE));
                card.getExtras().putBoolean(REQUEST, true);
            }
            visible = file;
            int percent = (int) (done * 100.0 / total);
            try {
                manager.notify(DOWNLOADS, account, card.setProgress(100, percent, false)
                        .setContentText(percent + "%").setShortCriticalText(percent + "%").build());
            } catch (SecurityException denied) {
                clear(account);
            }
        }

        public void finish(int account, String file) {
            if (starts.isEmpty()) return;
            starts.remove(file);
            if (file != null && file.equals(visible)) clear(account);
        }

        private void clear(int account) {
            if (visible != null) manager.cancel(DOWNLOADS, account);
            visible = null;
            nextUpdate = 0;
        }

        public void reset(int account) {
            starts.clear();
            clear(account);
        }
    }
}
