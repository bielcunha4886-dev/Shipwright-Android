package com.dishii.soh;

import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.util.Log;
import java.util.function.BooleanSupplier;

final class OcarinaMic {
    static native int listening();
    private static native void samples(int session, short[] pcm, int count, long offset);

    static synchronized void capture(int session, BooleanSupplier foreground) throws InterruptedException {
        int channel = AudioFormat.CHANNEL_IN_MONO;
        int format = AudioFormat.ENCODING_PCM_16BIT;
        int min = AudioRecord.getMinBufferSize(48000, channel, format);
        AudioRecord recorder = null;
        try {
            if (min <= 0) throw new IllegalStateException("48 kHz unavailable");
            if (!foreground.getAsBoolean() || listening() != session) return;
            recorder = new AudioRecord(MediaRecorder.AudioSource.MIC, 48000, channel, format,
                                       Math.max(min, 9600));
            recorder.startRecording();
            short[] pcm = new short[480];
            long offset = 0;
            while (foreground.getAsBoolean() && listening() == session) {
                int n = recorder.read(pcm, 0, pcm.length);
                if (n <= 0) throw new IllegalStateException("AudioRecord.read " + n);
                if (foreground.getAsBoolean()) samples(session, pcm, n, offset);
                offset += n;
            }
            return;
        } catch (RuntimeException error) {
            Log.w("OcarinaMic", "Microfone indisponível", error);
        } finally {
            if (recorder != null) recorder.release();
        }
        Thread.sleep(2000);
    }
}
