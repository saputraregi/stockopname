package com.example.aplikasistockopnameperpus.util.parser

import com.example.aplikasistockopnameperpus.data.database.BookMaster
import com.example.aplikasistockopnameperpus.data.database.PairingStatus
import com.example.aplikasistockopnameperpus.data.database.toEPC96Hex
import com.example.aplikasistockopnameperpus.util.Constants
import android.util.Log
import com.opencsv.CSVParserBuilder
import com.opencsv.CSVReaderBuilder
import com.opencsv.exceptions.CsvValidationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets

/**
 * Implementasi [FileParser] untuk file berformat CSV (Comma-Separated Values).
 *
 * Kelas ini menggunakan library OpenCSV untuk membaca dan mem-parsing data dari file CSV.
 * Didesain untuk menangani file CSV yang diekspor dari SLiMS, dengan pemetaan header
 * yang spesifik.
 */
class CsvFileParser : FileParser {

    companion object {
        private const val TAG = "CsvFileParser"
        private const val DEFAULT_DELIMITER = ','
        private const val SEMICOLON_DELIMITER = ';'
    }

    /**
     * Mendapatkan indeks kolom berdasarkan nama kolom dari baris header.
     * @param headerTokens Array string dari baris header.
     * @param columnName Nama kolom yang dicari (tidak case-sensitive).
     * @return Indeks kolom (berbasis 0), atau -1 jika tidak ditemukan.
     */
    private fun getColumnIndex(headerTokens: Array<String>?, columnName: String): Int {
        if (headerTokens == null) return -1
        return headerTokens.indexOfFirst { it.trim().equals(columnName, ignoreCase = true) }
    }

    /**
     * Mem-parsing [InputStream] dari file CSV.
     * Metode ini secara otomatis menangani pembacaan header, pemetaan kolom, dan konversi
     * setiap baris menjadi objek [BookMaster].
     *
     * @param inputStream Stream dari file CSV.
     * @param onProgress Callback untuk melaporkan kemajuan (jumlah baris yang diproses).
     * @return [ParseResult] yang berisi daftar [BookMaster] dan peringatan, atau error jika gagal.
     */
    override suspend fun parse(inputStream: InputStream, onProgress: ((Int) -> Unit)?): ParseResult {
        return withContext(Dispatchers.IO) {
            val books = mutableListOf<BookMaster>()
            val warnings = mutableListOf<String>()
            var processedLineCount = 0

            try {
                InputStreamReader(inputStream, StandardCharsets.UTF_8).use { streamReader ->
                    val currentDelimiter = SEMICOLON_DELIMITER

                    val parser = CSVParserBuilder()
                        .withSeparator(currentDelimiter)
                        .build()

                    CSVReaderBuilder(streamReader)
                        .withCSVParser(parser)
                        .build()
                        .use { csvReader ->
                            val headerTokens: Array<String>? = try {
                                csvReader.readNext()
                            } catch (e: CsvValidationException) {
                                Log.e(TAG, "Error validasi CSV saat membaca header dengan delimiter '$currentDelimiter': ${e.message}", e)
                                return@withContext ParseResult.Error("Format CSV tidak valid pada header: ${e.message}")
                            }

                            if (headerTokens == null) {
                                warnings.add("File CSV kosong atau tidak ada baris header.")
                                return@withContext ParseResult.Success(books, warnings)
                            }
                            processedLineCount++
                            onProgress?.invoke(processedLineCount)
                            Log.d(TAG, "Header (delimiter '$currentDelimiter'): ${headerTokens.joinToString(", ")}")

                            val itemCodeIdx = getColumnIndex(headerTokens, Constants.SlimsCsvHeaders.ITEM_CODE)
                            val titleIdx = getColumnIndex(headerTokens, Constants.SlimsCsvHeaders.TITLE)

                            if (itemCodeIdx == -1 || titleIdx == -1) {
                                val missing = mutableListOf<String>()
                                if (itemCodeIdx == -1) missing.add("'${Constants.SlimsCsvHeaders.ITEM_CODE}'")
                                if (titleIdx == -1) missing.add("'${Constants.SlimsCsvHeaders.TITLE}'")
                                val errorMessage = "Header ${missing.joinToString(" dan ")} tidak ditemukan. Pastikan file CSV memiliki kolom tersebut dan delimiter yang benar ('$currentDelimiter')."
                                Log.e(TAG, "$errorMessage Header yang ditemukan: ${headerTokens.joinToString(", ")}")
                                return@withContext ParseResult.InvalidFormat(errorMessage)
                            }

                            var currentDataLineNumber = 1
                            var dataTokens: Array<String>?

                            while (true) {
                                dataTokens = try {
                                    csvReader.readNext()
                                } catch (e: CsvValidationException) {
                                    val approxFileLineNumberForLog = processedLineCount + 1
                                    warnings.add("Baris data ${currentDataLineNumber} (sekitar baris file ${approxFileLineNumberForLog}): Error validasi CSV, baris dilewati. Pesan: ${e.message}")
                                    Log.w(TAG, "Baris data ${currentDataLineNumber}: CsvValidationException - ${e.message}", e)
                                    currentDataLineNumber++
                                    processedLineCount++
                                    onProgress?.invoke(processedLineCount)
                                    continue
                                }

                                if (dataTokens == null) break

                                processedLineCount++
                                onProgress?.invoke(processedLineCount)

                                try {
                                    val itemCode = dataTokens.getOrNull(itemCodeIdx)?.trim()
                                    val title = dataTokens.getOrNull(titleIdx)?.trim()

                                    if (itemCode.isNullOrBlank()) {
                                        warnings.add("Baris ${currentDataLineNumber}: Dilewati karena '${Constants.SlimsCsvHeaders.ITEM_CODE}' kosong.")
                                        currentDataLineNumber++
                                        continue
                                    }
                                    if (title.isNullOrBlank()) {
                                        warnings.add("Baris ${currentDataLineNumber} (Item Code: $itemCode): '${Constants.SlimsCsvHeaders.TITLE}' kosong, diimpor dengan judul kosong.")
                                    }

                                    val rfidHex = itemCode.toEPC96Hex()

                                    books.add(
                                        BookMaster(
                                            itemCode = itemCode,
                                            title = title ?: "",
                                            rfidTagHex = rfidHex,
                                            tid = null,
                                            callNumber = dataTokens.getOrNull(getColumnIndex(headerTokens, Constants.SlimsCsvHeaders.CALL_NUMBER))?.trim()?.takeIf { it.isNotEmpty() && it.lowercase() != "nan" },
                                            collectionType = dataTokens.getOrNull(getColumnIndex(headerTokens, Constants.SlimsCsvHeaders.COLLECTION_TYPE_NAME))?.trim()?.takeIf { it.isNotEmpty() },
                                            inventoryCode = dataTokens.getOrNull(getColumnIndex(headerTokens, Constants.SlimsCsvHeaders.INVENTORY_CODE))?.trim()?.takeIf { it.isNotEmpty() },
                                            receivedDate = dataTokens.getOrNull(getColumnIndex(headerTokens, Constants.SlimsCsvHeaders.RECEIVED_DATE))?.trim()?.takeIf { it.isNotEmpty() },
                                            locationName = dataTokens.getOrNull(getColumnIndex(headerTokens, Constants.SlimsCsvHeaders.LOCATION_NAME))?.trim()?.takeIf { it.isNotEmpty() },
                                            orderDate = dataTokens.getOrNull(getColumnIndex(headerTokens, Constants.SlimsCsvHeaders.ORDER_DATE))?.trim()?.takeIf { it.isNotEmpty() },
                                            slimsItemStatus = dataTokens.getOrNull(getColumnIndex(headerTokens, Constants.SlimsCsvHeaders.ITEM_STATUS_NAME))?.trim()?.takeIf { it.isNotEmpty() && it.lowercase() != "nan" },
                                            siteName = dataTokens.getOrNull(getColumnIndex(headerTokens, Constants.SlimsCsvHeaders.SITE))?.trim()?.takeIf { it.isNotEmpty() && it.lowercase() != "nan" },
                                            source = dataTokens.getOrNull(getColumnIndex(headerTokens, Constants.SlimsCsvHeaders.SOURCE))?.trim()?.takeIf { it.isNotEmpty() },
                                            price = dataTokens.getOrNull(getColumnIndex(headerTokens, Constants.SlimsCsvHeaders.PRICE))?.trim()?.takeIf { it.isNotEmpty() },
                                            priceCurrency = dataTokens.getOrNull(getColumnIndex(headerTokens, Constants.SlimsCsvHeaders.PRICE_CURRENCY))?.trim()?.takeIf { it.isNotEmpty() },
                                            invoiceDate = dataTokens.getOrNull(getColumnIndex(headerTokens, Constants.SlimsCsvHeaders.INVOICE_DATE))?.trim()?.takeIf { it.isNotEmpty() },
                                            inputDate = dataTokens.getOrNull(getColumnIndex(headerTokens, Constants.SlimsCsvHeaders.INPUT_DATE))?.trim()?.takeIf { it.isNotEmpty() },
                                            lastUpdate = dataTokens.getOrNull(getColumnIndex(headerTokens, Constants.SlimsCsvHeaders.LAST_UPDATE))?.trim()?.takeIf { it.isNotEmpty() },
                                            pairingStatus = PairingStatus.NOT_PAIRED
                                        )
                                    )
                                } catch (e: IndexOutOfBoundsException) {
                                    warnings.add("Baris ${currentDataLineNumber}: Dilewati karena format kolom tidak sesuai. Isi baris: ${dataTokens.joinToString(currentDelimiter.toString())}")
                                    Log.w(TAG, "Baris ${currentDataLineNumber}: IndexOutOfBounds - ${dataTokens.joinToString(currentDelimiter.toString())}", e)
                                } catch (e: Exception) {
                                    warnings.add("Baris ${currentDataLineNumber}: Error saat parsing baris '${dataTokens.joinToString(currentDelimiter.toString())}'. Pesan: ${e.message}")
                                    Log.e(TAG, "Baris ${currentDataLineNumber}: Generic error - ${dataTokens.joinToString(currentDelimiter.toString())}", e)
                                }
                                currentDataLineNumber++
                            }
                        }
                }
                ParseResult.Success(books, warnings)
            } catch (e: CsvValidationException) {
                Log.e(TAG, "Error validasi CSV fatal: ${e.message}", e)
                ParseResult.Error("Format CSV tidak valid: ${e.message}. Pastikan file adalah CSV yang benar.")
            } catch (e: Exception) {
                Log.e(TAG, "Error fatal saat parsing CSV: ${e.message}", e)
                ParseResult.Error("Gagal memproses file CSV: ${e.message}")
            }
        }
    }
}
