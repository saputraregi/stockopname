package com.example.aplikasistockopnameperpus.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.example.aplikasistockopnameperpus.MyApplication
import com.example.aplikasistockopnameperpus.sdk.ChainwaySDKManager
import com.example.aplikasistockopnameperpus.util.RealtimeStreamManager

/**
 * ViewModel untuk [ReadBarcodeActivity].
 *
 * Mengelola logika untuk pemindaian barcode, menampilkan hasilnya, dan mengirimkannya
 * ke PC melalui [RealtimeStreamManager].
 *
 * @property sdkManager Instance dari [ChainwaySDKManager].
 * @property realtimeStreamManager Instance dari [RealtimeStreamManager].
 * @property scannedBarcodesList [LiveData] yang berisi daftar barcode yang telah dipindai.
 * @property lastScannedBarcode [LiveData] yang menyimpan barcode terakhir yang dipindai.
 * @property isLoading [LiveData] yang menandakan apakah pemindaian sedang aktif.
 */
class ReadBarcodeViewModel(application: Application) : AndroidViewModel(application) {

    private val sdkManager: ChainwaySDKManager = (application as MyApplication).sdkManager
    private val realtimeStreamManager: RealtimeStreamManager = (application as MyApplication).realtimeStreamManager

    private val sentBarcodeCache = mutableSetOf<String>()

    private val _scannedBarcodesList = MutableLiveData<List<String>>(emptyList())
    val scannedBarcodesList: LiveData<List<String>> = _scannedBarcodesList

    private val _lastScannedBarcode = MutableLiveData<String?>()
    val lastScannedBarcode: LiveData<String?> = _lastScannedBarcode

    private val _isLoading = MutableLiveData(false)
    val isLoading: LiveData<Boolean> = _isLoading

    init {
        setupSdkListeners()
    }

    /** Mengatur callback dari [ChainwaySDKManager] untuk menerima hasil pemindaian barcode. */
    fun setupSdkListeners() {
        sdkManager.onBarcodeScanned = barcodeListener@{ barcode ->
            if (sentBarcodeCache.contains(barcode)) {
                _isLoading.postValue(false)
                return@barcodeListener
            }

            _lastScannedBarcode.postValue(barcode)

            val currentList = _scannedBarcodesList.value?.toMutableList() ?: mutableListOf()
            currentList.add(0, barcode) // Tambahkan di awal daftar
            _scannedBarcodesList.postValue(currentList)

            _isLoading.postValue(false)

            realtimeStreamManager.sendData(barcode)
            sentBarcodeCache.add(barcode)
        }
    }

    /** Memulai proses pemindaian barcode. */
    fun startBarcodeScan() {
        if (_isLoading.value == true) return
        _isLoading.value = true
        sdkManager.startBarcodeScan()
    }

    /** Menghentikan proses pemindaian barcode. */
    fun stopBarcodeScan() {
        if (_isLoading.value == false) return
        sdkManager.stopBarcodeScan()
        _isLoading.value = false
    }

    /** Membersihkan riwayat pemindaian dan cache. */
    fun clearScanHistory() {
        _scannedBarcodesList.value = emptyList()
        _lastScannedBarcode.value = null
        sentBarcodeCache.clear()
    }

    override fun onCleared() {
        super.onCleared()
        if (_isLoading.value == true) {
            sdkManager.stopBarcodeScan()
        }
    }
}
