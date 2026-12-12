package app.nebulagram.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;

import org.telegram.messenger.AndroidUtilities;

/** Edits a normal reply draft. No URL, outgoing entity, player mutation or send action. */
public final class NebulaMediaReply {
    private NebulaMediaReply() {}

    public interface Commit { void insert(int seconds); }

    public static String label() {
        return NebulaText.text("Вставить таймкод", "Insert timestamp");
    }

    public static AlertDialog prompt(Context context, double duration, int current, Commit commit) {
        AlertDialog.Builder builder = new AlertDialog.Builder(context);
        EditText field = new EditText(builder.getContext());
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        field.setSingleLine(true);
        field.setGravity(Gravity.CENTER_HORIZONTAL);
        field.setTextSize(24);
        field.setHint("0:00");
        field.setText(NebulaPlaybackStamp.format(current >= 0 && current < duration && current < 360000 ? current : 0));
        field.selectAll();
        FrameLayout body = new FrameLayout(builder.getContext());
        int inset = AndroidUtilities.dp(24);
        body.setPadding(inset, AndroidUtilities.dp(8), inset, 0);
        body.addView(field, new FrameLayout.LayoutParams(-1, -2));
        String last = NebulaPlaybackStamp.format(Math.min(359999, (int) Math.ceil(duration) - 1));
        String hint = NebulaText.text("Секунды или время", "Seconds or time") + " · 0:00 – " + last;
        AlertDialog dialog = builder.setTitle(label()).setMessage(hint).setView(body)
                .setNegativeButton(NebulaText.text("Отмена", "Cancel"), null)
                .setPositiveButton(NebulaText.text("Вставить", "Insert"), (d, which) -> {
                    int value = NebulaPlaybackStamp.parse(field.getText().toString(), duration);
                    if (value >= 0) commit.insert(value);
                }).create();
        dialog.setOnShowListener(d -> {
            field.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
                @Override public void afterTextChanged(Editable s) {
                    dialog.getButton(DialogInterface.BUTTON_POSITIVE).setEnabled(
                            NebulaPlaybackStamp.parse(s.toString(), duration) >= 0);
                }
            });
            field.requestFocus();
        });
        if (dialog.getWindow() != null) {
            dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        }
        return dialog;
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
