/**
 * @file ReadBarcodeViewModel.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief "Manajer Pemindai Barcode": Mengelola logika pembacaan barcode dan pengiriman data ke PC.
 *
 * @description
 * ViewModel ini bertindak sebagai pusat kendali untuk fitur "Read Barcode".
 * Tugas utamanya adalah menangani input dari alat pemindai barcode fisik, menyimpan daftar
 * barcode yang sudah dipindai, dan secara otomatis mengirimkan data tersebut ke komputer (PC)
 * melalui koneksi WebSocket (Streaming).
 *
 * Fitur utama:
 * 1. Menjalankan dan menghentikan laser pemindai barcode.
 * 2. Mencatat riwayat pindaian dalam satu sesi.
 * 3. Mencegah pengiriman data barcode yang sama secara berulang ke PC (Duplication Filter).
 * 4. Menyediakan status "Loading" agar UI bisa menampilkan indikator saat laser aktif.
 */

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
 * Kelas pengelola logika untuk layar pemindaian barcode.
 */
class ReadBarcodeViewModel(application: Application) : AndroidViewModel(application) {

    /** Akses ke fitur perangkat keras pemindai. */
    private val sdkManager: ChainwaySDKManager = (application as MyApplication).sdkManager

    /** Akses ke fitur pengiriman data jarak jauh ke PC. */
    private val realtimeStreamManager: RealtimeStreamManager = (application as MyApplication).realtimeStreamManager

    /**
     * Gudang penyimpanan sementara untuk mencatat barcode apa saja yang sudah dikirim ke PC.
     * Digunakan agar barcode yang sama tidak terkirim dua kali dalam satu sesi.
     */
    private val sentBarcodeCache = mutableSetOf<String>()

    // --- LiveData: Jendela informasi untuk dipantau oleh tampilan (UI) ---

    private val _scannedBarcodesList = MutableLiveData<List<String>>(emptyList())
    /** Daftar seluruh barcode yang berhasil dipindai dalam sesi ini. */
    val scannedBarcodesList: LiveData<List<String>> = _scannedBarcodesList

    private val _lastScannedBarcode = MutableLiveData<String?>()
    /** Barcode terakhir yang baru saja terbaca oleh laser. */
    val lastScannedBarcode: LiveData<String?> = _lastScannedBarcode

    private val _isLoading = MutableLiveData(false)
    /** Status apakah laser pemindai sedang menyala (aktif) atau tidak. */
    val isLoading: LiveData<Boolean> = _isLoading

    /**
     * Inisialisasi awal: Menghubungkan sistem "pendengar" aplikasi ke perangkat keras pemindai.
     */
    init {
        setupSdkListeners()
    }

    /**
     * Mengatur pendengar (listener) untuk menangkap hasil kerja laser pemindai.
     * Setiap kali laser berhasil membaca kode, fungsi di dalamnya akan dijalankan.
     */
    fun setupSdkListeners() {
        sdkManager.onBarcodeScanned = barcodeListener@{ barcode ->
            // 1. Cek apakah barcode ini sudah pernah diproses sebelumnya
            if (sentBarcodeCache.contains(barcode)) {
                // Jika sudah pernah, matikan status loading dan abaikan (jangan kirim lagi)
                _isLoading.postValue(false)
                return@barcodeListener
            }

            // 2. Update informasi barcode terakhir di layar
            _lastScannedBarcode.postValue(barcode)

            // 3. Masukkan ke dalam daftar riwayat pindaian untuk ditampilkan
            val currentList = _scannedBarcodesList.value?.toMutableList() ?: mutableListOf()
            currentList.add(barcode)
            _scannedBarcodesList.postValue(currentList)

            // 4. Matikan status loading karena proses baca selesai
            _isLoading.postValue(false)

            // 5. Kirim data barcode secara real-time ke PC
            realtimeStreamManager.sendData(barcode)

            // 6. Tandai barcode ini sebagai "sudah diproses" agar tidak dobel
            sentBarcodeCache.add(barcode)
        }
    }

    /**
     * Menyalakan laser pemindai barcode pada perangkat.
     */
    fun startBarcodeScan() {
        if (_isLoading.value == true) return
        _isLoading.value = true
        sdkManager.startBarcodeScan()
    }

    /**
     * Mematikan laser pemindai barcode pada perangkat.
     */
    fun stopBarcodeScan() {
        if (_isLoading.value == false) return
        sdkManager.stopBarcodeScan()
        _isLoading.value = false
    }

    /**
     * Menghapus seluruh riwayat pindaian di layar dan mereset filter barcode ganda.
     * Berguna jika pengguna ingin memulai sesi pemindaian baru yang bersih.
     */
    fun clearScanHistory() {
        _scannedBarcodesList.value = emptyList()
        _lastScannedBarcode.value = null
        sentBarcodeCache.clear()
    }

    /**
     * Fungsi pembersihan otomatis saat layar ditutup.
     * Memastikan laser dimatikan agar baterai awet dan mencatat aktivitas terakhir di log.
     */
    override fun onCleared() {
        super.onCleared()
        if (_isLoading.value == true) {
            sdkManager.stopBarcodeScan()
        }
        Log.d("ReadBarcodeViewModel", "ViewModel dibersihkan dan laser dimatikan.")
    }
}