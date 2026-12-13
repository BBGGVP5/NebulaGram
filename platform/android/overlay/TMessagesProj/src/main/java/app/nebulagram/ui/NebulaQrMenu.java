package app.nebulagram.ui;

import android.Manifest;
import android.app.Activity;
import android.content.DialogInterface;
import android.net.Uri;
import android.os.Build;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.FrameLayout;
import java.nio.charset.StandardCharsets;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.CameraScanActivity;
import org.telegram.ui.Components.AlertsCreator;
import org.telegram.ui.Components.EditTextBoldCursor;
import org.telegram.ui.Components.ItemOptions;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.PermissionRequest;
import org.telegram.ui.Components.QRCodeBottomSheet;
import org.telegram.ui.QrShare.QrShareActivity;

/** One menu for Settings and the owner's profile. Never borrow another peer's ID. */
public final class NebulaQrMenu {
    private final BaseFragment host;
    private final int account;
    private final long owner;

    private NebulaQrMenu(BaseFragment host) {
        this.host = host;
        account = host.getCurrentAccount();
        owner = host.getUserConfig().getClientUserId();
    }

    private boolean active() {
        Activity activity = host.getParentActivity();
        View view = host.getFragmentView();
        return !host.isFinished && activity != null && !activity.isFinishing()
                && view != null && view.isShown() && owner != 0
                && host.getCurrentAccount() == account && host.getUserConfig().getClientUserId() == owner;
    }

    public static void show(BaseFragment host, View anchor, int gravity) {
        NebulaQrMenu actions = new NebulaQrMenu(host);
        if (!actions.active() || anchor == null || !anchor.isShown()) return;
        ItemOptions menu = ItemOptions.makeOptions(host, anchor);
        menu.setGravity(gravity);
        menu.setOnTopOfScrim();
        menu.setLongPressSelectionEnabled(false);
        menu.setDrawScrim(false);
        menu.setDimAlpha(0x10);
        menu.add(new NebulaQrIcon(true), LocaleController.getString(R.string.NebulaScanQr), actions::scan);
        menu.add(new NebulaQrIcon(false), LocaleController.getString(R.string.NebulaMyQr), actions::create);
        NebulaMenuDivider.add(menu, anchor.getContext(), host.getResourceProvider());
        menu.add(R.drawable.outline_header_qr_24, NebulaText.text("Показать мой QR", "Show my QR"), actions::myCode);
        menu.show();
    }

    private void myCode() {
        if (!active()) return;
        QrShareActivity qr = QrShareActivity.self(account);
        qr.setCurrentAccount(account);
        qr.getArguments().putBoolean(QrShareActivity.ARG_IMMEDIATE, true);
        host.presentFragment(qr);
    }

    private void scan() {
        if (!active()) return;
        if (PermissionRequest.hasPermission(Manifest.permission.CAMERA)) {
            openScanner();
        } else {
            // The native helper routes the permission result to this request only.
            PermissionRequest.requestPermission(Manifest.permission.CAMERA, granted -> {
                if (granted && active() && PermissionRequest.hasPermission(Manifest.permission.CAMERA)) {
                    openScanner();
                }
            });
        }
    }

    private void openScanner() {
        CameraScanActivity.showAsSheet(host, true, CameraScanActivity.TYPE_QR,
                new CameraScanActivity.CameraScanActivityDelegate() {
                    @Override public void didFindQr(String text) {
                        if (!active() || text == null || text.isEmpty()) return;
                        String scheme = Uri.parse(text).getScheme();
                        if ("https".equalsIgnoreCase(scheme) || "http".equalsIgnoreCase(scheme)
                                || "tg".equalsIgnoreCase(scheme)) {
                            AlertsCreator.showOpenUrlAlert(host, text, true, true, host.getResourceProvider());
                        } else {
                            // Plain text is not an implicit Android intent.
                            host.showDialog(new AlertDialog.Builder(host.getParentActivity(), host.getResourceProvider())
                                    .setTitle(LocaleController.getString(R.string.QrCode)).setMessage(text)
                                    .setPositiveButton(LocaleController.getString(R.string.OK), null).create());
                        }
                    }
                });
    }

    /** Local text/link creation is deliberately different from showing the account code. */
    private void create() {
        if (!active()) return;
        Activity context = host.getParentActivity();
        Theme.ResourcesProvider provider = host.getResourceProvider();
        EditTextBoldCursor field = NebulaFormUi.field(context,
                NebulaText.text("Текст или ссылка", "Text or link"), 1, Integer.MAX_VALUE);
        field.setTextSize(17);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        field.setSingleLine(true);
        field.setSaveEnabled(false);
        field.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        if (Build.VERSION.SDK_INT >= 26) field.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        FrameLayout content = new FrameLayout(context);
        content.addView(field, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER, 22, 4, 22, 4));
        AlertDialog dialog = new AlertDialog.Builder(context, provider)
                .setTitle(LocaleController.getString(R.string.NebulaMyQr)).setView(content)
                .setPositiveButton(LocaleController.getString(R.string.Create), null)
                .setNegativeButton(LocaleController.getString(R.string.Cancel), null).create();
        if (host.showDialog(dialog) == null) return;
        View create = dialog.getButton(DialogInterface.BUTTON_POSITIVE);
        if (create == null) return;
        create.setOnClickListener(v -> {
            if (!active()) return;
            String value = field.getText().toString();
            if (value.trim().isEmpty()) {
                field.setError(field.getHint());
                return;
            }
            // Reject (never silently truncate) data too dense to read in the native 220 dp sheet.
            if (value.length() > 512 || value.getBytes(StandardCharsets.UTF_8).length > 512) {
                field.setError(NebulaText.text("Сократите текст или ссылку", "Use a shorter text or link"));
                return;
            }
            QRCodeBottomSheet sheet = new QRCodeBottomSheet(context, LocaleController.getString(R.string.QrCode),
                    value, NebulaText.text("Код создан на устройстве", "Created on this device"), false, provider);
            if (!sheet.hasQrCode()) {
                field.setError(LocaleController.getString(R.string.ErrorOccurred));
                return;
            }
            AndroidUtilities.hideKeyboard(field);
            dialog.dismiss();
            host.showDialog(sheet);
        });
        field.setOnEditorActionListener((v, action, event) ->
                action == EditorInfo.IME_ACTION_DONE && create.performClick());
        field.requestFocus();
        field.post(() -> {
            if (dialog.isShowing() && active()) AndroidUtilities.showKeyboard(field);
        });
    }
}
