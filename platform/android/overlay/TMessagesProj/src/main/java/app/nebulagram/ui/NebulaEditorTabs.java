package app.nebulagram.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.Theme;

/** One moving selection surface, shared by touch and accessibility selection. */
final class NebulaEditorTabs extends LinearLayout {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF bounds = new RectF();
    private final int activeFill, activeStroke, accentColor, inactiveIcon, inactiveText;
    private float position;
    private int selected;
    private ValueAnimator motion;

    NebulaEditorTabs(Context context, String[] names, int[] icons, int initial, java.util.function.IntConsumer choose) {
        this(context, names, icons, initial, null, choose);
    }

    NebulaEditorTabs(Context context, String[] names, int[] icons, int initial,
                     Theme.ResourcesProvider rp, java.util.function.IntConsumer choose) {
        super(context);
        setWillNotDraw(false);
        setPadding(dp(4), dp(4), dp(4), dp(4));
        accentColor = NebulaAiPanelUi.accent(context, rp);
        activeFill = NebulaAiPanelUi.accentSurface(context, rp);
        activeStroke = NebulaAiPanelUi.tint(accentColor, NebulaAiPanelUi.isDark(context, rp) ? .26f : .18f);
        inactiveIcon = NebulaAiPanelUi.muted(context, rp);
        inactiveText = NebulaAiPanelUi.onSurface(context, rp);
        setBackground(NebulaAiPanelUi.cardDrawable(context, rp, 24));
        position = selected = initial;
        for (int i = 0; i < names.length; i++) {
            final int index = i;
            LinearLayout tab = new LinearLayout(context);
            tab.setOrientation(VERTICAL); tab.setGravity(android.view.Gravity.CENTER);
            tab.setPadding(dp(4), dp(8), dp(4), dp(8));
            ImageView icon = new ImageView(context); icon.setImageResource(icons[i]);
            tab.addView(icon, new LayoutParams(dp(20), dp(20)));
            TextView label = new TextView(context); label.setText(names[i]); label.setTextSize(12);
            label.setTypeface(AndroidUtilities.bold());
            label.setGravity(android.view.Gravity.CENTER);
            label.setPadding(0, dp(4), 0, 0); tab.addView(label);
            tab.setFocusable(true); tab.setContentDescription(names[i]); tab.setSelected(i == initial);
            tab.setOnClickListener(v -> { if (selected != index) { select(index); choose.accept(index); } });
            addView(tab, new LayoutParams(0, -2, 1));
        }
        updateTabColors();
    }

    private void updateTabColors() {
        for (int i = 0; i < getChildCount(); i++) {
            LinearLayout tab = (LinearLayout) getChildAt(i);
            boolean active = i == selected;
            ((ImageView) tab.getChildAt(0)).setColorFilter(active ? accentColor : inactiveIcon);
            ((TextView) tab.getChildAt(1)).setTextColor(active ? accentColor : inactiveText);
        }
    }

    private void select(int index) {
        selected = index;
        for (int i = 0; i < getChildCount(); i++) getChildAt(i).setSelected(i == index);
        updateTabColors();
        if (motion != null) motion.cancel();
        if (!NebulaMenuStyle.animated()) { position = index; invalidate(); return; }
        motion = ValueAnimator.ofFloat(position, index); motion.setDuration(230);
        motion.setInterpolator(org.telegram.ui.Components.CubicBezierInterpolator.EASE_OUT_QUINT);
        motion.addUpdateListener(a -> { position = (float) a.getAnimatedValue(); invalidate(); });
        motion.start();
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float width = (getWidth() - getPaddingLeft() - getPaddingRight()) / (float) getChildCount();
        float visual = getLayoutDirection() == LAYOUT_DIRECTION_RTL ? getChildCount() - 1 - position : position;
        float left = getPaddingLeft() + width * visual;
        bounds.set(left, getPaddingTop(), left + width, getHeight() - getPaddingBottom());
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(activeFill); canvas.drawRoundRect(bounds, dp(20), dp(20), paint);
        paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(AndroidUtilities.dpf2(.7f));
        paint.setColor(activeStroke); bounds.inset(1, 1); canvas.drawRoundRect(bounds, dp(20), dp(20), paint);
        paint.setStyle(Paint.Style.FILL);
    }

    @Override protected void onDetachedFromWindow() {
        if (motion != null) motion.cancel();
        position = selected;
        super.onDetachedFromWindow();
    }

    private static int dp(int value) { return AndroidUtilities.dp(value); }
}
