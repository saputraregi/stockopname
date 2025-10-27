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
import com.example.aplikasistockopnameperpus.model.FilterCriteria // PASTIKAN IMPORT INI ADA
import com.example.aplikasistockopnameperpus.model.ScanMethod // Jika Anda memiliki fungsi findNewOrUnexpectedItemByIdentifier
import com.example.aplikasistockopnameperpus.data.model.ReportItemData // Import DTO Anda
import com.example.aplikasistockopnameperpus.viewmodel.ReportFilterCriteria
import com.example.aplikasistockopnameperpus.viewmodel.ReportSortOrder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/**
 * Repository untuk mengelola data buku dan operasi terkait stock opname.
 *
 * Kelas ini berfungsi sebagai perantara antara ViewModel dan sumber data (DAO).
 * Ini menyediakan metode untuk mengakses dan memanipulasi data buku, laporan, dan item opname,
 * serta memastikan bahwa operasi database dijalankan di thread yang benar.
 *
 * @property bookMasterDao DAO untuk [BookMaster].
 * @property stockOpnameReportDao DAO untuk [StockOpnameReport].
 * @property stockOpnameItemDao DAO untuk [StockOpnameItem].
 */
class BookRepository(
    private val bookMasterDao: BookMasterDao,
    private val stockOpnameReportDao: StockOpnameReportDao,
    private val stockOpnameItemDao: StockOpnameItemDao
) {

    // --- BookMaster Operations ---

    /** Mendapatkan semua buku master sebagai [Flow]. */
    fun getAllBookMastersFlow(): Flow<List<BookMaster>> = bookMasterDao.getAllBooksFlow()

    /**
     * Mendapatkan data laporan yang difilter, digabungkan dengan detail buku master, sebagai [Flow].
     * @param reportId ID laporan.
     * @param criteria Kriteria filter.
     * @return [Flow] yang berisi daftar [ReportItemData].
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

    /** Mendapatkan semua buku master sebagai [List] secara suspend. */
    suspend fun getAllBookMastersList(): List<BookMaster> {
        return withContext(Dispatchers.IO) {
            bookMasterDao.getAllBooksList()
        }
    }

    /**
     * Mendapatkan daftar buku berdasarkan daftar ID.
     * @param ids Daftar ID buku.
     * @return Daftar [BookMaster] yang cocok.
     */
    suspend fun getBooksByIdsList(ids: List<Long>): List<BookMaster> {
        if (ids.isEmpty()) return emptyList()
        return withContext(Dispatchers.IO) {
            bookMasterDao.getBooksByIdsList(ids)
        }
    }

    /**
     * Mendapatkan laporan yang difilter dan diurutkan sebagai [Flow].
     * @param filter Kriteria filter.
     * @param sort Urutan pengurutan.
     * @return [Flow] yang berisi daftar [StockOpnameReport].
     */
    fun getFilteredAndSortedStockOpnameReportsFlow(filter: ReportFilterCriteria?, sort: ReportSortOrder): Flow<List<StockOpnameReport>> {
        val startDateMillis = filter?.startDate?.time
        val endDateMillis = filter?.endDate?.time
        val nameQuery = filter?.nameQuery?.takeIf { it.isNotBlank() }
        return stockOpnameReportDao.getFilteredAndSortedReports(startDateMillis, endDateMillis, nameQuery, sort.name)
    }

    /**
     * Mendapatkan buku berdasarkan tag RFID.
     * @param rfidTag EPC dari tag RFID.
     * @return [BookMaster] jika ditemukan, atau null.
     */
    suspend fun getBookByRfidTag(rfidTag: String): BookMaster? {
        return withContext(Dispatchers.IO) {
            bookMasterDao.getBookByRfidTag(rfidTag)
        }
    }

    /**
     * Mendapatkan buku berdasarkan kode item.
     * @param itemCode Kode item buku.
     * @return [BookMaster] jika ditemukan, atau null.
     */
    suspend fun getBookByItemCode(itemCode: String): BookMaster? {
        return withContext(Dispatchers.IO) {
            bookMasterDao.getBookByItemCode(itemCode)
        }
    }

    /**
     * Menyisipkan atau memperbarui buku master.
     * @param bookMaster Buku yang akan disisipkan atau diperbarui.
     * @return ID baris dari item yang disisipkan.
     */
    suspend fun insertOrUpdateBookMaster(bookMaster: BookMaster): Long {
        return withContext(Dispatchers.IO) {
            bookMasterDao.insertOrUpdateBook(bookMaster)
        }
    }

    /**
     * Menyisipkan daftar buku master.
     * @param books Daftar buku yang akan disisipkan.
     */
    suspend fun insertAllBookMasters(books: List<BookMaster>) {
        withContext(Dispatchers.IO) {
            bookMasterDao.insertAll(books)
        }
    }

    /**
     * Memperbarui detail pairing untuk sebuah buku.
     * @param itemCode Kode item buku.
     * @param newTid TID baru.
     * @param newPairingStatus Status pairing baru.
     * @param pairingTimestamp Timestamp pairing.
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
     * Memperbarui detail RFID lengkap untuk sebuah buku.
     * @param itemCode Kode item buku.
     * @param newRfidTagHex EPC baru.
     * @param newTid TID baru.
     * @param newPairingStatus Status pairing baru.
     * @param pairingTimestamp Timestamp pairing.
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

    /**
     * Memperbarui status opname untuk daftar ID buku.
     * @param bookIds Daftar ID buku.
     * @param newStatus Status opname baru.
     * @param timestamp Timestamp pemindaian.
     * @param actualLocation Lokasi pemindaian aktual.
     */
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

    /**
     * Memperbarui status opname buku berdasarkan tag RFID.
     * @param rfidTag EPC tag RFID.
     * @param status Status opname baru.
     * @param timestamp Timestamp pemindaian.
     * @param actualLocation Lokasi pemindaian aktual.
     */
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

    /**
     * Memperbarui status opname buku berdasarkan kode item.
     * @param itemCode Kode item buku.
     * @param status Status opname baru.
     * @param timestamp Timestamp pemindaian.
     * @param actualLocation Lokasi pemindaian aktual.
     */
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
     * Mendapatkan buku berdasarkan kriteria filter.
     * @param criteria Kriteria filter.
     * @return [Flow] yang berisi daftar [BookMaster] yang cocok.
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
     * Mendapatkan item laporan yang difilter sebagai [Flow].
     * @param reportId ID laporan.
     * @param criteria Kriteria filter.
     * @return [Flow] yang berisi daftar [StockOpnameItem] yang cocok.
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

    /**
     * Mencari buku berdasarkan EPC.
     * @param epc EPC yang dicari.
     * @return [BookMaster] jika ditemukan, atau null.
     */
    suspend fun findBookByEpc(epc: String): BookMaster? {
        return bookMasterDao.getBookByEpc(epc)
    }

    /**
     * Menghitung jumlah total buku di master data.
     * @return Jumlah total buku.
     */
    suspend fun getTotalBookCountInMaster(): Int {
        return withContext(Dispatchers.IO) {
            bookMasterDao.getTotalBookCount()
        }
    }

    /**
     * Mencari item baru/tak terduga berdasarkan identifier (EPC atau Barcode).
     * @param identifier EPC atau kode item.
     * @param method Metode pemindaian (UHF atau BARCODE).
     * @return [BookMaster] jika ditemukan, atau null.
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
     * Mereset status opname semua buku dan membersihkan data sesi.
     */
    @Transaction
    suspend fun resetAllBookOpnameStatusesAndClearSessionData() {
        withContext(Dispatchers.IO) {
            bookMasterDao.resetAllBookOpnameStatusForNewSession(OpnameStatus.NOT_SCANNED, false)
        }
    }

    /** Mendapatkan buku yang belum di-tag sebagai [Flow]. */
    fun getUntaggedBooksFlow(): Flow<List<BookMaster>> {
        return bookMasterDao.getUntaggedBooksFlow()
    }

    /** Mendapatkan buku berdasarkan status pairing sebagai [Flow]. */
    fun getBooksByPairingStatusFlow(status: PairingStatus): Flow<List<BookMaster>> {
        return bookMasterDao.getBooksByPairingStatusFlow(status)
    }

    /** Mendapatkan buku berdasarkan status pairing sebagai [List]. */
    suspend fun getBooksByPairingStatusList(status: PairingStatus): List<BookMaster> {
        return withContext(Dispatchers.IO) {
            bookMasterDao.getBooksByPairingStatusList(status)
        }
    }

    /** Menghapus semua buku master. */
    suspend fun clearAllBookMasters() {
        withContext(Dispatchers.IO) {
            bookMasterDao.clearAllBooks()
        }
    }

    /**
     * Memperbarui buku master.
     * @param bookMaster Buku yang akan diperbarui.
     * @return Jumlah baris yang terpengaruh.
     */
    suspend fun updateBookMaster(bookMaster: BookMaster): Int {
        return withContext(Dispatchers.IO) {
            bookMasterDao.updateBook(bookMaster)
        }
    }

    /**
     * Menghapus buku master.
     * @param bookMaster Buku yang akan dihapus.
     * @return Jumlah baris yang terpengaruh.
     */
    suspend fun deleteBookMaster(bookMaster: BookMaster): Int {
        return withContext(Dispatchers.IO) {
            bookMasterDao.deleteBook(bookMaster)
        }
    }

    // --- StockOpnameReport Operations ---

    /** Mendapatkan semua laporan sebagai [Flow]. */
    fun getAllStockOpnameReportsFlow(): Flow<List<StockOpnameReport>> = stockOpnameReportDao.getAllReportsFlow()

    /**
     * Mendapatkan laporan berdasarkan ID.
     * @param reportId ID laporan.
     * @return [StockOpnameReport] jika ditemukan, atau null.
     */
    suspend fun getReportById(reportId: Long): StockOpnameReport? {
        return withContext(Dispatchers.IO) {
            stockOpnameReportDao.getReportById(reportId)
        }
    }

    /**
     * Menyisipkan laporan beserta item-itemnya dalam satu transaksi.
     * @param report Laporan yang akan disisipkan.
     * @param items Daftar item yang terkait dengan laporan.
     * @return ID dari laporan yang baru disisipkan.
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

    /** Mendapatkan laporan terakhir. */
    suspend fun getLatestReport(): StockOpnameReport? {
        return withContext(Dispatchers.IO) {
            stockOpnameReportDao.getLatestReport()
        }
    }

    /**
     * Menyisipkan laporan baru.
     * @param report Laporan yang akan disisipkan.
     * @return ID dari laporan yang baru disisipkan.
     */
    suspend fun insertReport(report: StockOpnameReport): Long {
        return withContext(Dispatchers.IO) {
            stockOpnameReportDao.insertReport(report)
        }
    }

    /**
     * Memperbarui laporan.
     * @param report Laporan yang akan diperbarui.
     */
    suspend fun updateReport(report: StockOpnameReport) {
        withContext(Dispatchers.IO) {
            stockOpnameReportDao.updateReport(report)
        }
    }

    // --- StockOpnameItem Operations ---

    /** Mendapatkan item laporan sebagai [Flow]. */
    fun getItemsForReportFlow(reportId: Long): Flow<List<StockOpnameItem>> =
        stockOpnameItemDao.getItemsForReportFlow(reportId)

    /** Mendapatkan item laporan sebagai [List]. */
    suspend fun getItemsForReportList(reportId: Long): List<StockOpnameItem> {
        return withContext(Dispatchers.IO) {
            stockOpnameItemDao.getItemsForReportList(reportId)
        }
    }

    /** Menyisipkan semua item laporan. */
    suspend fun insertAllStockOpnameItems(items: List<StockOpnameItem>) {
        withContext(Dispatchers.IO) {
            stockOpnameItemDao.insertAllItems(items)
        }
    }

    /** Menyisipkan atau memperbarui item laporan. */
    suspend fun insertOrUpdateStockOpnameItem(item: StockOpnameItem) {
        withContext(Dispatchers.IO) {
            stockOpnameItemDao.insertOrUpdateItem(item)
        }
    }
}
