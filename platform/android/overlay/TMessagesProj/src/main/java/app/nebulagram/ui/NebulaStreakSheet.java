package app.nebulagram.ui;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import org.telegram.ui.ActionBar.BottomSheet;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.ScrollView;
import android.text.TextUtils;
import android.os.SystemClock;

import androidx.annotation.NonNull;
import androidx.core.graphics.ColorUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.BaseFragment;

import java.util.Random;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;

/**
 * Interactive chat streak statistics, restore and 5-second hold-to-break sheet.
 * Styled in both Material 3 Expressive and upgraded Liquid Glass.
 */
public final class NebulaStreakSheet {
    private static final long HOLD_BREAK_MS = 5000L;

    private NebulaStreakSheet() { }

    public static void show(BaseFragment host, int account, long dialogId, String peerName, Runnable onChanged) {
        if (host == null || host.getContext() == null) return;
        open(host.getContext(), peerName, NebulaStreaks.get(account, dialogId), false,
                () -> {
                    NebulaStreaks.State s = NebulaStreaks.restore(account, dialogId);
                    if (onChanged != null) onChanged.run();
                    return s;
                },
                () -> {
                    NebulaStreaks.State s = NebulaStreaks.breakStreak(account, dialogId);
                    if (onChanged != null) onChanged.run();
                    return s;
                });
    }

    public static void showPreview(Context context) {
        if (context == null) return;
        final NebulaStreaks.State[] demo = {NebulaStreaks.samplePreviewState()};
        open(context, NebulaText.text("Пример стрика", "Streak preview"), demo[0], true,
                () -> demo[0] = NebulaStreaks.applyRestore(demo[0], NebulaStreaks.todayEpochDay()),
                () -> demo[0] = NebulaStreaks.applyBreak(demo[0]));
    }

    private interface StateAction { NebulaStreaks.State run(); }

    private static void open(Context context, String peerName, NebulaStreaks.State initial,
                             boolean preview, StateAction onRestore, StateAction onBreak) {
        BottomSheet dialog = new BottomSheet(context, false);
        dialog.setApplyTopPadding(false);
        dialog.setApplyBottomPadding(false);
        dialog.setBackgroundColor(NebulaExpressive.enabled()
                ? NebulaExpressive.bar(context) : NebulaTheme.of(context).modalSurface());
        dialog.setCustomView(new SheetContainer(context, peerName, initial, preview, onRestore, onBreak, dialog::dismiss));
        dialog.show();
    }

    @SuppressLint("ViewConstructor")
    private static final class SheetContainer extends FrameLayout {
        private final boolean material = NebulaExpressive.enabled();
        private final boolean dark = NebulaTheme.of(getContext()).isDark();
        private NebulaStreaks.State state;
        private final String peerName;
        private final boolean preview;
        private final StateAction onRestore;
        private final StateAction onBreak;
        private final Runnable dismiss;

        private final LinearLayout body;
        private final ConfettiLayer confetti;
        private String statusBanner;

        SheetContainer(@NonNull Context context, String peerName, NebulaStreaks.State initial,
                       boolean preview, StateAction onRestore, StateAction onBreak, Runnable dismiss) {
            super(context);
            this.state = initial;
            this.peerName = peerName == null ? "" : peerName;
            this.preview = preview;
            this.onRestore = onRestore;
            this.onBreak = onBreak;
            this.dismiss = dismiss;
            setClickable(true);

            ScrollView scroll = new ScrollView(context);
            scroll.setVerticalScrollBarEnabled(false);
            scroll.setOverScrollMode(OVER_SCROLL_IF_CONTENT_SCROLLS);
            addView(scroll, new LayoutParams(-1, -2));
            body = new LinearLayout(context);
            body.setOrientation(LinearLayout.VERTICAL);
            body.setPadding(dp(20), dp(12), dp(20), dp(24));
            scroll.addView(body, new ScrollView.LayoutParams(-1, -2));

            confetti = new ConfettiLayer(context);
            // The overlay follows the measured content. A match-parent leaf in
            // a wrap-content FrameLayout otherwise requests the entire screen.
            addView(confetti, new LayoutParams(0, 0));

            rebuild();
        }

        @Override protected void onMeasure(int widthSpec, int heightSpec) {
            super.onMeasure(widthSpec, heightSpec);
            confetti.measure(MeasureSpec.makeMeasureSpec(getMeasuredWidth(), MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(getMeasuredHeight(), MeasureSpec.EXACTLY));
        }

        private void rebuild() {
            Context c = getContext();
            body.removeAllViews();
            long today = NebulaStreaks.todayEpochDay();
            int live = NebulaStreaks.liveDays(state, today);
            int tier = NebulaStreaks.milestoneTier(Math.max(live, state.bestDays));
            int tierColor = tier == 0 ? NebulaTheme.of(c).primary() : NebulaStreaks.tierColor(tier);
            int ink = material ? NebulaTheme.of(c).onSurface() : (dark ? Color.WHITE : 0xFF151923);
            int subInk = material ? NebulaTheme.of(c).onSurfaceVariant() : (dark ? 0xB3FFFFFF : 0x99151923);

            // Drag handle pill.
            View handle = new View(c);
            GradientDrawable hBg = new GradientDrawable();
            hBg.setCornerRadius(dp(2));
            hBg.setColor(ColorUtils.setAlphaComponent(ink, 80));
            handle.setBackground(hBg);
            LinearLayout.LayoutParams hLp = new LinearLayout.LayoutParams(dp(40), dp(4));
            hLp.gravity = Gravity.CENTER_HORIZONTAL;
            hLp.bottomMargin = dp(14);
            body.addView(handle, hLp);

            LinearLayout header = new LinearLayout(c);
            header.setGravity(Gravity.CENTER_VERTICAL);
            MilestoneBadge badge = new MilestoneBadge(c, live, tierColor, material);
            badge.setContentDescription(NebulaText.text("Стрик общения", "Chat streak") + ", " + live);
            badge.setOnClickListener(v -> confetti.burst(tierColor));
            header.addView(badge, new LinearLayout.LayoutParams(dp(58), dp(58)));
            LinearLayout details = new LinearLayout(c);
            details.setOrientation(LinearLayout.VERTICAL);
            details.setPaddingRelative(dp(12), 0, dp(4), 0);
            TextView title = new TextView(c);
            title.setText(peerName.isEmpty() ? NebulaText.text("Стрик общения", "Chat streak") : peerName);
            title.setTextColor(ink);
            title.setTextSize(19);
            title.setTypeface(AndroidUtilities.bold());
            title.setSingleLine(true);
            title.setEllipsize(TextUtils.TruncateAt.END);
            details.addView(title);
            TextView level = new TextView(c);
            level.setText(NebulaStreaks.tierLabel(tier, NebulaStreaks.russian()));
            level.setTextColor(subInk);
            level.setTextSize(13);
            details.addView(level);
            header.addView(details, new LinearLayout.LayoutParams(0, -2, 1f));

            android.widget.ImageView close = new android.widget.ImageView(c);
            close.setImageResource(org.telegram.messenger.R.drawable.ic_close_white);
            close.setColorFilter(subInk);
            close.setContentDescription(NebulaText.text("Закрыть", "Close"));
            close.setPadding(dp(11), dp(11), dp(11), dp(11));
            close.setBackground(org.telegram.ui.ActionBar.Theme.createSelectorDrawable(
                    ColorUtils.setAlphaComponent(ink, 26), 1));
            close.setOnClickListener(v -> dismiss.run());
            header.addView(close, new LinearLayout.LayoutParams(dp(48), dp(48)));
            body.addView(header, new LinearLayout.LayoutParams(-1, -2) {{ bottomMargin = dp(18); }});

            if (statusBanner != null) {
                TextView banner = new TextView(c);
                banner.setText(statusBanner);
                banner.setTextColor(0xFF22C55E);
                banner.setTextSize(13);
                banner.setTypeface(AndroidUtilities.bold());
                banner.setGravity(Gravity.CENTER);
                banner.setPadding(0, 0, 0, dp(8));
                body.addView(banner);
            }

            // Two stat pills side by side.
            LinearLayout stats = new LinearLayout(c);
            stats.setOrientation(LinearLayout.HORIZONTAL);
            stats.addView(statPill(c, NebulaText.text("Сейчас", "Current"),
                    NebulaStreaks.dayCount(live), ink, subInk),
                    new LinearLayout.LayoutParams(0, -2, 1f) {{ rightMargin = dp(6); }});
            stats.addView(statPill(c, NebulaText.text("Рекорд", "Record"),
                    NebulaStreaks.dayCount(state.bestDays), ink, subInk),
                    new LinearLayout.LayoutParams(0, -2, 1f) {{ leftMargin = dp(6); }});
            body.addView(stats, new LinearLayout.LayoutParams(-1, -2) {{ bottomMargin = dp(12); }});

            LinearLayout activity = cardContainer(c);
            TextView week = new TextView(c);
            week.setText(NebulaText.text("Активность за неделю", "Weekly activity"));
            week.setTextSize(14);
            week.setTextColor(ink);
            week.setTypeface(AndroidUtilities.bold());
            activity.addView(week);
            int[] counts = NebulaStreaks.currentWeek(state, today);
            WeekChart chart = new WeekChart(c, counts, tierColor, ink, subInk);
            activity.addView(chart, new LinearLayout.LayoutParams(-1, dp(101)));
            body.addView(activity, new LinearLayout.LayoutParams(-1, -2) {{ bottomMargin = dp(12); }});

            // First message date card.
            LinearLayout startCard = cardContainer(c);
            TextView startTitle = new TextView(c);
            startTitle.setText(NebulaText.text("Отслеживаем с", "Tracking since"));
            startTitle.setTextColor(subInk);
            startTitle.setTextSize(12);
            startCard.addView(startTitle);
            TextView startVal = new TextView(c);
            startVal.setText(NebulaStreaks.formatStartDate(state.firstDay));
            startVal.setTextColor(ink);
            startVal.setTextSize(15);
            startVal.setTypeface(AndroidUtilities.bold());
            startCard.addView(startVal);
            body.addView(startCard, new LinearLayout.LayoutParams(-1, -2) {{ bottomMargin = dp(12); }});

            // Restore CTA when eligible.
            if (NebulaStreaks.canRestore(state, today)) {
                TextView restoreBtn = new TextView(c);
                restoreBtn.setText(NebulaText.text("Восстановить · ", "Restore · ") + NebulaStreaks.dayCount(state.previousDays));
                restoreBtn.setTextColor(NebulaTheme.of(c).onPrimary());
                restoreBtn.setTextSize(15);
                restoreBtn.setTypeface(AndroidUtilities.bold());
                restoreBtn.setGravity(Gravity.CENTER);
                restoreBtn.setPadding(dp(16), dp(14), dp(16), dp(14));
                GradientDrawable rBg = new GradientDrawable();
                rBg.setCornerRadius(dp(20));
                rBg.setColor(NebulaTheme.of(c).primary());
                restoreBtn.setBackground(rBg);
                restoreBtn.setOnClickListener(v -> {
                    state = onRestore.run();
                    statusBanner = NebulaText.text("Стрик восстановлен!", "Streak restored!");
                    rebuild();
                    confetti.burst(0xFF22C55E);
                });
                body.addView(restoreBtn, new LinearLayout.LayoutParams(-1, -2) {{ bottomMargin = dp(10); }});
            }

            // 5-second hold-to-break countdown button.
            if (live > 0) {
                HoldToBreakButton breakBtn = new HoldToBreakButton(c, material, dark, () -> {
                    state = onBreak.run();
                    statusBanner = NebulaText.text("Стрик сброшен", "Streak reset");
                    rebuild();
                });
                body.addView(breakBtn, new LinearLayout.LayoutParams(-1, dp(52)) {{ bottomMargin = dp(8); }});
            }

            if (preview) {
                TextView hint = new TextView(c);
                hint.setText(NebulaText.text("В режиме предпросмотра данные не меняются",
                        "Preview mode: chat data is not modified"));
                hint.setTextColor(subInk);
                hint.setTextSize(12);
                hint.setGravity(Gravity.CENTER);
                hint.setPadding(0, dp(2), 0, 0);
                body.addView(hint);
            }
        }

        private LinearLayout cardContainer(Context c) {
            LinearLayout card = new LinearLayout(c);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(14), dp(12), dp(14), dp(12));
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dp(18));
            bg.setColor(material ? NebulaExpressive.elevatedSurface(c)
                    : ColorUtils.blendARGB(NebulaTheme.of(c).modalSurface(), NebulaTheme.of(c).onSurface(), dark ? .066f : .045f));
            card.setBackground(bg);
            return card;
        }

        private View statPill(Context c, String label, String value, int ink, int subInk) {
            LinearLayout pill = cardContainer(c);
            pill.setGravity(Gravity.START);
            TextView lbl = new TextView(c);
            lbl.setText(label);
            lbl.setTextColor(subInk);
            lbl.setTextSize(12);
            pill.addView(lbl);
            TextView val = new TextView(c);
            val.setText(value);
            val.setTextColor(ink);
            val.setTextSize(17);
            val.setTypeface(AndroidUtilities.bold());
            pill.addView(val);
            return pill;
        }
    }

    private static final class MilestoneBadge extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final int days;
        private final int color;
        private final boolean material;

        MilestoneBadge(Context c, int days, int color, boolean material) {
            super(c);
            this.days = days;
            this.color = color;
            this.material = material;
        }

        @Override protected void onDraw(@NonNull Canvas canvas) {
            float cx = getWidth() * 0.5f;
            float cy = getHeight() * 0.5f;
            float r = Math.min(getWidth(), getHeight()) * 0.45f;
            if (material) {
                NebulaExpressive.cookie(path, cx, cy, r);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(color);
                canvas.drawPath(path, paint);
            } else {
                paint.setStyle(Paint.Style.FILL);
                paint.setShader(new LinearGradient(cx, cy - r, cx, cy + r,
                        ColorUtils.blendARGB(color, Color.WHITE, 0.35f), color, Shader.TileMode.CLAMP));
                canvas.drawCircle(cx, cy, r, paint);
                paint.setShader(null);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(Math.max(1.5f, dpf2(1.5f)));
                paint.setColor(0x99FFFFFF);
                canvas.drawCircle(cx, cy, r - dpf2(0.8f), paint);
                paint.setStyle(Paint.Style.FILL);
            }
            paint.setColor(NebulaExpressive.ink(color | 0xff000000));
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(dp(days >= 100 ? 20 : 24));
            paint.setFakeBoldText(true);
            canvas.drawText(String.valueOf(days), cx, cy - (paint.descent() + paint.ascent()) * 0.5f, paint);
        }
    }

    private static final class WeekChart extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF bar = new RectF();
        private final int[] counts;
        private final int accent;
        private final int ink;
        private final int subInk;
        private float enter;
        private final String[] days = NebulaStreaks.russian()
                ? new String[]{"Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс"}
                : new String[]{"Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"};

        WeekChart(Context c, int[] counts, int accent, int ink, int subInk) {
            super(c);
            this.counts = counts;
            this.accent = accent;
            this.ink = ink;
            this.subInk = subInk;
            ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
            a.setDuration(NebulaTransitions.scaleDuration(480));
            a.setInterpolator(new DecelerateInterpolator(2f));
            a.addUpdateListener(anim -> {
                enter = (float) anim.getAnimatedValue();
                invalidate();
            });
            a.start();
        }

        @Override protected void onDraw(@NonNull Canvas canvas) {
            int max = 1;
            for (int v : counts) max = Math.max(max, v);

            float padX = dp(1);
            float colW = (getWidth() - padX * 2f) / 7f;
            float baseBottom = getHeight() - dp(24);
            float maxH = Math.max(dp(12), baseBottom - dp(12));

            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(dp(11));

            for (int i = 0; i < 7; i++) {
                float cx = padX + colW * (i + 0.5f);
                float h = counts[i] == 0 ? dp(4) : Math.max(dp(8), maxH * (counts[i] / (float) max) * enter);
                float bw = Math.min(dp(18), colW * 0.52f);
                bar.set(cx - bw * 0.5f, baseBottom - h, cx + bw * 0.5f, baseBottom);
                paint.setColor(counts[i] == 0 ? ColorUtils.setAlphaComponent(ink, 36) : accent);
                canvas.drawRoundRect(bar, bw * 0.45f, bw * 0.45f, paint);

                paint.setColor(subInk);
                canvas.drawText(days[i], cx, getHeight() - dp(8), paint);
            }
        }
    }

    /** 5-second press-and-hold safety button to prevent accidental streak resets. */
    @SuppressLint("ClickableViewAccessibility")
    private static final class HoldToBreakButton extends View {
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final Handler handler = new Handler(Looper.getMainLooper());
        private final boolean material;
        private final boolean dark;
        private final Runnable onConfirm;
        private boolean holding;
        private long startMs;
        private float progress;

        private final Runnable tick = new Runnable() {
            @Override public void run() {
                if (!holding) return;
                long elapsed = SystemClock.uptimeMillis() - startMs;
                progress = Math.min(1f, elapsed / (float) HOLD_BREAK_MS);
                invalidate();
                if (progress >= 1f) {
                    holding = false;
                    progress = 0f;
                    NebulaHaptics.tick(HoldToBreakButton.this);
                    onConfirm.run();
                } else {
                    handler.postDelayed(this, 32);
                }
            }
        };

        HoldToBreakButton(Context c, boolean material, boolean dark, Runnable onConfirm) {
            super(c);
            this.material = material;
            this.dark = dark;
            this.onConfirm = onConfirm;
            stroke.setStyle(Paint.Style.STROKE);
            text.setTextAlign(Paint.Align.CENTER);
            text.setTextSize(dp(13));
            text.setFakeBoldText(true);
        }

        @Override public boolean onTouchEvent(MotionEvent event) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    holding = true;
                    startMs = SystemClock.uptimeMillis();
                    handler.removeCallbacks(tick);
                    handler.post(tick);
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (event.getX() >= 0 && event.getX() < getWidth()
                            && event.getY() >= 0 && event.getY() < getHeight()) return true;
                    // Fall through and stop a hold when the finger leaves the button.
                case MotionEvent.ACTION_POINTER_DOWN:
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    holding = false;
                    progress = 0f;
                    handler.removeCallbacks(tick);
                    invalidate();
                    return true;
                default:
                    return false;
            }
        }

        @Override protected void onDraw(@NonNull Canvas canvas) {
            rect.set(0, 0, getWidth(), getHeight());
            float r = dp(18);
            fill.setColor(material ? 0x24E53935 : (dark ? 0x36F01D2C : 0x22E53935));
            canvas.drawRoundRect(rect, r, r, fill);

            if (progress > 0f) {
                canvas.save();
                canvas.clipRect(0, 0, getWidth() * progress, getHeight());
                fill.setColor(0xD9E53935);
                canvas.drawRoundRect(rect, r, r, fill);
                canvas.restore();
            }

            stroke.setStrokeWidth(Math.max(1f, dpf2(1f)));
            stroke.setColor(0x66E53935);
            canvas.drawRoundRect(rect, r, r, stroke);

            String label;
            if (holding) {
                int leftSec = Math.max(1, (int) Math.ceil((1f - progress) * 5f));
                label = NebulaText.text("Удерживайте ещё ", "Keep holding ") + leftSec + NebulaText.text(" с…", "s…");
                text.setColor(Color.WHITE);
            } else {
                label = NebulaText.text("Сбросить стрик · удерживать 5 с", "Hold 5s to reset streak");
                text.setColor(0xFFEF5350);
            }
            text.setTextSize(dp(14));
            float available = Math.max(1f, getWidth() - dp(22));
            if (text.measureText(label) > available) text.setTextSize(text.getTextSize() * available / text.measureText(label));
            canvas.drawText(label, rect.centerX(), rect.centerY() - (text.descent() + text.ascent()) * 0.5f, text);
        }

        @Override protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            holding = false;
            handler.removeCallbacks(tick);
        }
    }

    private static final class ConfettiLayer extends View {
        private static final int COUNT = 28;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float[] px = new float[COUNT];
        private final float[] py = new float[COUNT];
        private final float[] vx = new float[COUNT];
        private final float[] vy = new float[COUNT];
        private final int[] colors = new int[COUNT];
        private float t = -1f;
        private ValueAnimator anim;

        ConfettiLayer(Context c) { super(c); setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); }

        void burst(int accent) {
            if (getWidth() <= 0) return;
            Random rnd = new Random();
            int[] palette = {accent, 0xFF22C55E, 0xFF3B82F6, 0xFFF59E0B, 0xFFA855F7, 0xFFFF6B81};
            for (int i = 0; i < COUNT; i++) {
                px[i] = getWidth() * 0.5f;
                py[i] = dp(64);
                double angle = -Math.PI * (0.1 + 0.8 * rnd.nextDouble());
                float speed = dp(120 + rnd.nextInt(180));
                vx[i] = (float) Math.cos(angle) * speed;
                vy[i] = (float) Math.sin(angle) * speed;
                colors[i] = palette[i % palette.length];
            }
            if (anim != null) anim.cancel();
            anim = ValueAnimator.ofFloat(0f, 1.1f);
            anim.setDuration(1100);
            anim.addUpdateListener(a -> {
                t = (float) a.getAnimatedValue();
                invalidate();
            });
            anim.start();
        }

        @Override protected void onDraw(@NonNull Canvas canvas) {
            if (t < 0f || t > 1.05f) return;
            int alpha = Math.max(0, Math.min(255, Math.round(255f * (1f - t / 1.05f))));
            for (int i = 0; i < COUNT; i++) {
                float x = px[i] + vx[i] * t;
                float y = py[i] + vy[i] * t + dp(220) * t * t;
                paint.setColor(ColorUtils.setAlphaComponent(colors[i], alpha));
                canvas.drawCircle(x, y, dp(3.8f), paint);
            }
        }
    }
}
