package com.example.aplikasistockopnameperpus

import android.app.Application
import android.util.Log
import com.example.aplikasistockopnameperpus.data.database.AppDatabase
import com.example.aplikasistockopnameperpus.data.repository.BookRepository
import com.example.aplikasistockopnameperpus.sdk.ChainwaySDKManager
import com.example.aplikasistockopnameperpus.util.RealtimeStreamManager

/**
 * Kelas [Application] kustom untuk aplikasi ini.
 *
 * Kelas ini bertanggung jawab untuk inisialisasi komponen-komponen penting
 * yang dibutuhkan selama siklus hidup aplikasi, seperti database, repository,
 * dan SDK manager.
 */
class MyApplication : Application() {

    /**
     * Properti lazy untuk mendapatkan instance dari [AppDatabase].
     * Instance ini akan dibuat hanya sekali saat pertama kali diakses.
     */
    private val database by lazy { AppDatabase.getDatabase(this) }

    /**
     * Properti lazy untuk mendapatkan instance dari [BookRepository].
     * Repository ini menyediakan akses terpusat ke data buku.
     */
    val bookRepository by lazy {
        BookRepository(
            bookMasterDao = database.bookMasterDao(),
            stockOpnameReportDao = database.stockOpnameReportDao(),
            stockOpnameItemDao = database.stockOpnameItemDao()
        )
    }

    /**
     * Properti lazy untuk mendapatkan instance dari [RealtimeStreamManager].
     * Manager ini digunakan untuk streaming data secara realtime.
     */
    val realtimeStreamManager: RealtimeStreamManager by lazy {
        RealtimeStreamManager()
    }

    /**
     * Instance dari [ChainwaySDKManager] yang digunakan di seluruh aplikasi.
     * Setter bersifat privat untuk memastikan instance ini hanya diinisialisasi di dalam kelas ini.
     */
    lateinit var sdkManager: ChainwaySDKManager
        private set

    /**
     * Dipanggil saat aplikasi dibuat.
     *
     * Metode ini menginisialisasi [ChainwaySDKManager].
     */
    override fun onCreate() {
        super.onCreate()
        Log.d("MyApplication", "Application Created")

        // Inisialisasi ChainwaySDKManager
        // Semua logika inisialisasi dan koneksi awal SDK ada di dalam konstruktor/init ChainwaySDKManager
        try {
            sdkManager = ChainwaySDKManager(this)
            Log.i("MyApplication", "ChainwaySDKManager initialized via MyApplication.")
        } catch (e: Exception) {
            Log.e("MyApplication", "Error initializing ChainwaySDKManager from MyApplication", e)
            // Anda mungkin ingin menangani ini dengan cara aplikasi tidak bisa melanjutkan
            // atau menyediakan implementasi SDK "dummy" / "null" jika terjadi kegagalan kritis.
            // throw RuntimeException("Critical failure: ChainwaySDKManager could not be initialized.", e)
        }
    }

    /**
     * Dipanggil saat aplikasi dihentikan.
     *
     * Metode ini melepaskan sumber daya yang digunakan oleh [ChainwaySDKManager].
     */
    override fun onTerminate() {
        super.onTerminate()
        Log.d("MyApplication", "Application Terminated")
        if (::sdkManager.isInitialized) {
            sdkManager.releaseResources()
            Log.d("MyApplication", "ChainwaySDKManager resources released via MyApplication.")
        }
        // AppDatabase.destroyInstance() // Jika perlu
    }
}
