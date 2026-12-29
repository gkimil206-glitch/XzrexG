// Efek suara PCM 16-bit mono. Tanpa dependency Android supaya bisa dites di host.
#pragma once
#include <algorithm>
#include <cmath>
#include <cstdint>
#include <vector>

namespace xz {

enum Effect { NORMAL = 0, ANAK = 1, LEMBUT = 2, RADIO = 3, ROBOT = 4, BERAT = 5, MONSTER = 6, TUPAI = 7, GEMA = 8, ALIEN = 9,
              ANAK_COWOK = 10, CEWEK = 11, COWOK = 12 };

constexpr float PI = 3.14159265358979f;

// Pitch shift granular: dua pembacaan bergeser setengah jendela, di-crossfade.
inline std::vector<float> pitchShift(const std::vector<float> &in, float ratio, int rate) {
    const float window = rate * 0.040f;
    std::vector<float> out(in.size(), 0.f);
    auto at = [&](float pos) {
        if (pos < 0.f) return 0.f;
        size_t i = static_cast<size_t>(pos);
        if (i + 1 >= in.size()) return 0.f;
        float f = pos - i;
        return in[i] * (1.f - f) + in[i + 1] * f;
    };
    float phase = 0.f;
    for (size_t n = 0; n < in.size(); n++) {
        float p2 = std::fmod(phase + 0.5f, 1.f);
        float g1 = std::sin(PI * phase), g2 = std::sin(PI * p2);
        out[n] = g1 * g1 * at(n - (1.f - phase) * window) + g2 * g2 * at(n - (1.f - p2) * window);
        phase += (ratio - 1.f) / window;
        phase -= std::floor(phase);
    }
    return out;
}

inline void lowPass(std::vector<float> &s, float hz, int rate) {
    const float k = 1.f - std::exp(-2.f * PI * hz / rate);
    float y = 0.f;
    for (float &x : s) { y += k * (x - y); x = y; }
}

inline void highPass(std::vector<float> &s, float hz, int rate) {
    std::vector<float> low(s);
    lowPass(low, hz, rate);
    for (size_t i = 0; i < s.size(); i++) s[i] -= low[i];
}

inline void process(int16_t *pcm, size_t count, int rate, int effect, float amount) {
    if (effect == NORMAL || count == 0 || rate <= 0) return;
    amount = std::min(1.f, std::max(0.f, amount));
    std::vector<float> s(count);
    for (size_t i = 0; i < count; i++) s[i] = pcm[i] / 32768.f;

    if (effect == ANAK) {
        s = pitchShift(s, 1.f + 0.7f * amount, rate);
    } else if (effect == ANAK_COWOK) {
        s = pitchShift(s, 1.f + 0.45f * amount, rate);
    } else if (effect == CEWEK) {
        s = pitchShift(s, 1.f + 0.45f * amount, rate);
        highPass(s, 80.f + 170.f * amount, rate);
    } else if (effect == COWOK) {
        s = pitchShift(s, 1.f - 0.22f * amount, rate);
    } else if (effect == LEMBUT) {
        s = pitchShift(s, 1.f + 0.15f * amount, rate);
        lowPass(s, 7000.f - 5000.f * amount, rate);
    } else if (effect == RADIO) {
        highPass(s, 200.f + 500.f * amount, rate);
        lowPass(s, 4000.f - 1500.f * amount, rate);
        for (float &x : s) x = std::tanh(x * (1.f + 5.f * amount));
    } else if (effect == ROBOT) {
        for (size_t i = 0; i < s.size(); i++) {
            float carrier = std::sin(2.f * PI * 60.f * (i % rate) / rate);
            s[i] *= (1.f - amount) + amount * carrier;
        }
    } else if (effect == BERAT) {
        s = pitchShift(s, 1.f - 0.3f * amount, rate);
    } else if (effect == MONSTER) {
        s = pitchShift(s, 1.f - 0.45f * amount, rate);
        lowPass(s, 5000.f - 2500.f * amount, rate);
        for (float &x : s) x = std::tanh(x * (1.f + 3.f * amount));
    } else if (effect == TUPAI) {
        s = pitchShift(s, 1.f + amount, rate);
    } else if (effect == GEMA) {
        const size_t delay = static_cast<size_t>(rate / 4);
        for (size_t i = delay; delay > 0 && i < s.size(); i++) s[i] += s[i - delay] * 0.7f * amount;
    } else if (effect == ALIEN) {
        s = pitchShift(s, 1.f + 0.3f * amount, rate);
        for (size_t i = 0; i < s.size(); i++) {
            float carrier = std::sin(2.f * PI * 180.f * (i % rate) / rate);
            s[i] *= (1.f - 0.6f * amount) + 0.6f * amount * carrier;
        }
    }
    for (size_t i = 0; i < count; i++) {
        pcm[i] = static_cast<int16_t>(std::min(1.f, std::max(-1.f, s[i])) * 32767.f);
    }
}

}  // namespace xz
