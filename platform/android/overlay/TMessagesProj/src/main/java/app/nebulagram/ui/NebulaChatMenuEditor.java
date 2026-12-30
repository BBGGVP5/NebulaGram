package app.nebulagram.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.*;
import android.widget.*;
import java.util.*;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.ui.ActionBar.*;
import static app.nebulagram.ui.NebulaFormUi.dp;
import static app.nebulagram.ui.NebulaText.text;

/** Only reorder live Telegram-provided commands. No command is recreated by id. */
public final class NebulaChatMenuEditor {
    private final String scope;
    private final ActionBarMenuItem button;
    private final BaseFragment host;
    private final SharedPreferences store=ApplicationLoader.applicationContext.getSharedPreferences("nebula_ellipsis_v1",0);
    private final List<View> hidden=new ArrayList<>();
    private boolean expanded;
    private View more;
    public NebulaChatMenuEditor(BaseFragment host,ActionBarMenuItem button,int type) {
        this.host=host;this.button=button;scope="chat."+type+".";
        button.nebulaEditMenu=this::edit;
    }
    private int id(View v){return (Integer)v.getTag();}
    private List<ActionBarMenuSubItem> entries(){
        ActionBarPopupWindow.ActionBarPopupWindowLayout panel=button.getPopupLayout();
        ArrayList<ActionBarMenuSubItem> rows=new ArrayList<>();
        HashSet<Integer> ids=new HashSet<>();
        for(int i=0;i<panel.getItemsCount();i++){
            View v=panel.getItemAt(i);
            if(v instanceof ActionBarMenuSubItem && v.getVisibility()==View.VISIBLE &&
                    v.getTag() instanceof Integer && ids.add(id(v)))rows.add((ActionBarMenuSubItem)v);
        }
        rows.sort(Comparator.comparingInt(v->store.getInt(scope+"pos."+id(v),10000)));
        return rows;
    }
    public void restore(){
        if(more!=null && more.getParent() instanceof ViewGroup)((ViewGroup)more.getParent()).removeView(more);
        more=null;
        for(View v:hidden) v.setVisibility(View.VISIBLE);
        hidden.clear();
    }
    public void show(){
        restore();
        boolean all=expanded;expanded=false;
        if(!store.contains(scope+"edited"))return;
        List<ActionBarMenuSubItem> rows=entries();
        if(rows.isEmpty())return;
        ViewGroup parent=(ViewGroup)rows.get(0).getParent();
        ArrayList<Integer> positions=new ArrayList<>();
        for(View v:rows) positions.add(parent.indexOfChild(v));
        Collections.sort(positions);
        for(View row:rows)parent.removeView(row);
        int i=0;
        for(View row:rows){
            parent.addView(row,positions.get(i++));
            if(!all && store.getBoolean(scope+"more."+id(row),false)) {
                hidden.add(row);row.setVisibility(View.GONE);
            }
        }
        if(hidden.isEmpty())return;
        Context c=parent.getContext();
        TextView extra=label(c,text("•••    Ещё","•••    More")+"   "+hidden.size(),true);
        extra.setPadding(dp(18),0,dp(18),0);
        extra.setOnClickListener(v->{
            expanded=true;
            button.closeSubMenu();
            button.postDelayed(()->{
                if(expanded && button.isShown())button.toggleSubMenu();
                expanded=false;
            },300);
        });
        more=extra;
        parent.addView(extra,new LinearLayout.LayoutParams(-1,dp(48)));
    }
    private static TextView label(Context c,CharSequence value,boolean accent){
        TextView t=new TextView(c);
        t.setText(value);t.setGravity(Gravity.CENTER_VERTICAL);t.setTextSize(15);
        t.setTextColor(accent?NebulaTheme.of(c).primary():NebulaTheme.of(c).onSurface());
        t.setSingleLine();t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        return t;
    }
    private void edit(){
        List<ActionBarMenuSubItem> rows=entries();
        if(rows.isEmpty())return;
        Context c=button.getContext();
        ScrollView scroll=new ScrollView(c);
        LinearLayout list=new LinearLayout(c);list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list);
        Set<Integer> secondary=new HashSet<>();
        for(ActionBarMenuSubItem item:rows) {
            int key=id(item);
            if(store.getBoolean(scope+"more."+key,false))secondary.add(key);
            LinearLayout row=new LinearLayout(c);row.setTag(key);
            row.setPadding(dp(12),0,dp(14),0);
            TextView grip=label(c,"≡",true); grip.setTextSize(23);grip.setGravity(Gravity.CENTER);
            grip.setContentDescription(text("Переместить выше","Move up"));
            grip.setOnClickListener(v->{int pos=list.indexOfChild(row);if(pos>0){list.removeView(row);list.addView(row,pos-1);}});
            grip.setOnTouchListener(new View.OnTouchListener(){
                float down;
                @Override public boolean onTouch(View v,MotionEvent event){
                    switch(event.getActionMasked()){
                    case MotionEvent.ACTION_DOWN:
                        down=event.getRawY();scroll.requestDisallowInterceptTouchEvent(true);row.setAlpha(.65f);break;
                    case MotionEvent.ACTION_MOVE:
                        float delta=event.getRawY()-down;
                        row.setTranslationY(delta);row.setElevation(dp(4));break;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        int from=list.indexOfChild(row),to=Math.max(0,Math.min(list.getChildCount()-1,from+Math.round(row.getTranslationY()/Math.max(1,row.getHeight()))));
                        row.setTranslationY(0);row.setElevation(0);row.setAlpha(1);scroll.requestDisallowInterceptTouchEvent(false);
                        if(event.getActionMasked()==MotionEvent.ACTION_UP){
                            if(from!=to){list.removeView(row);list.addView(row,to);}
                            else if(Math.abs(event.getRawY()-down)<dp(5))v.performClick();
                        }
                        break;
                    }
                    return true;
                }
            });
            row.addView(grip,new LinearLayout.LayoutParams(dp(42),-1));
            row.addView(label(c,item.getTextView().getText(),false),new LinearLayout.LayoutParams(0,-1,1));
            String yes=text("В меню","Menu"),no=text("Ещё","More");
            TextView toggle=label(c,secondary.contains(key)?no:yes,true);toggle.setGravity(Gravity.CENTER);
            toggle.setOnClickListener(v->{if(!secondary.remove(key))secondary.add(key);toggle.setText(secondary.contains(key)?no:yes);});
            row.addView(toggle,new LinearLayout.LayoutParams(dp(70),-1));
            list.addView(row,new LinearLayout.LayoutParams(-1,dp(52)));
        }
        host.showDialog(new AlertDialog.Builder(c).setTitle(text("Меню чата","Chat menu"))
            .setView(scroll).setPositiveButton(text("Сохранить","Save"),(d,i)->{
                SharedPreferences.Editor e=store.edit().putBoolean(scope+"edited",true);
                for(int pos=0;pos<list.getChildCount();pos++){
                    int key=id(list.getChildAt(pos));
                    e.putInt(scope+"pos."+key,pos).putBoolean(scope+"more."+key,secondary.contains(key));
                }
                e.apply();
            }).setNegativeButton(text("Отмена","Cancel"),null).create());
    }
}
