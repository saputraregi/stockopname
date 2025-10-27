package com.example.aplikasistockopnameperpus.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Index
import java.nio.charset.StandardCharsets

/**
 * Entitas yang merepresentasikan data master sebuah buku.
 * Ini adalah sumber kebenaran (source of truth) untuk setiap item yang ada di perpustakaan.
 *
 * @property id Kunci utama (primary key) yang dibuat otomatis.
 * @property itemCode Kode item unik dari sistem manajemen perpustakaan (misalnya, SLiMS).
 * @property title Judul buku.
 * @property callNumber Nomor panggil buku.
 * @property collectionType Jenis koleksi (misalnya, "Textbook", "Reference").
 * @property inventoryCode Kode inventaris internal.
 * @property receivedDate Tanggal buku diterima.
 * @property locationName Nama lokasi atau rak tempat buku seharusnya berada.
 * @property orderDate Tanggal pemesanan buku.
 * @property slimsItemStatus Status item dari SLiMS (misalnya, "Available").
 * @property siteName Nama situs atau cabang perpustakaan.
 * @property source Sumber perolehan buku (misalnya, "Pembelian", "Hibah").
 * @property price Harga buku.
 * @property priceCurrency Mata uang dari harga buku.
 * @property invoiceDate Tanggal faktur.
 * @property inputDate Tanggal data dimasukkan ke sistem.
 * @property lastUpdate Tanggal data terakhir diperbarui di SLiMS.
 * @property rfidTagHex Kode EPC dari tag RFID yang dipasangkan dengan buku ini.
 * @property tid Kode TID dari tag RFID.
 * @property importTimestamp Waktu (dalam milidetik) saat data ini pertama kali diimpor.
 * @property pairingTimestamp Waktu (dalam milidetik) saat tag RFID terakhir dipasangkan.
 * @property pairingStatus Status proses pairing RFID saat ini.
 * @property lastSeenTimestamp Waktu (dalam milidetik) saat buku ini terakhir kali terdeteksi dalam sesi opname.
 * @property actualScannedLocation Lokasi aktual tempat buku ini terdeteksi saat opname.
 * @property opnameStatus Status buku dalam sesi opname saat ini.
 * @property isNewOrUnexpected Menandakan `true` jika item ini terdeteksi saat opname tetapi tidak ada di master data awal.
 */
@Entity(
    tableName = "book_master",
    indices = [
        Index(value = ["itemCode"], unique = true),
        Index(value = ["rfidTagHex"], unique = true)
    ]
)
data class BookMaster(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    // --- Informasi Utama dari SLiMS ---
    val itemCode: String,
    val title: String,
    val callNumber: String? = null,
    val collectionType: String? = null,
    val inventoryCode: String? = null,
    val receivedDate: String? = null,
    val locationName: String?,
    val orderDate: String? = null,
    val slimsItemStatus: String? = null,
    val siteName: String? = null,
    val source: String? = null,
    val price: String? = null,
    val priceCurrency: String? = null,
    val invoiceDate: String? = null,
    val inputDate: String? = null,
    val lastUpdate: String? = null,

    // --- Informasi RFID ---
    var rfidTagHex: String?,
    var tid: String? = null,

    // --- Timestamp dan Status Aplikasi ---
    val importTimestamp: Long = System.currentTimeMillis(),
    var pairingTimestamp: Long? = null,
    var pairingStatus: PairingStatus = PairingStatus.NOT_PAIRED,

    // --- Informasi untuk Sesi Stock Opname ---
    var lastSeenTimestamp: Long? = null,
    var actualScannedLocation: String? = null,
    var opnameStatus: OpnameStatus = OpnameStatus.NOT_SCANNED,
    var isNewOrUnexpected: Boolean = false
)

/** Enum untuk status proses pairing (pemasangan) tag RFID. */
enum class PairingStatus {
    NOT_PAIRED,
    PAIRING_PENDING,
    PAIRED_WRITE_PENDING,
    PAIRED_WRITE_SUCCESS,
    PAIRED_WRITE_FAILED,
    PAIRING_FAILED
}

/** Enum untuk status item dalam sebuah sesi stock opname. */
enum class OpnameStatus {
    NOT_SCANNED,
    FOUND,
    MISSING,
    NEW_ITEM
}

/**
 * Fungsi ekstensi untuk mengonversi sebuah String menjadi representasi Heksadesimal EPC-96 (24 karakter).
 * @return String heksadesimal dengan panjang 24 karakter.
 */
fun String.toEPC96Hex(): String {
    val bytes = this.toByteArray(StandardCharsets.UTF_8)
    val hexChars = bytes.joinToString("") { "%02x".format(it) }
    val targetHexLength = 24
    return if (hexChars.length >= targetHexLength) {
        hexChars.substring(0, targetHexLength)
    } else {
        hexChars.padEnd(targetHexLength, '0')
    }
}
