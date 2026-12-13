package app.nebulagram.ui;

/** Official checkout. No Telegram ID or account context is added to the URL. */
public final class NebulaDonation {
    private static final String OFFICIAL_SUPPORT_URL = "https://nebulaguard.org/systems/nebulagram/support/";

    private NebulaDonation() { }

    public static String link() {
        return OFFICIAL_SUPPORT_URL;
    }
}
