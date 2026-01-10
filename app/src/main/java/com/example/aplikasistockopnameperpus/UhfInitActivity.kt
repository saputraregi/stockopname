/**
 * @file UhfInitActivity.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief "Halaman Utama & Gerbang Koneksi": Titik awal pengguna untuk menghubungkan alat dan memilih fitur.
 *
 * @description
 * Activity ini bertindak sebagai "Dashboard" atau Menu Utama aplikasi. Fungsi krusialnya adalah
 * memastikan komunikasi antara perangkat Android dan modul pemindai (RFID & Barcode) terjalin
 * dengan benar sebelum petugas melakukan pekerjaan.
 *
 * Fitur utama:
 * 1. Kontrol Koneksi: Tombol untuk menyalakan (Hubungkan) atau mematikan (Putuskan) alat hardware.
 * 2. Indikator Status: Menampilkan status koneksi alat secara real-time (Terhubung/Tidak).
 * 3. Menu Navigasi: Daftar ikon untuk mengakses seluruh fitur aplikasi (Stock Opname, Tagging, Radar, dll).
 * 4. Pengamanan Fitur: Membatasi akses ke fitur hardware jika alat belum terhubung.
 *
 * Aplikasi ini menggunakan pola asinkron (Coroutines) untuk menghubungkan alat agar antarmuka
 * tetap lancar dan tidak membeku saat proses inisialisasi hardware.
 */

package com.example.aplikasistockopnameperpus

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.RecyclerView
import com.example.aplikasistockopnameperpus.adapter.MenuAdapter
import com.example.aplikasistockopnameperpus.model.MenuAction
import com.example.aplikasistockopnameperpus.model.MenuItem
import com.example.aplikasistockopnameperpus.sdk.ChainwaySDKManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Kelas UI utama yang mengelola menu aplikasi dan inisialisasi perangkat keras.
 */
class UhfInitActivity : AppCompatActivity() {

    private lateinit var recyclerViewMenu: RecyclerView
    private lateinit var menuAdapter: MenuAdapter
    private lateinit var textViewReaderStatus: TextView
    private lateinit var buttonReaderAction: Button

    /** Akses ke pengelola perangkat keras (SDK). */
    private lateinit var sdkManager: ChainwaySDKManager

    /**
     * Variabel pelacak status koneksi alat.
     * Menggunakan 'setter' khusus agar setiap kali status berubah, tampilan layar
     * dan status menu (aktif/mati) langsung diperbarui otomatis.
     */
    private var isUhfReaderActuallyConnected: Boolean = false
        set(value) {
            field = value
            updateUIBasedOnConnectionState()
            menuAdapter.setReaderConnected(value)
        }

    /**
     * Dipanggil saat layar pertama kali dibuat.
     * Menghubungkan elemen UI dan menyiapkan daftar menu.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_uhf_init)

        // Mengambil referensi SDK dari pusat aplikasi
        sdkManager = (application as MyApplication).sdkManager

        textViewReaderStatus = findViewById(R.id.textViewReaderStatus)
        buttonReaderAction = findViewById(R.id.buttonReaderAction)
        recyclerViewMenu = findViewById(R.id.recyclerViewMenu)

        setupRecyclerView()   // Mengisi daftar menu
        setupReaderButton()   // Menyiapkan tombol koneksi
    }

    /**
     * Dipanggil setiap kali pengguna kembali ke layar ini.
     * Mengaktifkan kembali pendengar (callback) dari alat hardware untuk memantau status.
     */
    override fun onResume() {
        super.onResume()
        Log.d("UhfInitActivity", "onResume: Menghubungkan pendengar status alat.")
        setupSdkManagerCallbacks()
        // Sinkronisasi status UI dengan kondisi alat yang sebenarnya
        isUhfReaderActuallyConnected = sdkManager.isDeviceReady("uhf")
    }

    /**
     * Dipanggil saat pengguna meninggalkan layar ini.
     * Melepaskan pendengar (callback) agar tidak terjadi pemborosan memori (leak).
     */
    override fun onPause() {
        super.onPause()
        Log.d("UhfInitActivity", "onPause: Melepaskan pendengar status alat.")
        sdkManager.onDeviceStatusChanged = null
    }

    /**
     * Menyiapkan jembatan informasi dari perangkat keras ke layar ini.
     * Jika alat tiba-tiba terputus (misal: baterai habis), layar akan langsung berubah.
     */
    private fun setupSdkManagerCallbacks() {
        sdkManager.onDeviceStatusChanged = { isConnected, deviceType ->
            // Menjalankan pembaruan di jalur utama (Main Thread) agar aplikasi tidak crash
            lifecycleScope.launch(Dispatchers.Main) {
                if (deviceType == "UHF") {
                    Log.d("UhfInitActivity", "Status alat berubah: $isConnected")
                    isUhfReaderActuallyConnected = isConnected
                }
            }
        }
    }

    /**
     * Menyusun daftar fitur aplikasi ke dalam grid/daftar di layar.
     */
    private fun setupRecyclerView() {
        val menuItems = listOf(
            MenuItem("Import/Export", R.drawable.ic_import, MenuAction.IMPORT_EXPORT),
            MenuItem("Pair & Write Tag", R.drawable.ic_booktagging, MenuAction.PAIRING_WRITE),
            MenuItem("Stock Opname", R.drawable.ic_stock, MenuAction.STOCK_OPNAME),
            MenuItem("Report", R.drawable.ic_report, MenuAction.REPORT),
            MenuItem("Book Checking", R.drawable.ic_book_check, MenuAction.BOOK_CHECK),
            MenuItem("Stream to PC", R.drawable.ic_pc, MenuAction.STREAM_TO_PC),
            MenuItem("Read/Write Tag", R.drawable.ic_scan_uhf, MenuAction.READ_WRITE_TAG),
            MenuItem("Read Barcode", R.drawable.ic_barcode_menu, MenuAction.READ_BARCODE),
            MenuItem("Radar", R.drawable.ic_radar, MenuAction.RADAR),
            //MenuItem("Setup", R.drawable.ic_settings, MenuAction.SETUP)
        )

        menuAdapter = MenuAdapter(menuItems, sdkManager.isDeviceReady("uhf")) { menuAction ->
            handleMenuAction(menuAction)
        }
        recyclerViewMenu.adapter = menuAdapter
    }

    /**
     * Menangani aksi klik pada setiap menu.
     * Memastikan pengguna sudah menghubungkan alat sebelum membuka fitur yang memerlukan pindaian.
     *
     * @param menuAction Jenis fitur yang dipilih pengguna.
     */
    private fun handleMenuAction(menuAction: MenuAction) {
        // Daftar fitur yang wajib terhubung ke alat hardware
        val hardwareRequiredActions = listOf(
            MenuAction.STOCK_OPNAME, MenuAction.READ_WRITE_TAG, MenuAction.RADAR,
            //MenuAction.PAIRING_WRITE, MenuAction.SETUP, MenuAction.BOOK_CHECK,
            MenuAction.STREAM_TO_PC, MenuAction.READ_BARCODE
        )

        if (!isUhfReaderActuallyConnected && menuAction in hardwareRequiredActions) {
            showToast("Harap hubungkan reader terlebih dahulu.")
            return
        }

        // Membuka layar (Activity) yang sesuai dengan pilihan menu
        val intent = when (menuAction) {
            MenuAction.IMPORT_EXPORT -> Intent(this, ImportExportActivity::class.java)
            MenuAction.STOCK_OPNAME -> Intent(this, StockOpnameActivity::class.java)
            MenuAction.REPORT -> Intent(this, ReportActivity::class.java)
            MenuAction.BOOK_CHECK -> Intent(this, BookCheckActivity::class.java)
            MenuAction.READ_WRITE_TAG -> Intent(this, ReadWriteTagActivity::class.java)
            MenuAction.READ_BARCODE -> Intent(this, ReadBarcodeActivity::class.java)
            MenuAction.STREAM_TO_PC -> Intent(this, StreamToPcActivity::class.java)
            MenuAction.RADAR -> Intent(this, RadarActivity::class.java)
            MenuAction.SETUP -> Intent(this, SetupActivity::class.java)
            MenuAction.PAIRING_WRITE -> Intent(this, BookTaggingActivity::class.java)
        }

        try {
            startActivity(intent)
        } catch (e: Exception) {
            showToast("Gagal membuka menu.")
            Log.e("UhfInitActivity", "Error saat pindah layar: ${e.message}")
        }
    }

    /** Menentukan apakah tombol akan menjalankan fungsi 'Hubungkan' atau 'Putuskan'. */
    private fun setupReaderButton() {
        buttonReaderAction.setOnClickListener {
            if (isUhfReaderActuallyConnected) disconnectReader() else connectReader()
        }
    }

    /**
     * Memulai proses penghubungan ke perangkat keras pemindai.
     * Dilakukan di latar belakang (IO Thread) agar aplikasi tidak macet (lag).
     */
    private fun connectReader() {
        textViewReaderStatus.text = "Status Reader: Mencoba menghubungkan..."
        buttonReaderAction.isEnabled = false

        lifecycleScope.launch {
            val success = withContext(Dispatchers.IO) {
                try {
                    sdkManager.initializeModules() // Memicu inisialisasi hardware
                    sdkManager.isDeviceReady("uhf")
                } catch (e: Exception) {
                    Log.e("UhfInitActivity", "Gagal inisialisasi: ${e.message}")
                    false
                }
            }

            if (!success && !isUhfReaderActuallyConnected) {
                showToast("Gagal menghubungkan reader UHF.")
            }
            buttonReaderAction.isEnabled = true
        }
    }

    /**
     * Memutus koneksi ke perangkat keras dan melepaskan sumber daya.
     */
    private fun disconnectReader() {
        textViewReaderStatus.text = "Status Reader: Memutuskan koneksi..."
        buttonReaderAction.isEnabled = false

        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    sdkManager.releaseResources() // Melepaskan hardware
                }
                showToast("Reader berhasil diputuskan.")
            } catch (e: Exception) {
                showToast("Gagal memutuskan koneksi.")
            }
            buttonReaderAction.isEnabled = true
        }
    }

    /**
     * Memperbarui tampilan visual (Warna Tombol, Teks Status) berdasarkan kondisi koneksi.
     */
    private fun updateUIBasedOnConnectionState() {
        if (isUhfReaderActuallyConnected) {
            textViewReaderStatus.text = "Status Reader: Terhubung"
            buttonReaderAction.text = "Putuskan Koneksi"
            buttonReaderAction.backgroundTintList = ContextCompat.getColorStateList(this, R.color.merah_warning)
        } else {
            textViewReaderStatus.text = "Status Reader: Tidak Terhubung"
            buttonReaderAction.text = "Hubungkan Reader"
            buttonReaderAction.backgroundTintList = ContextCompat.getColorStateList(this, R.color.design_default_color_primary)
        }
        buttonReaderAction.isEnabled = true
    }

    /** Menampilkan pesan singkat (Toast) di layar. */
    private fun showToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    /**
     * Pembersihan akhir saat aplikasi ditutup untuk mencegah kebocoran memori.
     */
    override fun onDestroy() {
        super.onDestroy()
        sdkManager.onDeviceStatusChanged = null
    }
}
