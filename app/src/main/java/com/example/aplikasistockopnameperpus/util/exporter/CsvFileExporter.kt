package com.example.aplikasistockopnameperpus.util.exporter

import android.util.Log
import com.example.aplikasistockopnameperpus.data.database.BookMaster
import com.example.aplikasistockopnameperpus.data.database.StockOpnameItem
import com.example.aplikasistockopnameperpus.data.database.StockOpnameReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedWriter
import java.io.IOException
import java.io.OutputStream
import java.io.OutputStreamWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Implementasi [FileExporter] untuk file berformat CSV (Comma-Separated Values).
 *
 * Kelas ini menyediakan logika untuk menulis data ke [OutputStream] dalam format CSV,
 * termasuk penulisan header dan penanganan karakter khusus.
 */
class CsvFileExporter : FileExporter {

    companion object {
        private const val TAG = "CsvFileExporter"
        private val DATE_FORMATTER = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
    }

    /**
     * Mengekspor daftar [BookMaster] ke file CSV.
     * @param books Daftar buku yang akan diekspor.
     * @param outputStream Stream tujuan.
     * @param headers Daftar header kolom.
     * @return [ExportResult] yang menandakan hasil operasi.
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
                    writer.append(headers.joinToString(","))
                    writer.newLine()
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
                                else -> lineData.add("".csvEscape())
                            }
                        }
                        writer.append(lineData.joinToString(","))
                        writer.newLine()
                    }
                    writer.flush()
                }
                ExportResult.Success("Books exported", books.size)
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
     * Mengekspor daftar [StockOpnameItem] ke file CSV.
     * @param opnameItems Daftar item opname.
     * @param outputStream Stream tujuan.
     * @param headers Daftar header kolom.
     * @return [ExportResult] yang menandakan hasil operasi.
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
                ExportResult.Success("Opname items exported", opnameItems.size)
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
     * Mengekspor hasil opname lengkap (laporan dan item) ke file CSV.
     * @param opnameItems Daftar item opname.
     * @param report Detail laporan.
     * @param outputStream Stream tujuan.
     * @param headers Daftar header kolom.
     * @return [ExportResult] yang menandakan hasil operasi.
     */
    override suspend fun exportOpnameResults(
        opnameItems: List<StockOpnameItem>,
        report: StockOpnameReport?,
        outputStream: OutputStream,
        headers: List<String>
    ): ExportResult {
        return withContext(Dispatchers.IO) {
            if (opnameItems.isEmpty() && report == null) {
                Log.i(TAG, "No data to export for opname results.")
                return@withContext ExportResult.NoDataToExport
            }

            try {
                BufferedWriter(OutputStreamWriter(outputStream, "UTF-8")).use { writer ->
                    writer.append(headers.joinToString(","))
                    writer.newLine()

                    if (opnameItems.isNotEmpty()) {
                        opnameItems.forEach { item ->
                            val scanTimestampStr = item.scanTimestamp.takeIf { it > 0L }?.let { DATE_FORMATTER.format(Date(it)) } ?: ""
                            val reportStartTimeStr = report?.startTimeMillis?.let { DATE_FORMATTER.format(Date(it)) } ?: ""
                            val reportEndTimeStr = report?.endTimeMillis?.let { DATE_FORMATTER.format(Date(it)) } ?: ""

                            val lineData = mutableListOf<String>()
                            headers.forEach { header ->
                                when (header.uppercase()) {
                                    // Kolom Laporan
                                    "REPORT_ID" -> lineData.add(report?.reportId?.toString().csvEscape())
                                    "REPORT_NAME" -> lineData.add(report?.reportName.csvEscape())
                                    "REPORT_START_TIME" -> lineData.add(reportStartTimeStr.csvEscape())
                                    "REPORT_END_TIME" -> lineData.add(reportEndTimeStr.csvEscape())
                                    "TOTAL_ITEMS_EXPECTED" -> lineData.add(report?.totalItemsExpected?.toString().csvEscape())
                                    "TOTAL_ITEMS_FOUND" -> lineData.add(report?.totalItemsFound?.toString().csvEscape())
                                    "TOTAL_ITEMS_MISSING" -> lineData.add(report?.totalItemsMissing?.toString().csvEscape())
                                    "TOTAL_ITEMS_NEW_OR_UNEXPECTED" -> lineData.add(report?.totalItemsNewOrUnexpected?.toString().csvEscape())

                                    // Kolom Item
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
                        // Hanya ekspor baris header laporan jika tidak ada item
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
                        if (lineData.any { it.isNotEmpty() }) {
                            writer.append(lineData.joinToString(","))
                            writer.newLine()
                        }
                    }
                    writer.flush()
                }
                val itemsActuallyExported = if (opnameItems.isNotEmpty()) opnameItems.size else if (report != null) 1 else 0
                ExportResult.Success("Opname results exported", itemsActuallyExported)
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
     * Melakukan "escape" pada string agar sesuai dengan format CSV.
     * Menambahkan tanda kutip ganda jika string mengandung koma, baris baru, atau tanda kutip.
     * @return String yang sudah di-escape.
     */
    private fun String?.csvEscape(): String {
        if (this == null) return ""
        return if (this.contains(",") || this.contains("\n") || this.contains("\"")) {
            "\"${this.replace("\"", "\"\"")}\""
        } else {
            this
        }
    }
}
