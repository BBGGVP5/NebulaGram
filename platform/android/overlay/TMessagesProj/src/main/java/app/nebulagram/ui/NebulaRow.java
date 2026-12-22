package app.nebulagram.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.PorterDuff;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.Emoji;
import org.telegram.messenger.R;

/**
 * A settings row with a themed outline glyph, an optional subtitle,
 * and a trailing value, chevron or switch.
 *
 * <p>The rows are built from the schema the Go core returns, so this class
 * knows nothing about individual settings — only how a row looks.
 */
public class NebulaRow extends FrameLayout {
    // Additional rows must not shift existing tg://settings/nebula links.
    int settingsLinkIndex = -1;

    /** Trailing element. */
    public static final int TRAIL_NONE = 0;
    public static final int TRAIL_CHEVRON = 1;
    public static final int TRAIL_SWITCH = 2;

    private final NebulaTheme theme;
    private final TextView title;
    private TextView fontSample;
    private final TextView subtitle;
    private final ImageView icon;
    private final LinearLayout text;
    private TextView emojiIcon;
    private NebulaAnimatedEmoji animatedEmoji;
    private android.widget.RadioButton radio;
    private TextView badge;
    private boolean valueMode;
    private boolean compactRow;
    private boolean artworkLeading;
    private int customText, customMuted, customAccent;
    private ImageView chevronView;
    private NebulaSwitch toggle;
    private NebulaPressGlass pressGlass;
    private Drawable selectionSurface;
    private float pressX = -1f, pressY = -1f;

    private View.OnLongClickListener featureLongClick, settingsLinkLongClick;
    @Override public void setOnLongClickListener(View.OnLongClickListener listener) {
        featureLongClick = listener;
        super.setOnLongClickListener(listener != null ? listener : settingsLinkLongClick);
    }
    public void bindSettingsLinkLongClick(View.OnLongClickListener listener) {
        settingsLinkLongClick = listener;
        super.setOnLongClickListener(featureLongClick != null ? featureLongClick : listener);
    }

    public NebulaRow(@NonNull Context context) {
        super(context);
        theme = NebulaTheme.of(context);

        setFeedback(theme.primary());

        icon = new ImageView(context);
        icon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        icon.setColorFilter(theme.onSurfaceVariant(), PorterDuff.Mode.SRC_IN);
        icon.setBackground(null);
        icon.setPadding(AndroidUtilities.dp(4), AndroidUtilities.dp(4),
                AndroidUtilities.dp(4), AndroidUtilities.dp(4));
        // Контейнер значка нарисован ещё до того, как значок задан. Пока его
        // нет, показывать пустой скруглённый квадрат нечем оправдать: строка
        // без значка должна начинаться с текста, как в Material 3.
        icon.setVisibility(GONE);
        icon.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);

        LayoutParams iconParams = new LayoutParams(AndroidUtilities.dp(36), AndroidUtilities.dp(36));
        iconParams.gravity = Gravity.CENTER_VERTICAL | Gravity.START;
        addView(icon, iconParams);

        text = new LinearLayout(context);
        text.setOrientation(LinearLayout.VERTICAL);

        title = new TextView(context);
        title.setTextColor(theme.onSurface());
        title.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        text.addView(title, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        subtitle = new TextView(context);
        subtitle.setTextColor(theme.onSurfaceVariant());
        subtitle.setLineSpacing(AndroidUtilities.dp(1), 1f);
        subtitle.setPadding(0, AndroidUtilities.dp(2), 0, 0);
        subtitle.setVisibility(GONE);
        text.addView(subtitle, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LayoutParams textParams = new LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        textParams.gravity = Gravity.CENTER_VERTICAL;
        textParams.setMarginStart(0);
        textParams.setMarginEnd(AndroidUtilities.dp(28));
        addView(text, textParams);
        // Nested screens and runtime-created rows must use the hub scale too.
        settingsLandingSize();
    }

    /** Отступ текста под значок — только когда значок действительно есть. */
    private void indent(boolean leading) {
        indentDp(leading ? (compactRow ? 41 : 44) : 0);
    }

    private void indentDp(int dp) {
        LayoutParams params = (LayoutParams) text.getLayoutParams();
        params.setMarginStart(dp > 0 ? AndroidUtilities.dp(dp) : 0);
        text.setLayoutParams(params);
    }

    private View leadingArtwork() {
        if (icon != null && icon.getVisibility() == VISIBLE) return icon;
        if (emojiIcon != null && emojiIcon.getVisibility() == VISIBLE) return emojiIcon;
        return animatedEmoji;
    }

    private static Drawable feedbackShape(int color) {
        GradientDrawable shape = new GradientDrawable();
        shape.setCornerRadius(NebulaPressGlass.radiusPx());
        shape.setColor(color);
        return new InsetDrawable(shape, NebulaPressGlass.insetPx());
    }

    private void setFeedback(int accent) {
        // An unmasked foreground ripple paints the whole rectangular row on long press.
        setForeground(new RippleDrawable(ColorStateList.valueOf(NebulaTheme.stateLayer(accent, 0.10f)),
                null, feedbackShape(android.graphics.Color.WHITE)));
    }

    @Override public void drawableHotspotChanged(float x, float y) {
        super.drawableHotspotChanged(x, y);
        pressX = x;
        pressY = y;
    }

    @Override public void setPressed(boolean pressed) {
        boolean changed = pressed != isPressed();
        super.setPressed(pressed);
        if (!changed) return;
        NebulaIconMotion.pressed(leadingArtwork(), pressed);
        // Follow the row's real pressed state. Scroll gestures, nested switches, keyboard
        // navigation and accessibility keep their existing dispatch/click behaviour.
        if (pressed && isEnabled() && isClickable() && NebulaPressGlass.enabled()) {
            if (pressGlass == null) pressGlass = new NebulaPressGlass();
            pressGlass.press(pressX, pressY, getWidth(), getHeight(), theme.primary(),
                    theme.isDark(), android.os.SystemClock.uptimeMillis());
            invalidate();
        } else if (!pressed) {
            pressX = pressY = -1f;
            if (pressGlass != null) {
                pressGlass.release(android.os.SystemClock.uptimeMillis());
                invalidate();
            }
        }
    }

    @Override protected void dispatchDraw(android.graphics.Canvas canvas) {
        if (selectionSurface != null && isSelected()) {
            selectionSurface.setBounds(0, 0, getWidth(), getHeight());
            selectionSurface.draw(canvas);
        }
        if (pressGlass != null && pressGlass.draw(canvas, getWidth(), getHeight(), android.os.SystemClock.uptimeMillis())) {
            postInvalidateOnAnimation();
        }
        super.dispatchDraw(canvas);
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        pressGlass = null;
        pressX = pressY = -1f;
        NebulaIconMotion.reset(leadingArtwork());
    }

    /** Dividers align with the text, including rows without a leading tile. */
    public boolean hasLeadingIcon() {
        return fontSample != null || icon.getVisibility() == VISIBLE || (emojiIcon != null && emojiIcon.getVisibility() == VISIBLE)
                || (animatedEmoji != null && animatedEmoji.getVisibility() == VISIBLE);
    }

    /** Leading divider inset in dp matching the text start of this row. */
    public int dividerInsetDp() {
        return (compactRow ? 14 : 15) + (hasLeadingIcon() ? (compactRow ? 41 : 44) : 0);
    }

    private android.animation.ValueAnimator highlightAnimation;
    private android.graphics.drawable.Drawable normalForeground;
    public void highlight() {
        if (highlightAnimation != null) highlightAnimation.cancel();
        if (normalForeground == null) normalForeground = getForeground();
        Drawable glow = feedbackShape(theme.primary());
        setForeground(glow);
        highlightAnimation = android.animation.ValueAnimator.ofFloat(0f, 1f);
        highlightAnimation.setDuration(1400);
        highlightAnimation.addUpdateListener(a -> {
            float t = (float) a.getAnimatedValue();
            glow.setAlpha(Math.round(55 * Math.min(1f, t / .12f) * Math.min(1f, (1f-t) / .35f)));
        });
        highlightAnimation.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator a) { setForeground(normalForeground); }
        });
        highlightAnimation.start();
    }

    /**
     * Значок цветной плиткой — так выглядят разделы верхнего уровня.
     *
     * <p>Отличается от {@link #icon(int)} не только фоном: внутри плитки
     * значок белый, а снаружи — по цвету текста. Красить один и тот же значок
     * в два цвета по месту вызова значило бы разносить это знание по экранам.
     */
    public NebulaRow tile(int resource, int color) {
        icon(resource);
        if (resource == 0) return this;
        if (NebulaExpressive.enabled()) {
            NebulaExpressive.badge(icon,color);
            return this;
        }
        android.graphics.drawable.GradientDrawable background =
                new android.graphics.drawable.GradientDrawable();
        background.setCornerRadius(NebulaShape.radius(9));
        background.setColor(color);
        icon.setBackground(background);
        icon.setColorFilter(0xFFFFFFFF, PorterDuff.Mode.SRC_IN);
        icon.setPadding(AndroidUtilities.dp(6), AndroidUtilities.dp(6),
                AndroidUtilities.dp(6), AndroidUtilities.dp(6));
        return this;
    }

    /** Цвета плиток разделов, в порядке их появления на экране. */
    public static final int TILE_BLUE = 0xFF2F82EC, TILE_PURPLE = 0xFF8E5CF0,
            TILE_GREEN = 0xFF3CBF5E, TILE_INDIGO = 0xFF4E6BF5, TILE_ORANGE = 0xFFF0923C,
            TILE_TEAL = 0xFF17A6A6, TILE_GREY = 0xFF8A8F98, TILE_PINK = 0xFFE4588A;

    public NebulaRow icon(int resource) {
        artworkLeading = false;
        if (animatedEmoji != null) animatedEmoji.setVisibility(GONE);
        if (emojiIcon != null) {
            emojiIcon.setVisibility(GONE);
        }
        if (resource == 0) {
            icon.setVisibility(GONE);
            indent(false);
        } else {
            LayoutParams ip = (LayoutParams) icon.getLayoutParams();
            int size = AndroidUtilities.dp(compactRow ? 29 : 36);
            if (ip.width != size || ip.height != size) {
                ip.width = size;
                ip.height = size;
                icon.setLayoutParams(ip);
            }
            icon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            icon.setVisibility(VISIBLE);
            icon.setImageResource(NebulaSettingsIcons.resource(resource));
            icon.setColorFilter(theme.onSurfaceVariant(), PorterDuff.Mode.SRC_IN);
            icon.setBackground(null);
            NebulaSettingsStyle.styleRowIcon(icon, resource);
            indent(true);
        }
        return this;
    }

    private static int materialGlyph(int art) {
        if (art == R.drawable.nebula_set_general) return R.drawable.msg_settings;
        if (art == R.drawable.nebula_set_appearance) return R.drawable.msg_palette;
        if (art == R.drawable.nebula_set_chats) return R.drawable.nebula_settings_chat;
        if (art == R.drawable.nebula_set_navigation) return R.drawable.nebula_settings_navigation;
        if (art == R.drawable.nebula_set_ai) return R.drawable.nebula_settings_ai;
        if (art == R.drawable.nebula_set_about) return R.drawable.msg_info;
        if (art == R.drawable.nebula_set_channel) return R.drawable.msg_channel;
        if (art == R.drawable.nebula_set_accounts) return R.drawable.msg_contacts;
        if (art == R.drawable.nebula_set_link) return R.drawable.nebula_link_shield;
        if (art == R.drawable.nebula_set_bots) return R.drawable.msg_bots;
        if (art == R.drawable.nebula_set_stories) return R.drawable.msg_recent;
        return 0;
    }

    /** Preserve the original colors of Nebula's bundled artwork. */
    public NebulaRow artwork(int resource) {
        if (NebulaExpressive.enabled()) {
            int glyph = materialGlyph(resource);
            if (glyph != 0) return icon(glyph);
        }
        if (animatedEmoji != null) animatedEmoji.setVisibility(GONE);
        if (emojiIcon != null) emojiIcon.setVisibility(GONE);
        if (resource == 0) {
            artworkLeading = false;
            icon.setVisibility(GONE);
            indent(false);
            return this;
        }
        artworkLeading = true;
        LayoutParams ip = (LayoutParams) icon.getLayoutParams();
        int size = AndroidUtilities.dp(compactRow ? 29 : 36);
        if (ip.width != size || ip.height != size) {
            ip.width = size;
            ip.height = size;
            icon.setLayoutParams(ip);
        }
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        icon.setVisibility(VISIBLE);
        icon.setImageResource(resource);
        icon.clearColorFilter();
        icon.setBackground(null);
        icon.setPadding(0, 0, 0, 0);
        indent(true);
        return this;
    }

    /** Country emoji keeps its colours instead of inheriting the icon tint. */
    public NebulaRow emojiIcon(String flag) {
        if (animatedEmoji != null) animatedEmoji.setVisibility(GONE);
        if (flag == null || flag.isEmpty()) {
            return this;
        }
        icon.setVisibility(GONE);
        if (emojiIcon == null) {
            emojiIcon = new TextView(getContext());
            emojiIcon.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 25);
            // EmojiSpan inherits TextPaint alpha. Android's default secondary
            // text color is translucent, which made otherwise untinted flags dim.
            emojiIcon.setTextColor(0xFFFFFFFF);
            emojiIcon.setGravity(Gravity.CENTER);
            emojiIcon.setIncludeFontPadding(false);
            emojiIcon.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            emojiIcon.setBackground(null);
            LayoutParams params = new LayoutParams(AndroidUtilities.dp(32), AndroidUtilities.dp(32));
            params.gravity = Gravity.CENTER_VERTICAL | Gravity.START;
            addView(emojiIcon, params);
        }
        emojiIcon.setVisibility(VISIBLE);
        emojiIcon.setText(flag);
        indent(true);
        return this;
    }

    public NebulaRow animatedEmoji(int account, String emoji) {
        icon.setVisibility(GONE);
        if (emojiIcon != null) emojiIcon.setVisibility(GONE);
        if (animatedEmoji == null) {
            animatedEmoji = new NebulaAnimatedEmoji(getContext(), account, emoji, 32);
            LayoutParams params = new LayoutParams(AndroidUtilities.dp(32), AndroidUtilities.dp(32));
            params.gravity = Gravity.CENTER_VERTICAL | Gravity.START; addView(animatedEmoji, params);
        } else animatedEmoji.setEmoji(emoji);
        animatedEmoji.setVisibility(VISIBLE); indent(true); return this;
    }

    NebulaRow fontSample(android.graphics.Typeface face) {
        if (fontSample == null) {
            fontSample = new TextView(getContext());
            fontSample.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            fontSample.setText("Aa");
            fontSample.setTextSize(17);
            fontSample.setTextColor(theme.onSurface());
            fontSample.setGravity(Gravity.CENTER);
            GradientDrawable tile = new GradientDrawable();
            tile.setColor(NebulaTheme.stateLayer(theme.onSurface(), .065f));
            tile.setCornerRadius(AndroidUtilities.dp(12));
            fontSample.setBackground(tile);
            int side = AndroidUtilities.dp(36);
            addView(fontSample, new LayoutParams(side, side, Gravity.CENTER_VERTICAL | Gravity.START));
            indent(true);
        }
        fontSample.setTypeface(face);
        title.setTypeface(face);
        return this;
    }

    /** The row owns interaction and accessibility; its radio is a visual indicator. */
    public NebulaRow radio(boolean selected) {
        if (radio == null) {
            radio = new android.widget.RadioButton(getContext());
            radio.setClickable(false); radio.setFocusable(false); radio.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            radio.setButtonTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{theme.primary(),theme.onSurfaceVariant()}));
            LayoutParams params = new LayoutParams(AndroidUtilities.dp(32), AndroidUtilities.dp(32));
            params.gravity = Gravity.CENTER_VERTICAL | Gravity.END; addView(radio, params);
        }
        radio.setChecked(selected); setSelected(selected); return this;
    }

    /** A compact value at the end, with space reserved from its measured width. */
    public NebulaRow badge(CharSequence value, int color) {
        if (badge == null) {
            badge = new TextView(getContext());
            badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            badge.setTypeface(AndroidUtilities.bold());
            badge.setSingleLine();
            badge.setEllipsize(android.text.TextUtils.TruncateAt.END);
            badge.setGravity(Gravity.CENTER);
            badge.setPadding(AndroidUtilities.dp(9), AndroidUtilities.dp(5),
                    AndroidUtilities.dp(9), AndroidUtilities.dp(5));
            LayoutParams params = new LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            params.gravity = Gravity.CENTER_VERTICAL | Gravity.END;
            addView(badge, params);
        }
        badge.setText(value);
        badge.setTextColor(color);
        GradientDrawable background = new GradientDrawable();
        background.setCornerRadius(AndroidUtilities.dp(10));
        background.setColor(NebulaTheme.stateLayer(color, 0.14f));
        badge.setBackground(background);
        return this;
    }

    public NebulaRow selection(boolean selected) {
        setSelected(selected);
        // Draw selection beneath the labels instead of overwriting the card background.
        if (selected && selectionSurface == null) {
            selectionSurface = feedbackShape(NebulaTheme.stateLayer(theme.primary(), 0.18f));
        }
        invalidate();
        title.setTextColor(selected ? theme.primary() : theme.onSurface());
        return this;
    }

    /** Right-aligned selection value, as in the settings prototype. */
    public NebulaRow value(CharSequence value) {
        badge(value == null ? "" : value.toString(), theme.primary());
        valueMode = true;
        GradientDrawable pill = new GradientDrawable();
        pill.setCornerRadius(AndroidUtilities.dp(18));
        pill.setColor(NebulaTheme.stateLayer(theme.onSurface(), .085f));
        badge.setBackground(pill);
        badge.setTextColor(theme.onSurface());
        badge.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        badge.setPadding(AndroidUtilities.dp(10), AndroidUtilities.dp(6), AndroidUtilities.dp(10), AndroidUtilities.dp(6));
        badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        badge.setSingleLine(false);
        badge.setMaxLines(2);
        badge.setGravity(Gravity.CENTER);
        LayoutParams params = (LayoutParams) badge.getLayoutParams();
        params.setMarginEnd(AndroidUtilities.dp(21));
        badge.setLayoutParams(params);
        return this;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        if (badge != null) {
            badge.setMaxWidth(valueMode ? Math.min(AndroidUtilities.dp(156), MeasureSpec.getSize(widthMeasureSpec) * 2 / 5)
                    : Math.max(AndroidUtilities.dp(48), MeasureSpec.getSize(widthMeasureSpec) / 3));
            measureChildWithMargins(badge, widthMeasureSpec, 0, heightMeasureSpec, 0);
            LayoutParams params = (LayoutParams) text.getLayoutParams();
            params.setMarginEnd(badge.getMeasuredWidth() + AndroidUtilities.dp(valueMode ? 40 : 12));
            params.resolveLayoutDirection(getLayoutDirection());
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    }

    public String linkTitle() { return title.getText().toString(); }

    public NebulaRow title(CharSequence value) {
        title.setText(value);
        return this;
    }

    /** Keep names that may begin with RTL text aligned consistently in a left-to-right list. */
    public NebulaRow leftToRightText() {
        title.setTextDirection(View.TEXT_DIRECTION_LTR);
        subtitle.setTextDirection(View.TEXT_DIRECTION_LTR);
        title.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        subtitle.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        return this;
    }

    /** Consistent type and tap targets for Nebula settings, including nested pages. */
    private void updateRowHeight() {
        if (compactRow) setMinimumHeight(AndroidUtilities.dp(48));
        else setMinimumHeight(AndroidUtilities.dp(subtitle.getVisibility() == VISIBLE ? 66 : 60));
    }

    public NebulaRow settingsLandingSize() {
        compactRow = false;
        updateRowHeight();
        setPaddingRelative(AndroidUtilities.dp(15), AndroidUtilities.dp(10),
                AndroidUtilities.dp(15), AndroidUtilities.dp(10));
        LayoutParams size = (LayoutParams) icon.getLayoutParams();
        size.width = size.height = AndroidUtilities.dp(32);
        icon.setLayoutParams(size);
        indent(hasLeadingIcon());
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        return this;
    }

    public NebulaRow compact() {
        compactRow = true;
        updateRowHeight();
        setPaddingRelative(AndroidUtilities.dp(14), AndroidUtilities.dp(7), AndroidUtilities.dp(14), AndroidUtilities.dp(7));
        LayoutParams size = (LayoutParams) icon.getLayoutParams();
        size.width = size.height = AndroidUtilities.dp(29);
        icon.setLayoutParams(size);
        indent(hasLeadingIcon());
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        return this;
    }

    /**
     * The line under the title. In this schema a row's current value and its
     * explanation share that line: the value comes first and takes the accent
     * colour, so a screen can be read by scanning the coloured words.
     */
    public NebulaRow subtitle(CharSequence value, boolean isValue) {
        if (value == null || value.length() == 0) {
            subtitle.setVisibility(GONE);
            updateRowHeight();
            return this;
        }
        subtitle.setVisibility(VISIBLE);
        updateRowHeight();
        subtitle.setText(value);
        int accent = customAccent != 0 ? customAccent : theme.primary();
        int muted = customMuted != 0 ? customMuted : theme.onSurfaceVariant();
        subtitle.setTextColor(isValue ? accent : muted);
        return this;
    }

    /** Aligns row text, accent value and chevron to a sheet's ResourcesProvider palette. */
    public NebulaRow themeAccent(int textColor, int mutedColor, int accentColor) {
        customText = textColor;
        customMuted = mutedColor;
        customAccent = accentColor;
        title.setTextColor(textColor);
        if (subtitle.getVisibility() == VISIBLE) {
            subtitle.setTextColor(accentColor);
        }
        if (chevronView != null) {
            chevronView.setColorFilter(mutedColor, PorterDuff.Mode.SRC_IN);
        }
        setFeedback(accentColor);
        return this;
    }

    public NebulaRow connected(boolean connected) {
        int accent = connected ? theme.success() : theme.primary();
        title.setTextColor(connected ? accent : theme.onSurface());
        subtitle.setTextColor(connected ? accent : theme.onSurfaceVariant());
        if (connected) {
            NebulaSettingsStyle.tintRowIcon(icon, 0xFF34C759, 0xFF1E9B42);
        } else {
            NebulaSettingsStyle.tintRowIcon(icon, 0xFF5594FA, 0xFF3264E2);
        }
        return this;
    }

    public NebulaRow destructive() {
        int color = theme.isDark() ? 0xFFFF8585 : 0xFFC43838;
        title.setTextColor(color);
        NebulaSettingsStyle.tintRowIcon(icon, 0xFFEF5350, 0xFFC62828);
        return this;
    }

    public NebulaRow trailing(int kind) {
        if (kind == TRAIL_CHEVRON) {
            ImageView chevron = new ImageView(getContext());
            chevron.setImageResource(org.telegram.messenger.R.drawable.msg_arrowright);
            chevron.setColorFilter(customMuted != 0 ? customMuted : theme.onSurfaceVariant(), PorterDuff.Mode.SRC_IN);
            chevron.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            chevronView = chevron;
            LayoutParams params = new LayoutParams(AndroidUtilities.dp(20), AndroidUtilities.dp(20));
            params.gravity = Gravity.CENTER_VERTICAL | Gravity.END;
            addView(chevron, params);
        } else if (kind == TRAIL_SWITCH) {
            // The control owns the trailing slot; decorative leading emoji stay out of its text.
            icon.setVisibility(GONE);
            if (emojiIcon != null) emojiIcon.setVisibility(GONE);
            if (animatedEmoji != null) animatedEmoji.setVisibility(GONE);
            indent(false);
            // Переключатель шире стрелки: 52dp против 24dp. С прежним отступом
            // в 36dp текст заезжал под него на треть — отсюда обрезанные
            // подписи во всех наших списках. Считаем от его настоящей ширины.
            LayoutParams textParams = (LayoutParams) text.getLayoutParams();
            textParams.setMarginEnd(AndroidUtilities.dp(64));
            text.setLayoutParams(textParams);
            toggle = new NebulaSwitch(getContext());
            LayoutParams params = new LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            params.gravity = Gravity.CENTER_VERTICAL | Gravity.END;
            addView(toggle, params);
        }
        return this;
    }

    /** Цепочечный вариант setOnClickListener, чтобы строка собиралась в одно выражение. */
    public NebulaRow withClick(OnClickListener listener) {
        setOnClickListener(listener);
        return this;
    }

    /** Real track view for a settings-local transition; never used as a touch target. */
    View switchTrackView() { return toggle; }

    /** Sets the switch state without firing a listener. */
    public NebulaRow checked(boolean value) {
        if (toggle != null) {
            // Без анимации: строка только что создана, и переключатель должен
            // сразу стоять в нужном положении, а не переезжать на глазах.
            toggle.setChecked(value, false);
        }
        return this;
    }

    public boolean isChecked() {
        return toggle != null && toggle.isChecked();
    }

    /** Flips the switch, for a row whose whole surface is the control. */
    public boolean toggleChecked() {
        if (toggle == null) {
            return false;
        }
        toggle.setChecked(!toggle.isChecked());
        return toggle.isChecked();
    }


    /** A hairline divider drawn between rows inside one card. */
    public static View divider(Context context) {
        NebulaTheme theme = NebulaTheme.of(context);
        View line = new View(context);
        line.setBackgroundColor(NebulaTheme.stateLayer(theme.outline(), 0.16f));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, AndroidUtilities.dp(0.5f)));
        params.leftMargin = params.rightMargin = AndroidUtilities.dp(16);
        line.setLayoutParams(params);
        return line;
    }
}
