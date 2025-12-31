/**
 * @file TxtFileExporter.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief Mengimplementasikan logika untuk mengekspor data ke format file teks biasa (.txt).
 *
 * @description
 * Anggap file ini sebagai "Mesin Pencetak Laporan Teks". Kelas ini berfungsi untuk
 * mengubah data aplikasi menjadi format file teks. Secara default, ia menggunakan
 * koma sebagai pemisah (delimiter), sehingga berperilaku seperti eksportir CSV sederhana.
 *
 * Selain mengimplementasikan antarmuka standar [FileExporter], kelas ini juga
 * menyediakan metode khusus `exportItemCodeList` untuk mengekspor daftar data
 * sederhana (misalnya, hanya kode item) per baris, yang berguna untuk integrasi
 * dengan sistem lain.
 */
package com.example.aplikasistockopnameperpus.util.exporter

import android.util.Log
import com.example.aplikasistockopnameperpus.data.database.BookMaster
import com.example.aplikasistockopnameperpus.data.database.StockOpnameItem
import com.example.aplikasistockopnameperpus.data.database.StockOpnameReport // Pastikan ini diimpor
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
 * Implementasi dari [FileExporter] yang menangani ekspor ke format teks biasa (.txt).
 *
 * @param delimiter Karakter atau string yang digunakan untuk memisahkan kolom. Defaultnya adalah koma ",".
 */
class TxtFileExporter(private val delimiter: String = ",") : FileExporter {

    companion object {
        private const val TAG = "TxtFileExporter"
        // Formatter standar untuk mengubah timestamp Long menjadi format tanggal yang dapat dibaca.
        private val DATE_FORMATTER = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())

        /**
         * Fungsi helper privat untuk memformat berbagai jenis data menjadi String.
         * Menangani nilai null, timestamp (Long), tanggal (Date), dan Enum secara konsisten.
         *
         * @param data Data yang akan diformat.
         * @return Representasi String dari data.
         */
        private fun formatField(data: Any?): String {
            return when (data) {
                null -> ""
                is Long -> if (data > 0L) DATE_FORMATTER.format(Date(data)) else "" // Asumsi Long adalah timestamp
                is Date -> DATE_FORMATTER.format(data)
                is Enum<*> -> data.name // Untuk Enum seperti PairingStatus, ScanStatus
                else -> data.toString()
            }
        }
    }

    /**
     * Mengekspor daftar kode item ke file TXT, dengan setiap kode item di baris baru.
     * Tidak ada header yang ditulis dalam metode ini.
     *
     * @param itemCodes Daftar kode item (String) yang akan diekspor.
     * @param outputStream Stream tujuan untuk menulis data TXT.
     * @return [ExportResult] yang mengindikasikan keberhasilan atau kegagalan.
     */
    suspend fun exportItemCodeList(
        itemCodes: List<String>,
        outputStream: OutputStream
    ): ExportResult {
        return withContext(Dispatchers.IO) {
            if (itemCodes.isEmpty()) {
                Log.i(TAG, "No item codes to export to TXT.")
                return@withContext ExportResult.NoDataToExport
            }
            try {
                BufferedWriter(OutputStreamWriter(outputStream, "UTF-8")).use { writer ->
                    itemCodes.forEach { itemCode ->
                        writer.append(itemCode) // Tulis kode item
                        writer.newLine()        // Pindah ke baris baru
                    }
                    writer.flush()
                }
                ExportResult.Success("Item codes exported to TXT stream", itemCodes.size)
            } catch (e: IOException) {
                Log.e(TAG, "Error exporting item codes to TXT: ${e.message}", e)
                ExportResult.Error("Gagal mengekspor daftar kode item ke TXT: ${e.message}")
            } catch (e: Exception) {
                Log.e(TAG, "Unexpected error exporting item codes to TXT: ${e.message}", e)
                ExportResult.Error("Terjadi kesalahan tak terduga saat mengekspor daftar kode item (TXT): ${e.message}")
            }
        }
    }

    /**
     * Mengekspor daftar [BookMaster] ke sebuah [OutputStream] dalam format teks berpemisah.
     *
     * @param books Daftar objek [BookMaster] yang akan diekspor.
     * @param outputStream Stream tujuan di mana file akan ditulis.
     * @param headers Daftar String yang akan digunakan sebagai baris header.
     * @return [ExportResult] yang mengindikasikan keberhasilan atau kegagalan.
     */
    override suspend fun exportBooks(
        books: List<BookMaster>,
        outputStream: OutputStream,
        headers: List<String>
    ): ExportResult {
        return withContext(Dispatchers.IO) {
            if (books.isEmpty()) {
                Log.i(TAG, "No books data to export to TXT.")
                return@withContext ExportResult.NoDataToExport
            }
            try {
                BufferedWriter(OutputStreamWriter(outputStream, "UTF-8")).use { writer ->
                    writer.append(headers.joinToString(delimiter))
                    writer.newLine()

                    books.forEach { book ->
                        val lineValues = headers.map { header ->
                            when (header.uppercase()) {
                                "ITEMCODE" -> formatField(book.itemCode)
                                "TITLE" -> formatField(book.title)
                                "CALLNUMBER" -> formatField(book.callNumber)
                                "RFIDTAGHEX" -> formatField(book.rfidTagHex)
                                "TID" -> formatField(book.tid)
                                "PAIRINGSTATUS" -> formatField(book.pairingStatus)
                                "PAIRINGTIMESTAMP" -> formatField(book.pairingTimestamp)
                                "ACTUALLOCATION" -> formatField(book.locationName)
                                "LASTSEENTIMESTAMP" -> formatField(book.lastSeenTimestamp)
                                else -> "" // Kolom kosong jika header tidak dikenal
                            }
                        }
                        writer.append(lineValues.joinToString(delimiter))
                        writer.newLine()
                    }
                    writer.flush()
                }
                ExportResult.Success("Books exported to TXT stream", books.size)
            } catch (e: IOException) {
                Log.e(TAG, "Error exporting books to TXT: ${e.message}", e)
                ExportResult.Error("Gagal mengekspor data buku ke TXT: ${e.message}")
            } catch (e: Exception) {
                Log.e(TAG, "Unexpected error exporting books to TXT: ${e.message}", e)
                ExportResult.Error("Terjadi kesalahan tak terduga saat mengekspor buku (TXT): ${e.message}")
            }
        }
    }

    /**
     * Mengekspor daftar detail item opname ([StockOpnameItem]) ke sebuah [OutputStream] dalam format teks berpemisah.
     *
     * @param opnameItems Daftar objek [StockOpnameItem] yang akan diekspor.
     * @param outputStream Stream tujuan di mana file akan ditulis.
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
                Log.i(TAG, "No opname items data to export to TXT.")
                return@withContext ExportResult.NoDataToExport
            }
            try {
                BufferedWriter(OutputStreamWriter(outputStream, "UTF-8")).use { writer ->
                    writer.append(headers.joinToString(delimiter))
                    writer.newLine()

                    opnameItems.forEach { item ->
                        val lineValues = headers.map { header ->
                            when (header.uppercase()) {
                                "REPORT_ID" -> formatField(item.reportId)
                                "RFID_SCANNED" -> formatField(item.rfidTagHexScanned)
                                "TID_SCANNED" -> formatField(item.tidScanned)
                                "ITEMCODE_MASTER" -> formatField(item.itemCodeMaster)
                                "TITLE_MASTER" -> formatField(item.titleMaster)
                                "SCAN_TIMESTAMP" -> formatField(item.scanTimestamp)
                                "STATUS" -> formatField(item.status)
                                "ACTUAL_LOCATION_IF_DIFFERENT" -> formatField(item.actualLocationIfDifferent)
                                else -> ""
                            }
                        }
                        writer.append(lineValues.joinToString(delimiter))
                        writer.newLine()
                    }
                    writer.flush()
                }
                ExportResult.Success("Opname items exported to TXT stream", opnameItems.size)
            } catch (e: IOException) {
                Log.e(TAG, "Error exporting opname items to TXT: ${e.message}", e)
                ExportResult.Error("Gagal mengekspor item opname ke TXT: ${e.message}")
            } catch (e: Exception) {
                Log.e(TAG, "Unexpected error exporting opname items to TXT: ${e.message}", e)
                ExportResult.Error("Terjadi kesalahan tak terduga saat mengekspor item opname (TXT): ${e.message}")
            }
        }
    }

    /**
     * Mengekspor hasil lengkap dari sebuah sesi opname, menggabungkan data dari
     * [StockOpnameReport] dan [StockOpnameItem] ke format teks berpemisah.
     *
     * @param opnameItems Daftar detail item dari laporan opname.
     * @param report Objek ringkasan laporan opname, bisa null.
     * @param outputStream Stream tujuan di mana file akan ditulis.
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
                Log.i(TAG, "No data (items or report) to export for opname results to TXT.")
                return@withContext ExportResult.NoDataToExport
            }
            if (headers.isEmpty()) {
                Log.w(TAG, "Headers are empty for exporting opname results to TXT. File might be malformed.")
            }

            try {
                BufferedWriter(OutputStreamWriter(outputStream, "UTF-8")).use { writer ->
                    writer.append(headers.joinToString(delimiter))
                    writer.newLine()

                    if (opnameItems.isNotEmpty()) {
                        opnameItems.forEach { item ->
                            val lineValues = headers.map { header ->
                                when (header.uppercase()) {
                                    // Kolom dari StockOpnameReport
                                    "REPORT_ID" -> formatField(report?.reportId)
                                    "REPORT_NAME" -> formatField(report?.reportName)
                                    "REPORT_START_TIME" -> formatField(report?.startTimeMillis)
                                    "REPORT_END_TIME" -> formatField(report?.endTimeMillis)
                                    "TOTAL_ITEMS_EXPECTED" -> formatField(report?.totalItemsExpected)
                                    "TOTAL_ITEMS_FOUND" -> formatField(report?.totalItemsFound)
                                    "TOTAL_ITEMS_MISSING" -> formatField(report?.totalItemsMissing)
                                    "TOTAL_ITEMS_NEW_OR_UNEXPECTED" -> formatField(report?.totalItemsNewOrUnexpected)

                                    // Kolom dari StockOpnameItem
                                    "RFID_SCANNED" -> formatField(item.rfidTagHexScanned)
                                    "TID_SCANNED" -> formatField(item.tidScanned)
                                    "ITEMCODE_MASTER" -> formatField(item.itemCodeMaster)
                                    "TITLE_MASTER" -> formatField(item.titleMaster)
                                    "SCAN_TIMESTAMP" -> formatField(item.scanTimestamp)
                                    "STATUS" -> formatField(item.status)
                                    "ACTUAL_LOCATION_IF_DIFFERENT" -> formatField(item.actualLocationIfDifferent)
                                    else -> ""
                                }
                            }
                            writer.append(lineValues.joinToString(delimiter))
                            writer.newLine()
                        }
                    } else if (report != null) {
                        // Hanya ada info report
                        val lineValues = headers.map { header ->
                            when (header.uppercase()) {
                                "REPORT_ID" -> formatField(report.reportId)
                                "REPORT_NAME" -> formatField(report.reportName)
                                "REPORT_START_TIME" -> formatField(report.startTimeMillis)
                                "REPORT_END_TIME" -> formatField(report.endTimeMillis)
                                "TOTAL_ITEMS_EXPECTED" -> formatField(report.totalItemsExpected)
                                "TOTAL_ITEMS_FOUND" -> formatField(report.totalItemsFound)
                                "TOTAL_ITEMS_MISSING" -> formatField(report.totalItemsMissing)
                                "TOTAL_ITEMS_NEW_OR_UNEXPECTED" -> formatField(report.totalItemsNewOrUnexpected)
                                else -> ""
                            }
                        }
                        if (lineValues.any { it.isNotEmpty() }) {
                            writer.append(lineValues.joinToString(delimiter))
                            writer.newLine()
                        }
                    }
                    writer.flush()
                }
                val itemsActuallyExported = if (opnameItems.isNotEmpty()) opnameItems.size else if (report != null) 1 else 0
                ExportResult.Success("Opname results exported to TXT stream", itemsActuallyExported)
            } catch (e: IOException) {
                Log.e(TAG, "Error exporting opname results to TXT: ${e.message}", e)
                ExportResult.Error("Gagal mengekspor hasil opname ke TXT: ${e.message}")
            } catch (e: Exception) {
                Log.e(TAG, "Unexpected error exporting opname results to TXT: ${e.message}", e)
                ExportResult.Error("Terjadi kesalahan tak terduga saat mengekspor hasil opname (TXT): ${e.message}")
            }
        }
    }
}
