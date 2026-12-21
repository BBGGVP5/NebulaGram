package app.nebulagram.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.function.IntConsumer;
import org.telegram.ui.ActionBar.Theme;

import static app.nebulagram.ui.NebulaAiPanelUi.dp;

/** A single-use recording menu. The parent dialog owns cancellation. */
public final class NebulaRoundCameraSheet {
    private NebulaRoundCameraSheet() { }

    public static ScrollView content(Context c, Theme.ResourcesProvider provider, boolean front, IntConsumer selected) {
        ScrollView scroll = new ScrollView(c);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setClipToOutline(true);
        GradientDrawable surface = new GradientDrawable();
        surface.setCornerRadius(dp(14));
        surface.setColor(Theme.getColor(Theme.key_dialogBackground, provider) | 0xff000000);
        scroll.setBackground(surface);
        scroll.setElevation(dp(6));
        LinearLayout body = new LinearLayout(c);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(0, dp(2), 0, dp(2));
        scroll.addView(body, new ScrollView.LayoutParams(-1, -2));
        final int ink = Theme.getColor(Theme.key_dialogTextBlack, provider);
        final boolean[] completed = {false};
        for (int index = 0; index < 2; index++) {
            final int facing = index;
            TextView item = new TextView(c);
            item.setText(NebulaText.text(index == 0 ? "Фронтальная" : "Основная",
                    index == 0 ? "Front camera" : "Rear camera"));
            item.setTextSize(15);
            item.setTextColor(ink);
            item.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            item.setPaddingRelative(dp(16), dp(8), dp(16), dp(8));
            item.setMinHeight(dp(48));
            item.setSelected(front == (index == 0));
            item.setCompoundDrawablePadding(dp(13));
            item.setCompoundDrawablesRelative(new FacingIcon(index == 0, ink), null, null, null);
            item.setBackground(Theme.createSelectorDrawable(Theme.getColor(Theme.key_listSelector, provider), Theme.RIPPLE_MASK_ALL));
            item.setOnClickListener(v -> {
                if (completed[0]) return;
                completed[0] = true;
                selected.accept(facing);
            });
            body.addView(item, new LinearLayout.LayoutParams(-1, -2));
        }
        return scroll;
    }

    private static final class FacingIcon extends Drawable {
        private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();

        FacingIcon(boolean front, int color) {
            setBounds(0, 0, dp(22), dp(22));
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeWidth(1.9f);
            stroke.setStrokeCap(Paint.Cap.ROUND);
            stroke.setStrokeJoin(Paint.Join.ROUND);
            stroke.setColor(color);
            path.addCircle(12, 12, 9.5f, Path.Direction.CW);
            if (front) {
                path.addCircle(12, 9, 3, Path.Direction.CW);
                path.moveTo(5.5f, 18.5f);
                path.cubicTo(7, 12.8f, 17, 12.8f, 18.5f, 18.5f);
            } else {
                path.moveTo(5, 16);
                path.lineTo(9, 11);
                path.lineTo(12, 14.5f);
                path.lineTo(15, 10.5f);
                path.lineTo(19, 16);
                path.close();
            }
        }

        @Override public void draw(Canvas canvas) {
            canvas.save();
            canvas.translate(getBounds().left, getBounds().top);
            canvas.scale(getBounds().width() / 24f, getBounds().height() / 24f);
            canvas.drawPath(path, stroke);
            canvas.restore();
        }
        @Override public void setAlpha(int alpha) { stroke.setAlpha(alpha); }
        @Override public void setColorFilter(ColorFilter filter) { stroke.setColorFilter(filter); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
