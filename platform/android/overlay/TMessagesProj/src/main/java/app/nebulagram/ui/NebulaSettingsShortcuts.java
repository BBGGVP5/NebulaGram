package app.nebulagram.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.Theme;

/** Small, locally rendered samples. No network, player or camera is started. */
final class NebulaSettingsShortcuts extends LinearLayout {
    private final NebulaIconArt icon;
    private final Sample composer, tabs;

    NebulaSettingsShortcuts(Context context, Runnable icons, Runnable chats, Runnable navigation) {
        super(context);
        setOrientation(HORIZONTAL);
        setBaselineAligned(false);
        int gap = AndroidUtilities.dp(4);
        icon = new NebulaIconArt(context);
        icon.setCornerFraction(.26f);
        composer = new Sample(context, false);
        tabs = new Sample(context, true);
        addTile(icon, NebulaText.text("Иконка", "App icon"), icons, 0, gap);
        addTile(composer, NebulaText.text("Ввод", "Input"), chats, gap, gap);
        addTile(tabs, NebulaText.text("Вкладки", "Tabs"), navigation, gap, 0);
        refresh();
    }

    private void addTile(View art, String label, Runnable open, int start, int end) {
        Context c = getContext();
        LinearLayout tile = new LinearLayout(c);
        tile.setOrientation(VERTICAL);
        tile.setGravity(Gravity.CENTER_HORIZONTAL);
        tile.setBackground(NebulaSettingsStyle.cardBackground(c, 18));
        tile.setClipToOutline(true);
        tile.setForeground(Theme.getSelectorDrawable(false));
        tile.setContentDescription(label);
        tile.setOnClickListener(v -> open.run());
        tile.setPadding(0, AndroidUtilities.dp(6), 0, AndroidUtilities.dp(10));
        FrameLayout sample = new FrameLayout(c);
        int size = AndroidUtilities.dp(36);
        sample.addView(art, new FrameLayout.LayoutParams(art == icon ? size : -1, size, Gravity.CENTER));
        tile.addView(sample, new LayoutParams(-1, AndroidUtilities.dp(48)));
        TextView caption = new TextView(c);
        caption.setText(label);
        caption.setTextSize(13);
        caption.setGravity(Gravity.CENTER);
        caption.setTextColor(NebulaTheme.of(c).onSurface());
        caption.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        caption.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        tile.addView(caption, new LayoutParams(-1, -2));
        LayoutParams params = new LayoutParams(0, -1, 1);
        params.setMarginStart(start);
        params.setMarginEnd(end);
        addView(tile, params);
    }

    void refresh() {
        icon.setIcon(NebulaBrandPalette.current());
        composer.refresh();
        tabs.refresh();
    }

    private static final class Sample extends View {
        private final Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final boolean bar;
        private final int fill, tint, muted, foreground;
        private boolean split, labels, compact;
        private float widthScale;

        Sample(Context c, boolean bar) {
            super(c);
            this.bar = bar;
            NebulaTheme theme = NebulaTheme.of(c);
            tint = NebulaSettingsStyle.accent(c);
            foreground = theme.onPrimary();
            fill = NebulaTheme.stateLayer(theme.onSurface(), .10f);
            muted = NebulaTheme.stateLayer(theme.onSurface(), .48f);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        void refresh() {
            split = NebulaAppearance.prefersSplitComposer();
            labels = NebulaBottomBar.tabLabels();
            compact = NebulaBottomBar.compact();
            widthScale = NebulaBottomBar.barScalePercent() / 100f;
            invalidate();
        }

        @Override protected void onDraw(Canvas c) {
            float scale = Math.min(getWidth() / 106f, getHeight() / 36f);
            int save = c.save();
            c.translate(getWidth() * .5f, getHeight() * .5f);
            c.scale(scale, scale);
            if (bar) {
                float w = Math.min(46, (compact ? 30 : 39) * widthScale);
                float h = labels ? 14 : 11;
                brush.setColor(fill);
                c.drawRoundRect(-w, -h, w, h, h, h, brush);
                brush.setColor(NebulaTheme.stateLayer(tint, .26f));
                c.drawRoundRect(-w * .34f, 2-h, w * .34f, h-2, h, h, brush);
                for (int i = -1; i <= 1; i++) {
                    float x = i * w * .65f;
                    brush.setColor(i == 0 ? tint : muted);
                    c.drawCircle(x, labels ? -2.5f : 0, 4, brush);
                    if (labels) c.drawRoundRect(x-6, 5, x+6, 7, 1, 1, brush);
                }
            } else {
                brush.setColor(fill);
                if (split) c.drawCircle(-34, 0, 10, brush);
                c.drawRoundRect(split ? -21 : -44, -11, split ? 21 : 44, 11, 11, 11, brush);
                brush.setColor(muted);
                c.drawRoundRect(-39, -1, -29, 1, 1, 1, brush);
                c.drawRoundRect(-35, -5, -33, 5, 1, 1, brush);
                c.drawRoundRect(-15, -1, 10, 1, 1, 1, brush);
                brush.setColor(tint);
                c.drawCircle(34, 0, split ? 10 : 8, brush);
                brush.setColor(foreground);
                c.drawRoundRect(33, -4, 35, 4, 1, 1, brush);
                c.rotate(45, 34, -4);
                c.drawRoundRect(33, -4, 39, -2, 1, 1, brush);
                c.drawRoundRect(33, -4, 35, 2, 1, 1, brush);
            }
            c.restoreToCount(save);
        }
    }
}
