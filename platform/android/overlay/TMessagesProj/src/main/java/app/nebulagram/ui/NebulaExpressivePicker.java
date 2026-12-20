package app.nebulagram.ui;

import android.app.Activity;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.graphics.ColorUtils;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;

import static app.nebulagram.ui.NebulaText.text;
import static org.telegram.messenger.AndroidUtilities.dp;

final class NebulaExpressivePicker {
    private NebulaExpressivePicker() {}

    static void add(LinearLayout parent, Activity host, Runnable rebuild) {
        Context c = parent.getContext();
        boolean expressive = NebulaExpressive.enabled();
        parent.addView(NebulaCard.header(c, text("Стиль интерфейса", "Interface style")));
        LinearLayout styles = new LinearLayout(c);
        styles.setBaselineAligned(false);
        for (int i=0;i<2;i++) {
            boolean variant = i==1;
            String name = variant ? "Material 3 Expressive" : "NebulaGram";
            LinearLayout button = new LinearLayout(c);
            button.setOrientation(LinearLayout.VERTICAL);
            button.setGravity(Gravity.CENTER_HORIZONTAL);
            button.setContentDescription(name);
            button.setSelected(variant==expressive);
            button.setFocusable(true);
            button.setOnClickListener(v -> {
                if (NebulaExpressive.enabled()==variant) return;
                NebulaHaptics.tick(v);
                NebulaExpressive.set(NebulaExpressive.STYLE,variant);
                rebuild.run();
            });
            button.addView(new Sample(c,variant),new LinearLayout.LayoutParams(-1,dp(110)));
            TextView label=new TextView(c);
            label.setText(name);
            label.setGravity(Gravity.CENTER);
            label.setTextSize(13);
            label.setTypeface(AndroidUtilities.bold());
            label.setTextColor(button.isSelected() ? NebulaExpressive.accent(c) : NebulaTheme.of(c).onSurfaceVariant());
            label.setPadding(0,dp(7),0,dp(12));
            button.addView(label,new LinearLayout.LayoutParams(-1,-2));
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);
            lp.setMargins(dp(4),dp(2),dp(4),0);
            styles.addView(button,lp);
        }
        parent.addView(styles,new LinearLayout.LayoutParams(-1,-2));
        if (expressive) {
            LinearLayout palette = new LinearLayout(c);
            String[] colors={text("Из темы","Theme"),text("Голубой","Blue"),text("Розовый","Pink"),text("Мятный","Mint"),text("Лавандовый","Lavender")};
            NebulaTheme theme = NebulaTheme.of(c);
            for (int i=0;i<colors.length;i++) {
                int index=i;
                TextView swatch=new TextView(c);
                swatch.setGravity(Gravity.CENTER);
                swatch.setSelected(NebulaExpressive.palette()==i);
                swatch.setContentDescription(colors[i]);
                swatch.setFocusable(true);
                int color=NebulaExpressive.paletteColor(theme.primary(),theme.isDark(),i);
                GradientDrawable shape=new GradientDrawable();
                shape.setShape(GradientDrawable.OVAL);
                shape.setColor(color);
                swatch.setBackground(new android.graphics.drawable.InsetDrawable(shape,dp(7)));
                swatch.setTextColor(NebulaExpressive.ink(color));
                swatch.setTextSize(18);
                swatch.setText(swatch.isSelected()?"✓":i==0?"A":"");
                swatch.setOnClickListener(v->{ NebulaExpressive.set(NebulaExpressive.COLOR,index); rebuild.run(); });
                palette.addView(swatch,new LinearLayout.LayoutParams(dp(48),dp(48)));
            }
            palette.setGravity(Gravity.CENTER);
            parent.addView(palette,new LinearLayout.LayoutParams(-1,dp(52)));
        }
        NebulaCard controls=new NebulaCard(c);
        if (expressive) controls.add(toggle(c,R.drawable.msg_customize,text("Векторные значки","Vector icons"),
                text("Фигурные подложки разделов","Scalloped section badges"),NebulaExpressive.VECTOR,NebulaExpressive.vector(),host,rebuild));
        controls.add(toggle(c,R.drawable.msg_theme,text("Плавность до 120 Гц","Up to 120 Hz"),
                text("Интерфейс и снег на совместимых экранах","Interface and snow on compatible screens"),NebulaExpressive.FAST,NebulaExpressive.fast(),host,null));
        controls.add(toggle(c,R.drawable.msg_clearcache,text("Экономия памяти","Memory saver"),
                text("Меньше частиц, стандартная частота и выгрузка картинок из ОЗУ в фоне",
                     "Fewer particles, system refresh rate and release cached images in the background"),
                NebulaExpressive.LIGHT,NebulaExpressive.light(),host,null));
        parent.addView(controls,new LinearLayout.LayoutParams(-1,-2));
        parent.addView(NebulaCard.header(c,text("Фоны чатов","Chat backgrounds")));
        HorizontalScrollView scroll = new HorizontalScrollView(c);
        scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout strip = new LinearLayout(c);
        scroll.addView(strip);
        for (int i=0;i<=10;i++) {
            int index=i;
            Sample wallpaper = new Sample(c,i);
            wallpaper.setContentDescription(NebulaWallpapers.name(i));
            wallpaper.setSelected(NebulaExpressive.wallpaper()==i);
            wallpaper.setFocusable(true);
            wallpaper.setOnClickListener(v->{
                NebulaExpressive.set(NebulaExpressive.WALL,index);
                for (int j=0;j<strip.getChildCount();j++) {
                    View child=strip.getChildAt(j);
                    child.setSelected(j==index);
                    child.invalidate();
                }
                NebulaHaptics.tick(v);
            });
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(87),dp(125));
            lp.setMargins(dp(3),0,dp(3),dp(12));
            strip.addView(wallpaper,lp);
        }
        parent.addView(scroll,new LinearLayout.LayoutParams(-1,-2));
        scroll.post(()->scroll.scrollTo(Math.max(0,dp(93)*NebulaExpressive.wallpaper()-scroll.getWidth()/2+dp(46)),0));
    }

    private static NebulaRow toggle(Context c,int icon,String title,String subtitle,String key,boolean checked,Activity host,Runnable rebuild) {
        NebulaRow row=new NebulaRow(c).icon(icon).title(title).subtitle(subtitle,false).trailing(NebulaRow.TRAIL_SWITCH).checked(checked);
        row.settingsLinkIndex = key.equals(NebulaExpressive.VECTOR) ? 1001 : key.equals(NebulaExpressive.FAST) ? 1002 : 1003;
        row.withClick(v->{
            NebulaExpressive.set(key,row.toggleChecked());
            NebulaExpressive.refreshRate(host);
            if(rebuild!=null) rebuild.run();
        });
        return row;
    }

    private static final class Sample extends View {
        final boolean expressive;
        final int wallpaper;
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path path=new Path();
        final GradientDrawable backdrop;
        Sample(Context c,boolean style) { super(c);expressive=style;wallpaper=-1;backdrop=null; }
        Sample(Context c,int index) { super(c);expressive=false;wallpaper=index;
            backdrop=index==0?null:NebulaWallpapers.gradient(index,NebulaTheme.of(c).isDark()); }
        private void box(Canvas c,float x,float y,float right,float bottom,float r,int color) {
            p.setColor(color);c.drawRoundRect(x,y,right,bottom,r,r,p);
        }
        @Override protected void onDraw(Canvas c) {
            NebulaTheme theme=NebulaTheme.of(getContext());
            float w=getWidth(), h=getHeight();
            int accent=NebulaExpressive.paletteColor(theme.primary(),theme.isDark(),NebulaExpressive.palette());
            int panel=ColorUtils.blendARGB(theme.surfaceContainer(),accent,expressive?.11f:.045f);
            boolean checked=wallpaper>=0?isSelected():expressive==NebulaExpressive.enabled();
            p.setStyle(Paint.Style.FILL);
            if (backdrop!=null) {
                backdrop.setCornerRadius(dp(16));backdrop.setBounds(dp(3),dp(3),getWidth()-dp(3),getHeight()-dp(3));backdrop.draw(c);
            } else box(c,dp(3),dp(3),w-dp(3),h-dp(3),dp(16),panel);
            if(wallpaper>=0) {
                box(c,dp(10),dp(34),w-dp(25),dp(49),dp(7),0xe6ffffff);
                box(c,dp(25),dp(53),w-dp(10),dp(68),dp(7),0x98232e44);
                box(c,dp(10),dp(80),w-dp(10),dp(102),dp(11),0x83202939);
                p.setTextAlign(Paint.Align.CENTER);p.setTextSize(dp(11));p.setTypeface(AndroidUtilities.bold());
                p.setColor(Color.WHITE);c.drawText(NebulaWallpapers.name(wallpaper),w/2,dp(95),p);
            } else {
                for(int i=0;i<3;i++) {
                    float y=dp(23+29*i);
                    int color=i==0?accent:i==1?0xff95d8ae:0xffffb3ca;
                    if(expressive) {
                        box(c,dp(9),y-dp(13),w-dp(9),y+dp(13),dp(5),ColorUtils.blendARGB(panel,accent,.11f));
                        NebulaExpressive.cookie(path,dp(24),y,dp(9));p.setColor(color);c.drawPath(path,p);
                    } else box(c,dp(15),y-dp(9),dp(33),y+dp(9),dp(6),color);
                    box(c,dp(39),y-dp(5),w*.63f,y-dp(1),dp(2),theme.onSurface());
                    box(c,dp(39),y+dp(3),w*.56f,y+dp(6),dp(2),theme.onSurfaceVariant());
                    if (i>0) {
                        box(c,w-dp(42),y-dp(7),w-dp(18),y+dp(7),dp(7),i==1?accent:theme.onSurfaceVariant());
                        p.setColor(NebulaExpressive.ink(i==1?accent:theme.onSurfaceVariant()));
                        c.drawCircle(w-dp(i==1?25:35),y,dp(i==1?5:3),p);
                    }
                }
            }
            if (checked) {
                p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(2));
                box(c,dp(1),dp(1),w-dp(1),h-dp(1),dp(18),accent);
                p.setStyle(Paint.Style.FILL);p.setColor(accent);c.drawCircle(w-dp(17),dp(17),dp(10),p);
                p.setTextAlign(Paint.Align.CENTER);p.setColor(NebulaExpressive.ink(accent));p.setTextSize(dp(13));
                c.drawText("✓",w-dp(17),dp(21),p);
            }
        }
    }
}
