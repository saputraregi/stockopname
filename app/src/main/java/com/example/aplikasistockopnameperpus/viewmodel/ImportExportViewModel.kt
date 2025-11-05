package com.example.aplikasistockopnameperpus.viewmodel

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.example.aplikasistockopnameperpus.data.database.AppDatabase
import com.example.aplikasistockopnameperpus.data.repository.BookRepository
import com.example.aplikasistockopnameperpus.util.parser.CsvFileParser
import com.example.aplikasistockopnameperpus.util.parser.ExcelFileParser
import com.example.aplikasistockopnameperpus.util.parser.TxtFileParser
import com.example.aplikasistockopnameperpus.util.parser.FileParser
import com.example.aplikasistockopnameperpus.util.parser.ParseResult
import com.example.aplikasistockopnameperpus.util.exporter.CsvFileExporter
import com.example.aplikasistockopnameperpus.util.exporter.ExcelFileExporter
import com.example.aplikasistockopnameperpus.util.exporter.TxtFileExporter
import com.example.aplikasistockopnameperpus.util.FileType
import com.example.aplikasistockopnameperpus.util.StorageHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Kelas tersegel yang merepresentasikan status dari operasi impor atau ekspor.
 */
sealed class ImportExportStatus {
    /** Menandakan operasi sedang berjalan (loading). */
    object Loading : ImportExportStatus()
    /** Menandakan progres operasi, seperti persentase selesai. */
    data class Progress(val percentage: Int, val processedItems: Int, val totalItems: Int) : ImportExportStatus()
    /** Menandakan operasi berhasil, bisa disertai dengan peringatan. */
    data class Success(val message: String, val warnings: List<String>? = null) : ImportExportStatus()
    /** Menandakan operasi gagal dengan pesan error. */
    data class Error(val errorMessage: String) : ImportExportStatus()
}

/**
 * ViewModel untuk [ImportExportActivity].
 *
 * Mengelola seluruh logika bisnis untuk mengimpor data master buku dari file
 * dan mengekspor data master atau hasil opname ke dalam file.
 */
class ImportExportViewModel(application: Application) : AndroidViewModel(application) {

    private val bookRepository: BookRepository
    private val csvFileParser: FileParser = CsvFileParser()
    private val excelFileParser: FileParser = ExcelFileParser()
    private val txtFileParser: FileParser = TxtFileParser()

    private val csvExporter = CsvFileExporter()
    private val excelExporter = ExcelFileExporter()
    private val txtExporter = TxtFileExporter()

    init {
        val database = AppDatabase.getDatabase(application)
        bookRepository = BookRepository(
            database.bookMasterDao(),
            database.stockOpnameReportDao(),
            database.stockOpnameItemDao()
        )
    }

    private var _selectedImportFileUri = MutableLiveData<Uri?>()
    val selectedImportFileUri: LiveData<Uri?> get() = _selectedImportFileUri

    private val _importStatus = MutableLiveData<ImportExportStatus?>()
    val importStatus: LiveData<ImportExportStatus?> get() = _importStatus

    private val _exportStatus = MutableLiveData<ImportExportStatus?>()
    val exportStatus: LiveData<ImportExportStatus?> get() = _exportStatus

    /**
     * Mengatur URI dari file yang dipilih untuk diimpor.
     * @param uri URI dari file yang dipilih, atau null untuk membersihkannya.
     */
    fun setSelectedFileForImport(uri: Uri?) {
        _selectedImportFileUri.value = uri
        if (uri == null) {
            _importStatus.value = null
        }
    }

    /** Membersihkan URI file impor yang dipilih dan mereset status impor. */
    fun clearSelectedFileForImport() {
        setSelectedFileForImport(null)
    }

    /** Membersihkan status ekspor setelah ditampilkan di UI. */
    fun clearExportStatus() {
        _exportStatus.value = null
    }

    /**
     * Memulai proses impor data master buku dari file yang telah dipilih.
     * Proses ini meliputi penentuan tipe file, parsing, dan penyimpanan ke database.
     */
    fun startImportMasterData() {
        val uri = _selectedImportFileUri.value ?: run {
            _importStatus.value = ImportExportStatus.Error("Tidak ada file dipilih untuk import.")
            return
        }

        _importStatus.value = ImportExportStatus.Loading
        viewModelScope.launch {
            try {
                val fileType = determineFileTypeFromUri(uri)
                if (fileType == null) {
                    _importStatus.postValue(ImportExportStatus.Error("Tipe file tidak didukung atau tidak dikenali."))
                    return@launch
                }

                val parser: FileParser = when (fileType) {
                    FileType.CSV -> csvFileParser
                    FileType.EXCEL_XLSX, FileType.EXCEL_XLS -> excelFileParser
                    FileType.TXT -> txtFileParser
                }

                StorageHelper.getInputStreamFromUri(getApplication(), uri)?.use { inputStream ->
                    val parseResult: ParseResult = parser.parse(inputStream)

                    when (parseResult) {
                        is ParseResult.Success -> {
                            val booksToImport = parseResult.books
                            if (booksToImport.isNotEmpty()) {
                                // Proses import ke database
                                var importedCount = 0
                                val importErrors = mutableListOf<String>()
                                _importStatus.postValue(ImportExportStatus.Progress(0, 0, booksToImport.size))

                                booksToImport.forEachIndexed { index, book ->
                                    try {
                                        withContext(Dispatchers.IO) { bookRepository.insertOrUpdateBookMaster(book) }
                                        importedCount++
                                    } catch (e: Exception) {
                                        importErrors.add("Gagal import buku ${book.itemCode}: ${e.message}")
                                    }
                                    val progressPercentage = (((index + 1).toFloat() / booksToImport.size) * 100).toInt()
                                    _importStatus.postValue(ImportExportStatus.Progress(progressPercentage, index + 1, booksToImport.size))
                                }

                                val finalWarnings = parseResult.warnings + importErrors
                                val successMessage = "$importedCount dari ${booksToImport.size} buku berhasil diimpor."
                                _importStatus.postValue(ImportExportStatus.Success(successMessage, finalWarnings.ifEmpty { null }))
                            } else {
                                _importStatus.postValue(ImportExportStatus.Error("Tidak ada data buku yang valid ditemukan dalam file."))
                            }
                        }
                        is ParseResult.Error -> {
                            _importStatus.postValue(ImportExportStatus.Error("Import gagal saat parsing: ${parseResult.errorMessage}"))
                        }
                        is ParseResult.InvalidFormat -> {
                            _importStatus.postValue(ImportExportStatus.Error("Import gagal: Format file tidak sesuai. ${parseResult.message}"))
                        }
                    }
                } ?: _importStatus.postValue(ImportExportStatus.Error("Gagal membuka file untuk import."))
            } catch (e: Exception) {
                _importStatus.postValue(ImportExportStatus.Error("Import gagal: ${e.message ?: "Terjadi kesalahan tidak diketahui"}"))
                Log.e("ImportVM", "Import Exception", e)
            }
        }
    }

    /**
     * Memulai proses ekspor semua data master buku ke file.
     * @param outputUri URI tujuan untuk file ekspor.
     * @param fileType Tipe file (CSV, XLSX, dll.) yang akan dibuat.
     */
    fun startExportMasterData(outputUri: Uri, fileType: FileType) {
        // ... (Implementasi ekspor data master)
    }

    /**
     * Memulai proses ekspor hasil dari laporan stock opname terakhir ke file.
     * @param outputUri URI tujuan untuk file ekspor.
     * @param fileType Tipe file yang akan dibuat.
     */
    fun startExportOpnameResult(outputUri: Uri, fileType: FileType) {
        // ... (Implementasi ekspor hasil opname)
    }

    /**
     * Menentukan [FileType] dari sebuah [Uri] berdasarkan ekstensi atau MIME type.
     * @param uri URI dari file yang akan diperiksa.
     * @return [FileType] yang terdeteksi, atau `null` jika tidak dikenali.
     */
    private suspend fun determineFileTypeFromUri(uri: Uri): FileType? {
        // ... (Implementasi penentuan tipe file)
        return null // Placeholder
    }
}
