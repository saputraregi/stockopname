package com.example.aplikasistockopnameperpus.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.aplikasistockopnameperpus.MyApplication
import com.example.aplikasistockopnameperpus.util.RealtimeStreamManager
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn

/**
 * ViewModel untuk [StreamToPcActivity].
 *
 * Meneruskan aksi dari UI ke [RealtimeStreamManager] untuk mengelola koneksi WebSocket.
 * Mengekspos status koneksi dari stream manager untuk diobservasi oleh UI.
 *
 * @property realtimeStreamManager Instance dari manager yang menangani logika koneksi.
 * @property connectionStatus StateFlow yang memancarkan status koneksi saat ini.
 */
class StreamToPcViewModel(application: Application) : AndroidViewModel(application) {

    private val realtimeStreamManager: RealtimeStreamManager = (application as MyApplication).realtimeStreamManager

    val connectionStatus = realtimeStreamManager.connectionStatus.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = "Inisialisasi..."
    )

    /**
     * Memulai koneksi ke server WebSocket di alamat IP yang diberikan.
     * @param ipAddress Alamat IP dari PC atau server tujuan.
     */
    fun connect(ipAddress: String) {
        // Port 8765 di-hardcode untuk saat ini.
        realtimeStreamManager.connect(ipAddress, 8765)
    }

    /**
     * Memutuskan koneksi WebSocket yang sedang aktif.
     */
    fun disconnect() {
        realtimeStreamManager.disconnect()
    }
}
