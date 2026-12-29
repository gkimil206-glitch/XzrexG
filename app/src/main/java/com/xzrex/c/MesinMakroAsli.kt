package com.xzrex.c

/**
 * Jembatan penghubung antara bahasa Kotlin dengan pustaka kode asli C++.
 */
object MesinMakroAsli {

    init {
        System.loadLibrary("xzmacro")
    }

    external fun bersihkanDaftarTitikSentuh()

    external fun tambahTitikSentuhAsli(
        nomorUrut: Int,
        koordinatSumbuX: Float,
        koordinatSumbuY: Float,
        waktuMulaiMilidetik: Long,
        durasiTekanMilidetik: Long
    )

    external fun dapatkanJumlahTitikSentuh(): Int

    external fun kalkulasiJalurPresisiTinggi(faktorPengaliKecepatan: Float): FloatArray
}
