package app.nebulagram.ui;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Only the peer lookup uses the handle. Message search keeps the original query. */
public final class NebulaPeerSearch {
    private NebulaPeerSearch() {}

    private static final Pattern HANDLE = Pattern.compile(
            "(?i)(?:@|(?:https?://)?(?:t\\.me|telegram\\.me)/)([a-z][a-z0-9_]{0,31})/?");

    public static String handle(String query) {
        if (query == null || query.length() > 64) return query;
        Matcher match = HANDLE.matcher(query);
        return match.matches() ? match.group(1) : query;
    }
}
