package app.nebulagram.ui;

import android.graphics.Bitmap;
import android.os.Process;
import android.os.SystemClock;
import com.google.mediapipe.framework.image.BitmapImageBuilder;
import com.google.mediapipe.framework.image.MPImage;
import com.google.mediapipe.tasks.core.BaseOptions;
import com.google.mediapipe.tasks.vision.core.RunningMode;
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarker;
import com.google.mediapipe.tasks.vision.gesturerecognizer.GestureRecognizer;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** A single in-flight thumbnail. No frame queue or blocking inference on the encoder. */
public final class NebulaRoundVision {
    private final ExecutorService worker = Executors.newSingleThreadExecutor(job ->
            new Thread(() -> {
                Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND);
                job.run();
            }, "NebulaRoundVision"));
    private final NebulaRoundGesture gate = new NebulaRoundGesture();
    private GestureRecognizer hands;
    private FaceLandmarker faces;
    private final int side;
    private final ByteBuffer pixels;
    private final IntBuffer rgba;
    private final int[] argb;
    private volatile boolean busy, closed, noHands, noFace;
    private long nextHands, nextFace;
    private volatile long reaction;
    private volatile Face face;

    public static final class Face {
        public final long time;
        public final float[] points;
        Face(long time, float[] points) {
            this.time = time;
            this.points = points;
        }
    }

    public NebulaRoundVision(int side) {
        this.side = side;
        pixels = ByteBuffer.allocateDirect(side * side * 4).order(ByteOrder.LITTLE_ENDIAN);
        rgba = pixels.asIntBuffer();
        argb = new int[side * side];
    }

    public Face face(long now) {
        Face latest = face;
        return latest != null && now - latest.time < 400 ? latest : null;
    }

    public long reaction() {
        return reaction;
    }

    public ByteBuffer request(boolean track, boolean gestures, long now) {
        if (busy || closed || (!(track && !noFace && now >= nextFace) && !(gestures && !noHands && now >= nextHands))) return null;
        pixels.clear();
        return pixels;
    }

    public void submit(boolean track, boolean gestures, long now) {
        boolean detect = track && !noFace && now >= nextFace;
        boolean recognize = gestures && !noHands && now >= nextHands;
        if (detect) nextFace = now + 90;
        if (recognize) nextHands = now + 165;
        busy = true;
        worker.execute(() -> {
            try {
                if (closed) return;
                // GL's first row is the bottom of the camera picture.
                for (int y = 0; y < side; y++) {
                    int from = (side - y - 1) * side;
                    for (int x = 0; x < side; x++) {
                        int c = rgba.get(from + x);
                        argb[y * side + x] = 0xff000000 | (c & 255) << 16 | c & 0xff00 | (c >>> 16) & 255;
                    }
                }
                Bitmap bitmap = Bitmap.createBitmap(argb, side, side, Bitmap.Config.ARGB_8888);
                MPImage image = new BitmapImageBuilder(bitmap).build();
                try {
                    if (detect) trackFace(image, now);
                    if (recognize && !closed) recognizeHand(image, now);
                } finally {
                    image.close();
                }
            } catch (RuntimeException | LinkageError error) {
                noFace = noHands = true;
                FileLog.e(error);
            } finally {
                busy = false;
            }
        });
    }

    private static BaseOptions model(String name) {
        return BaseOptions.builder().setModelAssetPath("nebulagram/" + name + ".task").build();
    }

    private void recognizeHand(MPImage image, long time) {
        try {
            if (hands == null) {
                hands = GestureRecognizer.createFromOptions(ApplicationLoader.applicationContext,
                        GestureRecognizer.GestureRecognizerOptions.builder()
                                .setBaseOptions(model("gesture_recognizer"))
                                .setNumHands(1).setRunningMode(RunningMode.VIDEO).build());
            }
            var results = hands.recognizeForVideo(image, time).gestures();
            var top = results.isEmpty() || results.get(0).isEmpty() ? null : results.get(0).get(0);
            long now = SystemClock.uptimeMillis();
            int type = gate.accept(top == null ? "" : top.categoryName(), top == null ? 0 : top.score(), now);
            if (type != 0 && !closed) reaction = (now << 2) | type;
        } catch (RuntimeException | LinkageError error) {
            noHands = true;
            FileLog.e(error);
        }
    }

    private static final int[] ANCHORS = {33, 133, 362, 263, 13, 14};

    private void trackFace(MPImage image, long time) {
        try {
            if (faces == null) {
                faces = FaceLandmarker.createFromOptions(ApplicationLoader.applicationContext,
                        FaceLandmarker.FaceLandmarkerOptions.builder().setBaseOptions(model("face_landmarker"))
                                .setNumFaces(1).setRunningMode(RunningMode.VIDEO).build());
            }
            var detected = faces.detectForVideo(image, time).faceLandmarks();
            if (detected.isEmpty() || detected.get(0).size() <= 362) return;
            var landmarks = detected.get(0);
            float[] p = new float[6];
            for (int i = 0; i < p.length; i += 2) {
                var a = landmarks.get(ANCHORS[i]);
                var b = landmarks.get(ANCHORS[i + 1]);
                p[i] = (a.x() + b.x()) * .5f;
                p[i + 1] = 1f - (a.y() + b.y()) * .5f;
            }
            Face prev = face(time);
            if (prev != null) {
                for (int i = 0; i < p.length; i++) p[i] += (prev.points[i] - p[i]) * .22f;
            }
            face = new Face(time, p);
        } catch (RuntimeException | LinkageError error) {
            noFace = true;
            FileLog.e(error);
        }
    }

    public void close() {
        closed = true;
        worker.execute(() -> {
            try {
                if (hands != null) hands.close();
            } finally {
                if (faces != null) faces.close();
            }
        });
        worker.shutdown();
    }
}
