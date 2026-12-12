package app.nebulagram.ui;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import org.telegram.messenger.ApplicationLoader;

/** All HTTPS opens are intercepted in this disposable JVM. No sockets or real data. */
public final class GeminiRouteCheck {
    private static int assertions;
    private static void check(boolean ok) {
        assertions++;
        if (!ok) throw new AssertionError("Gemini routing assertion " + assertions);
    }
    private interface Attempt { void run() throws Exception; }
    private static void rejects(Attempt action) throws Exception {
        try { action.run(); throw new AssertionError("Expected invalid route"); }
        catch (IOException expected) { check(!expected.getMessage().contains("fixture")); }
    }
    private static String next = "{}";
    private static int code = 200;
    private static final List<Fake> requests = new ArrayList<>();
    private static final Proxy http = new Proxy(Proxy.Type.HTTP, InetSocketAddress.createUnresolved("qa.invalid", 8080));
    private static Proxy selected = Proxy.NO_PROXY;
    private static class Fake extends HttpURLConnection {
        final Proxy proxy;
        Fake(URL u, Proxy via) { super(u); proxy = via; requests.add(this); }
        public void connect() { }
        public void disconnect() { }
        public boolean usingProxy() { return proxy != null; }
        public OutputStream getOutputStream() { return new ByteArrayOutputStream(); }
        public InputStream getInputStream() { return new ByteArrayInputStream(next.getBytes(StandardCharsets.UTF_8)); }
        public int getResponseCode() { return code; }
        public String getHeaderField(String name) { return "Location".equals(name) ? "https://unrelated.invalid/" : null; }
    }
    private static void verify(String url, String key, Proxy via) {
        Fake r = requests.get(requests.size()-1);
        check(r.getURL().toString().equals(url));
        check(!url.contains(key) && r.getRequestProperty("x-goog-api-key").equals(key));
        check(r.getRequestProperty("Authorization")==null && !r.getInstanceFollowRedirects());
        check(Objects.equals(r.proxy, via));
    }
    public static void main(String[] args) throws Exception {
        URL.setURLStreamHandlerFactory(s -> {
            if (s.equals("http")) throw new AssertionError("Plain HTTP");
            if (!s.equals("https")) return null;
            return new URLStreamHandler() {
                protected URLConnection openConnection(URL u) { return new Fake(u, null); }
                protected URLConnection openConnection(URL u, Proxy p) { return new Fake(u, p); }
            };
        });
        ProxySelector.setDefault(new ProxySelector() {
            public List<Proxy> select(URI uri) { return Arrays.asList(selected, http); }
            public void connectFailed(URI uri, SocketAddress address, IOException failure) { throw new AssertionError("Real network"); }
        });
        String google = NebulaGeminiRoute.GOOGLE, mirror = "https://mirror.invalid:8443/tenant/v1beta";
        String original = "fixture-native", privateKey = "fixture-mirror";
        check(NebulaGeminiRoute.normalize("").equals(google));
        check(NebulaGeminiRoute.normalize("https://MIRROR.invalid:443/").equals("https://mirror.invalid/v1beta"));
        for (String bad : new String[]{"http://untrusted.invalid", "https://fixture@mirror.invalid", "https://a:b@mirror.invalid",
                "https://mirror.invalid/?key=fixture", "https://mirror.invalid#", "https://mirror.invalid//x", "https://mirror.invalid/path/..",
                "https://mirror.invalid/%2e%2e", "https://mirror.invalid:99999", "https://mirror.invalid/\\bad", "https://127.0.0.1",
                "https://localhost", "https://u.local", "https://hi.invalid\r\nhost:host.invalid"}) {
            rejects(()->NebulaGeminiRoute.normalize(bad));
        }
        rejects(()->NebulaGeminiRoute.updated(original, "", mirror, false));
        rejects(()->NebulaGeminiRoute.updated(original, original, mirror, false));
        rejects(()->NebulaGeminiRoute.updated(original, privateKey, mirror + "/" + original, false));
        rejects(()->NebulaGeminiRoute.updated("", "fixture\nother", mirror, false));
        rejects(()->NebulaGeminiRoute.updated("", privateKey, mirror + "/" + privateKey, false));
        String record = NebulaGeminiRoute.updated(original, privateKey, mirror + "/", false);
        check(!record.contains(original));
        rejects(()->NebulaGeminiRoute.updated(record, "", "", false));
        rejects(()->NebulaGeminiRoute.updated(record, "", mirror.replace("8443","8444"), false));
        rejects(()->NebulaGeminiRoute.updated(record, "", mirror + "/other", false));
        rejects(()->NebulaGeminiRoute.read("NG-GEMINI-1\n9\nhttps://mirror.invalid\nfixture"));
        check(NebulaGeminiRoute.updated(record, original, "", false).equals(original));
        String strict = NebulaGeminiRoute.updated(record, "", mirror, true);
        check(NebulaGeminiRoute.read(strict).requireProxy);
        NebulaAiClient ai=new NebulaAiClient();
        ai.models(2, mirror, original); // A legacy custom endpoint cannot redirect a Google key.
        verify(google + "/models", original, null);
        int start = requests.size();
        rejects(()->ai.models(2, "", strict)); check(requests.size()==start);
        selected = http;
        ai.models(2, "https://old.invalid", strict); verify(mirror + "/models", privateKey, http);
        next = "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"OK\"}]},\"finishReason\":\"STOP\"}]}";
        check(ai.generate(2, "", strict, "models/test", "", "sample").equals("OK"));
        verify(mirror+"/models/test:generateContent", privateKey, http);
        next = "data: " + next + "\r\n\r\n";
        check(ai.generate(2,"",record,"test","","sample",new NebulaAiClient.Options(true,false,.5), ignored -> {}).equals("OK"));
        verify(mirror+"/models/test:streamGenerateContent?alt=sse",privateKey,null);
        File file = File.createTempFile("gemini-check",".ogg");
        try {
            Files.write(file.toPath(),new byte[]{0,1,2});
            next = "{\"status\":\"completed\",\"outputs\":[{\"type\":\"text\",\"text\":\"OK\"}]}";
            NebulaAudioClient.Configuration config = new NebulaAudioClient.Configuration(2,strict,"example-model","Kore","neutral",1.0);
            check(new NebulaAudioClient().transcribe(config,file,"audio/ogg").equals("OK"));
            verify(mirror+"/interactions",privateKey,http);
            check(ai.transcribe(2,"",record,"example-model",file,"audio/ogg").equals("OK"));
            verify(mirror+"/interactions",privateKey,null);
        } finally { Files.deleteIfExists(file.toPath()); }
        start = requests.size(); code = 307;
        rejects(()->ai.models(2,"",record)); check(requests.size()==start+1);
        verify(mirror+"/models",privateKey,null);
        rejects(()->ai.models(3,"https://other.invalid",record)); check(requests.size()==start+1);
        NebulaAiServices.Service first = NebulaAiServices.save("","Native",2,"","model",original);
        NebulaAiServices.Service second = NebulaAiServices.save("","Remote",2,"","model",record);
        NebulaAiServices.select(first.id); check(NebulaAiSecrets.read(2).equals(original));
        NebulaAiServices.select(second.id); check(NebulaAiSecrets.read(2).equals(record));
        NebulaAiServices.select(first.id); check(NebulaAiSecrets.read(2).equals(original));
        String profiles = ApplicationLoader.applicationContext.getSharedPreferences("nebula_ai_services",0).getString("profiles","");
        check(!profiles.contains("fixture") && !profiles.contains("mirror.invalid"));
        NebulaAiServices.delete(second.id); check(NebulaAiServices.key(second.id).isEmpty());
        System.out.println("Gemini: "+assertions+" local checks passed: HTTPS, isolated service credentials, model catalog, generation, SSE, audio, system proxy, no redirect");
    }
}
