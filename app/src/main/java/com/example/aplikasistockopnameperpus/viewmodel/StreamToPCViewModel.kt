/**
 * @file StreamToPcViewModel.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief "Manajer Aliran Data ke PC": Mengelola koneksi real-time antara aplikasi dan komputer.
 *
 * @description
 * ViewModel ini bertugas sebagai jembatan komunikasi untuk fitur "Stream ke PC".
 * Ia memungkinkan aplikasi untuk mengirimkan setiap data buku yang dipindai langsung ke
 * layar komputer (PC) melalui jaringan lokal (Wi-Fi).
 *
 * Alur kerjanya meliputi:
 * 1. Memantau status koneksi (apakah sudah terhubung, terputus, atau sedang mencoba).
 * 2. Menerima alamat IP komputer target dari pengguna.
 * 3. Membuka jalur komunikasi (WebSocket) ke komputer tersebut pada port tertentu.
 * 4. Memutuskan koneksi secara aman jika sudah selesai digunakan.
 *
 * Seluruh proses pengiriman data dilakukan secara real-time agar apa yang dipindai di alat
 * langsung muncul di PC saat itu juga.
 */

package com.example.aplikasistockopnameperpus.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.aplikasistockopnameperpus.MyApplication
import com.example.aplikasistockopnameperpus.util.RealtimeStreamManager
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn

/**
 * Kelas pengelola logika untuk fitur pengiriman data real-time ke PC.
 */
class StreamToPcViewModel(application: Application) : AndroidViewModel(application) {

    /** Akses ke manajer aliran data (RealtimeStreamManager). */
    private val realtimeStreamManager: RealtimeStreamManager = (application as MyApplication).realtimeStreamManager

    /**
     * Status koneksi saat ini yang dipantau oleh layar.
     * Memberitahu pengguna apakah sistem sedang "Mencoba Menghubungkan", "Terhubung", atau "Terputus".
     */
    val connectionStatus = realtimeStreamManager.connectionStatus.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = "Inisialisasi..."
    )

    /**
     * Memulai proses penyambungan aplikasi ke komputer (PC).
     *
     * @param ipAddress Alamat IP komputer target (contoh: 192.168.1.10).
     */
    fun connect(ipAddress: String) {
        // Mengarahkan alat untuk terhubung ke komputer pada port 8765
        realtimeStreamManager.connect(ipAddress, 8765)
    }

    /**
     * Memutuskan jalur komunikasi dengan komputer target.
     */
    fun disconnect() {
        realtimeStreamManager.disconnect()
    }
}