package app.nebulagram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.graphics.ColorUtils;
import androidx.core.view.ViewCompat;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.Theme;

/** The recent-chats heading belongs to the search list, not the gray section strip. */
public final class NebulaRecentHeader extends LinearLayout implements Theme.Colorable {
    private final TextView title;
    private final TextView clear;

    public NebulaRecentHeader(Context context) {
        super(context);
        setOrientation(HORIZONTAL);
        setBaselineAligned(false);
        setGravity(Gravity.CENTER_VERTICAL);
        setLayoutDirection(LAYOUT_DIRECTION_LTR);
        setMinimumHeight(dp(54));

        title = new TextView(context);
        title.setTypeface(AndroidUtilities.bold());
        ViewCompat.setAccessibilityHeading(title, true);
        addView(title, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        clear = new TextView(context) {
            @Override
            public CharSequence getAccessibilityClassName() {
                return Button.class.getName();
            }
        };
        clear.setMinWidth(dp(48));
        clear.setFocusable(true);
        addView(clear, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));

        for (TextView label : new TextView[] { title, clear }) {
            label.setIncludeFontPadding(false);
            label.setSingleLine(true);
            label.setEllipsize(TextUtils.TruncateAt.END);
        }
        // setSingleLine() changes TextView's minimum back to one line. Set the
        // physical hit target last; otherwise a 14sp action measures only ~31dp.
        clear.setMinHeight(dp(48));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        clear.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        clear.setTypeface(AndroidUtilities.bold());
        updateColors();
    }

    public void bind(boolean filtered, OnClickListener onClear) {
        // Telegram disables platform RTL in its manifest. Mirror the controls explicitly.
        boolean rtl = LocaleController.isRTL;
        setPadding(dp(16), 0, dp(16), 0);
        LayoutParams buttonParams = (LayoutParams) clear.getLayoutParams();
        buttonParams.leftMargin = rtl ? 0 : dp(16);
        buttonParams.rightMargin = rtl ? dp(16) : 0;
        clear.setLayoutParams(buttonParams);
        title.setGravity((rtl ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL);
        clear.setGravity(Gravity.CENTER);
        int actionIndex = rtl ? 0 : 1;
        if (indexOfChild(clear) != actionIndex) {
            removeView(clear);
            addView(clear, actionIndex);
        }
        title.setText(LocaleController.getString(R.string.Recent));
        clear.setText(LocaleController.getString(filtered ? R.string.Clear : R.string.ClearButton));
        clear.setContentDescription(LocaleController.getString(filtered ?
                R.string.ClearSearchAlertPartialTitle : R.string.ClearSearchAlertTitle));
        clear.setOnClickListener(onClear);
    }

    @Override
    public void updateColors() {
        int surface = Theme.getColor(Theme.key_windowBackgroundWhite);
        int foreground = Theme.getColor(Theme.key_windowBackgroundWhiteBlackText);
        int accent = Theme.getColor(Theme.key_windowBackgroundWhiteBlueText);
        // Keep the theme's hue, but darken pale accents on light backgrounds (and vice versa).
        int opaque = ColorUtils.setAlphaComponent(surface, 255);
        for (int step = 0; step < 4 && ColorUtils.calculateContrast(accent, opaque) < 4.5; step++) {
            accent = ColorUtils.blendARGB(accent, foreground, .24f);
        }
        if (ColorUtils.calculateContrast(accent, opaque) < 4.5) accent = foreground;
        setBackgroundColor(surface);
        title.setTextColor(foreground);
        clear.setTextColor(accent);
        // Plain text at rest. Keep the 48dp target and a distinct non-touch focus state.
        StateListDrawable feedback = new StateListDrawable();
        feedback.addState(new int[]{android.R.attr.state_pressed}, clearFill(ColorUtils.blendARGB(opaque, accent, .22f)));
        feedback.addState(new int[]{android.R.attr.state_focused}, clearFill(ColorUtils.blendARGB(opaque, accent, .18f)));
        feedback.addState(new int[]{android.R.attr.state_hovered}, clearFill(ColorUtils.blendARGB(opaque, accent, .12f)));
        feedback.addState(new int[0], clearFill(Color.TRANSPARENT));
        clear.setBackground(new InsetDrawable(feedback, 0, dp(7), 0, dp(7)));
        clear.setPadding(dp(12), dp(7), dp(12), dp(7));
        invalidate();
    }

    private static GradientDrawable clearFill(int color) {
        GradientDrawable shape = new GradientDrawable();
        shape.setCornerRadius(dp(18));
        shape.setColor(color);
        return shape;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        // The title takes the remaining space. Never let a long action cover it.
        int cap = Math.max(dp(48), MeasureSpec.getSize(widthMeasureSpec) / 2 - dp(16));
        if (clear.getMaxWidth() != cap) clear.setMaxWidth(cap);
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    }

}
