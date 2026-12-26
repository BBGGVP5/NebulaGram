package app.nebulagram.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.View;
import android.widget.LinearLayout;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.ActionBarMenuSubItem;

/** One selection per popup page. It scrolls, clips and morphs with the actions. */
public class NebulaMenuRows extends LinearLayout {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private View target;
    private long started;
    private float fromTop, fromBottom, fromAlpha, top, bottom, alpha;

    public NebulaMenuRows(Context context) {
        super(context);
    }

    private static boolean action(View view) {
        return view instanceof ActionBarMenuSubItem && view.getBackground() == null;
    }

    @Override protected void onMeasure(int width, int height) {
        if (NebulaMenuStyle.enabled()) {
            View first = null, last = null;
            for (int i = 0; i < getChildCount(); i++) {
                View row = getChildAt(i);
                if (row.getVisibility() == GONE) continue;
                if (first == null) first = row;
                last = row;
            }
            int pad = AndroidUtilities.dp(10);
            int start = first instanceof ActionBarMenuSubItem ? Math.max(0, pad - first.getPaddingTop()) : 0;
            int end = last instanceof ActionBarMenuSubItem ? Math.max(0, pad - last.getPaddingBottom()) : 0;
            if (start != getPaddingTop() || end != getPaddingBottom()) {
                setPadding(getPaddingLeft(), start, getPaddingRight(), end);
            }
        }
        super.onMeasure(width, height);
    }

    @Override protected void dispatchDraw(Canvas canvas) {
        if (NebulaMenuStyle.enabled()) {
            View pressed = null, focus = null;
            for (int i = 0; i < getChildCount(); i++) {
                View row = getChildAt(i);
                if (row.getVisibility() != VISIBLE || !action(row)) continue;
                if (row.isEnabled()) {
                    if (row.isPressed()) pressed = row;
                    else if (row.isHovered() || (row.isFocused() && !row.isInTouchMode())) focus = row;
                }
            }
            drawSelection(canvas, pressed != null ? pressed : focus);
        } else {
            target = null;
            alpha = 0;
        }
        super.dispatchDraw(canvas);
    }

    private int tint;
    private static float rowTop(View row) {
        return row.getY() + Math.min(AndroidUtilities.dp(10), row.getPaddingTop());
    }

    private static float rowBottom(View row) {
        return row.getY() + row.getHeight() - Math.min(AndroidUtilities.dp(10), row.getPaddingBottom());
    }

    private void drawSelection(Canvas canvas, View next) {
        if (next == null && target == null && alpha == 0) return;
        long now = SystemClock.uptimeMillis();
        if (next != target) {
            if (next != null && alpha == 0) {
                top = rowTop(next);
                bottom = rowBottom(next);
            }
            fromTop = top;
            fromBottom = bottom;
            fromAlpha = alpha;
            target = next;
            if (next != null) tint = NebulaMenuStyle.drawnTint(next, null);
            started = now;
        }
        float duration = next == null ? 155f : (fromAlpha == 0f ? 200f : 145f);
        float t = NebulaMenuStyle.animated() ? Math.min(1f, (now - started) / duration) : 1f;
        float ease = 1 - (1 - t) * (1 - t) * (1 - t);
        alpha = fromAlpha + ((next == null ? 0f : 1f) - fromAlpha) * t * t * (3 - 2 * t);
        if (next != null) {
            top = fromTop + (rowTop(next) - fromTop) * ease;
            bottom = fromBottom + (rowBottom(next) - fromBottom) * ease;
        }
        if (t < 1f) postInvalidateOnAnimation();
        if (alpha <= 0f) return;
        float x = AndroidUtilities.dpf2(10);
        float r = Math.min(AndroidUtilities.dpf2(20), (bottom - top) / 2);
        if (r <= 0 || getWidth() <= 2 * x) return;
        paint.setColor(android.graphics.Color.red(tint) + android.graphics.Color.green(tint) + android.graphics.Color.blue(tint) < 382 ? 0xffffffff : 0xff000000);
        paint.setAlpha(Math.round(26 * alpha));
        canvas.drawRoundRect(x, top, getWidth() - x, bottom, r, r, paint);
    }

    @Override protected void onDetachedFromWindow() {
        target = null;
        alpha = 0;
        super.onDetachedFromWindow();
    }
}
