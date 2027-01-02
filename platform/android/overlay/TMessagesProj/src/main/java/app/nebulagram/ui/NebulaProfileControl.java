package app.nebulagram.ui;

import org.telegram.ui.Components.blur3.drawable.color.BlurredBackgroundColorProvider;

/** Use a single inset profile lens instead of the ordinary menu stroke and shadow. */
public interface NebulaProfileControl extends BlurredBackgroundColorProvider {
    static boolean enabled() {
        return NebulaProfileArt.iosProfile() && !NebulaExpressive.enabled();
    }

    @Override default int getShadowColor() { return 0; }
    @Override default int getStrokeColorTop() { return 0; }
    @Override default int getStrokeColorBottom() { return 0; }
}
