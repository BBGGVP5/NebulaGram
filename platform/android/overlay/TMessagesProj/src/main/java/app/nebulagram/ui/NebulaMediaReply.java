package app.nebulagram.ui;

import android.text.Editable;
import android.widget.EditText;

/** Edits a normal reply draft. No URL, outgoing entity, player mutation or send action. */
public final class NebulaMediaReply {
    private NebulaMediaReply() {}

    public static String replyLabel(int seconds) {
        return NebulaText.text("Ответить на ", "Reply at ") + NebulaPlaybackStamp.format(seconds);
    }

    public static void insert(EditText field, int seconds) {
        if (field == null || seconds < 0 || seconds >= 360000) return;
        Editable text = field.getText();
        if (text == null) return;
        int offset = Math.max(field.getSelectionStart(), field.getSelectionEnd());
        if (offset < 0 || offset > text.length()) offset = text.length();
        // Keep existing spans and selected text intact; do not bisect a surrogate pair.
        if (offset > 0 && offset < text.length() && Character.isSurrogatePair(text.charAt(offset - 1), text.charAt(offset))) offset++;
        String prefix = offset > 0 && !Character.isWhitespace(text.charAt(offset - 1)) ? " " : "";
        String insertion = prefix + NebulaPlaybackStamp.format(seconds) + " ";
        text.insert(offset, insertion);
        if (field.getText() == text) field.setSelection(Math.min(offset + insertion.length(), text.length()));
    }
}
