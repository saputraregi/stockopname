/**
 * @file StockOpnameReport.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief Mendefinisikan struktur data untuk ringkasan laporan hasil stock opname.
 *
 * @description
 * Anggap file ini sebagai "Sampul Laporan" dari setiap sesi stock opname yang
 * telah selesai. Kelas [StockOpnameReport] adalah cetak biru untuk tabel
 * `stock_opname_reports` di database, yang menyimpan data ringkasan atau statistik
 * dari sebuah sesi.
 *
 * Informasi yang disimpan di sini meliputi nama laporan, waktu pelaksanaan, dan jumlah
 * total dari buku yang diharapkan, ditemukan, hilang, dan item baru yang tidak dikenal.
 * Data inilah yang ditampilkan di daftar utama pada menu "Report".
 */
package com.example.aplikasistockopnameperpus.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Merepresentasikan satu entitas laporan stock opname di dalam database.
 * Setiap baris di tabel ini adalah ringkasan dari satu sesi stock opname yang lengkap.
 *
 * @param tableName Nama tabel di dalam database Room.
 */
@Entity(tableName = "stock_opname_reports")
data class StockOpnameReport(
    /** Kunci utama (primary key) yang dibuat secara otomatis, berfungsi sebagai ID unik untuk setiap laporan. */
    @PrimaryKey(autoGenerate = true)
    val reportId: Long = 0,

    /** Nama unik untuk laporan, biasanya dibuat berdasarkan tanggal dan waktu untuk memudahkan identifikasi. */
    val reportName: String,

    /** Waktu (dalam milidetik) kapan sesi stock opname ini dimulai. */
    val startTimeMillis: Long = System.currentTimeMillis(),

    /** Waktu (dalam milidetik) kapan sesi stock opname ini selesai. Bisa `null` jika sesi belum selesai. */
    var endTimeMillis: Long? = null,

    /** Jumlah total buku yang seharusnya ada dan diperiksa dalam sesi ini. */
    var totalItemsExpected: Int = 0,

    /** Jumlah total buku yang berhasil ditemukan (ter-scan) dalam sesi ini. */
    var totalItemsFound: Int = 0,

    /** Jumlah total buku yang tidak ditemukan (hilang) setelah sesi selesai. */
    var totalItemsMissing: Int = 0,

    /** Jumlah total item/tag yang terdeteksi tetapi tidak terdaftar di data master buku. */
    var totalItemsNewOrUnexpected: Int = 0,

    /** Jumlah total buku yang ditemukan tetapi tidak pada lokasi yang seharusnya. */
    var totalItemsMisplaced: Int = 0,

    /** ID dari pengguna atau petugas yang melakukan sesi opname (jika fitur login ada). */
    var userId: String? = null,

    /** Tanggal pembuatan laporan, disimpan sebagai milidetik untuk kemudahan pengurutan dan pemfilteran. */
    var reportDate: Long = System.currentTimeMillis()
)
