package app.nebulagram.ui;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.TextUtils;
import static org.telegram.messenger.AndroidUtilities.dp;

/** Local-only ornaments. No gift or emoji-status changes are sent to Telegram. */
public final class NebulaProfileDecor {
    private static final String[] SYMBOL = {"", "🎁", "💎", "⭐", "🎁"};
    private static final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private NebulaProfileDecor() {}

    static String[] titles() {
        return new String[]{NebulaText.text("Выкл.", "Off"), "🎁 " + NebulaText.text("Подарки", "Gifts"),
            "💎 " + NebulaText.text("Кристаллы", "Gems"), "⭐ " + NebulaText.text("Звёзды", "Stars"),
            NebulaText.text("Все украшения", "All ornaments")};
    }

    public static CharSequence name(CharSequence name) {
        int type = NebulaExpressive.gift();
        return type == 0 ? name : TextUtils.concat(name, " ", SYMBOL[type]);
    }

    public static void draw(Canvas canvas, float x, float y, float radius, float alpha, float angle) {
        int type = NebulaExpressive.gift();
        if (type == 0 || radius < dp(24)) return;
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(Math.min(dp(14), radius * .34f));
        paint.setAlpha(Math.round(Math.min(1f, Math.max(0f, alpha)) * 255));
        float distance = radius + dp(9);
        float baseline = -(paint.ascent() + paint.descent()) / 2f;
        double phase = Math.toRadians(angle);
        for (int i = 0; i < 8; i++) {
            double a = Math.PI * (i + .5) / 4 + .07 * Math.sin(phase);
            float r = distance + dp(2) * (float) Math.sin(phase + i);
            canvas.drawText(SYMBOL[type == 4 ? 1 + i % 3 : type],
                x + r * (float) Math.cos(a), y + r * (float) Math.sin(a) + baseline, paint);
        }
    }
}
