package app.nebulagram.ui;

/** An exact Telegram ID copied from a profile. Zero means ordinary text. */
public final class NebulaPeerId {
    private NebulaPeerId() {}

    public static long parse(String query) {
        if (query == null || query.length() > 64) return 0;
        String s = query.trim();
        if (s.regionMatches(true, 0, "id:", 0, 3)) s = s.substring(3).trim();
        boolean chat = s.startsWith("-");
        StringBuilder digits = new StringBuilder();
        for (int i = chat ? 1 : 0; i < s.length(); ++i) {
            char c = s.charAt(i);
            if (c == ' ' || c == 0xa0 || c == 0x202f || c == 0x2009) continue;
            if (c < '0' || c > '9' || digits.length() == 16) return 0;
            digits.append(c);
        }
        if (digits.length() == 0 || digits.charAt(0) == '0') return 0;
        long id = Long.parseLong(digits.toString());
        if (id > 0xfffffffffffffL) return 0;
        return chat ? -id : id;
    }
}
