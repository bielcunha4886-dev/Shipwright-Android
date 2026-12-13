package android.media;

import android.os.SystemClock;
public class AudioRecord {
    public static final int STATE_INITIALIZED = 1, RECORDSTATE_RECORDING = 3, READ_NON_BLOCKING = 1;
    public static String mode;
    public static int opened, released, lastRate, lastSource;
    private int state;
    private long offset;

    public static int getMinBufferSize(int rate, int channel, int format) { return 4096; }
    public AudioRecord(int source, int rate, int channel, int format, int size) {
        opened++;
        lastRate = rate;
        lastSource = source;
    }
    public int getAudioSessionId() { return 42; }
    public int getState() { return mode.equals("fallback") && lastRate == 48000 ? 0 : 1; }
    public void startRecording() {
        if (mode.equals("denied")) throw new SecurityException();
        if (!mode.equals("busy")) state = RECORDSTATE_RECORDING;
    }
    public int getRecordingState() { return state; }
    public void stop() { state = 0; }
    public void release() { released++; }
    public int read(short[] pcm, int start, int n, int flags) {
        assert state == RECORDSTATE_RECORDING;
        SystemClock.now += 10;
        if (mode.equals("failed")) return -6;
        if (mode.equals("zero") || (mode.equals("switch") && lastSource == 1)) return n;
        double[] melody = {987.77,1174.66,880,987.77,1174.66,880};
        for (int i = 0; i < n; i++, offset++) {
            int frame = (int)(offset * 100 / lastRate);
            double hz = frame < 210 && frame % 35 < 25 ? melody[frame / 35] : 0;
            pcm[i] = (short)(5000 * Math.sin(2 * Math.PI * hz * offset / lastRate));
        }
        if (SystemClock.now > 15000) throw new AssertionError("No recognition");
        return n;
    }
}
