package app.nebulagram.ui;

import static app.nebulagram.ui.NebulaText.text;
import android.content.Context;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.widget.EditText;
import java.io.IOException;

/** The editor deliberately never puts an old key into a text field. */
final class NebulaGeminiEditor {
    private final EditText base;
    private final NebulaRow proxy;
    private boolean enabled;
    interface Saved { String load() throws Exception; }
    NebulaGeminiEditor(Context c, NebulaCard card, Saved saved, Runnable clearKey, Runnable cancel) {
        NebulaGeminiRoute old = null;
        try {
            String record = saved.load();
            if (record != null && !record.isEmpty()) old = NebulaGeminiRoute.read(record);
        } catch (Exception ignored) {
            // A failed read must never reuse a stale address or credential; re-read on save.
        }
        base = NebulaFormUi.cardField(c, text("Base URL · пусто для Google", "Base URL · blank for Google"), 1, 1000);
        base.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        base.setSingleLine(true); base.setSaveEnabled(false);
        if (old != null && !NebulaGeminiRoute.GOOGLE.equals(old.base)) base.setText(old.base);
        card.add(base);
        enabled = old != null && old.requireProxy;
        proxy = new NebulaRow(c).title(text("Системный прокси", "System proxy"))
            .subtitle(text("Требовать HTTP-прокси для Gemini", "Require an HTTP proxy for Gemini"), false)
            .trailing(NebulaRow.TRAIL_SWITCH).checked(enabled).withClick(v -> {
                enabled = ((NebulaRow) v).toggleChecked(); cancel.run();
            });
        card.add(proxy);
        card.add(NebulaFormUi.note(c, text(
            "Зеркало получит запросы, включая перевод и аудио этого сервиса. Используйте доверенный HTTPS-адрес, например https://ai.example/v1beta, и отдельный ключ. Очистите адрес и введите ключ Google для возврата. Если прокси обязателен, без него запрос не начнётся.",
            "A mirror receives this service’s requests, including translations and audio. Use a trusted HTTPS base, e.g. https://ai.example/v1beta, and a separate key. Clear the address and enter a Google key to reset. When required, a missing system proxy blocks the request.")));
        base.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            public void onTextChanged(CharSequence s, int start, int before, int count) { }
            public void afterTextChanged(Editable s) { clearKey.run(); cancel.run(); }
        });
    }
    void reset() { base.setText(""); enabled = false; proxy.checked(false); }
    String credential(String saved, String entered) throws IOException {
        return NebulaGeminiRoute.updated(saved, entered, base.getText().toString(), enabled);
    }
}
