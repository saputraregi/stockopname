package com.example.aplikasistockopnameperpus.model

/**
 * Enum yang mendefinisikan metode pemindaian yang tersedia.
 *
 * @property displayName Nama metode yang mudah dibaca untuk ditampilkan di UI.
 */
enum class ScanMethod(val displayName: String) {
    /** Metode pemindaian menggunakan RFID UHF. */
    UHF("UHF"),

    /** Metode pemindaian menggunakan Barcode scanner. */
    BARCODE("Barcode")
}
