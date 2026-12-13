#pragma once
#include <algorithm>
#include <array>
#include <cmath>
#include <cstdint>
#include <mutex>

namespace ocarina {
// The mixer sends stereo S16 at 44.1 kHz in bursts. Keep a bounded history
// of game output only. Never wait for microphone processing on the audio thread.
class GameOutput {
  public:
    static constexpr int capacity = 32768;
    using Buffer = std::array<float, capacity>;
    void write(const int16_t* stereo, int frames) {
        std::unique_lock<std::mutex> guard(lock, std::try_to_lock);
        if (!guard) return;
        for (int i = 0; i < frames; ++i)
            ring[(end++) % capacity] = (int(stereo[2*i]) + stereo[2*i+1]) / 65536.f;
    }
    int64_t snapshot(Buffer& out) {
        std::lock_guard<std::mutex> guard(lock);
        out = ring;
        return end;
    }
  private:
    std::mutex lock;
    Buffer ring{};
    int64_t end = 0;
};

// Work entirely on the recorder thread. Search for the speaker delay, then fit
// a short regularized impulse response. Reject fits without independent evidence
// of echo in the current block, so unrelated sound passes through unchanged.
class EchoFilter {
    static constexpr int window = 2646; // 60 ms on the mixer clock
    static constexpr int maxLag = 17640;
    static constexpr int taps[] = {-9, -3, 0, 3, 9};
    GameOutput::Buffer reference{};
    std::array<float, window> history{};
    int filled = 0, untilSearch = 0;
    double predicted = -1;

    float at(int64_t index) const { return reference[index % GameOutput::capacity]; }

    // Squared normalized cross-correlation, insensitive to volume and polarity.
    float correlation(int64_t start, int stride) const {
        float xy = 0, xx = 0, yy = 0;
        for (int i = 0; i < filled; i += stride) {
            float x = at(start+i), y = history[i];
            xy += x*y;
            xx += x*x;
            yy += y*y;
        }
        return xy*xy / (xx*yy + 1e-15f);
    }

    int64_t locate(int64_t end) {
        int64_t low = std::max<int64_t>(10, end - filled - maxLag), high = end - filled - 12;
        if (high < low) return -1;
        int64_t best = -1;
        float score = 0;
        auto consider = [&](int64_t pos, int stride) {
            if (pos < low || pos > high) return;
            float c = correlation(pos, stride);
            if (c > score) { best = pos; score = c; }
        };
        if (predicted >= 0) {
            int64_t center = std::llround(predicted) - filled;
            for (int d = -4; d <= 4; ++d) consider(center+d, 3);
        }
        if (untilSearch <= 0 && score < .96f) {
            untilSearch = 2646;
            for (int64_t pos = low; pos <= high; pos += 3) consider(pos, 9);
            if (best >= 0) {
                int64_t coarse = best;
                score = 0;
                for (int d = -6; d <= 6; ++d) consider(coarse+d, 2);
            }
        }
        if (best < 0 || correlation(best, 2) < .13f) return -1;
        return best;
    }

    bool fit(int64_t start, double* weights) const {
        double m[5][6]{};
        for (int i = 0; i < filled; i += 3) {
            float v[6];
            for (int j = 0; j < 5; ++j) v[j] = at(start+i+taps[j]);
            v[5] = history[i];
            for (int j = 0; j < 5; ++j)
                for (int k = 0; k < 6; ++k) m[j][k] += v[j]*v[k];
        }
        if (m[2][2] < 1e-5) return false;
        double ridge = m[2][2]*.001;
        for (int j = 0; j < 5; ++j) m[j][j] += ridge;
        for (int j = 0; j < 5; ++j) {
            double pivot = m[j][j];
            if (pivot <= 0) return false;
            for (int k = j; k < 6; ++k) m[j][k] /= pivot;
            for (int row = 0; row < 5; ++row) {
                if (row == j) continue;
                double multiple = m[row][j];
                for (int k = j; k < 6; ++k) m[row][k] -= multiple*m[j][k];
            }
        }
        for (int j = 0; j < 5; ++j) weights[j] = m[j][5];
        return true;
    }

  public:
    void reset() { filled = untilSearch = 0; predicted = -1; }

    bool process(GameOutput& output, float* audio, int count, int rate) {
        if (count < 1 || count > 480 || (rate != 48000 && rate != 44100)) return false;
        double ratio = 44100. / rate;
        int n = int(std::lround(count*ratio));
        int keep = std::min(filled, window-n);
        if (keep < filled) std::move(history.begin()+filled-keep,history.begin()+filled,history.begin());
        for (int i = 0; i < n; ++i) {
            double p = i/ratio;
            int a = std::min(count-1,int(p));
            history[keep+i] = audio[a] + (audio[std::min(a+1,count-1)]-audio[a])*(p-a);
        }
        filled = keep+n;
        if (predicted >= 0) predicted += count*ratio;
        untilSearch = std::max(0, untilSearch - n);
        if (filled < 1323) return false;
        auto end = output.snapshot(reference);
        int64_t start = locate(end);
        if (start < 0) return false;
        predicted = start+filled;
        double weights[5];
        if (!fit(start,weights)) return false;
        float clean[480];
        double original = 0, residual = 0;
        for (int i = 0; i < count; ++i) {
            double p = i*ratio;
            int64_t base = start+keep+int(p);
            double echo = 0;
            for (int j = 0; j < 5; ++j) {
                int64_t a = base+taps[j];
                echo += weights[j]*(at(a)+(at(a+1)-at(a))*(p-int(p)));
            }
            clean[i] = float(audio[i]-echo);
            original += audio[i]*audio[i];
            residual += clean[i]*clean[i];
        }
        if (original < 1e-10 || residual > .92*original) return false;
        if (residual < .003*original) std::fill_n(audio,count,0.f);
        else std::copy_n(clean,count,audio);
        return true;
    }
};
}
