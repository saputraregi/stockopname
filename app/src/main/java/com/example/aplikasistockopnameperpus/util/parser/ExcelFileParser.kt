/**
 * @file ExcelFileParser.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief Mengimplementasikan logika untuk membaca dan mengubah (parse) file Excel (.xls/.xlsx).
 *
 * @description
 * Anggap file ini sebagai "Mesin Pembaca Excel" yang cerdas. Kelas ini menggunakan
 * pustaka Apache POI untuk membaca file spreadsheet Excel, baik format lama (.xls)
 * maupun baru (.xlsx). Tugas utamanya adalah mengubah setiap baris data buku dari file
 * menjadi objek [BookMaster] yang siap disimpan ke database.
 *
 * Kelas ini sangat tangguh karena dapat menangani berbagai tipe data sel (teks,
 * angka, tanggal), memetakan kolom secara dinamis berdasarkan header, dan menyediakan
 * penanganan error yang detail untuk baris atau file yang rusak.
 */
package com.example.aplikasistockopnameperpus.util.parser

import android.util.Log
import com.example.aplikasistockopnameperpus.data.database.BookMaster
import com.example.aplikasistockopnameperpus.data.database.PairingStatus
import com.example.aplikasistockopnameperpus.data.database.toEPC96Hex
import com.example.aplikasistockopnameperpus.util.Constants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.apache.poi.ss.usermodel.*
import java.io.InputStream
import java.io.PushbackInputStream
import java.io.IOException

/**
 * Implementasi dari [FileParser] yang secara spesifik menangani file Excel.
 * Kelas ini menggunakan pustaka Apache POI untuk proses parsing.
 */
class ExcelFileParser : FileParser {

    companion object {
        private const val TAG = "ExcelFileParser"
    }

    /**
     * Fungsi helper untuk mendapatkan nilai sel sebagai String secara aman.
     * Menangani berbagai tipe sel seperti STRING, NUMERIC, BOOLEAN, dan FORMULA.
     *
     * @param cell Sel yang akan dibaca nilainya.
     * @return Nilai sel sebagai String, atau null jika sel kosong atau tidak dapat dibaca.
     */
    private fun getCellValueAsString(cell: Cell?): String? {
        if (cell == null) {
            return null
        }
        return when (cell.cellType) {
            CellType.STRING -> cell.stringCellValue?.trim()
            CellType.NUMERIC -> {
                if (DateUtil.isCellDateFormatted(cell)) {
                    // Mengambil nilai tanggal sebagai representasi string default dari POI.
                    cell.localDateTimeCellValue?.toString()
                } else {
                    // Menangani nilai numerik, memformat sebagai string tanpa .0 untuk integer.
                    val numValue = cell.numericCellValue
                    if (numValue == numValue.toLong().toDouble()) {
                        numValue.toLong().toString()
                    } else {
                        numValue.toString()
                    }
                }
            }
            CellType.BOOLEAN -> cell.booleanCellValue.toString()
            CellType.FORMULA -> {
                // Mencoba mengevaluasi formula, jika gagal, ambil string formula mentahnya.
                try {
                    cell.numericCellValue.toString()
                } catch (e: Exception) {
                    cell.cellFormula?.trim()
                }
            }
            CellType.BLANK -> null
            CellType.ERROR -> cell.errorCellValue.toString()
            else -> null
        }
    }

    /**
     * Mencari indeks (posisi) sebuah kolom berdasarkan namanya di dalam baris header Excel.
     *
     * @param headerRow Objek [Row] yang merepresentasikan baris header.
     * @param columnName Nama kolom yang ingin dicari.
     * @return Indeks kolom (berbasis 0) jika ditemukan, atau -1 jika tidak.
     */
    private fun getColumnIndex(headerRow: Row?, columnName: String): Int {
        headerRow ?: return -1
        for (cell in headerRow) {
            if (getCellValueAsString(cell)?.trim().equals(columnName, ignoreCase = true)) {
                return cell.columnIndex
            }
        }
        return -1
    }

    /**
     * Mem-parse data dari [InputStream] file Excel dan mengubahnya menjadi daftar [BookMaster].
     * Proses ini berjalan di IO dispatcher untuk tidak memblokir UI thread.
     *
     * @param inputStream Stream dari file Excel yang akan di-parse.
     * @param onProgress Callback opsional untuk melaporkan kemajuan (jumlah baris yang diproses).
     * @return [ParseResult] yang berisi daftar buku yang berhasil di-parse dan daftar peringatan,
     *         atau error jika terjadi kesalahan fatal.
     */
    override suspend fun parse(inputStream: InputStream, onProgress: ((Int) -> Unit)?): ParseResult {
        return withContext(Dispatchers.IO) {
            val books = mutableListOf<BookMaster>()
            val warnings = mutableListOf<String>()
            var processedRowCount = 0

            // Menggunakan PushbackInputStream agar WorkbookFactory dapat "mengintip" stream
            // untuk mendeteksi format file (.xls vs .xlsx) tanpa mengonsumsinya sepenuhnya.
            val pushbackInputStream = if (inputStream.markSupported()) inputStream else PushbackInputStream(inputStream, 8)

            try {
                // WorkbookFactory.create secara otomatis mendeteksi format dan membuat workbook yang sesuai.
                WorkbookFactory.create(pushbackInputStream).use { workbook ->
                    if (workbook.numberOfSheets == 0) {
                        warnings.add("File Excel tidak memiliki sheet.")
                        return@withContext ParseResult.Success(emptyList(), warnings)
                    }

                    val sheet: Sheet = workbook.getSheetAt(0) // Ambil sheet pertama
                    val rowIterator = sheet.iterator()

                    if (!rowIterator.hasNext()) {
                        warnings.add("Sheet pertama dalam file Excel kosong.")
                        return@withContext ParseResult.Success(emptyList(), warnings)
                    }

                    val headerRow = rowIterator.next()
                    processedRowCount++
                    onProgress?.invoke(processedRowCount)

                    // Dapatkan indeks untuk setiap kolom yang relevan dari header.
                    val itemCodeIdx = getColumnIndex(headerRow, Constants.SlimsCsvHeaders.ITEM_CODE)
                    val titleIdx = getColumnIndex(headerRow, Constants.SlimsCsvHeaders.TITLE)
                    val callNumberIdx = getColumnIndex(headerRow, Constants.SlimsCsvHeaders.CALL_NUMBER)
                    val collTypeNameIdx = getColumnIndex(headerRow, Constants.SlimsCsvHeaders.COLLECTION_TYPE_NAME)
                    val inventoryCodeIdx = getColumnIndex(headerRow, Constants.SlimsCsvHeaders.INVENTORY_CODE)
                    val receivedDateIdx = getColumnIndex(headerRow, Constants.SlimsCsvHeaders.RECEIVED_DATE)
                    val locationNameIdx = getColumnIndex(headerRow, Constants.SlimsCsvHeaders.LOCATION_NAME)
                    val orderDateIdx = getColumnIndex(headerRow, Constants.SlimsCsvHeaders.ORDER_DATE)
                    val itemStatusNameIdx = getColumnIndex(headerRow, Constants.SlimsCsvHeaders.ITEM_STATUS_NAME)
                    val siteIdx = getColumnIndex(headerRow, Constants.SlimsCsvHeaders.SITE)
                    val sourceIdx = getColumnIndex(headerRow, Constants.SlimsCsvHeaders.SOURCE)
                    val priceIdx = getColumnIndex(headerRow, Constants.SlimsCsvHeaders.PRICE)
                    val priceCurrencyIdx = getColumnIndex(headerRow, Constants.SlimsCsvHeaders.PRICE_CURRENCY)
                    val invoiceDateIdx = getColumnIndex(headerRow, Constants.SlimsCsvHeaders.INVOICE_DATE)
                    val inputDateIdx = getColumnIndex(headerRow, Constants.SlimsCsvHeaders.INPUT_DATE)
                    val lastUpdateIdx = getColumnIndex(headerRow, Constants.SlimsCsvHeaders.LAST_UPDATE)

                    if (itemCodeIdx == -1 || titleIdx == -1) {
                        Log.e(TAG, "Header '${Constants.SlimsCsvHeaders.ITEM_CODE}' atau '${Constants.SlimsCsvHeaders.TITLE}' tidak ditemukan di sheet Excel.")
                        return@withContext ParseResult.InvalidFormat("Header wajib tidak ditemukan.")
                    }

                    var currentDataRowNumber = 1
                    rowIterator.forEach { row ->
                        processedRowCount++
                        currentDataRowNumber++
                        onProgress?.invoke(processedRowCount)

                        try {
                            val itemCode = getCellValueAsString(row.getCell(itemCodeIdx))
                            val title = getCellValueAsString(row.getCell(titleIdx))

                            if (itemCode.isNullOrBlank()) {
                                warnings.add("Baris Excel ${currentDataRowNumber}: Dilewati karena '${Constants.SlimsCsvHeaders.ITEM_CODE}' kosong.")
                                return@forEach // Lanjut ke baris berikutnya
                            }
                            if (title.isNullOrBlank()) {
                                warnings.add("Baris Excel ${currentDataRowNumber} (Item Code: $itemCode): '${Constants.SlimsCsvHeaders.TITLE}' kosong, diimpor dengan judul kosong.")
                            }

                            val rfidHex = itemCode.toEPC96Hex()

                            books.add(
                                BookMaster(
                                    itemCode = itemCode,
                                    title = title ?: "",
                                    rfidTagHex = rfidHex,
                                    tid = null,
                                    callNumber = getCellValueAsString(row.getCell(callNumberIdx))?.takeIf { it.isNotEmpty() && it.lowercase() != "nan" },
                                    collectionType = getCellValueAsString(row.getCell(collTypeNameIdx))?.takeIf { it.isNotEmpty() },
                                    inventoryCode = getCellValueAsString(row.getCell(inventoryCodeIdx))?.takeIf { it.isNotEmpty() },
                                    receivedDate = getCellValueAsString(row.getCell(receivedDateIdx))?.takeIf { it.isNotEmpty() },
                                    locationName = getCellValueAsString(row.getCell(locationNameIdx))?.takeIf { it.isNotEmpty() },
                                    orderDate = getCellValueAsString(row.getCell(orderDateIdx))?.takeIf { it.isNotEmpty() },
                                    slimsItemStatus = getCellValueAsString(row.getCell(itemStatusNameIdx))?.takeIf { it.isNotEmpty() && it.lowercase() != "nan" },
                                    siteName = getCellValueAsString(row.getCell(siteIdx))?.takeIf { it.isNotEmpty() && it.lowercase() != "nan" },
                                    source = getCellValueAsString(row.getCell(sourceIdx))?.takeIf { it.isNotEmpty() },
                                    price = getCellValueAsString(row.getCell(priceIdx))?.takeIf { it.isNotEmpty() },
                                    priceCurrency = getCellValueAsString(row.getCell(priceCurrencyIdx))?.takeIf { it.isNotEmpty() },
                                    invoiceDate = getCellValueAsString(row.getCell(invoiceDateIdx))?.takeIf { it.isNotEmpty() },
                                    inputDate = getCellValueAsString(row.getCell(inputDateIdx))?.takeIf { it.isNotEmpty() },
                                    lastUpdate = getCellValueAsString(row.getCell(lastUpdateIdx))?.takeIf { it.isNotEmpty() },
                                    pairingStatus = PairingStatus.NOT_PAIRED // Status awal default
                                )
                            )
                        } catch (e: IllegalStateException) {
                            warnings.add("Baris Excel ${currentDataRowNumber}: Dilewati karena tipe data sel tidak valid. Error: ${e.message}")
                            Log.w(TAG, "Baris Excel ${currentDataRowNumber}: Masalah saat membaca sel", e)
                        }
                        catch (e: Exception) {
                            warnings.add("Baris Excel ${currentDataRowNumber}: Error saat parsing baris. Pesan: ${e.message}")
                            Log.e(TAG, "Baris Excel ${currentDataRowNumber}: Generic error", e)
                        }
                    }
                }
                ParseResult.Success(books, warnings)
            } catch (e: org.apache.poi.poifs.filesystem.OfficeXmlFileException) {
                Log.e(TAG, "Error parsing Excel: File kemungkinan format XML lama yang tidak didukung. Pesan: ${e.message}", e)
                ParseResult.Error("Gagal memproses file Excel. Format mungkin tidak didukung atau file rusak: ${e.message}")
            } catch (e: Exception) {
                Log.e(TAG, "Error fatal saat parsing Excel: ${e.message}", e)
                ParseResult.Error("Gagal memproses file Excel: ${e.message}")
            } finally {
                // Memastikan input stream ditutup.
                try {
                    pushbackInputStream.close()
                } catch (ioe: IOException) {
                    Log.w(TAG, "Gagal menutup pushbackInputStream", ioe)
                }
            }
        }
    }
}
