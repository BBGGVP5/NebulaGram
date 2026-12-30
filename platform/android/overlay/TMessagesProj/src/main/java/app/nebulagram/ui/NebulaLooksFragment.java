package app.nebulagram.ui;

import android.app.TimePickerDialog;
import android.content.*;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import androidx.core.content.FileProvider;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.AlertDialog;
import java.io.*;
import java.util.*;
import static app.nebulagram.ui.NebulaFormUi.dp;
import static app.nebulagram.ui.NebulaText.text;

public final class NebulaLooksFragment extends BaseFragment {
    private LinearLayout content;
    private SharedPreferences store;
    private Context c;
    @Override public View createView(Context context) {
        c=context;
        NebulaFormUi.bar(this,actionBar,c,text("Профили оформления","Appearance profiles"));
        content=NebulaFormUi.column(c);
        store=NebulaLooks.profiles();
        ScrollView scroll=NebulaFormUi.scroll(c,content);
        build();
        return fragmentView=NebulaSettingsLayout.wrap(c,actionBar,scroll);
    }
    private NebulaRow row(String label,String desc,Runnable run) {
        return new NebulaRow(c).title(label).subtitle(desc,false).trailing(NebulaRow.TRAIL_CHEVRON)
            .withClick(v -> run.run());
    }
    private String dayTitle(String key) {
        return key.equals("day")?text("Работа","Work"):text("Вечер","Evening");
    }
    private String detail(NebulaLook look) {
        int[] v=look.values;
        String[] flow={text("Капля","Droplet"),text("Плавно","Smooth"),text("По очереди","Staggered"),text("Классика","Classic")};
        return v[9]+" sp  ·  "+(v[3]==0?text("Без анимации","No motion"):flow[v[4]])+"  ·  "+
            (v[5]==1?text("Обводка ","Outline ")+(v[6]*.5f)+" dp":text("Без обводки","No outline"));
    }
    private void toast(String msg){Toast.makeText(c,msg,Toast.LENGTH_SHORT).show();}
    private void use(NebulaLook style) {
        NebulaLooks.apply(style,true);
        build();
        toast(text("Применено. Можно вернуть предыдущий вид","Applied. You can restore the previous look"));
    }
    private void build() {
        content.removeAllViews();
        NebulaLook current=NebulaLooks.current();
        content.addView(preview(current),new LinearLayout.LayoutParams(-1,dp(158)));
        content.addView(NebulaFormUi.note(c,detail(current)));
        NebulaCard profiles=new NebulaCard(c);
        for(String key:new String[]{"day","night"}) {
            profiles.add(row(dayTitle(key),detail(NebulaLooks.slot(key)),()->slot(key)));
        }
        NebulaLook undo=NebulaLook.parse(store.getString("undo",""));
        if(undo!=null) profiles.add(row(text("Вернуть предыдущий вид","Restore previous look"),detail(undo),()->use(undo)));
        NebulaFormUi.group(content,text("Мои профили","My profiles"),profiles);
        NebulaCard times=new NebulaCard(c);
        boolean scheduled=store.getBoolean("scheduled",false);
        times.add(NebulaExtras.toggle(c,R.drawable.msg_customize,text("По расписанию","Schedule"),
            text("Время устройства. При открытии применяется текущий профиль","Local time. Also applied on launch"),
            scheduled,v->{store.edit().putBoolean("scheduled",v).remove("last").apply(); NebulaLooks.resume();content.post(this::build);}));
        if(scheduled) for(String k:new String[]{"day","night"}) {
            int m=store.getInt(k,k.equals("day")?540:1260);
            times.add(row(dayTitle(k),String.format(Locale.ROOT,"%02d:%02d",m/60,m%60),()->
                new TimePickerDialog(c,(view,h,min)->{
                    if(h*60+min==store.getInt(k.equals("day")?"night":"day",k.equals("day")?1260:540)) {
                        toast(text("Начало профилей должно отличаться","Choose two different start times"));return;
                    }
                    store.edit().putInt(k,h*60+min).remove("last").apply(); NebulaLooks.resume(); build();
                },m/60,m%60,true).show()));
        }
        NebulaFormUi.group(content,text("Автоматически","Automatic switching"),times);
        NebulaCard folders=new NebulaCard(c);
        folder(folders,0,text("Все чаты","All chats"));
        for(MessagesController.DialogFilter f:MessagesController.getInstance(currentAccount).dialogFilters)
            if(f.id!=0) folder(folders,f.id,f.name);
        NebulaFormUi.group(content,text("Вид папок","Folder layouts"),folders);
        content.addView(NebulaFormUi.note(c,text("Логи — компактные строки, секунды и отметка ошибок. Личные — крупные аватарки и три строки.","Logs shows seconds and highlights errors. Personal uses larger avatars and three lines.")));
        NebulaCard sharing=new NebulaCard(c);
        sharing.add(row(text("Поделиться карточкой","Share a card"),text("Превью и код оформления","Preview and style code"),this::share));
        sharing.add(row(text("Копировать код","Copy code"),"NG1",()->copy(NebulaLooks.current())));
        sharing.add(row(text("Примерить по коду","Preview a code"),text("Вставьте подпись карточки","Paste the card caption"),this::importCode));
        NebulaFormUi.group(content,text("Обмен оформлением","Share a look"),sharing);
    }
    private void folder(NebulaCard card,int id,String name) {
        String key=NebulaLooks.folderKey(currentAccount,id);
        String[] labels={text("Как в профиле","Follow profile"),text("Обычный","Standard"),text("Логи","Logs"),text("Личные","Personal")};
        card.add(row(name,labels[store.getInt(key,-1)+1],()->showDialog(new AlertDialog.Builder(c)
            .setTitle(name).setItems(labels,(d,i)->{
                if(i==0)store.edit().remove(key).apply();
                else store.edit().putInt(key,i-1).apply();
                NebulaLooks.reload();build();
            }).create())));
    }
    private void slot(String key) {
        String[] actions={text("Применить","Apply"),text("Сохранить текущий вид","Save current look"),text("Сбросить профиль","Reset profile")};
        showDialog(new AlertDialog.Builder(c).setTitle(dayTitle(key)).setItems(actions,(d,i)->{
            if(i==0)use(NebulaLooks.slot(key));
            else {
                if(i==1)store.edit().putString("style."+key,NebulaLooks.current().code()).apply();
                else store.edit().remove("style."+key).apply();
                build();
            }
        }).create());
    }
    private void importCode() {
        EditText field=NebulaFormUi.field(c,text("Код NG1","NG1 code"),3,4096);
        showDialog(new AlertDialog.Builder(c).setTitle(text("Оформление из сообщения","Look from a message"))
            .setView(field).setPositiveButton(text("Превью","Preview"),(dialog,which)->{
                NebulaLook style=NebulaLook.parse(field.getText().toString());
                if(style==null){toast(text("Не удалось прочитать код NG1","Invalid NG1 code"));return;}
                LinearLayout body=NebulaFormUi.column(c);
                body.addView(preview(style),new LinearLayout.LayoutParams(-1,dp(158)));
                body.addView(NebulaFormUi.note(c,detail(style)));
                showDialog(new AlertDialog.Builder(c).setTitle(text("Примерить оформление","Try this look"))
                    .setView(body).setPositiveButton(text("Применить","Apply"),(d,i)->use(style))
                    .setNegativeButton(text("Отмена","Cancel"),null).create());
            }).setNegativeButton(text("Отмена","Cancel"),null).create());
    }
    private void copy(NebulaLook style) {
        ((ClipboardManager)c.getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("NebulaGram",style.code()));
        toast(text("Код скопирован","Code copied"));
    }
    private View preview(NebulaLook look) {
        final int[] v=look.values;
        return new View(c) {
            final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
            protected void onDraw(Canvas canvas) {
                int w=getWidth(), h=getHeight();
                p.setStyle(Paint.Style.FILL);
                p.setShader(new LinearGradient(0,0,w,h,0xff293a55,0xff11151f,Shader.TileMode.CLAMP));
                canvas.drawRoundRect(0,0,w,h,dp(18),dp(18),p);p.setShader(null);
                p.setTextSize(dp(14));p.setColor(0xffc7dcff);canvas.drawText("NebulaGram",dp(16),dp(26),p);
                for(int i=0;i<2;i++){
                    String label=i==0?text("Как тебе?","Like it?"):text("Оставляем","Keep it");
                    p.setTextSize(dp(v[9]));
                    float width=Math.min(w-dp(20),p.measureText(label)+dp(28));
                    float left=i==0?dp(12):w-dp(12)-width, y=dp(39+53*i);
                    RectF r=new RectF(left,y,left+width,y+dp(43));
                    p.setColor(i==0?0xff29384c:0xff305984);
                    p.setStyle(Paint.Style.FILL);canvas.drawRoundRect(r,dp(19),dp(19),p);
                    if(v[5]!=0){p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(.5f*v[6]));
                        p.setColor(0xff000000|v[7+i]);canvas.drawRoundRect(r,dp(19),dp(19),p);}
                    p.setStyle(Paint.Style.FILL);p.setColor(Color.WHITE);
                    canvas.drawText(label,left+dp(14),r.centerY()-(p.ascent()+p.descent())/2,p);
                }
            }
        };
    }
    private void share() {
        NebulaLook style=NebulaLooks.current();
        String caption=text("Оформление NebulaGram","NebulaGram style")+"\n"+detail(style)+"\n"+style.code();
        Intent send=new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,caption);
        try {
            View card=preview(style);int width=dp(340),height=dp(158);card.layout(0,0,width,height);
            Bitmap bitmap=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);
            card.draw(new Canvas(bitmap));
            File file=new File(org.telegram.messenger.AndroidUtilities.getCacheDir(),"look-"+Integer.toHexString(style.code().hashCode())+".png");
            try(FileOutputStream stream=new FileOutputStream(file)){bitmap.compress(Bitmap.CompressFormat.PNG,100,stream);}
            bitmap.recycle();
            android.net.Uri uri=FileProvider.getUriForFile(c,ApplicationLoader.getApplicationId()+".provider",file);
            send.setType("image/png").putExtra(Intent.EXTRA_STREAM,uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch(Exception unavailable){ /* The text still carries the full style. */ }
        try { c.startActivity(Intent.createChooser(send,text("Поделиться","Share"))); }
        catch(ActivityNotFoundException e){copy(style);}
    }
}
