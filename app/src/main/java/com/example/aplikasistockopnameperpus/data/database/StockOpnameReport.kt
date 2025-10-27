package com.example.aplikasistockopnameperpus.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Merepresentasikan sebuah laporan hasil dari satu sesi stock opname.
 *
 * Entitas ini menyimpan ringkasan atau metadata dari sebuah sesi opname, termasuk
 * nama laporan, waktu mulai dan selesai, serta statistik jumlah item.
 *
 * @property reportId Kunci utama (primary key) yang dibuat secara otomatis oleh Room.
 * @property reportName Nama yang diberikan pengguna untuk sesi laporan ini.
 * @property startTimeMillis Waktu mulai sesi opname (dalam milidetik).
 * @property endTimeMillis Waktu selesai sesi opname (dalam milidetik).
 * @property totalItemsExpected Jumlah total item yang diharapkan (berdasarkan master data) saat opname dimulai.
 * @property totalItemsFound Jumlah total item yang berhasil ditemukan.
 * @property totalItemsMissing Jumlah total item yang tidak ditemukan (hilang).
 * @property totalItemsNewOrUnexpected Jumlah total item baru atau tidak terduga yang ditemukan.
 * @property totalItemsMisplaced Jumlah total item yang ditemukan tetapi di lokasi yang salah (sudah tidak digunakan).
 * @property userId ID pengguna yang melakukan opname (opsional).
 * @property reportDate Tanggal laporan dibuat (dalam milidetik).
 */
@Entity(tableName = "stock_opname_reports")
data class StockOpnameReport(
    @PrimaryKey(autoGenerate = true)
    val reportId: Long = 0,
    val reportName: String,
    val startTimeMillis: Long = System.currentTimeMillis(),
    var endTimeMillis: Long? = null,
    var totalItemsExpected: Int = 0,
    var totalItemsFound: Int = 0,
    var totalItemsMissing: Int = 0,
    var totalItemsNewOrUnexpected: Int = 0,
    var totalItemsMisplaced: Int = 0,
    var userId: String? = null,
    var reportDate: Long = System.currentTimeMillis()
)
