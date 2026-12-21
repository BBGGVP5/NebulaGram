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
import java.util.ArrayList;
import static org.telegram.messenger.AndroidUtilities.dp;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import static app.nebulagram.ui.NebulaText.text;

public final class NebulaFontFragment extends BaseFragment {
    private static final int IMPORT = 0x4e46;
    private LinearLayout content;
    private boolean busy, destroyed;
    @Override public View createView(Context context) {
        NebulaFormUi.bar(this, actionBar, context, text("Шрифт приложения", "App font"));
        content = NebulaFormUi.column(context);
        ScrollView scroll = NebulaFormUi.scroll(context, content);
        fragmentView = NebulaSettingsLayout.wrap(context, actionBar, scroll); rebuild(); return fragmentView;
    }
    private void rebuild() {
        if (content == null || destroyed) return;
        Context c = content.getContext(); content.removeAllViews();
        LinearLayout preview = new LinearLayout(c);
        preview.setOrientation(LinearLayout.VERTICAL);
        preview.setPadding(dp(10), dp(10), dp(10), dp(10));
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

        boolean custom = NebulaFont.customEnabled() && NebulaFont.hasCustom();
        NebulaCard sources = new NebulaCard(c);
        sources.add(new NebulaRow(c).title(text("Встроенный", "Built-in")).fontSample(null)
                .radio(!custom && !NebulaFont.system()).withClick(v -> select(0)));
        sources.add(new NebulaRow(c).title(text("Системный", "System")).fontSample(Typeface.DEFAULT)
                .radio(!custom && NebulaFont.system()).withClick(v -> select(1)));
        NebulaFormUi.group(content, text("Шрифт приложения", "App font"), sources);

        NebulaCard card = new NebulaCard(c);
        NebulaFont.Family active = custom ? NebulaFont.selected() : null;
        for (NebulaFont.Family family : NebulaFont.families()) {
            NebulaRow row = new NebulaRow(c).title(family.name)
                    .subtitle(text("Начертаний — ", "Styles — ") + family.count(), false)
                    .fontSample(family.sample()).radio(family == active);
            row.withClick(v -> {
                if (!busy) { NebulaFont.select(family.id()); refresh(); }
            });
            card.add(row);
        }
        card.add(new NebulaRow(c).icon(R.drawable.msg_download).title(busy ? text("Загрузка…", "Importing…") : text("Добавить TTF / OTF", "Import TTF / OTF"))
            .trailing(NebulaRow.TRAIL_CHEVRON).withClick(v -> {
                if (busy) return;
                try { startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*").putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true), IMPORT); }
                catch (RuntimeException e) { notice(text("Не удалось открыть файлы", "Could not open documents")); }
            }));
        NebulaFormUi.group(content, text("Мои шрифты", "My fonts"), card);
        content.addView(NebulaFormUi.note(c, text("TTF или OTF до 8 МБ. Код остаётся моноширинным. Некоторые уже открытые экраны обновятся после повторного открытия.", "TTF or OTF up to 8 MB. Code stays monospace. Some open screens update when reopened.")));
    }
    private void select(int source) {
        if (busy) return;
        NebulaFont.choose(source);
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
        view.setTypeface(NebulaFont.substitute("fonts/rregular.ttf"));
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
    private void refresh() { AndroidUtilities.nebulaClearTypefaces(); Theme.reloadAllResources(content.getContext()); rebuild(); }
    private void notice(String value) { if (!destroyed && getParentActivity() != null) Toast.makeText(getParentActivity(), value, Toast.LENGTH_LONG).show(); }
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
                if (selected != null) { NebulaFont.select(selected); refresh(); }
                else rebuild();
                if (showError) notice(text("Часть файлов не загружена. Нужен TTF или OTF до 8 МБ.",
                        "Some files failed to import. Choose TTF or OTF files up to 8 MB each."));
            });
        }, "NebulaFontImport").start();
    }
    @Override public void onFragmentDestroy() { destroyed = true; super.onFragmentDestroy(); }
}
