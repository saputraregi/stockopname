/**
 * @file CsvFileExporter.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief Mengimplementasikan logika untuk mengekspor data ke format file CSV.
 *
 * @description
 * Anggap file ini sebagai "Mesin Pencetak Laporan CSV". Kelas ini bertanggung jawab
 * untuk mengambil daftar data dari aplikasi (seperti daftar buku atau hasil opname)
 * dan mengubahnya menjadi format teks Comma-Separated Values (CSV) yang standar.
 *
 * Ia mengimplementasikan antarmuka [FileExporter], menyediakan metode konkret untuk
 * menulis data ke sebuah [OutputStream]. Kelas ini juga menangani penulisan header,
 * pemformatan tanggal, dan "escaping" karakter khusus seperti koma dan kutip
 * untuk memastikan file CSV yang dihasilkan valid dan tidak rusak.
 */
package com.example.aplikasistockopnameperpus.util.exporter

import android.util.Log
import com.example.aplikasistockopnameperpus.data.database.BookMaster
// Import Enum Anda jika ada untuk status di BookMaster (misal: PairingStatus, ScanStatus)
import com.example.aplikasistockopnameperpus.data.database.StockOpnameItem
import com.example.aplikasistockopnameperpus.data.database.StockOpnameReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedWriter
import java.io.IOException
import java.io.OutputStream
import java.io.OutputStreamWriter
import java.text.SimpleDateFormat
import java.util.Date // Pastikan import ini ada dan benar
import java.util.Locale

/**
 * Implementasi dari [FileExporter] yang secara spesifik menangani ekspor ke format CSV.
 */
class CsvFileExporter : FileExporter {

    companion object {
        private const val TAG = "CsvFileExporter"
        // Formatter standar untuk mengubah timestamp Long menjadi format tanggal yang dapat dibaca.
        private val DATE_FORMATTER = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
    }

    /**
     * Mengekspor daftar [BookMaster] ke sebuah [OutputStream] dalam format CSV.
     * Operasi ini berjalan di IO dispatcher untuk tidak memblokir UI thread.
     *
     * @param books Daftar objek [BookMaster] yang akan diekspor.
     * @param outputStream Stream tujuan di mana file CSV akan ditulis.
     * @param headers Daftar String yang akan digunakan sebagai baris header pada file CSV.
     * @return [ExportResult] yang mengindikasikan keberhasilan atau kegagalan operasi.
     */
    override suspend fun exportBooks(
        books: List<BookMaster>,
        outputStream: OutputStream,
        headers: List<String>
    ): ExportResult {
        return withContext(Dispatchers.IO) {
            if (books.isEmpty()) {
                Log.i(TAG, "No books data to export.")
                return@withContext ExportResult.NoDataToExport
            }
            try {
                BufferedWriter(OutputStreamWriter(outputStream, "UTF-8")).use { writer ->
                    // Tulis baris header
                    writer.append(headers.joinToString(","))
                    writer.newLine()
                    // Tulis setiap baris data buku
                    books.forEach { book ->
                        val lastSeenStr = book.lastSeenTimestamp?.let { DATE_FORMATTER.format(Date(it)) } ?: ""
                        val pairingTimestampStr = book.pairingTimestamp?.let { DATE_FORMATTER.format(Date(it)) } ?: ""

                        val lineData = mutableListOf<String>()
                        headers.forEach { header ->
                            when (header.uppercase()) {
                                "ITEMCODE" -> lineData.add(book.itemCode.csvEscape())
                                "TITLE" -> lineData.add(book.title.csvEscape())
                                "CALLNUMBER" -> lineData.add(book.callNumber.csvEscape())
                                "RFIDTAGHEX" -> lineData.add(book.rfidTagHex.csvEscape())
                                "TID" -> lineData.add(book.tid.csvEscape())
                                "PAIRINGSTATUS" -> lineData.add(book.pairingStatus.name.csvEscape())
                                "PAIRINGTIMESTAMP" -> lineData.add(pairingTimestampStr.csvEscape())
                                "ACTUALLOCATION" -> lineData.add(book.locationName.csvEscape())
                                "LASTSEENTIMESTAMP" -> lineData.add(lastSeenStr.csvEscape())
                                else -> lineData.add("".csvEscape()) // Kolom kosong jika header tidak dikenal
                            }
                        }
                        writer.append(lineData.joinToString(","))
                        writer.newLine()
                    }
                    writer.flush()
                }
                ExportResult.Success("Books exported (path not available here)", books.size)
            } catch (e: IOException) {
                Log.e(TAG, "Error exporting books to CSV: ${e.message}", e)
                ExportResult.Error("Gagal mengekspor data buku ke CSV: ${e.message}")
            } catch (e: Exception) {
                Log.e(TAG, "Unexpected error exporting books: ${e.message}", e)
                ExportResult.Error("Terjadi kesalahan tak terduga saat mengekspor buku: ${e.message}")
            }
        }
    }

    /**
     * Mengekspor daftar detail item opname ([StockOpnameItem]) ke sebuah [OutputStream] dalam format CSV.
     *
     * @param opnameItems Daftar objek [StockOpnameItem] yang akan diekspor.
     * @param outputStream Stream tujuan di mana file CSV akan ditulis.
     * @param headers Daftar String yang akan digunakan sebagai baris header.
     * @return [ExportResult] yang mengindikasikan keberhasilan atau kegagalan.
     */
    override suspend fun exportOpnameItems(
        opnameItems: List<StockOpnameItem>,
        outputStream: OutputStream,
        headers: List<String>
    ): ExportResult {
        return withContext(Dispatchers.IO) {
            if (opnameItems.isEmpty()) {
                Log.i(TAG, "No opname items data to export.")
                return@withContext ExportResult.NoDataToExport
            }
            try {
                BufferedWriter(OutputStreamWriter(outputStream, "UTF-8")).use { writer ->
                    writer.append(headers.joinToString(","))
                    writer.newLine()
                    opnameItems.forEach { item ->
                        val scanTimestampStr = item.scanTimestamp.takeIf { it > 0L }
                            ?.let { DATE_FORMATTER.format(Date(it)) } ?: ""

                        val lineData = mutableListOf<String>()
                        headers.forEach { header ->
                            when (header.uppercase()) {
                                "REPORT_ID" -> lineData.add(item.reportId.toString().csvEscape())
                                "RFID_SCANNED" -> lineData.add(item.rfidTagHexScanned.csvEscape())
                                "TID_SCANNED" -> lineData.add(item.tidScanned.csvEscape())
                                "ITEMCODE_MASTER" -> lineData.add(item.itemCodeMaster.csvEscape())
                                "TITLE_MASTER" -> lineData.add(item.titleMaster.csvEscape())
                                "SCAN_TIMESTAMP" -> lineData.add(scanTimestampStr.csvEscape())
                                "STATUS" -> lineData.add(item.status.csvEscape())
                                "ACTUAL_LOCATION_IF_DIFFERENT" -> lineData.add(item.actualLocationIfDifferent.csvEscape())
                                else -> lineData.add("".csvEscape())
                            }
                        }
                        writer.append(lineData.joinToString(","))
                        writer.newLine()
                    }
                    writer.flush()
                }
                ExportResult.Success("Opname items exported (path not available here)", opnameItems.size)
            } catch (e: IOException) {
                Log.e(TAG, "Error exporting opname items to CSV: ${e.message}", e)
                ExportResult.Error("Gagal mengekspor item opname ke CSV: ${e.message}")
            } catch (e: Exception) {
                Log.e(TAG, "Unexpected error exporting opname items: ${e.message}", e)
                ExportResult.Error("Terjadi kesalahan tak terduga saat mengekspor item opname: ${e.message}")
            }
        }
    }

    /**
     * Mengekspor hasil lengkap dari sebuah sesi opname, menggabungkan data dari
     * [StockOpnameReport] dan [StockOpnameItem].
     *
     * @param opnameItems Daftar objek [StockOpnameItem] dari laporan.
     * @param report Objek [StockOpnameReport] yang berisi ringkasan laporan.
     * @param outputStream Stream tujuan di mana file CSV akan ditulis.
     * @param headers Daftar String yang akan digunakan sebagai baris header.
     * @return [ExportResult] yang mengindikasikan keberhasilan atau kegagalan.
     */
    override suspend fun exportOpnameResults(
        opnameItems: List<StockOpnameItem>,
        report: StockOpnameReport?,
        outputStream: OutputStream,
        headers: List<String>
    ): ExportResult {
        return withContext(Dispatchers.IO) {
            if (opnameItems.isEmpty() && report == null) {
                Log.i(TAG, "No data (items or report) to export for opname results.")
                return@withContext ExportResult.NoDataToExport
            }
            if (headers.isEmpty()) {
                Log.w(TAG, "Headers are empty for exporting opname results. CSV might be malformed.")
            }

            try {
                BufferedWriter(OutputStreamWriter(outputStream, "UTF-8")).use { writer ->
                    writer.append(headers.joinToString(","))
                    writer.newLine()

                    // Jika ada item, iterasi melalui item dan tambahkan data report di setiap baris.
                    if (opnameItems.isNotEmpty()) {
                        opnameItems.forEach { item ->
                            val scanTimestampStr = item.scanTimestamp.takeIf { it > 0L }
                                ?.let { DATE_FORMATTER.format(Date(it)) } ?: ""
                            val reportStartTimeStr = report?.startTimeMillis
                                ?.let { DATE_FORMATTER.format(Date(it)) } ?: ""
                            val reportEndTimeStr = report?.endTimeMillis
                                ?.let { DATE_FORMATTER.format(Date(it)) } ?: ""

                            val lineData = mutableListOf<String>()
                            headers.forEach { header ->
                                when (header.uppercase()) {
                                    // Kolom dari StockOpnameReport
                                    "REPORT_ID" -> lineData.add(report?.reportId?.toString().csvEscape())
                                    "REPORT_NAME" -> lineData.add(report?.reportName.csvEscape())
                                    "REPORT_START_TIME" -> lineData.add(reportStartTimeStr.csvEscape())
                                    "REPORT_END_TIME" -> lineData.add(reportEndTimeStr.csvEscape())
                                    "TOTAL_ITEMS_EXPECTED" -> lineData.add(report?.totalItemsExpected?.toString().csvEscape())
                                    "TOTAL_ITEMS_FOUND" -> lineData.add(report?.totalItemsFound?.toString().csvEscape())
                                    "TOTAL_ITEMS_MISSING" -> lineData.add(report?.totalItemsMissing?.toString().csvEscape())
                                    "TOTAL_ITEMS_NEW_OR_UNEXPECTED" -> lineData.add(report?.totalItemsNewOrUnexpected?.toString().csvEscape())

                                    // Kolom dari StockOpnameItem
                                    "RFID_SCANNED" -> lineData.add(item.rfidTagHexScanned.csvEscape())
                                    "TID_SCANNED" -> lineData.add(item.tidScanned.csvEscape())
                                    "ITEMCODE_MASTER" -> lineData.add(item.itemCodeMaster.csvEscape())
                                    "TITLE_MASTER" -> lineData.add(item.titleMaster.csvEscape())
                                    "SCAN_TIMESTAMP" -> lineData.add(scanTimestampStr.csvEscape())
                                    "STATUS" -> lineData.add(item.status.csvEscape())
                                    "ACTUAL_LOCATION_IF_DIFFERENT" -> lineData.add(item.actualLocationIfDifferent.csvEscape())
                                    else -> lineData.add("".csvEscape())
                                }
                            }
                            writer.append(lineData.joinToString(","))
                            writer.newLine()
                        }
                    } else if (report != null) {
                        // Jika hanya ada info report (tidak ada item), tulis satu baris ringkasan.
                        val reportStartTimeStr = report.startTimeMillis.let { DATE_FORMATTER.format(Date(it)) }
                        val reportEndTimeStr = report.endTimeMillis?.let { DATE_FORMATTER.format(Date(it)) } ?: ""

                        val lineData = mutableListOf<String>()
                        headers.forEach { header ->
                            when (header.uppercase()) {
                                "REPORT_ID" -> lineData.add(report.reportId.toString().csvEscape())
                                "REPORT_NAME" -> lineData.add(report.reportName.csvEscape())
                                "REPORT_START_TIME" -> lineData.add(reportStartTimeStr.csvEscape())
                                "REPORT_END_TIME" -> lineData.add(reportEndTimeStr.csvEscape())
                                "TOTAL_ITEMS_EXPECTED" -> lineData.add(report.totalItemsExpected.toString().csvEscape())
                                "TOTAL_ITEMS_FOUND" -> lineData.add(report.totalItemsFound.toString().csvEscape())
                                "TOTAL_ITEMS_MISSING" -> lineData.add(report.totalItemsMissing.toString().csvEscape())
                                "TOTAL_ITEMS_NEW_OR_UNEXPECTED" -> lineData.add(report.totalItemsNewOrUnexpected.toString().csvEscape())
                                else -> lineData.add("".csvEscape())
                            }
                        }
                        if (lineData.any { !it.contentEquals("\"\"") && it.isNotEmpty() }) {
                            writer.append(lineData.joinToString(","))
                            writer.newLine()
                        }
                    }
                    writer.flush()
                }
                val itemsActuallyExported = if (opnameItems.isNotEmpty()) opnameItems.size else if (report != null) 1 else 0
                ExportResult.Success("Opname results exported (path not available here)", itemsActuallyExported)
            } catch (e: IOException) {
                Log.e(TAG, "Error exporting opname results to CSV: ${e.message}", e)
                ExportResult.Error("Gagal mengekspor hasil opname ke CSV: ${e.message}")
            } catch (e: Exception) {
                Log.e(TAG, "Unexpected error exporting opname results: ${e.message}", e)
                ExportResult.Error("Terjadi kesalahan tak terduga saat mengekspor: ${e.message}")
            }
        }
    }

    /**
     * Fungsi ekstensi privat untuk "meloloskan" (escape) String agar aman untuk format CSV.
     * Jika String mengandung koma, baris baru, atau kutip dua, ia akan dibungkus
     * dengan kutip dua, dan setiap kutip dua di dalamnya akan digandakan.
     *
     * @return String yang sudah di-escape dan aman untuk CSV.
     */
    private fun String?.csvEscape(): String {
        if (this == null) return ""
        // Logika escape standar untuk CSV
        return if (this.contains(",") || this.contains("\n") || this.contains("\"")) {
            "\"${this.replace("\"", "\"\"")}\""
        } else {
            this
        }
    }
}
