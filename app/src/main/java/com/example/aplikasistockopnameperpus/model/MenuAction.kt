package com.example.aplikasistockopnameperpus.model

/**
 * Enum yang mendefinisikan semua kemungkinan aksi yang dapat dipilih dari menu utama.
 *
 * Setiap nilai dalam enum ini merepresentasikan sebuah fungsionalitas atau layar
 * yang dapat diakses oleh pengguna.
 */
enum class MenuAction {
    /** Aksi untuk membuka layar Impor/Ekspor data. */
    IMPORT_EXPORT,

    /** Aksi untuk memulai sesi Stock Opname. */
    STOCK_OPNAME,

    /** Aksi untuk melihat Laporan hasil opname. */
    REPORT,

    /** Aksi untuk membuka layar Baca/Tulis Tag RFID. */
    READ_WRITE_TAG,

    /** Aksi untuk membuka layar Radar pencarian tag. */
    RADAR,

    /** Aksi untuk membuka layar Pengaturan (Setup) perangkat. */
    SETUP,

    /** Aksi untuk membuka layar Pairing dan Penulisan Tag. */
    PAIRING_WRITE,

    /** Aksi untuk membuka layar Pengecekan Detail Buku. */
    BOOK_CHECK,

    /** Aksi untuk membuka layar Streaming data ke PC. */
    STREAM_TO_PC,

    /** Aksi untuk membuka layar Pembacaan Barcode. */
    READ_BARCODE
}
