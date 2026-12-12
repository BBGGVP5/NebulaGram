package app.nebulagram.ui;

import android.content.Context;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;
import org.json.JSONObject;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.BaseFragment;

import static app.nebulagram.ui.NebulaText.text;

public final class NebulaAddonsFragment extends BaseFragment {
    private LinearLayout column;
    private EditText editor, question;
    private String draft = "";
    private final Runnable refresh = this::rebuild;

    @Override public View createView(Context context) {
        NebulaFormUi.bar(this, actionBar, context, text("Дополнения и MCP", "Add-ons and MCP"));
        column = NebulaFormUi.column(context);
        rebuild();
        return fragmentView = NebulaSettingsLayout.wrap(context, actionBar, NebulaFormUi.scroll(context, column));
    }

    @Override public void onResume() {
        super.onResume();
        if (column != null) {
            NebulaAgentBridge.changed = refresh;
            rebuild();
        }
    }

    @Override public void onFragmentDestroy() {
        if (NebulaAgentBridge.changed == refresh) NebulaAgentBridge.changed = null;
        super.onFragmentDestroy();
    }

    @Override public void onPause() {
        if (NebulaAgentBridge.changed == refresh) NebulaAgentBridge.changed = null;
        super.onPause();
    }

    private void rebuild() {
        Context c = column.getContext();
        if (editor != null) draft = editor.getText().toString();
        column.removeAllViews();
        NebulaCard bridge = new NebulaCard(c);
        bridge.add(new NebulaRow(c).title(text("Мост MCP на 15 минут", "15-minute MCP bridge"))
                .subtitle(text("Через ADB · тип экрана, запросы и дополнения", "Over ADB · screen type, requests and add-ons"), false)
                .trailing(NebulaRow.TRAIL_SWITCH).checked(NebulaAgentBridge.running())
                .withClick(v -> {
                    try { NebulaAgentBridge.toggle(); }
                    catch (Exception e) { Toast.makeText(c, text("Мост недоступен", "Bridge unavailable"), Toast.LENGTH_LONG).show(); }
                    rebuild();
                }));
        if (NebulaAgentBridge.running()) {
            String input = question != null ? question.getText().toString() : "";
            question = NebulaFormUi.cardField(c, text("Задача для агента на ПК", "Task for desktop agent"), 2, 2000);
            question.setText(input);
            bridge.add(question);
            boolean waiting = NebulaAgentBridge.question != null && NebulaAgentBridge.answer == null;
            bridge.add(new NebulaRow(c).title(waiting ? text("Отменить запрос", "Cancel request")
                    : text("Передать агенту", "Share with agent")).withClick(v -> {
                if (waiting) {
                    NebulaAgentBridge.requestId = NebulaAgentBridge.question = null;
                } else {
                    String value = question.getText().toString().trim();
                    if (value.isEmpty()) return;
                    NebulaAgentBridge.ask(value);
                    question.setText("");
                }
                rebuild();
            }));
            if (NebulaAgentBridge.question != null) {
                bridge.add(NebulaFormUi.note(c, NebulaAgentBridge.question));
                android.widget.TextView answer = NebulaFormUi.note(c, waiting
                        ? text("Попросите агента на ПК вызвать nebula_request и ответить через nebula_reply.",
                        "Ask the desktop agent to call nebula_request and respond with nebula_reply.")
                        : NebulaAgentBridge.answer);
                answer.setTextIsSelectable(true);
                bridge.add(answer);
            }
        } else {
            question = null;
        }
        if (NebulaAgentBridge.pending != null) {
            bridge.add(new NebulaRow(c).title(text("Предложение MCP", "MCP suggestion"))
                    .subtitle(NebulaAgentBridge.pending.optString("name"), false).withClick(v -> {
                        editor.setText(NebulaAgentBridge.pending.toString());
                        NebulaAgentBridge.pending = null;
                        rebuild();
                    }));
        }
        NebulaFormUi.group(column, "Claude · Codex · Antigravity", bridge);
        column.addView(NebulaFormUi.note(c, text("На компьютере подключите scripts/nebulagram-mcp.py как сервер stdio. Доступ получают авторизованные компьютеры ADB.",
                "On your computer use scripts/nebulagram-mcp.py as a stdio server. Authorized ADB computers can connect.")));
        NebulaCard local = new NebulaCard(c);
        for (JSONObject addon : NebulaAddons.installed()) {
            String name = addon.optString("name");
            local.add(new NebulaRow(c).title(name).trailing(NebulaRow.TRAIL_CHEVRON)
                    .withClick(v -> new NebulaDialog.Builder(c).setTitle(name).setItems(new String[]{
                            text("Применить", "Apply"), text("Изменить", "Edit"), text("Удалить из списка", "Remove from list")
                    }, (dialog, index) -> {
                        if (index == 0) NebulaAddons.review(c, addon, refresh);
                        else if (index == 1) editor.setText(addon.toString());
                        else { NebulaAddons.remove(name); rebuild(); }
                    }).show()));
        }
        if (NebulaAddons.prefs().contains("addon_undo")) {
            local.add(new NebulaRow(c).title(text("Отменить последнее оформление", "Undo last appearance change"))
                    .withClick(v -> {
                        try { NebulaAddons.undo(); rebuild(); }
                        catch (Exception e) { Toast.makeText(c, text("Не удалось восстановить", "Could not restore"), Toast.LENGTH_SHORT).show(); }
                    }));
        }
        local.add(new NebulaRow(c).icon(R.drawable.nebula_ai_spark).title(text("Создать с ИИ", "Create with AI"))
                .withClick(v -> presentFragment(new NebulaAiFragment(text("Создай дополнение NebulaGram для ", "Create a NebulaGram add-on for ")))));
        NebulaFormUi.group(column, text("Мои дополнения", "My add-ons"), local);
        column.addView(NebulaFormUi.note(c, text("Вставьте JSON или начните с примера. prompt добавляет команду в инструменты текста. settings меняет оформление.",
                "Paste JSON or start with an example. prompt adds a text tool and settings changes appearance.")));
        editor = NebulaFormUi.field(c, "JSON", 6, 4096);
        editor.setText(draft);
        column.addView(editor);
        column.addView(new NebulaRow(c).title(text("Вставить пример", "Insert example")).withClick(v ->
                editor.setText(text("{\"name\":\"Кратко\",\"prompt\":\"Сделай краткую сводку\",\"settings\":{\"switch_style\":4}}",
                        "{\"name\":\"Brief\",\"prompt\":\"Summarize this text\",\"settings\":{\"switch_style\":4}}"))));
        column.addView(NebulaFormUi.primary(c, text("Проверить и применить", "Review and apply"), v -> {
            try { NebulaAddons.review(c, NebulaAddons.parse(editor.getText().toString()), refresh); }
            catch (Exception e) { editor.setError(text("Проверьте JSON, названия и диапазоны значений", "Check JSON, keys and value ranges")); }
        }));
    }
}
