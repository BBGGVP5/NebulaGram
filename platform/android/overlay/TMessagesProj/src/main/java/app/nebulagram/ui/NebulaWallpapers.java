package app.nebulagram.ui;

import android.graphics.drawable.GradientDrawable;
import androidx.core.graphics.ColorUtils;

/** Local defaults only. A chat's own Telegram wallpaper keeps priority. */
public final class NebulaWallpapers {
    private static final int[][] PALETTES = {
        {0x427ec6,0x68b4d7,0x91ead2},{0xf8c472,0xf59a63,0xd66e8a},
        {0x5246be,0x7188ee,0x9fe5ff},{0xffba87,0xe98191,0x995da1},
        {0x368576,0x71bb83,0xcde6a3},{0x7061b8,0xb793e1,0xf5c1de},
        {0x2d3f72,0x4768ac,0x218885},{0xe39048,0xe9bd88,0xb79471},
        {0x384258,0x8394ae,0xc4d6e1},{0x92397e,0xc65e84,0xeb867c}
    };
    private static final String[] RU = {"Тема","Волна","Персик","Небо","Закат","Лес","Сирень","Север","Песок","Дымка","Ягода"};
    private static final String[] EN = {"Theme","Wave","Peach","Sky","Sunset","Forest","Lilac","North","Sand","Mist","Berry"};
    public NebulaWallpapers() {}
    static String name(int i) { return NebulaText.text(RU[i],EN[i]); }
    static GradientDrawable gradient(int index, boolean dark) {
        int[] src=PALETTES[index-1], colors=new int[3];
        for(int i=0;i<3;i++) colors[i]=ColorUtils.blendARGB(src[i]|0xff000000,dark?0xff0a1021:0xffffffff,dark?.60f:.15f);
        return new GradientDrawable(index%2==0?GradientDrawable.Orientation.TL_BR:GradientDrawable.Orientation.TR_BL,colors);
    }
    private int index;
    private boolean night;
    private GradientDrawable drawable;
    public GradientDrawable current(boolean dark) {
        int selected=NebulaExpressive.wallpaper();
        if(index!=selected || night!=dark){
            index=selected;night=dark;
            drawable=selected==0?null:gradient(selected,dark);
        }
        return drawable;
    }
}
