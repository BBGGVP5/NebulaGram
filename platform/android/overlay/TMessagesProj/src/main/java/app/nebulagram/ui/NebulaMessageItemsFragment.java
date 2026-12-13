package app.nebulagram.ui;

import android.content.ClipData;
import android.content.Context;
import android.graphics.Rect;
import android.util.SparseArray;
import android.view.DragEvent;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.BaseFragment;

import java.util.ArrayList;

import static app.nebulagram.ui.NebulaFormUi.dp;
import static app.nebulagram.ui.NebulaText.text;

/** Configures visibility and native order independently, without changing chat permissions. */
public final class NebulaMessageItemsFragment extends BaseFragment {
    private final SparseArray<NebulaRow> toggles = new SparseArray<>();
    private NebulaMenuPreview sample;
    private LinearLayout content;
    private ScrollView scroll;
    private boolean ordering;

    @Override public View createView(Context c) {
        NebulaFormUi.bar(this, actionBar, c, text("Пункты меню", "Menu items"));
        LinearLayout root = new LinearLayout(c);
        root.setOrientation(LinearLayout.VERTICAL);
        NebulaSettingsStyle.applyPageBackground(root);
        sample = NebulaMenuPreview.catalog(c, this);
        content = NebulaFormUi.column(c);
        scroll = NebulaFormUi.scroll(c, content);
        // Keep switches and the menu visible together. Small windows scroll as one page.
        LinearLayout.LayoutParams previewSize = new LinearLayout.LayoutParams(-1, -2);
        previewSize.setMargins(dp(16), dp(10), dp(16), 0);
        root.addView(sample, previewSize);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        root.addOnLayoutChangeListener((v, l, t, r, b, oldL, oldT, oldR, oldB) -> {
            boolean pin = b - t >= dp(494);
            if (pin == (sample.getParent() == root)) return;
            if (pin) {
                content.removeView(sample);
                root.addView(sample, 0, previewSize);
            } else {
                root.removeView(sample);
                content.addView(sample, 0, new LinearLayout.LayoutParams(-1, -2));
            }
        });
        render();
        return fragmentView = NebulaSettingsLayout.wrap(c, actionBar, root, -74);
    }

    private void render() {
        Context c = content.getContext();
        boolean inline = sample.getParent() == content;
        content.removeAllViews();
        if (inline) content.addView(sample, new LinearLayout.LayoutParams(-1, -2));
        toggles.clear();
        LinearLayout choices = new LinearLayout(c);
        for (boolean mode : new boolean[]{false, true}) {
            NebulaButton option = new NebulaButton(c, ordering == mode ? NebulaButton.STYLE_TONAL : NebulaButton.STYLE_TEXT);
            option.setText(mode ? text("Порядок", "Order") : text("Видимость", "Visibility"));
            option.setMinimumHeight(dp(48));
            option.setSelected(ordering == mode);
            option.setOnClickListener(v -> {
                if (ordering == mode) return;
                ordering = mode;
                render();
                scroll.scrollTo(0, 0);
            });
            choices.addView(option, new LinearLayout.LayoutParams(0, -2, 1));
        }
        content.addView(choices);
        if (ordering) {
            content.addView(NebulaFormUi.note(c, text(
                    "Тяните за ручку или нажмите на неё, чтобы выбрать место в списке. Быстрые значки идут отдельно.",
                    "Drag a handle or tap it to choose a list position. Shortcuts have a separate order.")));
            NebulaCard order = new NebulaCard(c);
            bindOrder(order);
            content.addView(order);
        } else {
            for (int group = 0; group < NebulaMenuCatalog.GROUPS.length; group++) {
                NebulaCard card = new NebulaCard(c);
                for (int id : NebulaMenuCatalog.GROUPS[group]) {
                    NebulaRow row = new NebulaRow(c).icon(NebulaMenuCatalog.icon(id)).title(NebulaMenuCatalog.label(id))
                            .settingsLandingSize().trailing(NebulaRow.TRAIL_SWITCH)
                            .checked(NebulaMenuCatalog.selected(id)).withClick(v -> {
                                NebulaMessageMenuSettings.set(NebulaMenuCatalog.key(id), ((NebulaRow) v).toggleChecked());
                                dependencies();
                                sample.refresh(this::reveal, id);
                            });
                    card.add(row);
                    toggles.put(id, row);
                }
                NebulaFormUi.group(content, NebulaMenuCatalog.section(group), card);
            }
            dependencies();
        }
        content.addView(NebulaFormUi.note(c, text(
                "В примере собраны разные типы сообщений. В чате доступны только разрешённые действия.",
                "This sample combines different message types. Chats only show allowed actions.")));
        content.addView(new NebulaCard(c).add(new NebulaRow(c).icon(R.drawable.msg_reset)
                .title(text("Сбросить пункты меню", "Reset menu items")).settingsLandingSize().destructive()
                .withClick(v -> showDialog(new NebulaDialog.Builder(c, getResourceProvider())
                        .setTitle(text("Сбросить пункты меню?", "Reset menu items?"))
                        .setMessage(text("Вернутся исходный порядок и видимость. Оформление не изменится.",
                                "Restore the original order and visibility without changing appearance."))
                        .setPositiveButton(text("Сбросить", "Reset"), (d, i) -> {
                            NebulaMenuCatalog.reset();
                            render();
                            scroll.scrollTo(0, 0);
                        }).setNegativeButton(text("Отмена", "Cancel"), null).create()))));
        sample.refresh(this::reveal, 0);
    }

    private void dependencies() {
        update(NebulaMenuCatalog.PRIVATE, text("Нужны «Ответить» и «Переслать»", "Requires Reply and Forward"));
        update(NebulaMenuCatalog.SELECT, text("Нужно «Копировать»", "Requires Copy"));
    }

    private void update(int id, String reason) {
        NebulaRow row = toggles.get(id);
        boolean available = NebulaMenuCatalog.available(id);
        row.setEnabled(available);
        row.setAlpha(available ? 1f : .6f);
        row.checked(available && NebulaMenuCatalog.selected(id));
        row.subtitle(available ? "" : reason, false);
    }

    /** Tap a sample action to find its switch, including switches far below the fold. */
    private void reveal(int id) {
        NebulaRow row = toggles.get(id);
        if (row == null) {
            sample.announceForAccessibility(NebulaMenuCatalog.label(id));
            return;
        }
        Rect bounds = new Rect();
        row.getDrawingRect(bounds);
        content.offsetDescendantRectToMyCoords(row, bounds);
        scroll.smoothScrollTo(0, Math.max(0, bounds.centerY() - scroll.getHeight() / 2));
        row.highlight();
    }

    private void move(int id, int position) {
        int y = scroll.getScrollY();
        NebulaMessageMenuSettings.move(id, position);
        render();
        scroll.scrollTo(0, y);
        sample.refresh(this::reveal, id);
    }

    private void bindOrder(NebulaCard rows) {
        Context c = rows.getContext();
        ArrayList<Integer> order = NebulaMessageMenuSettings.order();
        for (int id : order) {
            LinearLayout line = new LinearLayout(c);
            line.setGravity(Gravity.CENTER_VERTICAL);
            NebulaRow label = new NebulaRow(c).title(NebulaMenuCatalog.label(id))
                    .icon(NebulaMenuCatalog.icon(id)).settingsLandingSize();
            label.setAlpha(NebulaMenuCatalog.selected(id) ? 1f : .55f);
            toggles.put(id, label);
            line.addView(label, new LinearLayout.LayoutParams(0, -2, 1));
            ImageView handle = new ImageView(c);
            handle.setImageResource(R.drawable.list_reorder);
            handle.setColorFilter(NebulaTheme.of(c).onSurfaceVariant());
            handle.setScaleType(ImageView.ScaleType.CENTER);
            handle.setContentDescription(text("Переместить: ", "Move: ") + NebulaMenuCatalog.label(id));
            handle.setOnClickListener(v -> {
                String[] positions = new String[order.size()];
                for (int n = 0; n < positions.length; n++)
                    positions[n] = (n + 1) + " · " + NebulaMenuCatalog.label(order.get(n));
                showDialog(new NebulaDialog.Builder(c, getResourceProvider())
                        .setTitle(text("Переместить на место", "Move to position"))
                        .setSelectedIndex(order.indexOf(id)).setItems(positions, (d, position) -> move(id, position)).create());
            });
            handle.setOnLongClickListener(v -> v.startDrag(ClipData.newPlainText("", ""),
                    new View.DragShadowBuilder(line), line, 0));
            line.setTag(id);
            line.setOnDragListener((v, event) -> {
                if (!(event.getLocalState() instanceof View)) return false;
                View source = (View) event.getLocalState();
                if (source.getParent() != rows) return false;
                switch (event.getAction()) {
                    case DragEvent.ACTION_DRAG_ENTERED: v.setAlpha(.55f); break;
                    case DragEvent.ACTION_DRAG_EXITED:
                    case DragEvent.ACTION_DRAG_ENDED: v.setAlpha(1f); break;
                    case DragEvent.ACTION_DROP:
                        if (source != v) rows.post(() -> move((Integer) source.getTag(), order.indexOf(id)));
                        break;
                }
                return true;
            });
            line.addView(handle, new LinearLayout.LayoutParams(dp(54), dp(54)));
            rows.add(line);
        }
    }
}
