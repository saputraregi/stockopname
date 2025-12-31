/**
 * @file RadarViewModel.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief "Pusat Kendali" Fitur Radar: Mengelola pelacakan posisi tag RFID secara visual.
 *
 * @description
 * ViewModel ini adalah otak di balik layar "Radar". Fitur ini memungkinkan alat pemindai (reader)
 * untuk mendeteksi arah dan jarak tag RFID, kemudian menampilkannya dalam bentuk radar.
 *
 * Tugas utama ViewModel ini adalah:
 * 1. Mengatur komunikasi dengan perangkat keras melalui [ChainwaySDKManager].
 * 2. Mengelola daftar tag yang terdeteksi agar bisa digambar oleh tampilan radar.
 * 3. Mengatur target spesifik (EPC) yang ingin dicari oleh pengguna.
 * 4. Menyesuaikan parameter sensitivitas jarak pencarian radar.
 *
 * Seluruh proses pelacakan ini dilakukan secara asinkron agar antarmuka pengguna tetap lancar.
 */

package com.example.aplikasistockopnameperpus.viewmodel

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.example.aplikasistockopnameperpus.MyApplication
import com.example.aplikasistockopnameperpus.sdk.ChainwaySDKManager
import com.example.aplikasistockopnameperpus.model.RadarUiTag
import com.rscja.deviceapi.entity.RadarLocationEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Kelas pengelola logika untuk fitur Radar RFID.
 *
 * @param application Konteks aplikasi global untuk mengakses manajer SDK.
 */
class RadarViewModel(application: Application) : AndroidViewModel(application) {

    /** Akses ke manajer perangkat keras Chainway. */
    private val sdkManager: ChainwaySDKManager = (application as MyApplication).sdkManager

    // --- LiveData: Jendela informasi untuk dipantau oleh tampilan (UI) ---

    private val _detectedTags = MutableLiveData<List<RadarUiTag>>()
    /** Daftar tag RFID yang saat ini terdeteksi oleh radar. */
    val detectedTags: LiveData<List<RadarUiTag>> = _detectedTags

    private val _isTracking = MutableLiveData<Boolean>(false)
    /** Status apakah proses pelacakan (tracking) sedang aktif atau tidak. */
    val isTracking: LiveData<Boolean> = _isTracking

    private val _toastMessage = MutableLiveData<String?>()
    /** Pesan singkat (Toast) yang akan ditampilkan ke pengguna jika terjadi sesuatu. */
    val toastMessage: LiveData<String?> = _toastMessage

    private val _searchRangeProgress = MutableLiveData<Int>(5)
    /** Nilai pengaturan jarak pencarian radar (default: 5). */
    val searchRangeProgress: LiveData<Int> = _searchRangeProgress

    private val _targetEpcForRadar = MutableLiveData<String?>()
    /** Identitas (EPC) buku spesifik yang ingin dilacak keberadaannya. */
    val targetEpcForRadar: LiveData<String?> = _targetEpcForRadar

    /**
     * Inisialisasi awal: Menyiapkan saluran komunikasi data dari alat ke ViewModel.
     */
    init {
        setupSdkManagerCallbacks()
    }

    /**
     * Mengatur pendengar (listener) untuk menangkap data dari alat pemindai.
     * Fungsi ini akan menangkap hasil deteksi radar, status mulai/berhenti, dan error.
     */
    private fun setupSdkManagerCallbacks() {
        // Menangkap data tag yang terdeteksi dan mengirimkannya ke tampilan radar
        sdkManager.onUhfRadarDataUpdated = { tags ->
            _detectedTags.postValue(tags)
        }

        // Menangani jika terjadi kesalahan pada modul radar alat
        sdkManager.onUhfRadarError = { message ->
            _toastMessage.postValue(message)
            _isTracking.postValue(false)
            Log.e("RadarViewModel", "SDKManager Radar Error: $message")
        }

        // Memberitahu UI bahwa radar sudah resmi mulai bekerja
        sdkManager.onUhfRadarStarted = {
            _isTracking.postValue(true)
            Log.d("RadarViewModel", "SDKManager Radar Started callback")
        }

        // Memberitahu UI bahwa radar telah berhenti dan membersihkan daftar tag
        sdkManager.onUhfRadarStopped = {
            _isTracking.postValue(false)
            _detectedTags.postValue(emptyList())
            Log.d("RadarViewModel", "SDKManager Radar Stopped callback")
        }
    }

    /**
     * Mempersiapkan fitur radar saat aplikasi dibuka.
     * Memeriksa apakah perangkat keras UHF sudah siap digunakan.
     */
    fun initRadarFeature(context: Context) {
        if (!sdkManager.isDeviceReady("uhf")) {
            Log.d("RadarViewModel", "Reader UHF belum siap, akan diinisialisasi saat startTracking.")
        } else {
            Log.d("RadarViewModel", "Reader UHF sudah siap.")
        }
    }

    /**
     * Menentukan identitas (EPC) buku yang ingin dicari secara spesifik.
     * @param epc Kode unik buku yang akan dijadikan target pelacakan.
     */
    fun setTargetEpc(epc: String?) {
        _targetEpcForRadar.value = epc
    }

    /**
     * Memulai proses pelacakan radar.
     * @param context Konteks aplikasi untuk menjalankan perintah di sistem Android.
     */
    fun startTracking(context: Context) {
        val currentTargetEpc = _targetEpcForRadar.value

        // Cegah memulai jika radar sudah aktif
        if (_isTracking.value == true || sdkManager.isUhfRadarActive) {
            _toastMessage.value = "Pelacakan sudah berjalan."
            return
        }

        _detectedTags.value = emptyList()

        // Tentukan apakah kita mencari semua tag atau hanya satu target tertentu
        val epcToUseForSdk = if (searchRangeProgress.value == 0) null else currentTargetEpc

        Log.d("RadarViewModel", "Memulai tracking untuk EPC: $epcToUseForSdk")
        sdkManager.startUhfRadar(context.applicationContext, epcToUseForSdk)
    }

    /**
     * Menghentikan proses pelacakan radar dan mematikan modul radar di alat.
     */
    fun stopTracking() {
        if (_isTracking.value == false && !sdkManager.isUhfRadarActive) {
            return
        }
        sdkManager.stopUhfRadar()
    }

    /**
     * Mengatur sensitivitas jarak pencarian radar.
     * Semakin besar nilainya, maka jangkauan radar akan disesuaikan secara dinamis.
     * @param progress Nilai progres dari slider (SeekBar) di tampilan.
     */
    fun setSearchParameter(progress: Int) {
        val oldProgress = _searchRangeProgress.value
        _searchRangeProgress.value = progress

        // Konversi nilai progres UI ke parameter yang dimengerti oleh alat (SDK)
        val sdkParameter = 35 - progress

        viewModelScope.launch(Dispatchers.IO) {
            val success = sdkManager.setUhfRadarDynamicDistance(sdkParameter)
            if (success) {
                Log.d("RadarViewModel", "Parameter jarak berhasil diatur ke: $sdkParameter")

                // Jika sedang melacak dan mode pencarian diubah (misal dari 'cari satu' ke 'cari semua'),
                // maka radar perlu dimulai ulang secara otomatis.
                if (_isTracking.value == true) {
                    if ((oldProgress != 0 && progress == 0) || (oldProgress == 0 && progress != 0 && !_targetEpcForRadar.value.isNullOrBlank())) {
                        launch(Dispatchers.Main) {
                            _toastMessage.postValue("Mode pencarian diubah, memulai ulang radar...")
                            stopTracking()
                            delay(200) // Beri waktu jeda agar alat siap
                            startTracking(getApplication<Application>().applicationContext)
                        }
                    }
                }
            } else {
                Log.e("RadarViewModel", "Gagal mengatur parameter jarak.")
                _toastMessage.postValue("Gagal mengatur parameter jarak.")
            }
        }
    }

    /**
     * Menghapus pesan petunjuk (Toast) agar tidak muncul berulang kali di layar.
     */
    fun clearToastMessage() {
        _toastMessage.value = null
    }

    /**
     * Fungsi pembersihan saat layar ditutup atau dihancurkan.
     * Memastikan radar dimatikan dan semua pendengar data dilepaskan untuk menghemat baterai
     * dan mencegah kebocoran memori (memory leak).
     */
    override fun onCleared() {
        super.onCleared()
        Log.d("RadarViewModel", "ViewModel dibersihkan, menghentikan radar jika aktif.")
        if (sdkManager.isUhfRadarActive) {
            sdkManager.stopUhfRadar()
        }

        // Lepas semua callback agar tidak ada beban di memori
        sdkManager.onUhfRadarDataUpdated = null
        sdkManager.onUhfRadarError = null
        sdkManager.onUhfRadarStarted = null
        sdkManager.onUhfRadarStopped = null
    }
}