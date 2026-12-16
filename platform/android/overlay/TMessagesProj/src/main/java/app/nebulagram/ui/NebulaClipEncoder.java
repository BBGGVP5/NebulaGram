package app.nebulagram.ui;

import android.graphics.*;
import android.media.*;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.os.SystemClock;
import org.telegram.messenger.video.AudioDecoder;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.concurrent.atomic.AtomicBoolean;

/** Short local lyric clips. Audio is bounded to 30s of compressed AAC, video is streamed. */
final class NebulaClipEncoder {
    interface Progress { void update(int percent); }
    private static final int W = 432, H = 768, FPS = 24;
    private static final int EOS = MediaCodec.BUFFER_FLAG_END_OF_STREAM;
    private final AtomicBoolean cancelled;
    private final Progress progress;
    private final ArrayList<byte[]> packets = new ArrayList<>();
    private final ArrayList<Long> timestamps = new ArrayList<>();
    private MediaFormat audioFormat;
    private final int[] pixels = new int[W*H];
    private final byte[] yuv = new byte[W*H*3/2];
    private final Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Rect full = new Rect(0,0,W,H);
    private StaticLayout layout;
    private int lineIndex = -1;

    NebulaClipEncoder(AtomicBoolean cancel, Progress listener) {
        cancelled = cancel;
        progress = listener;
    }

    private void check(long last) throws IOException {
        if (cancelled.get() || SystemClock.elapsedRealtime() - last > 15000) throw new IOException("Encoder stopped");
    }

    private void audio(File input, long start, long end) throws IOException {
        AudioDecoder decoder = new AudioDecoder(input.getAbsolutePath());
        MediaCodec encoder = null;
        try {
            decoder.setStartTimeUs(start * 1000);
            decoder.setEndTimeUs(end * 1000);
            decoder.start();
            AudioDecoder.DecodedBufferData pcm = decoder.decode();
            int rate = decoder.getSampleRate(), channels = decoder.getChannelCount();
            if (rate < 8000 || rate > 96000 || channels < 1 || channels > 2) throw new IOException("Unsupported audio");
            MediaFormat format = MediaFormat.createAudioFormat("audio/mp4a-latm", rate, channels);
            format.setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC);
            format.setInteger(MediaFormat.KEY_BIT_RATE, 128000);
            encoder = MediaCodec.createEncoderByType("audio/mp4a-latm");
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
            encoder.start();
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            long frames = 0, max = rate * (end-start) / 1000;
            boolean sent = false;
            long last = SystemClock.elapsedRealtime();
            while (true) {
                check(last);
                int index = sent ? -1 : encoder.dequeueInputBuffer(5000);
                if (index >= 0) {
                    if (pcm == null && !decoder.isDecodingDone()) pcm = decoder.decode();
                    ByteBuffer buf = encoder.getInputBuffer(index);
                    buf.clear();
                    int bytes = 0;
                    if (pcm != null && pcm.byteBuffer != null && frames < max) {
                        ByteBuffer src = pcm.byteBuffer;
                        bytes = (int)Math.min(Math.min(buf.remaining(), src.remaining()), (max-frames)*channels*2);
                        bytes -= bytes % (channels*2);
                        int limit = src.limit();
                        src.limit(src.position()+bytes);
                        buf.put(src);
                        src.limit(limit);
                        if (src.remaining() < channels*2) {
                            decoder.releaseOutputBuffer(pcm.index);
                            pcm = null;
                        }
                    }
                    sent = bytes == 0;
                    encoder.queueInputBuffer(index, 0, bytes, frames*1000000/rate, sent ? EOS : 0);
                    frames += bytes/(channels*2);
                }
                int out = encoder.dequeueOutputBuffer(info, 5000);
                if (out == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) audioFormat = encoder.getOutputFormat();
                if (out < 0) continue;
                last = SystemClock.elapsedRealtime();
                if (info.size > 0 && (info.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                    byte[] data = new byte[info.size];
                    encoder.getOutputBuffer(out).get(data);
                    timestamps.add((long)packets.size()*1024*1000000/rate);
                    packets.add(data);
                }
                encoder.releaseOutputBuffer(out, false);
                if ((info.flags & EOS) != 0) break;
            }
            if (audioFormat == null || packets.isEmpty() || frames < rate / 4) throw new IOException("Missing audio");
        } finally {
            if (encoder != null) encoder.release();
            decoder.release();
        }
    }

    void render(File input, File target, NebulaLrc lyrics, long start, long end, Bitmap art) throws IOException {
        if (start < 0 || end-start < 300 || end-start > 30000) throw new IOException("Invalid duration");
        audio(input, start, end);
        progress.update(8);
        MediaCodec codec = MediaCodec.createEncoderByType("video/avc");
        MediaMuxer mux = null;
        Bitmap frame = null;
        try {
            MediaFormat format = MediaFormat.createVideoFormat("video/avc", W, H);
            format.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible);
            format.setInteger(MediaFormat.KEY_BIT_RATE, 1650000);
            format.setInteger(MediaFormat.KEY_FRAME_RATE, FPS);
            format.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1);
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
            codec.start();
            mux = new MediaMuxer(target.getAbsolutePath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
            frame = Bitmap.createBitmap(W,H,Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(frame);
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo(), a = new MediaCodec.BufferInfo();
            int video = -1, sound = -1, packet = 0, n = 0, written = 0;
            int count = (int)(((end-start)*FPS+999)/1000);
            long last = SystemClock.elapsedRealtime();
            while (true) {
                check(last);
                int slot = n > count ? -1 : codec.dequeueInputBuffer(5000);
                if (slot >= 0) {
                    if (n < count) {
                        draw(canvas, lyrics, start+n*1000L/FPS, end, art, n/(float)Math.max(1,count-1));
                        frame.getPixels(pixels,0,W,0,0,W,H);
                        Image image = codec.getInputImage(slot);
                        if (image == null) throw new IOException("No video input image");
                        upload(image);
                    }
                    codec.queueInputBuffer(slot,0,n == count ? 0 : yuv.length,n*1000000L/FPS,n == count ? EOS : 0);
                    n++;
                }
                int out = codec.dequeueOutputBuffer(info,5000);
                if (out == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    video = mux.addTrack(codec.getOutputFormat());
                    sound = mux.addTrack(audioFormat);
                    mux.start();
                }
                if (out < 0) continue;
                last = SystemClock.elapsedRealtime();
                if (info.size > 0 && (info.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                    while (packet < packets.size() && timestamps.get(packet) <= info.presentationTimeUs+1000000/FPS
                            && timestamps.get(packet) < (end-start)*1000) {
                        byte[] bytes = packets.get(packet);
                        a.set(0,bytes.length,timestamps.get(packet++),MediaCodec.BUFFER_FLAG_KEY_FRAME);
                        mux.writeSampleData(sound,ByteBuffer.wrap(bytes),a);
                    }
                    mux.writeSampleData(video,codec.getOutputBuffer(out),info);
                    progress.update(8 + 91 * ++written/count);
                }
                codec.releaseOutputBuffer(out,false);
                if ((info.flags & EOS) != 0) break;
            }
            if (written == 0 || packet == 0) throw new IOException("Empty output");
            mux.stop();
        } finally {
            codec.release();
            if (frame != null) frame.recycle();
            if (mux != null) mux.release();
        }
    }

    // Respect the codec's row stride and planar or interleaved chroma.
    private void upload(Image image) {
        int uv = W*H;
        for (int j=0; j<H; j++) for (int i=0; i<W; i++) {
            int k=j*W+i, c=pixels[k], r=c>>16&255, g=c>>8&255, b=c&255;
            yuv[k]=(byte)(16+((66*r+129*g+25*b+128)>>8));
            if (((i|j)&1)==0) {
                yuv[uv]=(byte)(128+((-38*r-74*g+112*b+128)>>8));
                yuv[uv++ + W*H/4]=(byte)(128+((112*r-94*g-18*b+128)>>8));
            }
        }
        int src=0;
        for (Image.Plane plane : image.getPlanes()) {
            int w=src==0?W:W/2, h=src==0?H:H/2, step=plane.getPixelStride();
            ByteBuffer dst=plane.getBuffer();
            int base=dst.position();
            for (int j=0;j<h;j++) {
                int row=base+j*plane.getRowStride();
                if (step==1) { dst.position(row); dst.put(yuv,src,w); src+=w; }
                else for (int i=0;i<w;i++) dst.put(row+i*step,yuv[src++]);
            }
        }
    }

    private void draw(Canvas c, NebulaLrc lrc, long now, long end, Bitmap art, float position) {
        c.drawColor(0xff24223e);
        if (art != null) {
            c.drawBitmap(art,null,full,brush);
            c.drawColor(0x99051120);
        } else {
            brush.setShader(new RadialGradient(90+position*290,270+position*200,430,0xff77579e,0xff161827,Shader.TileMode.CLAMP));
            c.drawRect(full,brush);
            brush.setShader(null);
        }
        int index = lrc.index(now);
        if (index >= 0) {
            NebulaLrc.Line line = lrc.lines.get(index);
            long until = index+1<lrc.lines.size()?Math.min(end,lrc.lines.get(index+1).time):end;
            if (lineIndex != index) {
                text.setTypeface(Typeface.DEFAULT_BOLD);
                text.setTextSize(32);
                layout = StaticLayout.Builder.obtain(line.text,0,line.text.length(),text,W-60)
                    .setAlignment(Layout.Alignment.ALIGN_CENTER).setMaxLines(9).setIncludePad(false).build();
                lineIndex=index;
            }
            float sung = NebulaLrc.sung(line,now,until);
            if (sung < 0) sung = line.text.length()*Math.min(1f,(now-line.time)/(float)Math.max(1,until-line.time));
            c.save();
            c.translate(30,(H-layout.getHeight())/2f+12*Math.max(0,1-(now-line.time)/220f));
            text.setColor(0x77ffffff);
            layout.draw(c);
            Path highlight = new Path();
            layout.getSelectionPath(0, Math.min(line.text.length(),(int)Math.ceil(sung)),highlight);
            c.clipPath(highlight);
            text.setColor(Color.WHITE);
            text.setShadowLayer(9,0,0,0xaaffffff);
            layout.draw(c);
            text.clearShadowLayer();
            c.restore();
        }
        brush.setColor(0x55ffffff);
        c.drawRoundRect(42,H-96,W-42,H-93,2,2,brush);
        brush.setColor(Color.WHITE);
        c.drawRoundRect(42,H-96,42+(W-84)*position,H-93,2,2,brush);
        brush.setTextAlign(Paint.Align.CENTER);
        brush.setTextSize(14);
        c.drawText("NebulaGram",W*.5f,H-48,brush);
    }
}
