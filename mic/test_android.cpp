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
    for (int rate : {48000, 44100}) for (bool test : {true, false})
    for (const auto& song : NativeSongCatalog()) {
        MicNote(0, 0);
        if (!test) assert(MicNote(1, 0) == -1);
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
                offset += frames;
            }
        };
        double frequencies[] = {587.33,698.46,880,987.77,1174.66};
        for (unsigned i = 0; i < song.length; ++i) {
            send(frequencies[song.notes[i]], 25);
            send(0, 10);
        }
        assert(detected == -1 - (&song - NativeSongCatalog().data()));
        if (test) {
            assert(active == 0 && pending == 0);
            continue;
        }
        for (unsigned i = 0; i < song.length; ++i)
            for (int t = 0; t < 15; ++t)
                assert(MicNote(1, 0) == (t < 10 ? song.notes[i] : -1));
        assert(MicNote(1, 1) == -1 && active == -1);
        assert(MicNote(1, 0) == -1 && active > 0 && active != id);
    }
}
