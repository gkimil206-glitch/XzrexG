#include <jni.h>
#include <vector>
#include <chrono>
#include <cmath>

/**
 * Struktur data titik sentuh pada lapisan kode asli C++.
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
 * Mengoptimalkan jalur sentuhan banyak titik dan mengembalikan larik koordinat presisi.
 */
extern "C" JNIEXPORT jfloatArray JNICALL
Java_com_xzrex_c_MesinMakroAsli_kalkulasiJalurPresisiTinggi(
        JNIEnv* lingkunganJni,
        jobject objekPanggil,
        jfloat faktorPengaliKecepatan) {
    int jumlahTitik = daftarTitikSentuhGlobal.size();
    if (jumlahTitik == 0) {
        return lingkunganJni->NewFloatArray(0);
    }

    // Setiap titik menghasilkan 4 elemen: SumbuX, SumbuY, WaktuMulaiMilidetik, DurasiMilidetik
    std::vector<float> hasilKalkulasi;
    hasilKalkulasi.reserve(jumlahTitik * 4);

    float faktorAman = (faktorPengaliKecepatan <= 0.05f) ? 1.0f : faktorPengaliKecepatan;

    for (const auto& titik : daftarTitikSentuhGlobal) {
        hasilKalkulasi.push_back(titik.koordinatSumbuX);
        hasilKalkulasi.push_back(titik.koordinatSumbuY);
        hasilKalkulasi.push_back(static_cast<float>(titik.waktuMulaiMikrodetik / 1000LL) / faktorAman);
        hasilKalkulasi.push_back(static_cast<float>(titik.durasiTekanMikrodetik / 1000LL) / faktorAman);
    }

    jfloatArray larikHasilJava = lingkunganJni->NewFloatArray(hasilKalkulasi.size());
    lingkunganJni->SetFloatArrayRegion(larikHasilJava, 0, hasilKalkulasi.size(), hasilKalkulasi.data());
    return larikHasilJava;
}
