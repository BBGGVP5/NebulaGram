package app.nebulagram.ui;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.Proxy;
import java.net.ProxySelector;
import java.net.URI;
import java.net.URL;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Route and key form ONE encrypted service record. Never store this value in preferences.
 * The legacy single-line Google key cannot be paired with a pasted or stale custom endpoint.
 * Embedded newlines deliberately make a route record invalid as an HTTP header. */
final class NebulaGeminiRoute {
    static final String GOOGLE = "https://generativelanguage.googleapis.com/v1beta";
    private static final String MAGIC = "NG-GEMINI-1\n";
    private static final Pattern ROOT = Pattern.compile(
        "https://([a-zA-Z0-9.-]+)(?::([1-9][0-9]{0,4}))?((?:/[a-zA-Z0-9._~-]+)*/?)");
    final String base, key;
    final boolean requireProxy;
    private NebulaGeminiRoute(String base, String key, boolean requireProxy) {
        this.base = base; this.key = key; this.requireProxy = requireProxy;
    }
    static String normalize(String value) throws IOException {
        String text = value.trim();
        if (text.isEmpty()) return GOOGLE;
        if (text.length() > 1000) throw invalid();
        Matcher m = ROOT.matcher(text);
        if (!m.matches()) throw invalid();
        String host = m.group(1).toLowerCase(Locale.ROOT);
        String[] parts = host.split("\\.", -1);
        if (host.length() > 253 || parts.length < 2 || !parts[parts.length - 1].matches("[a-z][a-z0-9-]*")
                || host.endsWith(".localhost") || host.endsWith(".local")) throw invalid();
        for (String p : parts)
            if (p.isEmpty() || p.length() > 63 || p.startsWith("-") || p.endsWith("-")) throw invalid();
        int port = m.group(2) == null ? 443 : Integer.parseInt(m.group(2));
        if (port > 65535) throw invalid();
        String path = m.group(3);
        if (path.endsWith("/")) path = path.substring(0, path.length()-1);
        for (String segment : path.split("/")) if (segment.equals(".") || segment.equals("..")) throw invalid();
        return "https://" + host + (port == 443 ? "" : ":" + port) + (path.isEmpty() ? "/v1beta" : path);
    }
    private static IOException invalid() { return new IOException("Invalid Gemini connection"); }
    private static void validateKey(String key, String base) throws IOException {
        if (key.isEmpty() || key.length() > 10000 || key.length() >= 8 && base.contains(key)) throw invalid();
        for (int i = 0; i < key.length(); i++) if (key.charAt(i) < 33 || key.charAt(i) > 126) throw invalid();
    }
    static NebulaGeminiRoute read(String record) throws IOException {
        if (record == null) throw invalid();
        if (!record.startsWith(MAGIC)) {
            validateKey(record, GOOGLE);
            return new NebulaGeminiRoute(GOOGLE, record, false);
        }
        String[] fields = record.split("\n", -1);
        if (fields.length != 4 || !(fields[1].equals("0") || fields[1].equals("1"))
                || !normalize(fields[2]).equals(fields[2])) throw invalid();
        validateKey(fields[3], fields[2]);
        return new NebulaGeminiRoute(fields[2], fields[3], fields[1].equals("1"));
    }
    static String updated(String saved, String entered, String address, boolean proxy) throws IOException {
        String base = normalize(address), key = entered.trim();
        NebulaGeminiRoute prior = saved == null || saved.isEmpty() ? null : read(saved);
        if (prior != null && !prior.base.equals(base)
                && (key.isEmpty() || prior.key.equals(key) || prior.key.length() >= 8 && base.contains(prior.key))) throw invalid();
        if (key.isEmpty() && prior != null) key = prior.key;
        if (key.isEmpty() && GOOGLE.equals(base) && !proxy) return "";
        validateKey(key, base);
        if (GOOGLE.equals(base) && !proxy) return key;
        String packed = MAGIC + (proxy ? "1" : "0") + "\n" + base + "\n" + key;
        if (packed.length() > 10000) throw invalid();
        return packed;
    }
    HttpURLConnection connect(String googleUrl) throws IOException {
        if (!googleUrl.startsWith(GOOGLE + "/")) throw invalid();
        URL target = new URL(base + googleUrl.substring(GOOGLE.length()));
        if (!requireProxy) return (HttpURLConnection) target.openConnection();
        ProxySelector selector = ProxySelector.getDefault();
        List<Proxy> proxies = selector == null ? null : selector.select(URI.create(base));
        // Respect OS exclusions. Never skip a DIRECT result to reach an arbitrary later proxy.
        if (proxies == null || proxies.isEmpty() || proxies.get(0) == null || proxies.get(0).type() != Proxy.Type.HTTP)
            throw new IOException("System HTTP proxy required for Gemini");
        return (HttpURLConnection) target.openConnection(proxies.get(0));
    }
}
