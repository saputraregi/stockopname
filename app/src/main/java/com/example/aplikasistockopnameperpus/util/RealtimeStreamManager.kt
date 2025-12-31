/**
 * @file RealtimeStreamManager.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief Mengelola koneksi WebSocket untuk streaming data real-time ke PC.
 *
 * @description
 * Anggap file ini sebagai "Penyiar Data Real-time". Kelas ini bertanggung jawab
 * untuk membuat, mengelola, dan menutup koneksi WebSocket ke sebuah server
 * (misalnya aplikasi di PC). Ia menyediakan metode sederhana untuk menghubungkan,
 * memutuskan, dan mengirim data.
 *
 * Kelas ini menggunakan StateFlow untuk menyiarkan status koneksi secara reaktif,
 * sehingga UI dapat mengobservasi dan menampilkan status "Terhubung", "Terputus",
 * atau "Gagal" kepada pengguna secara real-time.
 */
package com.example.aplikasistockopnameperpus.util

import android.util.Log
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit

/**
 * Mengelola koneksi WebSocket untuk streaming data ke server eksternal (PC).
 * Didesain sebagai singleton yang dikelola oleh kelas Application.
 */
class RealtimeStreamManager {

    private val client = OkHttpClient.Builder()
        .pingInterval(10, TimeUnit.SECONDS) // Mengirim ping secara berkala untuk menjaga koneksi tetap hidup
        .build()

    private var webSocket: WebSocket? = null

    // StateFlow untuk menyiarkan status koneksi saat ini ke UI atau ViewModel lain.
    private val _connectionStatus = MutableStateFlow("Terputus")
    val connectionStatus = _connectionStatus.asStateFlow()

    // Scope coroutine yang terikat dengan Main thread untuk pembaruan UI yang aman.
    private val scope = MainScope()

    /**
     * Listener internal untuk menangani event dari siklus hidup WebSocket.
     */
    private val webSocketListener = object : WebSocketListener() {
        /**
         * Dipanggil saat koneksi WebSocket berhasil dibuka.
         */
        override fun onOpen(ws: WebSocket, response: Response) {
            scope.launch {
                _connectionStatus.value = "Terhubung"
                Log.i("RealtimeStreamManager", "Koneksi WebSocket terbuka.")
            }
        }

        /**
         * Dipanggil saat koneksi gagal dibuat atau terputus karena error.
         */
        override fun onFailure(ws: WebSocket, t: Throwable, response: Response?) {
            scope.launch {
                _connectionStatus.value = "Gagal: ${t.message}"
                Log.e("RealtimeStreamManager", "Koneksi gagal", t)
                webSocket = null // Hapus referensi WebSocket yang gagal
            }
        }

        /**
         * Dipanggil saat koneksi sedang dalam proses ditutup.
         */
        override fun onClosing(ws: WebSocket, code: Int, reason: String) {
            scope.launch {
                _connectionStatus.value = "Terputus"
                Log.i("RealtimeStreamManager", "Koneksi ditutup: $reason")
                webSocket = null // Hapus referensi WebSocket yang ditutup
            }
        }

        /**
         * Dipanggil saat menerima pesan teks dari server.
         * (Saat ini hanya untuk logging).
         */
        override fun onMessage(ws: WebSocket, text: String) {
            // Logika jika menerima pesan dari PC (saat ini tidak digunakan)
            Log.d("RealtimeStreamManager", "Menerima pesan dari PC: $text")
        }
    }

    /**
     * Memulai koneksi ke server WebSocket.
     * Jika koneksi sudah ada, koneksi lama akan diputuskan terlebih dahulu.
     *
     * @param ipAddress Alamat IP dari server WebSocket tujuan.
     * @param port Port dari server WebSocket tujuan.
     */
    fun connect(ipAddress: String, port: Int) {
        if (webSocket != null) {
            Log.w("RealtimeStreamManager", "Koneksi sudah ada, putuskan dulu.")
            disconnect()
        }
        _connectionStatus.value = "Menghubungkan..."
        val request = Request.Builder().url("ws://$ipAddress:$port").build()
        webSocket = client.newWebSocket(request, webSocketListener)
    }

    /**
     * Mengirim data String ke server melalui koneksi WebSocket yang aktif.
     *
     * @param data Data String yang akan dikirim.
     */
    fun sendData(data: String) {
        if (webSocket?.send(data) == true) {
            Log.d("RealtimeStreamManager", "Mengirim data: $data")
        } else {
            // Ini bisa terjadi jika koneksi terputus tiba-tiba atau belum terhubung.
            scope.launch { _connectionStatus.value = "Terputus (gagal kirim)" }
            Log.w("RealtimeStreamManager", "Gagal mengirim data, koneksi tidak aktif.")
        }
    }

    /**
     * Memutuskan koneksi WebSocket yang sedang aktif.
     */
    fun disconnect() {
        webSocket?.close(1000, "User disconnected")
        webSocket = null
        scope.launch { _connectionStatus.value = "Terputus" }
    }
}
