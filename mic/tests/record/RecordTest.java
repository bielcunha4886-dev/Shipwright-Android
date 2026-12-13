package com.dishii.soh;

import android.media.AudioRecord;
import android.os.SystemClock;

// Use the actual JVM/JNI bridge and detector with a simulated Android audio driver.
public class RecordTest {
    public static void main(String[] args) throws Exception {
        System.load(args[0]);
        for (String mode : new String[]{"normal", "fallback", "switch", "zero", "busy", "denied", "failed"}) {
            AudioRecord.mode = mode;
            AudioRecord.opened = AudioRecord.released = 0;
            SystemClock.now = 0;
            int[] observed = new int[3];
            OcarinaMic worker = new OcarinaMic((source, status, level, pitch, song, finished) -> {
                if (pitch == 83 && level > 0) observed[0]++;
                if (song >= 0) {
                    assert song == 0;
                    observed[1]++;
                    source.cancelCapture();
                }
                if (finished) observed[2]++;
            }, 1f);
            worker.start();
            worker.join(10000);
            assert !worker.isAlive();
            assert AudioRecord.opened == AudioRecord.released;
            assert android.media.audiofx.AcousticEchoCanceler.attached == android.media.audiofx.AcousticEchoCanceler.released;
            if (mode.equals("normal") || mode.equals("fallback") || mode.equals("switch")) {
                assert observed[0] > 0 && observed[1] == 1 && observed[2] == 0 : mode;
                if (mode.equals("fallback")) assert AudioRecord.lastRate == 44100;
                if (mode.equals("switch")) assert AudioRecord.lastSource == 6;
            } else {
                assert observed[1] == 0 && observed[2] == 1;
                assert AudioRecord.opened == (mode.equals("denied") ? 1 : 4);
            }
            System.out.println("AudioRecord " + mode + " OK");
        }
    }
}
