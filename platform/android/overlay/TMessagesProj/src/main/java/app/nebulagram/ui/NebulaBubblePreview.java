package app.nebulagram.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import org.telegram.ui.ActionBar.MessageDrawable;
import org.telegram.ui.ActionBar.Theme;

import static org.telegram.messenger.AndroidUtilities.dp;

/** A joined pair and a reply, rendered by the actual message drawable. */
final class NebulaBubblePreview extends View {
    private final MessageDrawable first = new MessageDrawable(MessageDrawable.TYPE_MEDIA, false, false);
    private final MessageDrawable last = new MessageDrawable(MessageDrawable.TYPE_TEXT, false, false);
    private final MessageDrawable reply = new MessageDrawable(MessageDrawable.TYPE_TEXT, true, false);
    private final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final String hello = NebulaText.text("Привет!", "Hey!");
    private final String question = NebulaText.text("Как дела?", "How are you?");
    private final String answer = NebulaText.text("Всё отлично!", "All good!");

    NebulaBubblePreview(Context context) {
        super(context);
        label.setTextSize(dp(14));
        label.setTextAlign(Paint.Align.CENTER);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        setMeasuredDimension(MeasureSpec.getSize(widthSpec), resolveSize(dp(142), heightSpec));
    }

    @Override protected void onDraw(Canvas canvas) {
        label.setColor(Theme.getColor(Theme.key_windowBackgroundGray));
        canvas.drawRoundRect(dp(8), dp(6), getWidth() - dp(8), getHeight() - dp(6), dp(14), dp(14), label);
        bubble(canvas, first, hello, dp(12));
        bubble(canvas, last, question, dp(50));
        bubble(canvas, reply, answer, dp(90));
    }

    private void bubble(Canvas canvas, MessageDrawable bubble, String text, int y) {
        boolean out = bubble == reply;
        boolean joinedTop = bubble == last;
        boolean joinedBottom = bubble == first;
        int width = Math.min(getWidth() - dp(32), (int) label.measureText(text) + dp(46));
        if (width <= dp(16)) return;
        canvas.save();
        canvas.translate(out ? getWidth() - dp(16) - width : dp(16), y);
        // Same 6dp tail allowance and vertical joins as ChatMessageCell.
        int left = joinedBottom ? NebulaBubbleOutline.joinedInset() : 0;
        bubble.setBounds(left, joinedTop ? -dp(1) : dp(1), width, dp(38) + (joinedBottom ? dp(1) : -dp(1)));
        bubble.setTop(y, getWidth(), getHeight(), joinedTop, joinedBottom);
        bubble.draw(canvas);
        label.setColor(Theme.getColor(out ? Theme.key_chat_messageTextOut : Theme.key_chat_messageTextIn));
        canvas.drawText(text, width / 2f + (out ? -dp(3) : dp(3)), dp(19) - (label.ascent() + label.descent()) / 2f, label);
        canvas.restore();
    }
}
