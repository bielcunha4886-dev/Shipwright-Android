#include <jni.h>
#include <atomic>
#include "real_instrument/session.h"
#include "real_instrument/song_catalog.h"

using namespace real_instrument;
namespace {
std::atomic<int> active{0};
std::atomic<int> pending{0};
std::atomic<int> generation{0};
}

extern "C" JNIEXPORT jint JNICALL Java_com_dishii_soh_OcarinaMic_listening(JNIEnv*, jclass) {
    return active.load();
}

// Only the serialized AudioRecord worker touches the detector.
extern "C" JNIEXPORT void JNICALL Java_com_dishii_soh_OcarinaMic_samples(
    JNIEnv* env, jclass, jint session, jshortArray pcm, jint count, jlong offset) {
    if (session != active || count <= 0 || count > 480) return;
    static RecognitionSession detector;
    if (!offset) detector.Start();
    jshort raw[480];
    float audio[480];
    env->GetShortArrayRegion(pcm, 0, count, raw);
    for (int i = 0; i < count; ++i) audio[i] = raw[i] / 32768.f;
    auto result = detector.Process(audio, count, 1, 48000, offset / 48000.);
    if (!result.song) return;
    int index = 0;
    for (const auto& song : NativeSongCatalog()) {
        if (result.song->id == song.id) {
            pending = session | index;
            return;
        }
        ++index;
    }
}

// Called on the game's audio tick. Return a note index or -1 for release.
extern "C" int MicNote(int enabled, int manual) {
    static const NativeSongDefinition* song = nullptr;
    static unsigned tick = 0;
    static bool blocked = false;
    if (!enabled || manual) {
        active = 0;
        song = nullptr;
        blocked = enabled;
        return -1;
    }
    if (blocked) return -1;
    if (!song) {
        if (!active) active = generation.fetch_add(16) + 16;
        int match = pending.exchange(0);
        if ((match & ~15) != active) return -1;
        song = &NativeSongCatalog()[match & 15];
        active = 0;
        tick = 0;
    }
    unsigned index = tick / 15;
    if (index >= song->length) {
        song = nullptr;
        return -1;
    }
    return tick++ % 15 < 10 ? song->notes[index] : -1;
}
