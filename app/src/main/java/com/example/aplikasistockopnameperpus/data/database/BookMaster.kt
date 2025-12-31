/**
 * @file BookMaster.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief Mendefinisikan struktur data utama untuk sebuah buku dan status-status terkait.
 *
 * @description
 * Anggap file ini sebagai "Kartu Katalog Digital" yang menjadi pusat dari semua informasi
 * tentang sebuah buku di dalam aplikasi. Kelas [BookMaster] adalah cetak biru untuk tabel
 * `book_master` di database lokal, yang menyimpan segala sesuatu mulai dari data yang
 * diimpor dari sistem manajemen perpustakaan (SLiMS) seperti judul dan kode item, hingga
 * informasi yang dihasilkan oleh aplikasi ini sendiri, seperti status pemasangan tag RFID
 * dan statusnya dalam proses stock opname.
 *
 * File ini juga mendefinisikan kamus status standar melalui [PairingStatus] dan [OpnameStatus],
 * memastikan bahwa seluruh aplikasi menggunakan istilah yang konsisten untuk setiap kondisi buku.
 */
package com.example.aplikasistockopnameperpus.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Index
import java.nio.charset.StandardCharsets
import java.util.Locale

/**
 * Merepresentasikan satu entitas buku di dalam database.
 * Kelas ini adalah model data utama yang menampung semua atribut yang berkaitan dengan
 * sebuah buku, baik dari data master maupun data operasional.
 *
 * @param tableName Nama tabel di dalam database Room.
 * @param indices Digunakan untuk mengoptimalkan query database dan memastikan keunikan data.
 *                `itemCode` dan `rfidTagHex` harus unik untuk mencegah duplikasi data buku.
 */
@Entity(
    tableName = "book_master",
    indices = [
        Index(value = ["itemCode"], unique = true), // Kode item buku dari SLiMS, harus unik
        Index(value = ["rfidTagHex"], unique = true)
    ]
)
data class BookMaster(
    /** Kunci utama (primary key) yang dibuat secara otomatis oleh database, memastikan setiap baris data unik. */
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    // --- Informasi Utama dari SLiMS (Dipilih dan disesuaikan tipenya) ---

    /** Kode item unik yang berasal dari SLiMS, digunakan sebagai identitas utama buku. */
    val itemCode: String,
    /** Judul lengkap dari buku. */
    val title: String,
    /** Nomor panggil buku yang digunakan untuk penempatan di rak. */
    val callNumber: String? = null,
    /** Jenis koleksi (misalnya: 'Textbook', 'Reference'). */
    val collectionType: String? = null,
    /** Kode inventaris internal perpustakaan. */
    val inventoryCode: String? = null,
    /** Tanggal buku diterima oleh perpustakaan. */
    val receivedDate: String? = null,
    /** Nama lokasi atau rak di mana buku seharusnya berada. */
    val locationName: String?,
    /** Tanggal pemesanan buku. */
    val orderDate: String? = null,
    /** Status buku menurut SLiMS (misalnya: 'Available', 'On Loan'). */
    val slimsItemStatus: String? = null,
    /** Nama situs atau cabang perpustakaan jika ada. */
    val siteName: String? = null,
    /** Sumber perolehan buku (misalnya: 'Pembelian', 'Hibah'). */
    val source: String? = null,
    /** Harga buku saat pembelian. */
    val price: String? = null,
    /** Mata uang yang digunakan untuk harga buku. */
    val priceCurrency: String? = null,
    /** Tanggal faktur pembelian. */
    val invoiceDate: String? = null,
    /** Tanggal data buku dimasukkan ke SLiMS. */
    val inputDate: String? = null,
    /** Tanggal terakhir data buku diperbarui di SLiMS. */
    val lastUpdate: String? = null,

    // --- Informasi RFID ---

    /** Kode EPC (Electronic Product Code) dalam format heksadesimal yang ditulis ke tag RFID. */
    var rfidTagHex: String?,
    /** Kode TID (Tag ID) unik dari chip RFID, bersifat read-only. */
    var tid: String? = null,

    // --- Timestamp dan Status Aplikasi ---

    /** Waktu (dalam milidetik) kapan data buku ini pertama kali dimasukkan ke database aplikasi. */
    val importTimestamp: Long = System.currentTimeMillis(),
    /** Waktu (dalam milidetik) kapan tag RFID berhasil dipasangkan dengan buku ini. */
    var pairingTimestamp: Long? = null,
    /** Status pemasangan (pairing) tag RFID pada buku ini. Lihat [PairingStatus]. */
    var pairingStatus: PairingStatus = PairingStatus.NOT_PAIRED,

    // --- Informasi untuk Sesi Stock Opname (diisi aplikasi) ---

    /** Waktu (dalam milidetik) kapan buku ini terakhir kali terdeteksi oleh pemindai. */
    var lastSeenTimestamp: Long? = null,
    /** Nama lokasi aktual di mana buku ini terdeteksi saat proses scan. */
    var actualScannedLocation: String? = null,
    /** Status buku dalam sesi stock opname saat ini. Lihat [OpnameStatus]. */
    var opnameStatus: OpnameStatus = OpnameStatus.NOT_SCANNED,
    /** Menandakan `true` jika buku ini terdeteksi saat opname tetapi tidak ada dalam daftar master awal. */
    var isNewOrUnexpected: Boolean = false
)

/**
 * Mendefinisikan kemungkinan status dalam proses pemasangan (pairing) tag RFID ke buku.
 */
enum class PairingStatus {
    /** Buku belum pernah dipasangkan dengan tag RFID. */
    NOT_PAIRED,
    /** Proses pemasangan sedang berlangsung. */
    PAIRING_PENDING,
    /** Tag sudah dikenali, tetapi data EPC belum ditulis ke dalamnya. */
    PAIRED_WRITE_PENDING,
    /** Proses pemasangan dan penulisan data EPC ke tag berhasil sepenuhnya. */
    PAIRED_WRITE_SUCCESS,
    /** Proses penulisan data EPC ke tag gagal setelah pairing berhasil. */
    PAIRED_WRITE_FAILED,
    /** Proses pairing gagal total (misalnya, tag tidak merespons). */
    PAIRING_FAILED
}

/**
 * Mendefinisikan kemungkinan status sebuah buku dalam satu sesi stock opname.
 */
enum class OpnameStatus {
    /** Buku ada dalam daftar opname tetapi belum terdeteksi oleh pemindai. */
    NOT_SCANNED,
    /** Buku berhasil terdeteksi oleh pemindai. */
    FOUND,
    /** Buku tidak terdeteksi hingga sesi opname selesai dan ditandai sebagai hilang. */
    MISSING,
    /** Sebuah tag terdeteksi, tetapi EPC-nya tidak terdaftar di data master buku. */
    NEW_ITEM
}

/**
 * Fungsi tambahan (extension function) untuk mengubah sebuah [String] (seperti `itemCode`)
 * menjadi format heksadesimal standar EPC-96 bit.
 *
 * @return Sebuah [String] heksadesimal dengan panjang 24 karakter.
 */
fun String.toEPC96Hex(): String {
    val bytes = this.toByteArray(StandardCharsets.UTF_8)
    val hexChars = bytes.joinToString("") { "%02x".format(it) }
    // EPC 96 bit = 12 byte = 24 karakter hex.
    val targetHexLength = 24
    return if (hexChars.length >= targetHexLength) {
        // Jika hasil konversi lebih panjang, potong agar sesuai.
        hexChars.substring(0, targetHexLength)
    } else {
        // Jika lebih pendek, tambahkan '0' di akhir hingga panjangnya pas.
        hexChars.padEnd(targetHexLength, '0')
    }
}
