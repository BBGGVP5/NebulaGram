package app.nebulagram.ui;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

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
        Dialog dialog = new Dialog(context, android.R.style.Theme_Translucent_NoTitleBar);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(0x88000000));
            dialog.getWindow().setGravity(Gravity.BOTTOM);
            dialog.getWindow().setLayout(-1, -1);
        }

        FrameLayout backdrop = new FrameLayout(context);
        backdrop.setOnClickListener(v -> dialog.dismiss());

        SheetContainer sheet = new SheetContainer(context, peerName, initial, preview, onRestore, onBreak, dialog::dismiss);
        backdrop.addView(sheet, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));

        dialog.setContentView(backdrop);
        dialog.setCanceledOnTouchOutside(true);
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

            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadii(new float[]{dp(28), dp(28), dp(28), dp(28), 0, 0, 0, 0});
            if (material) {
                bg.setColor(NebulaExpressive.bar(context));
                bg.setStroke(Math.max(1, dp(1)), NebulaExpressive.hairline(context));
            } else {
                bg.setColor(dark ? 0xE6141A24 : 0xEBEEF4FA);
                bg.setStroke(Math.max(1, dp(1)), dark ? 0x4AFFFFFF : 0x80FFFFFF);
            }
            setBackground(bg);

            body = new LinearLayout(context);
            body.setOrientation(LinearLayout.VERTICAL);
            body.setPadding(dp(20), dp(12), dp(20), dp(24));
            addView(body, new LayoutParams(-1, -2));

            confetti = new ConfettiLayer(context);
            addView(confetti, new LayoutParams(-1, -1));

            rebuild();
        }

        private void rebuild() {
            Context c = getContext();
            body.removeAllViews();
            long today = NebulaStreaks.todayEpochDay();
            int live = NebulaStreaks.liveDays(state, today);
            int tier = NebulaStreaks.milestoneTier(Math.max(live, state.bestDays));
            int tierColor = NebulaStreaks.tierColor(tier);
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

            // Milestone badge + peer title.
            MilestoneBadge badge = new MilestoneBadge(c, Math.max(live, state.currentDays), tierColor, material);
            badge.setOnClickListener(v -> confetti.burst(tierColor));
            LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(dp(76), dp(76));
            bLp.gravity = Gravity.CENTER_HORIZONTAL;
            body.addView(badge, bLp);

            TextView title = new TextView(c);
            title.setText(peerName.isEmpty() ? NebulaText.text("Стрик общения", "Chat streak") : peerName);
            title.setTextColor(ink);
            title.setTextSize(19);
            title.setTypeface(AndroidUtilities.bold());
            title.setGravity(Gravity.CENTER);
            title.setPadding(0, dp(8), 0, dp(2));
            body.addView(title);

            TextView tierPill = new TextView(c);
            tierPill.setText(NebulaStreaks.tierLabel(tier, LocaleRu.isRu()));
            tierPill.setTextColor(Color.WHITE);
            tierPill.setTextSize(12);
            tierPill.setTypeface(AndroidUtilities.bold());
            GradientDrawable tBg = new GradientDrawable();
            tBg.setCornerRadius(dp(12));
            tBg.setColor(tierColor);
            tierPill.setBackground(tBg);
            tierPill.setPadding(dp(10), dp(3), dp(10), dp(3));
            LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(-2, -2);
            tLp.gravity = Gravity.CENTER_HORIZONTAL;
            tLp.bottomMargin = dp(12);
            body.addView(tierPill, tLp);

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
                    live + " " + NebulaText.text("дн.", "days"), ink, subInk),
                    new LinearLayout.LayoutParams(0, -2, 1f) {{ rightMargin = dp(6); }});
            stats.addView(statPill(c, NebulaText.text("Рекорд", "Record"),
                    state.bestDays + " " + NebulaText.text("дн.", "days"), ink, subInk),
                    new LinearLayout.LayoutParams(0, -2, 1f) {{ leftMargin = dp(6); }});
            body.addView(stats, new LinearLayout.LayoutParams(-1, -2) {{ bottomMargin = dp(12); }});

            // 7-day bar chart (Пн-Вс).
            WeekChart chart = new WeekChart(c, state.weekCounts, tierColor, ink, subInk, material, dark);
            body.addView(chart, new LinearLayout.LayoutParams(-1, dp(112)) {{ bottomMargin = dp(12); }});

            // First message date card.
            LinearLayout startCard = cardContainer(c);
            TextView startTitle = new TextView(c);
            startTitle.setText(NebulaText.text("Начало переписки", "Chat started"));
            startTitle.setTextColor(subInk);
            startTitle.setTextSize(12);
            startCard.addView(startTitle);
            TextView startVal = new TextView(c);
            long elapsed = state.firstDay > 0 ? Math.max(1, today - state.firstDay) : 0;
            startVal.setText(NebulaStreaks.formatStartDate(state.firstDay)
                    + (elapsed > 0 ? "  ·  " + elapsed + " " + NebulaText.text("дн.", "days") : ""));
            startVal.setTextColor(ink);
            startVal.setTextSize(15);
            startVal.setTypeface(AndroidUtilities.bold());
            startCard.addView(startVal);
            body.addView(startCard, new LinearLayout.LayoutParams(-1, -2) {{ bottomMargin = dp(12); }});

            // Restore CTA when eligible.
            if (NebulaStreaks.canRestore(state, today)) {
                TextView restoreBtn = new TextView(c);
                restoreBtn.setText(NebulaText.text("Восстановить стрик (", "Restore streak (") + state.previousDays + ")");
                restoreBtn.setTextColor(Color.WHITE);
                restoreBtn.setTextSize(15);
                restoreBtn.setTypeface(AndroidUtilities.bold());
                restoreBtn.setGravity(Gravity.CENTER);
                restoreBtn.setPadding(dp(16), dp(14), dp(16), dp(14));
                GradientDrawable rBg = new GradientDrawable();
                rBg.setCornerRadius(dp(20));
                rBg.setColor(0xFF22C55E);
                if (!material) rBg.setStroke(Math.max(1, dp(1)), 0x66FFFFFF);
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
            if (live > 0 || state.currentDays > 0) {
                HoldToBreakButton breakBtn = new HoldToBreakButton(c, material, dark, () -> {
                    state = onBreak.run();
                    statusBanner = NebulaText.text("Стрик сброшен", "Streak reset");
                    rebuild();
                });
                body.addView(breakBtn, new LinearLayout.LayoutParams(-1, dp(52)) {{ bottomMargin = dp(8); }});
            }

            if (preview) {
                TextView hint = new TextView(c);
                hint.setText(NebulaText.text("Демо-режим: данные переписок не изменяются",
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
            if (material) {
                bg.setColor(NebulaExpressive.elevatedSurface(c));
                bg.setStroke(Math.max(1, dp(1)), NebulaExpressive.hairline(c));
            } else {
                bg.setColor(dark ? 0x26FFFFFF : 0x80FFFFFF);
                bg.setStroke(Math.max(1, dp(1)), dark ? 0x42FFFFFF : 0xAAFFFFFF);
            }
            card.setBackground(bg);
            return card;
        }

        private View statPill(Context c, String label, String value, int ink, int subInk) {
            LinearLayout pill = cardContainer(c);
            pill.setGravity(Gravity.CENTER_HORIZONTAL);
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

    private static final class LocaleRu {
        static boolean isRu() {
            return java.util.Locale.getDefault().getLanguage().equals("ru");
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
            paint.setColor(Color.WHITE);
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
        private final boolean material;
        private final boolean dark;
        private float enter;

        WeekChart(Context c, int[] counts, int accent, int ink, int subInk, boolean material, boolean dark) {
            super(c);
            this.counts = counts;
            this.accent = accent;
            this.ink = ink;
            this.subInk = subInk;
            this.material = material;
            this.dark = dark;
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dp(18));
            if (material) {
                bg.setColor(NebulaExpressive.elevatedSurface(c));
                bg.setStroke(Math.max(1, dp(1)), NebulaExpressive.hairline(c));
            } else {
                bg.setColor(dark ? 0x26FFFFFF : 0x80FFFFFF);
                bg.setStroke(Math.max(1, dp(1)), dark ? 0x42FFFFFF : 0xAAFFFFFF);
            }
            setBackground(bg);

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
            String[] days = LocaleRu.isRu()
                    ? new String[]{"Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс"}
                    : new String[]{"Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"};
            int max = 1;
            for (int v : counts) max = Math.max(max, v);

            float padX = dp(14);
            float colW = (getWidth() - padX * 2f) / 7f;
            float baseBottom = getHeight() - dp(24);
            float maxH = Math.max(dp(12), baseBottom - dp(16));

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
                long elapsed = System.currentTimeMillis() - startMs;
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
                    startMs = System.currentTimeMillis();
                    handler.removeCallbacks(tick);
                    handler.post(tick);
                    return true;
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
                label = NebulaText.text("Удерживайте ещё ", "Keep holding ") + leftSec + "с…";
                text.setColor(Color.WHITE);
            } else {
                label = NebulaText.text("Удерживайте, чтобы разорвать · 5 сек.", "Hold 5s to break streak");
                text.setColor(0xFFEF5350);
            }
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
