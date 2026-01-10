/**
 * @file ExcelFileExporter.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief Mengimplementasikan logika untuk mengekspor data ke format file Excel (.xlsx).
 *
 * @description
 * Anggap file ini sebagai "Mesin Pencetak Laporan Excel". Kelas ini menggunakan
 * pustaka Apache POI untuk mengubah data dari aplikasi (seperti daftar buku atau
 * hasil opname) menjadi format file spreadsheet Excel (.xlsx) modern.
 *
 * Sebagai implementasi dari antarmuka [FileExporter], ia menyediakan fungsionalitas
 * ekspor yang sama dengan [CsvFileExporter] tetapi dengan output yang lebih kaya fitur,
 * seperti styling pada header, penyesuaian lebar kolom otomatis, dan struktur
 * workbook/sheet yang proper.
 */
package com.example.aplikasistockopnameperpus.util.exporter

import android.util.Log
import com.example.aplikasistockopnameperpus.data.database.BookMaster
// Import Enum Anda jika ada (misal: PairingStatus, ScanStatus)
import com.example.aplikasistockopnameperpus.data.database.StockOpnameItem
import com.example.aplikasistockopnameperpus.data.database.StockOpnameReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.apache.poi.ss.usermodel.*
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.apache.poi.hssf.usermodel.HSSFWorkbook
import java.io.IOException
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Implementasi dari [FileExporter] yang secara spesifik menangani ekspor ke format Excel (.xlsx).
 * Menggunakan pustaka Apache POI untuk membuat file spreadsheet.
 */
class ExcelFileExporter : FileExporter {

    init {
        // Tambahkan ini untuk menghilangkan error Log4j2 di Android
        System.setProperty("org.apache.poi.util.POILogger", "org.apache.poi.util.NullLogger")
        System.setProperty("javax.xml.stream.XMLInputFactory", "com.ctc.wstx.stax.WstxInputFactory")
        System.setProperty("javax.xml.stream.XMLOutputFactory", "com.ctc.wstx.stax.WstxOutputFactory")
        System.setProperty("javax.xml.stream.XMLEventFactory", "com.ctc.wstx.stax.WstxEventFactory")
    }

    companion object {
        private const val TAG = "ExcelFileExporter"
        // Formatter standar untuk mengubah timestamp Long menjadi format tanggal yang dapat dibaca.
        private val DATE_FORMATTER = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
    }

    /**
     * Membuat gaya sel (CellStyle) untuk baris header di file Excel.
     * @param workbook Workbook tempat style akan dibuat.
     * @return [CellStyle] yang sudah diformat untuk header (teks tebal, rata tengah, border).
     */
    private fun createHeaderCellStyle(workbook: Workbook): CellStyle {
        val headerFont: Font = workbook.createFont().apply {
            bold = true
            fontHeightInPoints = 12.toShort()
        }
        return workbook.createCellStyle().apply {
            setFont(headerFont)
            alignment = HorizontalAlignment.CENTER
            verticalAlignment = VerticalAlignment.CENTER
            borderBottom = BorderStyle.THIN
            borderTop = BorderStyle.THIN
            borderLeft = BorderStyle.THIN
            borderRight = BorderStyle.THIN
        }
    }

    /**
     * Fungsi pembantu untuk membuat Workbook sesuai tipe file.
     */
    private fun createWorkbook(isXlsx: Boolean): Workbook {
        return if (isXlsx) XSSFWorkbook() else HSSFWorkbook()
    }

    /**
     * Mengekspor daftar [BookMaster] ke sebuah [OutputStream] dalam format Excel.
     * Operasi ini berjalan di IO dispatcher.
     *
     * @param books Daftar objek [BookMaster] yang akan diekspor.
     * @param outputStream Stream tujuan di mana file Excel akan ditulis.
     * @param headers Daftar String yang akan digunakan sebagai baris header.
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
                createWorkbook(isXlsx = true).use { workbook ->
                    val sheet: Sheet = workbook.createSheet("Master Buku")
                    val headerCellStyle = createHeaderCellStyle(workbook)

                    // Tulis baris header
                    val headerRowExcel: Row = sheet.createRow(0)
                    headers.forEachIndexed { index, headerText ->
                        val cell: Cell = headerRowExcel.createCell(index)
                        cell.setCellValue(headerText)
                        cell.cellStyle = headerCellStyle
                    }

                    // Tulis setiap baris data buku
                    var rowIndex = 1
                    books.forEach { book ->
                        val currentRow = sheet.createRow(rowIndex++)
                        var cellIndex = 0

                        val lastSeenStr = book.lastSeenTimestamp?.let { DATE_FORMATTER.format(Date(it)) } ?: ""
                        val pairingTimestampStr = book.pairingTimestamp?.let { DATE_FORMATTER.format(Date(it)) } ?: ""

                        headers.forEach { header ->
                            val cellValue: String = when (header.uppercase()) {
                                "ITEMCODE" -> book.itemCode ?: ""
                                "TITLE" -> book.title ?: ""
                                "CALLNUMBER" -> book.callNumber ?: ""
                                "RFIDTAGHEX" -> book.rfidTagHex ?: ""
                                "TID" -> book.tid ?: ""
                                "PAIRINGSTATUS" -> book.pairingStatus.name
                                "PAIRINGTIMESTAMP" -> pairingTimestampStr
                                "ACTUALLOCATION" -> book.locationName ?: ""
                                "LASTSEENTIMESTAMP" -> lastSeenStr
                                else -> "" // Kolom kosong jika header tidak dikenal
                            }
                            currentRow.createCell(cellIndex++).setCellValue(cellValue)
                        }
                    }
                    workbook.write(outputStream)
                }
                ExportResult.Success("Books exported to Excel stream", books.size)
            } catch (e: IOException) {
                Log.e(TAG, "Error exporting books to Excel: ${e.message}", e)
                ExportResult.Error("Gagal mengekspor data buku ke Excel: ${e.message}")
            } catch (e: Exception) {
                Log.e(TAG, "Unexpected error exporting books to Excel: ${e.message}", e)
                ExportResult.Error("Terjadi kesalahan tak terduga saat mengekspor buku (Excel): ${e.message}")
            }
        }
    }

    /**
     * Mengekspor daftar detail item opname ([StockOpnameItem]) ke sebuah [OutputStream] dalam format Excel.
     *
     * @param opnameItems Daftar objek [StockOpnameItem] yang akan diekspor.
     * @param outputStream Stream tujuan di mana file Excel akan ditulis.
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
                XSSFWorkbook().use { workbook ->
                    val sheet: Sheet = workbook.createSheet("Item Opname")
                    val headerCellStyle = createHeaderCellStyle(workbook)

                    val headerRowExcel: Row = sheet.createRow(0)
                    headers.forEachIndexed { index, headerText ->
                        val cell: Cell = headerRowExcel.createCell(index)
                        cell.setCellValue(headerText)
                        cell.cellStyle = headerCellStyle
                    }

                    var rowIndex = 1
                    opnameItems.forEach { item ->
                        val currentRow = sheet.createRow(rowIndex++)
                        var cellIndex = 0

                        val scanTimestampStr = item.scanTimestamp.takeIf { it > 0L }
                            ?.let { DATE_FORMATTER.format(Date(it)) } ?: ""

                        headers.forEach { header ->
                            val cellValue: String = when (header.uppercase()) {
                                "REPORT_ID" -> item.reportId.toString()
                                "RFID_SCANNED" -> item.rfidTagHexScanned
                                "TID_SCANNED" -> item.tidScanned ?: ""
                                "ITEMCODE_MASTER" -> item.itemCodeMaster ?: ""
                                "TITLE_MASTER" -> item.titleMaster ?: ""
                                "SCAN_TIMESTAMP" -> scanTimestampStr
                                "STATUS" -> item.status
                                "ACTUAL_LOCATION_IF_DIFFERENT" -> item.actualLocationIfDifferent ?: ""
                                else -> ""
                            }
                            currentRow.createCell(cellIndex++).setCellValue(cellValue)
                        }
                    }
                    workbook.write(outputStream)
                }
                ExportResult.Success("Opname items exported to Excel stream", opnameItems.size)
            } catch (e: IOException) {
                Log.e(TAG, "Error exporting opname items to Excel: ${e.message}", e)
                ExportResult.Error("Gagal mengekspor item opname ke Excel: ${e.message}")
            } catch (e: Exception) {
                Log.e(TAG, "Unexpected error exporting opname items to Excel: ${e.message}", e)
                ExportResult.Error("Terjadi kesalahan tak terduga saat mengekspor item opname (Excel): ${e.message}")
            }
        }
    }

    /**
     * Mengekspor hasil lengkap dari sebuah sesi opname, menggabungkan data dari
     * [StockOpnameReport] dan [StockOpnameItem] ke dalam satu file Excel.
     *
     * @param opnameItems Daftar objek [StockOpnameItem] dari laporan.
     * @param report Objek [StockOpnameReport] yang berisi ringkasan laporan.
     * @param outputStream Stream tujuan di mana file Excel akan ditulis.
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
                Log.w(TAG, "Headers are empty for exporting opname results. Excel sheet might be malformed.")
            }

            try {
                XSSFWorkbook().use { workbook ->
                    val sheet: Sheet = workbook.createSheet("Hasil Opname Keseluruhan")
                    val headerCellStyle = createHeaderCellStyle(workbook)

                    val headerRowExcel: Row = sheet.createRow(0)
                    headers.forEachIndexed { index, headerText ->
                        val cell: Cell = headerRowExcel.createCell(index)
                        cell.setCellValue(headerText)
                        cell.cellStyle = headerCellStyle
                    }

                    var rowIndex = 1

                    if (opnameItems.isNotEmpty()) {
                        opnameItems.forEach { item ->
                            val currentRow = sheet.createRow(rowIndex++)
                            var cellIndex = 0

                            val scanTimestampStr = item.scanTimestamp.takeIf { it > 0L }
                                ?.let { DATE_FORMATTER.format(Date(it)) } ?: ""
                            val reportStartTimeStr = report?.startTimeMillis
                                ?.let { DATE_FORMATTER.format(Date(it)) } ?: ""
                            val reportEndTimeStr = report?.endTimeMillis
                                ?.let { DATE_FORMATTER.format(Date(it)) } ?: ""

                            headers.forEach { header ->
                                val cellValue: String = when (header.uppercase()) {
                                    // Kolom dari StockOpnameReport
                                    "REPORT_ID" -> report?.reportId?.toString() ?: ""
                                    "REPORT_NAME" -> report?.reportName ?: ""
                                    "REPORT_START_TIME" -> reportStartTimeStr
                                    "REPORT_END_TIME" -> reportEndTimeStr
                                    "TOTAL_ITEMS_EXPECTED" -> report?.totalItemsExpected?.toString() ?: ""
                                    "TOTAL_ITEMS_FOUND" -> report?.totalItemsFound?.toString() ?: ""
                                    "TOTAL_ITEMS_MISSING" -> report?.totalItemsMissing?.toString() ?: ""
                                    "TOTAL_ITEMS_NEW_OR_UNEXPECTED" -> report?.totalItemsNewOrUnexpected?.toString() ?: ""

                                    // Kolom dari StockOpnameItem
                                    "RFID_SCANNED" -> item.rfidTagHexScanned
                                    "TID_SCANNED" -> item.tidScanned ?: ""
                                    "ITEMCODE_MASTER" -> item.itemCodeMaster ?: ""
                                    "TITLE_MASTER" -> item.titleMaster ?: ""
                                    "SCAN_TIMESTAMP" -> scanTimestampStr
                                    "STATUS" -> item.status // 'status' adalah String
                                    "ACTUAL_LOCATION_IF_DIFFERENT" -> item.actualLocationIfDifferent ?: ""
                                    else -> ""
                                }
                                currentRow.createCell(cellIndex++).setCellValue(cellValue)
                            }
                        }
                    } else if (report != null) {
                        // Jika hanya ada info report, tulis satu baris ringkasan.
                        val currentRow = sheet.createRow(rowIndex++)
                        var cellIndex = 0

                        val reportStartTimeStr = report.startTimeMillis.let { DATE_FORMATTER.format(Date(it)) }
                        val reportEndTimeStr = report.endTimeMillis?.let { DATE_FORMATTER.format(Date(it)) } ?: ""

                        headers.forEach { header ->
                            val cellValue: String = when (header.uppercase()) {
                                "REPORT_ID" -> report.reportId.toString()
                                "REPORT_NAME" -> report.reportName
                                "REPORT_START_TIME" -> reportStartTimeStr
                                "REPORT_END_TIME" -> reportEndTimeStr
                                "TOTAL_ITEMS_EXPECTED" -> report.totalItemsExpected.toString()
                                "TOTAL_ITEMS_FOUND" -> report.totalItemsFound.toString()
                                "TOTAL_ITEMS_MISSING" -> report.totalItemsMissing.toString()
                                "TOTAL_ITEMS_NEW_OR_UNEXPECTED" -> report.totalItemsNewOrUnexpected.toString()
                                else -> ""
                            }
                            currentRow.createCell(cellIndex++).setCellValue(cellValue)
                        }
                    }
                    workbook.write(outputStream)
                }
                val itemsActuallyExported = if (opnameItems.isNotEmpty()) opnameItems.size else if (report != null) 1 else 0
                ExportResult.Success("Opname results exported to Excel stream", itemsActuallyExported)
            } catch (e: IOException) {
                Log.e(TAG, "Error exporting opname results to Excel: ${e.message}", e)
                ExportResult.Error("Gagal mengekspor hasil opname ke Excel: ${e.message}")
            } catch (e: Exception) {
                Log.e(TAG, "Unexpected error exporting opname results to Excel: ${e.message}", e)
                ExportResult.Error("Terjadi kesalahan tak terduga saat mengekspor hasil opname (Excel): ${e.message}")
            }
        }
    }
}
