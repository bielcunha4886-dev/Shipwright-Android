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
    for (const auto& song : NativeSongCatalog()) {
        MicNote(0, 0);
        assert(MicNote(1, 0) == -1);
        int id = active;
        long offset = 0;
        auto send = [&](double hz, int blocks) {
            for (int b = 0; b < blocks; ++b) {
                jshort pcm[480];
                for (int i = 0; i < 480; ++i)
                    pcm[i] = 5000 * std::sin(6.283185307 * hz * (offset+i) / 48000);
                Java_com_dishii_soh_OcarinaMic_samples(&env, nullptr, id,
                    reinterpret_cast<jshortArray>(pcm), 480, offset);
                offset += 480;
            }
        };
        double frequencies[] = {587.33,698.46,880,987.77,1174.66};
        for (unsigned i = 0; i < song.length; ++i) {
            send(frequencies[song.notes[i]], 25);
            send(0, 10);
        }
        for (unsigned i = 0; i < song.length; ++i)
            for (int t = 0; t < 15; ++t)
                assert(MicNote(1, 0) == (t < 10 ? song.notes[i] : -1));
        assert(MicNote(1, 1) == -1 && active == 0);
        assert(MicNote(1, 0) == -1 && active == 0);
    }
}
