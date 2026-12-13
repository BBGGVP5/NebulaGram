package app.nebulagram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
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
    private final Paint divider = new Paint();

    public NebulaRecentHeader(Context context) {
        super(context);
        setOrientation(HORIZONTAL);
        setBaselineAligned(false);
        setGravity(Gravity.CENTER_VERTICAL);
        setLayoutDirection(LAYOUT_DIRECTION_LTR);
        setMinimumHeight(dp(48));
        setWillNotDraw(false);

        title = new TextView(context);
        title.setTypeface(AndroidUtilities.bold());
        ViewCompat.setAccessibilityHeading(title, true);
        addView(title, new LayoutParams(0, LayoutParams.MATCH_PARENT, 1f));

        clear = new TextView(context) {
            @Override
            public CharSequence getAccessibilityClassName() {
                return Button.class.getName();
            }
        };
        clear.setPadding(dp(8), 0, dp(8), 0);
        clear.setMinWidth(dp(48));
        clear.setMinHeight(dp(48));
        clear.setFocusable(true);
        addView(clear, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT));

        for (TextView label : new TextView[] { title, clear }) {
            label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            label.setIncludeFontPadding(false);
            label.setSingleLine(true);
            label.setEllipsize(TextUtils.TruncateAt.END);
        }
        updateColors();
    }

    public void bind(boolean filtered, OnClickListener onClear) {
        // Telegram disables platform RTL in its manifest. Mirror the controls explicitly.
        boolean rtl = LocaleController.isRTL;
        setPadding(dp(rtl ? 8 : 16), 0, dp(rtl ? 16 : 8), 0);
        title.setGravity((rtl ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL);
        clear.setGravity((rtl ? Gravity.LEFT : Gravity.RIGHT) | Gravity.CENTER_VERTICAL);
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
        clear.setBackground(Theme.createSimpleSelectorRoundRectDrawable(dp(12), 0, Theme.multAlpha(accent, .12f)));
        divider.setColor(Theme.multAlpha(foreground, .10f));
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        // The title takes the remaining space. Never let a long action cover it.
        int cap = Math.max(dp(48), MeasureSpec.getSize(widthMeasureSpec) / 2);
        if (clear.getMaxWidth() != cap) clear.setMaxWidth(cap);
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.drawRect(dp(16), 0, getWidth() - dp(16), 1, divider);
    }
}
