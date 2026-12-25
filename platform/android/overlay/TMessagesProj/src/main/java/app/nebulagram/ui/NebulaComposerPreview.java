package app.nebulagram.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.PorterDuff;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.ChatActivityEnterViewAnimatedIconView;
import org.telegram.ui.Components.blur3.BlurredBackgroundDrawableViewFactory;
import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;
import org.telegram.ui.Components.blur3.drawable.color.BlurredBackgroundColorProviderThemed;
import org.telegram.utils.glass.source.GlassSourceColor;

/** The real composer's resources and dimensions, without chat/keyboard side effects. */
public final class NebulaComposerPreview extends FrameLayout {
    private final ImageView attachment, microphone, formatting;
    private boolean showFormatting;
    private final ChatActivityEnterViewAnimatedIconView emoji;
    private final TextView hint;
    private final org.telegram.ui.Components.BackupImageView sender;
    private final BlurredBackgroundDrawable[] surfaces = new BlurredBackgroundDrawable[3];
    private boolean separate;
    private final NebulaIosSend pill = new NebulaIosSend();
    private final android.graphics.drawable.Drawable plane;
    private boolean ios, typing;
    private int accent;
    private float progress;
    private android.animation.ValueAnimator morph;
    private boolean fieldSurface = true;
    private boolean showSender;
    private int fieldLeft, fieldRight, top;

    public NebulaComposerPreview(Context context) {
        super(context);
        setWillNotDraw(false);
        plane = context.getResources().getDrawable(R.drawable.send_plane_24).mutate();
        plane.setColorFilter(android.graphics.Color.WHITE, PorterDuff.Mode.SRC_IN);
        attachment = icon(context, R.drawable.msg_input_attach2);
        microphone = icon(context, R.drawable.input_mic);
        emoji = new ChatActivityEnterViewAnimatedIconView(context);
        emoji.setState(ChatActivityEnterViewAnimatedIconView.State.SMILE, false);
        int inset = AndroidUtilities.dp(7.5f);
        emoji.setPadding(inset, inset, inset, inset);
        addView(emoji);
        formatting = icon(context, R.drawable.nebula_format_aa);
        hint = new TextView(context);
        hint.setText(LocaleController.getString(R.string.TypeMessage));
        hint.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 18);
        hint.setGravity(Gravity.CENTER_VERTICAL);
        hint.setIncludeFontPadding(false);
        hint.setSingleLine();
        hint.setEllipsize(TextUtils.TruncateAt.END);
        addView(hint);
        sender = new org.telegram.ui.Components.BackupImageView(context);
        sender.setRoundRadius(AndroidUtilities.dp(16));
        org.telegram.tgnet.TLRPC.User self = org.telegram.messenger.UserConfig.getInstance(
                org.telegram.messenger.UserConfig.selectedAccount).getCurrentUser();
        if (self != null) sender.setForUserOrChat(self, new org.telegram.ui.Components.AvatarDrawable(self));
        addView(sender);

        GlassSourceColor source = new GlassSourceColor();
        source.setColor(NebulaTheme.of(context).surface());
        BlurredBackgroundDrawableViewFactory factory = new BlurredBackgroundDrawableViewFactory(source);
        BlurredBackgroundColorProviderThemed colors =
                new BlurredBackgroundColorProviderThemed(null, Theme.key_chat_messagePanelBackground);
        for (int i = 0; i < surfaces.length; i++) {
            surfaces[i] = factory.create(this, colors);
            surfaces[i].setRadius(AndroidUtilities.dp(22));
            surfaces[i].setPadding(AndroidUtilities.dp(7));
            if (i == 1) surfaces[i].setNebulaInputSurface();
        }
        setOnClickListener(v -> {
            if (!ios) return;
            typing = !typing;
            updateLabel();
            if (morph != null) morph.cancel();
            morph = android.animation.ValueAnimator.ofFloat(progress, typing ? 1f : 0f);
            morph.setDuration(190);
            morph.setInterpolator(new android.view.animation.DecelerateInterpolator());
            morph.addUpdateListener(a -> {
                progress = (float) a.getAnimatedValue();
                microphone.setAlpha(1f - progress);
                invalidate();
            });
            morph.start();
        });
        setClipChildren(false);
        refresh();
    }

    private ImageView icon(Context context, int resource) {
        ImageView view = new ImageView(context);
        view.setImageResource(resource);
        view.setScaleType(ImageView.ScaleType.CENTER);
        addView(view);
        return view;
    }

    private void updateLabel() {
        hint.setText(typing ? NebulaText.text("Привет!", "Hello!") : LocaleController.getString(R.string.TypeMessage));
        hint.setTextColor(Theme.getColor(typing ? Theme.key_chat_messagePanelText : Theme.key_chat_messagePanelHint));
        setContentDescription(!ios ? null : typing
                ? NebulaText.text("Показать пустое поле ввода", "Preview empty input")
                : NebulaText.text("Показать кнопку отправки", "Preview send button"));
    }

    @Override protected void onDetachedFromWindow() {
        if (morph != null) morph.end();
        super.onDetachedFromWindow();
    }

    public void refresh() {
        ios = NebulaComposer.style() == NebulaComposer.IOS;
        setClickable(ios);
        if (!ios) {
            if (morph != null) morph.cancel();
            typing = false;
            progress = 0f;
            microphone.setAlpha(1f);
        }
        separate = NebulaAppearance.iosComposer();
        fieldSurface = NebulaComposer.fieldSurface();
        showSender = !NebulaAppearance.hideSendAs();
        sender.setVisibility(showSender ? VISIBLE : GONE);
        attachment.setImageResource(R.drawable.msg_input_attach2);
        microphone.setImageResource(R.drawable.input_mic);
        emoji.setState(ChatActivityEnterViewAnimatedIconView.State.SMILE, false);
        boolean material = NebulaExpressive.enabled();
        int background = material ? NebulaExpressive.surface(getContext()) : Theme.getColor(Theme.key_chat_messagePanelBackground);
        int color = NebulaChatColors.foreground(Theme.getColor(Theme.key_glass_defaultIcon), background);
        attachment.setColorFilter(color, PorterDuff.Mode.SRC_IN);
        accent = Theme.getColor(Theme.key_chat_messagePanelSend) | 0xff000000;
        microphone.setColorFilter(material ? NebulaExpressive.ink(accent) : color, PorterDuff.Mode.SRC_IN);
        microphone.setBackground(material ? new android.graphics.drawable.InsetDrawable(
                Theme.createCircleDrawable(AndroidUtilities.dp(38), accent), AndroidUtilities.dp(3)) : null);
        emoji.setColorFilter(color, PorterDuff.Mode.SRC_IN);
        formatting.setColorFilter(color, PorterDuff.Mode.SRC_IN);
        showFormatting = separate && NebulaFormattingToolbar.enabled();
        updateLabel();
        requestLayout();
        invalidate();
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        setMeasuredDimension(width, AndroidUtilities.dp(72));
        int diameter = AndroidUtilities.dp(44), margin = AndroidUtilities.dp(8);
        fieldLeft = margin + (separate ? diameter + AndroidUtilities.dp(6) : 0);
        fieldRight = width - fieldLeft;
        int textLeft = fieldLeft + AndroidUtilities.dp(separate ? (showSender ? 46 : 14) : (showSender ? 84 : 50));
        int textRight = fieldRight - AndroidUtilities.dp(separate ? 44 : 88);
        boolean inline = showFormatting && textRight - textLeft >= AndroidUtilities.dp(130);
        formatting.setVisibility(inline ? VISIBLE : GONE);
        if (inline) textRight -= AndroidUtilities.dp(36);
        int exact = MeasureSpec.EXACTLY;
        formatting.measure(MeasureSpec.makeMeasureSpec(AndroidUtilities.dp(36), exact),
                MeasureSpec.makeMeasureSpec(diameter, exact));
        for (View view : new View[] {attachment, microphone, emoji}) {
            view.measure(MeasureSpec.makeMeasureSpec(diameter, exact), MeasureSpec.makeMeasureSpec(diameter, exact));
        }
        hint.measure(MeasureSpec.makeMeasureSpec(Math.max(0, textRight - textLeft), exact),
                MeasureSpec.makeMeasureSpec(diameter, exact));
        sender.measure(MeasureSpec.makeMeasureSpec(AndroidUtilities.dp(32), exact),
                MeasureSpec.makeMeasureSpec(AndroidUtilities.dp(32), exact));
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int diameter = AndroidUtilities.dp(44), margin = AndroidUtilities.dp(8);
        top = (getHeight() - diameter) / 2;
        int attachmentLeft = separate ? margin : getWidth() - margin - diameter * 2;
        attachment.layout(attachmentLeft, top, attachmentLeft + diameter, top + diameter);
        microphone.layout(getWidth() - margin - diameter, top, getWidth() - margin, top + diameter);
        int emojiRight = separate ? fieldRight - AndroidUtilities.dp(ios ? 2 : 0) : margin + AndroidUtilities.dp(2) + diameter;
        emoji.layout(emojiRight - diameter, top, emojiRight, top + diameter);
        int formatRight = emoji.getLeft() - AndroidUtilities.dp(4);
        formatting.layout(formatRight - formatting.getMeasuredWidth(), top, formatRight, top + diameter);
        int senderLeft = fieldLeft + AndroidUtilities.dp(separate ? 8 : 46);
        sender.layout(senderLeft, top + AndroidUtilities.dp(6), senderLeft + sender.getMeasuredWidth(),
                top + AndroidUtilities.dp(6) + sender.getMeasuredHeight());
        int textLeft = fieldLeft + AndroidUtilities.dp(separate ? (showSender ? 46 : 14) : (showSender ? 84 : 50));
        hint.layout(textLeft, top, textLeft + hint.getMeasuredWidth(), top + diameter);
        bounds(surfaces[0], margin, margin + diameter, diameter);
        bounds(surfaces[1], fieldLeft, fieldRight, diameter);
        bounds(surfaces[2], getWidth() - margin - diameter, getWidth() - margin, diameter);
    }

    private void bounds(BlurredBackgroundDrawable drawable, int left, int right, int height) {
        int padding = AndroidUtilities.dp(7);
        drawable.setBounds(left - padding, top - padding, right + padding, top + height + padding);
    }

    @Override protected void onDraw(Canvas canvas) {
        if (separate) {
            surfaces[0].draw(canvas);
            surfaces[2].setAlpha(Math.round(255 * (1f - progress)));
            if (progress < 1f) surfaces[2].draw(canvas);
            int right = getWidth() - AndroidUtilities.dp(8);
            int diameter = AndroidUtilities.dp(44);
            bounds(surfaces[1], fieldLeft, fieldRight + Math.round((right - fieldRight) * progress), diameter);
        }
        // В варианте «Кнопки» поле остаётся без подложки — превью обязано
        // показывать именно это, иначе выбор виден только в самом чате.
        if (fieldSurface) surfaces[1].draw(canvas);
        if (progress > 0) {
            int right = getWidth() - AndroidUtilities.dp(8);
            int cx = right - AndroidUtilities.dp(29), cy = top + AndroidUtilities.dp(22);
            int half = AndroidUtilities.dp(12);
            canvas.save();
            canvas.scale(progress, progress, cx, cy);
            pill.draw(canvas, right, top + AndroidUtilities.dp(44), accent, 0);
            plane.setBounds(cx - half, cy - half, cx + half, cy + half);
            plane.draw(canvas);
            canvas.restore();
        }
    }
}
