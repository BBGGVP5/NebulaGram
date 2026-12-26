package app.nebulagram.ui;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.PorterDuff;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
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

import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.BaseFragment;

import app.nebulagram.nebulalink.NebulaLink;

/**
 * Live tunnel status, active server and primary connection action.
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
    private final NebulaButton action;

    private JSONObject lastStatus;
    private boolean connected;
    private boolean busy;
    private boolean connecting;
    private final NebulaLink.StatusListener statusListener = this::render;
    private ObjectAnimator pulseAnimator;

    public NebulaConnectionCard(@NonNull Context context, BaseFragment host) {
        super(context);
        this.host = host;
        this.theme = NebulaTheme.of(context);

        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER_HORIZONTAL);
        setPadding(AndroidUtilities.dp(6), AndroidUtilities.dp(16),
                AndroidUtilities.dp(6), AndroidUtilities.dp(28));

        FrameLayout badgeWrap = new FrameLayout(context);
        badgeHalo = new View(context);
        badgeWrap.addView(badgeHalo, new FrameLayout.LayoutParams(
                AndroidUtilities.dp(162), AndroidUtilities.dp(162), Gravity.CENTER));
        badge = new ImageView(context);
        badge.setScaleType(ImageView.ScaleType.FIT_CENTER);
        badgeWrap.addView(badge, new FrameLayout.LayoutParams(
                AndroidUtilities.dp(72), AndroidUtilities.dp(72), Gravity.CENTER));
        addView(badgeWrap, new LayoutParams(AndroidUtilities.dp(182), AndroidUtilities.dp(182)));

        state = new TextView(context);
        state.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26);
        state.setTextColor(theme.onSurface());
        state.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        state.setTypeface(AndroidUtilities.bold());
        state.setGravity(Gravity.CENTER);
        addView(state, fullWidth(16));

        detail = new TextView(context);
        detail.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        detail.setTextColor(theme.onSurfaceVariant());
        detail.setGravity(Gravity.CENTER);
        detail.setEllipsize(TextUtils.TruncateAt.END);
        addView(detail, fullWidth(8));

        action = new NebulaButton(context, NebulaButton.STYLE_FILLED);
        action.setOnClickListener(v -> toggle());
        action.setSingleLine(false);
        action.setMinHeight(AndroidUtilities.dp(58));
        action.setTextColor(0xFF082020);
        GradientDrawable mint = new GradientDrawable();
        mint.setColor(0xFF85FFDB);
        mint.setCornerRadius(AndroidUtilities.dp(60));
        action.setBackground(new RippleDrawable(ColorStateList.valueOf(0x24002020), mint, null));
        addView(action, fullWidth(32));
        render(null);
    }

    private LayoutParams fullWidth(int top) {
        LayoutParams params = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = AndroidUtilities.dp(top);
        return params;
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

        if (connected || connecting) {
            request("tunnel.stop");
            return;
        }
        // A first visit may have no selected server yet. A manual selection is
        // optional when the core is configured to choose a server on connect.
        NebulaLink.call("settings.get", null, settings -> {
            if (!isAttachedToWindow() || connected || connecting) {
                busy = false;
                render(lastStatus);
                return;
            }
            if (settings.ok && settings.data != null && settings.data.optString("selected_server_id").isEmpty()
                    && !settings.data.optBoolean("auto_select")) {
                busy = false;
                render(lastStatus);
                host.presentFragment(new NebulaServersFragment());
                return;
            }
            request("tunnel.start");
        });
    }

    private void request(String command) {
        NebulaLink.call(command, null, result -> {
            busy = false;
            if (result.ok) {
                render(result.data);
            } else {
                render(lastStatus);
                detail.setSingleLine(false);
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
        connecting = "connecting".equals(phase);

        int accent = connected ? (theme.isDark() ? 0xFF85FFDB : 0xFF006E5C)
                : connecting ? 0xFFF5A623 : theme.primary();
        GradientDrawable halo = new GradientDrawable();
        halo.setShape(GradientDrawable.OVAL);
        halo.setColor(NebulaTheme.stateLayer(accent, theme.isDark() ? .15f : .12f));
        badgeHalo.setBackground(halo);
        badge.setImageResource(connected ? R.drawable.nebula_link_checked : R.drawable.nebula_link_shield);
        badge.setColorFilter(accent, PorterDuff.Mode.SRC_IN);
        updatePulse(connecting);

        state.setText(LocaleController.getString(connected ? R.string.NebulaConnected
                : connecting ? R.string.NebulaConnecting : R.string.NebulaDisconnected));
        JSONObject server = status == null ? null : status.optJSONObject("server");
        String name = server == null ? "" : NebulaLinkRow.serverLabel(server);
        detail.setSingleLine(true);
        detail.setText(TextUtils.isEmpty(name) ? NebulaText.text("Только для Telegram", "Telegram only") : name);

        action.setEnabled(!busy);
        action.setAlpha(busy ? .65f : 1f);
        action.setText(busy ? NebulaText.text("Подождите…", "Please wait…")
                : LocaleController.getString(connected || connecting ? R.string.NebulaDisconnect : R.string.NebulaConnect));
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
