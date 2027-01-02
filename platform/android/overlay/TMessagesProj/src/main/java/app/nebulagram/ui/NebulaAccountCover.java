package app.nebulagram.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

import org.telegram.messenger.ImageLocation;
import org.telegram.ui.Components.BackupImageView;
import org.telegram.tlgen.TLGen_User;

/** Stationary image layer behind the scrolling identity block. The list owns all touches. */
public final class NebulaAccountCover extends BackupImageView {
    private final Paint veil = new Paint();
    private int page, edge;
    private long photoId = Long.MIN_VALUE;

    public NebulaAccountCover(Context context, int account) {
        super(context);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        getImageReceiver().setCurrentAccount(account);
        ColorMatrix matrix = new ColorMatrix();
        matrix.setSaturation(.46f);
        getImageReceiver().setColorFilter(new ColorMatrixColorFilter(matrix));
    }

    public void bind(int account, TLGen_User user) {
        long id = user == null || user.photo == null ? 0 : user.photo.photo_id;
        if (id == photoId) return;
        photoId = id;
        if (id == 0) {
            setImageDrawable(null);
        } else {
            setImage(ImageLocation.getForUserOrChat(account, user, ImageLocation.TYPE_BIG),
                    "440_440", (Drawable) null, user);
        }
    }

    public void setEdge(int height, int background) {
        height = Math.max(1, height);
        if (edge == height && page == background) return;
        edge = height;
        page = background;
        veil.setShader(new LinearGradient(0, 0, 0, edge,
                new int[]{0x78081119, 0x48081119, 0xa6101d2b, 0xb8223445, page},
                new float[]{0f, .4f, .72f, .88f, 1f}, Shader.TileMode.CLAMP));
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        if (edge < 2) return;
        int save = canvas.save();
        canvas.clipRect(0, 0, getWidth(), edge);
        canvas.drawColor(0xff596c80);
        super.onDraw(canvas);
        canvas.drawRect(0, 0, getWidth(), edge, veil);
        canvas.restoreToCount(save);
    }
}
