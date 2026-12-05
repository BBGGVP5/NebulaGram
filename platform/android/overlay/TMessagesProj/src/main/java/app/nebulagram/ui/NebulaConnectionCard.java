package app.nebulagram.ui;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.graphics.ColorUtils;

import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.BaseFragment;

import app.nebulagram.nebulalink.NebulaLink;

/**
 * The connection hero card: tunnel status, active server + live latency,
 * status pill, and the primary connect/disconnect button.
 *
 * <p>Reads {@code tunnel.status} directly so a tunnel toggled from anywhere —
 * a deep link, quick toggle, or reconnect — stays in sync.
 */
public class NebulaConnectionCard extends LinearLayout {

    private final NebulaTheme theme;
    private final BaseFragment host;

    private final View badgeHalo;
    private final ImageView badge;
    private final TextView state;
    private final TextView detail;
    private final TextView statusPill;
    private final NebulaButton action;

    private JSONObject lastStatus;
    private boolean connected;
    private boolean busy;
    private final GradientDrawable statusBackground = new GradientDrawable();
    private final NebulaLink.StatusListener statusListener = this::render;
    private ObjectAnimator pulseAnimator;

    public NebulaConnectionCard(@NonNull Context context, BaseFragment host) {
        super(context);
        this.host = host;
        this.theme = NebulaTheme.of(context);

        setOrientation(VERTICAL);
        statusBackground.setOrientation(GradientDrawable.Orientation.TL_BR);
        statusBackground.setCornerRadius(NebulaShape.radius(24));
        setBackground(statusBackground);
        setPadding(AndroidUtilities.dp(18), AndroidUtilities.dp(18),
                AndroidUtilities.dp(18), AndroidUtilities.dp(18));

        LinearLayout header = new LinearLayout(context);
        header.setOrientation(HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        FrameLayout badgeWrap = new FrameLayout(context);
        badgeHalo = new View(context);
        badgeWrap.addView(badgeHalo, new FrameLayout.LayoutParams(
                AndroidUtilities.dp(56), AndroidUtilities.dp(56), Gravity.CENTER));

        badge = new ImageView(context);
        badge.setImageResource(R.drawable.nebula_link_shield);
        badge.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        badge.setPadding(AndroidUtilities.dp(10), AndroidUtilities.dp(10),
                AndroidUtilities.dp(10), AndroidUtilities.dp(10));
        badgeWrap.addView(badge, new FrameLayout.LayoutParams(
                AndroidUtilities.dp(46), AndroidUtilities.dp(46), Gravity.CENTER));
        header.addView(badgeWrap, new LayoutParams(AndroidUtilities.dp(56), AndroidUtilities.dp(56)));

        LinearLayout labels = new LinearLayout(context);
        labels.setOrientation(VERTICAL);

        state = new TextView(context);
        state.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        state.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        state.setTypeface(AndroidUtilities.bold());
        state.setSingleLine(true);
        state.setEllipsize(TextUtils.TruncateAt.END);
        labels.addView(state, new LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        detail = new TextView(context);
        detail.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        detail.setTextColor(theme.onSurfaceVariant());
        detail.setMaxLines(2);
        detail.setEllipsize(TextUtils.TruncateAt.END);
        LayoutParams detailParams = new LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        detailParams.topMargin = AndroidUtilities.dp(2);
        labels.addView(detail, detailParams);

        LayoutParams labelParams = new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        labelParams.setMarginStart(AndroidUtilities.dp(14));
        header.addView(labels, labelParams);

        statusPill = new TextView(context);
        statusPill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        statusPill.setTypeface(AndroidUtilities.bold());
        statusPill.setSingleLine(true);
        statusPill.setPadding(AndroidUtilities.dp(10), AndroidUtilities.dp(5),
                AndroidUtilities.dp(10), AndroidUtilities.dp(5));
        LayoutParams pillParams = new LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pillParams.setMarginStart(AndroidUtilities.dp(8));
        header.addView(statusPill, pillParams);

        addView(header, new LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        action = new NebulaButton(context, NebulaButton.STYLE_FILLED);
        action.setOnClickListener(v -> toggle());
        action.setSingleLine(false);
        action.setMaxLines(2);
        action.setMinHeight(AndroidUtilities.dp(50));
        LayoutParams actionParams = new LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        actionParams.topMargin = AndroidUtilities.dp(18);
        addView(action, actionParams);

        render(null);
        refresh();
    }

    /** Asks the core where the tunnel currently stands. */
    public void refresh() {
        NebulaLink.call("tunnel.status", null, result -> { if (result.ok) render(result.data); });
    }

    private void toggle() {
        if (busy) {
            return;
        }
        busy = true;
        action.setEnabled(false);
        action.setAlpha(.65f);
        action.setText(NebulaText.text("Подождите…", "Please wait…"));

        NebulaLink.call(connected ? "tunnel.stop" : "tunnel.start", null, result -> {
            busy = false;
            if (result.ok) {
                render(result.data);
            } else {
                render(lastStatus);
                detail.setVisibility(VISIBLE);
                // Errors can contain subscription credentials: never echo raw core output.
                detail.setText(NebulaText.text("Не удалось выполнить действие. Проверьте сервер и повторите.",
                        "Could not complete the action. Check the server and try again."));
            }
        });
    }

    private void render(JSONObject status) {
        lastStatus = status;
        String phase = status == null ? "disconnected" : status.optString("state", "disconnected");
        connected = "connected".equals(phase);
        boolean connecting = "connecting".equals(phase);

        int accent = connected ? theme.success() : connecting ? 0xFFF5A623 : theme.primary();
        int cardBase = NebulaSettingsStyle.cardFillColor(getContext());
        if (connected || connecting) {
            statusBackground.setColors(new int[]{
                    ColorUtils.blendARGB(cardBase, accent, connected ? (theme.isDark() ? .16f : .10f) : (theme.isDark() ? .12f : .08f)),
                    cardBase
            });
            statusBackground.setStroke(Math.max(1, AndroidUtilities.dp(1)),
                    NebulaTheme.stateLayer(accent, connected ? .34f : .22f));
        } else {
            statusBackground.setColors(new int[]{cardBase, cardBase});
            int stroke = NebulaSettingsStyle.cardStrokeColor(getContext());
            statusBackground.setStroke(Color.alpha(stroke) > 0 ? Math.max(1, AndroidUtilities.dp(0.5f)) : 0, stroke);
        }

        GradientDrawable haloBg = new GradientDrawable();
        haloBg.setShape(GradientDrawable.RECTANGLE);
        haloBg.setCornerRadius(NebulaShape.radius(20));
        haloBg.setColor(NebulaTheme.stateLayer(accent, connected ? .20f : .11f));
        badgeHalo.setBackground(haloBg);

        int badgeEnd = ColorUtils.blendARGB(accent, Color.BLACK, theme.isDark() ? .20f : .14f);
        GradientDrawable badgeBg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR, new int[]{accent, badgeEnd});
        badgeBg.setCornerRadius(NebulaShape.radius(15));
        badge.setBackground(badgeBg);
        badge.setColorFilter(0xFFFFFFFF, PorterDuff.Mode.SRC_IN);

        updatePulse(connected || connecting);

        state.setTextColor(connected ? accent : theme.onSurface());
        state.setText(LocaleController.getString(connected
                ? R.string.NebulaConnected
                : connecting ? R.string.NebulaConnecting : R.string.NebulaDisconnected));

        GradientDrawable pillBg = new GradientDrawable();
        pillBg.setCornerRadius(AndroidUtilities.dp(12));
        pillBg.setColor(NebulaTheme.stateLayer(accent, theme.isDark() ? .20f : .13f));
        statusPill.setBackground(pillBg);
        statusPill.setTextColor(accent);
        statusPill.setText(connected
                ? NebulaText.text("● Защищено", "● Protected")
                : connecting ? NebulaText.text("● Сеть…", "● Linking…")
                : NebulaText.text("Офлайн", "Offline"));

        JSONObject server = status == null ? null : status.optJSONObject("server");
        if (connected && server != null) {
            detail.setVisibility(VISIBLE);
            int latency = server.optInt("latency_ms");
            String name = NebulaLinkRow.serverLabel(server);
            detail.setTextColor(theme.success());
            detail.setText(NebulaLatency.isMeasured(latency, server.optLong("checked_at"))
                    ? name + " · " + NebulaLatency.format(latency, server.optString("latency_method"),
                            server.optLong("checked_at"), LocaleController.getString(R.string.NebulaMs), "", "") : name);
        } else if (connecting) {
            detail.setVisibility(VISIBLE);
            detail.setTextColor(theme.onSurfaceVariant());
            detail.setText(NebulaText.text("Устанавливаем защищённый канал…", "Establishing secure tunnel…"));
        } else {
            detail.setVisibility(VISIBLE);
            detail.setTextColor(theme.onSurfaceVariant());
            if (server != null) {
                String name = NebulaLinkRow.serverLabel(server);
                detail.setText(name != null && !name.isEmpty()
                        ? NebulaText.text("Сервер: ", "Server: ") + name
                        : NebulaText.text("Нажмите, чтобы включить туннель", "Tap to start the tunnel"));
            } else {
                detail.setText(NebulaText.text("Нажмите, чтобы включить туннель", "Tap to start the tunnel"));
            }
        }

        action.setEnabled(!busy);
        action.setAlpha(busy ? .65f : 1f);
        if (connected) {
            GradientDrawable disconnectBg = new GradientDrawable();
            disconnectBg.setCornerRadius(NebulaShape.radius(14));
            disconnectBg.setColor(NebulaTheme.stateLayer(theme.onSurface(), theme.isDark() ? .11f : .07f));
            disconnectBg.setStroke(Math.max(1, AndroidUtilities.dp(0.75f)),
                    NebulaTheme.stateLayer(theme.onSurface(), theme.isDark() ? .16f : .12f));
            action.setBackground(disconnectBg);
            action.setTextColor(theme.onSurface());
        } else {
            GradientDrawable connectBg = new GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    new int[]{theme.primary(), ColorUtils.blendARGB(theme.primary(), Color.BLACK, .10f)});
            connectBg.setCornerRadius(NebulaShape.radius(14));
            action.setBackground(connectBg);
            action.setTextColor(theme.onPrimary());
        }
        action.setText(busy ? NebulaText.text("Подождите…", "Please wait…") : LocaleController.getString(connected
                ? R.string.NebulaDisconnect : R.string.NebulaConnect));
    }

    private void updatePulse(boolean active) {
        if (!active || NebulaGlass.reduced() || !isAttachedToWindow()) {
            if (pulseAnimator != null) {
                pulseAnimator.cancel();
                pulseAnimator = null;
            }
            badgeHalo.setScaleX(1f);
            badgeHalo.setScaleY(1f);
            badgeHalo.setAlpha(1f);
            return;
        }
        if (pulseAnimator != null && pulseAnimator.isRunning()) return;
        pulseAnimator = ObjectAnimator.ofPropertyValuesHolder(
                badgeHalo,
                PropertyValuesHolder.ofFloat(View.SCALE_X, 0.96f, 1.12f),
                PropertyValuesHolder.ofFloat(View.SCALE_Y, 0.96f, 1.12f),
                PropertyValuesHolder.ofFloat(View.ALPHA, 0.85f, 0.25f));
        pulseAnimator.setDuration(1500);
        pulseAnimator.setRepeatCount(ValueAnimator.INFINITE);
        pulseAnimator.setRepeatMode(ValueAnimator.REVERSE);
        pulseAnimator.start();
    }

    /** Lets the host screen refresh the card after a change elsewhere. */
    public BaseFragment host() {
        return host;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        NebulaLink.addStatusListener(statusListener);
        refresh();
    }

    @Override
    protected void onDetachedFromWindow() {
        updatePulse(false);
        NebulaLink.removeStatusListener(statusListener);
        super.onDetachedFromWindow();
    }
}
