#include "android.cpp"
#include <cassert>
#include <cmath>
#include <algorithm>

int main() {
    JNINativeInterface_ api{};
    api.GetShortArrayRegion = [](JNIEnv*, jshortArray array, jsize, jsize n, jshort* dest) {
        std::copy_n(reinterpret_cast<jshort*>(array), n, dest);
    };
    JNIEnv env{&api};
    auto checkMix = [](bool muted) {
        int16_t mix[] = {21,-17,4,-6,123};
        MicGameOutput(mix, 2);
        assert(mix[0] == (muted ? 0 : 21) && mix[1] == (muted ? 0 : -17));
        assert(mix[2] == (muted ? 0 : 4) && mix[3] == (muted ? 0 : -6) && mix[4] == 123);
    };
    for (int rate : {48000, 44100}) for (bool test : {true, false})
    for (const auto& song : NativeSongCatalog()) {
        MicNote(0, 0);
        if (!test) assert(MicNote(1, 0) == -1);
        checkMix(false);
        int detected = 0;
        int frames = rate / 100;
        int id = active;
        long offset = 0;
        auto send = [&](double hz, int blocks) {
            for (int b = 0; b < blocks; ++b) {
                jshort pcm[480];
                for (int i = 0; i < frames; ++i)
                    pcm[i] = 5000 * std::sin(6.283185307 * hz * (offset+i) / rate);
                int result = Java_com_dishii_soh_OcarinaMic_samples(&env, nullptr, id,
                    reinterpret_cast<jshortArray>(pcm), frames, offset, rate, 1.f);
                if (result < 0 && result != -100) detected = result;
                if (!offset) checkMix(!test);
                offset += frames;
            }
        };
        double frequencies[] = {587.33,698.46,880,987.77,1174.66};
        for (unsigned i = 0; i < song.length; ++i) {
            send(frequencies[song.notes[i]], 25);
            send(0, 10);
        }
        checkMix(false);
        assert(detected == -1 - (&song - NativeSongCatalog().data()));
        if (test) {
            assert(active == 0 && pending == 0);
            continue;
        }
        for (unsigned i = 0; i < song.length; ++i)
            for (int t = 0; t < 15; ++t)
                assert(MicNote(1, 0) == (t < 10 ? song.notes[i] : -1));
        checkMix(false);
        assert(MicNote(1, 1) == -1 && active == -1);
        assert(MicNote(1, 0) == -1 && active > 0 && active != id);
        offset = 0;
        id = active;
        send(0,1);
        checkMix(true);
        Java_com_dishii_soh_OcarinaMic_captureEnded(&env,nullptr);
        checkMix(false);
        offset = 0;
        send(0,1);
        checkMix(true);
        MicNote(0,0);
        checkMix(false);
    }
}
