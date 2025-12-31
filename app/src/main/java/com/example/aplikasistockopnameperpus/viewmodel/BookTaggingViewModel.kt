/**
 * @file BookTaggingViewModel.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief "Sutradara" Proses Penandaan Tag: Mengelola alur kerja pemasangan buku dengan tag RFID.
 *
 * @description
 * ViewModel ini adalah komponen logika utama di balik layar "Pair & Write Tag".
 * Ia bertindak seperti seorang pemandu yang mengatur langkah demi langkah bagaimana sebuah
 * buku fisik (dikenali lewat barcode) dihubungkan dengan sebuah tag RFID (identitas digital).
 *
 * Alur kerjanya meliputi:
 * 1. Mencari data buku berdasarkan pindaian barcode.
 * 2. Membaca identitas awal (EPC) dari tag RFID yang didekatkan.
 * 3. Membaca identitas pabrikan (TID) tag tersebut sebagai validasi.
 * 4. Menuliskan identitas buku baru ke dalam tag RFID.
 * 5. Menyimpan hasil penggabungan tersebut ke dalam database lokal aplikasi.
 *
 * Seluruh proses ini dikelola menggunakan "State Machine" ([TaggingState]) untuk memastikan
 * setiap langkah dilakukan secara berurutan dan aman.
 */

package com.example.aplikasistockopnameperpus.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.aplikasistockopnameperpus.data.database.BookMaster
import com.example.aplikasistockopnameperpus.data.database.PairingStatus
import com.example.aplikasistockopnameperpus.data.repository.BookRepository
import com.example.aplikasistockopnameperpus.sdk.ChainwaySDKManager
import com.example.aplikasistockopnameperpus.MyApplication
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Daftar status (State) untuk melacak sedang sampai mana proses penandaan buku berlangsung.
 */
enum class TaggingState {
    /** Posisi awal, siap menerima perintah. */
    IDLE,
    /** Sedang mencari informasi buku di database. */
    BOOK_SEARCHING,
    /** Buku ditemukan dan siap untuk dipasangi tag baru. */
    BOOK_FOUND_UNTAGGED,
    /** Buku ditemukan tapi sudah pernah dipasangi tag sebelumnya. */
    BOOK_FOUND_ALREADY_TAGGED,
    /** Langkah 1: Membaca kode identitas awal tag (EPC). */
    READING_INITIAL_EPC,
    /** Langkah 2: Membaca ID pabrikan tag (TID) agar tidak salah tulis. */
    READING_TID_WITH_FILTER,
    /** Menunggu persetujuan pengguna untuk mulai menulis data ke tag. */
    EPC_CONFIRMED_AWAITING_WRITE,
    /** Langkah 3: Sedang memasukkan data buku ke dalam tag RFID. */
    WRITING_EPC,
    /** Langkah 4: Mencatat keberhasilan pemasangan ke database aplikasi. */
    SAVING_TO_DB,
    /** Seluruh proses penandaan berhasil dilakukan. */
    PROCESS_SUCCESS,
    /** Terjadi kegagalan di tengah jalan. */
    PROCESS_FAILED,
    /** Buku yang dicari tidak ada dalam database. */
    ERROR_BOOK_NOT_FOUND,
    /** Terjadi gangguan pada alat pemindai (hardware). */
    ERROR_SDK,
    /** Gagal mengubah kode buku menjadi format yang dimengerti RFID. */
    ERROR_CONVERSION
}

/**
 * Kelas pengelola logika untuk layar penandaan buku RFID.
 *
 * @param application Konteks aplikasi global.
 * @param bookRepository Sumber data untuk mengakses database buku.
 * @param sdkManager Jembatan untuk mengontrol perangkat keras pemindai.
 */
class BookTaggingViewModel(
    private val application: Application,
    private val bookRepository: BookRepository,
    private val sdkManager: ChainwaySDKManager
) : ViewModel() {

    // --- Bagian di bawah ini adalah penyimpan status yang dipantau oleh tampilan (UI) ---

    private val _taggingState = MutableLiveData<TaggingState>(TaggingState.IDLE)
    /** Status proses saat ini (misal: Sedang Menulis, Berhasil, dll). */
    val taggingState: LiveData<TaggingState> = _taggingState

    private val _currentBook = MutableLiveData<BookMaster?>()
    /** Data buku yang sedang diproses. */
    val currentBook: LiveData<BookMaster?> = _currentBook

    private val _displayedEpc = MutableLiveData<String?>()
    /** Kode identitas tag (EPC) yang ditampilkan di layar. */
    val displayedEpc: LiveData<String?> = _displayedEpc

    private val _displayedTid = MutableLiveData<String?>()
    /** ID unik pabrikan tag (TID) yang ditampilkan di layar. */
    val displayedTid: LiveData<String?> = _displayedTid

    private val _statusMessage = MutableLiveData<String?>()
    /** Pesan petunjuk atau keterangan yang muncul untuk pengguna. */
    val statusMessage: LiveData<String?> = _statusMessage

    private val _isLoading = MutableLiveData<Boolean>(false)
    /** Status loading (apakah aplikasi sedang sibuk bekerja?). */
    val isLoading: LiveData<Boolean> = _isLoading

    // Variabel internal untuk menyimpan data sementara saat proses berlangsung
    private var targetEpcHexToWrite: String? = null
    private var currentTidReadFromTag: String? = null
    private var currentEpcReadFromTagForConfirmation: String? = null

    private var sdkOperationJob: Job? = null

    companion object {
        /** Batas waktu tunggu pengerjaan alat (10 detik) agar aplikasi tidak "hang". */
        private const val SDK_OPERATION_TIMEOUT_MS = 10000L // Batas waktu tunggu alat (10 detik)
        private val TAG = BookTaggingViewModel::class.java.simpleName
    }

    /**
     * Inisialisasi awal: Menyiapkan pendengar (listener) untuk menangkap hasil dari alat pemindai.
     */
    init {
        Log.d(TAG, "BookTaggingViewModel initialized")
        setupSdkListeners()
    }

    /**
     * Fungsi untuk mengatur apa yang dilakukan aplikasi jika alat memberikan data (Barcode atau RFID).
     */
    private fun setupSdkListeners() {
        // Menangani hasil pindaian Barcode
        sdkManager.onBarcodeScanned = barScanned@{ barcodeData ->
            Log.d(TAG, "VIEWMODEL CB: onBarcodeScanned RECEIVED: $barcodeData. Current isLoading: ${_isLoading.value}, Current TaggingState: ${_taggingState.value}")

            val canProcessBarcode = _taggingState.value in listOf(
                TaggingState.IDLE,
                TaggingState.PROCESS_SUCCESS,
                TaggingState.PROCESS_FAILED,
                TaggingState.ERROR_BOOK_NOT_FOUND,
                TaggingState.ERROR_SDK,
                TaggingState.ERROR_CONVERSION
            )

            if (!canProcessBarcode) {
                _statusMessage.postValue("Proses lain sedang berjalan atau state tidak valid. Harap tunggu atau batalkan.")
                Log.w(TAG, "Barcode scan ($barcodeData) ignored due to state: ${_taggingState.value} or loading: ${_isLoading.value}")
                return@barScanned
            }

            _statusMessage.postValue("Barcode discan: $barcodeData")
            searchBookByItemCode(barcodeData)
        }

        // Menangani hasil pembacaan kode stiker RFID (EPC)
        sdkManager.onSingleUhfTagEpcRead = onSingleUhfTagEpcRead@{ epcRead, tidAssociatedWithEpc ->
            sdkOperationJob?.cancel()

            if (_taggingState.value == TaggingState.READING_INITIAL_EPC) {
                Log.i(TAG, "SDK CB: Initial EPC Read Success. EPC='$epcRead'. TID (jika ada)='$tidAssociatedWithEpc'")
                _displayedEpc.postValue(epcRead)
                currentEpcReadFromTagForConfirmation = epcRead

                if (epcRead.isNotBlank()) {
                    initiateTidReadWithFilter(epcRead) // Lanjut ke proses baca kode pabrikan
                } else {
                    onErrorOccurred("EPC awal yang dibaca kosong.", TaggingState.PROCESS_FAILED)
                }
            } else {
                Log.w(TAG, "SDK CB: onSingleUhfTagEpcRead received in unexpected state: ${_taggingState.value}")
            }
        }

        // Menangani jika stiker RFID gagal dibaca
        sdkManager.onSingleUhfTagReadFailed = { error ->
            sdkOperationJob?.cancel()
            if (_taggingState.value == TaggingState.READING_INITIAL_EPC) {
                onErrorOccurred("Gagal membaca EPC awal dari tag: $error", TaggingState.PROCESS_FAILED)
            } else {
                Log.w(TAG, "SDK CB: onSingleUhfTagReadFailed received in unexpected state: ${_taggingState.value}")
            }
        }

        // Menangani sukses baca kode unik pabrikan (TID)
        sdkManager.onTagReadTidSuccess = onTagReadTidSuccess@{ tid, epcUsedAsFilter ->
            sdkOperationJob?.cancel()
            if (_taggingState.value == TaggingState.READING_TID_WITH_FILTER) {
                Log.i(TAG, "SDK CB: Filtered TID Read Success. TID=$tid, Filtered using EPC='$epcUsedAsFilter'")
                currentTidReadFromTag = tid
                _displayedTid.postValue(tid)

                val epcActuallyOnTag = currentEpcReadFromTagForConfirmation
                if (epcActuallyOnTag.isNullOrBlank()) {
                    onErrorOccurred("Kesalahan internal: EPC awal tidak ditemukan untuk konfirmasi.", TaggingState.PROCESS_FAILED)
                    return@onTagReadTidSuccess
                }

                _isLoading.postValue(false)
                promptUserForWriteConfirmation(tid, epcActuallyOnTag) // Tanya user mau tulis atau tidak
            } else {
                Log.w(TAG, "SDK CB: onTagReadTidSuccess (filtered) received in unexpected state: ${_taggingState.value}")
            }
        }

        // Menangani gagal baca kode pabrikan (TID)
        sdkManager.onTagReadTidFailed = { error ->
            sdkOperationJob?.cancel()
            if (_taggingState.value == TaggingState.READING_TID_WITH_FILTER) {
                onErrorOccurred("Gagal membaca TID (filter EPC): $error", TaggingState.PROCESS_FAILED)
            } else {
                Log.w(TAG, "SDK CB: onTagReadTidFailed (filtered) received in unexpected state: ${_taggingState.value}")
            }
        }

        // Menangani sukses penulisan data ke stiker RFID
        sdkManager.onTagWriteSuccess = { writtenEpc ->
            sdkOperationJob?.cancel()
            if (_taggingState.value == TaggingState.WRITING_EPC) {
                Log.i(TAG, "SDK CB: Tag Write Success. Written EPC: $writtenEpc. Associated TID: $currentTidReadFromTag")
                _displayedEpc.postValue(writtenEpc)

                val bookToUpdate = _currentBook.value
                val tidToSave = currentTidReadFromTag
                if (bookToUpdate != null && tidToSave != null) {
                    saveRfidDataToDatabase(bookToUpdate, writtenEpc, tidToSave) // Simpan ke database aplikasi
                } else {
                    Log.e(TAG, "onTagWriteSuccess: Data tidak lengkap untuk menyimpan. Book: $bookToUpdate, TID: $tidToSave")
                    onErrorOccurred("Data buku atau TID tidak lengkap untuk penyimpanan.", TaggingState.PROCESS_FAILED)
                }
            } else {
                Log.w(TAG, "SDK CB: onTagWriteSuccess received in unexpected state: ${_taggingState.value}")
            }
        }

        // Menangani gagal penulisan data ke stiker RFID
        sdkManager.onTagWriteFailed = { error ->
            sdkOperationJob?.cancel()
            if (_taggingState.value == TaggingState.WRITING_EPC) {
                onErrorOccurred("Gagal menulis EPC ke tag: $error", TaggingState.PROCESS_FAILED)
            } else {
                Log.w(TAG, "SDK CB: onTagWriteFailed received in unexpected state: ${_taggingState.value}")
            }
        }

        // Menangani error umum dari alat pemindai (hardware)
        sdkManager.onError = { errorMessage ->
            sdkOperationJob?.cancel()
            val currentState = _taggingState.value
            val nextStateOnError = when (currentState) {
                TaggingState.READING_INITIAL_EPC,
                TaggingState.READING_TID_WITH_FILTER,
                TaggingState.WRITING_EPC,
                TaggingState.BOOK_SEARCHING,
                TaggingState.SAVING_TO_DB -> TaggingState.PROCESS_FAILED
                else -> TaggingState.ERROR_SDK
            }
            if (currentState != TaggingState.PROCESS_FAILED && currentState != TaggingState.ERROR_SDK) {
                onErrorOccurred("SDK Error: $errorMessage", nextStateOnError)
            } else {
                Log.w(TAG, "SDK onError: Error '$errorMessage' diterima, tapi state sudah $currentState.")
                _statusMessage.postValue("SDK Error: $errorMessage (State: $currentState)")
            }
        }

        // Menangani saat operasi alat berhenti
        sdkManager.onUhfOperationStopped = {
            Log.d(TAG, "SDK CB: onUhfOperationStopped. Current state: ${_taggingState.value}")
            if (_taggingState.value in listOf(
                    TaggingState.READING_INITIAL_EPC,
                    TaggingState.READING_TID_WITH_FILTER,
                    TaggingState.WRITING_EPC)) {
                if (_isLoading.value == true) {
                    Log.w(TAG, "Operasi UHF dihentikan saat ViewModel masih menunggu hasil.")
                }
            }
        }
    }

    /**
     * Fungsi bantuan jika terjadi error: menghentikan alat dan menampilkan pesan.
     */
    private fun onErrorOccurred(message: String, nextState: TaggingState = TaggingState.PROCESS_FAILED) {
        sdkOperationJob?.cancel()
        sdkManager.stopUhfOperation()

        _isLoading.postValue(false)
        _statusMessage.postValue(message)
        _taggingState.postValue(nextState)
        Log.e(TAG, "Error Occurred: $message, Next State: $nextState")
    }

    /**
     * Mencari data buku di database berdasarkan kode unik (item code).
     * @param itemCode Kode buku yang ingin dicari (biasanya dari pindaian barcode).
     */
    fun searchBookByItemCode(itemCode: String) {
        if (itemCode.isBlank()) { return }
        clearLocalCacheBeforeSearch()
        _taggingState.value = TaggingState.BOOK_SEARCHING
        _isLoading.value = true
        _statusMessage.value = "Mencari buku dengan kode item: $itemCode..."

        viewModelScope.launch {
            try {
                val book = bookRepository.getBookByItemCode(itemCode)
                _currentBook.postValue(book)
                if (book != null) {
                    targetEpcHexToWrite = convertItemCodeToEpcHex(itemCode)
                    if (targetEpcHexToWrite == null) {
                        onErrorOccurred("Gagal konversi kode item ke EPC.", TaggingState.ERROR_CONVERSION)
                    } else {
                        _statusMessage.postValue("Buku '${book.title}' ditemukan. Target EPC: $targetEpcHexToWrite")
                        if (book.rfidTagHex.isNullOrBlank() || book.pairingStatus == PairingStatus.NOT_PAIRED || book.pairingStatus == PairingStatus.PAIRING_FAILED) {
                            _taggingState.postValue(TaggingState.BOOK_FOUND_UNTAGGED)
                            _statusMessage.postValue("Buku belum di-tag. Klik 'Mulai Proses Tag'.")
                        } else {
                            _taggingState.postValue(TaggingState.BOOK_FOUND_ALREADY_TAGGED)
                            _statusMessage.postValue("Buku sudah di-tag (${book.rfidTagHex}). Klik 'Proses Ulang Tag'.")
                        }
                    }
                } else {
                    onErrorOccurred("Buku dengan kode item '$itemCode' tidak ditemukan.", TaggingState.ERROR_BOOK_NOT_FOUND)
                }
            } catch (e: Exception) {
                onErrorOccurred("Error database: ${e.message}", TaggingState.PROCESS_FAILED)
            } finally {
                _isLoading.postValue(false)
            }
        }
    }

    /**
     * Langkah Awal: User mengklik tombol untuk mulai membaca stiker RFID di dekat alat.
     */
    fun userRequestsStartTaggingProcess() {
        val book = _currentBook.value
        if (book == null || targetEpcHexToWrite == null) {
            onErrorOccurred("Buku atau target EPC belum siap.", TaggingState.IDLE)
            return
        }
        if (_taggingState.value !in listOf(TaggingState.BOOK_FOUND_UNTAGGED, TaggingState.BOOK_FOUND_ALREADY_TAGGED)) {
            _statusMessage.postValue("State tidak valid untuk memulai.")
            return
        }
        if (!sdkManager.isDeviceReady("uhf")) {
            onErrorOccurred("Reader UHF tidak siap.", TaggingState.ERROR_SDK)
            return
        }
        if (sdkManager.isUhfDeviceScanning || sdkManager.isUhfRadarActive) {
            _statusMessage.postValue("Reader sedang sibuk. Hentikan operasi UHF lain.")
            return
        }
        initiateInitialEpcRead()
    }

    /**
     * Proses internal membaca identitas awal stiker RFID.
     */
    private fun initiateInitialEpcRead() {
        if (!sdkManager.isDeviceReady("uhf")) {
            onErrorOccurred("Reader UHF tidak siap.", TaggingState.ERROR_SDK)
            return
        }
        _isLoading.value = true
        currentTidReadFromTag = null
        currentEpcReadFromTagForConfirmation = null
        _displayedTid.value = null
        _displayedEpc.value = null
        _taggingState.value = TaggingState.READING_INITIAL_EPC
        _statusMessage.value = "Dekatkan tag ke reader untuk dibaca EPC awalnya..."

        sdkOperationJob = viewModelScope.launch {
            sdkManager.readSingleUhfTagEpcNearby()

            val success = withTimeoutOrNull(SDK_OPERATION_TIMEOUT_MS) {
                while (isActive && _taggingState.value == TaggingState.READING_INITIAL_EPC) {
                    delay(100)
                }
                _taggingState.value != TaggingState.READING_INITIAL_EPC
            }
            if (success == null && _taggingState.value == TaggingState.READING_INITIAL_EPC) {
                onErrorOccurred("Timeout membaca EPC awal.", TaggingState.PROCESS_FAILED)
            } else if (success == false && _taggingState.value == TaggingState.READING_INITIAL_EPC) {
                onErrorOccurred("Gagal membaca EPC awal (operasi tak selesai).", TaggingState.PROCESS_FAILED)
            }
        }
    }

    /**
     * Memerintahkan alat untuk membaca ID pabrikan (TID) dari tag tertentu.
     * @param epcToFilter Kode EPC tag yang akan dibaca.
     */
    private fun initiateTidReadWithFilter(epcToFilter: String) {
        if (!sdkManager.isDeviceReady("uhf")) {
            onErrorOccurred("Reader UHF tidak siap.", TaggingState.ERROR_SDK)
            return
        }
        _isLoading.value = true
        _taggingState.value = TaggingState.READING_TID_WITH_FILTER
        _statusMessage.value = "Membaca TID dari tag (EPC: $epcToFilter)..."

        sdkOperationJob = viewModelScope.launch {
            sdkManager.readTidUsingEpcFilter(epcToFilterHex = epcToFilter)

            val success = withTimeoutOrNull(SDK_OPERATION_TIMEOUT_MS) {
                while (isActive && _taggingState.value == TaggingState.READING_TID_WITH_FILTER) {
                    delay(100)
                }
                _taggingState.value != TaggingState.READING_TID_WITH_FILTER
            }
            if (success == null && _taggingState.value == TaggingState.READING_TID_WITH_FILTER) {
                onErrorOccurred("Timeout membaca TID (filter).", TaggingState.PROCESS_FAILED)
            } else if (success == false && _taggingState.value == TaggingState.READING_TID_WITH_FILTER) {
                onErrorOccurred("Gagal membaca TID (filter, operasi tak selesai).", TaggingState.PROCESS_FAILED)
            }
        }
    }

    /**
     * Menampilkan pesan rangkuman data buku dan data stiker sebelum benar-benar ditulis.
     */
    private fun promptUserForWriteConfirmation(tidFromTag: String, epcCurrentlyOnTag: String) {
        val book = _currentBook.value
        val targetEpc = targetEpcHexToWrite
        if (book == null || targetEpc == null) {
            onErrorOccurred("Data tidak lengkap untuk konfirmasi penulisan.", TaggingState.PROCESS_FAILED)
            return
        }

        _taggingState.postValue(TaggingState.EPC_CONFIRMED_AWAITING_WRITE)
        val message = StringBuilder()
        message.append("KONFIRMASI PENULISAN TAG:\n")
        message.append("-------------------------------------\n")
        message.append("Buku: ${book.title} (IC: ${book.itemCode})\n\n")
        message.append("Tag RFID Terdeteksi:\n")
        message.append("  TID: $tidFromTag\n")
        message.append("  EPC Saat Ini di Tag: $epcCurrentlyOnTag\n\n")
        message.append("Akan Ditulis dengan EPC Baru:\n")
        message.append("  $targetEpc\n")
        message.append("-------------------------------------\n")

        if (epcCurrentlyOnTag.isNotBlank() && epcCurrentlyOnTag.equals(targetEpc, ignoreCase = true)) {
            message.append("PERHATIAN: EPC tag SAMA dengan target. Tetap tulis ulang?\n\n")
        } else if (epcCurrentlyOnTag.isNotBlank() && !book.rfidTagHex.isNullOrBlank() && !epcCurrentlyOnTag.equals(book.rfidTagHex, ignoreCase = true)) {
            message.append("PERHATIAN: EPC tag ($epcCurrentlyOnTag) BEDA dengan di DB (${book.rfidTagHex}). Tag salah?\n\n")
        } else if (epcCurrentlyOnTag.isBlank() && !book.rfidTagHex.isNullOrBlank()) {
            message.append("INFO: Tag tidak ber-EPC, tapi buku punya data EPC (${book.rfidTagHex}) di DB.\n\n")
        }
        message.append("Lanjutkan Penulisan?")
        _statusMessage.postValue(message.toString())
        _isLoading.postValue(false)
    }

    /**
     * User mengklik "Lanjutkan": Mulai proses menulis identitas buku ke stiker RFID.
     */
    fun userConfirmsWriteOperation() {
        if (_taggingState.value != TaggingState.EPC_CONFIRMED_AWAITING_WRITE) {
            _statusMessage.postValue("State tidak valid untuk memulai penulisan.")
            return
        }
        val finalEpcToWrite = targetEpcHexToWrite
        val tidOfTag = currentTidReadFromTag

        if (finalEpcToWrite == null || tidOfTag == null) {
            onErrorOccurred("EPC target atau TID tag belum siap untuk penulisan.", TaggingState.PROCESS_FAILED)
            return
        }
        Log.i(TAG, "Pengguna mengonfirmasi penulisan. Target EPC: $finalEpcToWrite untuk tag TID: $tidOfTag")
        initiateWriteEpcToTag(finalEpcToWrite, tidOfTag, currentEpcReadFromTagForConfirmation)
    }

    /**
     * Proses internal mengirimkan perintah tulis ke alat pemindai.
     */
    private fun initiateWriteEpcToTag(epcHexTarget: String, tidOfTagToVerify: String, currentEpcFilterOnTag: String?) {
        if (!sdkManager.isDeviceReady("uhf")) {
            onErrorOccurred("Reader UHF tidak siap.", TaggingState.ERROR_SDK)
            return
        }
        _isLoading.value = true
        _taggingState.value = TaggingState.WRITING_EPC
        _statusMessage.value = "Menulis EPC: $epcHexTarget ke tag (TID: $tidOfTagToVerify)..."
        _displayedEpc.value = epcHexTarget

        sdkOperationJob = viewModelScope.launch {
            sdkManager.writeUhfTag(epcDataHex = epcHexTarget)

            val success = withTimeoutOrNull(SDK_OPERATION_TIMEOUT_MS) {
                while (isActive && _taggingState.value == TaggingState.WRITING_EPC) {
                    delay(100)
                }
                _taggingState.value != TaggingState.WRITING_EPC
            }
            if (success == null && _taggingState.value == TaggingState.WRITING_EPC) {
                onErrorOccurred("Timeout saat menulis EPC.", TaggingState.PROCESS_FAILED)
            } else if (success == false && _taggingState.value == TaggingState.WRITING_EPC) {
                onErrorOccurred("Gagal menulis EPC (operasi tak selesai).", TaggingState.PROCESS_FAILED)
            }
        }
    }

    /**
     * Menyimpan informasi stiker RFID yang baru saja ditulis ke dalam database aplikasi.
     */
    private fun saveRfidDataToDatabase(bookToUpdate: BookMaster, epcSuccessfullyWritten: String, tidAssociatedWithWrite: String) {
        _taggingState.value = TaggingState.SAVING_TO_DB
        _statusMessage.value = "Menyimpan data (EPC: $epcSuccessfullyWritten, TID: $tidAssociatedWithWrite)..."
        _isLoading.value = true

        viewModelScope.launch {
            try {
                bookRepository.updateFullRfidDetailsForBook(
                    itemCode = bookToUpdate.itemCode,
                    newRfidTagHex = epcSuccessfullyWritten,
                    newTid = tidAssociatedWithWrite,
                    newPairingStatus = PairingStatus.PAIRED_WRITE_SUCCESS,
                    pairingTimestamp = System.currentTimeMillis()
                )
                val updatedBook = bookRepository.getBookByItemCode(bookToUpdate.itemCode)
                _currentBook.postValue(updatedBook)
                _isLoading.postValue(false)
                _statusMessage.postValue("Data RFID untuk '${updatedBook?.title ?: bookToUpdate.title}' berhasil disimpan!")
                _taggingState.postValue(TaggingState.PROCESS_SUCCESS)
            } catch (e: Exception) {
                Log.e(TAG, "Error menyimpan data RFID ke DB: ${e.message}", e)
                try {
                    bookRepository.updateFullRfidDetailsForBook(
                        itemCode = bookToUpdate.itemCode,
                        newRfidTagHex = bookToUpdate.rfidTagHex,
                        newTid = bookToUpdate.tid,
                        newPairingStatus = PairingStatus.PAIRED_WRITE_FAILED,
                        pairingTimestamp = System.currentTimeMillis()
                    )
                } catch (updateEx: Exception) { /* ignore */ }
                onErrorOccurred("Gagal menyimpan ke DB: ${e.message}", TaggingState.PROCESS_FAILED)
            }
        }
    }

    /**
     * Mengubah kode barcode buku menjadi format kode heksadesimal yang bisa dipahami stiker RFID.
     */
    private fun convertItemCodeToEpcHex(itemCode: String): String? {
        try {
            if (itemCode.isBlank()) return null
            val sanitizedItemCode = itemCode.replace("[^a-zA-Z0-9]".toRegex(), "").uppercase()
            if (sanitizedItemCode.isEmpty()) return null
            val bytesToConvert = sanitizedItemCode.toByteArray(Charsets.US_ASCII).take(12)
            var initialHex = bytesToConvert.joinToString("") { String.format("%02X", it) }
            val targetHexLength = 24 // EPC-96
            if (initialHex.length > targetHexLength) {
                initialHex = initialHex.substring(0, targetHexLength)
            }
            val finalHex = initialHex.padEnd(targetHexLength, '0')
            return if (finalHex.length == targetHexLength) finalHex else null
        } catch (e: Exception) {
            Log.e(TAG, "Error konversi itemCode '$itemCode' ke EPC hex: ${e.message}", e)
            return null
        }
    }

    /**
     * Memulai pemindaian Barcode.
     */
    fun triggerBarcodeScan() {
        Log.d(TAG, "triggerBarcodeScan called. Current isLoading: ${isLoading.value}, Current TaggingState: ${taggingState.value}")

        if (_taggingState.value !in listOf(
                TaggingState.IDLE,
                TaggingState.PROCESS_SUCCESS,
                TaggingState.PROCESS_FAILED,
                TaggingState.ERROR_BOOK_NOT_FOUND,
                TaggingState.ERROR_SDK,
                TaggingState.ERROR_CONVERSION
            )) {
            _statusMessage.postValue("Tidak dapat memulai scan barcode, proses lain sedang berjalan.")
            Log.w(TAG, "triggerBarcodeScan: Cannot start, operation already in progress or invalid state: ${_taggingState.value}")
            return
        }

        if (!sdkManager.isDeviceReady("barcode")) {
            _statusMessage.postValue("Scanner barcode tidak siap.")
            Log.w(TAG, "triggerBarcodeScan: Barcode scanner not ready.")
            return
        }

        _statusMessage.postValue("Mengaktifkan scan barcode...")
        Log.d(TAG, "Requesting SDK to start barcode scan.")
        sdkManager.startBarcodeScan()
    }

    /**
     * Menghapus data sementara agar pencarian baru bersih.
     */
    private fun clearLocalCacheBeforeSearch() {
        _currentBook.value = null
        targetEpcHexToWrite = null
        currentTidReadFromTag = null
        currentEpcReadFromTagForConfirmation = null
        _displayedTid.value = null
        _displayedEpc.value = null
    }

    /**
     * Menghentikan atau membatalkan operasi penandaan yang sedang jalan.
     */
    fun cancelCurrentOperation() {
        sdkOperationJob?.cancel()
        _isLoading.postValue(false)
        sdkManager.stopUhfOperation()
        if (sdkManager.isBarcodeDeviceScanning) sdkManager.stopBarcodeScan()

        val bookCurrentlySelected = _currentBook.value != null
        Log.i(TAG, "Operasi dibatalkan pengguna. State: ${_taggingState.value}. Buku dipilih: $bookCurrentlySelected")

        if (bookCurrentlySelected && targetEpcHexToWrite != null) {
            val book = _currentBook.value!!
            if (book.rfidTagHex.isNullOrBlank() || book.pairingStatus == PairingStatus.NOT_PAIRED || book.pairingStatus == PairingStatus.PAIRING_FAILED) {
                _taggingState.postValue(TaggingState.BOOK_FOUND_UNTAGGED)
                _statusMessage.postValue("Dibatalkan. Buku '${book.title}' siap ditag.")
            } else {
                _taggingState.postValue(TaggingState.BOOK_FOUND_ALREADY_TAGGED)
                _statusMessage.postValue("Dibatalkan. Buku '${book.title}' sudah punya RFID.")
            }
        } else {
            clearProcessAndPrepareForNext("Operasi dibatalkan. Scan barcode buku.")
        }
    }

    /**
     * Mereset layar sepenuhnya untuk proses buku berikutnya.
     */
    fun clearProcessAndPrepareForNext(resetMessage: String? = "Silakan scan barcode buku berikutnya.") {
        sdkOperationJob?.cancel()
        sdkManager.stopUhfOperation()
        if (sdkManager.isBarcodeDeviceScanning) sdkManager.stopBarcodeScan()
        clearLocalCacheBeforeSearch()
        _statusMessage.value = resetMessage
        _taggingState.value = TaggingState.IDLE
        _isLoading.value = false
    }

    /**
     * Fungsi yang jalan saat layar ditutup: Melepas semua pendengar agar aplikasi tidak boros memori.
     */
    override fun onCleared() {
        super.onCleared()
        Log.d(TAG, "BookTaggingViewModel onCleared.")
        sdkOperationJob?.cancel()
        sdkManager.onBarcodeScanned = null
        sdkManager.onTagReadTidSuccess = null
        sdkManager.onTagReadTidFailed = null
        sdkManager.onSingleUhfTagEpcRead = null
        sdkManager.onSingleUhfTagReadFailed = null
        sdkManager.onTagWriteSuccess = null
        sdkManager.onTagWriteFailed = null
        sdkManager.onError = null
        sdkManager.onUhfInventoryFinished = null
        sdkManager.onUhfOperationStopped = null
    }
}