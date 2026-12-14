package app.nebulagram.ui;

import android.content.Context;
import android.content.DialogInterface;
import android.content.res.ColorStateList;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.Toast;
import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;

import static app.nebulagram.ui.NebulaText.text;

public final class NebulaAddonsFragment extends BaseFragment {
    private LinearLayout column;
    private EditText editor, question;
    private String draft = "";
    private boolean expanded;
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

    // Only the desktop-agent picker needs wrapping, font-scaled choices. The dialog
    // supplies the same 24dp inset on both sides and still owns scrolling/dismissal.
    private void showAgentPicker(Context c, String[] agents, int selected, DialogInterface.OnClickListener onPick) {
        Theme.ResourcesProvider palette = getResourceProvider();
        RadioGroup group = new RadioGroup(c);
        group.setOrientation(LinearLayout.VERTICAL);
        group.setLayoutDirection(LocaleController.isRTL ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        AlertDialog dialog = new NebulaDialog.Builder(c, palette)
                .setTitle(text("Агент на ПК", "Desktop agent")).setView(group).create();
        ColorStateList colors = new ColorStateList(
                new int[][] { {android.R.attr.state_checked}, {} },
                new int[] { Theme.getColor(Theme.key_dialogRadioBackgroundChecked, palette),
                        Theme.getColor(Theme.key_dialogRadioBackground, palette) });
        int gap = AndroidUtilities.dp(10);
        for (int i = 0; i < agents.length; i++) {
            final int index = i;
            RadioButton row = new RadioButton(c);
            row.setBackground(Theme.createSelectorDrawable(
                    Theme.getColor(Theme.key_listSelector, palette), Theme.RIPPLE_MASK_ALL));
            row.setButtonTintList(colors);
            row.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, palette));
            row.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
            row.setAllCaps(false);
            row.setSingleLine(false);
            row.setEllipsize(null);
            row.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            row.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
            row.setMinHeight(AndroidUtilities.dp(60));
            row.setPaddingRelative(gap, gap, 0, gap);
            row.setText(agents[i]);
            group.addView(row, new RadioGroup.LayoutParams(
                    RadioGroup.LayoutParams.MATCH_PARENT, RadioGroup.LayoutParams.WRAP_CONTENT));
            row.setChecked(i == selected);
            row.setOnClickListener(v -> {
                dialog.dismiss();
                onPick.onClick(dialog, index);
            });
        }
        dialog.show();
    }

    private void rebuild() {
        Context c = column.getContext();
        if (editor != null) { draft = editor.getText().toString(); editor = null; }
        column.removeAllViews();
        NebulaCard bridge = new NebulaCard(c);
        bridge.add(new NebulaRow(c).title(text("Подключение к компьютеру", "Desktop connection"))
                .subtitle(text("Автозапуск MCP · только в открытом приложении", "Start MCP automatically · foreground only"), false)
                .trailing(NebulaRow.TRAIL_SWITCH).checked(NebulaAgentBridge.running())
                .withClick(v -> {
                    try { NebulaAgentBridge.toggle(); }
                    catch (Exception e) { Toast.makeText(c, text("Мост недоступен", "Bridge unavailable"), Toast.LENGTH_LONG).show(); }
                    rebuild();
                }));
        if (NebulaAgentBridge.running()) {
            String[] ids = {"mcp", "codex", "claude"};
            String[] agents = {text("Другой клиент MCP", "Other MCP client"), "Codex", "Claude"};
            int selected = Math.max(0, java.util.Arrays.asList(ids).indexOf(NebulaAddons.prefs().getString("mcp_target", "mcp")));
            bridge.add(new NebulaRow(c).title(text("Агент", "Agent")).value(agents[selected])
                    .trailing(NebulaRow.TRAIL_CHEVRON).withClick(v -> showAgentPicker(c, agents, selected, (d, i) -> {
                        if (NebulaAgentBridge.question != null && NebulaAgentBridge.answer == null) {
                            Toast.makeText(c, text("Сначала отмените запрос", "Cancel the pending request first"), Toast.LENGTH_SHORT).show();
                            return;
                        }
                        NebulaAddons.prefs().edit().putString("mcp_target", ids[i]).apply();
                        rebuild();
                    })));
            String input = question != null ? question.getText().toString() : "";
            question = NebulaFormUi.cardField(c, text("Задача для агента на ПК", "Task for desktop agent"), 2, 2000);
            question.setText(input);
            bridge.add(question);
            boolean waiting = NebulaAgentBridge.question != null && NebulaAgentBridge.answer == null;
            bridge.add(new NebulaRow(c).title(waiting ? text("Отменить запрос", "Cancel request")
                    : text("Отправить", "Send") + " · " + agents[selected]).withClick(v -> {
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
                        ? (selected == 0 ? text("Ожидаем ответ клиента MCP", "Waiting for the MCP client")
                        : text("Ожидаем ответ с ПК. Оставьте приложение открытым.", "Waiting for the desktop agent. Keep the app open."))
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
                        draft = NebulaAgentBridge.pending.toString();
                        editor = null;
                        expanded = true;
                        NebulaAgentBridge.pending = null;
                        rebuild();
                    }));
        }
        NebulaFormUi.group(column, "Claude · Codex · Antigravity", bridge);
        column.addView(NebulaFormUi.note(c, text("Авторизованные через ADB компьютеры видят тип экрана и задачи, которые вы отправляете.",
                "Computers authorized over ADB can read the screen type and tasks you share.")));
        column.addView(new NebulaRow(c).title(text("Как подключить", "Connection guide")).trailing(NebulaRow.TRAIL_CHEVRON)
                .withClick(v -> new NebulaDialog.Builder(c).setTitle("NebulaGram MCP").setMessage(text(
                "Подключите телефон по USB и подтвердите ADB. На ПК из папки проекта запустите python scripts/nebulagram-mcp.py --listen. Выберите Claude или Codex и отправьте задачу. Для Antigravity и других клиентов добавьте скрипт как сервер stdio без --listen и выберите «Другой клиент MCP».",
                "Authorize USB debugging. From the project folder run python scripts/nebulagram-mcp.py --listen and choose Claude or Codex. For Antigravity or another MCP client register the script as stdio without --listen and select Other MCP client."))
                .setPositiveButton("OK", null).show()));
        NebulaCard local = new NebulaCard(c);
        for (JSONObject addon : NebulaAddons.installed()) {
            String name = addon.optString("name");
            local.add(new NebulaRow(c).title(name).trailing(NebulaRow.TRAIL_CHEVRON)
                    .withClick(v -> new NebulaDialog.Builder(c).setTitle(name).setItems(new String[]{
                            text("Применить", "Apply"), text("Изменить", "Edit"), text("Удалить из списка", "Remove from list")
                    }, (dialog, index) -> {
                        if (index == 0) NebulaAddons.review(c, addon, refresh);
                        else if (index == 1) { draft = addon.toString(); editor = null; expanded = true; rebuild(); }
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
        local.add(new NebulaRow(c).icon(R.drawable.msg_edit).title(text("Редактор JSON", "JSON editor"))
                .value(expanded ? text("Свернуть", "Hide") : text("Открыть", "Open"))
                .withClick(v -> { expanded = !expanded; rebuild(); }));
        NebulaFormUi.group(column, text("Мои дополнения", "My add-ons"), local);
        if (!expanded) return;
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
