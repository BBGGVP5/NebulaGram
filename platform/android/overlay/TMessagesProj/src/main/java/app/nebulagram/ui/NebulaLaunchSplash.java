package app.nebulagram.ui;

import android.app.Activity;
import android.os.Build;

import org.telegram.messenger.R;
import org.telegram.ui.LauncherIconController.LauncherIcon;

/** Bind Android's system splash to the applied icon, never to the picker's live preview. */
public final class NebulaLaunchSplash {
    private NebulaLaunchSplash() { }

    private static LauncherIcon synced;

    /** Also picks up an alias chosen before installing the splash-aware version. */
    public static void restore(Activity activity) {
        if (Build.VERSION.SDK_INT >= 31 && synced == null) {
            apply(activity, NebulaBrandPalette.current());
        }
    }

    public static void apply(Activity activity, LauncherIcon icon) {
        if (Build.VERSION.SDK_INT < 31 || activity == null || activity.isFinishing()
                || activity.isDestroyed() || icon == null || icon == synced) return;
        try {
            activity.getSplashScreen().setSplashScreenTheme(theme(icon));
            synced = icon;
        } catch (RuntimeException ignored) {
            // OEMs may reject a splash override. Leave the working launcher alias alone.
            synced = null;
        }
    }

    private static int theme(LauncherIcon icon) {
        switch (icon) {
            case NEWYEAR: return R.style.NebulaSplashNewyear;
            case VINTAGE: return R.style.NebulaSplashOcean;
            case AQUA: return R.style.NebulaSplashAurora;
            case PREMIUM: return R.style.NebulaSplashSunset;
            case TURBO: return R.style.NebulaSplashGraphite;
            case NOX: return R.style.NebulaSplashPearl;
            case INK: return R.style.NebulaSplashInk;
            case PAPER: return R.style.NebulaSplashPaper;
            case MINT: return R.style.NebulaSplashMint;
            case LAVENDER: return R.style.NebulaSplashLavender;
            case TANGERINE: return R.style.NebulaSplashTangerine;
            case ROSE: return R.style.NebulaSplashRose;
            case ORBIT: return R.style.NebulaSplashOrbit;
            case BLUEPRINT: return R.style.NebulaSplashBlueprint;
            case NOVA: return R.style.NebulaSplashNova;
            case MONOGRAM: return R.style.NebulaSplashMonogram;
            case SNOWFALL: return R.style.NebulaSplashSnowfall;
            default: return R.style.NebulaSplashBlue;
        }
    }
}
