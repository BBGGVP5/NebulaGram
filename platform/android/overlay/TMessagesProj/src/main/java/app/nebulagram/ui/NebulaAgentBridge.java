package app.nebulagram.ui;

import android.net.LocalServerSocket;
import android.net.LocalSocket;
import org.telegram.messenger.SharedConfig;
import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.LaunchActivity;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

/** Opt-in local bridge for the authorized ADB shell. No TCP listener on the phone. */
final class NebulaAgentBridge {
    private static volatile LocalServerSocket server;
    private static String target;
    static JSONObject pending;
    static String question, answer, requestId;

    static void ask(String text) {
        requestId = java.util.UUID.randomUUID().toString();
        target = NebulaAddons.prefs().getString("mcp_target", "mcp");
        question = text;
        answer = null;
    }
    static Runnable changed;

    private NebulaAgentBridge() {}

    static boolean running() { return server != null; }

    static void restore() {
        if (running() || !NebulaAddons.prefs().getBoolean("mcp_enabled", false)) return;
        try { start(); } catch (IOException | SecurityException ignored) {}
    }

    private static void start() throws IOException {
        LocalServerSocket socket = new LocalServerSocket("nebulagram.mcp");
        server = socket;
        new Thread(() -> listen(socket), "NebulaMCP").start();
    }

    static void toggle() throws IOException {
        if (running()) {
            NebulaAddons.prefs().edit().putBoolean("mcp_enabled", false).apply();
            stop(server);
        } else {
            start();
            NebulaAddons.prefs().edit().putBoolean("mcp_enabled", true).apply();
        }
    }

    private static void stop(LocalServerSocket socket) {
        if (server != socket) return;
        server = null;
        question = answer = requestId = target = null;
        pending = null;
        try { android.system.Os.shutdown(socket.getFileDescriptor(), android.system.OsConstants.SHUT_RDWR); }
        catch (Exception ignored) {}
        try { socket.close(); } catch (IOException ignored) {}
        if (changed != null) changed.run();
    }

    private static void listen(LocalServerSocket socket) {
        try {
            while (socket == server) {
                LocalSocket peer = socket.accept();
                try (LocalSocket client = peer) {
                    if (client.getPeerCredentials().getUid() != 2000) continue;
                    client.setSoTimeout(2500);
                    InputStream input = client.getInputStream();
                    ByteArrayOutputStream line = new ByteArrayOutputStream();
                    int b;
                    while ((b = input.read()) != -1 && b != '\n' && line.size() <= 16384) line.write(b);
                    if (b != '\n' || line.size() > 16384) continue;
                    JSONObject request = new JSONObject(line.toString("UTF-8"));
                    FutureTask<JSONObject> task = new FutureTask<>(() -> handle(socket, request));
                    AndroidUtilities.runOnUIThread(task);
                    JSONObject result = task.get(3, TimeUnit.SECONDS);
                    client.getOutputStream().write((result.toString() + "\n").getBytes(StandardCharsets.UTF_8));
                } catch (Exception ignored) {
                    // A broken client must not close other sessions.
                }
            }
        } catch (IOException ignored) {
        } finally {
            AndroidUtilities.runOnUIThread(() -> stop(socket));
        }
    }

    private static JSONObject handle(LocalServerSocket socket, JSONObject request) throws Exception {
        JSONObject result = new JSONObject();
        if (!running() || server != socket) return result.put("error", "Session ended");
        BaseFragment screen = LaunchActivity.getLastFragment();
        if (SharedConfig.appLocked || SharedConfig.isWaitingForPasscodeEnter || screen == null || screen.getFragmentView() == null || !screen.getFragmentView().hasWindowFocus()) {
            return result.put("error", "Open NebulaGram in the foreground");
        }
        switch (request.optString("name")) {
            case "nebula_context":
                String kind = screen instanceof org.telegram.ui.ChatActivity ? "chat"
                        : screen instanceof org.telegram.ui.ProfileActivity ? "profile"
                        : screen instanceof org.telegram.ui.DialogsActivity ? "chat_list"
                        : screen instanceof NebulaAiFragment ? "assistant"
                        : screen instanceof NebulaAddonsFragment ? "add_ons"
                        : screen.getFragmentView() instanceof NebulaSettingsLayout ? "settings" : "other";
                return result.put("screen", kind).put("app", "NebulaGram Android")
                        .put("addon_format", NebulaAddons.SCHEMA)
                        .put("switch_style", NebulaAppearance.switchStyle()).put("avatar_shape", NebulaShape.avatarShape())
                        .put("shape_roundness", NebulaShape.roundness()).put("liquid_animations", NebulaAppearance.liquidAnimations());
            case "nebula_request":
                if (question == null || answer != null) return result.put("status", "No pending request");
                return result.put("id", requestId).put("question", question).put("target", target);
            case "nebula_reply":
                JSONObject args = request.optJSONObject("arguments");
                if (args == null || requestId == null || !requestId.equals(args.optString("id")) || answer != null) {
                    return result.put("error", "Request expired or already answered");
                }
                String reply = args.optString("text").trim();
                if (reply.isEmpty() || reply.length() > 4000) return result.put("error", "Expected 1..4000 characters");
                answer = reply;
                if (pending == null) {
                    try { pending = NebulaAddons.parse(reply); }
                    catch (Exception ignored) { /* A regular answer has no installable preset. */ }
                }
                if (changed != null) changed.run();
                return result.put("status", "Reply available on device");
            case "nebula_propose":
                if (pending != null) return result.put("error", "Review the previous suggestion first");
                try { pending = NebulaAddons.parse(request.getJSONObject("arguments").toString()); }
                catch (Exception e) { return result.put("error", NebulaAddons.SCHEMA); }
                if (changed != null) changed.run();
                return result.put("status", "Awaiting review in AI > Add-ons and MCP");
            default: return result.put("error", "Unknown tool");
        }
    }
}
