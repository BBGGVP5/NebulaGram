package app.nebulagram.ui;

import static app.nebulagram.ui.NebulaText.text;
import android.content.Context;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.BaseFragment;
import java.util.ArrayList;

public final class NebulaAiServiceEditorFragment extends BaseFragment {
    private static final int[] PROVIDERS = {0, 2, 1, 5, 6, 3};
    private final String id;
    private int provider = NebulaAiClient.OPENAI;
    private EditText name, endpoint, model, key;
    private NebulaAiServices.Service original;
    private NebulaGeminiEditor gemini;
    private LinearLayout geminiSection;
    private NebulaAiClient loading;
    private boolean destroyed, deck;
    private String session;

    static NebulaAiServiceEditorFragment neuroDeck() {
        NebulaAiServiceEditorFragment editor = new NebulaAiServiceEditorFragment(null);
        editor.deck = true;
        editor.provider = NebulaAiClient.CUSTOM;
        return editor;
    }

    private void login(Context c, EditText email, EditText password, View button) {
        if (loading != null) return;
        String address = email.getText().toString().trim();
        String secret = password.getText().toString();
        if (address.isEmpty() || secret.isEmpty()) return;
        password.setText("");
        session = null;
        button.setEnabled(false);
        NebulaAiClient client = loading = new NebulaAiClient();
        new Thread(() -> {
            String result;
            try { result = client.neuroDeckLogin(address, secret); }
            catch (Exception e) { result = null; }
            String token = result;
            AndroidUtilities.runOnUIThread(() -> {
                if (destroyed || loading != client) return;
                loading = null;
                session = token;
                button.setEnabled(true);
                toast(c, token == null ? text("Не удалось войти в NeuroDeck", "NeuroDeck sign-in failed")
                        : text("Вход выполнен. Выберите модель и сохраните.", "Signed in. Choose a model and save."));
            });
        }, "NeuroDeckLogin").start();
    }
    private boolean audioEditor, speechEditor;
    private java.util.function.Consumer<NebulaAiServices.Service> saved;
    public NebulaAiServiceEditorFragment(String id) { this.id = id; }
    public static NebulaAiServiceEditorFragment forAudio(int provider, boolean speech, java.util.function.Consumer<NebulaAiServices.Service> saved) {
        if (provider != NebulaAiClient.OPENAI && provider != NebulaAiClient.GEMINI) throw new IllegalArgumentException("Unsupported audio provider");
        NebulaAiServiceEditorFragment editor = new NebulaAiServiceEditorFragment(null);
        editor.provider = provider; editor.audioEditor = true; editor.speechEditor = speech; editor.saved = saved; return editor;
    }
    private String initialAudioModel() { return provider == NebulaAiClient.OPENAI ? (speechEditor ? "gpt-4o-mini-tts" : "gpt-4o-mini-transcribe") : (speechEditor ? "gemini-3.8-flash-tts" : "gemini-3.8-flash"); }

    @Override public View createView(Context c) {
        original = id == null ? null : NebulaAiServices.find(id);
        if (original != null) {
            provider = original.provider;
            deck = provider == NebulaAiClient.CUSTOM && NebulaAiClient.NEURODECK.equals(original.endpoint);
        }
        NebulaFormUi.bar(this, actionBar, c, deck ? "NeuroDeck" : original == null ? text("Новый сервис", "New service") : text("Изменить сервис", "Edit service"));
        LinearLayout content = NebulaFormUi.column(c);
        NebulaCard providers = new NebulaCard(c); ArrayList<NebulaRow> rows = new ArrayList<>();
        final int[] choices = audioEditor ? new int[]{NebulaAiClient.OPENAI, NebulaAiClient.GEMINI} : PROVIDERS;
        for (int choice : choices) {
            NebulaRow row = new NebulaRow(c).title(NebulaAiServices.providerName(choice)).radio(choice == provider).withClick(v -> {
                int previous = provider; provider = choice; for (int i = 0; i < rows.size(); i++) rows.get(i).radio(choices[i] == choice);
                if (choice != previous) key.setText("");
                geminiSection.setVisibility(choice == NebulaAiClient.GEMINI ? View.VISIBLE : View.GONE);
                if (audioEditor && choice != previous) { name.setText(NebulaAiServices.providerName(choice) + text(" · аудио", " · audio")); model.setText(initialAudioModel()); key.setText(""); }
                endpoint.setVisibility(choice == NebulaAiClient.CUSTOM ? View.VISIBLE : View.GONE);
                if (original == null && name.getText().toString().trim().isEmpty()) name.setText(NebulaAiServices.providerName(choice));
                if (loading != null) { loading.cancel(); loading = null; }
            }); rows.add(row); providers.add(row);
        }
        if (!deck) NebulaFormUi.group(content, text("Провайдер", "Provider"), providers);
        NebulaCard fields = new NebulaCard(c);
        name = field(c, fields, text("Название сервиса", "Service name"), original == null ? audioEditor ? NebulaAiServices.providerName(provider) + text(" · аудио", " · audio") : "" : original.name, 64);
        endpoint = field(c, fields, text("Адрес API · https://…/v1", "API address · https://…/v1"), original == null ? "https://example.com/v1" : original.endpoint, 1000);
        endpoint.setVisibility(provider == NebulaAiClient.CUSTOM ? View.VISIBLE : View.GONE);
        geminiSection = new LinearLayout(c);
        geminiSection.setOrientation(LinearLayout.VERTICAL);
        NebulaCard route = new NebulaCard(c);
        gemini = new NebulaGeminiEditor(c, route,
                () -> original != null && original.provider == NebulaAiClient.GEMINI ? NebulaAiServices.key(original.id) : "",
                () -> { if (key != null) key.setText(""); },
                () -> { if (loading != null) { loading.cancel(); loading = null; } });
        NebulaFormUi.group(geminiSection, text("Подключение Gemini", "Gemini connection"), route);
        geminiSection.setVisibility(provider == NebulaAiClient.GEMINI ? View.VISIBLE : View.GONE);
        content.addView(geminiSection);
        model = field(c, fields, text("ID модели", "Model ID"), original == null ? audioEditor ? initialAudioModel() : "" : original.model, 256);
        key = field(c, fields, original == null ? text("API-ключ", "API key") : text("Новый API-ключ · пусто = оставить прежний", "New API key · blank keeps the saved key"), "", 10000);
        if (deck) {
            if (original == null) {
                name.setText("NeuroDeck");
                model.setText("auto");
            }
            key.setVisibility(View.GONE);
            endpoint.setText(NebulaAiClient.NEURODECK);
            endpoint.setVisibility(View.GONE);
            NebulaCard login = new NebulaCard(c);
            EditText email = field(c, login, "Email", "", 256);
            email.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
            EditText password = field(c, login, text("Пароль", "Password"), "", 1024);
            password.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            password.setSaveEnabled(false);
            login.add(NebulaFormUi.primary(c, text("Войти", "Sign in"), v -> login(c, email, password, v)));
            NebulaFormUi.group(content, "neurodeck.dev", login);
        }
        key.setSaveEnabled(false);
        key.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD); key.setTypeface(android.graphics.Typeface.DEFAULT);
        if (android.os.Build.VERSION.SDK_INT >= 26) key.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        NebulaFormUi.group(content, text("Данные сервиса", "Connection"), fields);
        NebulaButton availableModels = new NebulaButton(c, NebulaButton.STYLE_TEXT);
        availableModels.setText(text("Выбрать модель из списка", "Choose an available model")); availableModels.setOnClickListener(v -> models(c)); content.addView(availableModels);
        content.addView(NebulaFormUi.primary(c, text("Сохранить", "Save"), v -> {
            try {
                if (deck && (loading != null || (session == null && original == null))) {
                    toast(c, text("Сначала войдите в NeuroDeck", "Sign in to NeuroDeck first"));
                    return;
                }
                String secret = secret();
                if (name.getText().toString().trim().isEmpty() || model.getText().toString().trim().isEmpty() || secret.isEmpty()) { toast(c, text("Укажите название, модель и API-ключ.", "Enter a name, model and API key.")); return; }
                NebulaAiServices.Service service = NebulaAiServices.save(id, name.getText().toString(), provider, provider == NebulaAiClient.GEMINI ? "" : endpoint.getText().toString(), model.getText().toString(), secret);
                if (deck) NebulaAiServices.select(service.id);
                if (saved != null) saved.accept(service); finishFragment();
            } catch (Exception e) { toast(c, text("Проверьте HTTPS-адрес. При его смене нужен отдельный ключ.", "Check the HTTPS address. A changed address needs a separate key.")); }
        }));
        content.addView(NebulaFormUi.note(c, deck ? text("При сохранении NeuroDeck станет активным сервисом. Модель auto выбирает ответ автоматически.", "Saving activates NeuroDeck. The auto model selects a model for each request.") : audioEditor ? text("После сохранения сервис будет выбран для этой операции с аудио.", "Saving selects this service for this audio operation.") : text("После сохранения выберите сервис в списке. Запросы отправляются выбранному провайдеру с вашим ключом.", "After saving, select the service from the list. Requests use your key and the selected provider.")));
        return fragmentView = NebulaSettingsLayout.wrap(c, actionBar, NebulaFormUi.scroll(c, content), -12);
    }
    private EditText field(Context c, NebulaCard card, String hint, String value, int limit) {
        EditText result = NebulaFormUi.cardField(c, hint, 1, limit); result.setText(value); card.add(result); return result;
    }
    private String secret() throws Exception {
        if (deck && session != null) return session;
        String value = key.getText().toString().trim();
        if (provider == NebulaAiClient.GEMINI) {
            String prior = original != null && original.provider == provider ? NebulaAiServices.key(original.id) : "";
            return gemini.credential(prior, value);
        }
        return value.isEmpty() && original != null && original.provider == provider && (provider != NebulaAiClient.CUSTOM || original.endpoint.equals(endpoint.getText().toString().trim())) ? NebulaAiServices.key(original.id) : value;
    }
    private void models(Context c) {
        if (loading != null) return;
        final String secret, address = endpoint.getText().toString(); final int capturedProvider = provider;
        try { secret = secret(); if (secret.isEmpty()) { toast(c, text("Сначала введите API-ключ.", "Enter an API key first.")); return; } NebulaAiClient.base(provider, address); }
        catch (Exception e) { toast(c, text("Проверьте адрес. Для нового зеркала нужен отдельный ключ.", "Check the address. A new mirror needs a separate key.")); return; }
        final NebulaAiClient task = loading = new NebulaAiClient();
        new Thread(() -> {
            try {
                ArrayList<String> available = task.models(capturedProvider, address, secret);
                AndroidUtilities.runOnUIThread(() -> {
                    if (destroyed || loading != task || provider != capturedProvider) return; loading = null;
                    if (available.isEmpty()) { toast(c, text("Список пуст. Введите ID модели вручную.", "The list is empty. Enter a model ID manually.")); return; }
                    showDialog(new NebulaDialog.Builder(c).setTitle(text("Модель", "Model")).setSelectedIndex(available.indexOf(model.getText().toString().trim())).setItems(available.toArray(new String[0]), (d, which) -> model.setText(available.get(which))).create());
                });
            } catch (Exception e) { AndroidUtilities.runOnUIThread(() -> { if (!destroyed && loading == task) { loading = null; toast(c, text("Не удалось загрузить модели. Проверьте ключ или введите ID вручную.", "Could not load models. Check your key or enter the ID manually.")); } }); }
        }, "NebulaServiceModels").start();
    }
    private void toast(Context c, String value) { Toast.makeText(c, value, Toast.LENGTH_LONG).show(); }
    @Override public void onFragmentDestroy() { destroyed = true; if (loading != null) loading.cancel(); super.onFragmentDestroy(); }
}
