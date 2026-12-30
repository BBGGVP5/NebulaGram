package app.nebulagram.ui;

import org.telegram.tlgen.*;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.TLRPC;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;

/**
 * Local per-dialog daily chat streak tracker with pure-Java state transitions
 * (directly testable without the Android runtime).
 */
public final class NebulaStreaks {
    private static final String PREFS = "nebulagram";
    private static final String KEY_ENABLED = "chat_streaks";
    private static final String STORE = "nebula_streaks";
    public static final long RESTORE_WINDOW_DAYS = 3L;

    public static final class State {
        public final int currentDays;
        public final int bestDays;
        public final long lastDay;
        public final long firstDay;
        public final int previousDays;
        public final long weekStartDay;
        public final int[] weekCounts;

        public State(int currentDays, int bestDays, long lastDay, long firstDay,
                     int previousDays, long weekStartDay, int[] weekCounts) {
            this.currentDays = Math.max(0, currentDays);
            this.bestDays = Math.max(this.currentDays, bestDays);
            this.lastDay = Math.max(0L, lastDay);
            this.firstDay = Math.max(0L, firstDay);
            this.previousDays = Math.max(0, previousDays);
            this.weekStartDay = Math.max(0L, weekStartDay);
            this.weekCounts = new int[7];
            if (weekCounts != null) {
                for (int i = 0; i < 7 && i < weekCounts.length; i++) {
                    this.weekCounts[i] = Math.max(0, weekCounts[i]);
                }
            }
        }

        public static State empty() {
            return new State(0, 0, 0L, 0L, 0, 0L, new int[7]);
        }
    }

    private NebulaStreaks() { }

    public static int milestoneTier(int days) {
        if (days >= 100) return 4;
        if (days >= 50) return 3;
        if (days >= 20) return 2;
        if (days >= 10) return 1;
        return 0;
    }

    public static int tierColor(int tier) {
        switch (tier) {
            case 4: return 0xFFF59E0B; // Gold
            case 3: return 0xFFA855F7; // Purple
            case 2: return 0xFF22C55E; // Green
            case 1: return 0xFF3B82F6; // Blue
            default: return 0xFF64748B; // Slate
        }
    }

    public static String tierLabel(int tier, boolean russian) {
        switch (tier) {
            case 4: return russian ? "100+ Золото" : "100+ Gold";
            case 3: return russian ? "50+ Пурпурный" : "50+ Purple";
            case 2: return russian ? "20+ Изумрудный" : "20+ Green";
            case 1: return russian ? "10+ Синий" : "10+ Blue";
            default: return russian ? "Старт" : "Starter";
        }
    }

    public static boolean canRestore(State state, long todayDay) {
        return state != null
                && state.previousDays > 0
                && state.currentDays <= 1
                && state.lastDay > 0
                && todayDay >= state.lastDay
                && (todayDay - state.lastDay) <= RESTORE_WINDOW_DAYS;
    }

    /** Returns live display streak count accounting for missed days. */
    public static int liveDays(State state, long todayDay) {
        if (state == null || state.currentDays <= 0 || state.lastDay <= 0) {
            return 0;
        }
        return (todayDay - state.lastDay) <= 1 ? state.currentDays : 0;
    }

    /** Advances state with a message on {@code msgDay} (epoch day) and {@code dayOfWeekMon0} in 0..6. */
    public static State applyMessage(State state, long msgDay, int dayOfWeekMon0) {
        State s = state == null ? State.empty() : state;
        int dow = Math.max(0, Math.min(6, dayOfWeekMon0));
        long weekStart = msgDay - dow;
        int[] counts = new int[7];
        if (s.weekStartDay == weekStart) {
            System.arraycopy(s.weekCounts, 0, counts, 0, 7);
        }
        counts[dow]++;

        long first = s.firstDay == 0 ? msgDay : Math.min(s.firstDay, msgDay);
        int current = s.currentDays;
        int previous = s.previousDays;
        long last = s.lastDay;

        if (last == 0) {
            current = 1;
            previous = 0;
            last = msgDay;
        } else if (msgDay < last) {
            // Historical backfill never rewinds the active streak.
        } else if (msgDay == last) {
            if (current == 0) current = 1;
        } else if (msgDay == last + 1) {
            current = Math.max(1, current) + 1;
            previous = 0;
            last = msgDay;
        } else {
            // Missed at least one day: preserve previous streak for grace restore.
            if (current >= 2) {
                previous = current;
            }
            current = 1;
            last = msgDay;
        }
        int best = Math.max(s.bestDays, current);
        return new State(current, best, last, first, previous, weekStart, counts);
    }

    public static State applyRestore(State state, long todayDay) {
        if (!canRestore(state, todayDay)) {
            return state == null ? State.empty() : state;
        }
        int restored = state.previousDays + 1;
        int best = Math.max(state.bestDays, restored);
        return new State(restored, best, Math.max(state.lastDay, todayDay),
                state.firstDay, 0, state.weekStartDay, state.weekCounts);
    }

    public static State applyBreak(State state) {
        if (state == null) {
            return State.empty();
        }
        return new State(0, state.bestDays, state.lastDay, state.firstDay, 0, state.weekStartDay, state.weekCounts);
    }

    /** Compact serialization: current|best|last|first|prev|weekStart|c0,c1,c2,c3,c4,c5,c6 */
    public static String encode(State state) {
        State s = state == null ? State.empty() : state;
        StringBuilder sb = new StringBuilder(64);
        sb.append(s.currentDays).append('|')
                .append(s.bestDays).append('|')
                .append(s.lastDay).append('|')
                .append(s.firstDay).append('|')
                .append(s.previousDays).append('|')
                .append(s.weekStartDay).append('|');
        for (int i = 0; i < 7; i++) {
            if (i > 0) sb.append(',');
            sb.append(s.weekCounts[i]);
        }
        return sb.toString();
    }

    public static State decode(String raw) {
        if (raw == null || raw.isEmpty()) {
            return State.empty();
        }
        try {
            String[] parts = raw.split("\\|");
            if (parts.length != 7) return State.empty();
            int current = Integer.parseInt(parts[0]);
            int best = Integer.parseInt(parts[1]);
            long last = Long.parseLong(parts[2]);
            long first = Long.parseLong(parts[3]);
            int prev = Integer.parseInt(parts[4]);
            long weekStart = Long.parseLong(parts[5]);
            String[] cParts = parts[6].split(",");
            int[] counts = new int[7];
            for (int i = 0; i < 7 && i < cParts.length; i++) {
                counts[i] = Integer.parseInt(cParts[i]);
            }
            return new State(current, best, last, first, prev, weekStart, counts);
        } catch (RuntimeException ignored) {
            return State.empty();
        }
    }

    // --- Android storage and UI helpers -------------------------------------

    public static boolean enabled() {
        Context c = ApplicationLoader.applicationContext;
        return c == null || c.getSharedPreferences(PREFS, 0).getBoolean(KEY_ENABLED, true);
    }

    public static void setEnabled(boolean value) {
        Context c = ApplicationLoader.applicationContext;
        if (c != null) {
            c.getSharedPreferences(PREFS, 0).edit().putBoolean(KEY_ENABLED, value).apply();
        }
    }

    private static SharedPreferences store() {
        return ApplicationLoader.applicationContext.getSharedPreferences(STORE, 0);
    }

    private static String key(int account, long dialogId) {
        return account + "_" + dialogId;
    }

    public static long todayEpochDay() {
        return epochDay(System.currentTimeMillis());
    }

    private static long epochDay(long millis) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(millis);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return Math.round((cal.getTimeInMillis() + cal.get(Calendar.ZONE_OFFSET) + cal.get(Calendar.DST_OFFSET)) / 86_400_000.0);
    }

    private static int dayOfWeekMon0(long millis) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(millis);
        int dow = cal.get(Calendar.DAY_OF_WEEK); // Sun=1, Mon=2..Sat=7
        return (dow + 5) % 7;
    }

    public static State get(int account, long dialogId) {
        if (ApplicationLoader.applicationContext == null || dialogId <= 0) {
            return State.empty();
        }
        return decode(store().getString(key(account, dialogId), ""));
    }

    private static void save(int account, long dialogId, State state) {
        store().edit().putString(key(account, dialogId), encode(state)).apply();
    }

    public static void onMessages(int account, long dialogId, ArrayList<MessageObject> messages) {
        if (!enabled() || dialogId <= 0 || messages == null || messages.isEmpty()) {
            return;
        }
        if (dialogId == UserConfig.getInstance(account).getClientUserId()) {
            return;
        }
        TLGen_User user = MessagesController.getInstance(account).getUser(dialogId);
        if (user != null && user.bot) {
            return;
        }
        State state = get(account, dialogId);
        boolean changed = false;
        for (int i = 0; i < messages.size(); i++) {
            MessageObject msg = messages.get(i);
            if (msg == null || msg.messageOwner == null || msg.messageOwner.date <= 0) continue;
            long ms = msg.messageOwner.date * 1000L;
            State next = applyMessage(state, epochDay(ms), dayOfWeekMon0(ms));
            state = next;
            changed = true;
        }
        if (changed) {
            save(account, dialogId, state);
        }
    }

    public static State restore(int account, long dialogId) {
        State updated = applyRestore(get(account, dialogId), todayEpochDay());
        save(account, dialogId, updated);
        return updated;
    }

    public static State breakStreak(int account, long dialogId) {
        State updated = applyBreak(get(account, dialogId));
        save(account, dialogId, updated);
        return updated;
    }

    public static State samplePreviewState() {
        long today = todayEpochDay();
        return new State(1, 52, today - 2, today - 140, 24, today - dayOfWeekMon0(System.currentTimeMillis()),
                new int[]{12, 19, 8, 27, 15, 22, 6});
    }

    static int[] currentWeek(State state, long today) {
        long monday = today - (today + 3) % 7;
        return state.weekStartDay == monday ? state.weekCounts : new int[7];
    }

    public static String formatStartDate(long firstEpochDay) {
        if (firstEpochDay <= 0) {
            return NebulaText.text("Ещё не начато", "Not started yet");
        }
        Date date = new Date(firstEpochDay * 86_400_000L);
        SimpleDateFormat format = new SimpleDateFormat("d MMM yyyy", LocaleController.getInstance().getCurrentLocale());
        format.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
        return format.format(date);
    }

    static boolean russian() {
        return "ru".equals(LocaleController.getInstance().getCurrentLocale().getLanguage());
    }

    public static String dayCount(int days) {
        if (!russian()) return days + (days == 1 ? " day" : " days");
        int units = days % 10, lastTwo = days % 100;
        if (lastTwo >= 11 && lastTwo <= 14) return days + " дней";
        if (units == 1) return days + " день";
        return days + (units >= 2 && units <= 4 ? " дня" : " дней");
    }

    public static String profileRowText(int account, long dialogId) {
        State s = get(account, dialogId);
        long today = todayEpochDay();
        int live = liveDays(s, today);
        if (live > 0) {
            return dayCount(live) + NebulaText.text(" подряд", " in a row");
        }
        if (canRestore(s, today)) {
            return NebulaText.text("Восстановить: ", "Restore: ") + dayCount(s.previousDays);
        }
        return s.bestDays > 0
                ? NebulaText.text("Рекорд: ", "Record: ") + dayCount(s.bestDays)
                : NebulaText.text("Начать стрик", "Start a streak");
    }

    public static String profileRowSubtext(int account, long dialogId) {
        State s = get(account, dialogId);
        int tier = milestoneTier(Math.max(s.currentDays, s.bestDays));
        return NebulaText.text("Стрик общения · ", "Chat streak · ")
                + tierLabel(tier, russian());
    }

    public static int badgeColor(State state) {
        int days = Math.max(state.currentDays, state.bestDays);
        return tierColor(milestoneTier(days));
    }

    public static int safeColorAlpha(int color, int alpha) {
        return Color.argb(Math.max(0, Math.min(255, alpha)), Color.red(color), Color.green(color), Color.blue(color));
    }
}
