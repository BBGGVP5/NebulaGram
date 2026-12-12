package app.nebulagram.ui;
import static app.nebulagram.ui.NebulaText.text;
import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import org.telegram.ui.ActionBar.BaseFragment;

public final class NebulaMessageMenuFragment extends BaseFragment {
    private LinearLayout content;
    @Override public View createView(Context c){
        NebulaFormUi.bar(this,actionBar,c,text("Меню сообщения","Message menu"));content=NebulaFormUi.column(c);
        content.addView(new NebulaSettingsHero(c,"💬",text("Меню сообщения","Message menu"),text("Нужные действия всегда под рукой","Keep the actions you use within reach")));
        View preview=new NebulaControlsPreview(c,NebulaControlsPreview.MESSAGE);
        preview.setContentDescription(text("Предпросмотр меню: нажмите на сообщение","Menu preview: tap the message"));
        preview.setOnClickListener(this::previewMenu);
        content.addView(preview);
        content.addView(NebulaFormUi.note(c,text("Нажмите на сообщение, чтобы проверить меню","Tap the message to preview the menu")));
        NebulaCard layout=new NebulaCard(c);
        layout.add(toggle(c,"split",true,"Строка быстрых действий","Quick action row").subtitle(text("Ответ, копирование, изменение и пересылка — иконками под списком","Reply, copy, edit and forward as icons below the list"),false));
        layout.add(toggle(c,"cherry_motion",true,"Анимация как в Cherrygram","Cherrygram animation").subtitle(text("Меню вырастает из сообщения с лёгкой пружиной","The menu grows out of the message with a light spring"),false));
        layout.add(toggle(c,"compact",false,"Компактный вид","Compact appearance"));
        layout.add(new NebulaRow(c).title(text("Размытие фона","Background blur")).trailing(NebulaRow.TRAIL_SWITCH).checked(NebulaAppearance.messageMenuBlur()).withClick(v->NebulaAppearance.setMessageMenuBlur(((NebulaRow)v).toggleChecked())));
        layout.add(new NebulaRow(c).title(text("Меню под сообщением","Menu below the message")).trailing(NebulaRow.TRAIL_SWITCH).checked(NebulaAppearance.messageMenuBelow()).withClick(v->NebulaAppearance.setMessageMenuBelow(((NebulaRow)v).toggleChecked())));
        layout.add(new NebulaRow(c).title(text("Высота меню","Menu height")).subtitle(NebulaMessageMenuSettings.heightPercent()+"%",true).trailing(NebulaRow.TRAIL_CHEVRON).withClick(v->{
            String[] labels={"35%","45%","55%","65%","80%"};int[] values={35,45,55,65,80};
            showDialog(new NebulaDialog.Builder(c,getResourceProvider()).setTitle(text("Высота меню","Menu height")).setSelectedIndex(java.util.Arrays.binarySearch(values,NebulaMessageMenuSettings.heightPercent())).setItems(labels,(d,i)->{NebulaMessageMenuSettings.heightPercent(values[i]);((NebulaRow)v).subtitle(labels[i],true);}).create());
        }));
        NebulaFormUi.group(content,text("Оформление","Appearance"),layout);
        NebulaCard items=new NebulaCard(c);
        int[] ids = NebulaMessageMenuSettings.ACTIONS;
        String[] ru={"Ответить","Переслать","Копировать","Сохранить в галерею","Сохранить медиа","Сохранить в загрузки","Поделиться","Копировать ссылку","Пожаловаться","Перевести","Расшифровать","Добавить в список дел"};
        String[] en={"Reply","Forward","Copy","Save to gallery","Save media","Save to downloads","Share","Copy link","Report","Translate","Transcribe","Add to checklist"};
        LinearLayout ordered = new LinearLayout(c);
        ordered.setOrientation(LinearLayout.VERTICAL);
        bindActions(ordered, ids, ru, en);
        items.add(ordered);
        items.add(toggle(c,"sound",true,"Сохранить звук","Save sound"));
        items.add(toggle(c,"tools",true,"Инструменты NebulaGram","NebulaGram tools"));
        NebulaFormUi.group(content,text("Действия","Actions"),items);
        content.addView(NebulaFormUi.note(c,text("Появляются только действия, доступные для выбранного сообщения. Редактирование и удаление всегда остаются доступны. Настройки применяются при следующем открытии меню.","Only actions available for the selected message are shown. Edit and delete always stay available. Changes apply the next time you open it.")));
        NebulaCard forwarding=new NebulaCard(c);
        forwarding.add(new NebulaRow(c).title(text("Редактирование перед пересылкой","Edit before forwarding"))
                .subtitle(text("Меняйте текст и подписи до отправки. Несколько сообщений открываются по очереди; вложения и альбомы сохраняются.","Edit text and captions before sending. Selected messages open one by one; media and albums stay intact."),false)
                .trailing(NebulaRow.TRAIL_SWITCH).checked(NebulaForwardEditing.enabled())
                .withClick(v->NebulaForwardEditing.setEnabled(((NebulaRow)v).toggleChecked())));
        NebulaFormUi.group(content,text("Пересылка","Forwarding"),forwarding);
        return fragmentView=NebulaSettingsLayout.wrap(c,actionBar,NebulaFormUi.scroll(c,content),-28);
    }
    private void bindActions(LinearLayout rows, int[] ids, String[] ru, String[] en) {
        Context c = rows.getContext();
        rows.removeAllViews();
        java.util.ArrayList<Integer> order = NebulaMessageMenuSettings.order();
        for (int id : order) {
            int index = 0;
            while (ids[index] != id) index++;
            LinearLayout line = new LinearLayout(c);
            line.setGravity(android.view.Gravity.CENTER_VERTICAL);
            line.addView(toggle(c, "action_" + id, true, ru[index], en[index]), new LinearLayout.LayoutParams(0, -2, 1));
            android.widget.TextView handle = new android.widget.TextView(c);
            handle.setText("≡");
            handle.setTextSize(24);
            handle.setTextColor(NebulaTheme.of(c).onSurfaceVariant());
            handle.setGravity(android.view.Gravity.CENTER);
            handle.setContentDescription(text("Переместить ", "Move ") + text(ru[index], en[index]));
            handle.setOnClickListener(v -> {
                String[] positions = new String[order.size()];
                for (int n = 0; n < positions.length; n++) {
                    int item = 0;
                    while (ids[item] != order.get(n)) item++;
                    positions[n] = (n + 1) + " · " + text(ru[item], en[item]);
                }
                new NebulaDialog.Builder(c).setTitle(text("Переместить на место", "Move to position"))
                        .setSelectedIndex(order.indexOf(id)).setItems(positions, (dialog, position) -> {
                            NebulaMessageMenuSettings.move(id, position);
                            bindActions(rows, ids, ru, en);
                        }).show();
            });
            handle.setOnLongClickListener(v -> v.startDrag(android.content.ClipData.newPlainText("", ""),
                    new View.DragShadowBuilder(line), line, 0));
            line.setTag(id);
            line.setOnDragListener((v, event) -> {
                if (!(event.getLocalState() instanceof View)) return false;
                View source = (View) event.getLocalState();
                if (source.getParent() != rows) return false;
                switch (event.getAction()) {
                    case android.view.DragEvent.ACTION_DRAG_ENTERED: v.setAlpha(.55f); break;
                    case android.view.DragEvent.ACTION_DRAG_EXITED:
                    case android.view.DragEvent.ACTION_DRAG_ENDED: v.setAlpha(1f); break;
                    case android.view.DragEvent.ACTION_DROP:
                        NebulaMessageMenuSettings.move((Integer) source.getTag(), order.indexOf(id));
                        rows.post(() -> bindActions(rows, ids, ru, en));
                        break;
                }
                return true;
            });
            line.addView(handle, new LinearLayout.LayoutParams(NebulaFormUi.dp(48), NebulaFormUi.dp(48)));
            rows.addView(line);
        }
    }

    private void previewMenu(View anchor){
        java.util.ArrayList<CharSequence> labels=new java.util.ArrayList<>(java.util.Arrays.asList(
            text("Ответить","Reply"),text("Переслать","Forward"),text("Копировать","Copy"),text("Перевести","Translate"),text("Редактировать","Edit"),text("Удалить","Delete")));
        java.util.ArrayList<Integer> ids=new java.util.ArrayList<>(java.util.Arrays.asList(8,2,3,29,12,1));
        java.util.ArrayList<Integer> icons=new java.util.ArrayList<>(java.util.Arrays.asList(
            org.telegram.messenger.R.drawable.menu_reply,org.telegram.messenger.R.drawable.msg_forward,
            org.telegram.messenger.R.drawable.msg_copy,org.telegram.messenger.R.drawable.msg_translate,
            org.telegram.messenger.R.drawable.msg_edit,org.telegram.messenger.R.drawable.msg_delete));
        NebulaMessageMenuSettings.filter(labels,icons,ids);
        org.telegram.ui.Components.ItemOptions menu=org.telegram.ui.Components.ItemOptions.makeOptions(this,anchor,true,false,false);
        for(int i=0;i<ids.size();i++){
            CharSequence label=labels.get(i);
            menu.add(icons.get(i),label,()->android.widget.Toast.makeText(getContext(),text("Предпросмотр: ","Preview: ")+label,android.widget.Toast.LENGTH_SHORT).show());
            if(NebulaMessageMenuSettings.enabled("compact",false)){
                menu.getLast().setItemHeight(48);menu.getLast().getTextView().setTextSize(14);
            }
        }
        if(NebulaAppearance.messageMenuBelow()) menu.allowMoveScrim().hideScrimUnder().keepScrimOpaque();
        menu.forceBottom(NebulaAppearance.messageMenuBelow()).setMaxHeight(org.telegram.messenger.AndroidUtilities.displaySize.y*NebulaMessageMenuSettings.heightPercent()/100).show();
    }
    private NebulaRow toggle(Context c,String key,boolean fallback,String ru,String en){return new NebulaRow(c).title(text(ru,en)).trailing(NebulaRow.TRAIL_SWITCH).checked(NebulaMessageMenuSettings.enabled(key,fallback)).withClick(v->NebulaMessageMenuSettings.set(key,((NebulaRow)v).toggleChecked()));}
}
