package app.nebulagram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.text.Layout;
import android.text.Spanned;
import android.text.style.ClickableSpan;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewTreeObserver;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.MessageObject;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.ChatMessageCell;

import java.util.ArrayList;

/** Tap-only hit testing. No spans in the message, no work when binding/drawing rows. */
public final class NebulaMoneyTap {
    private NebulaMoneyTap() { }

    public static Hit find(ChatMessageCell cell, MotionEvent event, ArrayList<MessageObject.TextLayoutBlock> blocks,
                           float left, float top, float rtlOffset) {
        if (blocks == null || blocks.isEmpty() || !NebulaInlineSettings.tapCurrency()) return null;
        float y = cell.getEventY(event) - top;
        if (y < 0) return null;
        // textYOffset() sums the previous blocks. Walk once even for long posts.
        int nextTop = 0;
        for (int i = 0; i < blocks.size(); i++) {
            MessageObject.TextLayoutBlock block = blocks.get(i);
            int dy = nextTop + block.padTop;
            int bottom = dy + block.height(cell.transitionParams);
            nextTop = bottom + block.padBottom;
            if (y < dy) return null;
            if (y >= bottom) continue;
            Layout layout = block.textLayout;
            if (layout == null || block.code || block.quote || !block.spoilers.isEmpty()
                    || y - dy >= layout.getHeight() || layout.getLineCount() == 0) return null;
            float dx = left - (block.isRtl() ? rtlOffset : 0f);
            float x = cell.getEventX(event) - dx;
            int line = layout.getLineForVertical((int)(y - dy));
            if (x < layout.getLineLeft(line) || x > layout.getLineRight(line)) return null;
            CharSequence text = layout.getText();
            NebulaMoney money = NebulaMoney.find(text, layout.getOffsetForHorizontal(line, x));
            if (money == null || text instanceof Spanned && ((Spanned)text)
                    .getSpans(money.start, money.end, ClickableSpan.class).length != 0) return null;
            String target = NebulaInlineSettings.resolvedCurrency(cell.getMessageObject().currentAccount);
            if (target.equals(money.source)) return null;
            int start = Math.max(layout.getLineStart(line), money.start);
            int end = Math.min(layout.getLineEnd(line), money.end);
            if (end <= start) return null;
            float a = layout.getPrimaryHorizontal(start), b = layout.getPrimaryHorizontal(end);
            if (x < Math.min(a,b) - dp(2) || x > Math.max(a,b) + dp(2)) return null;
            return new Hit(cell, event, money, target, new RectF(dx + Math.min(a,b), top + dy + layout.getLineTop(line),
                    dx + Math.max(a,b), top + dy + layout.getLineBottom(line)));
        }
        return null;
    }

    public static final class Hit {
        private final MessageObject message;
        private final float x, y;
        private final int slop;
        private final NebulaMoney money;
        private final String target;
        private final RectF rect;
        private boolean cancelled;

        private Hit(ChatMessageCell cell, MotionEvent event, NebulaMoney money, String target, RectF rect) {
            message = cell.getMessageObject();
            x = event.getX();
            y = event.getY();
            slop = ViewConfiguration.get(cell.getContext()).getScaledTouchSlop();
            this.money = money;
            this.target = target;
            this.rect = rect;
        }

        public boolean touch(ChatMessageCell cell, MotionEvent event) {
            if (cell.getMessageObject() != message || event.getPointerCount() != 1
                    || Math.abs(event.getX()-x) > slop || Math.abs(event.getY()-y) > slop
                    || event.getEventTime()-event.getDownTime() >= ViewConfiguration.getLongPressTimeout()) cancelled = true;
            if (!cancelled && event.getActionMasked() == MotionEvent.ACTION_UP && cell.isAttachedToWindow()) {
                new Hint(cell, this).show();
            }
            return !cancelled;
        }
    }

    // Attach to this window only. Follow cell recycling/scrolling and never hold
    // the window after it detaches, even when the exchange-rate request is slow.
    private static final class Hint extends Drawable implements ViewTreeObserver.OnPreDrawListener, View.OnAttachStateChangeListener {
        private static Hint current;
        final ChatMessageCell cell;
        final View root;
        final Hit hit;
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        final RectF anchor;
        final Rect visible = new Rect();
        final Path pointer = new Path();
        final int[] xy = new int[2];
        final Runnable hide = this::dismiss;
        final Runnable ready = this::update;
        int cellX, cellY, rootX, rootY;
        String value;

        Hint(ChatMessageCell cell, Hit hit) {
            this.cell = cell;
            this.hit = hit;
            root = cell.getRootView();
            anchor = new RectF(hit.rect);
        }

        void show() {
            if (current != null) current.dismiss();
            current = this;
            cell.getLocationOnScreen(xy);
            cellX = xy[0]; cellY = xy[1];
            root.getLocationOnScreen(xy);
            rootX = xy[0]; rootY = xy[1];
            anchor.offset(cellX-rootX, cellY-rootY);
            root.getWindowVisibleDisplayFrame(visible);
            visible.offset(-rootX, -rootY);
            if (!visible.intersect(0,0,root.getWidth(),root.getHeight())) visible.set(0,0,root.getWidth(),root.getHeight());
            setBounds(visible);
            cell.addOnAttachStateChangeListener(this);
            cell.getViewTreeObserver().addOnPreDrawListener(this);
            value = NebulaText.text("Загружаем курс…", "Loading rate…");
            root.getOverlay().add(this);
            root.postDelayed(hide, 12500);
            NebulaInlineSettings.requestRates(ready);
        }

        void update() {
            if (current != this) return;
            String result = hit.money.convert(NebulaInlineSettings.cachedRates(), hit.target);
            value = result != null ? result : NebulaText.text("Курс недоступен", "Rate unavailable");
            cell.announceForAccessibility(hit.money.label + " · " + value);
            invalidateSelf();
            root.removeCallbacks(hide);
            root.postDelayed(hide, 3800);
        }

        void dismiss() {
            if (current != this) return;
            current = null;
            root.removeCallbacks(hide);
            NebulaInlineSettings.cancelRates(ready);
            root.getOverlay().remove(this);
            cell.removeOnAttachStateChangeListener(this);
            if (cell.getViewTreeObserver().isAlive()) cell.getViewTreeObserver().removeOnPreDrawListener(this);
        }

        @Override public boolean onPreDraw() {
            cell.getLocationOnScreen(xy);
            if (cell.getMessageObject() != hit.message || !cell.isShown() || xy[0] != cellX || xy[1] != cellY) dismiss();
            return true;
        }
        @Override public void onViewAttachedToWindow(View v) { }
        @Override public void onViewDetachedFromWindow(View v) { dismiss(); }

        @Override public void draw(Canvas canvas) {
            float cx = anchor.centerX(), gap = dp(7), height = dp(54);
            float max = visible.width() - dp(44);
            if (max < dp(24)) return;
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTypeface(AndroidUtilities.bold());
            paint.setTextSize(dp(17));
            float width = paint.measureText(value);
            float large = dp(17) * Math.min(1f, max / Math.max(1f,width));
            paint.setTypeface(null);
            paint.setTextSize(dp(13));
            float smallWidth = paint.measureText(hit.money.label);
            float small = dp(13) * Math.min(1f, max / Math.max(1f,smallWidth));
            float half = Math.min(max, Math.max(width, smallWidth)) * .5f + dp(12);
            float mid = Math.max(visible.left+half+dp(8), Math.min(visible.right-half-dp(8),cx));
            boolean above = anchor.top - height - gap >= visible.top;
            float y = above ? anchor.top-gap-height : anchor.bottom+gap;
            float pointerX = Math.max(mid-half+dp(12), Math.min(mid+half-dp(12),cx));
            boolean dark = Theme.isCurrentThemeDark();
            paint.setColor(dark ? 0x38afcafa : 0x3381aaf3);
            canvas.drawRoundRect(anchor, dp(5), dp(5), paint);
            paint.setColor(dark ? 0xff282527 : 0xff252b35);
            canvas.drawRoundRect(mid-half,y,mid+half,y+height,dp(11),dp(11),paint);
            float pin = above ? y+height : y;
            pointer.rewind();
            pointer.moveTo(pointerX-dp(7),pin);
            pointer.lineTo(pointerX,pin+(above?gap:-gap));
            pointer.lineTo(pointerX+dp(7),pin);
            pointer.close();
            canvas.drawPath(pointer,paint);
            paint.setColor(0xffffffff);
            paint.setTypeface(AndroidUtilities.bold());
            paint.setTextSize(large);
            canvas.drawText(value,mid,y+dp(23),paint);
            paint.setColor(0xffc7c4c8);
            paint.setTypeface(null);
            paint.setTextSize(small);
            canvas.drawText(hit.money.label,mid,y+dp(43),paint);
        }
        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(ColorFilter f) { }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
