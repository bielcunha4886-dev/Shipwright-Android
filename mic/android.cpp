#include <jni.h>
#include <atomic>
#include <algorithm>
#include <cstdint>
#include <cmath>
#include "real_instrument/session.h"
#include "real_instrument/song_catalog.h"

using namespace real_instrument;
namespace {
// 0 = outside ocarina, -1 = controller held, -2 = replay.
// Positive IDs are multiples of 16 so stale detections cannot enter a new song.
std::atomic<int> mutedSession{0};
std::atomic<int> active{0};
std::atomic<int> pending{0};
}

extern "C" void MicGameOutput(int16_t* stereo, int frames) {
    // Silence only the final mix while this recorder owns the current session.
    int session = mutedSession.load();
    if (session > 0 && active == session) std::fill_n(stereo, frames * 2, 0);
}

extern "C" JNIEXPORT void JNICALL Java_com_dishii_soh_OcarinaMic_captureEnded(JNIEnv*, jclass) {
    mutedSession = 0;
}

extern "C" JNIEXPORT jint JNICALL Java_com_dishii_soh_OcarinaMic_listening(JNIEnv*, jclass) {
    return active.load();
}

// One serialized recorder worker. Return MIDI pitch, 0 for silence, -100 for
// no new frame, or -(catalog index + 1) for a complete melody.
extern "C" JNIEXPORT jint JNICALL Java_com_dishii_soh_OcarinaMic_samples(
    JNIEnv* env, jclass, jint session, jshortArray pcm, jint count, jlong offset, jint rate, jfloat gain) {
    if (session < 0 || session != active || count <= 0 || count > 480 ||
        (rate != 48000 && rate != 44100)) return -100;
    static RecognitionSession detector;
    if (!offset) {
        detector.Start();
        mutedSession = session;
    }
    jshort raw[480];
    float audio[480];
    env->GetShortArrayRegion(pcm, 0, count, raw);
    for (int i = 0; i < count; ++i) audio[i] = raw[i] * gain / 32768.f;
    auto result = detector.Process(audio, count, 1, rate, double(offset) / rate);
    if (result.song) {
        int index = 0;
        for (const auto& song : NativeSongCatalog()) {
            if (result.song->id == song.id) {
                mutedSession = 0;
                if (session > 0 && active == session) pending = session | index;
                detector.Start();
                return -1 - index;
            }
            ++index;
        }
    }
    if (!result.hasPitch) return -100;
    return result.pitch.voiced ? int(std::lround(result.pitch.midiPitch)) : 0;
}

extern "C" int MicNote(int enabled, int manual) {
    static const NativeSongDefinition* song = nullptr;
    static unsigned tick = 0;
    static int generation = 0;
    if (!enabled || manual) {
        active = enabled ? -1 : 0;
        song = nullptr;
        pending = 0;
        return -1;
    }
    if (!song) {
        if (active <= 0) {
            generation = (generation & 0x3ffffff0) + 16;
            active = generation;
        }
        int match = pending.exchange(0);
        if ((match & ~15) != active) return -1;
        song = &NativeSongCatalog()[match & 15];
        active = -2;
        tick = 0;
    }
    unsigned index = tick / 15;
    if (index >= song->length) {
        song = nullptr;
        return -1;
    }
    return tick++ % 15 < 10 ? song->notes[index] : -1;
}
