package com.example.aplikasistockopnameperpus.data.database

import androidx.room.*
import com.example.aplikasistockopnameperpus.data.model.ReportItemData
import com.example.aplikasistockopnameperpus.model.FilterCriteria
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object (DAO) untuk entitas [BookMaster].
 *
 * Antarmuka ini mendefinisikan semua metode untuk berinteraksi dengan tabel `book_master`
 * di dalam database, termasuk operasi query, insert, update, dan delete.
 */
@Dao
interface BookMasterDao {

    /**
     * Mendapatkan daftar buku yang telah difilter berdasarkan kriteria yang diberikan.
     *
     * @param statusFilter Filter berdasarkan [OpnameStatus].
     * @param titleQuery Filter berdasarkan judul (pencarian parsial).
     * @param itemCodeQuery Filter berdasarkan kode item (pencarian parsial).
     * @param locationQuery Filter berdasarkan nama lokasi (pencarian parsial).
     * @param epcQuery Filter berdasarkan EPC (pencarian parsial).
     * @param isNewOrUnexpectedFilter Filter untuk item yang baru/tidak terduga.
     * @return [Flow] yang berisi daftar [BookMaster] yang cocok.
     */
    @Query("""
        SELECT * FROM book_master
        WHERE
            (:statusFilter IS NULL OR opnameStatus = :statusFilter) AND
            (:titleQuery IS NULL OR title LIKE '%' || :titleQuery || '%') AND
            (:itemCodeQuery IS NULL OR itemCode LIKE '%' || :itemCodeQuery || '%') AND
            (:locationQuery IS NULL OR locationName LIKE '%' || :locationQuery || '%') AND
            (:epcQuery IS NULL OR rfidTagHex LIKE '%' || :epcQuery || '%') AND
            (:isNewOrUnexpectedFilter IS NULL OR isNewOrUnexpected = :isNewOrUnexpectedFilter)
        ORDER BY itemCode ASC
    """)
    fun getFilteredBooks(
        statusFilter: OpnameStatus?,
        titleQuery: String?,
        itemCodeQuery: String?,
        locationQuery: String?,
        epcQuery: String?,
        isNewOrUnexpectedFilter: Boolean?
    ): Flow<List<BookMaster>>

    /**
     * Menghitung jumlah total buku dalam master data (tidak termasuk item baru/tak terduga).
     * @return Jumlah total buku.
     */
    @Query("SELECT COUNT(*) FROM book_master WHERE isNewOrUnexpected = 0")
    suspend fun getTotalBookCount(): Int

    /**
     * Mengambil daftar buku berdasarkan daftar ID.
     * @param ids Daftar ID buku yang akan diambil.
     * @return Daftar [BookMaster] yang cocok.
     */
    @Query("SELECT * FROM book_master WHERE id IN (:ids)")
    suspend fun getBooksByIdsList(ids: List<Long>): List<BookMaster>

    /**
     * Mencari item baru/tak terduga berdasarkan EPC.
     * @param epc EPC yang akan dicari.
     * @return [BookMaster] jika ditemukan, atau null.
     */
    @Query("SELECT * FROM book_master WHERE rfidTagHex = :epc AND isNewOrUnexpected = 1 AND opnameStatus = 'NEW_ITEM' LIMIT 1")
    suspend fun findNewOrUnexpectedByEpc(epc: String): BookMaster?

    /**
     * Mencari item baru/tak terduga berdasarkan kode item.
     * @param itemCode Kode item yang akan dicari.
     * @return [BookMaster] jika ditemukan, atau null.
     */
    @Query("SELECT * FROM book_master WHERE itemCode = :itemCode AND isNewOrUnexpected = 1 LIMIT 1")
    suspend fun findNewOrUnexpectedByItemCode(itemCode: String): BookMaster?

    /**
     * Menyisipkan atau mengganti daftar buku ke dalam database.
     * @param books Daftar [BookMaster] yang akan disisipkan.
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(books: List<BookMaster>)

    /**
     * Menyisipkan atau memperbarui satu buku.
     * @param book [BookMaster] yang akan disisipkan atau diperbarui.
     * @return ID baris dari item yang disisipkan.
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateBook(book: BookMaster): Long

    /**
     * Mendapatkan semua buku sebagai [Flow], diurutkan berdasarkan judul.
     * @return [Flow] yang berisi daftar semua [BookMaster].
     */
    @Query("SELECT * FROM book_master ORDER BY title ASC")
    fun getAllBooksFlow(): Flow<List<BookMaster>>

    /**
     * Mendapatkan semua buku sebagai [List].
     * @return Daftar semua [BookMaster].
     */
    @Query("SELECT * FROM book_master")
    suspend fun getAllBooksList(): List<BookMaster>

    /**
     * Mendapatkan buku berdasarkan ID-nya.
     * @param id ID buku yang akan dicari.
     * @return [BookMaster] jika ditemukan, atau null.
     */
    @Query("SELECT * FROM book_master WHERE id = :id LIMIT 1")
    suspend fun getBookById(id: Long): BookMaster?

    /**
     * Mendapatkan buku berdasarkan tag RFID-nya.
     * @param rfidTagHex EPC dari tag RFID.
     * @return [BookMaster] jika ditemukan, atau null.
     */
    @Query("SELECT * FROM book_master WHERE rfidTagHex = :rfidTagHex AND rfidTagHex IS NOT NULL LIMIT 1")
    suspend fun getBookByRfidTag(rfidTagHex: String): BookMaster?

    /**
     * Mendapatkan buku berdasarkan kode item-nya.
     * @param itemCode Kode item buku.
     * @return [BookMaster] jika ditemukan, atau null.
     */
    @Query("SELECT * FROM book_master WHERE itemCode = :itemCode LIMIT 1")
    suspend fun getBookByItemCode(itemCode: String): BookMaster?

    /**
     * Memperbarui detail pairing (TID, status, timestamp) untuk buku berdasarkan kode item.
     * @param itemCode Kode item dari buku yang akan diperbarui.
     * @param newTid TID baru dari tag RFID.
     * @param newPairingStatus Status pairing baru.
     * @param pairingTimestamp Timestamp saat proses pairing.
     */
    @Query("UPDATE book_master SET tid = :newTid, pairingStatus = :newPairingStatus, pairingTimestamp = :pairingTimestamp WHERE itemCode = :itemCode")
    suspend fun updatePairingDetailsByItemCode(
        itemCode: String,
        newTid: String?,
        newPairingStatus: PairingStatus,
        pairingTimestamp: Long?
    )

    /**
     * Memperbarui semua detail RFID (EPC, TID, status, timestamp) untuk buku berdasarkan kode item.
     * @param itemCode Kode item dari buku yang akan diperbarui.
     * @param newRfidTagHex EPC baru dari tag RFID.
     * @param newTid TID baru dari tag RFID.
     * @param newPairingStatus Status pairing baru.
     * @param pairingTimestamp Timestamp saat proses pairing.
     */
    @Query("UPDATE book_master SET rfidTagHex = :newRfidTagHex, tid = :newTid, pairingStatus = :newPairingStatus, pairingTimestamp = :pairingTimestamp WHERE itemCode = :itemCode")
    suspend fun updateFullRfidDetailsByItemCode(
        itemCode: String,
        newRfidTagHex: String?,
        newTid: String?,
        newPairingStatus: PairingStatus,
        pairingTimestamp: Long?
    )

    /**
     * Memperbarui status opname buku berdasarkan tag RFID.
     * @param rfidTagHex EPC dari tag RFID.
     * @param status Status opname baru.
     * @param timestamp Timestamp saat buku terakhir terlihat.
     * @param actualLocation Lokasi aktual saat buku dipindai.
     */
    @Query("UPDATE book_master SET opnameStatus = :status, lastSeenTimestamp = :timestamp, actualScannedLocation = :actualLocation WHERE rfidTagHex = :rfidTagHex AND rfidTagHex IS NOT NULL")
    suspend fun updateBookOpnameStatusByRfid(
        rfidTagHex: String,
        status: OpnameStatus?,
        timestamp: Long?,
        actualLocation: String?
    )

    /**
     * Memperbarui status opname buku berdasarkan kode item.
     * @param itemCode Kode item buku.
     * @param status Status opname baru.
     * @param timestamp Timestamp saat buku terakhir terlihat.
     * @param actualLocation Lokasi aktual saat buku dipindai.
     */
    @Query("UPDATE book_master SET opnameStatus = :status, lastSeenTimestamp = :timestamp, actualScannedLocation = :actualLocation WHERE itemCode = :itemCode")
    suspend fun updateBookOpnameStatusByItemCode(
        itemCode: String,
        status: OpnameStatus?,
        timestamp: Long?,
        actualLocation: String?
    )

    /**
     * Memperbarui status opname untuk daftar ID buku.
     * @param bookIds Daftar ID buku yang akan diperbarui.
     * @param newStatus Status opname baru.
     * @param timestamp Timestamp saat buku terakhir terlihat.
     * @param actualLocation Lokasi aktual saat buku dipindai.
     */
    @Query("UPDATE book_master SET opnameStatus = :newStatus, lastSeenTimestamp = :timestamp, actualScannedLocation = :actualLocation WHERE id IN (:bookIds)")
    suspend fun updateOpnameStatusForBookIds(bookIds: List<Long>, newStatus: OpnameStatus, timestamp: Long?, actualLocation: String?)

    /**
     * Mendapatkan semua buku dengan status pairing tertentu sebagai [Flow].
     * @param status Status pairing yang dicari.
     * @return [Flow] yang berisi daftar [BookMaster] yang cocok.
     */
    @Query("SELECT * FROM book_master WHERE pairingStatus = :status ORDER BY title ASC")
    fun getBooksByPairingStatusFlow(status: PairingStatus): Flow<List<BookMaster>>

    /**
     * Mendapatkan semua buku dengan status pairing tertentu sebagai [List].
     * @param status Status pairing yang dicari.
     * @return Daftar [BookMaster] yang cocok.
     */
    @Query("SELECT * FROM book_master WHERE pairingStatus = :status ORDER BY title ASC")
    suspend fun getBooksByPairingStatusList(status: PairingStatus): List<BookMaster>

    /**
     * Mendapatkan semua buku yang belum di-tag sebagai [Flow].
     * @param notPairedStatus Status yang dianggap "belum di-pair".
     * @return [Flow] yang berisi daftar [BookMaster] yang belum di-tag.
     */
    @Query("SELECT * FROM book_master WHERE pairingStatus = :notPairedStatus OR pairingStatus IS NULL ORDER BY title ASC")
    fun getUntaggedBooksFlow(notPairedStatus: PairingStatus = PairingStatus.NOT_PAIRED): Flow<List<BookMaster>>

    /**
     * Mereset status opname semua buku untuk memulai sesi baru.
     * @param defaultOpnameStatus Status opname default yang akan diatur.
     * @param defaultIsNew Flag default untuk `isNewOrUnexpected`.
     */
    @Query("UPDATE book_master SET opnameStatus = :defaultOpnameStatus, lastSeenTimestamp = NULL, actualScannedLocation = NULL, isNewOrUnexpected = :defaultIsNew")
    suspend fun resetAllBookOpnameStatusForNewSession(
        defaultOpnameStatus: OpnameStatus = OpnameStatus.NOT_SCANNED,
        defaultIsNew: Boolean = false
    )

    /**
     * Mendapatkan buku berdasarkan EPC-nya.
     * @param epc EPC yang akan dicari.
     * @return [BookMaster] jika ditemukan, atau null.
     */
    @Query("SELECT * FROM book_master WHERE rfidTagHex = :epc LIMIT 1")
    suspend fun getBookByEpc(epc: String): BookMaster?

    /**
     * Menghapus semua buku dari tabel `book_master`.
     */
    @Query("DELETE FROM book_master")
    suspend fun clearAllBooks()

    /**
     * Memperbarui entitas [BookMaster] yang ada.
     * @param book Entitas yang akan diperbarui.
     * @return Jumlah baris yang terpengaruh.
     */
    @Update
    suspend fun updateBook(book: BookMaster): Int

    /**
     * Menghapus entitas [BookMaster] dari database.
     * @param book Entitas yang akan dihapus.
     * @return Jumlah baris yang terpengaruh.
     */
    @Delete
    suspend fun deleteBook(book: BookMaster): Int

}
