package com.example.aplikasistockopnameperpus.util.exporter

import android.util.Log
import com.example.aplikasistockopnameperpus.data.database.BookMaster
import com.example.aplikasistockopnameperpus.data.database.StockOpnameItem
import com.example.aplikasistockopnameperpus.data.database.StockOpnameReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.apache.poi.ss.usermodel.*
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import java.io.IOException
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Implementasi [FileExporter] untuk file Excel (XLSX).
 *
 * Kelas ini menggunakan library Apache POI untuk membuat dan menulis data ke file spreadsheet Excel.
 * Ini mendukung pembuatan header dengan gaya (styling) dan penulisan data baris per baris.
 */
class ExcelFileExporter : FileExporter {

    companion object {
        private const val TAG = "ExcelFileExporter"
        private val DATE_FORMATTER = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
    }

    /**
     * Membuat gaya (style) untuk sel header di file Excel.
     * @param workbook Workbook tempat gaya akan dibuat.
     * @return [CellStyle] untuk header.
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
     * Mengekspor daftar [BookMaster] ke file Excel.
     * @param books Daftar buku.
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
                XSSFWorkbook().use { workbook ->
                    val sheet: Sheet = workbook.createSheet("Master Buku")
                    val headerCellStyle = createHeaderCellStyle(workbook)

                    val headerRowExcel: Row = sheet.createRow(0)
                    headers.forEachIndexed { index, headerText ->
                        val cell: Cell = headerRowExcel.createCell(index)
                        cell.setCellValue(headerText)
                        cell.cellStyle = headerCellStyle
                    }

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
                                else -> ""
                            }
                            currentRow.createCell(cellIndex++).setCellValue(cellValue)
                        }
                    }

                    if (headers.isNotEmpty()) {
                        headers.indices.forEach { sheet.autoSizeColumn(it) }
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
     * Mengekspor daftar [StockOpnameItem] ke file Excel.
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

                        val scanTimestampStr = item.scanTimestamp.takeIf { it > 0L }?.let { DATE_FORMATTER.format(Date(it)) } ?: ""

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

                    if (headers.isNotEmpty()) {
                        headers.indices.forEach { sheet.autoSizeColumn(it) }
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
     * Mengekspor hasil opname lengkap (laporan dan item) ke file Excel.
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
            if (headers.isEmpty()) {
                Log.w(TAG, "Headers are empty for exporting opname results.")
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

                            val scanTimestampStr = item.scanTimestamp.takeIf { it > 0L }?.let { DATE_FORMATTER.format(Date(it)) } ?: ""
                            val reportStartTimeStr = report?.startTimeMillis?.let { DATE_FORMATTER.format(Date(it)) } ?: ""
                            val reportEndTimeStr = report?.endTimeMillis?.let { DATE_FORMATTER.format(Date(it)) } ?: ""

                            headers.forEach { header ->
                                val cellValue: String = when (header.uppercase()) {
                                    "REPORT_ID" -> report?.reportId?.toString() ?: ""
                                    "REPORT_NAME" -> report?.reportName ?: ""
                                    "REPORT_START_TIME" -> reportStartTimeStr
                                    "REPORT_END_TIME" -> reportEndTimeStr
                                    "TOTAL_ITEMS_EXPECTED" -> report?.totalItemsExpected?.toString() ?: ""
                                    "TOTAL_ITEMS_FOUND" -> report?.totalItemsFound?.toString() ?: ""
                                    "TOTAL_ITEMS_MISSING" -> report?.totalItemsMissing?.toString() ?: ""
                                    "TOTAL_ITEMS_NEW_OR_UNEXPECTED" -> report?.totalItemsNewOrUnexpected?.toString() ?: ""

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
                    } else if (report != null) {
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

                    if (headers.isNotEmpty()) {
                        headers.indices.forEach { sheet.autoSizeColumn(it) }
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
