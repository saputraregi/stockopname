/**
 * @file MenuItem.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief Mendefinisikan struktur data untuk satu item di menu utama.
 *
 * @description
 * Anggap file ini sebagai "cetak biru" untuk setiap tombol yang ada di menu utama.
 * Kelas data [MenuItem] berfungsi untuk membungkus semua informasi yang diperlukan
 * untuk menampilkan satu item menu, yaitu judul teksnya, gambar ikonnya, dan
 * jenis aksi unik yang akan dijalankan ketika item tersebut diklik.
 *
 * Daftar dari objek-objek inilah yang digunakan oleh `MenuAdapter` untuk membangun
 * tampilan grid menu di layar `UhfInitActivity`.
 */
package com.example.aplikasistockopnameperpus.model

/**
 * Sebuah `data class` yang merepresentasikan satu item tunggal di dalam menu utama aplikasi.
 *
 * @property title Teks yang akan ditampilkan sebagai nama menu, misalnya "Stock Opname".
 * @property iconResId Resource ID dari gambar (drawable) yang akan digunakan sebagai ikon menu.
 * @property actionId Sebuah identifikasi unik dari enum [MenuAction] yang menentukan
 *                    tindakan apa yang harus diambil ketika item menu ini diklik.
 */
data class MenuItem(
    val title: String,
    val iconResId: Int,
    val actionId: MenuAction
)
