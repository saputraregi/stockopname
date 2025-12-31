/**
 * @file BookMasterDao.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief Berisi definisi antarmuka untuk mengakses data buku di database.
 *
 * @description
 * Anggap file ini sebagai "Pustakawan Digital" untuk tabel `book_master`. DAO (Data Access Object)
 * ini menyediakan serangkaian perintah atau fungsi yang bisa digunakan oleh bagian lain dari aplikasi
 * untuk berinteraksi dengan data buku. Perintah-perintah ini mencakup segala hal, mulai dari
 * menambahkan buku baru, mencari buku berdasarkan judul atau kode RFID, mengubah status buku,
 * hingga menghapus data buku.
 *
 * Dengan adanya DAO ini, kode aplikasi menjadi lebih terstruktur karena semua operasi yang
 * berhubungan dengan tabel `book_master` terpusat di satu tempat.
 */
package com.example.aplikasistockopnameperpus.data.database

import androidx.room.*
import com.example.aplikasistockopnameperpus.data.model.ReportItemData
import com.example.aplikasistockopnameperpus.model.FilterCriteria
import kotlinx.coroutines.flow.Flow

/**
 * Antarmuka yang mendefinisikan semua metode untuk mengakses data dalam tabel `book_master`.
 * Room akan secara otomatis mengimplementasikan fungsi-fungsi ini saat kompilasi.
 */
@Dao
interface BookMasterDao {

    /**
     * Mengambil daftar buku dari database berdasarkan serangkaian kriteria filter yang dinamis.
     * Fungsi ini sangat fleksibel dan digunakan untuk fitur pencarian dan filter lanjutan.
     *
     * @param statusFilter Filter berdasarkan status opname ([OpnameStatus]).
     * @param titleQuery Filter berdasarkan judul buku (pencarian parsial).
     * @param itemCodeQuery Filter berdasarkan kode item buku (pencarian parsial).
     * @param locationQuery Filter berdasarkan nama lokasi (pencarian parsial).
     * @param epcQuery Filter berdasarkan kode EPC RFID (pencarian parsial).
     * @param isNewOrUnexpectedFilter Filter untuk buku yang ditandai sebagai baru atau tidak terduga.
     * @return Sebuah [Flow] yang akan secara otomatis memancarkan daftar [BookMaster] yang cocok
     *         setiap kali data di database berubah.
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
     * Menghitung jumlah total buku yang terdaftar di database master (tidak termasuk
     * item yang ditandai sebagai baru atau tidak terduga).
     * @return Jumlah total buku.
     */
    @Query("SELECT COUNT(*) FROM book_master WHERE isNewOrUnexpected = 0")
    suspend fun getTotalBookCount(): Int

    /**
     * Mengambil daftar buku berdasarkan daftar ID yang diberikan.
     * @param ids Daftar ID buku yang ingin diambil.
     * @return Daftar [BookMaster].
     */
    @Query("SELECT * FROM book_master WHERE id IN (:ids)")
    suspend fun getBooksByIdsList(ids: List<Long>): List<BookMaster>

    /**
     * Mencari satu buku yang ditandai sebagai "baru/tidak terduga" berdasarkan kode EPC-nya.
     * @param epc Kode EPC yang akan dicari.
     * @return Objek [BookMaster] jika ditemukan, atau `null` jika tidak.
     */
    @Query("SELECT * FROM book_master WHERE rfidTagHex = :epc AND isNewOrUnexpected = 1 AND opnameStatus = 'NEW_ITEM' LIMIT 1")
    suspend fun findNewOrUnexpectedByEpc(epc: String): BookMaster?

    /**
     * Mencari satu buku yang ditandai sebagai "baru/tidak terduga" berdasarkan kode itemnya.
     * @param itemCode Kode item yang akan dicari.
     * @return Objek [BookMaster] jika ditemukan, atau `null` jika tidak.
     */
    @Query("SELECT * FROM book_master WHERE itemCode = :itemCode AND isNewOrUnexpected = 1 LIMIT 1")
    suspend fun findNewOrUnexpectedByItemCode(itemCode: String): BookMaster?

    /**
     * Memasukkan daftar buku ke dalam database. Jika ada buku dengan `primary key`
     * yang sama, buku tersebut akan diganti (di-update).
     * @param books Daftar objek [BookMaster] yang akan dimasukkan.
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(books: List<BookMaster>)

    /**
     * Memasukkan atau memperbarui satu buku.
     * @param book Objek [BookMaster] yang akan dimasukkan atau diperbarui.
     * @return ID dari baris yang baru dimasukkan atau diperbarui.
     */
    @Insert(onConflict = OnConflictStrategy.IGNORE) // Abaikan jika ID/PrimaryKey sudah ada
    suspend fun insertBook(book: BookMaster): Long

    /**
     * Mengambil semua buku dari database sebagai [Flow], diurutkan berdasarkan judul.
     * Ini memungkinkan UI untuk secara otomatis diperbarui ketika ada perubahan data.
     * @return [Flow] yang berisi daftar semua [BookMaster].
     */
    @Query("SELECT * FROM book_master ORDER BY title ASC")
    fun getAllBooksFlow(): Flow<List<BookMaster>>

    /**
     * Mengambil semua buku dari database sebagai daftar [List] biasa (satu kali pengambilan).
     * @return Daftar semua [BookMaster].
     */
    @Query("SELECT * FROM book_master")
    suspend fun getAllBooksList(): List<BookMaster>

    /**
     * Mengambil satu buku berdasarkan ID-nya.
     * @param id ID unik buku yang dicari.
     * @return Objek [BookMaster] jika ditemukan, atau `null`.
     */
    @Query("SELECT * FROM book_master WHERE id = :id LIMIT 1")
    suspend fun getBookById(id: Long): BookMaster?

    /**
     * Mengambil satu buku berdasarkan kode RFID-nya (EPC).
     * @param rfidTagHex Kode EPC yang dicari.
     * @return Objek [BookMaster] jika ditemukan, atau `null`.
     */
    @Query("SELECT * FROM book_master WHERE rfidTagHex = :rfidTagHex AND rfidTagHex IS NOT NULL LIMIT 1")
    suspend fun getBookByRfidTag(rfidTagHex: String): BookMaster?

    /**
     * Mengambil satu buku berdasarkan kode itemnya (dari SLiMS).
     * @param itemCode Kode item yang dicari.
     * @return Objek [BookMaster] jika ditemukan, atau `null`.
     */
    @Query("SELECT * FROM book_master WHERE itemCode = :itemCode LIMIT 1")
    suspend fun getBookByItemCode(itemCode: String): BookMaster?

    /**
     * Memperbarui detail pemasangan (pairing) RFID untuk sebuah buku berdasarkan `itemCode`.
     * @param itemCode Kode item buku yang akan diperbarui.
     * @param newTid Kode TID baru dari tag.
     * @param newPairingStatus Status pairing baru.
     * @param pairingTimestamp Waktu pairing dilakukan.
     */
    @Query("UPDATE book_master SET tid = :newTid, pairingStatus = :newPairingStatus, pairingTimestamp = :pairingTimestamp WHERE itemCode = :itemCode")
    suspend fun updatePairingDetailsByItemCode(
        itemCode: String,
        newTid: String?,
        newPairingStatus: PairingStatus,
        pairingTimestamp: Long?
    )

    /**
     * Memperbarui semua detail RFID untuk sebuah buku, termasuk kode EPC-nya.
     * @param itemCode Kode item buku yang akan diperbarui.
     * @param newRfidTagHex Kode EPC baru yang akan ditulis.
     * @param newTid Kode TID baru dari tag.
     * @param newPairingStatus Status pairing baru.
     * @param pairingTimestamp Waktu pairing dilakukan.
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
     * Memperbarui status opname sebuah buku berdasarkan kode RFID-nya.
     * @param rfidTagHex Kode EPC dari buku yang statusnya akan diubah.
     * @param status Status opname baru (misal: `FOUND`).
     * @param timestamp Waktu status diperbarui.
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
     * Memperbarui status opname sebuah buku berdasarkan kode itemnya.
     * @param itemCode Kode item dari buku yang statusnya akan diubah.
     * @param status Status opname baru.
     * @param timestamp Waktu status diperbarui.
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
     * Memperbarui status opname untuk sekelompok buku berdasarkan daftar ID mereka.
     * @param bookIds Daftar ID buku yang akan diperbarui.
     * @param newStatus Status opname baru yang akan diterapkan.
     * @param timestamp Waktu pembaruan.
     * @param actualLocation Lokasi pembaruan.
     */
    @Query("UPDATE book_master SET opnameStatus = :newStatus, lastSeenTimestamp = :timestamp, actualScannedLocation = :actualLocation WHERE id IN (:bookIds)")
    suspend fun updateOpnameStatusForBookIds(bookIds: List<Long>, newStatus: OpnameStatus, timestamp: Long?, actualLocation: String?)

    /**
     * Mengambil daftar buku berdasarkan status pairing tertentu.
     * @param status Status pairing yang dicari.
     * @return [Flow] yang berisi daftar buku yang cocok.
     */
    @Query("SELECT * FROM book_master WHERE pairingStatus = :status ORDER BY title ASC")
    fun getBooksByPairingStatusFlow(status: PairingStatus): Flow<List<BookMaster>>

    /**
     * Mengambil daftar buku berdasarkan status pairing tertentu (satu kali pengambilan).
     * @param status Status pairing yang dicari.
     * @return Daftar [BookMaster] yang cocok.
     */
    @Query("SELECT * FROM book_master WHERE pairingStatus = :status ORDER BY title ASC")
    suspend fun getBooksByPairingStatusList(status: PairingStatus): List<BookMaster>

    /**
     * Mengambil semua buku yang belum memiliki tag RFID.
     * @param notPairedStatus Status default untuk "belum dipasangkan".
     * @return [Flow] yang berisi daftar buku yang belum ditag.
     */
    @Query("SELECT * FROM book_master WHERE pairingStatus = :notPairedStatus OR pairingStatus IS NULL ORDER BY title ASC")
    fun getUntaggedBooksFlow(notPairedStatus: PairingStatus = PairingStatus.NOT_PAIRED): Flow<List<BookMaster>>

    /**
     * Mengatur ulang status opname untuk semua buku, biasanya dilakukan saat memulai sesi
     * stock opname baru. Ini akan mengembalikan status semua buku ke `NOT_SCANNED`.
     * @param defaultOpnameStatus Status default yang akan diterapkan.
     * @param defaultIsNew Flag untuk mereset penanda buku baru/tak terduga.
     */
    @Query("UPDATE book_master SET opnameStatus = :defaultOpnameStatus, lastSeenTimestamp = NULL, actualScannedLocation = NULL, isNewOrUnexpected = :defaultIsNew")
    suspend fun resetAllBookOpnameStatusForNewSession(
        defaultOpnameStatus: OpnameStatus = OpnameStatus.NOT_SCANNED,
        defaultIsNew: Boolean = false
    )

    /**
     * Mengambil satu buku berdasarkan kode EPC-nya. Alternatif dari `getBookByRfidTag`.
     * @param epc Kode EPC yang dicari.
     * @return Objek [BookMaster] jika ditemukan, atau `null`.
     */
    @Query("SELECT * FROM book_master WHERE rfidTagHex = :epc LIMIT 1")
    suspend fun getBookByEpc(epc: String): BookMaster?

    /**
     * Menghapus semua data buku dari tabel `book_master`. Operasi ini tidak dapat
     * diurungkan dan harus digunakan dengan hati-hati.
     */
    @Query("DELETE FROM book_master")
    suspend fun clearAllBooks()

    /**
     * Memperbarui satu buku di database.
     * @param book Objek [BookMaster] dengan data yang sudah diperbarui.
     * @return Jumlah baris yang berhasil diperbarui (biasanya 1).
     */
    @Update
    suspend fun updateBook(book: BookMaster): Int

    /**
     * Menghapus satu buku dari database.
     * @param book Objek [BookMaster] yang akan dihapus.
     * @return Jumlah baris yang berhasil dihapus (biasanya 1).
     */
    @Delete
    suspend fun deleteBook(book: BookMaster): Int

}
