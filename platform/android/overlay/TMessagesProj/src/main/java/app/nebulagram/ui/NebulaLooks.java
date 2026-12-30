package app.nebulagram.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import java.util.Calendar;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.UserConfig;
import org.telegram.ui.ActionBar.Theme;

public final class NebulaLooks {
    private static Context context() { return ApplicationLoader.applicationContext; }
    static SharedPreferences profiles() { return context().getSharedPreferences("nebula_looks_v1",0); }
    private static SharedPreferences main() { return context().getSharedPreferences("nebulagram",0); }
    static NebulaLook current() {
        SharedPreferences p=main();
        return new NebulaLook(NebulaGlass.value("opacity",63),NebulaGlass.value("blur",40),
                NebulaGlass.value("refraction",68),p.getBoolean("liquid_animations",true)?1:0,
                Math.min(3,NebulaGlass.value("flow",0)),NebulaBubbleOutline.enabled()?1:0,
                NebulaBubbleOutline.steps(),NebulaBubbleOutline.color(false)&0xffffff,
                NebulaBubbleOutline.color(true)&0xffffff,Math.max(12,Math.min(24,SharedConfig.fontSize)),
                p.getBoolean("glass_highlights",true)?1:0,NebulaGlass.value("depth",35),
                NebulaGlass.custom()?1:0,profiles().getInt("density",0));
    }
    static void apply(NebulaLook look, boolean remember) {
        if (look==null) return;
        SharedPreferences.Editor state=profiles().edit();
        if (remember) state.putString("undo",current().code());
        int[] v=look.values;
        state.putInt("density",v[13]).apply();
        main().edit().putInt("glass_opacity",v[0]).putInt("glass_blur",v[1])
            .putInt("glass_refraction",v[2]).putBoolean("liquid_animations",v[3]==1)
            .putInt("glass_flow",v[4]).putBoolean("glass_highlights",v[10]==1)
            .putInt("glass_depth",v[11]).putBoolean("glass_custom",v[12]==1).apply();
        NebulaMessagePreferences.prefs().edit().putBoolean(NebulaBubbleOutline.ENABLED,v[5]==1)
            .putInt(NebulaBubbleOutline.WIDTH,v[6]).putInt(NebulaBubbleOutline.IN,v[7]|0xff000000)
            .putInt(NebulaBubbleOutline.OUT,v[8]|0xff000000).apply();
        if (SharedConfig.fontSize!=v[9]) {
            SharedConfig.fontSize=v[9]; SharedConfig.fontSizeIsDefault=false;
            context().getSharedPreferences("mainconfig",0).edit().putInt("fons_size",v[9])
                    .putBoolean("fontSizeIsDefault",false).apply();
        }
        Theme.reloadAllResources(context());
        reload();
    }
    static void reload() {
        for(int a:UserConfig.getAccountIds()) if(UserConfig.getInstance(a).isClientActivated()) {
            NotificationCenter.getInstance(a).postNotificationName(NotificationCenter.dialogsNeedReload);
        }
    }
    static String folderKey(int account,int id) {
        return "folder."+UserConfig.getInstance(account).getClientUserId()+"."+id;
    }
    public static int density(int account,int type,int folder) {
        int id=0;
        if(type==7 || type==8) {
            MessagesController.DialogFilter f=MessagesController.getInstance(account).selectedDialogFilter[type-7];
            if(f!=null) id=f.id;
        } else if (type!=0 || folder!=0) return 0;
        return profiles().getInt(folderKey(account,id),profiles().getInt("density",0));
    }
    static NebulaLook slot(String key) {
        NebulaLook saved=NebulaLook.parse(profiles().getString("style."+key,""));
        if (saved!=null) return saved;
        return "day".equals(key) ? NebulaLook.WORK : NebulaLook.NIGHT;
    }
    private static final Handler handler=new Handler(Looper.getMainLooper());
    private static final Runnable next=NebulaLooks::resume;
    public static void resume() {
        handler.removeCallbacks(next);
        SharedPreferences p=profiles();
        if(!p.getBoolean("scheduled",false)) return;
        Calendar c=Calendar.getInstance();
        int minute=c.get(Calendar.HOUR_OF_DAY)*60+c.get(Calendar.MINUTE);
        int start=p.getInt("day",540), end=p.getInt("night",1260);
        String id=NebulaLook.evening(minute,start,end)?"night":"day";
        if(!id.equals(p.getString("last",""))) {
            p.edit().putString("last",id).apply();
            apply(slot(id),true);
        }
        long wait=Math.min((start-minute+1439)%1440+1,(end-minute+1439)%1440+1)*60000L
            -c.get(Calendar.SECOND)*1000L-c.get(Calendar.MILLISECOND);
        handler.postDelayed(next,Math.max(500L,Math.min(600000L,wait)));
    }
    public static void pause() { handler.removeCallbacks(next); }
}
