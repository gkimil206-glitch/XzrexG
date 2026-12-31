#include <jni.h>
#include <vector>
#include <chrono>
#include <cmath>

/**
 * Struktur data titik sentuh multi-touch pada lapisan C++.
 */
struct TitikSentuhAsli {
    int nomorUrut;
    float koordinatSumbuX;
    float koordinatSumbuY;
    long long waktuMulaiMikrodetik;
    long long durasiTekanMikrodetik;
};

static std::vector<TitikSentuhAsli> daftarTitikSentuhGlobal;

extern "C" JNIEXPORT void JNICALL
Java_com_xzrex_c_MesinMakroAsli_bersihkanDaftarTitikSentuh(
        JNIEnv* lingkunganJni,
        jobject objekPanggil) {
    daftarTitikSentuhGlobal.clear();
}

extern "C" JNIEXPORT void JNICALL
Java_com_xzrex_c_MesinMakroAsli_tambahTitikSentuhAsli(
        JNIEnv* lingkunganJni,
        jobject objekPanggil,
        jint nomorUrut,
        jfloat koordinatSumbuX,
        jfloat koordinatSumbuY,
        jlong waktuMulaiMilidetik,
        jlong durasiTekanMilidetik) {
    TitikSentuhAsli titikBaru;
    titikBaru.nomorUrut = nomorUrut;
    titikBaru.koordinatSumbuX = koordinatSumbuX;
    titikBaru.koordinatSumbuY = koordinatSumbuY;
    titikBaru.waktuMulaiMikrodetik = waktuMulaiMilidetik * 1000LL;
    titikBaru.durasiTekanMikrodetik = durasiTekanMilidetik * 1000LL;
    daftarTitikSentuhGlobal.push_back(titikBaru);
}

extern "C" JNIEXPORT jint JNICALL
Java_com_xzrex_c_MesinMakroAsli_dapatkanJumlahTitikSentuh(
        JNIEnv* lingkunganJni,
        jobject objekPanggil) {
    return static_cast<jint>(daftarTitikSentuhGlobal.size());
}

/**
 * Mengoptimalkan kalkulasi jalur titik sentuh presisi tinggi (multi-touch Gloo Wall Fast).
 */
extern "C" JNIEXPORT jfloatArray JNICALL
Java_com_xzrex_c_MesinMakroAsli_kalkulasiJalurPresisiTinggi(
        JNIEnv* lingkunganJni,
        jobject objekPanggil,
        jfloat faktorPengaliKecepatan) {
    int jumlahTitik = static_cast<int>(daftarTitikSentuhGlobal.size());
    if (jumlahTitik == 0) {
        return lingkunganJni->NewFloatArray(0);
    }

    std::vector<float> hasilKalkulasi;
    hasilKalkulasi.reserve(jumlahTitik * 4);

    float faktorAman = (faktorPengaliKecepatan <= 0.05f) ? 1.0f : faktorPengaliKecepatan;

    for (const auto& titik : daftarTitikSentuhGlobal) {
        hasilKalkulasi.push_back(titik.koordinatSumbuX);
        hasilKalkulasi.push_back(titik.koordinatSumbuY);
        hasilKalkulasi.push_back(static_cast<float>(titik.waktuMulaiMikrodetik / 1000LL) / faktorAman);
        hasilKalkulasi.push_back(static_cast<float>(titik.durasiTekanMikrodetik / 1000LL) / faktorAman);
    }

    jfloatArray larikHasilJava = lingkunganJni->NewFloatArray(static_cast<jsize>(hasilKalkulasi.size()));
    lingkunganJni->SetFloatArrayRegion(larikHasilJava, 0, static_cast<jsize>(hasilKalkulasi.size()), hasilKalkulasi.data());
    return larikHasilJava;
}
