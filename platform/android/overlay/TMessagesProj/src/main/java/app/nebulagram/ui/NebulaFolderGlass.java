package app.nebulagram.ui;

import android.os.Build;
import org.telegram.messenger.SharedConfig;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.blur3.drawable.color.BlurredBackgroundProvider;
import org.telegram.ui.Components.blur3.drawable.color.BlurredBackgroundProviderBuilder;

/** A light tint over captured chats, not the opaque color of the top toolbar. */
public final class NebulaFolderGlass {
    private NebulaFolderGlass() { }

    public static BlurredBackgroundProvider provider(Theme.ResourcesProvider resources) {
        return new BlurredBackgroundProviderBuilder(resources)
                .setBackgroundColor((r, dark) -> {
                    int color = Theme.getColor(Theme.key_windowBackgroundWhite, r);
                    boolean fallback = Build.VERSION.SDK_INT < 31 || !SharedConfig.chatBlurEnabled() || NebulaGlass.reduced();
                    // A nearly transparent strip lets bright avatars split the selector at its edge.
                    return Theme.multAlpha(color | 0xff000000, fallback ? .94f : dark ? .58f : .68f);
                })
                .setStrokeColorTop(0, 0)
                .setStrokeColorBottom(0, 0)
                .setStrokeWidth(0, 0)
                .setShadowColor(0, 0)
                .setShadowLayer(0, 0, 0)
                .build();
    }
}
