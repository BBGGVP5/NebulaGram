package app.nebulagram.ui;

import android.graphics.Canvas;
import android.graphics.Rect;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.Components.ChatActivityEnterView;
import org.telegram.ui.Components.ChatReplyContainer;
import org.telegram.ui.Components.blur3.BlurredBackgroundDrawableViewFactory;
import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;
import org.telegram.ui.Components.blur3.drawable.color.BlurredBackgroundColorProvider;

/** Lays out Telegram's real controls and draws their separate glass surfaces. */
public final class NebulaComposerStyle {
    private boolean active, controlsMoved;
    private ChatActivityEnterView host;
    private EditText insetEditor, measuredEditor;
    private int baseLeft, baseRight, insetLeft, insetRight;
    private int measuredLeft = -1, measuredRight = -1;
    private View editPreview;
    private boolean editPreviewInset;
    private View attachment, replyClose, aiButton, expandButton, botMenu;
    private ChatReplyContainer replyPreview;
    private View recordPanel, recordedPanel;
    private boolean recordingSupported;
    private boolean ios;
    private View send, cooldown, timer;
    private float cooldownProgress;

    public void bindActions(boolean ios, View send, View cooldown, View timer) {
        this.ios = ios;
        this.send = send;
        this.cooldown = cooldown;
        this.timer = timer;
    }

    public boolean iosPanel() { return active && ios; }

    public void setCooldownProgress(float value) {
        cooldownProgress = value;
    }

    private float actionProgress() {
        float plane = visiblePanel(send) ? send.getAlpha() : 0f;
        float timer = visiblePanel(cooldown) ? cooldown.getAlpha() * cooldownProgress : 0f;
        return Math.max(0f, Math.min(1f, Math.max(plane, timer)));
    }
    private float pullProgress;

    // Draw once, immediately above the glass and below the native controls.
    // The edit-text container also contains the paperclip and is not a capsule.
    interface FieldRim {
        void paint(Canvas canvas, View parent, Rect bounds, int alpha, float joinedTop);
    }
    interface ReplyRim {
        void paint(Canvas canvas, View parent, Rect bounds, int alpha, int visibleHeight);
    }
    private FieldRim fieldRim;
    private ReplyRim replyRim;
    private final Rect replyGlass = new Rect();
    private boolean fieldVisible;

    void setFieldRim(FieldRim rim) { fieldRim = rim; }
    void setReplyRim(ReplyRim rim) { replyRim = rim; }

    // A recorder replaces the editor's contents, not its surface. Panel alpha may
    // pass through zero during the hand-off to a draft or back to typing.
    private boolean hasComposerSurface() {
        return fieldVisible || recordingSupported && (host.isRecordingAudioVideo()
                || recordPanel != null && recordPanel.getVisibility() == View.VISIBLE
                || recordedPanel != null && recordedPanel.getVisibility() == View.VISIBLE);
    }

    private void drawFieldRim(Canvas canvas, View parent, BlurredBackgroundDrawable field, float joinedTop) {
        if (fieldRim == null || !hasComposerSurface() || pullProgress > 0f) return;
        // The text row may already have collapsed while the glass is still animating.
        // Keep a single continuous outline on the actual drawable through that interval.
        fieldRim.paint(canvas, parent, joinedTop > 0f ? effectBounds(field.getPaddedBounds())
                : field.getPaddedBounds(), field.getAlpha(), joinedTop);
    }

    private float drawReplyRim(Canvas canvas, View parent, BlurredBackgroundDrawable field,
                               int left, int right) {
        if (replyRim == null || !hasComposerSurface() || pullProgress > 0f || field.getAlpha() <= 0) return 0f;
        final View preview = visiblePreview(replyPreview, parent) ? replyPreview
                : visiblePreview(editPreview, parent) && editPreview.getWidth() > AndroidUtilities.dp(96) ? editPreview : null;
        final int top = padded.top;
        final int split = inputRow.top;
        if (preview == null || split <= top) return 0f;
        final int previewTop = Math.round(position(preview, parent, false));
        // Follow the native preview's translated position, not its fully expanded target.
        final int visibleHeight = Math.min(split, previewTop + preview.getHeight()) - Math.max(top, previewTop);
        if (visibleHeight < AndroidUtilities.dp(3) || previewTop > top + AndroidUtilities.dp(12)) return 0f;
        float joined = Math.min(1f, visibleHeight / (float) AndroidUtilities.dp(23));
        replyGlass.set(left, top, right, padded.bottom);
        replyRim.paint(canvas, parent, replyGlass, field.getAlpha(), split - top);
        return joined;
    }

    private static boolean visiblePreview(View preview, View parent) {
        if (preview == null || preview.getWidth() <= 0 || preview.getHeight() <= 0) return false;
        for (View v = preview; v != parent; ) {
            if (v.getVisibility() != View.VISIBLE || v.getAlpha() <= 0f || !(v.getParent() instanceof View)) return false;
            v = (View) v.getParent();
        }
        return true;
    }

    /** Same animator as the native unread-topic/channel hint, including cancellation. */
    public void setPullProgress(float progress) {
        pullProgress = Math.max(0f, Math.min(1f, progress));
    }

    private final Rect padded = new Rect();
    private final Rect inputRow = new Rect();

    /** Valid for the current draw only. The caller must not edit either rectangle. */
    public Rect effectBounds(Rect fallback) {
        return inputRow.isEmpty() ? fallback : inputRow;
    }

    private final BlurredBackgroundDrawable[] surfaces = new BlurredBackgroundDrawable[6];

    public void glassTouch(View parent, float x, float y, boolean down, boolean start) {
        for (BlurredBackgroundDrawable surface : surfaces) {
            if (surface != null) surface.nebulaTouch(parent, x, y, down, start);
        }
    }

    public boolean isActive() { return active; }

    public boolean ownsRecordingIsland() {
        return recordingSupported && NebulaAppearance.iosComposer()
                && (visiblePanel(recordPanel) || visiblePanel(recordedPanel));
    }

    public void createSurfaces(BlurredBackgroundDrawableViewFactory factory, View drawingParent,
                               BlurredBackgroundColorProvider provider) {
        // Hardware canvases retain RenderNode references until frame playback.
        // Each shape needs its own node, with bounds/alpha left intact after draw().
        for (int i = 0; i < surfaces.length; i++) {
            surfaces[i] = factory.create(drawingParent, provider);
            surfaces[i].setPadding(AndroidUtilities.dp(7));
            surfaces[i].setRadius(AndroidUtilities.dp(22));
            if (i == 1) surfaces[i].setNebulaInputSurface();
        }
    }

    public void setBotMenu(View botMenu) { this.botMenu = botMenu; }

    public void setRecordingPanels(View recordPanel, View recordedPanel, boolean supported) {
        this.recordPanel = recordPanel;
        this.recordedPanel = recordedPanel;
        recordingSupported = supported;
        if (attachment instanceof NebulaAttachmentButton) ((NebulaAttachmentButton) attachment).refreshStyle();
    }

    public void setPreview(ChatReplyContainer replyPreview, View replyClose) {
        this.replyPreview = replyPreview;
        this.replyClose = replyClose;
    }

    public void setEditPreview(View view) { editPreview = view; }

    public void restoreInsets() {
        if (insetEditor == null) return;
        ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) insetEditor.getLayoutParams();
        if (params.leftMargin == insetLeft) params.leftMargin = baseLeft;
        if (params.rightMargin == insetRight) params.rightMargin = baseRight;
        insetEditor = null;
    }

    public void prepare(ChatActivityEnterView host, EditText editor, int width, boolean supported) {
        this.host = host;
        fieldVisible = supported && editor != null;
        active = supported && editor != null && NebulaAppearance.iosComposer()
                && width >= AndroidUtilities.dp(260);
        if (editor == null) return;
        ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) editor.getLayoutParams();
        if (active) {
            insetEditor = editor;
            baseLeft = params.leftMargin;
            baseRight = params.rightMargin;
            params.leftMargin = insetLeft = baseLeft + AndroidUtilities.dp(baseLeft > AndroidUtilities.dp(50)
                    ? (ios && botMenu == null ? 10 : 20) : 14);
            // Emoji remains inside the input even when native code hides the paperclip.
            // The «Aa» toggle sits between the text and the emoji, not over the emoji.
            View toggle = formatToggle(editor);
            int toggleSpace = toggle != null && toggle.getVisibility() == View.VISIBLE ? AndroidUtilities.dp(34) : 0;
            int reserve = Math.max(baseRight, AndroidUtilities.dp(50)) + AndroidUtilities.dp(6);
            // The editor's parent already reserves the outer 44dp action slot.
            // Keep the text, emoji and format toggle stationary during the morph.
            if (ios) reserve = Math.max(reserve, AndroidUtilities.dp(58));
            params.rightMargin = insetRight = reserve + toggleSpace;
            if (toggleSpace > 0) placeToggle(toggle, reserve - AndroidUtilities.dp(2));
        } else {
            View toggle = formatToggle(editor);
            if (toggle != null && toggle.getVisibility() == View.VISIBLE) {
                placeToggle(toggle, Math.max(0, params.rightMargin - AndroidUtilities.dp(34)));
            }
        }
        if (measuredEditor != editor || measuredLeft != params.leftMargin || measuredRight != params.rightMargin) {
            forceMeasure(editor);
            measuredEditor = editor;
            measuredLeft = params.leftMargin;
            measuredRight = params.rightMargin;
        }
        if (replyPreview != null) {
            ViewGroup.MarginLayoutParams preview = (ViewGroup.MarginLayoutParams) replyPreview.getLayoutParams();
            // Both native preview layouts keep the same icon, thumbnail, text and dismiss slots.
            // Switching a panel's alpha must not force a relayout or a second ellipsis pass.
            int left = active ? AndroidUtilities.dp(50) : 0;
            int right = AndroidUtilities.dp(active ? 50 : 52);
            if (preview.leftMargin != left || preview.rightMargin != right) {
                preview.leftMargin = left;
                preview.rightMargin = right;
                forceMeasure(replyPreview);
            }
        }
        if (editPreview != null) {
            ViewGroup.MarginLayoutParams edit = (ViewGroup.MarginLayoutParams) editPreview.getLayoutParams();
            // Paid-suggestion icon-only rows have an explicit width; leave them native.
            boolean inset = active && edit.width == -1;
            if (inset || editPreviewInset) {
                int left = inset ? AndroidUtilities.dp(50) : 0;
                int right = AndroidUtilities.dp(inset ? 50 : 48);
                if (edit.leftMargin != left || edit.rightMargin != right) {
                    edit.leftMargin = left; edit.rightMargin = right;
                    forceMeasure(editPreview);
                }
            }
            editPreviewInset = inset;
        }
        if (replyClose != null) {
            ViewGroup.MarginLayoutParams close = (ViewGroup.MarginLayoutParams) replyClose.getLayoutParams();
            int closeWidth = AndroidUtilities.dp(active ? 44 : 52);
            if (close.width != closeWidth) {
                close.width = closeWidth;
                forceMeasure(replyClose);
            }
        }
    }

    // «Aa» buttons of open composers; each is found by sharing the editor's parent.
    private static final java.util.Map<View, Boolean> formatToggles = new java.util.WeakHashMap<>();

    public static void registerFormatToggle(View toggle) {
        if (toggle != null) formatToggles.put(toggle, Boolean.TRUE);
    }

    private static View formatToggle(EditText editor) {
        Object parent = editor.getParent();
        if (parent == null) return null;
        for (View toggle : formatToggles.keySet()) {
            if (toggle != null && toggle.getParent() == parent) return toggle;
        }
        return null;
    }

    private void placeToggle(View toggle, int rightMargin) {
        ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) toggle.getLayoutParams();
        if (lp == null || lp.rightMargin == rightMargin) return;
        lp.rightMargin = rightMargin;
        forceMeasure(toggle);
    }

    private void forceMeasure(View view) {
        for (View child = view; child != host; ) {
            child.forceLayout();
            if (!(child.getParent() instanceof View)) break;
            child = (View) child.getParent();
        }
    }

    public void layout(View emoji, View attachment, View senderSelect, View aiButton, View expandButton) {
        this.attachment = attachment;
        this.aiButton = aiButton;
        this.expandButton = expandButton;
        layoutAccessory(aiButton);
        layoutAccessory(expandButton);
        if (emoji == null || attachment == null || !(emoji.getParent() instanceof ViewGroup)) return;
        if (attachment instanceof NebulaAttachmentButton) ((NebulaAttachmentButton) attachment).refreshStyle();
        if (active) {
            ViewGroup parent = (ViewGroup) emoji.getParent();
            // Move first. Drawing reads the resulting positions in its own coordinate space.
            move(attachment, parent.getPaddingLeft());
            move(emoji, parent.getWidth() - parent.getPaddingRight() - AndroidUtilities.dp(ios ? 8 : 6) - emoji.getMeasuredWidth());
            if (senderSelect != null && senderSelect.getVisibility() == View.VISIBLE && senderSelect.getParent() == parent) {
                move(senderSelect, AndroidUtilities.dp(ios ? 54 : 60));
            }
            if (botMenu != null && botMenu.getParent() == parent) move(botMenu, AndroidUtilities.dp(60));
            controlsMoved = true;
        } else if (controlsMoved) {
            restoreControl(emoji);
            restoreControl(attachment);
            if (senderSelect != null && senderSelect.getParent() == emoji.getParent()) restoreControl(senderSelect);
            if (botMenu != null && botMenu.getParent() == emoji.getParent()) restoreControl(botMenu);
            controlsMoved = false;
        }
    }

    private void layoutAccessory(View view) {
        if (view == null || !(view.getParent() instanceof ViewGroup)) return;
        ViewGroup parent = (ViewGroup) view.getParent();
        ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) view.getLayoutParams();
        // Absolute position prevents drift over repeated multiline layouts.
        int top = parent.getPaddingTop() + params.topMargin - AndroidUtilities.dp(active && !ios ? 8 : 0);
        if (iosPanel() && view == aiButton) {
            // Keep the tools stacked above the clip, including drafts taller than four lines.
            top = parent.getHeight() - AndroidUtilities.dp(84);
        }
        view.layout(view.getLeft(), top, view.getRight(), top + view.getMeasuredHeight());
    }

    private static void move(View view, int left) {
        view.layout(left, view.getTop(), left + view.getMeasuredWidth(), view.getBottom());
    }

    private static void restoreControl(View view) {
        ViewGroup parent = (ViewGroup) view.getParent();
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) view.getLayoutParams();
        int gravity = Gravity.getAbsoluteGravity(params.gravity, parent.getLayoutDirection()) & Gravity.HORIZONTAL_GRAVITY_MASK;
        int left = parent.getPaddingLeft() + params.leftMargin;
        if (gravity == Gravity.RIGHT) left = parent.getWidth() - parent.getPaddingRight() - params.rightMargin - view.getMeasuredWidth();
        move(view, left);
    }

    public boolean draw(Canvas canvas, BlurredBackgroundDrawable background, View drawingParent) {
        inputRow.set(0, 0, 0, 0);
        if (host == null || host.getVisibility() != View.VISIBLE || surfaces[0] == null) return false;
        padded.set(background.getPaddedBounds());
        // Ниже два случая, когда трёхчастную раскладку посчитать нельзя. Раньше
        // они отвечали «нарисовано», ничего не нарисовав: остров не рисовался
        // тоже, и полоса оставалась вовсе без подложки. Отдаём её острову.
        if (padded.isEmpty() || pullProgress >= 1f) return false;
        final boolean recording = ownsRecordingIsland();
        if (!active && !recording) {
            if (fieldRim == null || !hasComposerSurface() || pullProgress > 0f) return false;
            background.draw(canvas);
            inputRow.set(padded.left, Math.max(padded.top, padded.bottom - host.getNebulaInputRowHeight()),
                    padded.right, padded.bottom);
            final float joined = drawReplyRim(canvas, drawingParent, background, padded.left, padded.right);
            if (joined == 0f) inputRow.setEmpty(); // Retain Telegram's original classic input effect bounds.
            drawFieldRim(canvas, drawingParent, background, joined);
            return true;
        }
        int padding = AndroidUtilities.dp(7);
        int diameter = Math.min(AndroidUtilities.dp(44), padded.height());
        int gap = AndroidUtilities.dp(6);
        int left = Math.max(padded.left, Math.round(position(host, drawingParent, true)));
        int right = Math.min(padded.right, Math.round(position(host, drawingParent, true)) + host.getWidth());
        int editorLeft = left + diameter + gap;
        int editorRight = right - diameter - gap;
        if (editorRight <= editorLeft) return false;
        for (BlurredBackgroundDrawable drawable : surfaces) drawable.setAlpha(background.getAlpha());
        // The native text is centred across the entire input row. Fade the two
        // empty end caps first, then extend the centre without overlapping glass.
        float expand = Math.max(0f, 2f * pullProgress - 1f);
        int capAlpha = Math.round(background.getAlpha() * Math.max(0f, 1f - 2f * pullProgress));
        // The native send animation drives both the action and its glass. No
        // separate animator can finish late after a rapid send/delete sequence.
        boolean unified = iosPanel();
        float recordingT = 0f;
        if (unified && recording && !visiblePreview(replyPreview, drawingParent)
                && !visiblePreview(editPreview, drawingParent)) {
            recordingT = Math.max(visiblePanel(recordPanel)
                    ? recordPanel.getAlpha() * (timer == null ? 1f : timer.getAlpha()) : 0f,
                    visiblePanel(recordedPanel) ? recordedPanel.getAlpha() : 0f);
        }
        float sendT = unified ? Math.max(recordingT, actionProgress()) : 0f;
        editorLeft -= Math.round((editorLeft - left) * recordingT);
        editorRight += Math.round((right - editorRight) * sendT);
        surfaces[0].setAlpha(Math.round(capAlpha * (1f - recordingT)));
        surfaces[2].setAlpha(Math.round(capAlpha * (1f - sendT)));
        if (capAlpha > 0 && (recording || attachment != null && attachment.getVisibility() == View.VISIBLE)) {
            int width = Math.min(diameter, editorLeft - left - Math.round(gap * (1f - recordingT)));
            int rise = 0;
            if (unified && !recording && visiblePreview(aiButton, drawingParent)) {
                int aiTop = Math.round(position(aiButton, drawingParent, false));
                rise = Math.round(Math.min(AndroidUtilities.dp(40), Math.max(0, padded.bottom - diameter - aiTop))
                        * aiButton.getAlpha());
            }
            if (width > 0) surface(canvas, surfaces[0], left, padded.bottom - width - rise, left + width, padded.bottom, padding);
        }
        editorLeft -= Math.round((editorLeft - padded.left) * expand);
        editorRight += Math.round((padded.right - editorRight) * expand);
        // Вариант «Кнопки» — та же раскладка, но поле остаётся без подложки:
        // стекло держат только кружки по краям.
        if (recording || NebulaComposer.fieldSurface() || pullProgress > 0f) {
            if (!recording && !NebulaComposer.fieldSurface()) {
                surfaces[1].setAlpha(Math.round(background.getAlpha() * pullProgress));
            }
            surface(canvas, surfaces[1], editorLeft, padded.top, editorRight, padded.bottom, padding);
            // Input/microphone effects keep the native row height. Reply rime follows
            // the top outline of the entire shared surface, not a second phantom capsule.
            inputRow.set(editorLeft, Math.max(padded.top, padded.bottom - host.getNebulaInputRowHeight()),
                    editorRight, padded.bottom);
            final float joined = drawReplyRim(canvas, drawingParent, surfaces[1], editorLeft, editorRight);
            drawFieldRim(canvas, drawingParent, surfaces[1], joined);
        } else {
            surfaces[1].setAlpha(0);
        }
        if (capAlpha > 0) {
            int width = Math.round(diameter * (1f - sendT));
            if (width > 0) {
                int y = padded.bottom - (diameter + width) / 2;
                surface(canvas, surfaces[2], right - width, y, right, y + width, padding);
            }
        }
        smallButtonSurface(canvas, surfaces[3], drawingParent, replyClose, padding);
        if (!recording) {
            if (!unified) smallButtonSurface(canvas, surfaces[4], drawingParent, aiButton, padding);
            if (sendT < 1f) {
                surfaces[5].setAlpha(Math.round(background.getAlpha() * (1f - sendT)));
                smallButtonSurface(canvas, surfaces[5], drawingParent, expandButton, padding);
            }
        }
        return true;
    }

    private boolean visiblePanel(View panel) {
        return panel != null && panel.getVisibility() == View.VISIBLE && panel.getAlpha() > 0f;
    }

    /** Follow the native buttons' visibility, fade, scale and multiline translation. */
    private void smallButtonSurface(Canvas canvas, BlurredBackgroundDrawable background, View drawingParent, View button, int padding) {
        if (button == null) return;
        float alpha = 1f;
        View ancestor = button;
        while (ancestor != drawingParent) {
            if (ancestor.getVisibility() != View.VISIBLE) return;
            alpha *= ancestor.getAlpha();
            if (!(ancestor.getParent() instanceof View)) return;
            ancestor = (View) ancestor.getParent();
        }
        if (alpha <= 0f) return;
        int size = Math.round(AndroidUtilities.dp(32) * Math.min(button.getScaleX(), button.getScaleY()));
        if (size <= 0) return;
        int left = Math.round(position(button, drawingParent, true) + (button.getWidth() - size) / 2f);
        int top = Math.round(position(button, drawingParent, false) + (button.getHeight() - size) / 2f);
        background.setAlpha(Math.round(background.getAlpha() * alpha));
        surface(canvas, background, left, top, left + size, top + size, padding);
    }

    /** Includes the input island's IME translation and its 7dp host margin. */
    private static float position(View view, View ancestor, boolean horizontal) {
        float value = 0;
        while (view != ancestor) {
            value += horizontal ? view.getX() : view.getY();
            if (!(view.getParent() instanceof View)) break;
            View parent = (View) view.getParent();
            value -= horizontal ? parent.getScrollX() : parent.getScrollY();
            view = parent;
        }
        return value;
    }

    private void surface(Canvas canvas, BlurredBackgroundDrawable background, int left, int top, int right, int bottom, int padding) {
        background.setBounds(left - padding, top - padding, right + padding, bottom + padding);
        background.draw(canvas);
    }
}
