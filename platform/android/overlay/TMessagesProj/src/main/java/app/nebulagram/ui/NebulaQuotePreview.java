package app.nebulagram.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.Theme;

import static app.nebulagram.ui.NebulaFormUi.dp;
import static app.nebulagram.ui.NebulaText.text;

/** Uses the export palette and redaction material, never a message from the user's chats. */
final class NebulaQuotePreview extends FrameLayout {
    private int palette;

    NebulaQuotePreview(Context context) {
        super(context);
        setClipToOutline(true);
        refresh();
    }

    @Override protected void onMeasure(int width, int height) {
        super.onMeasure(width, height);
        if (getChildAt(0) instanceof NebulaWallpaperPreview)
            getChildAt(0).measure(MeasureSpec.makeMeasureSpec(getMeasuredWidth(), MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(getMeasuredHeight(), MeasureSpec.EXACTLY));
    }

    private static boolean option(String key) {
        return NebulaMessagePreferences.enabled(key, false);
    }

    void refresh() {
        Context c = getContext();
        removeAllViews();
        boolean wallpaper = option("quote_wallpaper");
        GradientDrawable background = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                NebulaMessageImage.colors(palette, NebulaTheme.of(c).isDark()));
        background.setCornerRadius(dp(20));
        setBackground(background);
        if (wallpaper) addView(new NebulaWallpaperPreview(c), new LayoutParams(-1, -1));
        LinearLayout canvas = new LinearLayout(c);
        canvas.setOrientation(LinearLayout.VERTICAL);
        canvas.setPadding(dp(16), dp(14), dp(16), dp(14));
        addView(canvas, new LayoutParams(-1, -2));
        boolean mask = option("quote_soft_mask");
        if (option("quote_sender")) {
            LinearLayout header = new LinearLayout(c);
            header.setGravity(Gravity.CENTER_VERTICAL);
            header.setPadding(0, 0, 0, dp(7));
            boolean hidden = option("quote_names");
            View profile;
            if (option("quote_avatars")) profile = new NebulaMessageImage.Mask(c, true, mask);
            else {
                TextView avatar = line(hidden ? "✦" : "N", 16, Color.WHITE);
                avatar.setGravity(Gravity.CENTER);
                avatar.setBackground(NebulaLens.control(0xff4569ba, 18));
                profile = avatar;
            }
            header.addView(profile, new LinearLayout.LayoutParams(dp(36), dp(36)));
            View name = hidden ? new NebulaMessageImage.Mask(c, false, mask) :
                    line(text("Ника", "Nika"), 15, Color.WHITE);
            LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(hidden ? dp(84) : -2, hidden ? dp(19) : -2);
            np.setMarginStart(dp(8));
            header.addView(name, np);
            canvas.addView(header);
        }

        LinearLayout bubble = new LinearLayout(c);
        bubble.setOrientation(LinearLayout.VERTICAL);
        bubble.setPadding(dp(13), dp(11), dp(13), dp(11));
        bubble.setBackground(NebulaLens.control(Theme.getColor(Theme.key_chat_inBubble), 17));
        if (!option("quote_author") && !option("quote_names")) {
            TextView forwarded = line(text("Из канала «Орбита»", "From Orbit"), 14, NebulaTheme.of(c).primary());
            forwarded.setTypeface(AndroidUtilities.bold());
            bubble.addView(forwarded);
        }
        if (!option("quote_media")) {
            TextView song = line("♫   Moonlight  ·  02:48", 14, NebulaTheme.of(c).onPrimaryContainer());
            song.setPadding(dp(10), dp(8), dp(10), dp(8));
            song.setBackground(NebulaLens.control(NebulaTheme.of(c).primaryContainer(), 11));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
            params.topMargin = dp(6);
            bubble.addView(song, params);
        }
        String caption = text("Вот тот самый трек", "This is the track");
        TextView body = line(option("quote_text") ? "••••  •••  •••••" : caption, 16, Theme.getColor(Theme.key_chat_messageTextIn));
        body.setPadding(0, dp(5), 0, 0);
        if (option("quote_text")) {
            body.setContentDescription(text("Раскрыть или скрыть пример", "Reveal or hide the example"));
            body.setOnClickListener(v -> body.setText(caption.contentEquals(body.getText()) ? "••••  •••  •••••" : caption));
        }
        bubble.addView(body);
        String status = (option("quote_reactions") ? "" : "❤️ 5   ") + (option("quote_views") ? "" : "◉ 86   ")
                + (option("quote_time") ? "" : "12:30");
        if (!status.trim().isEmpty()) {
            TextView metadata = line(status.trim(), 13, Theme.getColor(Theme.key_chat_inTimeText));
            metadata.setGravity(Gravity.END);
            bubble.addView(metadata);
        }
        canvas.addView(bubble, new LinearLayout.LayoutParams(-2, -2));
        TextView footer = line(wallpaper ? "NebulaGram" : text("Нажмите, чтобы сменить фон", "Tap to change the background"), 13, Color.WHITE);
        footer.setGravity(Gravity.CENTER);
        footer.setPadding(dp(10), dp(5), dp(10), dp(5));
        footer.setBackground(NebulaLens.control(0x85102135, 18));
        LinearLayout.LayoutParams labelSize = new LinearLayout.LayoutParams(-2, -2);
        labelSize.gravity = Gravity.CENTER_HORIZONTAL;
        labelSize.topMargin = dp(10);
        canvas.addView(footer, labelSize);
        setOnClickListener(wallpaper ? null : v -> { palette = (palette + 1) % NebulaMessageImage.DAY.length; refresh(); });
        setClickable(!wallpaper);
    }

    private TextView line(String message, int size, int color) {
        TextView text = new TextView(getContext());
        text.setText(message);
        text.setTextSize(size);
        text.setTextColor(color);
        if (color == Color.WHITE) text.setShadowLayer(dp(2), 0, 1, 0x90000000);
        return text;
    }
}
