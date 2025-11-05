package com.example.aplikasistockopnameperpus.util.exporter

import com.example.aplikasistockopnameperpus.data.database.BookMaster
import com.example.aplikasistockopnameperpus.data.database.StockOpnameItem
import com.example.aplikasistockopnameperpus.data.database.StockOpnameReport
import java.io.OutputStream

/**
 * Kelas tersegel (sealed class) yang merepresentasikan hasil dari operasi ekspor file.
 */
sealed class ExportResult {
    /**
     * Menandakan operasi ekspor berhasil.
     * @property filePath Path dari file yang berhasil dibuat.
     * @property itemsExported Jumlah item yang berhasil diekspor.
     */
    data class Success(val filePath: String, val itemsExported: Int) : ExportResult()

    /**
     * Menandakan terjadi error selama ekspor.
     * @property errorMessage Pesan error yang menjelaskan masalah.
     */
    data class Error(val errorMessage: String) : ExportResult()

    /** Menandakan tidak ada data yang tersedia untuk diekspor. */
    object NoDataToExport : ExportResult()
}

/**
 * Antarmuka (interface) untuk semua jenis file exporter.
 *
 * Setiap kelas yang mengimplementasikan antarmuka ini harus menyediakan logika untuk
 * mengekspor berbagai jenis data ke sebuah [OutputStream].
 */
interface FileExporter {
    /**
     * Mengekspor daftar [BookMaster] ke sebuah [OutputStream].
     *
     * @param books Daftar buku yang akan diekspor.
     * @param outputStream Stream tujuan untuk menulis file.
     * @param headers Daftar header kolom untuk file ekspor.
     * @return [ExportResult] yang menandakan sukses atau gagal.
     */
    suspend fun exportBooks(
        books: List<BookMaster>,
        outputStream: OutputStream,
        headers: List<String> = listOf("ITEMCODE", "TITLE", "RFIDTAGHEX", "EXPECTEDLOCATION", "TID", "SCANSTATUS", "LASTSEENTIMESTAMP")
    ): ExportResult

    /**
     * Mengekspor daftar [StockOpnameItem] ke sebuah [OutputStream].
     *
     * @param opnameItems Daftar item opname yang akan diekspor.
     * @param outputStream Stream tujuan untuk menulis file.
     * @param headers Daftar header kolom untuk file ekspor.
     * @return [ExportResult] yang menandakan sukses atau gagal.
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
     * Mengekspor hasil opname lengkap, termasuk detail laporan dan item-itemnya.
     *
     * @param opnameItems Daftar item opname yang akan diekspor.
     * @param report Detail laporan induk (opsional).
     * @param outputStream Stream tujuan untuk menulis file.
     * @param headers Daftar header kolom untuk file ekspor.
     * @return [ExportResult] yang menandakan sukses atau gagal.
     */
    suspend fun exportOpnameResults(
        opnameItems: List<StockOpnameItem>,
        report: StockOpnameReport?,
        outputStream: OutputStream,
        headers: List<String> = listOf(
            "REPORT_ID", "REPORT_START_TIME", "REPORT_END_TIME", "USER_NAME", "LOCATION",
            "ITEMCODE_MASTER", "TITLE_MASTER",
            "RFID_SCANNED", "TID_SCANNED", "SCAN_TIMESTAMP", "STATUS"
        )
    ): ExportResult
}
