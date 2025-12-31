/**
 * @file MenuAction.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief Mendefinisikan semua kemungkinan aksi yang bisa dipilih dari menu utama.
 *
 * @description
 * Anggap file ini sebagai "kamus" untuk semua tombol yang ada di menu utama aplikasi.
 * Setiap item di dalam `enum class` ini merepresentasikan satu tindakan spesifik yang
 * dapat dilakukan pengguna, seperti memulai Stock Opname, membuka laporan, atau
 * melakukan impor data.
 *
 * Penggunaan `enum` ini membuat kode navigasi di `UhfInitActivity` menjadi lebih
 * aman dan mudah dibaca, karena menghindari penggunaan string yang rawan kesalahan
 * ketik (typo).
 */
package com.example.aplikasistockopnameperpus.model // Sesuaikan package jika Anda meletakkannya di tempat lain

/**
 * Enum yang merepresentasikan setiap tindakan yang tersedia di menu utama.
 * Nilai dari enum ini digunakan untuk menentukan navigasi saat sebuah item menu diklik.
 */
enum class MenuAction {
    /** Aksi untuk membuka layar Impor/Ekspor data. */
    IMPORT_EXPORT,

    /** Aksi untuk memulai sesi Stock Opname. */
    STOCK_OPNAME,

    /** Aksi untuk melihat daftar laporan hasil Stock Opname. */
    REPORT,

    /** Aksi untuk membuka fitur dasar baca dan tulis tag RFID. */
    READ_WRITE_TAG,

    /** Aksi untuk membuka fitur pencarian lokasi tag (geiger/radar). */
    RADAR,

    /** Aksi untuk membuka layar pengaturan aplikasi atau hardware. */
    SETUP,

    /** Aksi untuk membuka fitur pemasangan (pairing) dan penulisan tag ke buku. */
    PAIRING_WRITE,

    /** Aksi untuk membuka fitur pengecekan detail buku berdasarkan scan. */
    BOOK_CHECK,

    /** Aksi untuk membuka fitur streaming data pindaian ke PC. */
    STREAM_TO_PC,

    /** Aksi untuk membuka layar khusus pembacaan barcode. */
    READ_BARCODE
}
