/**
 * @file BookCheckViewModel.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief Menyediakan data dan menangani logika bisnis untuk layar "Cek Detail Buku".
 *
 * @description
 * Anggap file ini sebagai "Otak dari Layar Cek Buku". ViewModel ini bertindak sebagai
 * perantara antara `BookCheckActivity` (UI), `BookRepository` (data), dan
 * `ChainwaySDKManager` (perangkat keras).
 *
 * Tugas utamanya adalah mengelola state UI ([BookCheckUiState]), menangani logika
 * untuk memulai dan menghentikan pemindaian UHF atau Barcode, memproses data hasil
 * pindaian untuk mencari buku di database, dan melaporkan hasilnya kembali ke UI.
 */
package com.example.aplikasistockopnameperpus.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.example.aplikasistockopnameperpus.R
import com.example.aplikasistockopnameperpus.data.database.BookMaster
import com.example.aplikasistockopnameperpus.data.repository.BookRepository
import com.example.aplikasistockopnameperpus.sdk.ChainwaySDKManager
import com.example.aplikasistockopnameperpus.model.ScanMethod
import com.example.aplikasistockopnameperpus.util.Constants
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Merepresentasikan berbagai kemungkinan state dari UI layar Cek Buku.
 */
sealed class BookCheckUiState {
    /** State awal, UI siap untuk memulai pemindaian. */
    data object Idle : BookCheckUiState()
    /** State saat pemindaian aktif dan sedang menunggu hasil atau sedang memproses data. */
    data object Searching : BookCheckUiState()
    /** State saat buku berhasil ditemukan di database. */
    data class BookFound(val book: BookMaster) : BookCheckUiState()
    /** State saat buku tidak ditemukan di database setelah pencarian. */
    data class BookNotFound(val searchedIdentifier: String) : BookCheckUiState()
    /** State saat terjadi kesalahan. */
    data class Error(val message: String) : BookCheckUiState()
}

/**
 * ViewModel untuk `BookCheckActivity`.
 *
 * @param application Referensi ke Application untuk mengakses konteks dan resource global.
 * @param bookRepository Repositori untuk mengakses data buku.
 * @param sdkManager Manajer untuk berinteraksi dengan perangkat keras pemindai.
 */
class BookCheckViewModel(
    application: Application,
    private val bookRepository: BookRepository,
    private val sdkManager: ChainwaySDKManager
) : AndroidViewModel(application) {

    private val _uiState = MutableLiveData<BookCheckUiState>(BookCheckUiState.Idle)
    val uiState: LiveData<BookCheckUiState> = _uiState

    private val _statusMessage = MutableLiveData<String>()
    val statusMessage: LiveData<String> = _statusMessage

    private val _isUhfScanningForCheckActive = MutableLiveData(false)
    val isUhfScanningForCheckActive: LiveData<Boolean> = _isUhfScanningForCheckActive

    private val _isBarcodeScanningForCheckActive = MutableLiveData(false)
    val isBarcodeScanningForCheckActive: LiveData<Boolean> = _isBarcodeScanningForCheckActive

    private var currentActiveScanMethod: ScanMethod? = null

    private val _isUhfModeSelectedByUi = MutableLiveData(false) // false = Barcode, true = UHF
    val isUhfModeSelectedByUi: LiveData<Boolean> = _isUhfModeSelectedByUi

    private var singleUhfScanTimeoutJob: Job? = null
    private val SINGLE_SCAN_TIMEOUT_MS = 7000L

    companion object {
        private const val TAG = "BookCheckViewModel"
    }

    init {
        _statusMessage.value = getApplication<Application>().getString(R.string.status_ready_to_scan_book)
        _isUhfModeSelectedByUi.value = false // Default ke mode Barcode (Switch OFF)
        setupSdkListeners()
    }

    /**
     * Mengatur semua listener untuk callback dari [ChainwaySDKManager].
     * Ini adalah cara ViewModel menerima event dari perangkat keras.
     */
    private fun setupSdkListeners() {
        sdkManager.onBarcodeScanned = { barcodeData ->
            Log.d(TAG, "CB: onBarcodeScanned - Data: $barcodeData, Active (VM): ${_isBarcodeScanningForCheckActive.value}, Method: $currentActiveScanMethod")
            if (_isBarcodeScanningForCheckActive.value == true && currentActiveScanMethod == ScanMethod.BARCODE) {
                _isBarcodeScanningForCheckActive.postValue(false)
                val methodForProcessing = currentActiveScanMethod
                currentActiveScanMethod = null
                _statusMessage.postValue(getApplication<Application>().getString(R.string.status_processing_barcode, barcodeData))
                processIdentifier(barcodeData, methodForProcessing ?: ScanMethod.BARCODE)
            } else {
                Log.w(TAG, "BookCheck: Barcode scan diterima tapi ViewModel tidak dalam state pemindaian yang benar.")
            }
        }

        sdkManager.onSingleUhfTagEpcRead = { epc, _ ->
            Log.d(TAG, "CB: onSingleUhfTagEpcRead - EPC: $epc, Active: ${_isUhfScanningForCheckActive.value}, Method: $currentActiveScanMethod")
            if (_isUhfScanningForCheckActive.value == true && currentActiveScanMethod == ScanMethod.UHF) {
                singleUhfScanTimeoutJob?.cancel()
                _isUhfScanningForCheckActive.postValue(false)
                val methodForProcessing = currentActiveScanMethod
                currentActiveScanMethod = null
                _statusMessage.postValue(getApplication<Application>().getString(R.string.status_processing_epc, epc))
                processIdentifier(epc, methodForProcessing ?: ScanMethod.UHF)
            } else {
                Log.w(TAG, "BookCheck: Tag UHF tunggal diterima tapi tidak dalam state aktif yang benar.")
            }
        }

        sdkManager.onSingleUhfTagReadFailed = { errorMessage ->
            Log.d(TAG, "CB: onSingleUhfTagReadFailed - Error: $errorMessage, Active: ${_isUhfScanningForCheckActive.value}, Method: $currentActiveScanMethod")
            if (_isUhfScanningForCheckActive.value == true && currentActiveScanMethod == ScanMethod.UHF) {
                singleUhfScanTimeoutJob?.cancel()
                _isUhfScanningForCheckActive.postValue(false)
                currentActiveScanMethod = null
                val errorText = getApplication<Application>().getString(R.string.status_scan_failed, errorMessage)
                _uiState.postValue(BookCheckUiState.Error(errorText))
                _statusMessage.postValue(errorText)
            }
        }

        sdkManager.onError = { sdkErrorMessage ->
            Log.e(TAG, "CB: onError - Message: $sdkErrorMessage")
            var wasActive = false
            if (_isUhfScanningForCheckActive.value == true) {
                singleUhfScanTimeoutJob?.cancel()
                _isUhfScanningForCheckActive.postValue(false); wasActive = true
            }
            if (_isBarcodeScanningForCheckActive.value == true) {
                _isBarcodeScanningForCheckActive.postValue(false); wasActive = true
            }
            if (wasActive || _uiState.value is BookCheckUiState.Searching) {
                if (currentActiveScanMethod != null) currentActiveScanMethod = null
                val errorText = getApplication<Application>().getString(R.string.sdk_error_prefix, sdkErrorMessage)
                _uiState.postValue(BookCheckUiState.Error(errorText))
                _statusMessage.postValue(errorText)
            }
        }

        sdkManager.onUhfOperationStopped = {
            Log.d(TAG, "CB: onUhfOperationStopped - Active: ${_isUhfScanningForCheckActive.value}, Method: $currentActiveScanMethod")
            if (currentActiveScanMethod == ScanMethod.UHF && _isUhfScanningForCheckActive.value == true) {
                singleUhfScanTimeoutJob?.cancel()
                _isUhfScanningForCheckActive.postValue(false)
                currentActiveScanMethod = null
                if (_uiState.value is BookCheckUiState.Searching) {
                    _uiState.postValue(BookCheckUiState.Idle)
                    _statusMessage.postValue(getApplication<Application>().getString(R.string.status_scan_stopped_or_finished))
                }
            }
        }
    }

    /**
     * Mengatur mode pemindaian (UHF atau Barcode) berdasarkan pilihan dari UI (misalnya, Switch).
     * Jika ada pemindaian yang sedang aktif, pemindaian tersebut akan dihentikan sebelum beralih mode.
     */
    fun setBookCheckScanMode(isUhfSelectedFromUi: Boolean) {
        if (_isUhfModeSelectedByUi.value != isUhfSelectedFromUi) {
            Log.d(TAG, "VM: Mengatur mode scan ke UHF: $isUhfSelectedFromUi")
            if (isUhfSelectedFromUi) {
                if (_isBarcodeScanningForCheckActive.value == true) {
                    stopActiveBarcodeScan(true)
                }
            } else {
                if (_isUhfScanningForCheckActive.value == true) {
                    stopActiveUhfScan(true)
                }
            }
            _isUhfModeSelectedByUi.value = isUhfSelectedFromUi
        }
    }

    /**
     * Memulai atau menghentikan pemindaian berdasarkan mode yang sedang dipilih di UI.
     * Fungsi ini biasanya dipanggil oleh trigger fisik.
     */
    fun toggleSelectedBookCheckScan() {
        Log.d(TAG, "VM: toggleSelectedBookCheckScan - Mode UI UHF: ${_isUhfModeSelectedByUi.value}")
        if (_isUhfModeSelectedByUi.value == true) {
            toggleUhfScanForCheck()
        } else {
            toggleBarcodeScanForCheck()
        }
    }

    /**
     * Menghentikan pemindaian barcode yang sedang aktif.
     * @param userInitiatedStop `true` jika penghentian diinisiasi oleh pengguna (misal, menekan tombol "Stop").
     */
    private fun stopActiveBarcodeScan(userInitiatedStop: Boolean = false) {
        if (_isBarcodeScanningForCheckActive.value == true || sdkManager.isBarcodeDeviceScanning) {
            Log.d(TAG, "VM: stopActiveBarcodeScan - UserInitiated: $userInitiatedStop")
            sdkManager.stopBarcodeScan()
            if (_isBarcodeScanningForCheckActive.value == true) {
                _isBarcodeScanningForCheckActive.postValue(false)
            }
            if (currentActiveScanMethod == ScanMethod.BARCODE) {
                currentActiveScanMethod = null
            }
            if (userInitiatedStop && _uiState.value is BookCheckUiState.Searching) {
                _uiState.postValue(BookCheckUiState.Idle)
                _statusMessage.postValue(getApplication<Application>().getString(R.string.status_scan_stopped_by_user))
            }
        }
    }

    /**
     * Menghentikan pemindaian UHF yang sedang aktif.
     * @param userInitiatedStop `true` jika penghentian diinisiasi oleh pengguna.
     */
    private fun stopActiveUhfScan(userInitiatedStop: Boolean = false) {
        if (_isUhfScanningForCheckActive.value == true) {
            Log.d(TAG, "VM: stopActiveUhfScan - UserInitiated: $userInitiatedStop")
            singleUhfScanTimeoutJob?.cancel()
            sdkManager.stopUhfOperation()
            _isUhfScanningForCheckActive.value = false
            if (currentActiveScanMethod == ScanMethod.UHF) currentActiveScanMethod = null

            if (userInitiatedStop && _uiState.value is BookCheckUiState.Searching) {
                Log.d(TAG, "VM: stopActiveUhfScan - Pengguna menghentikan, UIState Searching, diatur ke Idle.")
                _uiState.value = BookCheckUiState.Idle
                _statusMessage.value = getApplication<Application>().getString(R.string.status_scan_stopped_by_user)
            }
        }
    }

    /**
     * Memulai atau menghentikan pemindaian UHF tunggal untuk mencari buku.
     */
    private fun toggleUhfScanForCheck() {
        if (_isUhfScanningForCheckActive.value == true) {
            stopActiveUhfScan(true)
        } else {
            clearPreviousResult()
            if (sdkManager.isBarcodeDeviceScanning) {
                sdkManager.stopBarcodeScan()
            }
            if (!sdkManager.isDeviceReady("uhf")) {
                val errorText = getApplication<Application>().getString(R.string.reader_uhf_not_ready)
                _statusMessage.value = errorText
                _uiState.value = BookCheckUiState.Error(errorText)
                return
            }

            Log.d(TAG, "VM: Memulai Scan UHF Tunggal")
            sdkManager.readSingleUhfTagEpcNearby()
            _isUhfScanningForCheckActive.value = true
            currentActiveScanMethod = ScanMethod.UHF
            _uiState.value = BookCheckUiState.Searching
            _statusMessage.value = getApplication<Application>().getString(R.string.status_scanning_uhf_for_book_single)

            singleUhfScanTimeoutJob?.cancel()
            singleUhfScanTimeoutJob = viewModelScope.launch {
                delay(SINGLE_SCAN_TIMEOUT_MS)
                if (_isUhfScanningForCheckActive.value == true && currentActiveScanMethod == ScanMethod.UHF) {
                    _isUhfScanningForCheckActive.postValue(false)
                    if(currentActiveScanMethod == ScanMethod.UHF) currentActiveScanMethod = null
                    val timeoutError = getApplication<Application>().getString(R.string.status_scan_failed, "Timeout")
                    _uiState.postValue(BookCheckUiState.Error(timeoutError))
                    _statusMessage.postValue(timeoutError)
                }
            }
        }
    }

    /**
     * Memulai atau menghentikan pemindaian barcode untuk mencari buku.
     */
    private fun toggleBarcodeScanForCheck() {
        if (_isBarcodeScanningForCheckActive.value == true) {
            stopActiveBarcodeScan(true)
        } else {
            clearPreviousResult()
            if (sdkManager.isUhfDeviceScanning || sdkManager.isUhfRadarActive) {
                sdkManager.stopUhfOperation()
            }

            try {
                sdkManager.startBarcodeScan()
                _isBarcodeScanningForCheckActive.postValue(true)
                currentActiveScanMethod = ScanMethod.BARCODE
                _uiState.postValue(BookCheckUiState.Searching)
                _statusMessage.postValue(getApplication<Application>().getString(R.string.status_scanning_barcode_for_book))
            } catch (e: Exception) {
                Log.e(TAG, "VM: Exception saat memanggil sdkManager.startBarcodeScan(): ${e.message}", e)
                val errorMessage = getApplication<Application>().getString(R.string.scanner_barcode_failed_to_start)
                _statusMessage.postValue(errorMessage)
                _uiState.postValue(BookCheckUiState.Error(errorMessage))
            }
        }
    }

    /**
     * Memproses identifier (EPC atau Barcode) yang diterima untuk mencari buku di database.
     */
    private fun processIdentifier(identifier: String, method: ScanMethod?) {
        Log.d(TAG, "VM: processIdentifier - ID: $identifier, Method: $method")
        if (identifier.isBlank() || method == null) {
            _statusMessage.value = getApplication<Application>().getString(R.string.identifier_empty_received)
            if (_uiState.value !is BookCheckUiState.Idle) _uiState.value = BookCheckUiState.Idle
            return
        }

        _statusMessage.value = getApplication<Application>().getString(R.string.status_searching_book_with_id, identifier)

        viewModelScope.launch {
            try {
                val book: BookMaster? = when (method) {
                    ScanMethod.UHF -> bookRepository.getBookByRfidTag(identifier)
                    ScanMethod.BARCODE -> bookRepository.getBookByItemCode(identifier)
                }

                if (book != null) {
                    _statusMessage.value = getApplication<Application>().getString(R.string.status_book_found_colon_title, book.title ?: getApplication<Application>().getString(R.string.unknown_title))
                    _uiState.value = BookCheckUiState.BookFound(book)
                } else {
                    _statusMessage.value = getApplication<Application>().getString(R.string.status_book_not_found_with_id, identifier)
                    _uiState.value = BookCheckUiState.BookNotFound(identifier)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error memproses identifier '$identifier': ${e.message}", e)
                val errorText = getApplication<Application>().getString(R.string.error_processing_identifier, e.localizedMessage ?: "Kesalahan tidak diketahui")
                _statusMessage.value = errorText
                _uiState.value = BookCheckUiState.Error(errorText)
            }
        }
    }

    /**
     * Membersihkan hasil pemindaian sebelumnya dan mereset UI ke state Idle.
     * Juga menghentikan pemindaian aktif jika ada.
     */
    fun clearPreviousResult() {
        Log.d(TAG, "VM: clearPreviousResult dipanggil.")
        stopActiveUhfScan(false)
        stopActiveBarcodeScan(false)
        currentActiveScanMethod = null
        _uiState.postValue(BookCheckUiState.Idle)
        _statusMessage.postValue(getApplication<Application>().getString(R.string.status_ready_to_scan_book))
    }

    /**
     * Memformat timestamp (Long) menjadi format tanggal yang dapat dibaca untuk ditampilkan di UI.
     */
    fun formatDisplayDate(timestamp: Long?): String {
        if (timestamp == null || timestamp == 0L) return getApplication<Application>().getString(R.string.text_not_available_short)
        return try {
            val sdf = SimpleDateFormat(Constants.DISPLAY_DATE_TIME_FORMAT, Locale.getDefault())
            sdf.format(Date(timestamp))
        } catch (e: Exception) {
            Log.e(TAG, "Error memformat tanggal untuk BookCheck: $timestamp", e)
            getApplication<Application>().getString(R.string.text_not_available_short)
        }
    }

    /**
     * Dipanggil saat ViewModel dihancurkan. Membersihkan semua resource seperti listener dan coroutine.
     */
    override fun onCleared() {
        super.onCleared()
        Log.d(TAG, "VM: onCleared.")
        singleUhfScanTimeoutJob?.cancel()
        stopActiveUhfScan()
        stopActiveBarcodeScan()
        // Membersihkan listener SDK untuk mencegah memory leak.
        sdkManager.onBarcodeScanned = null
        sdkManager.onSingleUhfTagEpcRead = null
        sdkManager.onSingleUhfTagReadFailed = null
        sdkManager.onError = null
        sdkManager.onUhfOperationStopped = null
    }
}
