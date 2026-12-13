package com.dishii.soh;

import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.audiofx.AcousticEchoCanceler;
import android.media.MediaRecorder;
import android.os.SystemClock;
import android.util.Log;

final class OcarinaMic extends Thread {
    static native int listening();
    private static native void captureEnded();
    private static native int samples(int session, short[] pcm, int count, long offset, int rate, float gain);

    interface Listener {
        void update(OcarinaMic source, String status, int level, int pitch, int song, boolean finished);
    }

    private final Listener listener;
    private volatile boolean cancelled;
    volatile float gain = 1f;

    OcarinaMic(Listener listener, float gain) {
        super("OcarinaMic");
        this.listener = listener;
        this.gain = gain;
    }

    void cancelCapture() {
        cancelled = true;
        interrupt();
    }

    @Override public void run() {
        // Serialize recorders and JNI detector state across quick taps or activity recreation.
        synchronized (OcarinaMic.class) {
            int[] rates = {48000, 44100, 48000, 44100};
            String reason = "Microfone indisponível";
            for (int i = 0; !cancelled && i < rates.length; i++) {
                int input = i < 2 ? MediaRecorder.AudioSource.MIC : MediaRecorder.AudioSource.VOICE_RECOGNITION;
                try {
                    capture(rates[i], input);
                    return;
                } catch (SecurityException denied) {
                    reason = "Permita o microfone nas configurações";
                    break;
                } catch (RuntimeException error) {
                    Log.w("OcarinaMic", "Falha na entrada " + input + " a " + rates[i], error);
                    reason = error instanceof IllegalStateException ? error.getMessage() : "Falha na captura";
                    if (!cancelled) listener.update(this, "Tentando outra entrada…", 0, 0, -1, false);
                } catch (InterruptedException stopped) {
                    return;
                }
            }
            if (!cancelled) listener.update(this, reason == null ? "Falha na captura" : reason, 0, 0, -1, true);
        }
    }

    // Use the platform effect when available without switching to call mode,
    // forcing a new audio route or changing playback volume.
    private static AcousticEchoCanceler attachEchoControl(AudioRecord recorder) {
        AcousticEchoCanceler effect = null;
        try {
            if (!AcousticEchoCanceler.isAvailable()) return null;
            effect = AcousticEchoCanceler.create(recorder.getAudioSessionId());
            if (effect == null) return null;
            if (!effect.getEnabled()) effect.setEnabled(true);
            if (effect.getEnabled()) return effect;
        } catch (RuntimeException unavailable) {
            Log.w("OcarinaMic", "Usando apenas o filtro do jogo", unavailable);
        }
        releaseEchoControl(effect);
        return null;
    }

    private static void releaseEchoControl(AcousticEchoCanceler effect) {
        if (effect == null) return;
        try {
            effect.release();
        } catch (RuntimeException error) {
            Log.w("OcarinaMic", "Falha ao encerrar efeito de áudio", error);
        }
    }

    private void capture(int rate, int input) throws InterruptedException {
        int channel = AudioFormat.CHANNEL_IN_MONO;
        int format = AudioFormat.ENCODING_PCM_16BIT;
        int min = AudioRecord.getMinBufferSize(rate, channel, format);
        if (min <= 0) throw new IllegalStateException("Formato de áudio indisponível");
        AudioRecord recorder = new AudioRecord(input, rate, channel, format, Math.max(min * 2, rate / 4));
        AcousticEchoCanceler effect = null;
        try {
            if (cancelled) return;
            if (recorder.getState() != AudioRecord.STATE_INITIALIZED)
                throw new IllegalStateException("Entrada de áudio indisponível");
            effect = attachEchoControl(recorder);
            recorder.startRecording();
            if (recorder.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING)
                throw new IllegalStateException("Microfone ocupado ou bloqueado");
            short[] pcm = new short[rate / 100];
            long offset = 0, lastRead = SystemClock.elapsedRealtime(), lastSignal = lastRead, nextUi = 0;
            int previous = Integer.MIN_VALUE, pitch = 0, peak = 0;
            String rateLabel = rate == 48000 ? "48 kHz" : "44,1 kHz";
            while (!cancelled) {
                int n = recorder.read(pcm, 0, pcm.length, AudioRecord.READ_NON_BLOCKING);
                long now = SystemClock.elapsedRealtime();
                if (n < 0 || now - lastRead > 1600)
                    throw new IllegalStateException("Sem resposta do microfone");
                if (n == 0) { Thread.sleep(5); continue; }
                if (cancelled) return;
                lastRead = now;
                int session = listening();
                if (session != previous) {
                    previous = session;
                    offset = 0;
                    pitch = 0;
                }
                for (int i = 0; i < n; i++) peak = Math.max(peak, Math.abs((int) pcm[i]));
                if (peak > 0) lastSignal = now;
                if (now - lastSignal > 2500)
                    throw new IllegalStateException("Áudio zerado · confira o microfone");
                int result = session < 0 ? -100 : samples(session, pcm, n, offset, rate, gain);
                offset += n;
                if (result >= 0) pitch = result;
                int song = result < 0 && result >= -12 ? -result - 1 : -1;
                if (now >= nextUi || song >= 0) {
                    String status = session == -1 ? "Solte os botões de nota" :
                            session == -2 ? "Link tocando…" :
                            now - lastSignal > 700 ? "Sem sinal do microfone" :
                            (session == 0 ? "Teste · " : "Ouvindo · ") + rateLabel;
                    listener.update(this, status, peak, pitch, song, false);
                    if (song >= 0 && session > 0) return;
                    peak = 0;
                    nextUi = now + 65;
                }
            }
        } finally {
            captureEnded();
            try {
                if (recorder.getRecordingState() == AudioRecord.RECORDSTATE_RECORDING) recorder.stop();
            } finally {
                releaseEchoControl(effect);
                recorder.release();
            }
        }
    }
}
