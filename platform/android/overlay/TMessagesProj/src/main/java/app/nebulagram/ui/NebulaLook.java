package app.nebulagram.ui;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** NG1 is positional, decimal only. No account data, URLs, paths or executable settings. */
public final class NebulaLook {
    private static final int[] MAX = {100,100,100,1,3,1,6,0xffffff,0xffffff,24,1,100,1,2};
    private static final Pattern CODE = Pattern.compile("(?<![A-Za-z0-9])NG1:([0-9]{1,8}(?:,[0-9]{1,8}){13})(?![0-9,A-Za-z])");
    public final int[] values;
    public NebulaLook(int... values) {
        if (values.length != MAX.length) throw new IllegalArgumentException();
        for (int i=0;i<MAX.length;i++)
            if (values[i]<0 || values[i]>MAX[i]) throw new IllegalArgumentException();
        if (values[6]<1 || values[9]<12) throw new IllegalArgumentException();
        this.values = values.clone();
    }
    public static NebulaLook parse(String text) {
        if (text == null || text.length() > 4096) return null;
        Matcher m = CODE.matcher(text);
        if (!m.find()) return null;
        String[] parts=m.group(1).split(",");
        int[] values=new int[MAX.length];
        try {
            for (int i=0;i<values.length;i++) values[i]=Integer.parseInt(parts[i]);
            return new NebulaLook(values);
        } catch (IllegalArgumentException invalid) { return null; }
    }
    public String code() {
        StringBuilder s=new StringBuilder("NG1:");
        for(int i=0;i<values.length;i++) s.append(i==0?"":",").append(values[i]);
        return s.toString();
    }
    public static boolean evening(int now, int day, int night) {
        return day < night ? now < day || now >= night : now >= night && now < day;
    }
    public static final NebulaLook WORK = new NebulaLook(86,28,12,1,1,0,2,0x88c8ff,0x84e8c1,15,0,10,1,1);
    public static final NebulaLook NIGHT = new NebulaLook(54,58,56,1,0,1,2,0x96baf8,0x86e5ce,18,0,24,1,2);
}
