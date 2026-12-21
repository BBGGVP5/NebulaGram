package app.nebulagram.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.*;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.MediaController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.ImageLocation;
import org.telegram.messenger.FileLoader;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.audioinfo.AudioInfo;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.Components.AudioPlayerAlert;
import org.telegram.ui.Components.BackupImageView;
import static org.telegram.messenger.AndroidUtilities.dp;
import static app.nebulagram.ui.NebulaText.text;
import static app.nebulagram.ui.NebulaPlayerOption.*;

/** One renderer for the Telegram music panel, settings dock, style tiles and option sheets. */
public final class NebulaMiniPlayer extends FrameLayout implements NotificationCenter.NotificationCenterDelegate,
        SharedPreferences.OnSharedPreferenceChangeListener {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Path mask = new Path();
    private final RectF rect = new RectF();
    private final BackupImageView cover;
    private final TextView name, artist;
    private final Control left, play, next;
    private final NebulaPlayerOption override;
    private final int variant;
    private final boolean preview;
    private final boolean dock;
    private int style, art, edge, indicator, backgroundMode, surface, accent, ink, account = -1;
    private MessageObject track;
    private Bitmap texture;
    private Shader colors;
    private float scale, radius, progress, xDown, yDown;
    private boolean swiping;
    private int swatch;
    private static final int[] EVENTS = {NotificationCenter.messagePlayingDidStart,
        NotificationCenter.messagePlayingPlayStateChanged, NotificationCenter.messagePlayingDidReset,
        NotificationCenter.messagePlayingProgressDidChanged};

    public static boolean active() {
        MessageObject track = MediaController.getInstance().getPlayingMessageObject();
        return track != null && track.isMusic() && NebulaPlayerOption.miniEnabled();
    }

    public NebulaMiniPlayer(Context c, boolean dock) { this(c, dock, null, 0, false); }
    static NebulaMiniPlayer preview(Context c, NebulaPlayerOption key, int index) {
        return new NebulaMiniPlayer(c, false, key, index, true);
    }
    private NebulaMiniPlayer(Context c, boolean dock, NebulaPlayerOption option, int value, boolean preview) {
        super(c);
        this.dock = dock; this.preview = preview; override = option; variant = value;
        setWillNotDraw(false);
        cover = new BackupImageView(c);
        cover.getImageReceiver().setDelegate((receiver, set, thumb, cache) -> {
            if (set) sample(receiver.getBitmap());
        });
        addView(cover);
        name = label(true); artist = label(false);
        left = new Control(c); play = new Control(c); next = new Control(c);
        addView(left); addView(play); addView(next);
        if (!preview) {
            setOnClickListener(v -> {
                if (active()) new AudioPlayerAlert(c, null).show();
            });
            setOnLongClickListener(v -> {
                new NebulaDialog.Builder(c).setTitle(name.getText()).setItems(new String[]{
                    text("Открыть плеер", "Open player"), text("Остановить и закрыть","Stop and close")
                }, (dialog, i) -> {
                    if (i == 0) performClick(); else if (active()) MediaController.getInstance().cleanupPlayer(true, true);
                }).show();
                return true;
            });
        }
        configure();
        sync();
    }
    private TextView label(boolean bold) {
        TextView v = new TextView(getContext());
        if (bold) v.setTypeface(AndroidUtilities.bold());
        v.setSingleLine(true); v.setEllipsize(TextUtils.TruncateAt.END);
        v.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        v.setIncludeFontPadding(false);
        addView(v);
        return v;
    }
    private int value(NebulaPlayerOption option) { return override == option ? variant : option.get(); }
    private void configure() {
        style = value(MINI); art = value(ART); edge = value(EDGE);
        indicator = value(PROGRESS); backgroundMode = value(BACK);
        // Keep progress visible if the artwork ring has no artwork to surround.
        if (indicator == 3 && art == 2) indicator = 1;
        accent = NebulaSettingsStyle.accent(getContext());
        surface = NebulaSettingsStyle.cardFillColor(getContext());
        cover.setVisibility(art == 2 ? GONE : VISIBLE);
        left.bind(style == 1 ? 1 : 3);
        left.setVisibility(style <= 1 && (!preview || style == 1) ? VISIBLE : GONE);
        play.bind(2); next.bind(0);
        next.setVisibility(style == 1 || style == 3 ? VISIBLE : GONE);
        recolor();
        requestLayout();
    }
    private void sample(Bitmap b) {
        if (b == null || b.isRecycled()) return;
        // A tiny filtered copy is shared by tint extraction and the blurred artwork fill.
        if (android.os.Build.VERSION.SDK_INT >= 26 && b.getConfig() == Bitmap.Config.HARDWARE) return;
        texture = Bitmap.createScaledBitmap(b, 12, 12, true);
        swatch = texture.getPixel(5, 5);
        recolor();
    }
    private void recolor() {
        int base = swatch == 0 ? 0xff675163 : swatch;
        int a = NebulaExpressive.blendOpaque(0xff162b34, base, .37f);
        int b = NebulaExpressive.blendOpaque(0xff301e25, texture == null ? 0xffa66054 : texture.getPixel(9,8), .41f);
        colors = new LinearGradient(0,0,Math.max(1,getWidth()),0,a,b,Shader.TileMode.CLAMP);
        ink = backgroundMode == 0 ? NebulaTheme.of(getContext()).onSurface() : Color.WHITE;
        name.setTextColor(ink);
        artist.setTextColor(NebulaTheme.stateLayer(ink, .74f));
        invalidate();
    }
    public void sync() {
        MediaController media = MediaController.getInstance();
        MessageObject current = media.getPlayingMessageObject();
        if (current != null && !current.isMusic()) current = null;
        if (dock) setVisibility(current != null && miniEnabled() ? VISIBLE : GONE);
        if (current != track || name.length() == 0) {
            track = current;
            name.setText(track == null ? text("Название трека","Track title") : track.getMusicTitle());
            artist.setText(track == null ? text("Исполнитель","Artist") : track.getMusicAuthor());
            swatch = 0; texture = null;
            cover.setImageDrawable(null);
            if (current != null) {
                AudioInfo info = media.getAudioInfo();
                Bitmap embedded = info == null ? null : info.getCover();
                if (embedded != null && !embedded.isRecycled()) {
                    cover.setImageBitmap(embedded);
                } else {
                    TLRPC.Document doc = current.getDocument();
                    TLRPC.PhotoSize thumb = doc == null ? null : FileLoader.getClosestPhotoSizeWithSize(doc.thumbs, 90);
                    if (thumb != null) cover.setImage(ImageLocation.getForDocument(thumb, doc), "48_48", null, null, null, 0, 1, current);
                }
            }
            recolor();
        }
        progress = current == null ? .35f : Math.min(1f, Math.max(0f, current.audioProgress));
        play.on = current == null || !media.isMessagePaused();
        play.setContentDescription(play.on ? text("Пауза","Pause") : text("Воспроизвести","Play"));
        left.on = liked(current);
        left.setSelected(left.on && style == 0);
        left.invalidate(); play.invalidate(); invalidate();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        account = track != null ? track.currentAccount : UserConfig.selectedAccount;
        for (int id : EVENTS) if (!preview || id != NotificationCenter.messagePlayingProgressDidChanged)
            NotificationCenter.getInstance(account).addObserver(this, id);
        if (!preview) favorites().registerOnSharedPreferenceChangeListener(this);
        NebulaMediaPreferences.prefs().registerOnSharedPreferenceChangeListener(this);
        configure(); sync();
    }
    @Override protected void onDetachedFromWindow() {
        for (int id : EVENTS) NotificationCenter.getInstance(account).removeObserver(this, id);
        if (!preview) favorites().unregisterOnSharedPreferenceChangeListener(this);
        NebulaMediaPreferences.prefs().unregisterOnSharedPreferenceChangeListener(this);
        super.onDetachedFromWindow();
    }
    @Override public void onSharedPreferenceChanged(SharedPreferences prefs, String key) {
        if (key == null || key.startsWith("mini_")) { configure(); sync(); }
        else if (key.startsWith("like_")) sync();
    }
    @Override public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.messagePlayingProgressDidChanged) {
            if (track != null && !preview && isShown()) {
                progress = Math.min(1f, Math.max(0f, track.audioProgress));
                invalidate();
            }
        } else sync();
    }
    private int px(float n) { return Math.round(n * scale); }
    private void size(View v, int width, int height) {
        v.measure(MeasureSpec.makeMeasureSpec(Math.max(0,width),MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(Math.max(0,height),MeasureSpec.EXACTLY));
    }
    @Override protected void onMeasure(int w, int h) {
        int width = MeasureSpec.getSize(w), height = MeasureSpec.getSize(h);
        setMeasuredDimension(width,height);
        scale = Math.min(dp(52)/52f, Math.min(height / 52f, width / (preview ? 318f : 262f)));
        int inset = px((style == 2 ? 18 : 4) + (preview && width < dp(216) ? 7 : 0));
        int body = px(style == 2 ? 40 : 48);
        float y = (height - body) / 2f - (style == 3 ? px(2) : 0);
        rect.set(inset, y, width-inset, y+body);
        radius = edge == 3 ? body/2f : px(edge*8);
        mask.rewind(); mask.addRoundRect(rect, radius, radius, Path.Direction.CW);
        int side = px(style == 2 ? 30 : 34);
        cover.setRoundRadius(art == 1 ? side/2 : px(8));
        size(cover, side, side);
        int pad = px(8);
        int available = width - 2*inset - 2*pad - (art == 2 ? px(6) : side + pad);
        for (View child : new View[]{left, play, next}) {
            if (child.getVisibility() == GONE) continue;
            int target = px(preview ? 34 : 43);
            size(child, target, height);
            available -= target;
        }
        name.setTextSize(TypedValue.COMPLEX_UNIT_PX, px(14));
        artist.setTextSize(TypedValue.COMPLEX_UNIT_PX, px(12));
        size(name, available, px(18)); size(artist, available, px(16));
    }
    @Override protected void onSizeChanged(int w, int h, int ow, int oh) { recolor(); }
    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int mid = (int) rect.centerY(), x = (int) rect.left + px(8);
        int side = cover.getMeasuredWidth();
        cover.layout(x, mid-side/2, x+side, mid-side/2+side);
        x += art == 2 ? px(6) : side+px(8);
        name.layout(x,mid-name.getMeasuredHeight(),x+name.getMeasuredWidth(),mid);
        artist.layout(x,mid,x+artist.getMeasuredWidth(),mid+artist.getMeasuredHeight());
        int end = (int) rect.right - px(5);
        for (View child : new View[]{next,play,left}) {
            if (child.getVisibility() != VISIBLE) continue;
            child.layout(end-child.getMeasuredWidth(),0,end,getHeight());
            end -= child.getMeasuredWidth();
        }
    }

    @Override protected void onDraw(Canvas c) {
        if (rect.isEmpty()) return;
        paint.setStyle(Paint.Style.FILL);
        if (style == 3) {
            paint.setColor(NebulaTheme.stateLayer(ink,.3f));
            for (int i=1;i<=2;i++) c.drawRoundRect(rect.left+px(9*i),rect.bottom-px(9),rect.right-px(9*i),
                rect.bottom+px(3*i),px(9),px(9),paint);
        }
        int save = c.save();
        c.clipPath(mask);
        paint.setColor(surface);
        if (backgroundMode != 0) paint.setShader(colors);
        c.drawRect(rect,paint);
        paint.setShader(null);
        if (backgroundMode == 2 && texture != null && !texture.isRecycled()) {
            c.drawBitmap(texture,null,rect,paint); c.drawColor(0x94000000);
        }
        if (indicator == 1 || indicator == 2) {
            paint.setColor(indicator == 1 ? accent : NebulaTheme.stateLayer(accent,.31f));
            c.drawRect(rect.left,indicator == 1 ? rect.bottom-px(3) : rect.top,rect.left+rect.width()*progress,rect.bottom,paint);
        }
        c.restoreToCount(save);
        paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(Math.max(1f,scale*.7f));
        paint.setColor(NebulaTheme.stateLayer(ink,.17f)); c.drawPath(mask,paint);
        if (art != 2) {
            int cx=(cover.getLeft()+cover.getRight())/2,cy=(cover.getTop()+cover.getBottom())/2;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xff181b22);
            if (art == 0) c.drawRoundRect(cover.getLeft(),cover.getTop(),cover.getRight(),cover.getBottom(),px(8),px(8),paint);
            else c.drawCircle(cx,cy,cover.getWidth()*.5f,paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1f,scale*.65f)); paint.setColor(0x408d929f);
            for (int r = 9; r <= 13; r += 2) c.drawCircle(cx,cy,px(r),paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xffde7065); c.drawCircle(cx,cy,px(5),paint);
            if (indicator == 3) {
                paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(Math.max(1f,2*scale));
                paint.setColor(accent); float ring = cover.getWidth()*.5f + px(2);
                c.drawArc(cx-ring,cy-ring,cx+ring,cy+ring,-90,360*progress,false,paint);
            }
        }
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent event) {
        if (preview) return true;
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            xDown = event.getX(); yDown = event.getY(); swiping = false;
        } else if (event.getActionMasked() == MotionEvent.ACTION_MOVE) {
            float dx = Math.abs(event.getX()-xDown);
            if (dx > dp(14) && dx > 1.6f*Math.abs(event.getY()-yDown)) {
                getParent().requestDisallowInterceptTouchEvent(true);
                swiping = true; cancelLongPress(); return true;
            }
        }
        return false;
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
        if (preview) return false;
        float dx = e.getX()-xDown;
        if (e.getActionMasked() == MotionEvent.ACTION_MOVE && Math.abs(dx) > dp(14) && Math.abs(dx) > 1.6f*Math.abs(e.getY()-yDown)) {
            swiping = true; cancelLongPress();
        }
        if (swiping) {
            if (e.getActionMasked() == MotionEvent.ACTION_UP && Math.abs(dx) > dp(42))
                action((dx < 0 ? MINI_LEFT : MINI_RIGHT).get());
            setPressed(false);
            return true;
        }
        return super.onTouchEvent(e);
    }

    private final class Control extends View {
        boolean on;
        int actionId;
        final Path path = new Path();
        Control(Context c) { super(c); }
        void bind(int id) {
            actionId = id;
            if (!preview) {
                setContentDescription(MINI_LEFT.choices()[id]);
                setOnClickListener(v -> { NebulaHaptics.tick(v); action(actionId); sync(); });
            }
        }
        @Override protected void onDraw(Canvas c) {
            c.translate(getWidth()*.5f,rect.centerY());
            c.scale(scale,scale);
            paint.setColor(ink); paint.setStyle(Paint.Style.FILL);
            if (actionId == 3) {
                path.rewind(); path.moveTo(0,8);
                path.cubicTo(-17,-4,-6,-13,0,-6); path.cubicTo(6,-13,17,-4,0,8);
                if (on) paint.setColor(0xffff6d7f);
                else { paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(1.7f); }
                c.drawPath(path,paint);
            } else if (actionId == 2 && on) {
                c.drawRoundRect(-6,-8,-2,8,2,2,paint); c.drawRoundRect(2,-8,6,8,2,2,paint);
            } else {
                if (actionId == 1) c.scale(-1,1);
                path.rewind(); path.moveTo(-5,-8); path.lineTo(7,0); path.lineTo(-5,8); path.close();
                c.drawPath(path,paint);
                if (actionId != 2) c.drawRoundRect(7,-8,10,8,1,1,paint);
            }
        }
    }
}
