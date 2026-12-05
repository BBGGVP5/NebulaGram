package app.nebulagram.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.Theme;

/** Unified Telegram-styled sheet & panel primitives that follow the active chat/app theme. */
public final class NebulaAiPanelUi {
    public static final int VOICE = 0, CHAT = 1, SPEECH = 2, CAMERA = 3;
    private NebulaAiPanelUi() { }
    public static int dp(float value) { return AndroidUtilities.dp(value); }

    public static int tint(int color, float alpha) {
        int a = Math.max(0, Math.min(255, Math.round(255 * alpha)));
        return (color & 0x00ffffff) | (a << 24);
    }

    public static int blend(int base, int over, float ratio) {
        float inv = 1f - ratio;
        int r = Math.round(Color.red(base) * inv + Color.red(over) * ratio);
        int g = Math.round(Color.green(base) * inv + Color.green(over) * ratio);
        int b = Math.round(Color.blue(base) * inv + Color.blue(over) * ratio);
        return Color.argb(255, Math.max(0, Math.min(255, r)), Math.max(0, Math.min(255, g)), Math.max(0, Math.min(255, b)));
    }

    private static float luminance(int color) {
        return (0.299f * Color.red(color) + 0.587f * Color.green(color) + 0.114f * Color.blue(color)) / 255f;
    }

    public static int sheetBg(Context c, Theme.ResourcesProvider rp) {
        int color = Theme.getColor(Theme.key_dialogBackground, rp);
        if (color == 0) color = NebulaTheme.of(c).modalSurface();
        return color | 0xff000000;
    }

    public static boolean isDark(Context c, Theme.ResourcesProvider rp) {
        return luminance(sheetBg(c, rp)) < 0.5f;
    }

    public static int onSurface(Context c, Theme.ResourcesProvider rp) {
        int color = Theme.getColor(Theme.key_dialogTextBlack, rp);
        if (color == 0) color = isDark(c, rp) ? 0xfff2f3f5 : 0xff14161a;
        return color | 0xff000000;
    }

    public static int muted(Context c, Theme.ResourcesProvider rp) {
        int color = Theme.getColor(Theme.key_dialogTextGray, rp);
        if (color == 0) return tint(onSurface(c, rp), 0.6f);
        return color | 0xff000000;
    }

    public static int accent(Context c, Theme.ResourcesProvider rp) {
        int color = Theme.getColor(Theme.key_chat_messagePanelSend, rp);
        if (color == 0) color = Theme.getColor(Theme.key_dialogTextBlue, rp);
        if (color == 0) color = NebulaTheme.of(c).primary();
        return color | 0xff000000;
    }

    public static int onAccent(int accent) {
        return luminance(accent) > 0.62f ? 0xff111318 : 0xffffffff;
    }

    public static int cardFill(Context c, Theme.ResourcesProvider rp) {
        int bg = sheetBg(c, rp);
        int fg = onSurface(c, rp);
        return blend(bg, fg, isDark(c, rp) ? 0.065f : 0.045f);
    }

    public static int cardStrongFill(Context c, Theme.ResourcesProvider rp) {
        int bg = sheetBg(c, rp);
        int fg = onSurface(c, rp);
        return blend(bg, fg, isDark(c, rp) ? 0.11f : 0.08f);
    }

    public static int accentSurface(Context c, Theme.ResourcesProvider rp) {
        return blend(sheetBg(c, rp), accent(c, rp), isDark(c, rp) ? 0.18f : 0.12f);
    }

    public static int hairline(Context c, Theme.ResourcesProvider rp) {
        return tint(onSurface(c, rp), isDark(c, rp) ? 0.09f : 0.07f);
    }

    public static GradientDrawable shape(int color, float radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color); shape.setCornerRadius(dp(radius)); return shape;
    }

    public static GradientDrawable strokedShape(int color, int stroke, float radius) {
        GradientDrawable shape = shape(color, radius);
        shape.setStroke(Math.max(1, dp(0.6f)), stroke);
        return shape;
    }

    public static GradientDrawable cardDrawable(Context c, Theme.ResourcesProvider rp, float radius) {
        return strokedShape(cardFill(c, rp), hairline(c, rp), radius);
    }

    public static View dragHandle(Context c, Theme.ResourcesProvider rp) {
        View handle = new View(c);
        handle.setBackground(shape(tint(onSurface(c, rp), isDark(c, rp) ? 0.24f : 0.18f), 2));
        return handle;
    }

    public static void addDragHandle(LinearLayout parent, Theme.ResourcesProvider rp, int bottomDp) {
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(dp(36), dp(4));
        hp.gravity = Gravity.CENTER_HORIZONTAL;
        hp.bottomMargin = dp(bottomDp);
        parent.addView(dragHandle(parent.getContext(), rp), hp);
    }

    public static LinearLayout column(Context context, boolean compact) {
        return column(context, compact, null);
    }

    public static LinearLayout column(Context context, boolean compact, Theme.ResourcesProvider rp) {
        LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(dp(compact ? 14 : 16), dp(compact ? 12 : 8), dp(compact ? 14 : 16), dp(compact ? 12 : 16));
        if (compact) {
            column.setBackground(strokedShape(sheetBg(context, rp), hairline(context, rp), 24));
        } else {
            column.setBackgroundColor(Color.TRANSPARENT);
        }
        return column;
    }

    public static LinearLayout header(Context c, int kind, String title, String subtitle, Runnable close) {
        return header(c, kind, title, subtitle, close, null);
    }

    public static LinearLayout header(Context c, int kind, String title, String subtitle, Runnable close, Theme.ResourcesProvider rp) {
        LinearLayout row = new LinearLayout(c); row.setGravity(Gravity.CENTER_VERTICAL);
        Glyph glyph = new Glyph(c, kind, rp);
        row.addView(glyph, new LinearLayout.LayoutParams(dp(42), dp(42)));
        LinearLayout labels = new LinearLayout(c); labels.setOrientation(LinearLayout.VERTICAL);
        TextView heading = new TextView(c); heading.setText(title); heading.setTextSize(19);
        heading.setTextColor(onSurface(c, rp)); heading.setTypeface(AndroidUtilities.bold());
        heading.setIncludeFontPadding(false); heading.setMaxLines(2);
        if (Build.VERSION.SDK_INT >= 28) heading.setAccessibilityHeading(true);
        labels.addView(heading, new LinearLayout.LayoutParams(-1, -2));
        if (subtitle != null && !subtitle.isEmpty()) {
            TextView detail = caption(c, subtitle, rp); detail.setTextSize(13); detail.setPadding(0, dp(4), 0, 0);
            labels.addView(detail, new LinearLayout.LayoutParams(-1, -2));
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1); lp.leftMargin = dp(12);
        row.addView(labels, lp);
        if (close != null) {
            TextView dismiss = new TextView(c);
            dismiss.setText("×"); dismiss.setTextSize(22); dismiss.setGravity(Gravity.CENTER);
            dismiss.setIncludeFontPadding(false); dismiss.setPadding(0, 0, 0, dp(1));
            int fg = onSurface(c, rp);
            dismiss.setTextColor(tint(fg, 0.85f));
            dismiss.setFocusable(true);
            dismiss.setContentDescription(NebulaText.text("Закрыть", "Close"));
            dismiss.setBackground(new RippleDrawable(ColorStateList.valueOf(tint(fg, 0.14f)),
                    strokedShape(cardStrongFill(c, rp), hairline(c, rp), 18), shape(0xffffffff, 18)));
            dismiss.setOnClickListener(v -> close.run());
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(dp(34), dp(34));
            cp.leftMargin = dp(8);
            row.addView(dismiss, cp);
        }
        return row;
    }

    public static TextView caption(Context c, String value) {
        return caption(c, value, null);
    }

    public static TextView caption(Context c, String value, Theme.ResourcesProvider rp) {
        TextView text = new TextView(c); text.setText(value); text.setTextSize(13);
        text.setTextColor(muted(c, rp)); text.setIncludeFontPadding(false);
        text.setLineSpacing(dp(2), 1f); return text;
    }

    public static TextView provider(Context c, String value, Runnable click) {
        return provider(c, value, click, null);
    }

    public static TextView provider(Context c, String value, Runnable click, Theme.ResourcesProvider rp) {
        TextView text = button(c, value, false, v -> click.run(), rp);
        text.setTextSize(13); text.setTypeface(AndroidUtilities.bold());
        text.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        text.setMinHeight(dp(38)); text.setSingleLine(true);
        text.setEllipsize(android.text.TextUtils.TruncateAt.END);
        text.setContentDescription(NebulaText.text("Сервис: ", "Service: ") + value);
        return text;
    }

    public static TextView button(Context c, String value, boolean primary, View.OnClickListener click) {
        return button(c, value, primary, click, null);
    }

    public static TextView button(Context c, String value, boolean primary, View.OnClickListener click, Theme.ResourcesProvider rp) {
        TextView text = new TextView(c); styleButton(text, primary, rp);
        text.setText(value); text.setOnClickListener(click); return text;
    }

    public static void styleButton(TextView button, boolean primary) {
        styleButton(button, primary, null);
    }

    public static void styleButton(TextView button, boolean primary, Theme.ResourcesProvider rp) {
        Context c = button.getContext();
        int acc = accent(c, rp);
        int onAcc = onAccent(acc);
        int fill = primary ? acc : accentSurface(c, rp);
        int radius = primary ? 25 : 22;
        button.setTextSize(primary ? 15 : 14); button.setTypeface(AndroidUtilities.bold());
        button.setIncludeFontPadding(false); button.setGravity(Gravity.CENTER);
        button.setPadding(dp(16), dp(10), dp(16), dp(10)); button.setMinHeight(dp(primary ? 48 : 42));
        button.setTextColor(primary ? onAcc : acc);
        button.setFocusable(true);
        button.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, android.view.accessibility.AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info); info.setClassName("android.widget.Button");
            }
        });
        GradientDrawable bg = primary ? shape(fill, radius) : strokedShape(fill, tint(acc, isDark(c, rp) ? 0.22f : 0.16f), radius);
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(tint(primary ? onAcc : acc, .16f)),
                bg, shape(0xffffffff, radius)));
    }

    public static void enabled(View view, boolean enabled) {
        view.setEnabled(enabled); view.setAlpha(enabled ? 1f : .42f);
    }

    public static EditText editor(Context c, String hint, int minimumLines) {
        return editor(c, hint, minimumLines, null);
    }

    public static EditText editor(Context c, String hint, int minimumLines, Theme.ResourcesProvider rp) {
        EditText editor = NebulaFormUi.field(c, hint, minimumLines, 50000);
        editor.setSingleLine(false); editor.setMinLines(minimumLines); editor.setMaxLines(6);
        editor.setIncludeFontPadding(false); editor.setGravity(Gravity.TOP | Gravity.START);
        editor.setTextSize(16); editor.setLineSpacing(dp(3), 1f);
        editor.setTextColor(onSurface(c, rp)); editor.setHintTextColor(muted(c, rp));
        editor.setPadding(dp(14), dp(14), dp(14), dp(14));
        editor.setBackground(cardDrawable(c, rp, 18)); return editor;
    }

    public static FrameLayout card(Context c, View child) {
        return card(c, child, null);
    }

    public static FrameLayout card(Context c, View child, Theme.ResourcesProvider rp) {
        FrameLayout card = new FrameLayout(c); card.setPadding(dp(14), dp(12), dp(14), dp(12));
        card.setBackground(cardDrawable(c, rp, 18));
        card.addView(child, new FrameLayout.LayoutParams(-1, -2)); return card;
    }

    public static ScrollView scroll(Context c, View content) {
        ScrollView scroll = new ScrollView(c); scroll.setFillViewport(false);
        scroll.setClipToPadding(false); scroll.setVerticalScrollBarEnabled(false);
        scroll.setBackgroundColor(Color.TRANSPARENT);
        scroll.addView(content, new ScrollView.LayoutParams(-1, -2)); return scroll;
    }

    public static void add(LinearLayout parent, View child, int top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(top); parent.addView(child, lp);
    }

    public static LinearLayout actions(Context c, View... actions) {
        LinearLayout row = new LinearLayout(c); row.setGravity(Gravity.CENTER_VERTICAL);
        for (int i = 0; i < actions.length; i++) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
            if (i > 0) lp.leftMargin = dp(8); row.addView(actions[i], lp);
        }
        return row;
    }

    /** Small deliberate line artwork: speech, Nebula sparkle and voice waves. */
    public static final class Glyph extends View {
        private final int kind; private final Theme.ResourcesProvider resources;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path(); private final RectF rect = new RectF();
        private boolean busy; private ValueAnimator animator; private float phase;
        public Glyph(Context c, int kind) { this(c, kind, null); }
        public Glyph(Context c, int kind, Theme.ResourcesProvider rp) {
            super(c); this.kind = kind; this.resources = rp;
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            paint.setStrokeCap(Paint.Cap.ROUND); paint.setStrokeJoin(Paint.Join.ROUND);
        }
        public void setBusy(boolean value) { busy = value; updateAnimation(); invalidate(); }
        private void updateAnimation() {
            boolean run = busy && isAttachedToWindow() && isShown() && getWindowVisibility() == VISIBLE
                    && !NebulaGlass.reduced() && (Build.VERSION.SDK_INT < 26 || ValueAnimator.areAnimatorsEnabled());
            if (run && animator == null) {
                animator = ValueAnimator.ofFloat(0, 1); animator.setDuration(1500);
                animator.setRepeatCount(ValueAnimator.INFINITE); animator.setInterpolator(new LinearInterpolator());
                animator.addUpdateListener(a -> { phase = (float) a.getAnimatedValue(); invalidate(); }); animator.start();
            } else if (!run && animator != null) { animator.cancel(); animator = null; phase = 0; }
        }
        @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); updateAnimation(); }
        @Override protected void onDetachedFromWindow() { if (animator != null) { animator.cancel(); animator = null; } super.onDetachedFromWindow(); }
        @Override protected void onWindowVisibilityChanged(int visibility) { super.onWindowVisibilityChanged(visibility); updateAnimation(); }
        @Override protected void onVisibilityChanged(View changed, int visibility) { super.onVisibilityChanged(changed, visibility); updateAnimation(); }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            Context c = getContext();
            int acc = accent(c, resources);
            float size = Math.min(getWidth(), getHeight()); if (size <= 0) return;
            canvas.save(); canvas.translate(getWidth()/2f, getHeight()/2f); canvas.scale(size/64f, size/64f);
            paint.setStyle(Paint.Style.FILL); paint.setColor(accentSurface(c, resources));
            rect.set(-31, -31, 31, 31); canvas.drawRoundRect(rect, 20, 20, paint);
            paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(1.4f); paint.setColor(tint(acc, isDark(c, resources) ? .24f : .16f));
            canvas.drawRoundRect(rect, 20, 20, paint);
            paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(2.2f); paint.setColor(acc);
            if (kind == CAMERA) {
                rect.set(-18, -11, 18, 15); canvas.drawRoundRect(rect, 7, 7, paint);
                path.reset(); path.moveTo(-10, -11); path.lineTo(-6, -17); path.lineTo(6, -17); path.lineTo(10, -11); canvas.drawPath(path, paint);
                canvas.drawCircle(0, 2, 8, paint); canvas.drawCircle(12, -5, 1, paint);
            } else if (kind == CHAT) {
                path.reset(); path.moveTo(-17,-13); path.cubicTo(-17,-18,16,-18,17,-13);
                path.lineTo(17,7); path.quadTo(17,12,12,12); path.lineTo(-6,12);
                path.lineTo(-16,19); path.lineTo(-13,11); path.quadTo(-18,10,-17,5); path.close(); canvas.drawPath(path,paint);
                canvas.drawLine(-9,-4,8,-4,paint); canvas.drawLine(-9,3,3,3,paint);
            } else if (kind == SPEECH) {
                path.reset(); path.moveTo(-16,-5); path.lineTo(-9,-5); path.lineTo(0,-13); path.lineTo(0,13);
                path.lineTo(-9,5); path.lineTo(-16,5); path.close(); canvas.drawPath(path,paint);
                rect.set(-2,-11,18,11); canvas.drawArc(rect,-65,130,false,paint);
                rect.set(-3,-17,28,17); canvas.drawArc(rect,-55,110,false,paint);
            } else {
                rect.set(-6,-17,6,4); canvas.drawRoundRect(rect,6,6,paint);
                path.reset(); path.moveTo(-12,-3); path.cubicTo(-13,15,13,15,12,-3); canvas.drawPath(path,paint);
                canvas.drawLine(0,12,0,20,paint); canvas.drawLine(-6,20,6,20,paint);
                for (int i=0;i<3;i++) {
                    float height = 3+i*2 + (busy ? 2*(float)Math.sin(phase*Math.PI*2+i) : 0);
                    canvas.drawLine(-23+i*3,-height,-23+i*3,height,paint);
                }
            }
            canvas.save(); canvas.translate(19,-18); if (busy) canvas.rotate(phase*360);
            path.reset(); path.moveTo(0,-5); path.lineTo(1.5f,-1.5f); path.lineTo(5,0); path.lineTo(1.5f,1.5f);
            path.lineTo(0,5); path.lineTo(-1.5f,1.5f); path.lineTo(-5,0); path.lineTo(-1.5f,-1.5f); path.close();
            paint.setStyle(Paint.Style.FILL); canvas.drawPath(path,paint); canvas.restore(); canvas.restore();
        }
    }
}
