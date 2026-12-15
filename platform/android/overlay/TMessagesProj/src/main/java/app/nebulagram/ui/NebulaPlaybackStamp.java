package app.nebulagram.ui;

import java.util.Locale;
import java.util.regex.Pattern;

/** Only plain ASCII timecodes recognized by the stock Telegram reply parser. */
public final class NebulaPlaybackStamp {
    private NebulaPlaybackStamp() {}

    private static final Pattern VALID = Pattern.compile("[0-9]{1,6}|(?:[0-9]{1,2}:)?[0-9]{1,2}:[0-5][0-9]");

    public static int parse(String value, double duration) {
        if (value == null || value.length() > 16 || !(duration > 0) || Double.isInfinite(duration)) return -1;
        String text = value.trim();
        if (!VALID.matcher(text).matches()) return -1;
        String[] parts = text.split(":");
        int seconds = 0;
        for (int i = 0; i < parts.length; i++) {
            int part = Integer.parseInt(parts[i]);
            if (i > 0 && (parts[i].length() != 2 || part >= 60)) return -1;
            seconds = seconds * 60 + part;
        }
        return seconds < duration && seconds < 360000 ? seconds : -1;
    }

    public static int fromSeek(double duration, float progress) {
        if (!(duration > 0) || Double.isInfinite(duration) || !(progress >= 0f && progress <= 1f)) return -1;
        double seconds = Math.min(Math.floor(duration * progress), Math.ceil(duration) - 1);
        return seconds >= 0 && seconds < 360000 ? (int) seconds : -1;
    }

    public static String format(int seconds) {
        return seconds < 3600
                ? String.format(Locale.US, "%d:%02d", seconds / 60, seconds % 60)
                : String.format(Locale.US, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60);
    }
}
