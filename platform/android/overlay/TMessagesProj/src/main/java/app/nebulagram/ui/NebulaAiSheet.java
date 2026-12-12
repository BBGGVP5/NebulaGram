package app.nebulagram.ui;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.WindowManager;
import android.widget.LinearLayout;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.Theme;

/** Opt-in home shortcut: the native glass camera button opens a transient conversation. */
public final class NebulaAiSheet {
    private NebulaAiSheet() { }
    public static boolean homeEnabled() {
        return ApplicationLoader.applicationContext.getSharedPreferences("nebula_ai_settings", 0).getBoolean("home_shortcut", false);
    }
    public static void show(BaseFragment host) {
        Context c = host.getParentActivity(); if (c == null) return;
        Theme.ResourcesProvider rp = host.getResourceProvider();
        int surface = NebulaAiPanelUi.sheetBg(c, rp);
        BottomSheet sheet = new BottomSheet.Builder(c, true, rp).create();
        sheet.setBackgroundColor(android.graphics.Color.TRANSPARENT);
        sheet.setApplyTopPadding(false); sheet.setApplyBottomPadding(false); sheet.setCanDismissWithSwipe(true);
        LinearLayout root = new LinearLayout(c) {
            @Override protected void onMeasure(int w, int h) {
                int available = MeasureSpec.getSize(h);
                int desired = (int) (getResources().getDisplayMetrics().heightPixels * .84f);
                super.onMeasure(w, MeasureSpec.makeMeasureSpec(available > 0 ? Math.min(desired, available) : desired, MeasureSpec.EXACTLY));
            }
        };
        root.setOrientation(LinearLayout.VERTICAL); root.setPadding(dp(16), dp(10), dp(16), dp(12));
        GradientDrawable background = NebulaAiPanelUi.strokedShape(surface, NebulaAiPanelUi.hairline(c, rp), 28);
        root.setBackground(background); root.setClipToOutline(true);
        NebulaAiPanelUi.addDragHandle(root, rp, 10);
        LinearLayout header = NebulaAiPanelUi.header(c, NebulaAiPanelUi.CHAT, "Nebula AI",
                NebulaText.text("Чат и инструменты", "Chat and tools"), sheet::dismiss, rp);
        root.addView(header);
        Runnable setup = () -> { sheet.dismiss(); host.presentFragment(new NebulaAiFragment().openConnection()); };
        header.getChildAt(1).setOnClickListener(v -> setup.run());
        header.getChildAt(1).setContentDescription(NebulaText.text("Настройки ИИ", "AI settings"));
        NebulaAiChatView chat = new NebulaAiChatView(c, "", setup);
        chat.origin = "the chat list";
        chat.setBackgroundColor(surface);
        LinearLayout.LayoutParams chatLp = new LinearLayout.LayoutParams(-1, 0, 1);
        chatLp.topMargin = dp(8);
        root.addView(chat, chatLp);
        sheet.setCustomView(root); sheet.setOnDismissListener((Runnable) chat::dispose);
        host.showDialog(sheet);
        if (sheet.getWindow() != null) sheet.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
    }
    private static int dp(int n) { return AndroidUtilities.dp(n); }
}
