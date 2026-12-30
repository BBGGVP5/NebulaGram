package app.nebulagram.ui;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.Build;
import android.widget.Toast;
import java.util.*;
import org.telegram.messenger.*;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.LaunchActivity;
import static app.nebulagram.ui.NebulaText.text;

/** Stores message identifiers and a deadline only. Never pins or sends anything to Telegram. */
public final class NebulaAwaitReply {
    private static Context app(){ return ApplicationLoader.applicationContext; }
    private static SharedPreferences prefs(){return app().getSharedPreferences("nebula_await_reply",0);}
    private static String key(long owner,long peer,int mid){return owner+":"+peer+":"+mid;}
    private static final Set<String> overdue=new HashSet<>();
    private static boolean loaded;
    private static synchronized void index() {
        overdue.clear();
        for(Map.Entry<String,?> entry:prefs().getAll().entrySet()) {
            if(Long.valueOf(-1).equals(entry.getValue())) {
                String k=entry.getKey();
                if(k.lastIndexOf(':')>0) overdue.add(k.substring(0,k.lastIndexOf(':')));
            }
        }
        loaded=true;
    }
    public static synchronized int compare(int account,long first,long second){
        if(!loaded)index();
        if(overdue.isEmpty())return 0;
        String prefix=NebulaTasks.user(account)+":";
        return Boolean.compare(overdue.contains(prefix+second),overdue.contains(prefix+first));
    }
    public static boolean eligible(MessageObject m) {
        return m!=null && m.isOutOwner() && m.getId()>0 && !m.scheduled &&
            !DialogObject.isEncryptedDialog(m.getDialogId()) && m.getDialogId()!=NebulaTasks.user(m.currentAccount);
    }
    public static String label(MessageObject m) {
        return prefs().contains(key(NebulaTasks.user(m.currentAccount),m.getDialogId(),m.getId()))
            ? text("Больше не жду","Stop waiting") : text("Жду ответа","Waiting for reply");
    }
    public static void choose(BaseFragment host,MessageObject m){
        if(!eligible(m))return;
        int a=m.currentAccount;
        long user=NebulaTasks.user(a),peer=m.getDialogId();
        int mid=m.getId();
        String id=key(user,peer,mid);
        if(prefs().contains(id)){ clear(a,id);return; }
        String[] times={text("Через 15 минут","In 15 minutes"),text("Через час","In an hour"),
            text("Через 4 часа","In 4 hours"),text("Завтра в 09:00","Tomorrow at 09:00"),text("Выбрать время","Pick a time")};
        Context c=host.getParentActivity();
        host.showDialog(new org.telegram.ui.ActionBar.AlertDialog.Builder(c).setTitle(label(m))
            .setItems(times,(d,i)->{
                Calendar target=Calendar.getInstance();
                if(i==4) {
                    new TimePickerDialog(c,(view,hour,minute)->{
                        target.set(Calendar.HOUR_OF_DAY,hour);target.set(Calendar.MINUTE,minute);target.set(Calendar.SECOND,0);
                        if(target.getTimeInMillis()<=System.currentTimeMillis()) target.add(Calendar.DATE,1);
                        save(user,id,target);
                    },target.get(Calendar.HOUR_OF_DAY),target.get(Calendar.MINUTE),true).show();return;
                }
                if(i==3) {target.add(Calendar.DATE,1);target.set(Calendar.HOUR_OF_DAY,9);target.set(Calendar.MINUTE,0);target.set(Calendar.SECOND,0);}
                else target.add(Calendar.MINUTE,new int[]{15,60,240}[i]);
                save(user,id,target);
            }).create());
    }
    private static void save(long user,String id,Calendar target) {
        if(user<=0)return;
        long deadline=target.getTimeInMillis();
        prefs().edit().putLong(id,deadline).apply(); schedule(id,deadline);
        Toast.makeText(app(),text("Напомню ","Reminder ")+java.text.DateFormat.getDateTimeInstance(
            java.text.DateFormat.SHORT,java.text.DateFormat.SHORT).format(target.getTime()),Toast.LENGTH_SHORT).show();
    }
    private static AlarmManager alarms(){return (AlarmManager)app().getSystemService(Context.ALARM_SERVICE);}
    private static PendingIntent intent(String id){
        Intent i=new Intent(app(),NebulaTaskReminder.class).setData(Uri.parse("nebula-wait://reply/"+id)).putExtra("wait",id);
        return PendingIntent.getBroadcast(app(),0,i,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
    }
    private static void schedule(String id,long time) {
        alarms().setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,Math.max(System.currentTimeMillis()+1000,time),intent(id));
    }
    static void restore(){
        for(Map.Entry<String,?> e:prefs().getAll().entrySet())
            if(e.getValue() instanceof Long && (Long)e.getValue()>0) schedule(e.getKey(),(Long)e.getValue());
    }
    private static NotificationManager notifications(){return (NotificationManager)app().getSystemService(Context.NOTIFICATION_SERVICE);}
    private static void reload(int account){
        index();
        AndroidUtilities.runOnUIThread(()->{
            MessagesController.getInstance(account).sortDialogs(null);
            NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.dialogsNeedReload);
        });
    }
    private static void clear(int account,String id) {
        boolean promoted=prefs().getLong(id,0)<0;
        prefs().edit().remove(id).apply();
        alarms().cancel(intent(id));notifications().cancel("ng-wait-"+id,0);
        if(promoted)reload(account);
    }
    public static void incoming(int account,long dialog,ArrayList<MessageObject> list) {
        for(MessageObject m:list) {
            if(m.isOut() || m.getReplyMsgId()<=0 || m.getDialogId()!=dialog)continue;
            if(m.messageOwner.reply_to!=null && m.messageOwner.reply_to.reply_to_peer_id!=null &&
                MessageObject.getPeerId(m.messageOwner.reply_to.reply_to_peer_id)!=dialog)continue;
            String id=key(NebulaTasks.user(account),dialog,m.getReplyMsgId());
            if(prefs().contains(id))clear(account,id);
        }
    }
    static void fire(String id) {
        long due=prefs().getLong(id,0);
        if(due<=0)return;
        if(due>System.currentTimeMillis()+1000){schedule(id,due);return;}
        String[] parts=id.split(":");
        long user=Long.parseLong(parts[0]),peer=Long.parseLong(parts[1]);
        int mid=Integer.parseInt(parts[2]);
        for(int a:UserConfig.getAccountIds()){
            if(NebulaTasks.user(a)!=user || user<=0)continue;
            prefs().edit().putLong(id,-1).apply();reload(a);
            String channel="nebula_tasks";
            NotificationManager nm=notifications();
            if(Build.VERSION.SDK_INT>=26) nm.createNotificationChannel(new NotificationChannel(channel,text("Задачи","Tasks"),NotificationManager.IMPORTANCE_DEFAULT));
            Intent open=new Intent(app(),LaunchActivity.class).setAction("com.tmessages.openchat"+id)
                .putExtra("currentAccount",a).putExtra("message_id",mid);
            if(peer>0) open.putExtra("userId",peer);else open.putExtra("chatId",-peer);
            Notification.Builder note=Build.VERSION.SDK_INT>=26?new Notification.Builder(app(),channel):new Notification.Builder(app());
            note.setSmallIcon(R.drawable.notification).setContentTitle("NebulaGram")
                .setContentText(text("На сообщение пока нет прямого ответа","No direct reply yet"))
                .setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE)
                .setContentIntent(PendingIntent.getActivity(app(),0,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));
            nm.notify("ng-wait-"+id,0,note.build());
            return;
        }
    }
}
