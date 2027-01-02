package app.nebulagram.ui;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** User-selected files only. Pin the source revision and check bytes before installation. */
final class NebulaGoogleFonts {
    private static final String BASE = "https://raw.githubusercontent.com/google/fonts/d50d12f162efc7bde4ce60f64b03949c56c9f317/ofl/";
    static final String[] NAMES = {"Inter", "Manrope", "Montserrat", "Onest", "Nunito", "Rubik", "Roboto Condensed", "Noto Sans"};
    private static final String[] PATHS = {
            "inter/Inter%5Bopsz%2Cwght%5D.ttf",
            "manrope/Manrope%5Bwght%5D.ttf",
            "montserrat/Montserrat%5Bwght%5D.ttf",
            "onest/Onest%5Bwght%5D.ttf",
            "nunito/Nunito%5Bwght%5D.ttf",
            "rubik/Rubik%5Bwght%5D.ttf",
            "robotocondensed/RobotoCondensed%5Bwght%5D.ttf",
            "notosans/NotoSans%5Bwdth%2Cwght%5D.ttf"
    };
    private static final String[] DIGESTS = {
            "29160a80ff49ddcab2c97711247e08b1fab27a484a329ce8b813d820dc559031",
            "3ae11c49db0455a3cc33e37d380f20fdb8c7f8b41dc07625c177e3d87a9d6ae6",
            "0f7b311b2f3279e4eef9b2f968bcdbab6e28f4daeb1f049f4f278a902bcd82f7",
            "966c5c29b4755da84b6854d5c21dd4eaa2420225d0e9874de602de176d4a9f31",
            "bb55a5ca5c2042335b3991af27c4d0705d0ef41cac6164ac737fd8f2a1e85207",
            "1b3a7437ba2af80e465e773ed60c5036d1ba6ace492d89046dbcf18fb31e4e88",
            "dace262afcee68a5276f200d8026c57221735c0118ab5fda8c2c0d3dc409a8d0",
            "bfb7bb691513f12e734dc346c03a03f784912432d7e3fa8e56efcf906fe86b3d"
    };

    static String load(int index) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(BASE + PATHS[index]).openConnection();
        connection.setInstanceFollowRedirects(false);
        connection.setConnectTimeout(12000);
        connection.setReadTimeout(20000);
        try {
            if (connection.getResponseCode() != 200) throw new IOException("Font unavailable");
            try (InputStream stream = connection.getInputStream()) {
                return NebulaFont.install(stream, DIGESTS[index]);
            }
        } finally {
            connection.disconnect();
        }
    }
}
