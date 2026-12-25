package app.nebulagram.ui;

import android.content.Context;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.os.Build;
import android.os.Handler;
import android.util.Size;
import androidx.camera.camera2.interop.Camera2CameraInfo;
import androidx.camera.core.CameraInfo;
import androidx.camera.lifecycle.ProcessCameraProvider;
import com.google.common.util.concurrent.ListenableFuture;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import org.telegram.messenger.FileLog;

/** Resolve CameraX physical cameras on the recorder queue, without binding a second camera. */
public final class NebulaCameraXLenses {
    private NebulaCameraXLenses() {}

    public static void load(Context context, Handler worker, String logicalId, Size size,
                            Consumer<List<NebulaRoundLens>> callback) {
        if (Build.VERSION.SDK_INT < 28) return;
        try {
            CameraManager manager = (CameraManager) context.getSystemService(Context.CAMERA_SERVICE);
            CameraCharacteristics logical = manager.getCameraCharacteristics(logicalId);
            if (logical.getPhysicalCameraIds().size() < 2) return;
            ListenableFuture<ProcessCameraProvider> ready = ProcessCameraProvider.getInstance(context);
            ready.addListener(() -> {
                try {
                    for (CameraInfo camera : ready.get().getAvailableCameraInfos()) {
                        if (!logicalId.equals(Camera2CameraInfo.from(camera).getCameraId())) continue;
                        List<NebulaRoundLens> available = new ArrayList<>();
                        for (CameraInfo module : camera.getPhysicalCameraInfos()) {
                            try {
                                String id = Camera2CameraInfo.from(module).getCameraId();
                                CameraCharacteristics physical = manager.getCameraCharacteristics(id);
                                StreamConfigurationMap map = physical.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
                                Size[] sizes = map == null ? null : map.getOutputSizes(SurfaceTexture.class);
                                if (sizes == null || !Arrays.asList(sizes).contains(size)) continue;
                                available.add(new NebulaRoundLens(id, NebulaCameraZoom.focal(physical)));
                            } catch (Exception ignored) {
                                // A vendor can expose a depth-only or inaccessible auxiliary sensor.
                            }
                        }
                        callback.accept(NebulaRoundLens.rank(available, NebulaCameraZoom.focal(logical)));
                        return;
                    }
                } catch (Exception | LinkageError error) { FileLog.e(error); }
            }, task -> worker.post(task));
        } catch (Exception | LinkageError error) { FileLog.e(error); }
    }
}
