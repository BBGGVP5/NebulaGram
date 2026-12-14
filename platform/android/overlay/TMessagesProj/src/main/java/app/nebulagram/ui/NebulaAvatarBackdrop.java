package app.nebulagram.ui;

import org.telegram.ui.Components.BackupImageView;
import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;

/** The visible glass sits outside the avatar; use its actual corners, not a second circle. */
public final class NebulaAvatarBackdrop {
    private BlurredBackgroundDrawable material;
    private float topLeft, topRight, bottomRight, bottomLeft;

    public void apply(BlurredBackgroundDrawable drawable, BackupImageView avatar, int diameter) {
        int side = Math.min(avatar.getMeasuredWidth(), avatar.getMeasuredHeight());
        if (side <= 0 || diameter <= 0) return;
        // ImageReceiver owns the forum/story exceptions and the configured avatar shape.
        // Its TL, TR, BR, BL array is borrowed. Never round or modify the image itself.
        int[] corners = avatar.getRoundRadius();
        float half = diameter * .5f;
        float gap = Math.max(0f, (diameter - side) * .5f);
        float tl = Math.min(half, gap + corners[0]);
        float tr = Math.min(half, gap + corners[1]);
        float br = Math.min(half, gap + corners[2]);
        float bl = Math.min(half, gap + corners[3]);
        if (material == drawable && topLeft == tl && topRight == tr && bottomRight == br && bottomLeft == bl) return;
        material = drawable;
        topLeft = tl;
        topRight = tr;
        bottomRight = br;
        bottomLeft = bl;
        // This overload updates both the clipping path and the liquid shader radii.
        drawable.setRadius(tl, tr, br, bl, false);
    }
}
