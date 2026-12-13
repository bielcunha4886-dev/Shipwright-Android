package android.media.audiofx;
import android.media.AudioRecord;

public class AcousticEchoCanceler {
    public static int attached, released;
    private boolean enabled;
    public static boolean isAvailable() { return !AudioRecord.mode.equals("fallback"); }
    public static AcousticEchoCanceler create(int id) {
        assert id == 42;
        attached++;
        return new AcousticEchoCanceler();
    }
    public boolean getEnabled() { return enabled; }
    public int setEnabled(boolean value) {
        if (AudioRecord.mode.equals("switch")) throw new UnsupportedOperationException();
        enabled = value;
        return 0;
    }
    public void release() { released++; }
}
