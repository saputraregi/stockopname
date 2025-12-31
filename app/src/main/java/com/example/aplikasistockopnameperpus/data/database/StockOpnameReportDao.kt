/**
 * @file StockOpnameReportDao.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief Berisi definisi antarmuka untuk mengakses data ringkasan laporan stock opname.
 *
 * @description
 * Anggap file ini sebagai "Pustakawan Arsip Utama". DAO (Data Access Object) ini secara
 * khusus bertugas untuk mengelola tabel `stock_opname_reports`. Fungsinya adalah untuk
 * menyediakan perintah-perintah untuk membuat laporan baru saat sesi opname dimulai,
 * memperbarui statistik di laporan tersebut, dan mengambil daftar semua laporan yang
 * ada untuk ditampilkan di menu "Report".
 */
package com.example.aplikasistockopnameperpus.data.database

import androidx.room.*
import kotlinx.coroutines.flow.Flow

/**
 * Antarmuka yang mendefinisikan semua metode untuk mengakses data dalam tabel `stock_opname_reports`.
 * Room akan secara otomatis mengimplementasikan fungsi-fungsi ini saat kompilasi.
 */
@Dao
interface StockOpnameReportDao {
    /**
     * Memasukkan sebuah laporan baru ke dalam database.
     *
     * @param report Objek [StockOpnameReport] yang akan dimasukkan.
     * @return ID unik (Long) dari laporan yang baru saja dibuat.
     */
    @Insert
    suspend fun insertReport(report: StockOpnameReport): Long // Mengembalikan ID report baru

    /**
     * Memperbarui data sebuah laporan yang sudah ada di database.
     *
     * @param report Objek [StockOpnameReport] dengan data yang sudah diperbarui.
     */
    @Update
    suspend fun updateReport(report: StockOpnameReport)

    /**
     * Mengambil semua laporan dari database sebagai [Flow], diurutkan berdasarkan
     * waktu mulai yang paling baru. Ini memungkinkan UI untuk diperbarui secara otomatis.
     *
     * @return Sebuah [Flow] yang berisi daftar semua [StockOpnameReport].
     */
    @Query("SELECT * FROM stock_opname_reports ORDER BY startTimeMillis DESC")
    fun getAllReportsFlow(): Flow<List<StockOpnameReport>>

    /**
     * Mengambil satu laporan spesifik berdasarkan ID-nya.
     *
     * @param reportId ID unik dari laporan yang dicari.
     * @return Objek [StockOpnameReport] jika ditemukan, atau `null` jika tidak.
     */
    @Query("SELECT * FROM stock_opname_reports WHERE reportId = :reportId LIMIT 1")
    suspend fun getReportById(reportId: Long): StockOpnameReport?

    /**
     * Mengambil laporan yang paling terakhir dibuat (berdasarkan waktu mulai).
     *
     * @return Objek [StockOpnameReport] terbaru, atau `null` jika tidak ada laporan sama sekali.
     */
    @Query("SELECT * FROM stock_opname_reports ORDER BY startTimeMillis DESC LIMIT 1")
    suspend fun getLatestReport(): StockOpnameReport?

    /**
     * Mengambil daftar laporan yang telah difilter dan diurutkan berdasarkan kriteria tertentu.
     *
     * @param startDateMillis Filter untuk mengambil laporan yang dimulai pada atau setelah tanggal ini.
     * @param endDateMillis Filter untuk mengambil laporan yang dimulai pada atau sebelum tanggal ini.
     * @param nameQuery Filter untuk mencari laporan yang namanya mengandung teks ini.
     * @param sortOrderName Nama dari urutan yang diinginkan (misal: "DATE_DESC", "NAME_ASC").
     * @return Sebuah [Flow] yang berisi daftar [StockOpnameReport] yang cocok dengan kriteria.
     */
    @Query("""
        SELECT * FROM stock_opname_reports
        WHERE
        (:startDateMillis IS NULL OR startTimeMillis >= :startDateMillis) AND
        (:endDateMillis IS NULL OR startTimeMillis <= :endDateMillis) AND
        (:nameQuery IS NULL OR reportName LIKE '%' || :nameQuery || '%')
        ORDER BY
            CASE :sortOrderName WHEN 'DATE_DESC' THEN reportDate END DESC,
            CASE :sortOrderName WHEN 'DATE_ASC' THEN reportDate END ASC,
            CASE :sortOrderName WHEN 'NAME_ASC' THEN reportName END ASC,
            CASE :sortOrderName WHEN 'NAME_DESC' THEN reportName END DESC
     """)
    fun getFilteredAndSortedReports(
        startDateMillis: Long?,
        endDateMillis: Long?,
        nameQuery: String?,
        sortOrderName: String // Nama dari enum ReportSortOrder, misal "DATE_DESC"
    ): Flow<List<StockOpnameReport>>
}
