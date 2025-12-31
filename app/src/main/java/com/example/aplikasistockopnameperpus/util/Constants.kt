/**
 * @file Constants.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief Menyediakan semua nilai konstan yang digunakan di seluruh aplikasi.
 *
 * @description
 * Anggap file ini sebagai "Kamus Pusat" atau "Pusat Konfigurasi" untuk aplikasi.
 * Objek [Constants] ini berisi semua nilai tetap (konstanta) seperti nama database,
 * request codes, nama header file, format tanggal, dan ID notifikasi.
 *
 * Tujuannya adalah untuk menghindari penggunaan "magic strings" atau "magic numbers"
 * secara langsung di dalam kode, sehingga membuat aplikasi lebih mudah dikelola,
 * konsisten, dan tidak rawan kesalahan ketik.
 */
package com.example.aplikasistockopnameperpus.util

/**
 * Objek singleton yang berisi semua nilai konstan aplikasi.
 */
object Constants {
    /** Nama file database Room. */
    const val DATABASE_NAME = "stock_opname_database"

    // --- Request Codes untuk Intent ---
    /** Kode permintaan untuk memilih file CSV. */
    const val REQUEST_CODE_PICK_CSV_FILE = 1001
    /** Kode permintaan untuk memilih file XLS (Excel 97-2003). */
    const val REQUEST_CODE_PICK_XLS_FILE = 1002
    /** Kode permintaan untuk memilih file XLSX (Excel 2007+). */
    const val REQUEST_CODE_PICK_XLSX_FILE = 1003
    /** Kode permintaan untuk memilih file TXT. */
    const val REQUEST_CODE_PICK_TXT_FILE = 1004

    /**
     * Berisi konstanta untuk nama-nama header yang diharapkan dari file ekspor SLiMS.
     * Digunakan oleh parser file untuk memetakan kolom secara dinamis.
     */
    object SlimsCsvHeaders {
        const val ITEM_CODE = "item_code"
        const val TITLE = "title"
        const val CALL_NUMBER = "call_number"
        const val COLLECTION_TYPE_NAME = "coll_type_name"
        const val INVENTORY_CODE = "inventory_code"
        const val RECEIVED_DATE = "received_date"
        const val LOCATION_NAME = "location_name"
        const val ORDER_DATE = "order_date"
        const val ITEM_STATUS_NAME = "item_status_name"
        const val SITE = "site"
        const val SOURCE = "source"
        const val PRICE = "price"
        const val PRICE_CURRENCY = "price_currency"
        const val INVOICE_DATE = "invoice_date"
        const val INPUT_DATE = "input_date"
        const val LAST_UPDATE = "last_update"
    }

    /**
     * Contoh daftar header untuk file CSV/Excel yang diekspor DARI aplikasi ini.
     * Strukturnya bisa berbeda dari header impor SLiMS untuk menyertakan data spesifik aplikasi.
     */
    val APP_EXPORT_CSV_BOOK_HEADERS = listOf(
        "ItemCode_Aplikasi",
        "Judul_Aplikasi",
        "RFID_Tag_Hex_EPC",
        "Lokasi_Harusnya_SLiMS",
        "TID_Tag",
        "Status_Pairing_Aplikasi",
        "Status_Opname_Aplikasi"
    )

    /** Format tanggal dan waktu standar yang ditampilkan di UI. */
    const val DISPLAY_DATE_TIME_FORMAT = "dd/MM/yyyy HH:mm:ss"

    // --- Batasan Operasi ---
    /** Contoh batasan panjang sel untuk validasi (saat ini tidak digunakan secara aktif). */
    const val MAX_CELL_LENGTH = 255
    /** Contoh batasan jumlah baris maksimum yang akan di-parse untuk mencegah OutOfMemoryError pada file yang sangat besar. */
    const val MAX_ROWS_TO_PARSE = 20000

    // --- Konfigurasi Notifikasi untuk Proses Impor ---
    /** ID channel notifikasi untuk proses impor. */
    const val NOTIFICATION_CHANNEL_ID_IMPORT = "import_channel"
    /** Nama channel notifikasi untuk proses impor yang terlihat oleh pengguna. */
    const val NOTIFICATION_CHANNEL_NAME_IMPORT = "Proses Impor"
    /** ID notifikasi yang digunakan untuk menampilkan progres impor. */
    const val NOTIFICATION_ID_IMPORT_PROGRESS = 101

    // --- Konfigurasi Notifikasi untuk Proses Ekspor ---
    /** ID channel notifikasi untuk proses ekspor. */
    const val NOTIFICATION_CHANNEL_ID_EXPORT = "export_channel"
    /** Nama channel notifikasi untuk proses ekspor yang terlihat oleh pengguna. */
    const val NOTIFICATION_CHANNEL_NAME_EXPORT = "Proses Ekspor"
    /** ID notifikasi yang digunakan untuk menampilkan progres ekspor. */
    const val NOTIFICATION_ID_EXPORT_PROGRESS = 102
    /** Deskripsi channel notifikasi untuk proses ekspor. */
    const val NOTIFICATION_CHANNEL_DESCRIPTION_EXPORT = "Notifikasi untuk status dan progres ekspor data."

    // --- Konfigurasi untuk Penamaan File Ekspor ---
    /** Format tanggal yang digunakan dalam nama file yang diekspor untuk memastikan keunikan. */
    const val EXPORT_DATE_FORMAT = "yyyyMMdd_HHmmss"
    /** Tipe ekspor untuk data master buku. */
    const val EXPORT_TYPE_MASTER_BOOK = "master_book"
    /** Tipe ekspor untuk data detail hasil opname. */
    const val EXPORT_TYPE_OPNAME_DETAIL = "opname_detail"
    /** Awalan nama file untuk ekspor hasil opname. */
    const val EXPORT_FILE_PREFIX_OPNAME = "StockOpname"
    /** Awalan nama file untuk ekspor data master buku. */
    const val EXPORT_FILE_PREFIX_MASTER = "MasterBuku"
}
