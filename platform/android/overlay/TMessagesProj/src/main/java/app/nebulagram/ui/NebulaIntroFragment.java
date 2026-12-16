package app.nebulagram.ui;

import android.content.Context;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.BaseFragment;

/** A short, native tour of features NebulaGram actually has before sign-in. */
public class NebulaIntroFragment extends BaseFragment {
    private static final int[] TITLES = {
            R.string.NebulaAuthWelcomeTitle, R.string.NebulaIntroDesignTitle,
            R.string.NebulaIntroPrivacyTitle, R.string.NebulaIntroAITitle,
            R.string.NebulaIntroLinkTitle
    };
    private static final int[] SUBTITLES = {
            R.string.NebulaAuthWelcomeSubtitle, R.string.NebulaIntroDesignSubtitle,
            R.string.NebulaIntroPrivacySubtitle, R.string.NebulaIntroAISubtitle,
            R.string.NebulaIntroLinkSubtitle
    };
    private int page;
    private NebulaTheme theme;
    private NebulaIntroArt art;
    private TextView title;
    private TextView subtitle;
    private NebulaButton next;
    private NebulaButton language;
    private NebulaButton skip;
    private NebulaButton previous;
    private LinearLayout actions;
    private LinearLayout secondaryActions;
    private View progress;
    private Runnable onContinue;
    private String displayedLanguage;

    public static boolean shouldShow() { return true; }

    public NebulaIntroFragment onContinue(Runnable action) {
        onContinue = action;
        return this;
    }

    @Override
    public void onResume() {
        super.onResume();
        if (title != null) {
            refreshTheme();
            art.setAnimated(motionAllowed());
            art.setForeground(true);
            language.setText(LocaleController.getString(R.string.NebulaChangeLanguage));
            language.setContentDescription(language.getText());
            previous.setText(NebulaText.text("Назад", LocaleController.getString(R.string.Back)));
            skip.setText(LocaleController.getString(R.string.NebulaIntroSkip));
            displayedLanguage = null;
            showPage(page);
        }
    }

    @Override public void onPause() {
        if (art != null) art.setForeground(false);
        super.onPause();
    }

    @Override public boolean onBackPressed(boolean invoked) {
        if (!super.onBackPressed(invoked)) return false;
        if (page == 0) return true;
        if (invoked) showPage(page - 1);
        return false;
    }

    private static boolean motionAllowed() {
        return NebulaGlass.animations() && !NebulaGlass.reduced()
                && (android.os.Build.VERSION.SDK_INT < 26 || android.animation.ValueAnimator.areAnimatorsEnabled());
    }

    @Override
    public View createView(Context context) {
        actionBar.setAddToContainer(false);
        actionBar.setVisibility(View.GONE);
        NebulaOnboardingLayout root = new NebulaOnboardingLayout(context);

        theme = NebulaTheme.of(context);
        progress = null;
        art = new NebulaIntroArt(context);
        art.setAnimated(motionAllowed());
        root.content.addView(art, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        title = text(context, 30, theme.onSurface(), true);
        title.setLetterSpacing(-0.032f);
        if (android.os.Build.VERSION.SDK_INT >= 28) title.setAccessibilityHeading(true);
        title.setGravity(Gravity.CENTER_HORIZONTAL);
        title.setIncludeFontPadding(false);
        LinearLayout.LayoutParams titleParams = width();
        titleParams.topMargin = NebulaLoginStyle.compact(20);
        root.content.addView(title, titleParams);

        subtitle = text(context, 16, NebulaOrbitAuthView.copy(theme.isDark()), false);
        subtitle.setLineSpacing(AndroidUtilities.dp(4), 1f);
        subtitle.setGravity(Gravity.CENTER_HORIZONTAL);
        subtitle.setIncludeFontPadding(false);
        LinearLayout.LayoutParams subtitleParams = width();
        subtitleParams.topMargin = AndroidUtilities.dp(10);
        subtitleParams.leftMargin = subtitleParams.rightMargin = AndroidUtilities.dp(8);
        root.content.addView(subtitle, subtitleParams);

        // One stable caption footprint across the five scenes. A narrower viewport
        // may grow beyond the minimum and the native ScrollView remains available.
        subtitle.setMinLines(4);
        next = new NebulaButton(context, NebulaButton.STYLE_FILLED);
        NebulaOnboardingLayout.action(next);
        NebulaOrbitAuthView.action(next,theme.isDark());
        next.setOnClickListener(v -> {
            if (page < TITLES.length - 1) showPage(page + 1);
            else continueToSignIn();
        });
        root.actions.addView(next);
        root.content.setGravity(Gravity.TOP);
        root.content.setPadding(0, NebulaLoginStyle.compact(12), 0, NebulaLoginStyle.compact(8));
        root.setOnSwipeListener(direction -> showPage(Math.max(0,
                Math.min(TITLES.length - 1, page + direction))));
        language = new NebulaButton(context, NebulaButton.STYLE_TEXT);
        language.setText(LocaleController.getString(R.string.NebulaChangeLanguage));
        language.setContentDescription(LocaleController.getString(R.string.NebulaChangeLanguage));
        language.setOnClickListener(v -> presentFragment(new NebulaLanguageFragment()));
        skip = new NebulaButton(context, NebulaButton.STYLE_TEXT);
        skip.setText(LocaleController.getString(R.string.NebulaIntroSkip));
        skip.setOnClickListener(v -> continueToSignIn());
        previous = new NebulaButton(context, NebulaButton.STYLE_TEXT);
        previous.setText(NebulaText.text("Назад", LocaleController.getString(R.string.Back)));
        previous.setOnClickListener(v -> showPage(Math.max(0, page - 1)));
        secondaryActions = new LinearLayout(context);
        secondaryActions.setOrientation(LinearLayout.HORIZONTAL);
        secondaryActions.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams secondaryParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        secondaryParams.topMargin = AndroidUtilities.dp(6);
        secondaryActions.setLayoutParams(secondaryParams);
        root.actions.addView(secondaryActions);
        addSecondary(previous);
        addSecondary(language);
        addSecondary(skip);
        actions = root.actions;
        root.installOrbit(art);
        showPage(page);
        fragmentView = root;
        return root;
    }

    private void refreshTheme() {
        theme=NebulaTheme.of(title.getContext());
        art.refreshColors();
        title.setTextColor(theme.onSurface());
        subtitle.setTextColor(NebulaOrbitAuthView.copy(theme.isDark()));
        NebulaOrbitAuthView.action(next,theme.isDark());
        for (NebulaButton button : new NebulaButton[]{language,skip,previous})
            button.setTextColor(theme.onSurface());
    }

    private void showPage(int index) {
        String currentLanguage = LocaleController.getInstance().getCurrentLocale().getLanguage();
        if (index == page && title.getText().length() > 0
                && currentLanguage.equals(displayedLanguage)) return;
        displayedLanguage = currentLanguage;
        int previousPage = page;
        page = index;
        int direction = Integer.compare(index, previousPage);
        boolean animate = direction != 0 && motionAllowed();
        art.setAnimated(motionAllowed());
        art.setPage(index);
        String message = index == 0 ? NebulaText.text("Добро пожаловать в NebulaGram", "Welcome to NebulaGram") : LocaleController.getString(TITLES[index]);
        title.setText(index == 0 ? highlight(message, "NebulaGram", theme.primary()) : message);
        subtitle.setText(LocaleController.getString(SUBTITLES[index]));
        // Join the scene's settling movement. The illustration itself is never
        // translated as a card and neighboring labels don't slide across it.
        appear(title, animate, 0);
        appear(subtitle, animate, 60);
        next.setText(LocaleController.getString(index == TITLES.length - 1
                ? R.string.NebulaAuthStart : R.string.NebulaIntroNext));
        skip.setText(LocaleController.getString(R.string.NebulaIntroSkip));
        previous.setVisibility(index == 0 ? View.GONE : View.VISIBLE);
        language.setVisibility(index == 0 ? View.VISIBLE : View.GONE);
        skip.setVisibility(index > 0 && index < TITLES.length - 1 ? View.VISIBLE : View.INVISIBLE);
        if (index == 0) {
            skip.setVisibility(View.VISIBLE);
            skip.setText(NebulaText.text("Войти", "Sign in"));
            next.setText(NebulaText.text("О приложении", "Explore NebulaGram"));
            setSecondaryParams(language, true, false);
            setSecondaryParams(skip, true, false);
        } else if (index == TITLES.length - 1) {
            skip.setVisibility(View.GONE);
            setSecondaryParams(previous, false, true);
        } else {
            setSecondaryParams(previous, true, false);
            setSecondaryParams(skip, true, false);
        }
        if (progress == null) {
            progress = dots(actions.getContext(), index);
            actions.addView(progress, 0);
        }
        LinearLayout row=(LinearLayout)progress;
        for (int i=0;i<row.getChildCount();i++) {
            android.widget.FrameLayout target=(android.widget.FrameLayout)row.getChildAt(i);
            target.setContentDescription(LocaleController.getString(TITLES[i]) + ", " + (i + 1) + " / " + TITLES.length);
            target.setSelected(index==i);
            View dot=target.getChildAt(0);
            ((android.graphics.drawable.GradientDrawable) dot.getBackground()).setColor(
                    i == index ? theme.primary() : NebulaTheme.stateLayer(theme.onSurface(),.34f));
            dot.animate().cancel();
            float scale=i==index ? 1f : .27f;
            if(animate)dot.animate().scaleX(scale).setDuration(320).start();
            else dot.setScaleX(scale);
        }
        title.announceForAccessibility(title.getText());
    }

    private static void appear(View label, boolean animate, long delay) {
        label.animate().cancel();
        label.setAlpha(animate ? .20f : 1f);
        label.setTranslationY(animate ? AndroidUtilities.dp(11) : 0);
        if (animate) label.animate().alpha(1).translationY(0).setStartDelay(delay).setDuration(380)
                .setInterpolator(org.telegram.ui.Components.CubicBezierInterpolator.EASE_OUT_QUINT).start();
    }

    /** Тот же вид шагов, что и на экранах входа: вытянутая текущая полоска. */
    private View dots(Context context, int selected) {
        LinearLayout row = new LinearLayout(context); row.setGravity(Gravity.CENTER);
        row.setPadding(0, 0, 0, AndroidUtilities.dp(6));
        for (int i=0;i<TITLES.length;i++) {
            View dot = new View(context);
            android.graphics.drawable.GradientDrawable shape = new android.graphics.drawable.GradientDrawable();
            shape.setCornerRadius(AndroidUtilities.dp(3));
            shape.setColor(theme.primary());
            dot.setBackground(shape);
            android.widget.FrameLayout target = new android.widget.FrameLayout(context);
            target.addView(dot, new android.widget.FrameLayout.LayoutParams(
                    AndroidUtilities.dp(24), AndroidUtilities.dp(6), Gravity.CENTER));
            row.addView(target, new LinearLayout.LayoutParams(AndroidUtilities.dp(40), AndroidUtilities.dp(44)));
            final int pageIndex = i;
            target.setSelected(selected == i);
            target.setOnClickListener(v -> showPage(pageIndex));
            target.setFocusable(true);
        }
        return row;
    }

    private void addSecondary(NebulaButton button) {
        button.setTextColor(theme.onSurface());
        button.setSingleLine(false);
        button.setMaxLines(2);
        button.setPadding(AndroidUtilities.dp(5), 0, AndroidUtilities.dp(5), 0);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, AndroidUtilities.dp(44));
        params.leftMargin = params.rightMargin = AndroidUtilities.dp(4);
        secondaryActions.addView(button, params);
    }

    private void setSecondaryParams(NebulaButton button, boolean weighted, boolean centered) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                weighted ? 0 : ViewGroup.LayoutParams.WRAP_CONTENT,
                AndroidUtilities.dp(44), weighted ? 1f : 0f);
        params.leftMargin = params.rightMargin = AndroidUtilities.dp(4);
        if (centered) {
            params.gravity = Gravity.CENTER_HORIZONTAL;
        }
        button.setLayoutParams(params);
    }

    private void continueToSignIn() {
        ApplicationLoader.applicationContext.getSharedPreferences("nebulagram", 0)
                .edit().putBoolean("intro_seen", true).apply();
        if (onContinue != null) onContinue.run();
        else presentFragment(new NebulaConnectFragment(), true);
    }

    /** Красит название акцентом: тем же приёмом, что и заголовок приветствия. */
    static CharSequence highlight(String message, String word, int color) {
        SpannableStringBuilder highlighted = new SpannableStringBuilder(message);
        int at = message.indexOf(word);
        if (at >= 0) {
            highlighted.setSpan(new ForegroundColorSpan(color), at, at + word.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return highlighted;
    }

    static TextView text(Context context, float size, int color, boolean bold) {
        TextView view = new TextView(context);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
        view.setTextColor(color);
        view.setLineSpacing(AndroidUtilities.dp(2), 1f);
        view.setGravity(Gravity.START);
        if (bold) view.setTypeface(AndroidUtilities.bold());
        return view;
    }

    static LinearLayout.LayoutParams width() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    @Override
    public boolean isLightStatusBar() { return theme != null && !theme.isDark(); }
}
