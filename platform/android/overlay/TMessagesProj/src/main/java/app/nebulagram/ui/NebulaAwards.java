package app.nebulagram.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import java.util.ArrayList;
import java.util.Date;
import java.text.DateFormat;
import org.telegram.SQLite.SQLiteCursor;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.MessagesStorage;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import static org.telegram.messenger.AndroidUtilities.dp;
import static app.nebulagram.ui.NebulaText.text;

/** Device-local milestones. Never read message bodies or send statistics. */
public final class NebulaAwards extends BaseFragment {
    static final int[][] GOALS={{1,5,10,25,50,100,250,500},{1,50,250,1000,2500,5000,10000,50000},{1,3,7,14,30,60,180,365},{1,5,20,50,100,250,500,1000}};
    static final String[] ICONS={"👋","💬","🔥","⭐"};
    private static final int PURPLE=0xff7052e9;
    static final String QUERY="SELECT count(DISTINCT CASE WHEN uid>0 AND uid!=? THEN uid END), count(*), count(DISTINCT date/86400), count(CASE WHEN uid=? THEN 1 END) FROM messages_v2 WHERE mid>0 AND out=1 AND send_state=0 AND date>0 AND uid<1099511627776 AND uid!=0";
    private final int selected;
    private final int[] values=new int[GOALS.length];
    private final long[] dates=new long[32];
    private LinearLayout body;
    private NebulaTheme colors;
    private int request;
    private long owner;
    private boolean failed;
    public NebulaAwards(int account){this(account,-1);}
    private NebulaAwards(int account,int selected){setCurrentAccount(account);this.selected=selected;}
    private String title(int id){
        if(id==0)return text("Привет!","Hello!");
        String[] names={text("Новые знакомства","New connections"),text("Красноречие","Eloquence"),text("На связи","In touch"),text("В избранном","Saved")};
        return names[id/8];
    }
    private String unit(int id){
        String[] labels={text("Личные чаты с отправленными сообщениями","Private chats messaged"),text("Отправленные сообщения","Messages sent"),text("Дни с отправленными сообщениями (UTC)","Days with sent messages (UTC)"),text("Сообщения в избранном","Saved messages")};
        return labels[id/8];
    }
    static int goal(int id){return GOALS[id/8][id%8];}
    private float ratio(int id){return Math.min(1f,values[id/8]/(float)goal(id));}
    private String date(int id){return DateFormat.getDateInstance().format(new Date(dates[id]));}
    @Override public View createView(Context context){
        colors=NebulaTheme.of(context);
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setTitle(text("Достижения","Achievements"));
        actionBar.setBackgroundColor(colors.surface());actionBar.setTitleColor(colors.onSurface());actionBar.setItemsColor(colors.onSurface(),false);
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick(){@Override public void onItemClick(int id){if(id==-1)finishFragment();}});
        ScrollView page=new ScrollView(context);fragmentView=page;
        page.setBackgroundColor(colors.surface());page.setFillViewport(true);
        body=column(context);body.setPadding(dp(16),dp(14),dp(16),dp(48));page.addView(body);
        label(body,text("Считаем прогресс…","Loading progress…"),16,false);
        owner=UserConfig.getInstance(currentAccount).getClientUserId();
        if(selected<0)load();else detail(selected);
        return page;
    }
    @Override public void onFragmentDestroy(){request++;super.onFragmentDestroy();}
    private void load(){
        int ticket=++request;
        final long accountOwner=owner;
        MessagesStorage storage=MessagesStorage.getInstance(currentAccount);
        storage.getStorageQueue().postRunnable(()->{
            int[] counts=new int[values.length];boolean ok=false;SQLiteCursor cursor=null;
            try{
                cursor=storage.getDatabase().queryFinalized(QUERY,accountOwner,accountOwner);
                if(cursor.next()){for(int i=0;i<counts.length;i++)counts[i]=cursor.intValue(i);ok=true;}
            }catch(Exception ignored){/* Display saved progress with a retry action. */}
            finally{if(cursor!=null)cursor.dispose();}
            boolean success=ok;
            AndroidUtilities.runOnUIThread(()->{
                if(ticket!=request||owner==0||owner!=UserConfig.getInstance(currentAccount).getClientUserId())return;
                failed=!success;
                SharedPreferences p=body.getContext().getSharedPreferences("nebula_awards_"+owner,0);
                SharedPreferences.Editor edit=p.edit();
                for(int i=0;i<values.length;i++){
                    values[i]=Math.max(counts[i],p.getInt("best"+i,0));edit.putInt("best"+i,values[i]);
                }
                long now=System.currentTimeMillis();
                for(int i=0;i<dates.length;i++)if(ratio(i)>=1){dates[i]=p.getLong("at"+i,now);edit.putLong("at"+i,dates[i]);}
                edit.apply();overview();
            });
        });
    }
    private void open(int id){
        NebulaAwards next=new NebulaAwards(currentAccount,id);
        System.arraycopy(values,0,next.values,0,values.length);System.arraycopy(dates,0,next.dates,0,dates.length);
        presentFragment(next);
    }
    private LinearLayout column(Context c){LinearLayout v=new LinearLayout(c);v.setOrientation(LinearLayout.VERTICAL);return v;}
    private LinearLayout card(LinearLayout host,int width){
        LinearLayout v=column(host.getContext());GradientDrawable g=new GradientDrawable();g.setCornerRadius(dp(21));g.setColor(colors.surfaceContainer());v.setBackground(g);
        v.setPadding(dp(15),dp(12),dp(15),dp(12));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(width,-2);lp.bottomMargin=dp(9);if(width>0)lp.rightMargin=dp(9);host.addView(v,lp);return v;
    }
    private TextView label(LinearLayout host,String value,int size,boolean strong){
        TextView v=new TextView(host.getContext());v.setText(value);v.setTextSize(size);v.setTextColor(strong?colors.onSurface():colors.onSurfaceVariant());
        if(strong)v.setTypeface(Typeface.DEFAULT_BOLD);v.setPadding(0,dp(4),0,dp(4));host.addView(v,new LinearLayout.LayoutParams(-1,-2));return v;
    }
    private void bar(LinearLayout host,float value){
        FrameLayout track=new FrameLayout(host.getContext());track.setBackgroundColor(0x33775bdd);View line=new View(host.getContext());line.setBackgroundColor(PURPLE);track.addView(line,new FrameLayout.LayoutParams(-1,-1));
        line.setPivotX(0);line.setScaleX(0);host.addView(track,new LinearLayout.LayoutParams(-1,dp(4)));
        if(NebulaShapeProgress.reducedMotion())line.setScaleX(value);else line.animate().scaleX(value).setDuration(470).start();
    }
    private void medal(LinearLayout host,int id,int size,boolean show){
        NebulaMedal v=new NebulaMedal(host.getContext(),ICONS[id/8],dates[id]!=0,show);
        host.addView(v,new LinearLayout.LayoutParams(-1,dp(size)));
    }
    private void overview(){
        body.removeAllViews();ArrayList<Integer> earned=new ArrayList<>(),near=new ArrayList<>();
        for(int id=0;id<dates.length;id++){
            if(dates[id]!=0)earned.add(id);else if(id%8==0||dates[id-1]!=0)near.add(id);
        }
        java.util.Collections.sort(earned,(a,b)->Long.compare(dates[b],dates[a]));
        java.util.Collections.sort(near,(a,b)->Float.compare(ratio(b),ratio(a)));
        LinearLayout summary=card(body,-1);float part=earned.size()/(float)dates.length;
        label(summary,earned.size()+" / "+dates.length+"     ·     "+Math.round(100*part)+" %",26,true);bar(summary,part);
        label(summary,text("Получено на этом устройстве","Earned on this device"),13,false);
        if(failed)label(body,text("Нет доступа к статистике. Повторить","Stats unavailable. Retry"),16,true).setOnClickListener(v->load());
        if(!earned.isEmpty()){
            label(body,text("Недавние","Recent"),19,true);
            HorizontalScrollView scroll=new HorizontalScrollView(body.getContext());scroll.setHorizontalScrollBarEnabled(false);body.addView(scroll,new LinearLayout.LayoutParams(-1,-2));
            LinearLayout row=new LinearLayout(body.getContext());scroll.addView(row);
            for(int id:earned){LinearLayout item=card(row,dp(148));medal(item,id,62,false);label(item,title(id),15,true);label(item,date(id),12,false);item.setOnClickListener(v->open(id));}
        }
        if(!near.isEmpty())label(body,text("Почти получено","Almost there"),19,true);
        for(int id:near){LinearLayout item=card(body,-1);label(item,ICONS[id/8]+"   "+title(id)+"   ›",16,true);progress(item,id);item.setOnClickListener(v->open(id));}
        label(body,text("Учитывается доступная на устройстве история. Дата награды — день первого обнаружения. Содержимое сообщений не читается.","Based on local history. Awards are dated when first detected. Message contents are not read."),13,false);
        if(!earned.isEmpty()&&!NebulaShapeProgress.reducedMotion())NebulaMedal.celebrate((ViewGroup)fragmentView,ICONS[earned.get(0)/8]);
    }
    private void progress(LinearLayout box,int id){
        label(box,unit(id),14,false);label(box,values[id/8]+" / "+goal(id)+"     ·     "+Math.round(ratio(id)*100)+" %",15,true);bar(box,ratio(id));
    }
    private void detail(int id){
        body.removeAllViews();boolean won=dates[id]!=0;
        GradientDrawable glow=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{won?0x55ff9228:0x435d40e0,colors.surface()});body.setBackground(glow);
        medal(body,id,214,true);label(body,title(id),26,true).setGravity(Gravity.CENTER);
        label(body,unit(id)+": "+goal(id),15,false).setGravity(Gravity.CENTER);
        label(body,text("Ступень ","Level ")+(id%8+1)+" / 8",14,true).setGravity(Gravity.CENTER);
        LinearLayout state=card(body,-1);if(won)label(state,text("✓  Получено  ·  ","✓  Earned  ·  ")+date(id),16,true);else progress(state,id);
        LinearLayout series=card(body,-1);label(series,text("Серия","Series"),18,true);
        HorizontalScrollView scroll=new HorizontalScrollView(body.getContext());series.addView(scroll,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout row=new LinearLayout(body.getContext());scroll.addView(row);
        for(int i=0;i<8;i++){
            final int key=id/8*8+i;LinearLayout option=column(body.getContext());row.addView(option,new LinearLayout.LayoutParams(dp(66),-2));
            if(key==id){GradientDrawable g=new GradientDrawable();g.setColor(0x337659ec);g.setCornerRadius(dp(15));option.setBackground(g);}
            medal(option,key,58,false);label(option,""+goal(key),13,true).setGravity(Gravity.CENTER);option.setOnClickListener(v->detail(key));
        }
        scroll.post(()->scroll.scrollTo(dp(66)*(id%8)-scroll.getWidth()/2+dp(33),0));
    }
}
