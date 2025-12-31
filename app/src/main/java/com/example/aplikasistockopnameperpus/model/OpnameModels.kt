/**
 * @file OpnameModels.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief Mendefinisikan model data atau tipe standar yang digunakan dalam fitur opname.
 *
 * @description
 * File ini berisi definisi untuk tipe-tipe data standar yang digunakan di seluruh
 * aplikasi, khususnya yang berkaitan dengan proses pemindaian. Dengan mendefinisikan
 * tipe-tipe ini di satu tempat, kode menjadi lebih konsisten, aman dari kesalahan
 * pengetikan, dan lebih mudah dipahami.
 */
package com.example.aplikasistockopnameperpus.model

/**
 * Enum yang merepresentasikan metode pemindaian yang tersedia di aplikasi.
 * Ini digunakan untuk membedakan antara pemindaian menggunakan RFID (UHF) dan
 * pemindaian menggunakan kamera atau laser untuk Barcode.
 *
 * @property displayName Representasi string yang ramah pengguna untuk setiap metode,
 *                       berguna jika ingin ditampilkan di UI.
 */
enum class ScanMethod(val displayName: String) {
    /**
     * Metode pemindaian menggunakan teknologi Radio-Frequency Identification
     * pada frekuensi Ultra High Frequency (UHF).
     */
    UHF("UHF"),

    /**
     * Metode pemindaian menggunakan pemindai barcode, baik melalui
     * kamera perangkat maupun modul laser internal.
     */
    BARCODE("Barcode")
}
