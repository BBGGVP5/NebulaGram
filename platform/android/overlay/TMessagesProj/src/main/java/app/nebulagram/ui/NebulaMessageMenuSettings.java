package app.nebulagram.ui;
import android.content.SharedPreferences;
import java.util.List;
import org.telegram.messenger.ApplicationLoader;

public final class NebulaMessageMenuSettings {
    private NebulaMessageMenuSettings() { }
    static SharedPreferences prefs(){return ApplicationLoader.applicationContext.getSharedPreferences("nebula_message_menu",0);}
    public static boolean enabled(String key,boolean fallback){return prefs().getBoolean(key,fallback);}
    public static void set(String key,boolean value){prefs().edit().putBoolean(key,value).apply();}
    public static boolean visible(int action){return enabled("action_"+action,true);}
    public static int heightPercent(){return Math.max(35,Math.min(80,prefs().getInt("height",55)));}
    public static void heightPercent(int value){prefs().edit().putInt("height",Math.max(35,Math.min(80,value))).apply();}
    static final int[] ACTIONS = {8, 2, 3, 4, 7, 10, 6, 22, 23, 29, 30, 110};

    static java.util.ArrayList<Integer> order() {
        java.util.ArrayList<Integer> result = new java.util.ArrayList<>();
        SharedPreferences store = prefs();
        for (int action : ACTIONS) result.add(action);
        java.util.Collections.sort(result, (a, b) -> Integer.compare(
                store.getInt("rank_" + a, ACTIONS.length), store.getInt("rank_" + b, ACTIONS.length)));
        return result;
    }

    static void move(int action, int position) {
        java.util.ArrayList<Integer> order = order();
        if (!order.remove(Integer.valueOf(action))) return;
        order.add(Math.max(0, Math.min(position, order.size())), action);
        SharedPreferences.Editor editor = prefs().edit().putBoolean("reordered", true);
        for (int i = 0; i < order.size(); i++) editor.putInt("rank_" + order.get(i), i);
        editor.apply();
    }

    public static void filter(List<CharSequence> labels,List<Integer> icons,List<Integer> actions){
        // Safety and editing actions remain reachable even if every optional entry is disabled.
        for(int i=actions.size()-1;i>=0;i--){int action=actions.get(i);if(actions.size()>1&&action!=1&&action!=12&&!visible(action)){actions.remove(i);icons.remove(i);labels.remove(i);}}
        if (!enabled("reordered", false)) return;
        List<Integer> order = order();
        // Keep native actions in their slots and move each label, icon and id together.
        for (int i = 0; i < actions.size(); i++) {
            int rank = order.indexOf(actions.get(i));
            if (rank < 0) continue;
            for (int j = i + 1; j < actions.size(); j++) {
                int next = order.indexOf(actions.get(j));
                if (next < 0 || next >= rank) continue;
                java.util.Collections.swap(actions, i, j);
                java.util.Collections.swap(labels, i, j);
                java.util.Collections.swap(icons, i, j);
                rank = next;
            }
        }
    }
}
