package app.nebulagram.ui;

import org.telegram.ui.Components.blur3.drawable.color.BlurredBackgroundColorProvider;

/** Profile controls share a shallow refraction with no lighting pass or painted rim. */
public interface NebulaProfileControl extends BlurredBackgroundColorProvider {
    static boolean enabled() {
        return NebulaProfileArt.iosProfile() && !NebulaExpressive.enabled();
    }

    @Override default int getShadowColor() { return 0; }
    @Override default int getStrokeColorTop() { return 0; }
    @Override default int getStrokeColorBottom() { return 0; }
}
