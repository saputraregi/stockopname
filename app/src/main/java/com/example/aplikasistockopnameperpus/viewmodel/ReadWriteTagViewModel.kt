package com.example.aplikasistockopnameperpus.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
// import androidx.lifecycle.viewModelScope // Tidak digunakan secara langsung di sini
import com.example.aplikasistockopnameperpus.R
import com.example.aplikasistockopnameperpus.MyApplication
import com.example.aplikasistockopnameperpus.sdk.ChainwaySDKManager
import com.example.aplikasistockopnameperpus.data.repository.BookRepository // Import baru
import com.example.aplikasistockopnameperpus.util.RealtimeStreamManager // Import baru
import kotlinx.coroutines.launch // Pastikan import ini ada

/**
 * ViewModel untuk fungsionalitas Baca, Tulis, dan Kunci Tag RFID.
 *
 * ViewModel ini mengelola semua logika bisnis dan state UI yang terkait dengan interaksi
 * langsung dengan tag UHF, seperti:
 * - Membaca EPC tag tunggal atau secara kontinu (inventory).
 * - Menargetkan tag spesifik untuk operasi lebih lanjut.
 * - Menulis data EPC baru ke tag.
 * - Mengunci (lock) memory bank pada tag.
 *
 * Ia berkomunikasi dengan [ChainwaySDKManager] untuk semua operasi perangkat keras
 * dan mengekspos hasilnya ke UI melalui [LiveData].
 *
 * @param application Instance [Application] untuk mengakses singleton seperti repository dan SDK manager.
 */
class ReadWriteTagViewModel(application: Application) : AndroidViewModel(application) {

    /** Instance SDK Manager untuk kontrol perangkat keras UHF. */
    private val sdkManager: ChainwaySDKManager = (application as MyApplication).sdkManager
    /** Instance Repository untuk mengakses data buku dari database lokal. */
    private val bookRepository: BookRepository = (application as MyApplication).bookRepository
    /** Instance untuk mengirim data real-time ke PC. */
    private val realtimeStreamManager: RealtimeStreamManager = (application as MyApplication).realtimeStreamManager
    /** Cache untuk EPC yang sudah dikirim ke PC untuk menghindari duplikasi. */
    private val sentEpcCache = mutableSetOf<String>()

    // === LiveData untuk UI ===
    /** [LiveData] privat untuk EPC terakhir yang berhasil dibaca dalam mode tunggal. */
    private val _lastReadEpc = MutableLiveData<String?>()
    /** [LiveData] publik, diekspos ke UI untuk menampilkan EPC terakhir yang dibaca. */
    val lastReadEpc: LiveData<String?> = _lastReadEpc

    /** [LiveData] privat yang berisi set EPC unik yang terkumpul selama pembacaan kontinu. */
    private val _continuousEpcList = MutableLiveData<Set<String>>(emptySet())
    /** [LiveData] publik untuk daftar EPC yang dibaca secara kontinu. */
    val continuousEpcList: LiveData<Set<String>> = _continuousEpcList

    /** [LiveData] privat yang menandakan apakah mode pembacaan kontinu sedang aktif. */
    private val _isReadingContinuous = MutableLiveData(false)
    /** [LiveData] publik untuk status pembacaan kontinu. */
    val isReadingContinuous: LiveData<Boolean> = _isReadingContinuous

    /** [LiveData] privat untuk pesan error yang terkait dengan operasi pembacaan. */
    private val _readError = MutableLiveData<String?>()
    /** [LiveData] publik untuk menampilkan pesan error pembacaan di UI. */
    val readError: LiveData<String?> = _readError

    /** [LiveData] privat untuk EPC dari tag yang ditargetkan untuk operasi tulis/kunci. */
    private val _targetTagEpc = MutableLiveData<String?>() // EPC dari tag yang dibaca untuk operasi tulis/lock
    /** [LiveData] publik untuk EPC tag target. */
    val targetTagEpc: LiveData<String?> = _targetTagEpc

    /** [LiveData] privat untuk status operasi tulis (sukses/gagal, pesan). */
    private val _writeStatus = MutableLiveData<Pair<Boolean, String?>>() // Status operasi tulis (sukses/gagal, pesan)
    /** [LiveData] publik untuk status operasi tulis. */
    val writeStatus: LiveData<Pair<Boolean, String?>> = _writeStatus

    /** [LiveData] privat untuk status operasi kunci (lock). */
    private val _lockStatus = MutableLiveData<Pair<Boolean, String?>>() // Status operasi lock
    /** [LiveData] publik untuk status operasi kunci. */
    val lockStatus: LiveData<Pair<Boolean, String?>> = _lockStatus

    /** [LiveData] privat yang menandakan apakah ada operasi SDK yang sedang berjalan. */
    private val _isLoading = MutableLiveData<Boolean>(false)
    /** [LiveData] publik untuk menampilkan/menyembunyikan indikator loading. */
    val isLoading: LiveData<Boolean> = _isLoading

    /** [LiveData] privat untuk status koneksi reader UHF. */
    private val _isReaderReady = MutableLiveData<Boolean>(sdkManager.isDeviceReady("uhf"))
    /** [LiveData] publik untuk status koneksi reader. */
    val isReaderReady: LiveData<Boolean> = _isReaderReady


    /**
     * Blok inisialisasi ViewModel.
     * Mengatur listener untuk callback dari SDK dan memperbarui status awal reader.
     */
    init {
        Log.d(TAG, "ViewModel initialized. Setting up SDK listeners.")
        setupSdkListeners()
        _isReaderReady.postValue(sdkManager.isDeviceReady("uhf")) // Update awal
    }

    /**
     * Mengatur semua listener (callback) dari [ChainwaySDKManager].
     * Ini adalah jembatan antara event dari perangkat keras dan logika di ViewModel.
     */
    private fun setupSdkListeners() {
        sdkManager.onDeviceStatusChanged = { isConnected, deviceType ->
            if (deviceType == "UHF") {
                _isReaderReady.postValue(isConnected)
                if (!isConnected) {
                    stopAllOperationsAndNotify(getApplication<Application>().getString(R.string.error_reader_disconnected))
                }
            }
        }

        sdkManager.onUhfTagScanned = { epc -> // Untuk inventory kontinu
            sendItemCodeToPc(epc)
            if (_isReadingContinuous.value == true) {
                _lastReadEpc.postValue(epc)
                val currentList = _continuousEpcList.value?.toMutableSet() ?: mutableSetOf()
                if (currentList.add(epc)) {
                    _continuousEpcList.postValue(currentList)
                }
            }
        }

        // Callback dari readSingleUhfTagEpcNearby()
        sdkManager.onSingleUhfTagEpcRead = { epc, tid -> // tid bisa null
            sendItemCodeToPc(epc)
            _isLoading.postValue(false)
            // Cek apakah ini hasil dari readTargetTagForWrite atau startReading(false)
            if (_targetTagEpc.value == getApplication<Application>().getString(R.string.status_membaca_target)) {
                _targetTagEpc.postValue(epc)
                // Jika Anda ingin juga menampilkan TID yang terbaca bersamaan (jika ada) saat membaca target:
                val message = if (!tid.isNullOrBlank()) {
                    getApplication<Application>().getString(R.string.status_target_tag_found_with_tid, epc, tid)
                } else {
                    getApplication<Application>().getString(R.string.status_target_tag_found, epc)
                }
                _writeStatus.postValue(Pair(true, message)) // Pesan sukses untuk UI Write
            } else if (_isReadingContinuous.value == false) { // Hasil dari startReading(false)
                _lastReadEpc.postValue(epc)
                // Jika ingin menampilkan TID juga di UI Read Fragment:
                // _readError.postValue("TID: $tid") // Contoh, sesuaikan dengan UI Anda
            }
            _isReadingContinuous.postValue(false) // Pastikan ini disetel false untuk operasi baca tunggal
        }

        sdkManager.onSingleUhfTagReadFailed = { errorMessage ->
            _isLoading.postValue(false)
            _isReadingContinuous.postValue(false) // Pastikan ini disetel false
            if (_targetTagEpc.value == getApplication<Application>().getString(R.string.status_membaca_target)) {
                _targetTagEpc.postValue(null)
                _writeStatus.postValue(Pair(false, getApplication<Application>().getString(R.string.error_failed_to_read_target_tag, errorMessage)))
            } else { // Gagal saat startReading(false)
                _lastReadEpc.postValue(null)
                _readError.postValue(getApplication<Application>().getString(R.string.error_failed_to_read_single_tag, errorMessage))
            }
        }

        sdkManager.onUhfInventoryFinished = { // Untuk inventory kontinu
            _isReadingContinuous.postValue(false)
            _isLoading.postValue(false)
            // Logika untuk _lastReadEpc setelah inventory stop:
            if (_lastReadEpc.value == getApplication<Application>().getString(R.string.status_membaca)) { // Jika "Membaca..."
                _lastReadEpc.postValue(
                    if (_continuousEpcList.value.isNullOrEmpty()) {
                        getApplication<Application>().getString(R.string.status_no_tags_found_after_scan) // "Tidak ada tag ditemukan"
                    } else {
                        // Jika ada item, _lastReadEpc sudah berisi EPC terakhir.
                        // Mungkin tidak perlu mengubahnya, atau tampilkan pesan "Dihentikan".
                        getApplication<Application>().getString(R.string.uhf_scan_stopped)
                    }
                )
            }
            // Jika sudah ada EPC yang terbaca, _lastReadEpc tidak diubah di sini, biarkan EPC terakhir.
        }

        sdkManager.onError = { errorMessage ->
            _isLoading.postValue(false)
            if (_isReadingContinuous.value == true) _isReadingContinuous.postValue(false)

            // Berikan pesan error yang lebih spesifik jika memungkinkan,
            // atau biarkan Fragment yang menentukan konteks errornya.
            val genericSdkError = getApplication<Application>().getString(R.string.sdk_error_prefix, errorMessage)
            _readError.postValue(genericSdkError)
            _writeStatus.postValue(Pair(false, genericSdkError))
            _lockStatus.postValue(Pair(false, genericSdkError))
        }

        sdkManager.onTagWriteSuccess = { writtenEpc ->
            _isLoading.postValue(false)
            _writeStatus.postValue(Pair(true, getApplication<Application>().getString(R.string.status_write_epc_success, writtenEpc)))
            _targetTagEpc.postValue(writtenEpc) // EPC target sekarang adalah yang baru ditulis
            _lastReadEpc.postValue(writtenEpc) // Update juga lastReadEpc
        }

        sdkManager.onTagWriteFailed = { error ->
            _isLoading.postValue(false)
            _writeStatus.postValue(Pair(false, getApplication<Application>().getString(R.string.error_write_epc_failed, error)))
        }

        sdkManager.onTagLockSuccess = {
            _isLoading.postValue(false)
            _lockStatus.postValue(Pair(true, getApplication<Application>().getString(R.string.status_lock_tag_success)))
        }

        sdkManager.onTagLockFailed = { error ->
            _isLoading.postValue(false)
            _lockStatus.postValue(Pair(false, getApplication<Application>().getString(R.string.error_lock_tag_failed, error)))
        }

        sdkManager.onUhfOperationStopped = {
            // Ini adalah callback umum. Pastikan state loading dan reading direset.
            if (_isLoading.value == true) _isLoading.postValue(false)
            if (_isReadingContinuous.value == true) _isReadingContinuous.postValue(false)
            Log.d(TAG, "onUhfOperationStopped: isLoading=${_isLoading.value}, isReadingContinuous=${_isReadingContinuous.value}")
        }
    }

    /**
     * Mengirim item code dari buku yang EPC-nya dipindai ke PC melalui [RealtimeStreamManager].
     * Menggunakan cache untuk memastikan EPC yang sama tidak dikirim berulang kali.
     * @param epc EPC yang dipindai.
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
                    Log.i(TAG, "Mengirim item_code '${it.itemCode}' dari EPC '$epc' ke PC.")
                    sentEpcCache.add(epc)
                } ?: Log.w(TAG, "EPC '$epc' tidak ditemukan di DB, tidak ada data dikirim ke PC.")
            } catch (e: Exception) {
                Log.e(TAG, "Error mencari EPC untuk streaming.", e)
            }
        }
    }

    /**
     * Menghentikan semua operasi SDK yang sedang berjalan dan mereset state UI.
     * Biasanya dipanggil saat reader terputus koneksinya.
     * @param errorMessage Pesan error yang akan ditampilkan di UI.
     */
    private fun stopAllOperationsAndNotify(errorMessage: String) {
        sdkManager.stopUhfOperation()
        _isReadingContinuous.postValue(false)
        _isLoading.postValue(false)
        _readError.postValue(errorMessage)
        _writeStatus.postValue(Pair(false, errorMessage))
        _lockStatus.postValue(Pair(false, errorMessage))
        _lastReadEpc.postValue(null) // Reset EPC terakhir
        _targetTagEpc.postValue(null) // Reset target
        _continuousEpcList.postValue(emptySet()) // Kosongkan daftar kontinu
    }

    /**
     * Memulai operasi pembacaan tag RFID.
     * @param continuous `true` untuk memulai pembacaan kontinu (inventory), `false` untuk membaca satu tag terdekat.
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
        _targetTagEpc.postValue(null) // Reset target jika memulai pembacaan umum
        _writeStatus.postValue(Pair(false, null)) // Reset status tulis
        _lockStatus.postValue(Pair(false, null)) // Reset status lock

        if (continuous) {
            sentEpcCache.clear() // Clear cache setiap kali memulai kontinu
            _continuousEpcList.value = emptySet()
            Log.d(TAG, "Starting continuous reading (inventory) via SDK.")
            sdkManager.startUhfInventory()
        } else { // Baca Tunggal EPC
            sentEpcCache.clear() // Clear cache setiap kali memulai tunggal
            Log.d(TAG, "Starting single EPC read (nearby) via SDK.")
            sdkManager.readSingleUhfTagEpcNearby()
            // Hasil akan ditangani oleh onSingleUhfTagEpcRead / onSingleUhfTagReadFailed
        }
    }

    /**
     * Menghentikan operasi pembacaan kontinu yang sedang berjalan.
     */
    fun stopContinuousReading() {
        // Hanya hentikan jika memang sedang membaca (baik kontinu maupun proses loading lainnya)
        if (_isReadingContinuous.value == true || _isLoading.value == true) {
            Log.d(TAG, "Stopping read operation via SDK.")
            sdkManager.stopUhfOperation()
            // State _isReadingContinuous dan _isLoading akan diupdate oleh callback SDK
            // (onUhfInventoryFinished atau onUhfOperationStopped)
        } else {
            Log.d(TAG, "StopContinuousReading called, but not actively reading or loading.")
        }
    }

    /**
     * Membaca satu tag terdekat secara spesifik untuk dijadikan target
     * operasi tulis (write) atau kunci (lock).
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
        _isReadingContinuous.postValue(false) // Ini bukan pembacaan kontinu
        _targetTagEpc.postValue(getApplication<Application>().getString(R.string.status_membaca_target))
        _writeStatus.postValue(Pair(false, null))
        _readError.postValue(null)
        _lastReadEpc.postValue(null)
        _lockStatus.postValue(Pair(false, null))

        Log.d(TAG, "Reading target tag for write operation via SDK.")
        sdkManager.readSingleUhfTagEpcNearby()
        // Hasil akan ditangani oleh onSingleUhfTagEpcRead / onSingleUhfTagReadFailed
    }

    /**
     * Menulis data EPC baru ke tag RFID.
     * @param targetEpcFilter EPC dari tag target (opsional, jika null akan menulis ke tag terdekat).
     * @param newEpcHex Data EPC baru dalam format Heksadesimal (harus 24 karakter).
     * @param accessPasswordHex Password akses dalam format Heksadesimal (default "00000000").
     */
    fun writeEpcToTag(targetEpcFilter: String?, newEpcHex: String, accessPasswordHex: String) {
        if (_isReaderReady.value != true) {
            _writeStatus.postValue(Pair(false, getApplication<Application>().getString(R.string.reader_not_ready)))
            return
        }

        // Gunakan targetEpcFilter jika ada, jika tidak, gunakan _targetTagEpc.value
        // Jika keduanya null/kosong, SDK Manager akan menulis ke tag terdekat (jika currentEpcFilter null)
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
        Log.d(TAG, "Writing EPC '$newEpcHex' to target (filter: '$actualTargetEpcForFilter') via SDK.")

        sdkManager.writeUhfTag(
            epcDataHex = newEpcHex,
            currentEpcFilter = actualTargetEpcForFilter, // Teruskan filter yang sudah ditentukan
            passwordAccess = accessPasswordHex.ifEmpty { "00000000" }
        )
        // Hasilnya akan ditangani oleh onTagWriteSuccess / onTagWriteFailed
    }

    /**
     * Mengunci memory bank pada tag RFID target.
     * @param targetEpcFilter EPC dari tag yang akan dikunci (wajib).
     * @param accessPasswordHex Password akses dalam format Heksadesimal.
     * @param lockBankInt Kode integer untuk memory bank yang akan dikunci.
     * @param lockActionInt Kode integer untuk tipe kunci yang akan diterapkan.
     */
    fun lockTagMemory(
        targetEpcFilter: String?, // EPC tag yang akan di-lock
        accessPasswordHex: String,
        lockBankInt: Int,      // Parameter dari UI, akan diteruskan ke SDK Manager
        lockActionInt: Int     // Parameter dari UI, akan diteruskan ke SDK Manager
    ) {
        if (_isReaderReady.value != true) {
            _lockStatus.postValue(Pair(false, getApplication<Application>().getString(R.string.reader_not_ready)))
            return
        }

        // Untuk lock, EPC target (filter) biasanya wajib. Gunakan yang dari parameter atau yang sudah dibaca.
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
        Log.d(TAG, "Locking tag '$actualTargetEpcForLock' via SDK. Bank: $lockBankInt, Action: $lockActionInt")

        // Perhatikan nama parameter di sdkManager.lockUhfTag
        sdkManager.lockUhfTag(
            targetEpc = actualTargetEpcForLock, // Pastikan ini tidak null di sini
            passwordAccess = accessPasswordHex.ifEmpty { "00000000" },
            lockBank = lockBankInt,     // Nama parameter di SDKManager adalah 'lockBank'
            lockAction = lockActionInt  // Nama parameter di SDKManager adalah 'lockAction'
        )
        // Hasilnya akan ditangani oleh onTagLockSuccess / onTagLockFailed
    }

    /**
     * Membersihkan daftar EPC yang terkumpul dari pembacaan kontinu di UI.
     */
    fun clearContinuousListFromUI() {
        _continuousEpcList.postValue(emptySet())
        // _lastReadEpc.postValue(null) // Opsional, tidak selalu perlu di-clear di sini
        Log.d(TAG, "Continuous EPC list cleared from ViewModel.")
    }

    /**
     * Dipanggil saat ViewModel akan dihancurkan.
     * Membersihkan semua resource, terutama menghentikan operasi SDK
     * dan melepaskan semua listener untuk mencegah memory leak.
     */
    override fun onCleared() {
        super.onCleared()
        Log.d(TAG, "ViewModel Cleared. Stopping SDK operations and clearing listeners.")
        sdkManager.stopUhfOperation() // Hentikan operasi UHF jika ada

        // Membersihkan semua listener dari SDKManager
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
        /** Tag konstan untuk logging dari ViewModel ini. */
        private const val TAG = "RWTViewModel" // Tag untuk logging ViewModel ini
    }
}

