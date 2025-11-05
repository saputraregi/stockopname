package com.example.aplikasistockopnameperpus.data.database

import androidx.room.*
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object (DAO) untuk entitas [StockOpnameReport].
 *
 * Antarmuka ini mendefinisikan metode untuk mengakses data dalam tabel `stock_opname_reports`.
 */
@Dao
interface StockOpnameReportDao {

    /**
     * Menyisipkan sebuah laporan baru ke dalam database.
     * @param report Laporan yang akan disisipkan.
     * @return ID dari laporan yang baru disisipkan.
     */
    @Insert
    suspend fun insertReport(report: StockOpnameReport): Long

    /**
     * Memperbarui laporan yang ada di database.
     * @param report Laporan dengan data yang telah diperbarui.
     */
    @Update
    suspend fun updateReport(report: StockOpnameReport)

    /**
     * Mendapatkan semua laporan sebagai [Flow], diurutkan dari yang terbaru.
     * @return [Flow] yang berisi daftar semua [StockOpnameReport].
     */
    @Query("SELECT * FROM stock_opname_reports ORDER BY startTimeMillis DESC")
    fun getAllReportsFlow(): Flow<List<StockOpnameReport>>

    /**
     * Mendapatkan sebuah laporan berdasarkan ID-nya.
     * @param reportId ID dari laporan yang dicari.
     * @return [StockOpnameReport] jika ditemukan, atau null.
     */
    @Query("SELECT * FROM stock_opname_reports WHERE reportId = :reportId LIMIT 1")
    suspend fun getReportById(reportId: Long): StockOpnameReport?

    /**
     * Mendapatkan laporan terakhir yang dibuat.
     * @return [StockOpnameReport] terakhir, atau null jika tidak ada.
     */
    @Query("SELECT * FROM stock_opname_reports ORDER BY startTimeMillis DESC LIMIT 1")
    suspend fun getLatestReport(): StockOpnameReport?

    /**
     * Mendapatkan daftar laporan yang telah difilter dan diurutkan.
     * @param startDateMillis Filter tanggal mulai (dalam milidetik).
     * @param endDateMillis Filter tanggal akhir (dalam milidetik).
     * @param nameQuery Filter berdasarkan nama laporan (pencarian parsial).
     * @param sortOrderName Nama urutan yang akan diterapkan (misalnya, "DATE_DESC").
     * @return [Flow] yang berisi daftar [StockOpnameReport] yang cocok.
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
        sortOrderName: String
    ): Flow<List<StockOpnameReport>>
}
