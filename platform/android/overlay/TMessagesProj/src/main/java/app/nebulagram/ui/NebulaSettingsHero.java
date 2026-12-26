package app.nebulagram.ui;

import android.content.Context;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;

/** Section introduction with Telegram's animated emoji and a readable grouped-settings layout. */
public final class NebulaSettingsHero extends LinearLayout {
    private static final int EMOJI_SIZE = 52;
    private static final int COMPACT_EMOJI_SIZE = 40;
    private static final int TITLE_SIZE = 21;
    private static final int DESCRIPTION_SIZE = 14;
    private final TextView status;
    private final TextView heading;

    public NebulaSettingsHero(Context context, int icon, String title, String description) {
        this(context, emoji(icon), title, description);
    }
    public NebulaSettingsHero(Context context, String emoji, String title, String description) {
        super(context);
        NebulaTheme theme = NebulaTheme.of(context);
        setOrientation(HORIZONTAL);
        setBaselineAligned(false);
        setGravity(Gravity.TOP | Gravity.START);
        setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        setPaddingRelative(dp(8), dp(8), dp(8), dp(18));
        int size = context.getResources().getConfiguration().screenHeightDp < 550 ? COMPACT_EMOJI_SIZE : EMOJI_SIZE;
        LayoutParams imageParams = new LayoutParams(dp(size), dp(size));
        imageParams.setMarginEnd(dp(14));
        addView(new NebulaAnimatedEmoji(context, UserConfig.selectedAccount, emoji, size), imageParams);
        LinearLayout copy = new LinearLayout(context);
        copy.setOrientation(VERTICAL);
        addView(copy, new LayoutParams(0, -2, 1));
        heading = label(title, TITLE_SIZE, theme.onSurface());
        heading.setTypeface(AndroidUtilities.bold());
        copy.addView(heading, new LayoutParams(-1, -2));
        String detail = descriptionText(description);
        if (!detail.isEmpty()) {
            TextView explanation = label(detail, DESCRIPTION_SIZE, theme.onSurfaceVariant());
            explanation.setLineSpacing(dp(2), 1f);
            LayoutParams params = new LayoutParams(-1, -2);
            params.topMargin = dp(5);
            copy.addView(explanation, params);
        }
        status = label("", 13, theme.primary());
        status.setPadding(0, dp(5), 0, 0);
        copy.addView(status, new LayoutParams(-1, -2));
        setStatus("");
    }
    /** Scroll position at which the large title reaches the native bar. */
    public int titleScrollAnchor() { return getTop() + getPaddingTop() + heading.getTop(); }
    public static String descriptionText(String value) {
        if(value==null)return "";String text=value.trim();
        while(text.endsWith("."))text=text.substring(0,text.length()-1).trim();
        return text;
    }
    private static String emoji(int icon) {
        if(icon==R.drawable.msg_settings)return "🧰";
        if(icon==R.drawable.msg_secret)return "🔐";
        if(icon==R.drawable.msg_folders||icon==R.drawable.files_folder)return "🗂";
        if(icon==R.drawable.msg_language)return "🌐";
        if(icon==R.drawable.msg_notifications)return "🔔";
        if(icon==R.drawable.msg_emoji_smiles||icon==R.drawable.nebula_ai_spark||icon==R.drawable.msg_bots)return "🤖";
        if(icon==R.drawable.msg_calendar)return "🗓";
        if(icon==R.drawable.msg_customize)return "🎨";
        if(icon==R.drawable.msg_recent)return "💬";
        return "⚙️";
    }

    public void setStatus(String value) { setStatus(value, false); }

    public void setStatus(String value, boolean active) {
        NebulaTheme theme = NebulaTheme.of(getContext());
        status.setTextColor(active ? theme.success() : theme.onSurfaceVariant());
        status.setText(value);
        status.setVisibility(value == null || value.isEmpty() ? GONE : VISIBLE);
    }

    private TextView label(String text, int size, int color) {
        TextView label = new TextView(getContext());
        label.setIncludeFontPadding(false);
        label.setText(text); label.setTextSize(size); label.setTextColor(color);
        return label;
    }
    private static int dp(int value) { return AndroidUtilities.dp(value); }
}
