/**
 * @file StockOpnameItem.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief Mendefinisikan struktur data untuk setiap item yang tercatat dalam sebuah sesi stock opname.
 *
 * @description
 * Anggap file ini sebagai "lembar catatan" untuk setiap buku yang dipindai selama
 * proses stock opname. Setiap kali pemindai mendeteksi sebuah tag RFID, sebuah
 * objek dari kelas [StockOpnameItem] akan dibuat untuk merekam semua detail
 * dari temuan tersebut: tag apa yang dipindai, kapan, di mana, dan apakah tag tersebut
 * cocok dengan data buku di database.
 *
 * Setiap `StockOpnameItem` terhubung ke sebuah `StockOpnameReport` tertentu, sehingga
 * membentuk rincian lengkap dari sebuah sesi opname.
 */
package com.example.aplikasistockopnameperpus.data.database

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

/**
 * Merepresentasikan satu entitas item yang tercatat selama sesi stock opname.
 * Setiap baris di tabel ini adalah catatan dari satu tag RFID yang berhasil dipindai.
 *
 * @param tableName Nama tabel di dalam database Room.
 * @param primaryKeys Kunci utama gabungan. Kombinasi dari `reportId` dan `rfidTagHexScanned`
 *                    harus unik. Ini memastikan bahwa dalam satu laporan, satu tag RFID
 *                    hanya bisa tercatat satu kali.
 * @param foreignKeys Mendefinisikan hubungan dengan tabel lain. Dalam hal ini, setiap
 *                    `StockOpnameItem` harus terhubung ke sebuah [StockOpnameReport].
 *                    Jika report induk dihapus, semua item terkait akan ikut terhapus.
 * @param indices Digunakan untuk mengoptimalkan performa query ke database berdasarkan kolom-kolom ini.
 */
@Entity(
    tableName = "stock_opname_items",
    primaryKeys = ["reportId", "rfidTagHexScanned"], // Kombinasi unik
    foreignKeys = [
        ForeignKey(
            entity = StockOpnameReport::class,
            parentColumns = ["reportId"],
            childColumns = ["reportId"],
            onDelete = ForeignKey.CASCADE // Jika report dihapus, item terkait juga dihapus
        )
    ],
    indices = [Index(value = ["reportId"]), Index(value = ["rfidTagHexScanned"])]
)
data class StockOpnameItem(
    /** ID dari laporan [StockOpnameReport] tempat item ini tercatat. */
    var reportId: Long,

    /** Kode EPC (Electronic Product Code) dalam format heksadesimal yang benar-benar terbaca dari tag. */
    val rfidTagHexScanned: String,

    /** Kode TID (Tag ID) unik dari chip RFID yang terbaca (jika ada). */
    val tidScanned: String? = null,

    /** Kode item dari data master yang cocok dengan `rfidTagHexScanned`. Akan `null` jika tag ini tidak terdaftar. */
    val itemCodeMaster: String?,

    /** Judul buku dari data master yang cocok. Akan `null` jika tag ini tidak terdaftar. */
    val titleMaster: String?,

    /** Waktu (dalam milidetik) saat tag ini dipindai. */
    val scanTimestamp: Long,

    /**
     * Status dari item ini pada saat pemindaian.
     * Contoh: "FOUND" (ditemukan), "NEW_ITEM" (tag asing/tidak dikenal).
     * Disimpan sebagai String untuk fleksibilitas, bisa diubah ke Enum di masa depan.
     */
    val status: String,

    /** Lokasi aktual saat item dipindai, jika berbeda dari lokasi yang seharusnya di data master. */
    val actualLocationIfDifferent: String? = null,

    /** Lokasi yang diharapkan dari buku ini menurut data master, disimpan untuk perbandingan. */
    val expectedLocationMaster: String? = null,

    /** Bernilai `true` jika item yang dipindai ini tidak ada dalam daftar master awal sesi opname. */
    val isNewOrUnexpectedItem: Boolean = false
)
