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

/** Sealed class untuk merepresentasikan berbagai state UI di [BookCheckActivity]. */
sealed class BookCheckUiState {
    /** State awal atau idle. */
    data object Idle : BookCheckUiState()
    /** State saat sedang melakukan pencarian (baik scan maupun di database). */
    data object Searching : BookCheckUiState()
    /** State saat buku berhasil ditemukan. */
    data class BookFound(val book: BookMaster) : BookCheckUiState()
    /** State saat buku tidak ditemukan di database. */
    data class BookNotFound(val searchedIdentifier: String) : BookCheckUiState()
    /** State saat terjadi error. */
    data class Error(val message: String) : BookCheckUiState()
}

/**
 * ViewModel untuk [BookCheckActivity].
 *
 * Mengelola logika untuk pemindaian (UHF/Barcode) dan pencarian detail buku.
 * @property bookRepository Repository untuk akses data.
 * @property sdkManager Manager untuk interaksi dengan SDK perangkat keras.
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

    private val _isUhfModeSelectedByUi = MutableLiveData(false)
    val isUhfModeSelectedByUi: LiveData<Boolean> = _isUhfModeSelectedByUi

    private var singleUhfScanTimeoutJob: Job? = null
    private val SINGLE_SCAN_TIMEOUT_MS = 7000L

    companion object {
        private const val TAG = "BookCheckViewModel"
    }

    init {
        _statusMessage.value = getApplication<Application>().getString(R.string.status_ready_to_scan_book)
        _isUhfModeSelectedByUi.value = false // Default ke Barcode
        setupSdkListeners()
    }

    /** Mengatur semua callback dari [ChainwaySDKManager] yang relevan. */
    private fun setupSdkListeners() {
        sdkManager.onBarcodeScanned = { barcodeData ->
            if (_isBarcodeScanningForCheckActive.value == true && currentActiveScanMethod == ScanMethod.BARCODE) {
                _isBarcodeScanningForCheckActive.postValue(false)
                val methodForProcessing = currentActiveScanMethod
                currentActiveScanMethod = null
                _statusMessage.postValue(getApplication<Application>().getString(R.string.status_processing_barcode, barcodeData))
                processIdentifier(barcodeData, methodForProcessing ?: ScanMethod.BARCODE)
            }
        }

        sdkManager.onSingleUhfTagEpcRead = { epc, _ ->
            if (_isUhfScanningForCheckActive.value == true && currentActiveScanMethod == ScanMethod.UHF) {
                singleUhfScanTimeoutJob?.cancel()
                _isUhfScanningForCheckActive.postValue(false)
                val methodForProcessing = currentActiveScanMethod
                currentActiveScanMethod = null
                _statusMessage.postValue(getApplication<Application>().getString(R.string.status_processing_epc, epc))
                processIdentifier(epc, methodForProcessing ?: ScanMethod.UHF)
            }
        }

        sdkManager.onSingleUhfTagReadFailed = { errorMessage ->
            if (_isUhfScanningForCheckActive.value == true && currentActiveScanMethod == ScanMethod.UHF) {
                singleUhfScanTimeoutJob?.cancel()
                _isUhfScanningForCheckActive.postValue(false)
                currentActiveScanMethod = null
                _uiState.postValue(BookCheckUiState.Error(getApplication<Application>().getString(R.string.status_scan_failed, errorMessage)))
                _statusMessage.postValue(getApplication<Application>().getString(R.string.status_scan_failed, errorMessage))
            }
        }

        sdkManager.onError = { sdkErrorMessage ->
            var wasActive = false
            if (_isUhfScanningForCheckActive.value == true) {
                _isUhfScanningForCheckActive.postValue(false); wasActive = true
            }
            if (_isBarcodeScanningForCheckActive.value == true) {
                _isBarcodeScanningForCheckActive.postValue(false); wasActive = true
            }
            if (wasActive || _uiState.value is BookCheckUiState.Searching) {
                currentActiveScanMethod = null
                _uiState.postValue(BookCheckUiState.Error(getApplication<Application>().getString(R.string.sdk_error_prefix, sdkErrorMessage)))
                _statusMessage.postValue(getApplication<Application>().getString(R.string.sdk_error_prefix, sdkErrorMessage))
            }
        }
    }

    /** Mengatur mode pemindaian (UHF/Barcode) berdasarkan pilihan UI. */
    fun setBookCheckScanMode(isUhfSelectedFromUi: Boolean) {
        if (_isUhfModeSelectedByUi.value != isUhfSelectedFromUi) {
            stopActiveBarcodeScan(true)
            stopActiveUhfScan(true)
            _isUhfModeSelectedByUi.value = isUhfSelectedFromUi
        }
    }

    /** Memulai atau menghentikan pemindaian berdasarkan mode yang dipilih. */
    fun toggleSelectedBookCheckScan() {
        if (_isUhfModeSelectedByUi.value == true) {
            toggleUhfScanForCheck()
        } else {
            toggleBarcodeScanForCheck()
        }
    }

    private fun stopActiveBarcodeScan(userInitiatedStop: Boolean = false) {
        if (_isBarcodeScanningForCheckActive.value == true) {
            sdkManager.stopBarcodeScan()
            _isBarcodeScanningForCheckActive.postValue(false)
            if (currentActiveScanMethod == ScanMethod.BARCODE) currentActiveScanMethod = null
            if (userInitiatedStop && _uiState.value is BookCheckUiState.Searching) {
                _uiState.postValue(BookCheckUiState.Idle)
                _statusMessage.postValue(getApplication<Application>().getString(R.string.status_scan_stopped_by_user))
            }
        }
    }

    private fun stopActiveUhfScan(userInitiatedStop: Boolean = false) {
        if (_isUhfScanningForCheckActive.value == true) {
            singleUhfScanTimeoutJob?.cancel()
            sdkManager.stopUhfOperation()
            _isUhfScanningForCheckActive.value = false
            if (currentActiveScanMethod == ScanMethod.UHF) currentActiveScanMethod = null
            if (userInitiatedStop && _uiState.value is BookCheckUiState.Searching) {
                _uiState.value = BookCheckUiState.Idle
                _statusMessage.value = getApplication<Application>().getString(R.string.status_scan_stopped_by_user)
            }
        }
    }

    private fun toggleUhfScanForCheck() {
        if (_isUhfScanningForCheckActive.value == true) {
            stopActiveUhfScan(true)
        } else {
            clearPreviousResult()
            if (!sdkManager.isDeviceReady("uhf")) {
                _uiState.value = BookCheckUiState.Error(getApplication<Application>().getString(R.string.reader_uhf_not_ready))
                return
            }
            sdkManager.readSingleUhfTagEpcNearby()
            _isUhfScanningForCheckActive.value = true
            currentActiveScanMethod = ScanMethod.UHF
            _uiState.value = BookCheckUiState.Searching
            _statusMessage.value = getApplication<Application>().getString(R.string.status_scanning_uhf_for_book_single)

            singleUhfScanTimeoutJob?.cancel()
            singleUhfScanTimeoutJob = viewModelScope.launch {
                delay(SINGLE_SCAN_TIMEOUT_MS)
                if (_isUhfScanningForCheckActive.value == true && currentActiveScanMethod == ScanMethod.UHF) {
                    stopActiveUhfScan()
                    _uiState.postValue(BookCheckUiState.Error(getApplication<Application>().getString(R.string.status_scan_failed, "Timeout")))
                }
            }
        }
    }

    private fun toggleBarcodeScanForCheck() {
        if (_isBarcodeScanningForCheckActive.value == true) {
            stopActiveBarcodeScan(true)
        } else {
            clearPreviousResult()
            try {
                sdkManager.startBarcodeScan()
                _isBarcodeScanningForCheckActive.postValue(true)
                currentActiveScanMethod = ScanMethod.BARCODE
                _uiState.postValue(BookCheckUiState.Searching)
                _statusMessage.postValue(getApplication<Application>().getString(R.string.status_scanning_barcode_for_book))
            } catch (e: Exception) {
                val errorMessage = getApplication<Application>().getString(R.string.scanner_barcode_failed_to_start)
                _statusMessage.postValue(errorMessage)
                _uiState.postValue(BookCheckUiState.Error(errorMessage))
            }
        }
    }

    /** Memproses identifier (EPC atau Barcode) yang diterima dari pemindaian. */
    private fun processIdentifier(identifier: String, method: ScanMethod?) {
        if (identifier.isBlank() || method == null) {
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
                    _statusMessage.value = getApplication<Application>().getString(R.string.status_book_found_colon_title, book.title ?: "-")
                    _uiState.value = BookCheckUiState.BookFound(book)
                } else {
                    _statusMessage.value = getApplication<Application>().getString(R.string.status_book_not_found_with_id, identifier)
                    _uiState.value = BookCheckUiState.BookNotFound(identifier)
                }
            } catch (e: Exception) {
                _uiState.value = BookCheckUiState.Error(e.localizedMessage ?: "Terjadi kesalahan")
            }
        }
    }

    /** Membersihkan hasil pemindaian sebelumnya dan mereset state UI. */
    fun clearPreviousResult() {
        stopActiveUhfScan()
        stopActiveBarcodeScan()
        currentActiveScanMethod = null
        _uiState.postValue(BookCheckUiState.Idle)
        _statusMessage.postValue(getApplication<Application>().getString(R.string.status_ready_to_scan_book))
    }

    /** Memformat timestamp menjadi string tanggal yang mudah dibaca. */
    fun formatDisplayDate(timestamp: Long?): String {
        if (timestamp == null || timestamp == 0L) return getApplication<Application>().getString(R.string.text_not_available_short)
        return try {
            val sdf = SimpleDateFormat(Constants.DISPLAY_DATE_TIME_FORMAT, Locale.getDefault())
            sdf.format(Date(timestamp))
        } catch (e: Exception) {
            getApplication<Application>().getString(R.string.text_not_available_short)
        }
    }

    override fun onCleared() {
        super.onCleared()
        singleUhfScanTimeoutJob?.cancel()
        stopActiveUhfScan()
        stopActiveBarcodeScan()
    }
}
