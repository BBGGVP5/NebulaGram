package app.nebulagram.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.Emoji;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.Theme;

import java.util.ArrayList;
import java.util.Arrays;

import static app.nebulagram.ui.NebulaFormUi.dp;
import static app.nebulagram.ui.NebulaText.text;

/** Interactive, entirely local example. No message, dialog ID or chat action dispatcher. */
final class NebulaMenuPreview extends FrameLayout {
    interface Pick { void show(int id); }

    private final NebulaWallpaperPreview wallpaper;
    private final LinearLayout scene;
    private final TextView message;
    private final int account;
    private final Theme.ResourcesProvider resources;
    private ScrollView list;
    private LinearLayout panel;
    private String reaction;
    private boolean translated;

    private NebulaMenuPreview(Context c, BaseFragment host) {
        super(c);
        account = host.getCurrentAccount();
        resources = host.getResourceProvider();
        setBackground(NebulaLens.control(NebulaTheme.of(c).surfaceContainer(), 20));
        setClipToOutline(true);
        wallpaper = new NebulaWallpaperPreview(c);
        addView(wallpaper, new LayoutParams(-1, -1));
        scene = new LinearLayout(c);
        scene.setOrientation(LinearLayout.VERTICAL);
        scene.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        scene.setPadding(dp(12), dp(12), dp(12), dp(12));
        addView(scene, new LayoutParams(-1, -2, Gravity.CENTER_VERTICAL));
        message = label(c, "", 16, Theme.getColor(Theme.key_chat_messageTextOut, resources));
        message.setPadding(dp(14), dp(10), dp(14), dp(10));
        message.setMinimumHeight(dp(48));
        message.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        message.setBackground(NebulaLens.control(Theme.getColor(Theme.key_chat_outBubble, resources), 18));
        updateMessage();
    }

    private static TextView label(Context c, CharSequence content, int size, int color) {
        TextView view = new TextView(c);
        view.setText(content);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setGravity(Gravity.CENTER);
        return view;
    }

    @Override protected void onMeasure(int w, int h) {
        super.onMeasure(w, h);
        // A single match-parent child inside a wrap-content FrameLayout may retain height 0.
        wallpaper.measure(MeasureSpec.makeMeasureSpec(getMeasuredWidth(), MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(getMeasuredHeight(), MeasureSpec.EXACTLY));
    }

    private void updateMessage() {
        String body = translated ? text("See you tonight?", "Увидимся вечером?")
                : text("Увидимся вечером?", "See you tonight?");
        if (reaction != null) body += "  " + reaction;
        message.setText(Emoji.replaceEmoji(body, message.getPaint().getFontMetricsInt(), false));
    }

    static View entry(Context c, BaseFragment host) {
        NebulaMenuPreview sample = new NebulaMenuPreview(c, host);
        sample.setMinimumHeight(dp(158));
        sample.scene.addView(sample.message, new LinearLayout.LayoutParams(-2, -2));
        String hint = text("Нажмите или удерживайте сообщение", "Tap or hold the message");
        TextView caption = label(c, hint, 13, Color.WHITE);
        caption.setBackground(NebulaLens.control(0x9e131d28, 16));
        caption.setPadding(dp(12), dp(5), dp(12), dp(5));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.topMargin = dp(18);
        p.gravity = Gravity.CENTER_HORIZONTAL;
        sample.scene.addView(caption, p);
        sample.message.setContentDescription(hint);
        bind(sample.message, host);
        bind(caption, host);
        LinearLayout.LayoutParams layout = new LinearLayout.LayoutParams(-1, -2);
        layout.bottomMargin = dp(10);
        sample.setLayoutParams(layout);
        return sample;
    }

    static void bind(View bubble, BaseFragment host) {
        bubble.setOnClickListener(v -> open(host, false));
        bubble.setOnLongClickListener(v -> { open(host, false); return true; });
    }

    interface Arrange { void edit(String emoji); }

    static View reactions(Context c, BaseFragment host, Arrange arrange) {
        NebulaMenuPreview sample = new NebulaMenuPreview(c, host);
        sample.scene.addView(sample.reactionStrip(arrange), new LinearLayout.LayoutParams(-2, -2));
        sample.scene.addView(sample.message, gap());
        sample.message.setContentDescription(text("Попробовать меню сообщения", "Try the message menu"));
        bind(sample.message, host);
        return sample;
    }

    private static LinearLayout.LayoutParams gap() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.topMargin = dp(6);
        return lp;
    }

    private View reactionStrip(Arrange arrange) {
        Context c = getContext();
        HorizontalScrollView bar = new HorizontalScrollView(c);
        bar.setHorizontalScrollBarEnabled(false);
        bar.setBackground(glass());
        bar.setClipToOutline(true);
        LinearLayout row = new LinearLayout(c);
        row.setPadding(dp(4), 0, dp(4), 0);
        ArrayList<String> reactions = NebulaQuickReactions.previewOrder(account);
        boolean custom = !reactions.isEmpty();
        if (!custom) reactions.addAll(Arrays.asList("❤️", "👍", "🔥", "🥰", "👏", "😁"));
        for (String emoji : reactions) {
            TextView button = label(c, "", NebulaQuickReactions.large(account) ? 28 : 23, NebulaTheme.of(c).onSurface());
            button.setText(Emoji.replaceEmoji(emoji, button.getPaint().getFontMetricsInt(), false));
            button.setContentDescription(emoji);
            if (custom && arrange != null) {
                button.setOnLongClickListener(v -> { arrange.edit(emoji); return true; });
            }
            if (emoji.equals(reaction)) {
                button.setSelected(true);
                button.setBackground(NebulaLens.control(NebulaTheme.stateLayer(NebulaTheme.of(c).primary(), .22f), 24));
            }
            button.setOnClickListener(v -> {
                reaction = emoji.equals(reaction) ? null : emoji;
                updateMessage();
                for (int i = 0; i < row.getChildCount(); i++) {
                    View item = row.getChildAt(i);
                    boolean active = reaction != null && item == v;
                    item.setSelected(active);
                    item.setBackground(active ? NebulaLens.control(NebulaTheme.stateLayer(
                            NebulaTheme.of(c).primary(), .22f), 24) : null);
                }
                NebulaHaptics.tick(v);
            });
            row.addView(button, new LinearLayout.LayoutParams(dp(46), dp(48)));
        }
        bar.addView(row);
        return bar;
    }

    private GradientDrawable glass() {
        return NebulaLens.control(NebulaTheme.stateLayer(NebulaMenuStyle.surface(resources),
                Math.max(.80f, NebulaMenuStyle.opacity())), NebulaMenuStyle.radius() / AndroidUtilities.density);
    }

    static NebulaMenuPreview catalog(Context c, BaseFragment host) {
        return new NebulaMenuPreview(c, host);
    }

    /** In the catalog the menu is scrollable separately and the quick row stays visible. */
    void refresh(Pick onPick, int changed) {
        int offset = list == null ? 0 : list.getScrollY();
        scene.removeAllViews();
        setBlur(NebulaAppearance.messageMenuBlur());
        showPanel(new NebulaMenuCatalog.Sample(true, false), NebulaMessageMenuSplit.enabled(),
                NebulaMessageMenuSettings.enabled("compact", false), dp(210), onPick);
        ScrollView owner = list;
        LinearLayout group = (LinearLayout) owner.getChildAt(0);
        owner.post(() -> {
            if (owner != list) return;
            View selected = group.findViewWithTag(Integer.valueOf(changed));
            if (selected == null) owner.scrollTo(0, offset);
            else {
                owner.scrollTo(0, selected.getTop() - (owner.getHeight() - selected.getHeight()) / 2);
                if (NebulaMenuPop.enabled()) {
                    selected.setAlpha(.42f);
                    selected.animate().alpha(1f).setDuration(240).start();
                }
            }
        });
    }

    private void setBlur(boolean blur) {
        if (Build.VERSION.SDK_INT >= 31) {
            boolean active = blur && NebulaMenuBackdrop.canBlurSheet(wallpaper);
            float r = dp(Math.max(1f, NebulaGlass.blur()));
            wallpaper.setRenderEffect(active
                    ? android.graphics.RenderEffect.createBlurEffect(r, r, android.graphics.Shader.TileMode.CLAMP)
                    : null);
        }
    }

    private void showPanel(NebulaMenuCatalog.Sample sample, boolean split, boolean compact, int maxHeight, Pick pick) {
        Context c = getContext();
        int[] quick = NebulaMessageMenuSplit.row(sample.ids, split);
        panel = new LinearLayout(c);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackground(glass());
        panel.setClipToOutline(true);
        list = new ScrollView(c) {
            @Override protected void onMeasure(int w, int h) {
                int limit = Math.max(dp(82), maxHeight - (quick.length > 0 ? dp(49) : 0));
                if (MeasureSpec.getMode(h) != MeasureSpec.UNSPECIFIED) limit = Math.min(limit, MeasureSpec.getSize(h));
                super.onMeasure(w, MeasureSpec.makeMeasureSpec(limit, MeasureSpec.AT_MOST));
            }
            @Override public boolean dispatchTouchEvent(MotionEvent event) {
                if (event.getActionMasked() == MotionEvent.ACTION_DOWN && (canScrollVertically(-1) || canScrollVertically(1)))
                    getParent().requestDisallowInterceptTouchEvent(true);
                return super.dispatchTouchEvent(event);
            }
        };
        LinearLayout rows = new LinearLayout(c);
        rows.setOrientation(LinearLayout.VERTICAL);
        int color = NebulaMenuStyle.foreground(NebulaTheme.of(c).onSurface(), resources);
        for (int n = 0; n < sample.ids.size(); n++) {
            if (NebulaMessageMenuSplit.contains(quick, n)) continue;
            int id = sample.ids.get(n);
            int tint = id == 1 ? Theme.getColor(Theme.key_text_RedRegular, resources) : color;
            LinearLayout row = new LinearLayout(c);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(dp(compact ? 48 : 54));
            row.setTag(id);
            row.setPadding(dp(13), dp(6), dp(12), dp(6));
            row.setBackground(Theme.createRadSelectorDrawable(NebulaTheme.stateLayer(color, .12f), 8, 8));
            ImageView image = new ImageView(c);
            image.setImageResource(sample.icons.get(n));
            image.setColorFilter(tint);
            row.addView(image, new LinearLayout.LayoutParams(dp(23), dp(23)));
            TextView label = label(c, sample.labels.get(n), compact ? 14 : 16, tint);
            label.setPaddingRelative(dp(12), 0, 0, 0);
            label.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            row.addView(label, new LinearLayout.LayoutParams(0, -2, 1));
            row.setOnClickListener(v -> pick.show(id));
            rows.addView(row);
        }
        list.addView(rows);
        panel.addView(list, new LinearLayout.LayoutParams(-1, -2));
        if (quick.length > 0) {
            View separator = new View(c);
            separator.setBackgroundColor(NebulaTheme.stateLayer(color, .10f));
            panel.addView(separator, new LinearLayout.LayoutParams(-1, 1));
            panel.addView(NebulaMessageMenuSplit.create(c, quick, sample.icons, sample.labels,
                    resources, i -> pick.show(sample.ids.get(i))));
        }
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(-1, -2);
        size.setMarginStart(dp(14));
        if (scene.getChildCount() != 0) size.topMargin = dp(6);
        scene.addView(panel, size);
    }

    static void open(BaseFragment host, boolean guide) {
        Context c = host.getParentActivity();
        if (c == null) return;
        LinearLayout body = NebulaFormUi.column(c);
        NebulaAiPanelUi.addDragHandle(body, host.getResourceProvider(), 10);
        NebulaMenuPreview sample = new NebulaMenuPreview(c, host);
        body.addView(sample, new LinearLayout.LayoutParams(-1, -2));
        NebulaTheme theme = NebulaTheme.of(c);
        TextView title = label(c, "", 19, theme.onSurface());
        title.setTypeface(AndroidUtilities.bold());
        title.setPadding(0, dp(14), 0, dp(4));
        body.addView(title);
        TextView note = label(c, "", 15, theme.onSurfaceVariant());
        note.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
        note.setPadding(dp(10), dp(4), dp(10), dp(10));
        body.addView(note);
        NebulaButton next = NebulaFormUi.primary(c, "", null);
        NebulaButton back = new NebulaButton(c, NebulaButton.STYLE_TEXT);
        body.addView(next);
        body.addView(back, new LinearLayout.LayoutParams(-1, -2));
        BottomSheet sheet = new BottomSheet.Builder(c, false, host.getResourceProvider())
                .setCustomView(NebulaAiPanelUi.scroll(c, body)).create();

        class Steps {
            void page(int step) {
                boolean tour = step < 3;
                boolean compact = tour ? step == 2 : NebulaMessageMenuSettings.enabled("compact", false);
                boolean split = tour ? step == 2 : NebulaMessageMenuSplit.enabled();
                String[] headings = {text("Меню в стиле iOS", "iOS-style menu"),
                        text("Касание и удержание", "Tap and hold"), text("Быстрые действия", "Quick actions"),
                        text("Ваше меню", "Your menu")};
                String[] hints = {text("Нажмите на реакцию над сообщением", "Try a reaction above the message"),
                        text("Коснитесь сообщения или удерживайте его, чтобы открыть меню",
                                "Tap or hold the message to open the menu"),
                        text("Зажмите значок внизу, чтобы увидеть его название",
                                "Hold a shortcut to see its name"),
                        text("Пробуйте на этом примере. В чате ничего не изменится",
                                "Try it here. Nothing changes in your chats")};
                title.setText(headings[step]);
                note.setText(hints[step]);
                sample.scene.removeAllViews();
                sample.setBlur(tour || NebulaAppearance.messageMenuBlur());
                sample.panel = null;
                sample.scene.addView(sample.reactionStrip(null), new LinearLayout.LayoutParams(-2, -2));
                sample.scene.addView(sample.message, gap());
                Runnable show = () -> {
                    if (sample.panel == null) {
                        int height = tour ? dp(225) : Math.min(dp(370),
                                AndroidUtilities.displaySize.y * NebulaMessageMenuSettings.heightPercent() / 100);
                        sample.showPanel(new NebulaMenuCatalog.Sample(false, tour), split, compact, height, id -> {
                            if (id == 29) {
                                sample.translated = !sample.translated;
                                sample.updateMessage();
                            }
                            note.setText(text("В примере выбрано: ", "Selected in example: ") + NebulaMenuCatalog.label(id));
                        });
                    }
                    boolean above = !tour && !NebulaAppearance.messageMenuBelow();
                    if (above && sample.scene.indexOfChild(sample.panel) != 0) {
                        sample.scene.removeView(sample.panel);
                        LinearLayout.LayoutParams size = (LinearLayout.LayoutParams) sample.panel.getLayoutParams();
                        size.topMargin = 0;
                        size.bottomMargin = dp(6);
                        sample.scene.addView(sample.panel, 0, size);
                    }
                    sample.panel.setVisibility(VISIBLE);
                    if (NebulaMenuPop.enabled()) {
                        View target = sample.panel;
                        target.post(() -> {
                            if (target == sample.panel && target.isAttachedToWindow())
                                NebulaMenuPop.animateIn(target, target.getWidth() * .76f, above ? target.getHeight() : 0f);
                        });
                    }
                };
                sample.message.setOnClickListener(v -> show.run());
                sample.message.setOnLongClickListener(v -> { show.run(); return true; });
                sample.message.setContentDescription(hints[1]);
                sample.setMinimumHeight(tour ? dp(360) : 0);
                if (step != 1) show.run();
                next.setText(tour ? step == 2 ? text("Попробовать своё меню", "Try my menu")
                        : text("Дальше", "Next") + "  " + (step + 1) + "/3" : text("Готово", "Done"));
                next.setOnClickListener(v -> { if (tour) page(step + 1); else sheet.dismiss(); });
                back.setVisibility(guide && step > 0 ? VISIBLE : GONE);
                back.setText(text("Назад", "Back"));
                back.setOnClickListener(v -> page(Math.max(0, step - 1)));
                sample.swipe = guide ? direction -> page(Math.max(0, Math.min(3, step + direction))) : null;
            }
        }
        new Steps().page(guide ? 0 : 3);
        host.showDialog(sheet);
    }

    private Pick swipe;
    private float downX, downY;

    @Override public boolean onInterceptTouchEvent(MotionEvent e) {
        if (swipe == null) return false;
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            downX = e.getX();
            downY = e.getY();
        }
        return e.getActionMasked() == MotionEvent.ACTION_MOVE && Math.abs(e.getX() - downX) >
                Math.max(ViewConfiguration.get(getContext()).getScaledTouchSlop(), Math.abs(e.getY() - downY) * 2f);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (swipe == null) return super.onTouchEvent(e);
        if (e.getActionMasked() == MotionEvent.ACTION_UP && Math.abs(e.getX() - downX) > dp(46)) {
            swipe.show(e.getX() < downX ? 1 : -1);
        }
        return true;
    }
}
