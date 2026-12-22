package app.nebulagram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RectF;
import android.graphics.SurfaceTexture;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.TextureView;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MediaController;
import org.telegram.messenger.R;
import org.telegram.messenger.VideoEditedInfo;
import org.telegram.utils.recorder.round.RoundVideoSession;
import org.telegram.utils.settings.SharedSettings;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.ItemOptions;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.VideoPlayer;
import org.telegram.ui.Components.VideoTimelinePlayView;
import org.telegram.ui.Stories.DarkThemeResourceProvider;

import java.io.File;

/**
 * Circular editor for sending a gallery video as a round video message.
 * Supports pan/zoom square crop, 90-degree rotation, horizontal mirror,
 * mute/unmute, and trimming up to 60 seconds.
 */
@SuppressLint("ViewConstructor")
public class NebulaVideoMessageEditor extends FrameLayout {

    public interface Delegate {
        void onClose();
        void onSend(VideoEditedInfo videoEditedInfo, boolean notify, int scheduleDate, int scheduleRepeatPeriod);
        void onSchedule(VideoEditedInfo videoEditedInfo);
        boolean canSchedule();
        boolean isSelfChat();
    }

    private final Theme.ResourcesProvider resourcesProvider;
    private final Delegate delegate;

    private final TextureView textureView;
    private final CircleOverlayView overlayView;
    private final LinearLayout headerContainer;
    private final TextView titleView;
    private final TextView durationView;
    private final ImageView backButton;
    private final VideoTimelinePlayView timelineView;
    private final LinearLayout toolsPill;
    private final ImageView rotateButton;
    private final ImageView mirrorButton;
    private final ImageView muteButton;
    private final ImageView sendButton;

    private VideoPlayer videoPlayer;
    private int currentAccount;
    private String videoPath;
    private long videoOffset;
    private int rawWidth = 1;
    private int rawHeight = 1;
    private int previewWidth = 1;
    private int previewHeight = 1;
    private int previewUnappliedRotation;
    private int baseRotation;
    private int userRotation;
    private int animatedUserRotationDegrees;
    private int originalBitrate;
    private int videoFramerate = 30;
    private long videoDurationMs = 1000L;
    private float leftProgress;
    private float rightProgress = 1f;
    private boolean isMirrored;
    private boolean isMuted;
    private boolean manuallyPaused;
    private boolean userAdjustedTrim;
    private boolean destroyed;

    private float zoom = 1f;
    private float panX;
    private float panY;
    private float circleDiameter = 1f;
    private float circleCenterX;
    private float circleCenterY;
    private int statusBarTop;
    private int navBarBottom;

    private float lastTouchX;
    private float lastTouchY;
    private float downTouchX;
    private float downTouchY;
    private boolean dragging;
    private boolean scaling;
    private final ScaleGestureDetector scaleDetector;
    private ValueAnimator rotateAnimator;

    private final Runnable progressRunnable = new Runnable() {
        @Override
        public void run() {
            if (destroyed || videoPlayer == null) {
                return;
            }
            if (!timelineView.isDragging() && videoDurationMs > 0 && videoPlayer.isPlaying()) {
                long posMs = Math.max(0L, videoPlayer.getCurrentPosition());
                float progress = Math.max(0f, Math.min(1f, posMs / (float) videoDurationMs));
                if (progress >= rightProgress) {
                    long startMs = (long) (leftProgress * videoDurationMs);
                    videoPlayer.seekTo(startMs, false);
                    timelineView.setProgress(leftProgress);
                } else {
                    if (progress < leftProgress) {
                        progress = leftProgress;
                    }
                    timelineView.setProgress(progress);
                }
            }
            postDelayed(this, 32);
        }
    };

    public NebulaVideoMessageEditor(@NonNull Context context, Theme.ResourcesProvider resourcesProvider, @NonNull Delegate delegate) {
        super(context);
        this.resourcesProvider = resourcesProvider;
        this.delegate = delegate;
        setBackgroundColor(Color.BLACK);
        setClickable(true);
        setFocusable(true);
        setClipChildren(false);

        textureView = new TextureView(context);
        textureView.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
            @Override
            public void onSurfaceTextureAvailable(@NonNull SurfaceTexture surface, int width, int height) {
                applyPreviewTransform();
            }

            @Override
            public void onSurfaceTextureSizeChanged(@NonNull SurfaceTexture surface, int width, int height) {
                applyPreviewTransform();
            }

            @Override
            public boolean onSurfaceTextureDestroyed(@NonNull SurfaceTexture surface) {
                return true;
            }

            @Override
            public void onSurfaceTextureUpdated(@NonNull SurfaceTexture surface) {
            }
        });
        addView(textureView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));

        overlayView = new CircleOverlayView(context);
        addView(overlayView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));

        backButton = new ImageView(context);
        backButton.setScaleType(ImageView.ScaleType.CENTER);
        backButton.setImageResource(R.drawable.ic_ab_back);
        backButton.setColorFilter(new PorterDuffColorFilter(Color.WHITE, PorterDuff.Mode.MULTIPLY));
        backButton.setBackground(Theme.createSelectorDrawable(0x44FFFFFF, 1, dp(22)));
        GradientDrawable backBg = new GradientDrawable();
        backBg.setShape(GradientDrawable.OVAL);
        backBg.setColor(0x5A2C2C2E);
        backBg.setStroke(dp(1) / 2, 0x26FFFFFF);
        FrameLayout backWrap = new FrameLayout(context);
        backWrap.setBackground(backBg);
        backWrap.addView(backButton, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        backButton.setOnClickListener(v -> delegate.onClose());
        backButton.setContentDescription(getString(R.string.AccDescrGoBack));
        addView(backWrap, LayoutHelper.createFrame(44, 44, Gravity.TOP | Gravity.LEFT, 14, 12, 0, 0));

        headerContainer = new LinearLayout(context);
        headerContainer.setOrientation(LinearLayout.VERTICAL);
        headerContainer.setGravity(Gravity.CENTER_HORIZONTAL);
        titleView = new TextView(context);
        titleView.setTextColor(Color.WHITE);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 18);
        titleView.setTypeface(AndroidUtilities.bold());
        titleView.setText(getString(R.string.NebulaVideoMessageTitle));
        titleView.setGravity(Gravity.CENTER);
        headerContainer.addView(titleView, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT));
        durationView = new TextView(context);
        durationView.setTextColor(0xB3FFFFFF);
        durationView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        durationView.setGravity(Gravity.CENTER);
        headerContainer.addView(durationView, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, 0, 1, 0, 0));
        addView(headerContainer, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP | Gravity.CENTER_HORIZONTAL, 64, 12, 64, 0));

        timelineView = new VideoTimelinePlayView(context);
        timelineView.setMode(VideoTimelinePlayView.MODE_VIDEO);
        timelineView.setDelegate(new VideoTimelinePlayView.VideoTimelineViewDelegate() {
            @Override
            public void onLeftProgressChanged(float progress) {
                userAdjustedTrim = true;
                leftProgress = progress;
                if (videoPlayer != null) {
                    videoPlayer.seekTo((long) (progress * videoDurationMs), false);
                }
                updateDurationLabel();
            }

            @Override
            public void onRightProgressChanged(float progress) {
                userAdjustedTrim = true;
                rightProgress = progress;
                if (videoPlayer != null) {
                    videoPlayer.seekTo((long) (progress * videoDurationMs), false);
                }
                updateDurationLabel();
            }

            @Override
            public void onPlayProgressChanged(float progress) {
                if (videoPlayer != null) {
                    videoPlayer.seekTo((long) (progress * videoDurationMs), false);
                }
            }

            @Override
            public void didStartDragging(int type) {
                if (videoPlayer != null) {
                    videoPlayer.pause();
                }
            }

            @Override
            public void didStopDragging(int type) {
                if (videoPlayer != null && !manuallyPaused) {
                    if (type == VideoTimelinePlayView.TYPE_RIGHT) {
                        videoPlayer.seekTo((long) (leftProgress * videoDurationMs), false);
                    }
                    videoPlayer.play();
                }
            }
        });
        addView(timelineView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 54, Gravity.BOTTOM | Gravity.FILL_HORIZONTAL, 10, 0, 10, 74));

        toolsPill = new LinearLayout(context);
        toolsPill.setOrientation(LinearLayout.HORIZONTAL);
        toolsPill.setGravity(Gravity.CENTER_VERTICAL);
        toolsPill.setPadding(dp(8), 0, dp(8), 0);
        GradientDrawable pillBg = new GradientDrawable();
        pillBg.setShape(GradientDrawable.RECTANGLE);
        pillBg.setCornerRadius(dp(24));
        pillBg.setColor(0xC8202226);
        pillBg.setStroke(Math.max(1, dp(0.75f)), 0x26FFFFFF);
        toolsPill.setBackground(pillBg);

        rotateButton = makeToolButton(context, R.drawable.msg_photo_rotate, getString(R.string.NebulaVideoMessageRotate));
        rotateButton.setOnClickListener(v -> rotateByMinus90());
        toolsPill.addView(rotateButton, LayoutHelper.createLinear(50, 48));

        mirrorButton = makeToolButton(context, R.drawable.msg_photo_flip, getString(R.string.NebulaVideoMessageMirror));
        mirrorButton.setOnClickListener(v -> toggleMirror());
        toolsPill.addView(mirrorButton, LayoutHelper.createLinear(50, 48));

        muteButton = makeToolButton(context, R.drawable.media_unmute, getString(R.string.NebulaVideoMessageMute));
        muteButton.setOnClickListener(v -> toggleMute());
        toolsPill.addView(muteButton, LayoutHelper.createLinear(50, 48));

        addView(toolsPill, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, 48, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL, 0, 0, 0, 14));

        sendButton = new ImageView(context);
        sendButton.setScaleType(ImageView.ScaleType.CENTER);
        sendButton.setImageResource(R.drawable.msg_send);
        sendButton.setColorFilter(new PorterDuffColorFilter(Color.WHITE, PorterDuff.Mode.MULTIPLY));
        GradientDrawable sendBg = new GradientDrawable();
        sendBg.setShape(GradientDrawable.OVAL);
        sendBg.setColor(0xFF4CA8E6);
        sendButton.setBackground(sendBg);
        sendButton.setPadding(dp(2), 0, 0, 0);
        sendButton.setContentDescription(getString(R.string.Send));
        sendButton.setOnClickListener(v -> sendNow(true, 0, 0));
        sendButton.setOnLongClickListener(this::showSendOptions);
        addView(sendButton, LayoutHelper.createFrame(48, 48, Gravity.BOTTOM | Gravity.RIGHT, 0, 0, 14, 14));

        scaleDetector = new ScaleGestureDetector(context, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScaleBegin(@NonNull ScaleGestureDetector detector) {
                scaling = true;
                return true;
            }

            @Override
            public boolean onScale(@NonNull ScaleGestureDetector detector) {
                zoom = Math.max(1f, Math.min(4f, zoom * detector.getScaleFactor()));
                clampPan();
                applyPreviewTransform();
                return true;
            }

            @Override
            public void onScaleEnd(@NonNull ScaleGestureDetector detector) {
                scaling = false;
            }
        });
    }

    private ImageView makeToolButton(Context context, int resId, String description) {
        ImageView button = new ImageView(context);
        button.setScaleType(ImageView.ScaleType.CENTER);
        button.setImageResource(resId);
        button.setColorFilter(new PorterDuffColorFilter(Color.WHITE, PorterDuff.Mode.MULTIPLY));
        button.setBackground(Theme.createSelectorDrawable(0x33FFFFFF, 1, dp(22)));
        button.setContentDescription(description);
        return button;
    }

    public void setInsets(int topInset, int bottomInset) {
        if (statusBarTop == topInset && navBarBottom == bottomInset) {
            return;
        }
        statusBarTop = topInset;
        navBarBottom = bottomInset;
        ((LayoutParams) ((View) backButton.getParent()).getLayoutParams()).topMargin = topInset + dp(12);
        ((LayoutParams) headerContainer.getLayoutParams()).topMargin = topInset + dp(10);
        ((LayoutParams) timelineView.getLayoutParams()).bottomMargin = bottomInset + dp(74);
        ((LayoutParams) toolsPill.getLayoutParams()).bottomMargin = bottomInset + dp(14);
        ((LayoutParams) sendButton.getLayoutParams()).bottomMargin = bottomInset + dp(14);
        requestLayout();
    }

    public void setup(int account, String path, long offset, int width, int height, int rotationDeg,
                      int origBitrate, int framerate, long durationMs,
                      float cutStart, float cutEnd, boolean muted) {
        destroyPlayer();
        destroyed = false;
        currentAccount = account;
        videoPath = path;
        videoOffset = offset;
        rawWidth = Math.max(1, width);
        rawHeight = Math.max(1, height);
        previewWidth = rawWidth;
        previewHeight = rawHeight;
        baseRotation = NebulaVideoMessageMath.normalizeRotation(rotationDeg);
        previewUnappliedRotation = 0;
        userRotation = 0;
        animatedUserRotationDegrees = 0;
        originalBitrate = origBitrate;
        videoFramerate = framerate > 0 ? framerate : 30;
        videoDurationMs = Math.max(500L, durationMs);
        isMirrored = false;
        isMuted = muted;
        manuallyPaused = false;
        userAdjustedTrim = false;
        zoom = 1f;
        panX = 0f;
        panY = 0f;

        long startMs = (long) (Math.max(0f, Math.min(1f, cutStart)) * videoDurationMs);
        long endMs = (long) (Math.max(0f, Math.min(1f, cutEnd <= 0f ? 1f : cutEnd)) * videoDurationMs);
        long[] clamped = NebulaVideoMessageMath.clampTrimMs(videoDurationMs, startMs, endMs);
        leftProgress = Math.max(0f, Math.min(1f, clamped[0] / (float) videoDurationMs));
        rightProgress = Math.max(leftProgress, Math.min(1f, clamped[1] / (float) videoDurationMs));

        updateToolTints();
        updateDurationLabel();

        float maxDiff = videoDurationMs > NebulaVideoMessageMath.MAX_DURATION_MS
                ? (NebulaVideoMessageMath.MAX_DURATION_MS / (float) videoDurationMs) : 1f;
        float minDiff = Math.min(1f, NebulaVideoMessageMath.MIN_DURATION_MS / (float) Math.max(1L, videoDurationMs));
        timelineView.setMinProgressDiff(minDiff);
        timelineView.setMaxProgressDiff(maxDiff);
        timelineView.setVideoPath(videoPath, videoOffset, leftProgress, rightProgress, 0);
        timelineView.setProgress(leftProgress);

        videoPlayer = new VideoPlayer();
        videoPlayer.setDelegate(new VideoPlayer.VideoPlayerDelegate() {
            @Override
            public void onStateChanged(boolean playWhenReady, int playbackState) {
                if (videoPlayer != null && !userAdjustedTrim) {
                    long playerDur = videoPlayer.getDuration();
                    if (playerDur > 0 && Math.abs(playerDur - videoDurationMs) > 400L) {
                        videoDurationMs = playerDur;
                        long[] clampedDur = NebulaVideoMessageMath.clampTrimMs(videoDurationMs, 0L, videoDurationMs);
                        leftProgress = Math.max(0f, Math.min(1f, clampedDur[0] / (float) videoDurationMs));
                        rightProgress = Math.max(leftProgress, Math.min(1f, clampedDur[1] / (float) videoDurationMs));
                        float nextMaxDiff = videoDurationMs > NebulaVideoMessageMath.MAX_DURATION_MS
                                ? (NebulaVideoMessageMath.MAX_DURATION_MS / (float) videoDurationMs) : 1f;
                        float nextMinDiff = Math.min(1f, NebulaVideoMessageMath.MIN_DURATION_MS / (float) Math.max(1L, videoDurationMs));
                        timelineView.setMinProgressDiff(nextMinDiff);
                        timelineView.setMaxProgressDiff(nextMaxDiff);
                        timelineView.setLeftRightProgress(leftProgress, rightProgress);
                        updateDurationLabel();
                    }
                }
                overlayView.invalidate();
            }

            @Override
            public void onError(VideoPlayer player, Exception e) {
                overlayView.invalidate();
            }

            @Override
            public void onVideoSizeChanged(int w, int h, int unappliedRotationDegrees, float pixelWidthHeightRatio) {
                if (w > 0 && h > 0) {
                    if (rawWidth <= 1 || rawHeight <= 1) {
                        rawWidth = w;
                        rawHeight = h;
                    }
                    previewWidth = w;
                    previewHeight = h;
                }
                previewUnappliedRotation = unappliedRotationDegrees;
                clampPan();
                applyPreviewTransform();
            }

            @Override
            public void onRenderedFirstFrame() {
                applyPreviewTransform();
            }
        });
        videoPlayer.setTextureView(textureView);
        videoPlayer.setLooping(true);
        videoPlayer.setMute(isMuted);
        Uri uri = (path.startsWith("content://") || path.startsWith("file://"))
                ? Uri.parse(path) : Uri.fromFile(new File(path));
        videoPlayer.preparePlayer(uri, "other", 0, videoOffset);
        videoPlayer.seekTo(clamped[0], false);
        videoPlayer.play();

        removeCallbacks(progressRunnable);
        post(progressRunnable);
        applyPreviewTransform();
    }

    private void rotateByMinus90() {
        if (rotateAnimator != null) {
            rotateAnimator.cancel();
        }
        final int from = animatedUserRotationDegrees;
        final int to = from - 90;
        userRotation = NebulaVideoMessageMath.normalizeRotation(userRotation - 90);
        updateToolTints();
        rotateAnimator = ValueAnimator.ofInt(from, to);
        rotateAnimator.setDuration(200);
        rotateAnimator.setInterpolator(new DecelerateInterpolator());
        rotateAnimator.addUpdateListener(anim -> {
            animatedUserRotationDegrees = (Integer) anim.getAnimatedValue();
            applyPreviewTransform();
        });
        rotateAnimator.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                animatedUserRotationDegrees = userRotation;
                clampPan();
                applyPreviewTransform();
                rotateAnimator = null;
            }
        });
        rotateAnimator.start();
    }

    private void toggleMirror() {
        isMirrored = !isMirrored;
        updateToolTints();
        applyPreviewTransform();
    }

    private void toggleMute() {
        isMuted = !isMuted;
        if (videoPlayer != null) {
            videoPlayer.setMute(isMuted);
        }
        updateToolTints();
    }

    private void updateToolTints() {
        int active = Theme.getColor(Theme.key_chat_editMediaButton, resourcesProvider);
        rotateButton.setColorFilter(new PorterDuffColorFilter(userRotation != 0 ? active : Color.WHITE, PorterDuff.Mode.MULTIPLY));
        mirrorButton.setColorFilter(new PorterDuffColorFilter(isMirrored ? active : Color.WHITE, PorterDuff.Mode.MULTIPLY));
        muteButton.setImageResource(isMuted ? R.drawable.media_mute : R.drawable.media_unmute);
        muteButton.setContentDescription(getString(isMuted ? R.string.NebulaVideoMessageUnmute : R.string.NebulaVideoMessageMute));
        muteButton.setColorFilter(new PorterDuffColorFilter(isMuted ? active : Color.WHITE, PorterDuff.Mode.MULTIPLY));
    }

    private void updateDurationLabel() {
        long startMs = (long) (leftProgress * videoDurationMs);
        long endMs = (long) (rightProgress * videoDurationMs);
        long[] clamped = NebulaVideoMessageMath.clampTrimMs(videoDurationMs, startMs, endMs);
        durationView.setText(NebulaVideoMessageMath.formatDuration(clamped[1] - clamped[0]));
    }

    private boolean showSendOptions(View anchor) {
        final boolean canSchedule = delegate.canSchedule();
        final boolean isSelf = delegate.isSelfChat();
        if (!canSchedule && isSelf) {
            return false;
        }
        ItemOptions options = ItemOptions.makeOptions(this, new DarkThemeResourceProvider(), anchor)
                .addIf(canSchedule, R.drawable.msg_calendar2, getString(isSelf ? R.string.SetReminder : R.string.ScheduleMessage), () ->
                        delegate.onSchedule(buildVideoEditedInfo()))
                .addIf(!isSelf, R.drawable.input_notify_off, getString(R.string.SendWithoutSound), () -> sendNow(false, 0, 0));
        if (options.getItemsCount() == 0) {
            return false;
        }
        options.setGravity(Gravity.RIGHT).show();
        return true;
    }

    private void sendNow(boolean notify, int scheduleDate, int scheduleRepeatPeriod) {
        if (destroyed || videoPath == null) {
            return;
        }
        VideoEditedInfo info = buildVideoEditedInfo();
        delegate.onSend(info, notify, scheduleDate, scheduleRepeatPeriod);
    }

    public VideoEditedInfo buildVideoEditedInfo() {
        RoundVideoSession.OutputResolution outputResolution = SharedSettings.roundVideoOutputResolution.get();
        int configuredSize = outputResolution == null
                ? RoundVideoSession.OutputResolution.P480.getSize()
                : outputResolution.getSize();
        int roundSize = NebulaVideoMessageMath.align16(configuredSize);
        int configuredBitrate = SharedSettings.roundVideoVideoBitrate.get();
        int roundBitrate = Math.max(400_000, configuredBitrate > 0 ? configuredBitrate : NebulaVideoMessageMath.DEFAULT_ROUND_BITRATE);
        if (originalBitrate > 0) {
            roundBitrate = Math.min(originalBitrate, roundBitrate);
        }

        long rawStartMs = (long) (leftProgress * videoDurationMs);
        long rawEndMs = (long) (rightProgress * videoDurationMs);
        long[] trimMs = NebulaVideoMessageMath.clampTrimMs(videoDurationMs, rawStartMs, rawEndMs);
        long startMs = trimMs[0];
        long endMs = trimMs[1];
        long durationMs = Math.max(NebulaVideoMessageMath.MIN_DURATION_MS, endMs - startMs);

        int totalRotation = NebulaVideoMessageMath.normalizeRotation(baseRotation + userRotation);
        int[] disp = NebulaVideoMessageMath.displayedDimensions(rawWidth, rawHeight, totalRotation);
        float[] crop = NebulaVideoMessageMath.computeCropParams(disp[0], disp[1], circleDiameter, zoom, panX, panY);

        VideoEditedInfo info = new VideoEditedInfo();
        info.roundVideo = true;
        info.originalPath = videoPath;
        info.videoOffset = videoOffset;
        info.originalWidth = rawWidth;
        info.originalHeight = rawHeight;
        info.resultWidth = rawWidth;
        info.resultHeight = rawHeight;
        info.rotationValue = totalRotation;
        info.originalDuration = videoDurationMs * 1000L;
        info.estimatedDuration = durationMs;
        info.start = startMs / (float) Math.max(1L, videoDurationMs);
        info.end = endMs / (float) Math.max(1L, videoDurationMs);
        info.startTime = startMs <= 0L ? -1L : startMs * 1000L;
        info.endTime = (endMs >= videoDurationMs && durationMs <= NebulaVideoMessageMath.MAX_DURATION_MS) ? -1L : endMs * 1000L;
        info.framerate = Math.min(30, Math.max(15, videoFramerate));
        info.bitrate = roundBitrate;
        info.originalBitrate = originalBitrate;
        info.muted = isMuted;
        info.estimatedSize = Math.max(1L, (long) (((roundBitrate + (isMuted ? 0 : 64_000)) / 8.0) * (durationMs / 1000.0)));

        MediaController.CropState cropState = new MediaController.CropState();
        cropState.transformRotation = totalRotation;
        cropState.transformWidth = roundSize;
        cropState.transformHeight = roundSize;
        cropState.mirrored = isMirrored;
        cropState.cropPw = crop[0];
        cropState.cropPh = crop[1];
        cropState.cropScale = crop[2];
        cropState.cropPx = crop[3];
        cropState.cropPy = crop[4];
        cropState.cropRotate = 0f;
        cropState.freeform = false;
        cropState.initied = true;
        info.cropState = cropState;
        return info;
    }

    private void clampPan() {
        int previewRot = NebulaVideoMessageMath.normalizeRotation(previewUnappliedRotation + userRotation);
        int[] disp = NebulaVideoMessageMath.displayedDimensions(previewWidth, previewHeight, previewRot);
        float[] max = NebulaVideoMessageMath.maxPan(disp[0], disp[1], circleDiameter, zoom);
        panX = Math.max(-max[0], Math.min(max[0], panX));
        panY = Math.max(-max[1], Math.min(max[1], panY));
    }

    private void applyPreviewTransform() {
        int viewW = textureView.getWidth();
        int viewH = textureView.getHeight();
        if (viewW <= 0 || viewH <= 0 || previewWidth <= 0 || previewHeight <= 0) {
            return;
        }
        int previewRot = NebulaVideoMessageMath.normalizeRotation(previewUnappliedRotation + userRotation);
        int[] disp = NebulaVideoMessageMath.displayedDimensions(previewWidth, previewHeight, previewRot);
        float baseScale = circleDiameter / Math.max(1, Math.min(disp[0], disp[1]));
        float totalScale = baseScale * zoom;
        float cx = viewW * 0.5f;
        float cy = viewH * 0.5f;

        Matrix matrix = new Matrix();
        // TextureView's default buffer transform stretches previewWidth x previewHeight to fill viewW x viewH.
        matrix.postScale(previewWidth / (float) viewW, previewHeight / (float) viewH, cx, cy);
        matrix.postRotate(previewUnappliedRotation + animatedUserRotationDegrees, cx, cy);
        if (isMirrored) {
            matrix.postScale(-1f, 1f, cx, cy);
        }
        matrix.postScale(totalScale, totalScale, cx, cy);
        matrix.postTranslate(panX + (circleCenterX - cx), panY + (circleCenterY - cy));
        textureView.setTransform(matrix);
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        int w = right - left;
        int h = bottom - top;
        int topSafe = statusBarTop + dp(68);
        int bottomSafe = h - navBarBottom - dp(142);
        int availH = Math.max(dp(120), bottomSafe - topSafe);
        circleDiameter = Math.max(dp(120), Math.min(w - dp(28), availH - dp(16)));
        circleCenterX = w * 0.5f;
        circleCenterY = topSafe + availH * 0.5f;
        overlayView.setCircle(circleCenterX, circleCenterY, circleDiameter * 0.5f);
        clampPan();
        applyPreviewTransform();
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        scaleDetector.onTouchEvent(event);
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            downTouchX = lastTouchX = event.getX();
            downTouchY = lastTouchY = event.getY();
            dragging = true;
            return true;
        } else if (action == MotionEvent.ACTION_MOVE) {
            if (!scaling && dragging && event.getPointerCount() == 1) {
                panX += event.getX() - lastTouchX;
                panY += event.getY() - lastTouchY;
                clampPan();
                applyPreviewTransform();
            }
            lastTouchX = event.getX();
            lastTouchY = event.getY();
            return true;
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            if (action == MotionEvent.ACTION_UP && !scaling) {
                float dx = event.getX() - downTouchX;
                float dy = event.getY() - downTouchY;
                if (Math.hypot(dx, dy) < dp(8) && videoPlayer != null) {
                    if (videoPlayer.isPlaying()) {
                        manuallyPaused = true;
                        videoPlayer.pause();
                    } else {
                        manuallyPaused = false;
                        videoPlayer.play();
                    }
                    overlayView.invalidate();
                }
            }
            dragging = false;
            return true;
        }
        return super.onTouchEvent(event);
    }

    private void destroyPlayer() {
        removeCallbacks(progressRunnable);
        if (rotateAnimator != null) {
            rotateAnimator.cancel();
            rotateAnimator = null;
        }
        if (videoPlayer != null) {
            videoPlayer.pause();
            videoPlayer.releasePlayer(true);
            videoPlayer = null;
        }
    }

    public void destroy() {
        destroyed = true;
        destroyPlayer();
        timelineView.destroy();
    }

    private final class CircleOverlayView extends View {
        private final Paint dimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint handlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint playBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint playFgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path holePath = new Path();
        private final Path playPath = new Path();
        private final RectF handleRect = new RectF();
        private float cx;
        private float cy;
        private float radius;

        CircleOverlayView(Context context) {
            super(context);
            dimPaint.setColor(0xB8000000);
            dimPaint.setStyle(Paint.Style.FILL);
            ringPaint.setColor(0x70FFFFFF);
            ringPaint.setStyle(Paint.Style.STROKE);
            ringPaint.setStrokeWidth(dp(1.5f));
            handlePaint.setColor(0xE8FFFFFF);
            handlePaint.setStyle(Paint.Style.FILL);
            playBgPaint.setColor(0x99000000);
            playFgPaint.setColor(Color.WHITE);
            holePath.setFillType(Path.FillType.EVEN_ODD);
        }

        void setCircle(float cx, float cy, float radius) {
            this.cx = cx;
            this.cy = cy;
            this.radius = radius;
            invalidate();
        }

        @Override
        protected void onDraw(@NonNull Canvas canvas) {
            if (radius <= 0f) {
                return;
            }
            holePath.rewind();
            holePath.addRect(0f, 0f, getWidth(), getHeight(), Path.Direction.CW);
            holePath.addCircle(cx, cy, radius, Path.Direction.CCW);
            canvas.drawPath(holePath, dimPaint);
            canvas.drawCircle(cx, cy, radius, ringPaint);

            float hw = dp(16);
            float hh = dp(1.75f);
            float topY = cy - radius;
            handleRect.set(cx - hw, topY - hh, cx + hw, topY + hh);
            canvas.drawRoundRect(handleRect, hh, hh, handlePaint);

            if (manuallyPaused) {
                canvas.drawCircle(cx, cy, dp(28), playBgPaint);
                float sz = dp(10);
                playPath.rewind();
                playPath.moveTo(cx - sz * 0.5f, cy - sz);
                playPath.lineTo(cx + sz, cy);
                playPath.lineTo(cx - sz * 0.5f, cy + sz);
                playPath.close();
                canvas.drawPath(playPath, playFgPaint);
            }
        }
    }
}
