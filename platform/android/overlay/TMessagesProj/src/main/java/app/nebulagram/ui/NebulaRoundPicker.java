package app.nebulagram.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.DecelerateInterpolator;
import android.widget.Toast;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessagesController;
import static org.telegram.messenger.AndroidUtilities.dp;

/** Kept outside the GL surface so the controls are never sent with the video. */
public final class NebulaRoundPicker extends View {
    public interface Listener {
        void apply(int filter, boolean gestures);
    }

    private static final int[] FILTERS = {0, 4, 5, 1, 2, 3};
    private static final String[] GLYPHS = {"⊘", "✦", "", "👀", "♥", "🎈", "✌"};
    private static final String[] RU = {"Без эффекта", "Ретушь", "Инкогнито", "Мем", "Сердечки", "Шарики"};
    private static final String[] EN = {"Original", "Retouch", "Incognito", "Meme", "Hearts", "Balloons"};
    private static final String KEY = "nebulaRoundHandReactions";
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Listener listener;
    private final SharedPreferences prefs = MessagesController.getGlobalMainSettings();
    private final Runnable timeout = this::hide;
    private final float[] xs = new float[GLYPHS.length], ys = new float[GLYPHS.length];
    private final boolean ru = LocaleController.getInstance().getCurrentLocale().getLanguage().equals("ru");
    private int selected, touched;
    private float offset, downX, start, step, bottom = 1f, shoulder = 1f;
    private boolean dragged, gestures;
    private ValueAnimator snap;

    public NebulaRoundPicker(Context context, Listener listener) {
        super(context);
        this.listener = listener;
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        setVisibility(GONE);
    }

    public void setShapeRadii(float[] profile) {
        bottom = profile == null ? 1f : profile[profile.length / 4];
        shoulder = profile == null ? 1f : profile[profile.length / 6];
        if (getVisibility() == VISIBLE) invalidate();
    }

    public void reset(boolean available) {
        hide();
        offset = selected = 0;
        gestures = available && prefs.getBoolean(KEY, false);
        listener.apply(0, gestures);
    }

    public void hide() {
        removeCallbacks(timeout);
        animate().cancel();
        if (snap != null) snap.cancel();
        setVisibility(GONE);
    }

    public void toggle() {
        if (getVisibility() == VISIBLE) {
            hide();
            return;
        }
        offset = selected;
        setVisibility(VISIBLE);
        setAlpha(0f);
        setTranslationY(dp(8));
        animate().alpha(1f).translationY(0).setDuration(165).start();
        postDelayed(timeout, 5500);
    }

    private float distance(int index) {
        float d = (index - offset) % GLYPHS.length;
        if (d > 3.5f) d -= GLYPHS.length;
        if (d < -3.5f) d += GLYPHS.length;
        return d;
    }

    @Override protected void onDraw(Canvas canvas) {
        float cx = getWidth() * .5f, cy = getHeight() * .5f;
        float radius = Math.min(cx, cy);
        float base = cy + radius * bottom - dp(34);
        step = Math.min(dp(45), radius * .28f);
        float bend = Math.max(0, bottom - shoulder * .866f);
        for (int i = 0; i < GLYPHS.length; i++) {
            float d = distance(i);
            float a = Math.abs(d);
            float x = xs[i] = cx + d * step;
            float y = ys[i] = base - bend * radius * (a * .36f + a * a * .13f);
            float focus = Math.max(0f, 1f - a);
            boolean hand = i == FILTERS.length;
            float scale = .88f + .12f * focus;
            int accent = 0xffffce4d;
            int color = hand ? gestures ? accent : 0xffffffff : focus > .5f ? accent : 0xffffffff;
            paint.setColor(0xb0222226);
            canvas.drawCircle(x, y, dp(18) * scale, paint);
            if (hand && gestures) {
                paint.setColor(accent);
                paint.setStrokeWidth(dp(1.5f));
                paint.setStyle(Paint.Style.STROKE);
                canvas.drawCircle(x, y, dp(17) * scale, paint);
                paint.setStyle(Paint.Style.FILL);
            }
            paint.setColor(color);
            paint.setTextSize(dp(19) * scale);
            if (i == 2) {
                for (int r = -1; r <= 1; r++) for (int c = -1; c <= 1; c++) {
                    float l = x + dp(5) * c, t = y + dp(5) * r;
                    canvas.drawRect(l - dp(1.6f), t - dp(1.6f), l + dp(1.6f), t + dp(1.6f), paint);
                }
            } else {
                canvas.drawText(GLYPHS[i], x, y - (paint.ascent() + paint.descent()) * .5f, paint);
            }
        }
        paint.setTextSize(dp(14));
        paint.setColor(0xffffffff);
        paint.setShadowLayer(dp(4), 0, dp(1), 0xff000000);
        canvas.drawText((ru ? RU : EN)[selected], cx, base - dp(27), paint);
        paint.clearShadowLayer();
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        float x = event.getX();
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                touched = -1;
                float best = dp(25) * dp(25);
                for (int i = 0; i < xs.length; i++) {
                    float dx = xs[i] - x, dy = ys[i] - event.getY();
                    float distance = dx * dx + dy * dy;
                    if (distance < best) {
                        best = distance;
                        touched = i;
                    }
                }
                if (touched == -1 || step <= 0f) return false;
                removeCallbacks(timeout);
                if (snap != null) snap.cancel();
                downX = x;
                start = offset;
                dragged = false;
                break;
            case MotionEvent.ACTION_MOVE:
                dragged |= Math.abs(downX - x) > ViewConfiguration.get(getContext()).getScaledTouchSlop();
                if (dragged) {
                    offset = start + (downX - x) / step;
                    invalidate();
                }
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
            case MotionEvent.ACTION_CANCEL:
                touched = -1;
                settle();
                break;
            case MotionEvent.ACTION_UP:
                if (touched < 0) break;
                int index = dragged ? Math.floorMod(Math.round(offset), GLYPHS.length) : touched;
                if (index == FILTERS.length && dragged) {
                    index = (downX > x) ? 0 : FILTERS.length - 1;
                }
                if (index == FILTERS.length) {
                    gestures = !gestures;
                    prefs.edit().putBoolean(KEY, gestures).apply();
                    Toast.makeText(getContext(), gestures
                            ? (ru ? "✌️ Шарики   ·   👍 Сердечки" : "✌️ Balloons   ·   👍 Hearts")
                            : (ru ? "Жесты выключены" : "Gestures off"), Toast.LENGTH_SHORT).show();
                } else {
                    selected = index;
                    announceForAccessibility((ru ? RU : EN)[selected]);
                }
                listener.apply(FILTERS[selected], gestures);
                performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                settle();
                break;
        }
        return true;
    }

    private void settle() {
        if (snap != null) snap.cancel();
        snap = ValueAnimator.ofFloat(offset, offset + distance(selected));
        snap.setInterpolator(new DecelerateInterpolator());
        snap.setDuration(190);
        snap.addUpdateListener(animation -> {
            offset = (float) animation.getAnimatedValue();
            invalidate();
        });
        snap.start();
        removeCallbacks(timeout);
        postDelayed(timeout, 4000);
    }

    @Override protected void onDetachedFromWindow() {
        hide();
        super.onDetachedFromWindow();
    }
}
