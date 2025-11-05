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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * ViewModel untuk [RadarActivity].
 *
 * Mengelola state dan logika untuk fitur pencarian tag RFID menggunakan mode radar.
 * Berinteraksi dengan [ChainwaySDKManager] untuk memulai, menghentikan, dan menerima data radar.
 *
 * @property sdkManager Instance dari [ChainwaySDKManager] yang diambil dari [MyApplication].
 * @property detectedTags [LiveData] yang berisi daftar [RadarUiTag] yang terdeteksi.
 * @property isTracking [LiveData] yang menandakan apakah proses pelacakan radar sedang aktif.
 * @property toastMessage [LiveData] untuk mengirim pesan Toast ke UI.
 * @property searchRangeProgress [LiveData] yang menyimpan progres dari search range/distance.
 * @property targetEpcForRadar [LiveData] yang menyimpan EPC dari tag yang menjadi target pencarian.
 */
class RadarViewModel(application: Application) : AndroidViewModel(application) {

    private val sdkManager: ChainwaySDKManager = (application as MyApplication).sdkManager

    private val _detectedTags = MutableLiveData<List<RadarUiTag>>()
    val detectedTags: LiveData<List<RadarUiTag>> = _detectedTags

    private val _isTracking = MutableLiveData<Boolean>(false)
    val isTracking: LiveData<Boolean> = _isTracking

    private val _toastMessage = MutableLiveData<String?>()
    val toastMessage: LiveData<String?> = _toastMessage

    private val _searchRangeProgress = MutableLiveData<Int>(5)
    val searchRangeProgress: LiveData<Int> = _searchRangeProgress

    private val _targetEpcForRadar = MutableLiveData<String?>()
    val targetEpcForRadar: LiveData<String?> = _targetEpcForRadar

    init {
        setupSdkManagerCallbacks()
    }

    /** Mengatur callback dari [ChainwaySDKManager] untuk menerima event terkait radar. */
    private fun setupSdkManagerCallbacks() {
        sdkManager.onUhfRadarDataUpdated = { tags ->
            _detectedTags.postValue(tags)
        }

        sdkManager.onUhfRadarError = { message ->
            _toastMessage.postValue(message)
            _isTracking.postValue(false)
            Log.e("RadarViewModel", "SDKManager Radar Error: $message")
        }
        sdkManager.onUhfRadarStarted = {
            _isTracking.postValue(true)
            Log.d("RadarViewModel", "SDKManager Radar Started callback")
        }
        sdkManager.onUhfRadarStopped = {
            _isTracking.postValue(false)
            _detectedTags.postValue(emptyList())
            Log.d("RadarViewModel", "SDKManager Radar Stopped callback")
        }
    }

    /**
     * Mengatur EPC target untuk pencarian radar.
     * @param epc EPC dari tag yang akan dicari. Bisa null untuk mencari semua tag.
     */
    fun setTargetEpc(epc: String?) {
        _targetEpcForRadar.value = epc
    }

    /**
     * Memulai proses pelacakan/pencarian radar.
     * @param context Konteks aplikasi.
     */
    fun startTracking(context: Context) {
        val currentTargetEpc = _targetEpcForRadar.value

        if (_isTracking.value == true || sdkManager.isUhfRadarActive) {
            _toastMessage.value = "Pelacakan sudah berjalan."
            return
        }

        _detectedTags.value = emptyList()

        val epcToUseForSdk = if (searchRangeProgress.value == 0) null else currentTargetEpc

        Log.d("RadarViewModel", "Memulai tracking untuk EPC: $epcToUseForSdk")
        sdkManager.startUhfRadar(context.applicationContext, epcToUseForSdk)
    }

    /** Menghentikan proses pelacakan radar. */
    fun stopTracking() {
        if (_isTracking.value == false && !sdkManager.isUhfRadarActive) {
            return
        }
        sdkManager.stopUhfRadar()
    }

    /**
     * Mengatur parameter jarak pencarian radar.
     * @param progress Nilai progres dari UI (misalnya, SeekBar).
     */
    fun setSearchParameter(progress: Int) {
        val oldProgress = _searchRangeProgress.value
        _searchRangeProgress.value = progress
        val sdkParameter = 35 - progress
        viewModelScope.launch(Dispatchers.IO) {
            val success = sdkManager.setUhfRadarDynamicDistance(sdkParameter)
            if (success) {
                Log.d("RadarViewModel", "Parameter jarak dinamis radar berhasil diatur ke: $sdkParameter")
                if (_isTracking.value == true) {
                    if ((oldProgress != 0 && progress == 0) || (oldProgress == 0 && progress != 0 && !_targetEpcForRadar.value.isNullOrBlank())) {
                        launch(Dispatchers.Main) {
                            _toastMessage.postValue("Mode pencarian diubah, memulai ulang radar...")
                            stopTracking()
                            delay(200)
                            startTracking(getApplication<Application>().applicationContext)
                        }
                    }
                }
            } else {
                Log.e("RadarViewModel", "Gagal mengatur parameter jarak dinamis radar: $sdkParameter")
                _toastMessage.postValue("Gagal mengatur parameter jarak.")
            }
        }
    }

    /** Membersihkan pesan Toast setelah ditampilkan. */
    fun clearToastMessage() {
        _toastMessage.value = null
    }

    /** Dipanggil saat ViewModel dihancurkan. Membersihkan resource dan listener. */
    override fun onCleared() {
        super.onCleared()
        if (sdkManager.isUhfRadarActive) {
            sdkManager.stopUhfRadar()
        }
        sdkManager.onUhfRadarDataUpdated = null
        sdkManager.onUhfRadarError = null
        sdkManager.onUhfRadarStarted = null
        sdkManager.onUhfRadarStopped = null
        Log.d("RadarViewModel", "ViewModel cleared and listeners removed.")
    }
}
