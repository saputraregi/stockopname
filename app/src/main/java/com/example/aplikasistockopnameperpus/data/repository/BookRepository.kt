/**
 * @file BookRepository.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief Bertindak sebagai perantara antara sumber data (database) dan ViewModel.
 *
 * @description
 * Anggap file ini sebagai "Manajer Data Utama" atau "Satu Pintu" untuk semua kebutuhan data
 * di dalam aplikasi. Repository ini menyembunyikan kerumitan dari mana data berasal (dalam
 * hal ini, dari berbagai DAO di database Room). ViewModel tidak perlu tahu tentang Dao, ia
 * cukup meminta data yang dibutuhkan ke Repository ini.
 *
 * Pola ini membuat arsitektur aplikasi lebih bersih, lebih mudah diuji, dan lebih fleksibel.
 * Jika suatu saat sumber data berubah (misalnya, ditambah dari internet/API), perubahan
 * hanya perlu dilakukan di sini tanpa memengaruhi ViewModel.
 */
package com.example.aplikasistockopnameperpus.data.repository

import androidx.room.Transaction
import com.example.aplikasistockopnameperpus.data.database.BookMaster
import com.example.aplikasistockopnameperpus.data.database.BookMasterDao
import com.example.aplikasistockopnameperpus.data.database.OpnameStatus
import com.example.aplikasistockopnameperpus.data.database.PairingStatus
import com.example.aplikasistockopnameperpus.data.database.StockOpnameItem
import com.example.aplikasistockopnameperpus.data.database.StockOpnameItemDao
import com.example.aplikasistockopnameperpus.data.database.StockOpnameReport
import com.example.aplikasistockopnameperpus.data.database.StockOpnameReportDao
import com.example.aplikasistockopnameperpus.model.FilterCriteria
import com.example.aplikasistockopnameperpus.model.ScanMethod
import com.example.aplikasistockopnameperpus.data.model.ReportItemData
import com.example.aplikasistockopnameperpus.viewmodel.ReportFilterCriteria
import com.example.aplikasistockopnameperpus.viewmodel.ReportSortOrder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/**
 * Kelas yang mengelola semua sumber data untuk aplikasi.
 * Ia menyediakan metode-metode bersih untuk ViewModel untuk berinteraksi dengan data,
 * baik itu mengambil, menyimpan, atau memperbarui.
 *
 * @param bookMasterDao DAO untuk mengakses data master buku.
 * @param stockOpnameReportDao DAO untuk mengakses data ringkasan laporan.
 * @param stockOpnameItemDao DAO untuk mengakses data rincian item dalam laporan.
 */
class BookRepository(
    private val bookMasterDao: BookMasterDao,
    private val stockOpnameReportDao: StockOpnameReportDao,
    private val stockOpnameItemDao: StockOpnameItemDao
) {

    // --- BookMaster Operations ---

    /** Mengambil semua data master buku sebagai Flow, yang akan update otomatis di UI. */
    fun getAllBookMastersFlow(): Flow<List<BookMaster>> = bookMasterDao.getAllBooksFlow()

    /**
     * Mengambil data rincian laporan yang sudah digabung dengan detail buku, berdasarkan
     * kriteria filter yang dinamis.
     * @param reportId ID dari laporan yang ingin dilihat.
     * @param criteria Objek yang berisi semua kriteria filter.
     * @return Flow yang berisi daftar [ReportItemData] yang sudah difilter.
     */
    fun getFilteredReportDataWithDetailsFlow(reportId: Long, criteria: FilterCriteria): Flow<List<ReportItemData>> {
        val statusQueryString: String? = criteria.opnameStatus?.name
        return stockOpnameItemDao.getFilteredReportDataWithDetailsFlow(
            reportId = reportId,
            statusQuery = statusQueryString,
            titleQuery = criteria.titleQuery,
            itemCodeQuery = criteria.itemCodeQuery,
            locationQuery = criteria.locationQuery,
            epcQuery = criteria.epcQuery,
            isNewOrUnexpectedFilter = criteria.isNewOrUnexpected,
            scanStartDateMillis = criteria.scanStartDateMillis,
            scanEndDateMillis = criteria.scanEndDateMillis
        )
    }

    /** Mengambil semua data master buku sebagai List (pengambilan satu kali). */
    suspend fun getAllBookMastersList(): List<BookMaster> {
        return withContext(Dispatchers.IO) {
            bookMasterDao.getAllBooksList()
        }
    }

    /**
     * Mengambil daftar buku berdasarkan daftar ID yang diberikan.
     * @param ids Daftar ID buku yang ingin diambil.
     * @return Daftar [BookMaster].
     */
    suspend fun getBooksByIdsList(ids: List<Long>): List<BookMaster> {
        if (ids.isEmpty()) return emptyList()
        return withContext(Dispatchers.IO) {
            bookMasterDao.getBooksByIdsList(ids)
        }
    }

    /**
     * Mengambil daftar laporan yang sudah difilter dan diurutkan.
     * @param filter Kriteria filter (rentang tanggal, nama).
     * @param sort Kriteria pengurutan.
     * @return Flow yang berisi daftar [StockOpnameReport] yang cocok.
     */
    fun getFilteredAndSortedStockOpnameReportsFlow(filter: ReportFilterCriteria?, sort: ReportSortOrder): Flow<List<StockOpnameReport>> {
        val startDateMillis = filter?.startDate?.time
        val endDateMillis = filter?.endDate?.time
        val nameQuery = filter?.nameQuery?.takeIf { it.isNotBlank() }
        return stockOpnameReportDao.getFilteredAndSortedReports(startDateMillis, endDateMillis, nameQuery, sort.name)
    }

    /** Mencari buku berdasarkan tag RFID (EPC). */
    suspend fun getBookByRfidTag(rfidTag: String): BookMaster? {
        return withContext(Dispatchers.IO) {
            bookMasterDao.getBookByRfidTag(rfidTag)
        }
    }

    /** Mencari buku berdasarkan kode item (dari SLiMS). */
    suspend fun getBookByItemCode(itemCode: String): BookMaster? {
        return withContext(Dispatchers.IO) {
            bookMasterDao.getBookByItemCode(itemCode)
        }
    }

    /** Memasukkan atau memperbarui satu buku di database. */
    suspend fun insertOrUpdateBookMaster(bookMaster: BookMaster): Long {
        return withContext(Dispatchers.IO) {
            // 1. Cek apakah buku dengan itemCode tersebut sudah ada di database
            val existingBook = bookMasterDao.getBookByItemCode(bookMaster.itemCode)

            if (existingBook != null) {
                // 2. Jika ADA, buat objek baru yang menggabungkan data
                // Ambil info dasar dari Excel (bookMaster), tapi ambil info RFID dari database (existingBook)
                val updatedBook = existingBook.copy(
                    title = bookMaster.title,           // Update judul jika di Excel berubah
                    locationName = bookMaster.locationName, // Update lokasi rak jika di Excel berubah
                    // TETAPKAN data di bawah ini dari database agar tidak hilang:
                    rfidTagHex = existingBook.rfidTagHex,
                    tid = existingBook.tid,
                    pairingStatus = existingBook.pairingStatus,
                    pairingTimestamp = existingBook.pairingTimestamp,
                    opnameStatus = existingBook.opnameStatus,
                    lastSeenTimestamp = existingBook.lastSeenTimestamp,
                    actualScannedLocation = existingBook.actualScannedLocation
                )

                // 3. Lakukan update
                bookMasterDao.updateBook(updatedBook)
                existingBook.id // Kembalikan ID yang sudah ada
            } else {
                // 4. Jika benar-benar buku BARU, baru masukkan sebagai data baru
                bookMasterDao.insertBook(bookMaster)
            }
        }
    }


    /** Memasukkan sekumpulan buku ke database (misalnya saat import). */
    suspend fun insertAllBookMasters(books: List<BookMaster>) {
        withContext(Dispatchers.IO) {
            bookMasterDao.insertAll(books)
        }
    }

    /**
     * Memperbarui detail pairing (TID, status, waktu) untuk sebuah buku.
     * @param itemCode Kode item buku yang akan diperbarui.
     * @param newTid TID baru dari tag.
     * @param newPairingStatus Status pairing baru.
     * @param pairingTimestamp Waktu pairing.
     */
    suspend fun updatePairingDetailsForBook(
        itemCode: String,
        newTid: String?,
        newPairingStatus: PairingStatus,
        pairingTimestamp: Long?
    ) {
        withContext(Dispatchers.IO) {
            bookMasterDao.updatePairingDetailsByItemCode(
                itemCode = itemCode,
                newTid = newTid,
                newPairingStatus = newPairingStatus,
                pairingTimestamp = pairingTimestamp
            )
        }
    }

    /**
     * Memperbarui semua detail RFID (EPC, TID, status, waktu) untuk sebuah buku.
     * Berguna saat proses penulisan EPC baru ke tag.
     * @param itemCode Kode item buku yang akan diperbarui.
     * @param newRfidTagHex EPC heksadesimal baru.
     * @param newTid TID baru dari tag.
     * @param newPairingStatus Status pairing baru.
     * @param pairingTimestamp Waktu pairing.
     */
    suspend fun updateFullRfidDetailsForBook(
        itemCode: String,
        newRfidTagHex: String?,
        newTid: String?,
        newPairingStatus: PairingStatus,
        pairingTimestamp: Long?
    ) {
        withContext(Dispatchers.IO) {
            bookMasterDao.updateFullRfidDetailsByItemCode(
                itemCode = itemCode,
                newRfidTagHex = newRfidTagHex,
                newTid = newTid,
                newPairingStatus = newPairingStatus,
                pairingTimestamp = pairingTimestamp
            )
        }
    }

    /** Memperbarui status opname untuk sekumpulan buku berdasarkan ID mereka. */
    suspend fun updateOpnameStatusForBookIds(
        bookIds: List<Long>,
        newStatus: OpnameStatus,
        timestamp: Long?,
        actualLocation: String?
    ) {
        withContext(Dispatchers.IO) {
            bookMasterDao.updateOpnameStatusForBookIds(bookIds, newStatus, timestamp, actualLocation)
        }
    }

    /** Memperbarui status opname sebuah buku berdasarkan tag RFID-nya. */
    suspend fun updateBookOpnameStatusByRfid(
        rfidTag: String,
        status: OpnameStatus?,
        timestamp: Long?,
        actualLocation: String?
    ) {
        withContext(Dispatchers.IO) {
            bookMasterDao.updateBookOpnameStatusByRfid(rfidTag, status, timestamp, actualLocation)
        }
    }

    /** Memperbarui status opname sebuah buku berdasarkan kode itemnya. */
    suspend fun updateBookOpnameStatusByItemCode(
        itemCode: String,
        status: OpnameStatus?,
        timestamp: Long?,
        actualLocation: String?
    ) {
        withContext(Dispatchers.IO) {
            bookMasterDao.updateBookOpnameStatusByItemCode(itemCode, status, timestamp, actualLocation)
        }
    }

    /**
     * Mengambil daftar buku yang sudah difilter berdasarkan kriteria yang diberikan oleh UI.
     * @param criteria Objek yang berisi semua kriteria filter.
     * @return Flow yang berisi daftar [BookMaster] yang sudah difilter.
     */
    fun getBooksByFilterCriteria(criteria: FilterCriteria): Flow<List<BookMaster>> {
        return bookMasterDao.getFilteredBooks(
            statusFilter = criteria.opnameStatus,
            titleQuery = criteria.titleQuery,
            itemCodeQuery = criteria.itemCodeQuery,
            locationQuery = criteria.locationQuery,
            epcQuery = criteria.epcQuery,
            isNewOrUnexpectedFilter = criteria.isNewOrUnexpected
        )
    }

    /**
     * Mengambil daftar item rincian laporan yang sudah difilter.
     * @param reportId ID dari laporan yang ingin dilihat rinciannya.
     * @param criteria Objek yang berisi semua kriteria filter.
     * @return Flow yang berisi daftar [StockOpnameItem] yang sudah difilter.
     */
    fun getFilteredReportItemsFlow(reportId: Long, criteria: FilterCriteria): Flow<List<StockOpnameItem>> {
        val statusQueryString: String? = criteria.opnameStatus?.name
        return stockOpnameItemDao.getFilteredReportItemsFlow(
            reportId = reportId,
            statusQuery = statusQueryString,
            titleQuery = criteria.titleQuery,
            itemCodeQuery = criteria.itemCodeQuery,
            locationQuery = criteria.locationQuery,
            epcQuery = criteria.epcQuery,
            isNewOrUnexpectedFilter = criteria.isNewOrUnexpected
        )
    }

    /** Mencari buku berdasarkan EPC-nya (alternatif dari getBookByRfidTag). */
    suspend fun findBookByEpc(epc: String): BookMaster? {
        return bookMasterDao.getBookByEpc(epc)
    }

    /** Menghitung jumlah total buku yang ada di data master. */
    suspend fun getTotalBookCountInMaster(): Int {
        return withContext(Dispatchers.IO) {
            bookMasterDao.getTotalBookCount()
        }
    }

    /**
     * Mencari item yang ditandai sebagai "baru/tidak terduga" berdasarkan EPC atau Barcode.
     * @param identifier EPC atau kode item yang akan dicari.
     * @param method Metode pemindaian (UHF atau BARCODE).
     * @return [BookMaster] jika ditemukan, atau `null`.
     */
    suspend fun findNewOrUnexpectedItemByIdentifier(identifier: String, method: ScanMethod): BookMaster? {
        return withContext(Dispatchers.IO) {
            when (method) {
                ScanMethod.UHF -> bookMasterDao.findNewOrUnexpectedByEpc(identifier)
                ScanMethod.BARCODE -> bookMasterDao.findNewOrUnexpectedByItemCode(identifier)
            }
        }
    }

    /**
     * Mereset status semua buku untuk memulai sesi opname baru.
     * Ini adalah operasi transaksional untuk memastikan konsistensi.
     */
    @Transaction
    suspend fun resetAllBookOpnameStatusesAndClearSessionData() {
        withContext(Dispatchers.IO) {
            bookMasterDao.resetAllBookOpnameStatusForNewSession(OpnameStatus.NOT_SCANNED, false)
        }
    }

    /** Mengambil semua buku yang belum memiliki tag RFID. */
    fun getUntaggedBooksFlow(): Flow<List<BookMaster>> {
        return bookMasterDao.getUntaggedBooksFlow()
    }

    /** Mengambil semua buku dengan status pairing tertentu (sebagai Flow). */
    fun getBooksByPairingStatusFlow(status: PairingStatus): Flow<List<BookMaster>> {
        return bookMasterDao.getBooksByPairingStatusFlow(status)
    }

    /** Mengambil semua buku dengan status pairing tertentu (sebagai List). */
    suspend fun getBooksByPairingStatusList(status: PairingStatus): List<BookMaster> {
        return withContext(Dispatchers.IO) {
            bookMasterDao.getBooksByPairingStatusList(status)
        }
    }

    /** Menghapus semua buku dari data master. Operasi ini tidak dapat diurungkan. */
    suspend fun clearAllBookMasters() {
        withContext(Dispatchers.IO) {
            bookMasterDao.clearAllBooks()
        }
    }

    /** Memperbarui satu record buku. */
    suspend fun updateBookMaster(bookMaster: BookMaster): Int {
        return withContext(Dispatchers.IO) {
            bookMasterDao.updateBook(bookMaster)
        }
    }

    /** Menghapus satu record buku. */
    suspend fun deleteBookMaster(bookMaster: BookMaster): Int {
        return withContext(Dispatchers.IO) {
            bookMasterDao.deleteBook(bookMaster)
        }
    }

    // --- StockOpnameReport Operations ---

    /** Mengambil semua ringkasan laporan sebagai Flow. */
    fun getAllStockOpnameReportsFlow(): Flow<List<StockOpnameReport>> = stockOpnameReportDao.getAllReportsFlow()

    /** Mengambil satu ringkasan laporan berdasarkan ID-nya. */
    suspend fun getReportById(reportId: Long): StockOpnameReport? {
        return withContext(Dispatchers.IO) {
            stockOpnameReportDao.getReportById(reportId)
        }
    }

    /**
     * Menyimpan satu sesi opname lengkap (ringkasan laporan dan semua itemnya)
     * dalam satu transaksi yang aman.
     * @param report Objek ringkasan laporan.
     * @param items Daftar semua item yang tercatat dalam sesi tersebut.
     * @return ID dari laporan baru yang berhasil dibuat.
     */
    @Transaction
    suspend fun insertStockOpnameReportWithItems(report: StockOpnameReport, items: List<StockOpnameItem>): Long {
        return withContext(Dispatchers.IO) {
            val newReportId = stockOpnameReportDao.insertReport(report)
            if (newReportId > 0) {
                val itemsWithReportId = items.map { item ->
                    item.copy(reportId = newReportId)
                }
                stockOpnameItemDao.insertAllItems(itemsWithReportId)
            }
            newReportId
        }
    }

    /** Mengambil laporan terakhir yang dibuat. */
    suspend fun getLatestReport(): StockOpnameReport? {
        return withContext(Dispatchers.IO) {
            stockOpnameReportDao.getLatestReport()
        }
    }

    /** Memasukkan satu ringkasan laporan baru. */
    suspend fun insertReport(report: StockOpnameReport): Long {
        return withContext(Dispatchers.IO) {
            stockOpnameReportDao.insertReport(report)
        }
    }

    /** Memperbarui satu ringkasan laporan. */
    suspend fun updateReport(report: StockOpnameReport) {
        withContext(Dispatchers.IO) {
            stockOpnameReportDao.updateReport(report)
        }
    }

    // --- StockOpnameItem Operations ---

    /** Mengambil semua item rincian untuk sebuah laporan sebagai Flow. */
    fun getItemsForReportFlow(reportId: Long): Flow<List<StockOpnameItem>> =
        stockOpnameItemDao.getItemsForReportFlow(reportId)

    /** Mengambil semua item rincian untuk sebuah laporan sebagai List. */
    suspend fun getItemsForReportList(reportId: Long): List<StockOpnameItem> {
        return withContext(Dispatchers.IO) {
            stockOpnameItemDao.getItemsForReportList(reportId)
        }
    }

    /** Memasukkan sekumpulan item rincian laporan. */
    suspend fun insertAllStockOpnameItems(items: List<StockOpnameItem>) {
        withContext(Dispatchers.IO) {
            stockOpnameItemDao.insertAllItems(items)
        }
    }

    /** Memasukkan atau memperbarui satu item rincian laporan. */
    suspend fun insertOrUpdateStockOpnameItem(item: StockOpnameItem) {
        withContext(Dispatchers.IO) {
            stockOpnameItemDao.insertOrUpdateItem(item)
        }
    }
}
