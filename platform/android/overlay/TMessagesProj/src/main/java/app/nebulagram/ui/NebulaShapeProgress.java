package app.nebulagram.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Build;
import android.os.SystemClock;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;

/** Media progress styles shared by the Telegram drawable and the settings preview. */
public final class NebulaShapeProgress {
    private static final String PREFS = "nebulagram";
    private static final String KEY = "media_progress_style";
    private static final String LEGACY_EXPRESSIVE = "media_progress_expressive";

    enum Style {
        TELEGRAM("Telegram", "Telegram"),
        EXPRESSIVE("Expressive", "Expressive"),
        SEGMENTS("Сегменты", "Segments"),
        ORBIT("Орбита", "Orbit"),
        WAVE("Волна", "Wave");

        private final String russian;
        private final String english;

        Style(String russian, String english) {
            this.russian = russian;
            this.english = english;
        }

        String label() {
            return NebulaText.text(russian, english);
        }
    }

    private static final Style[] STYLES = Style.values();

    private static final Path PATH = new Path();
    private static final Path CHECK = new Path();
    private static final RectF PILL = new RectF();
    private static final float[] SWEEP = new float[2];
    private static Paint stroke;
    private static Paint pillFill;
    private static Paint pillText;
    private static Style cached;
    private static boolean tuned, centerDot;
    private static int width, speed, depth, waves, gap;

    static void resetTuning() { tuned = false; }

    private static void tune() {
        if (tuned) return;
        SharedPreferences prefs = ApplicationLoader.applicationContext.getSharedPreferences(PREFS, 0);
        centerDot = prefs.getBoolean("progress_dot", false);
        width = Math.min(6, Math.max(1, prefs.getInt("progress_width", 3)));
        speed = Math.min(200, Math.max(25, prefs.getInt("progress_speed", 100)));
        depth = Math.min(20, Math.max(0, prefs.getInt("progress_depth", 7)));
        waves = Math.min(12, Math.max(3, prefs.getInt("progress_waves", 9)));
        gap = Math.min(22, Math.max(2, prefs.getInt("progress_gap", 13)));
        tuned = true;
    }

    private NebulaShapeProgress() { }

    static Style selected() {
        if (cached != null) return cached;
        Context context = ApplicationLoader.applicationContext;
        if (context == null) return Style.TELEGRAM;
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        Style fallback = prefs.getBoolean(LEGACY_EXPRESSIVE, false) ? Style.EXPRESSIVE : Style.TELEGRAM;
        int id = prefs.getInt(KEY, fallback.ordinal());
        cached = id >= 0 && id < STYLES.length ? STYLES[id] : Style.TELEGRAM;
        return cached;
    }

    static void select(Style style) {
        Context context = ApplicationLoader.applicationContext;
        if (context == null) return;
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt(KEY, style.ordinal()).apply();
        cached = style;
    }

    static boolean reducedMotion() {
        return NebulaGlass.reduced() || (Build.VERSION.SDK_INT >= 26 && !ValueAnimator.areAnimatorsEnabled());
    }

    public static boolean centerDot(boolean mini) {
        if (mini || selected() == Style.TELEGRAM) return false;
        tune();
        return centerDot;
    }

    /** Дольше обычного держит переход «отмена → готово», чтобы успела нарисоваться галочка. */
    public static float finishDuration(float telegram) {
        return selected() == Style.EXPRESSIVE && !reducedMotion() ? Math.max(telegram, 560f) : telegram;
    }

    /**
     * Рисует фигуру вместо дуги прогресса.
     *
     * @param rect     круг, в который Telegram вписывал дугу
     * @param progress анимированная доля загрузки 0..1
     * @param rotation угол начала дуги Telegram, градусы — он уже крутится сам
     * @param paint    кисть дуги: цвет, толщина, прозрачность и градиент пузыря
     * @param exit     0..1 — идёт переход в «готово», иначе 0
     * @param check    рисовать ли галочку на выходе (фото и видео без своей)
     * @return false — пусть Telegram рисует свою дугу
     */
    public static boolean draw(Canvas canvas, RectF rect, float progress, float rotation, Paint paint,
                               boolean mini, float exit, boolean check) {
        Style style = selected();
        if (style == Style.TELEGRAM || rect.width() <= 0f) return false;
        drawCustom(canvas, rect, progress, rotation, paint, mini, exit, check, style,
                SystemClock.uptimeMillis(), reducedMotion());
        return true;
    }

    static void drawPreview(Canvas canvas, RectF rect, Paint paint, Style style, long elapsed, boolean calm) {
        float progress = calm ? .66f : Math.min(1f, (elapsed % 3200L) / 2800f);
        float rotation = calm ? -90f : 112f + (elapsed % 2500L) * 360f / 2500f;
        if (style == Style.TELEGRAM) {
            canvas.drawArc(rect, rotation, Math.max(4f, 360f * progress), false, paint);
        } else {
            drawCustom(canvas, rect, progress, rotation, paint, false, 0f, false, style, elapsed, calm);
        }
    }

    private static void drawCustom(Canvas canvas, RectF rect, float progress, float rotation, Paint paint,
                                   boolean mini, float exit, boolean check, Style style, long now, boolean calm) {
        tune();
        float original = paint.getStrokeWidth();
        paint.setStrokeWidth(original * width / 3f);
        try {
            long clock = now * speed / 100;
            float offset = (now * (speed - 100L) % 250000L) * 360f / 250000f;
            drawIndicator(canvas, rect, progress, calm ? -90f : rotation + offset, paint,
                    mini, exit, check, style, clock, calm);
            if (centerDot && !mini && exit <= 0f) {
                Paint.Style shape = paint.getStyle();
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(rect.centerX(), rect.centerY(), Math.min(rect.width() * .08f, paint.getStrokeWidth()), paint);
                paint.setStyle(shape);
            }
        } finally {
            paint.setStrokeWidth(original);
        }
    }

    private static void drawIndicator(Canvas canvas, RectF rect, float progress, float rotation, Paint paint,
                                      boolean mini, float exit, boolean check, Style style, long now, boolean calm) {
        NebulaMotionShapes.sweep(progress, exit, now, calm, SWEEP);
        float angle = rotation + 360f * SWEEP[0];
        float done = SWEEP[1];
        int alpha = paint.getAlpha();
        if (style == Style.SEGMENTS) {
            for (int i = 0; i < 12; i++) {
                float segment = angle + i * 30f;
                paint.setAlpha(Math.round(alpha * .28f));
                canvas.drawArc(rect, segment, 30f - gap, false, paint);
                float filled = NebulaMotionShapes.clamp(done * 12f - i);
                if (filled > 0f) {
                    paint.setAlpha(alpha);
                    canvas.drawArc(rect, segment, (30f - gap) * filled, false, paint);
                }
            }
            paint.setAlpha(alpha);
            return;
        }
        if (style == Style.ORBIT) {
            float radius = rect.width() / 2f;
            paint.setAlpha(Math.round(alpha * .28f));
            canvas.drawCircle(rect.centerX(), rect.centerY(), radius * .59f, paint);
            paint.setAlpha(alpha);
            canvas.drawArc(rect, angle, 360f * done, false, paint);
            double tip = Math.toRadians(angle + 360f * done);
            canvas.drawCircle(rect.centerX() + (float) Math.cos(tip) * radius * .59f,
                    rect.centerY() + (float) Math.sin(tip) * radius * .59f, radius * .10f, paint);
            return;
        }

        boolean wave = style == Style.WAVE;
        int shape = wave ? -1 : calm ? NebulaMotionShapes.CALM : NebulaMotionShapes.shapeAt(now);
        float morph = calm || wave ? 0f : NebulaMotionShapes.morphAt(now);
        float settle = calm ? 0f : NebulaMotionShapes.clamp(exit * 1.6f);
        float scale = calm ? 1f : NebulaMotionShapes.pulse(exit);
        double phase = Math.toRadians(wave ? rotation * 2f : rotation);
        double start = Math.toRadians(angle);
        float cx = rect.centerX(), cy = rect.centerY();
        float outer = rect.width() / 2f * scale;
        int points = NebulaMotionShapes.points(mini);
        // Дорожка: вся фигура, едва заметно.
        trace(cx, cy, outer, shape, morph, settle, phase, phase, 1f, points);
        paint.setAlpha((int) (alpha * NebulaMotionShapes.trackAlpha(progress, exit)));
        canvas.drawPath(PATH, paint);
        paint.setAlpha(alpha);

        trace(cx, cy, outer, shape, morph, settle, phase, start, done, Math.max(4, (int) (points * done)));
        canvas.drawPath(PATH, paint);

        if (style == Style.EXPRESSIVE && check && exit > 0f && !mini) {
            drawCheck(canvas, cx, cy, rect.width(), paint, exit);
        }
    }

    /** Процент под кругом — только для фото и видео, у файлов размер уже подписан. */
    public static void drawPercent(Canvas canvas, android.graphics.Rect bounds, float progress, float alpha) {
        if (selected() != Style.EXPRESSIVE || alpha <= 0f || progress <= 0f || progress >= 1f) return;
        if (bounds.width() < AndroidUtilities.dp(36)) return;
        ensurePaints();
        String text = (int) (progress * 100) + "%";
        float width = pillText.measureText(text);
        float h = AndroidUtilities.dp(18), pad = AndroidUtilities.dp(7);
        float top = bounds.bottom + AndroidUtilities.dp(6);
        PILL.set(bounds.centerX() - width / 2f - pad, top, bounds.centerX() + width / 2f + pad, top + h);
        pillFill.setAlpha((int) (110 * alpha));
        pillText.setAlpha((int) (255 * alpha));
        canvas.drawRoundRect(PILL, h / 2f, h / 2f, pillFill);
        canvas.drawText(text, PILL.centerX() - width / 2f, PILL.centerY() + AndroidUtilities.dp(4), pillText);
    }

    private static void trace(float cx, float cy, float outer, int shape, float morph, float settle,
                              double phase, double start, float share, int count) {
        PATH.rewind();
        double sweep = Math.PI * 2 * share;
        for (int i = 0; i <= count; i++) {
            double angle = start + sweep * i / count;
            float r = shape < 0
                    ? outer * (float) ((100 + depth * Math.cos(waves * (angle - phase))) / (100 + depth))
                    : outer * NebulaMotionShapes.radius(shape, morph, angle, phase, settle);
            float x = cx + (float) Math.cos(angle) * r;
            float y = cy + (float) Math.sin(angle) * r;
            if (i == 0) PATH.moveTo(x, y); else PATH.lineTo(x, y);
        }
        if (share >= 1f) PATH.close();
    }

    private static void drawCheck(Canvas canvas, float cx, float cy, float size, Paint paint, float exit) {
        ensurePaints();
        float trim = NebulaMotionShapes.checkTrim(exit);
        float u = size / 48f;
        float ax = cx - 9 * u, ay = cy + 1 * u, bx = cx - 3 * u, by = cy + 7 * u, ex = cx + 9 * u, ey = cy - 6 * u;
        float first = 0.35f;
        CHECK.rewind();
        CHECK.moveTo(ax, ay);
        if (trim <= first) {
            float t = trim / first;
            CHECK.lineTo(ax + (bx - ax) * t, ay + (by - ay) * t);
        } else {
            float t = (trim - first) / (1f - first);
            CHECK.lineTo(bx, by);
            CHECK.lineTo(bx + (ex - bx) * t, by + (ey - by) * t);
        }
        stroke.setColor(paint.getColor());
        stroke.setShader(paint.getShader());
        stroke.setStrokeWidth(paint.getStrokeWidth());
        stroke.setAlpha((int) (255 * NebulaMotionShapes.checkAlpha(exit)));
        canvas.drawPath(CHECK, stroke);
    }

    private static void ensurePaints() {
        if (stroke != null) return;
        stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
        pillFill = new Paint(Paint.ANTI_ALIAS_FLAG);
        pillFill.setColor(0xff000000);
        pillText = new Paint(Paint.ANTI_ALIAS_FLAG);
        pillText.setColor(0xffffffff);
        pillText.setTextSize(AndroidUtilities.dp(11));
        pillText.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
    }

}
