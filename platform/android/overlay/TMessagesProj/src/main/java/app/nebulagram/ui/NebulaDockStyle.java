package app.nebulagram.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.widget.LinearLayout;
import org.telegram.messenger.ApplicationLoader;
import static org.telegram.messenger.AndroidUtilities.dp;
import static app.nebulagram.ui.NebulaText.text;

/** The live bar and the editor share one size policy and keep the original pager destinations. */
public final class NebulaDockStyle {
    private NebulaDockStyle() {}
    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences("nebulagram", 0);
    }
    public static int style() {
        return NebulaBottomBar.compact() ? 3 : Math.max(0, Math.min(2, prefs().getInt("dock_style", 2)));
    }
    public static int tabs() { return Math.max(0, Math.min(2, prefs().getInt("dock_tabs", 0))); }
    public static int radius(int style) { return dp(style == 0 ? 0 : style == 1 ? 17 : 28); }

    static void add(LinearLayout column, Runnable rebuild) {
        Context c = column.getContext();
        String[] bar = {text("Обычная","Standard"), text("Мягкая","Rounded"), text("Плавающая","Floating"), text("Компактная","Compact")};
        String[] items = {text("Обычные","Standard"), text("Компактные","Compact"), text("Точки","Dots")};
        column.addView(NebulaCard.header(c, text("Форма нижней панели","Bottom bar shape")));
        column.addView(new NebulaChoiceGrid(c, bar, style(), 4, 76, i -> new Sample(c, i, tabs()), i -> {
            SharedPreferences.Editor e = prefs().edit().putBoolean("compact_bottom_bar", i == 3);
            if (i != 3) e.putInt("dock_style", i);
            e.apply();
            rebuild.run();
        }));
        column.addView(NebulaCard.header(c, text("Стиль вкладок","Tab style")));
        column.addView(new NebulaChoiceGrid(c, items, tabs(), 3, 70, i -> new Sample(c, style(), i), i -> {
            prefs().edit().putInt("dock_tabs", i).apply();
            rebuild.run();
        }));
    }

    private static final class Sample extends View {
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        final int shape, tabs;
        Sample(Context c, int shape, int tabs) { super(c); this.shape = shape; this.tabs = tabs; }
        @Override protected void onDraw(Canvas canvas) {
            float w = Math.min(getWidth() - dp(10), dp(88));
            if (w < dp(16)) return;
            canvas.translate((getWidth()-w)/2f,dp(22));
            NebulaTheme theme = NebulaTheme.of(getContext());
            paint.setColor(NebulaSettingsStyle.basePageColor(getContext()));
            canvas.drawRoundRect(0,0,w,dp(42),dp(8),dp(8),paint);
            float inset = shape == 3 ? w*.2f : shape == 2 ? w*.07f : 0f;
            float y = dp(shape >= 2 ? 30 : 34), r = radius(shape)*.28f;
            paint.setColor(NebulaExpressive.blendOpaque(theme.surfaceContainer(),theme.onSurface(),.15f));
            canvas.drawRoundRect(inset,y-dp(7),w-inset,y+dp(7),r,r,paint);
            float step = (w-2*inset)/4f;
            for (int i=0;i<4;i++) {
                float x = inset+(i+.5f)*step;
                paint.setColor(i==0 ? NebulaSettingsStyle.accent(getContext()) : theme.onSurfaceVariant());
                canvas.drawCircle(x,y,dp(i==0 ? 3 : tabs==2 ? 1 : 2),paint);
                if (tabs==0) canvas.drawRect(x-dp(3),y+dp(4),x+dp(3),y+dp(5),paint);
            }
        }
    }
}
