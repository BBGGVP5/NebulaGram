package app.nebulagram.ui;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.StyleSpan;
import android.text.style.UnderlineSpan;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;

import java.util.ArrayList;

import static app.nebulagram.ui.NebulaText.text;
import static org.telegram.messenger.AndroidUtilities.dp;

public final class NebulaFontFragment extends BaseFragment {
    private static final int IMPORT = 0x4e46;
    private LinearLayout content;
    private boolean busy, destroyed;
    private boolean editingMessages;

    @Override public View createView(Context context) {
        NebulaFormUi.bar(this, actionBar, context, text("Шрифты", "Fonts"));
        content = NebulaFormUi.column(context);
        ScrollView scroll = NebulaFormUi.scroll(context, content);
        fragmentView = NebulaSettingsLayout.wrap(context, actionBar, scroll);
        rebuild();
        return fragmentView;
    }

    private void rebuild() {
        if (content == null || destroyed) return;
        Context c = content.getContext();
        content.removeAllViews();

        // Live preview: header uses UI font, chat bubbles use Message font.
        LinearLayout preview = new LinearLayout(c);
        preview.setOrientation(LinearLayout.VERTICAL);
        preview.setPadding(dp(12), dp(10), dp(12), dp(10));
        TextView header = new TextView(c);
        header.setText(text("Интерфейс: ", "UI: ") + NebulaFont.title());
        header.setTextColor(NebulaTheme.of(c).onSurfaceVariant());
        header.setTextSize(12);
        header.setTypeface(NebulaFont.substitute("fonts/rmedium.ttf"));
        header.setPadding(dp(4), 0, dp(4), dp(6));
        preview.addView(header);

        SpannableStringBuilder example = new SpannableStringBuilder(text("Как вам шрифт? ", "How does it look? "));
        append(example, text("Жирный", "Bold"), new StyleSpan(Typeface.BOLD));
        example.append(", ");
        append(example, text("курсив", "italic"), new StyleSpan(Typeface.ITALIC));
        example.append(", ");
        append(example, text("ссылка", "link"), new UnderlineSpan());
        bubble(preview, example, false);
        bubble(preview, text("Ещё пара строк для проверки", "The quick brown fox jumps over the lazy dog") + "\n0123456789", true);
        NebulaCard sample = new NebulaCard(c);
        sample.add(preview);
        content.addView(sample);

        // Two-target switcher: UI font | Messages font.
        NebulaCard targetCard = new NebulaCard(c);
        LinearLayout segRow = new LinearLayout(c);
        segRow.setOrientation(LinearLayout.HORIZONTAL);
        segRow.setPadding(dp(6), dp(6), dp(6), dp(6));
        segRow.addView(segmentTab(c, text("Шрифт интерфейса", "UI font"), !editingMessages, () -> {
            editingMessages = false;
            rebuild();
        }), new LinearLayout.LayoutParams(0, -2, 1f));
        segRow.addView(segmentTab(c, text("Шрифт сообщений", "Message font"), editingMessages, () -> {
            editingMessages = true;
            rebuild();
        }), new LinearLayout.LayoutParams(0, -2, 1f));
        targetCard.add(segRow);
        NebulaFormUi.group(content, text("Назначение", "Target"), targetCard);

        NebulaCard sources = new NebulaCard(c);
        NebulaFont.Family active;
        if (!editingMessages) {
            boolean custom = NebulaFont.customEnabled() && NebulaFont.hasCustom();
            active = custom ? NebulaFont.selected() : null;
            sources.add(new NebulaRow(c).title(text("Встроенный", "Built-in")).fontSample(null)
                    .radio(!custom && !NebulaFont.system()).withClick(v -> selectUi(0)));
            sources.add(new NebulaRow(c).title(text("Системный", "System")).fontSample(Typeface.DEFAULT)
                    .radio(!custom && NebulaFont.system()).withClick(v -> selectUi(1)));
            NebulaFormUi.group(content, text("Шрифт интерфейса", "UI font"), sources);
        } else {
            int msgMode = NebulaFont.messageMode();
            active = msgMode == NebulaFont.MSG_CUSTOM ? NebulaFont.selectedMessage() : null;
            sources.add(new NebulaRow(c).title(text("Как в интерфейсе", "Same as UI font")).fontSample(NebulaFont.substitute("fonts/rregular.ttf"))
                    .radio(msgMode == NebulaFont.MSG_SAME).withClick(v -> selectMessage(NebulaFont.MSG_SAME)));
            sources.add(new NebulaRow(c).title(text("Встроенный", "Built-in")).fontSample(null)
                    .radio(msgMode == NebulaFont.MSG_BUILTIN).withClick(v -> selectMessage(NebulaFont.MSG_BUILTIN)));
            sources.add(new NebulaRow(c).title(text("Системный", "System")).fontSample(Typeface.DEFAULT)
                    .radio(msgMode == NebulaFont.MSG_SYSTEM).withClick(v -> selectMessage(NebulaFont.MSG_SYSTEM)));
            NebulaFormUi.group(content, text("Шрифт сообщений", "Message font"), sources);
        }

        NebulaCard card = new NebulaCard(c);
        for (NebulaFont.Family family : NebulaFont.families()) {
            NebulaRow row = new NebulaRow(c).title(family.name)
                    .subtitle(text("Начертаний — ", "Styles — ") + family.count(), false)
                    .fontSample(family.sample()).radio(family == active);
            row.withClick(v -> {
                if (busy) return;
                if (editingMessages) NebulaFont.selectMessage(family.id());
                else NebulaFont.select(family.id());
                refresh();
            });
            card.add(row);
        }
        card.add(new NebulaRow(c).icon(R.drawable.msg_download)
                .title(busy ? text("Загрузка…", "Importing…") : text("Добавить TTF / OTF / TTC", "Import TTF / OTF / TTC"))
                .trailing(NebulaRow.TRAIL_CHEVRON).withClick(v -> {
                    if (busy) return;
                    try {
                        startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                                .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
                                .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true), IMPORT);
                    } catch (RuntimeException e) {
                        notice(text("Не удалось открыть файлы", "Could not open documents"));
                    }
                }));
        card.add(new NebulaRow(c).icon(R.drawable.msg_download).title("Google Fonts")
                .subtitle(text("Загрузить из каталога", "Download from the catalog"), false)
                .trailing(NebulaRow.TRAIL_CHEVRON).withClick(v -> chooseGoogleFont()));
        if (active != null && android.os.Build.VERSION.SDK_INT >= 26) {
            card.add(new NebulaRow(c).title(text("Оси шрифта", "Variable font axes"))
                    .subtitle(active.name, false).trailing(NebulaRow.TRAIL_CHEVRON)
                    .withClick(v -> chooseAxes(active)));
        }
        if (android.os.Build.VERSION.SDK_INT >= 29 && !NebulaFont.families().isEmpty()) {
            NebulaFont.Family fallback = NebulaFont.fallback();
            card.add(new NebulaRow(c).title(text("Запасной шрифт", "Fallback font"))
                    .subtitle(fallback == null ? text("Системный", "System") : fallback.name, false)
                    .trailing(NebulaRow.TRAIL_CHEVRON).withClick(v -> chooseFallback()));
        }
        NebulaFormUi.group(content, text("Мои шрифты", "My fonts"), card);
        content.addView(NebulaFormUi.note(c, text(
                "TTF, OTF или TTC до 31 МБ. Код остаётся моноширинным. Некоторые уже открытые экраны обновятся после повторного открытия.",
                "TTF, OTF or TTC up to 31 MB. Code stays monospace. Some open screens update when reopened.")));
    }

    private View segmentTab(Context c, String label, boolean selected, Runnable click) {
        NebulaTheme theme = NebulaTheme.of(c);
        TextView tab = new TextView(c);
        tab.setText(label);
        tab.setTextSize(13);
        tab.setTypeface(AndroidUtilities.bold());
        tab.setGravity(Gravity.CENTER);
        tab.setPadding(dp(8), dp(10), dp(8), dp(10));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(14));
        if (selected) {
            int accent = NebulaExpressive.enabled() ? NebulaExpressive.accent(c) : theme.primary();
            bg.setColor(accent);
            tab.setTextColor(NebulaExpressive.ink(accent));
        } else {
            bg.setColor(0x00000000);
            tab.setTextColor(theme.onSurfaceVariant());
        }
        tab.setBackground(bg);
        tab.setOnClickListener(v -> click.run());
        return tab;
    }

    private void selectUi(int source) {
        if (busy) return;
        NebulaFont.choose(source);
        refresh();
    }

    private void selectMessage(int mode) {
        if (busy) return;
        NebulaFont.setMessageMode(mode);
        refresh();
    }

    private static void append(SpannableStringBuilder result, String part, Object span) {
        int start = result.length();
        result.append(part);
        result.setSpan(span, start, result.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    private void bubble(LinearLayout preview, CharSequence content, boolean outgoing) {
        Context c = preview.getContext();
        NebulaTheme theme = NebulaTheme.of(c);
        TextView view = new TextView(c);
        view.setText(content);
        view.setTextColor(outgoing ? theme.onPrimaryContainer() : theme.onSurface());
        view.setTextSize(16);
        view.setTypeface(NebulaFont.substituteMessage("fonts/rregular.ttf"));
        view.setPadding(dp(12), dp(8), dp(12), dp(8));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(outgoing ? theme.primaryContainer() : NebulaTheme.stateLayer(theme.onSurface(), .065f));
        bg.setCornerRadius(dp(15));
        view.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.gravity = outgoing ? Gravity.END : Gravity.START;
        if (outgoing) { lp.topMargin = dp(4); lp.setMarginStart(dp(32)); }
        else lp.setMarginEnd(dp(32));
        preview.addView(view, lp);
    }

    private void chooseFallback() {
        ArrayList<NebulaFont.Family> families = NebulaFont.families();
        String[] names = new String[families.size() + 1];
        names[0] = text("Системный", "System");
        for (int i = 0; i < families.size(); i++) names[i + 1] = families.get(i).name;
        showDialog(new AlertDialog.Builder(getParentActivity())
                .setTitle(text("Запасной шрифт", "Fallback font"))
                .setItems(names, (dialog, i) -> {
                    NebulaFont.setFallback(i == 0 ? null : families.get(i - 1));
                    refresh();
                }).create());
    }

    private void chooseAxes(NebulaFont.Family family) {
        if (busy) return;
        busy = true;
        org.telegram.messenger.Utilities.globalQueue.postRunnable(() -> {
            java.util.List<NebulaFontFile.Axis> found;
            try {
                found = NebulaFont.axes(family);
            } catch (java.io.IOException e) {
                found = java.util.Collections.emptyList();
            }
            final var axes = found;
            AndroidUtilities.runOnUIThread(() -> {
                busy = false;
                if (destroyed || getParentActivity() == null) return;
                if (axes.isEmpty()) {
                    notice(text("У этого шрифта нет изменяемых осей", "This font has no variable axes"));
                    return;
                }
                String[] labels = new String[axes.size()];
                for (int i = 0; i < axes.size(); i++) {
                    var axis = axes.get(i);
                    labels[i] = axisName(axis.tag) + "   " + NebulaFont.axis(family, axis);
                }
                showDialog(new AlertDialog.Builder(getParentActivity()).setTitle(family.name)
                        .setItems(labels, (dialog, i) -> editAxis(family, axes, axes.get(i))).create());
            });
        });
    }

    private String axisName(String tag) {
        switch (tag) {
            case "wght": return text("Насыщенность", "Weight");
            case "wdth": return text("Ширина", "Width");
            case "opsz": return text("Оптический размер", "Optical size");
            case "slnt": return text("Наклон", "Slant");
            case "ital": return text("Курсив", "Italic");
            default: return tag;
        }
    }

    @android.annotation.TargetApi(26)
    private void editAxis(NebulaFont.Family family, java.util.List<NebulaFontFile.Axis> axes, NebulaFontFile.Axis axis) {
        Context c = getParentActivity();
        if (destroyed || c == null) return;
        LinearLayout layout = new LinearLayout(c);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(20), dp(10), dp(20), dp(10));
        TextView sample = new TextView(c);
        sample.setTypeface(family.sample());
        sample.setTextColor(NebulaTheme.of(c).onSurfaceVariant());
        sample.setTextSize(21f);
        sample.setGravity(Gravity.CENTER);
        sample.setMinLines(2);
        layout.addView(sample);
        android.widget.SeekBar bar = new android.widget.SeekBar(c);
        bar.setMax(1000);
        float range = axis.max - axis.min;
        bar.setProgress(Math.round((NebulaFont.axis(family, axis) - axis.min) * 1000 / range));
        bar.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            @Override public void onStartTrackingTouch(android.widget.SeekBar seekBar) { }
            @Override public void onStopTrackingTouch(android.widget.SeekBar seekBar) { }
            @Override public void onProgressChanged(android.widget.SeekBar seekBar, int progress, boolean fromUser) {
                float value = axis.min + range * progress / 1000f;
                sample.setText(text("Привет, NebulaGram", "Hello, NebulaGram") + "\n" + Math.round(value * 100) / 100f);
                sample.setFontVariationSettings("'" + axis.tag + "' " + value);
            }
        });
        float initial = NebulaFont.axis(family, axis);
        sample.setText(text("Привет, NebulaGram", "Hello, NebulaGram") + "\n" + initial);
        layout.addView(bar);
        showDialog(new AlertDialog.Builder(c).setTitle(axisName(axis.tag)).setView(layout)
                .setPositiveButton(text("Применить", "Apply"), (d, i) -> {
                    NebulaFont.setAxis(family, axes, axis, axis.min + range * bar.getProgress() / 1000f);
                    refresh();
                }).setNegativeButton(text("Сбросить", "Reset"), (d, i) -> {
                    NebulaFont.setAxis(family, axes, axis, axis.normal);
                    refresh();
                }).create());
    }

    private void chooseGoogleFont() {
        if (busy) return;
        showDialog(new AlertDialog.Builder(getParentActivity()).setTitle("Google Fonts")
                .setItems(NebulaGoogleFonts.NAMES, (dialog, index) -> {
                    if (busy) return;
                    busy = true;
                    boolean forMessages = editingMessages;
                    rebuild();
                    new Thread(() -> {
                        String installed;
                        try {
                            installed = NebulaGoogleFonts.load(index);
                        } catch (java.io.IOException | RuntimeException error) {
                            installed = null;
                        }
                        String id = installed;
                        AndroidUtilities.runOnUIThread(() -> {
                            busy = false;
                            if (destroyed) return;
                            if (id == null) {
                                notice(text("Не удалось загрузить шрифт", "Could not download font"));
                                rebuild();
                                return;
                            }
                            if (forMessages) NebulaFont.selectMessage(id);
                            else NebulaFont.select(id);
                            refresh();
                        });
                    }, "NebulaGoogleFonts").start();
                }).create());
    }

    private void refresh() {
        AndroidUtilities.nebulaClearTypefaces();
        Theme.reloadAllResources(content.getContext());
        rebuild();
    }

    private void notice(String value) {
        if (!destroyed && getParentActivity() != null) {
            Toast.makeText(getParentActivity(), value, Toast.LENGTH_LONG).show();
        }
    }

    @Override public void onActivityResultFragment(int request, int result, Intent data) {
        if (request != IMPORT) { super.onActivityResultFragment(request, result, data); return; }
        if (result != Activity.RESULT_OK || data == null || busy || destroyed) return;
        ArrayList<Uri> uris = new ArrayList<>();
        if (data.getClipData() != null) {
            for (int i = 0; i < data.getClipData().getItemCount(); i++) {
                Uri uri = data.getClipData().getItemAt(i).getUri();
                if (uri != null && !uris.contains(uri)) uris.add(uri);
            }
        } else if (data.getData() != null) uris.add(data.getData());
        if (uris.isEmpty()) return;
        busy = true;
        rebuild();
        final boolean forMessages = editingMessages;
        new Thread(() -> {
            String first = null;
            boolean failed = false;
            for (Uri uri : uris) {
                try (java.io.InputStream input = ApplicationLoader.applicationContext.getContentResolver().openInputStream(uri)) {
                    String id = NebulaFont.install(input);
                    if (first == null) first = id;
                } catch (Exception error) { failed = true; }
            }
            String selected = first;
            boolean showError = failed;
            AndroidUtilities.runOnUIThread(() -> {
                busy = false;
                if (destroyed) return;
                if (selected != null) {
                    if (forMessages) NebulaFont.selectMessage(selected);
                    else NebulaFont.select(selected);
                    refresh();
                } else rebuild();
                if (showError) notice(text("Часть файлов не загружена. Нужен TTF, OTF или TTC до 31 МБ.",
                        "Some files failed to import. Choose TTF, OTF or TTC files up to 31 MB each."));
            });
        }, "NebulaFontImport").start();
    }

    @Override public void onFragmentDestroy() { destroyed = true; super.onFragmentDestroy(); }
}
