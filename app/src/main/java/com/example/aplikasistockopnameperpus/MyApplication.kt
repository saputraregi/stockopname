/**
 * @file MyApplication.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief "Pusat Kendali Utama": Inisialisasi awal seluruh sistem aplikasi.
 *
 * @description
 * Kelas ini adalah komponen pertama yang dijalankan oleh sistem Android saat aplikasi dibuka.
 * Ia bertindak sebagai "Gudang Pusat" yang menyediakan akses ke database, repositori data,
 * dan manajemen alat hardware (RFID & Barcode) untuk seluruh bagian aplikasi lainnya.
 *
 * Tugas utamanya meliputi:
 * 1. Menyiapkan koneksi ke Database lokal (Room).
 * 2. Menginisialisasi [ChainwaySDKManager] untuk menghubungkan aplikasi dengan hardware pemindai.
 * 3. Mengelola siklus hidup aliran data real-time ke PC.
 * 4. Memastikan sumber daya hardware dilepaskan dengan aman saat aplikasi ditutup.
 */

package com.example.aplikasistockopnameperpus

import android.app.Application
import android.util.Log
import com.example.aplikasistockopnameperpus.data.database.AppDatabase
import com.example.aplikasistockopnameperpus.data.repository.BookRepository
import com.example.aplikasistockopnameperpus.sdk.ChainwaySDKManager
import com.example.aplikasistockopnameperpus.util.RealtimeStreamManager

/**
 * Kelas Application utama yang menyimpan status global aplikasi.
 */
class MyApplication : Application() {

    /**
     * Akses ke database aplikasi.
     * Menggunakan 'lazy' agar database hanya dibuat saat benar-benar dibutuhkan untuk pertama kali.
     */
    private val database by lazy { AppDatabase.getDatabase(this) }

    /**
     * Repositori data buku yang menghubungkan kode program dengan database.
     * Ini adalah pintu masuk utama untuk menambah, menghapus, atau mencari data buku.
     */
    val bookRepository by lazy {
        BookRepository(
            bookMasterDao = database.bookMasterDao(),
            stockOpnameReportDao = database.stockOpnameReportDao(),
            stockOpnameItemDao = database.stockOpnameItemDao()
        )
    }

    /**
     * Pengelola pengiriman data real-time ke komputer (PC).
     */
    val realtimeStreamManager: RealtimeStreamManager by lazy {
        RealtimeStreamManager()
    }

    /**
     * Pengelola tunggal untuk alat pemindai fisik (Chainway SDK).
     * Disimpan di sini agar alat hanya diinisialisasi satu kali dan bisa dipakai di layar mana pun.
     */
    lateinit var sdkManager: ChainwaySDKManager
        private set

    /**
     * Prosedur yang dijalankan saat aplikasi pertama kali dinyalakan.
     */
    override fun onCreate() {
        super.onCreate()
        Log.d("MyApplication", "Application Created")

        // Memulai proses penghubungan aplikasi dengan alat pemindai (hardware)
        try {
            sdkManager = ChainwaySDKManager(this)
            Log.i("MyApplication", "ChainwaySDKManager initialized via MyApplication.")
        } catch (e: Exception) {
            Log.e("MyApplication", "Error initializing ChainwaySDKManager from MyApplication", e)
            // Catatan: Jika gagal di sini, alat pemindai tidak akan berfungsi di seluruh layar.
        }
    }

    /**
     * Prosedur yang dijalankan saat aplikasi benar-benar ditutup atau dihentikan oleh sistem.
     */
    override fun onTerminate() {
        super.onTerminate()
        Log.d("MyApplication", "Application Terminated")

        // Memastikan koneksi ke alat hardware diputus dengan aman agar tidak boros baterai
        if (::sdkManager.isInitialized) {
            sdkManager.releaseResources()
            Log.d("MyApplication", "ChainwaySDKManager resources released via MyApplication.")
        }
    }
}
