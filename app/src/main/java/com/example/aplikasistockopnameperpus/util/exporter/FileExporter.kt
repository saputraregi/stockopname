/**
 * @file FileExporter.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief Mendefinisikan kontrak (interface) untuk semua jenis eksportir file.
 *
 * @description
 * Anggap file ini sebagai "Kontrak Ekspor" universal. Ia tidak melakukan ekspor
 * secara langsung, melainkan mendefinisikan standar kemampuan yang harus dimiliki
 * oleh kelas mana pun yang ingin berfungsi sebagai eksportir data (misalnya,
 * CsvFileExporter, ExcelFileExporter).
 *
 * Dengan mendefinisikan `sealed class` [ExportResult], ia juga menetapkan
 * kemungkinan hasil dari setiap operasi ekspor, membuatnya lebih aman dan
 * terprediksi untuk ditangani oleh komponen lain seperti ViewModel.
 */
package com.example.aplikasistockopnameperpus.util.exporter

import com.example.aplikasistockopnameperpus.data.database.BookMaster
import com.example.aplikasistockopnameperpus.data.database.StockOpnameItem
import com.example.aplikasistockopnameperpus.data.database.StockOpnameReport
import java.io.OutputStream

/**
 * Representasi dari hasil operasi ekspor file.
 * Ini adalah kelas tertutup (sealed class) yang memastikan semua kemungkinan hasil
 * (Success, Error, NoDataToExport) dapat ditangani secara eksplisit.
 */
sealed class ExportResult {
    /**
     * Menandakan bahwa operasi ekspor berhasil.
     * @property filePath Path dari file yang berhasil dibuat.
     * @property itemsExported Jumlah item atau baris yang berhasil diekspor.
     */
    data class Success(val filePath: String, val itemsExported: Int) : ExportResult()

    /**
     * Menandakan bahwa terjadi kesalahan selama operasi ekspor.
     * @property errorMessage Pesan yang menjelaskan kesalahan yang terjadi.
     */
    data class Error(val errorMessage: String) : ExportResult()

    /**
     * Menandakan bahwa tidak ada data yang tersedia untuk diekspor.
     */
    object NoDataToExport : ExportResult()
}

/**
 * Interface yang mendefinisikan kontrak untuk semua kelas yang berfungsi sebagai
 * eksportir file. Setiap kelas yang mengimplementasikan interface ini harus menyediakan
 * logika untuk setiap metode yang didefinisikan.
 */
interface FileExporter {
    /**
     * Mengekspor daftar data master buku ([BookMaster]) ke sebuah output stream.
     *
     * @param books Daftar buku yang akan diekspor.
     * @param outputStream Stream tujuan untuk menulis data file.
     * @param headers Daftar String yang akan digunakan sebagai header kolom.
     * @return [ExportResult] yang mengindikasikan hasil dari operasi ekspor.
     */
    suspend fun exportBooks(
        books: List<BookMaster>,
        outputStream: OutputStream,
        headers: List<String> = listOf("ITEMCODE", "TITLE", "RFIDTAGHEX", "EXPECTEDLOCATION", "TID", "SCANSTATUS", "LASTSEENTIMESTAMP")
    ): ExportResult

    /**
     * Mengekspor daftar detail item dari sebuah sesi opname ([StockOpnameItem]).
     *
     * @param opnameItems Daftar item opname yang akan diekspor.
     * @param outputStream Stream tujuan untuk menulis data file.
     * @param headers Daftar String yang akan digunakan sebagai header kolom.
     * @return [ExportResult] yang mengindikasikan hasil dari operasi ekspor.
     */
    suspend fun exportOpnameItems(
        opnameItems: List<StockOpnameItem>,
        outputStream: OutputStream,
        headers: List<String> = listOf(
            "REPORT_ID", "RFID_SCANNED", "TID_SCANNED",
            "ITEMCODE_MASTER", "TITLE_MASTER",
            "SCAN_TIMESTAMP", "STATUS"
        )
    ): ExportResult

    /**
     * Mengekspor hasil lengkap dari sebuah sesi opname, menggabungkan data ringkasan
     * ([StockOpnameReport]) dengan detail setiap itemnya ([StockOpnameItem]).
     *
     * @param opnameItems Daftar detail item dari laporan opname.
     * @param report Objek ringkasan laporan opname, bisa null.
     * @param outputStream Stream tujuan untuk menulis data file.
     * @param headers Daftar String yang akan digunakan sebagai header kolom.
     * @return [ExportResult] yang mengindikasikan hasil dari operasi ekspor.
     */
    suspend fun exportOpnameResults(
        opnameItems: List<StockOpnameItem>,
        report: StockOpnameReport?,
        outputStream: OutputStream,
        headers: List<String> = listOf(
            "REPORT_ID", "REPORT_START_TIME", "REPORT_END_TIME", "USER_NAME", "LOCATION",
            "ITEMCODE_MASTER", "TITLE_MASTER", /* "RFID_MASTER", */
            "RFID_SCANNED", "TID_SCANNED", "SCAN_TIMESTAMP", "STATUS"
        )
    ): ExportResult
}
