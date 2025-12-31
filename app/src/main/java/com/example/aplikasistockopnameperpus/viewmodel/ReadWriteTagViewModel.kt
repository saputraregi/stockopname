/**
 * @file ReadWriteTagViewModel.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief "Manajer Operasi Tag": Mengelola proses membaca, menulis, dan mengunci tag RFID secara mandiri.
 *
 * @description
 * ViewModel ini adalah pusat kendali untuk fitur "Read/Write Tag". Berbeda dengan fitur penandaan buku,
 * fitur ini bekerja secara independen untuk memanipulasi tag RFID apa pun yang ada di dekat alat.
 *
 * Fungsi utama meliputi:
 * 1. Membaca tag RFID secara tunggal maupun terus-menerus (kontinu).
 * 2. Mengubah identitas (EPC) yang ada di dalam tag RFID.
 * 3. Mengunci keamanan tag (Lock) agar data di dalamnya tidak bisa diubah tanpa izin.
 * 4. Mengirimkan data hasil pindaian ke komputer (PC) secara real-time.
 *
 * ViewModel ini memastikan semua perintah ke perangkat keras dijalankan dengan aman dan
 * statusnya dikabarkan kembali ke tampilan layar (UI).
 */

package com.example.aplikasistockopnameperpus.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.example.aplikasistockopnameperpus.R
import com.example.aplikasistockopnameperpus.MyApplication
import com.example.aplikasistockopnameperpus.sdk.ChainwaySDKManager
import com.example.aplikasistockopnameperpus.data.repository.BookRepository
import com.example.aplikasistockopnameperpus.util.RealtimeStreamManager
import kotlinx.coroutines.launch

/**
 * Kelas pengelola logika untuk layar Read/Write Tag.
 */
class ReadWriteTagViewModel(application: Application) : AndroidViewModel(application) {

    /** Akses ke fitur perangkat keras pemindai. */
    private val sdkManager: ChainwaySDKManager = (application as MyApplication).sdkManager

    /** Gudang data buku untuk mencari informasi berdasarkan kode RFID. */
    private val bookRepository: BookRepository = (application as MyApplication).bookRepository

    /** Akses ke fitur pengiriman data jarak jauh ke PC. */
    private val realtimeStreamManager: RealtimeStreamManager = (application as MyApplication).realtimeStreamManager

    /** Penyimpanan sementara untuk mencegah pengiriman kode RFID yang sama berulang kali ke PC. */
    private val sentEpcCache = mutableSetOf<String>()

    // --- LiveData: Jendela informasi yang dipantau oleh tampilan (UI) ---

    private val _lastReadEpc = MutableLiveData<String?>()
    /** Kode RFID (EPC) terakhir yang berhasil dibaca. */
    val lastReadEpc: LiveData<String?> = _lastReadEpc

    private val _continuousEpcList = MutableLiveData<Set<String>>(emptySet())
    /** Daftar seluruh kode RFID unik yang terkumpul selama pemindaian terus-menerus. */
    val continuousEpcList: LiveData<Set<String>> = _continuousEpcList

    private val _isReadingContinuous = MutableLiveData(false)
    /** Status apakah alat sedang dalam mode memindai terus-menerus. */
    val isReadingContinuous: LiveData<Boolean> = _isReadingContinuous

    private val _readError = MutableLiveData<String?>()
    /** Pesan kesalahan jika terjadi gangguan saat membaca tag. */
    val readError: LiveData<String?> = _readError

    private val _targetTagEpc = MutableLiveData<String?>()
    /** Kode RFID dari tag spesifik yang akan dijadikan target operasi tulis atau kunci. */
    val targetTagEpc: LiveData<String?> = _targetTagEpc

    private val _writeStatus = MutableLiveData<Pair<Boolean, String?>>()
    /** Status hasil penulisan tag (Benar/Salah, Pesan Keterangan). */
    val writeStatus: LiveData<Pair<Boolean, String?>> = _writeStatus

    private val _lockStatus = MutableLiveData<Pair<Boolean, String?>>()
    /** Status hasil penguncian tag (Benar/Salah, Pesan Keterangan). */
    val lockStatus: LiveData<Pair<Boolean, String?>> = _lockStatus

    private val _isLoading = MutableLiveData<Boolean>(false)
    /** Status apakah sistem sedang sibuk memproses perintah. */
    val isLoading: LiveData<Boolean> = _isLoading

    private val _isReaderReady = MutableLiveData<Boolean>(sdkManager.isDeviceReady("uhf"))
    /** Status apakah perangkat pemindai RFID siap digunakan. */
    val isReaderReady: LiveData<Boolean> = _isReaderReady


    /**
     * Inisialisasi: Menghubungkan pendengar data ke perangkat keras saat layar disiapkan.
     */
    init {
        Log.d(TAG, "ViewModel initialized. Setting up SDK listeners.")
        setupSdkListeners()
        _isReaderReady.postValue(sdkManager.isDeviceReady("uhf"))
    }

    /**
     * Menyiapkan saluran komunikasi data dari perangkat keras ke aplikasi.
     * Mengatur apa yang harus dilakukan aplikasi jika tag terbaca, gagal tulis, atau alat terputus.
     */
    private fun setupSdkListeners() {
        // Mendengarkan perubahan koneksi alat (Terhubung atau Terputus)
        sdkManager.onDeviceStatusChanged = { isConnected, deviceType ->
            if (deviceType == "UHF") {
                _isReaderReady.postValue(isConnected)
                if (!isConnected) {
                    stopAllOperationsAndNotify(getApplication<Application>().getString(R.string.error_reader_disconnected))
                }
            }
        }

        // Menangani tag yang masuk saat pemindaian massal (Kontinu)
        sdkManager.onUhfTagScanned = { epc ->
            sendItemCodeToPc(epc)
            if (_isReadingContinuous.value == true) {
                _lastReadEpc.postValue(epc)
                val currentList = _continuousEpcList.value?.toMutableSet() ?: mutableSetOf()
                if (currentList.add(epc)) {
                    _continuousEpcList.postValue(currentList)
                }
            }
        }

        // Menangani hasil saat alat diperintahkan membaca satu tag terdekat
        sdkManager.onSingleUhfTagEpcRead = { epc, tid ->
            sendItemCodeToPc(epc)
            _isLoading.postValue(false)

            // Cek apakah pembacaan ini untuk tujuan menulis ulang atau hanya sekadar cek
            if (_targetTagEpc.value == getApplication<Application>().getString(R.string.status_membaca_target)) {
                _targetTagEpc.postValue(epc)
                val message = if (!tid.isNullOrBlank()) {
                    getApplication<Application>().getString(R.string.status_target_tag_found_with_tid, epc, tid)
                } else {
                    getApplication<Application>().getString(R.string.status_target_tag_found, epc)
                }
                _writeStatus.postValue(Pair(true, message))
            } else if (_isReadingContinuous.value == false) {
                _lastReadEpc.postValue(epc)
            }
            _isReadingContinuous.postValue(false)
        }

        // Menangani jika pembacaan tunggal gagal
        sdkManager.onSingleUhfTagReadFailed = { errorMessage ->
            _isLoading.postValue(false)
            _isReadingContinuous.postValue(false)
            if (_targetTagEpc.value == getApplication<Application>().getString(R.string.status_membaca_target)) {
                _targetTagEpc.postValue(null)
                _writeStatus.postValue(Pair(false, getApplication<Application>().getString(R.string.error_failed_to_read_target_tag, errorMessage)))
            } else {
                _lastReadEpc.postValue(null)
                _readError.postValue(getApplication<Application>().getString(R.string.error_failed_to_read_single_tag, errorMessage))
            }
        }

        // Memberitahu aplikasi bahwa proses pemindaian massal telah selesai
        sdkManager.onUhfInventoryFinished = {
            _isReadingContinuous.postValue(false)
            _isLoading.postValue(false)
            if (_lastReadEpc.value == getApplication<Application>().getString(R.string.status_membaca)) {
                _lastReadEpc.postValue(
                    if (_continuousEpcList.value.isNullOrEmpty()) {
                        getApplication<Application>().getString(R.string.status_no_tags_found_after_scan)
                    } else {
                        getApplication<Application>().getString(R.string.uhf_scan_stopped)
                    }
                )
            }
        }

        // Menangani error umum dari perangkat keras
        sdkManager.onError = { errorMessage ->
            _isLoading.postValue(false)
            if (_isReadingContinuous.value == true) _isReadingContinuous.postValue(false)

            val genericSdkError = getApplication<Application>().getString(R.string.sdk_error_prefix, errorMessage)
            _readError.postValue(genericSdkError)
            _writeStatus.postValue(Pair(false, genericSdkError))
            _lockStatus.postValue(Pair(false, genericSdkError))
        }

        // Menangani sukses penulisan identitas baru ke tag
        sdkManager.onTagWriteSuccess = { writtenEpc ->
            _isLoading.postValue(false)
            _writeStatus.postValue(Pair(true, getApplication<Application>().getString(R.string.status_write_epc_success, writtenEpc)))
            _targetTagEpc.postValue(writtenEpc)
            _lastReadEpc.postValue(writtenEpc)
        }

        // Menangani gagal penulisan ke tag
        sdkManager.onTagWriteFailed = { error ->
            _isLoading.postValue(false)
            _writeStatus.postValue(Pair(false, getApplication<Application>().getString(R.string.error_write_epc_failed, error)))
        }

        // Menangani sukses penguncian memori tag
        sdkManager.onTagLockSuccess = {
            _isLoading.postValue(false)
            _lockStatus.postValue(Pair(true, getApplication<Application>().getString(R.string.status_lock_tag_success)))
        }

        // Menangani gagal penguncian memori tag
        sdkManager.onTagLockFailed = { error ->
            _isLoading.postValue(false)
            _lockStatus.postValue(Pair(false, getApplication<Application>().getString(R.string.error_lock_tag_failed, error)))
        }

        // Callback saat alat resmi berhenti beroperasi
        sdkManager.onUhfOperationStopped = {
            if (_isLoading.value == true) _isLoading.postValue(false)
            if (_isReadingContinuous.value == true) _isReadingContinuous.postValue(false)
            Log.d(TAG, "onUhfOperationStopped: State Reset")
        }
    }

    /**
     * Mengirimkan informasi buku yang terbaca ke komputer (PC) melalui jalur internet/lokal.
     * @param epc Kode RFID yang terbaca.
     */
    private fun sendItemCodeToPc(epc: String) {
        if (sentEpcCache.contains(epc)){
            return
        }
        viewModelScope.launch {
            try {
                val book = bookRepository.findBookByEpc(epc)
                book?.let {
                    realtimeStreamManager.sendData(it.itemCode)
                    Log.i(TAG, "Streaming: ${it.itemCode}")
                    sentEpcCache.add(epc)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error streaming data", e)
            }
        }
    }

    /**
     * Menghentikan paksa semua kegiatan alat pemindai dan mereset tampilan layar.
     * @param errorMessage Pesan yang akan ditampilkan saat alat dipaksa berhenti.
     */
    private fun stopAllOperationsAndNotify(errorMessage: String) {
        sdkManager.stopUhfOperation()
        _isReadingContinuous.postValue(false)
        _isLoading.postValue(false)
        _readError.postValue(errorMessage)
        _writeStatus.postValue(Pair(false, errorMessage))
        _lockStatus.postValue(Pair(false, errorMessage))
        _lastReadEpc.postValue(null)
        _targetTagEpc.postValue(null)
        _continuousEpcList.postValue(emptySet())
    }

    /**
     * Memulai proses pembacaan tag RFID.
     * @param continuous Jika 'true', alat akan memindai terus-menerus. Jika 'false', hanya baca satu tag terdekat.
     */
    fun startReading(continuous: Boolean) {
        if (_isReaderReady.value != true) {
            _readError.postValue(getApplication<Application>().getString(R.string.reader_not_ready))
            return
        }
        if (_isLoading.value == true) {
            _readError.postValue(getApplication<Application>().getString(R.string.error_operation_in_progress))
            return
        }

        _isLoading.postValue(true)
        _isReadingContinuous.postValue(continuous)
        _lastReadEpc.postValue(getApplication<Application>().getString(R.string.status_membaca))
        _readError.postValue(null)
        _targetTagEpc.postValue(null)
        _writeStatus.postValue(Pair(false, null))
        _lockStatus.postValue(Pair(false, null))

        if (continuous) {
            sentEpcCache.clear()
            _continuousEpcList.value = emptySet()
            Log.d(TAG, "Starting Inventory Mode")
            sdkManager.startUhfInventory()
        } else {
            sentEpcCache.clear()
            Log.d(TAG, "Starting Single Read Mode")
            sdkManager.readSingleUhfTagEpcNearby()
        }
    }

    /**
     * Memerintahkan alat pemindai untuk berhenti bekerja saat ini juga.
     */
    fun stopContinuousReading() {
        if (_isReadingContinuous.value == true || _isLoading.value == true) {
            Log.d(TAG, "Stopping Operation")
            sdkManager.stopUhfOperation()
        } else {
            Log.d(TAG, "Stop called but system is already idle.")
        }
    }

    /**
     * Mencari dan mengidentifikasi satu tag RFID yang akan dijadikan target untuk diubah isinya (ditulis).
     */
    fun readTargetTagForWrite() {
        if (_isReaderReady.value != true) {
            _writeStatus.postValue(Pair(false, getApplication<Application>().getString(R.string.reader_not_ready)))
            _targetTagEpc.postValue(null)
            return
        }
        if (_isLoading.value == true) {
            _writeStatus.postValue(Pair(false, getApplication<Application>().getString(R.string.error_operation_in_progress)))
            return
        }

        _isLoading.postValue(true)
        _isReadingContinuous.postValue(false)
        _targetTagEpc.postValue(getApplication<Application>().getString(R.string.status_membaca_target))
        _writeStatus.postValue(Pair(false, null))
        _readError.postValue(null)
        _lastReadEpc.postValue(null)
        _lockStatus.postValue(Pair(false, null))

        sdkManager.readSingleUhfTagEpcNearby()
    }

    /**
     * Melakukan penulisan kode identitas baru ke dalam memori tag RFID.
     * @param targetEpcFilter Kode RFID saat ini (sebagai target).
     * @param newEpcHex Kode RFID baru yang ingin dimasukkan (harus 24 karakter).
     * @param accessPasswordHex Kata sandi akses tag (default: 00000000).
     */
    fun writeEpcToTag(targetEpcFilter: String?, newEpcHex: String, accessPasswordHex: String) {
        if (_isReaderReady.value != true) {
            _writeStatus.postValue(Pair(false, getApplication<Application>().getString(R.string.reader_not_ready)))
            return
        }

        val actualTargetEpcForFilter = targetEpcFilter ?: _targetTagEpc.value

        if (newEpcHex.isBlank() || newEpcHex.length != 24 || !newEpcHex.matches(Regex("^[0-9A-Fa-f]*$"))) {
            _writeStatus.postValue(Pair(false, getApplication<Application>().getString(R.string.error_invalid_epc_format_specific_length, 24)))
            return
        }
        if (_isLoading.value == true) {
            _writeStatus.postValue(Pair(false, getApplication<Application>().getString(R.string.error_operation_in_progress)))
            return
        }

        _isLoading.postValue(true)
        _writeStatus.postValue(Pair(false, getApplication<Application>().getString(R.string.status_writing_epc, newEpcHex)))

        sdkManager.writeUhfTag(
            epcDataHex = newEpcHex,
            currentEpcFilter = actualTargetEpcForFilter,
            passwordAccess = accessPasswordHex.ifEmpty { "00000000" }
        )
    }

    /**
     * Mengunci memori tag RFID agar tidak bisa diubah-ubah lagi di kemudian hari.
     * @param targetEpcFilter Kode RFID tag yang akan dikunci.
     * @param accessPasswordHex Kata sandi akses penguncian.
     * @param lockBankInt Area memori yang akan dikunci.
     * @param lockActionInt Jenis tindakan penguncian (misal: Permanen).
     */
    fun lockTagMemory(
        targetEpcFilter: String?,
        accessPasswordHex: String,
        lockBankInt: Int,
        lockActionInt: Int
    ) {
        if (_isReaderReady.value != true) {
            _lockStatus.postValue(Pair(false, getApplication<Application>().getString(R.string.reader_not_ready)))
            return
        }

        val actualTargetEpcForLock = targetEpcFilter ?: _targetTagEpc.value

        if (actualTargetEpcForLock.isNullOrEmpty()) {
            _lockStatus.postValue(Pair(false, getApplication<Application>().getString(R.string.error_no_target_epc_for_lock)))
            return
        }
        if (_isLoading.value == true) {
            _lockStatus.postValue(Pair(false, getApplication<Application>().getString(R.string.error_operation_in_progress)))
            return
        }

        _isLoading.postValue(true)
        _lockStatus.postValue(Pair(false, getApplication<Application>().getString(R.string.status_locking_tag)))

        sdkManager.lockUhfTag(
            targetEpc = actualTargetEpcForLock,
            passwordAccess = accessPasswordHex.ifEmpty { "00000000" },
            lockBank = lockBankInt,
            lockAction = lockActionInt
        )
    }

    /**
     * Membersihkan daftar pindaian massal yang ada di layar.
     */
    fun clearContinuousListFromUI() {
        _continuousEpcList.postValue(emptySet())
        Log.d(TAG, "Continuous list cleared.")
    }

    /**
     * Fungsi pembersihan otomatis saat layar ditutup.
     * Mematikan alat pemindai dan melepas semua pendengar data agar tidak membebani memori HP.
     */
    override fun onCleared() {
        super.onCleared()
        Log.d(TAG, "ViewModel Cleared. Cleaning resources.")
        sdkManager.stopUhfOperation()

        sdkManager.onDeviceStatusChanged = null
        sdkManager.onUhfTagScanned = null
        sdkManager.onSingleUhfTagEpcRead = null
        sdkManager.onSingleUhfTagReadFailed = null
        sdkManager.onUhfInventoryFinished = null
        sdkManager.onError = null
        sdkManager.onTagWriteSuccess = null
        sdkManager.onTagWriteFailed = null
        sdkManager.onTagLockSuccess = null
        sdkManager.onTagLockFailed = null
        sdkManager.onUhfOperationStopped = null
    }

    companion object {
        private const val TAG = "RWTViewModel"
    }
}