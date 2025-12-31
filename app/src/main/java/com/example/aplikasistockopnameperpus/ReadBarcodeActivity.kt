/**
 * @file ReadBarcodeActivity.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief "Layar Pembaca Barcode": Antarmuka untuk melakukan pemindaian barcode secara tunggal.
 *
 * @description
 * Activity ini bertugas sebagai wajah dari fitur "Read Barcode". Layar ini memungkinkan pengguna
 * untuk memindai kode batang (barcode) pada buku dan melihat riwayat pindaian secara langsung.
 *
 * Fitur utama:
 * 1. Pemindaian Cepat: Menggunakan tombol melayang (FAB) atau tombol fisik alat.
 * 2. Riwayat Pindaian: Menampilkan daftar barcode yang berhasil dibaca dalam urutan terbaru.
 * 3. Pembersihan Data: Menyediakan menu untuk menghapus riwayat pindaian di layar.
 * 4. Integrasi Hardware: Menangani penekanan tombol pelatuk (trigger) pada perangkat fisik.
 *
 * Seluruh data pindaian dikelola oleh [ReadBarcodeViewModel] dan ditampilkan menggunakan
 * [SimpleTextAdapter] pada komponen RecyclerView.
 */

package com.example.aplikasistockopnameperpus

import android.os.Bundle
import android.util.Log
import android.view.KeyEvent
import android.view.Menu
import android.view.MenuItem
import android.view.View
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.aplikasistockopnameperpus.adapter.SimpleTextAdapter
import com.example.aplikasistockopnameperpus.databinding.ActivityReadBarcodeBinding
import com.example.aplikasistockopnameperpus.viewmodel.ReadBarcodeViewModel

/**
 * Kelas UI yang mengelola tampilan pemindaian barcode.
 */
class ReadBarcodeActivity : AppCompatActivity() {

    /** Objek untuk mengakses elemen tampilan (View Binding). */
    private lateinit var binding: ActivityReadBarcodeBinding

    /** Objek pengelola logika pemindaian (ViewModel). */
    private val viewModel: ReadBarcodeViewModel by viewModels()

    /** Penghubung data untuk menampilkan daftar barcode di RecyclerView. */
    private lateinit var barcodeAdapter: SimpleTextAdapter

    /** Kode tombol fisik pemicu (pelatuk) utama. */
    private val TRIGGER_KEY_MAIN = 293
    /** Kode tombol fisik pemicu (pelatuk) cadangan. */
    private val TRIGGER_KEY_BACKUP = 139

    /**
     * Dipanggil saat layar pertama kali dibuat.
     * Menyiapkan layout, toolbar, recycler view, dan pemantauan data.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityReadBarcodeBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Konfigurasi Toolbar dan tombol kembali
        setSupportActionBar(binding.toolbarReadBarcode)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        binding.toolbarReadBarcode.setNavigationOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }

        // Inisialisasi pendengar dari perangkat keras ke sistem logika
        viewModel.setupSdkListeners()

        setupRecyclerView()   // Siapkan wadah daftar barcode
        setupClickListeners() // Siapkan aksi tombol di layar
        observeViewModel()    // Pantau perubahan data
    }

    /**
     * Menyiapkan aksi klik pada elemen antarmuka.
     */
    private fun setupClickListeners() {
        // Klik pada tombol melayang (FAB) untuk mulai memindai
        binding.fabScanBarcode.setOnClickListener {
            viewModel.startBarcodeScan()
        }
    }

    /**
     * Menyiapkan daftar (RecyclerView) untuk menampilkan riwayat barcode.
     * Daftar diatur agar item terbaru muncul di posisi paling atas (reverse layout).
     */
    private fun setupRecyclerView() {
        barcodeAdapter = SimpleTextAdapter(emptyList())
        binding.recyclerViewScannedBarcodes.apply {
            adapter = barcodeAdapter
            layoutManager = LinearLayoutManager(this@ReadBarcodeActivity).apply {
                reverseLayout = true
                stackFromEnd = true
            }
        }
    }

    /**
     * Menghubungkan elemen UI dengan data dari ViewModel.
     * Memastikan layar otomatis diperbarui setiap kali barcode baru ditemukan.
     */
    private fun observeViewModel() {
        // Menampilkan barcode terakhir yang berhasil dipindai pada label utama
        viewModel.lastScannedBarcode.observe(this) { barcode ->
            binding.textViewLastScannedBarcodeValue.text = barcode ?: ""
        }

        // Memperbarui daftar riwayat barcode di layar
        viewModel.scannedBarcodesList.observe(this) { barcodes ->
            barcodeAdapter.updateData(barcodes)
            if (barcodes.isNotEmpty()) {
                binding.recyclerViewScannedBarcodes.scrollToPosition(0)
            }
        }

        // Menampilkan atau menyembunyikan indikator loading (progress bar)
        viewModel.isLoading.observe(this) { isLoading ->
            binding.progressBarScan.visibility = if (isLoading) View.VISIBLE else View.GONE
            // Cegah klik ganda pada tombol saat pemindaian sedang aktif
            binding.fabScanBarcode.isEnabled = !isLoading
        }
    }

    /**
     * Membuat menu pada toolbar (tombol bersihkan daftar).
     */
    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.menu_clear_list, menu)
        return true
    }

    /**
     * Menangani aksi saat item menu di toolbar ditekan.
     */
    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_clear -> {
                // Hapus seluruh riwayat pindaian
                viewModel.clearScanHistory()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    /**
     * Menangani logika saat tombol fisik (pelatuk) ditekan.
     * Mulai menyalakan laser pemindai.
     */
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (event == null) return super.onKeyDown(keyCode, event)
        if (keyCode == TRIGGER_KEY_MAIN || keyCode == TRIGGER_KEY_BACKUP) {
            if (event.repeatCount == 0) {
                viewModel.startBarcodeScan()
            }
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    /**
     * Menangani logika saat tombol fisik (pelatuk) dilepas.
     * Menghentikan operasi laser pemindai.
     */
    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        if (event == null) return super.onKeyUp(keyCode, event)
        if (keyCode == TRIGGER_KEY_MAIN || keyCode == TRIGGER_KEY_BACKUP) {
            viewModel.stopBarcodeScan()
            return true
        }
        return super.onKeyUp(keyCode, event)
    }

    /**
     * Dipanggil saat aplikasi pindah ke latar belakang.
     * Memastikan laser pemindai dimatikan demi keamanan.
     */
    override fun onPause() {
        super.onPause()
        viewModel.stopBarcodeScan()
    }

    /**
     * Pembersihan akhir saat layar dihancurkan.
     * Memutus hubungan dengan sensor perangkat keras untuk mencegah kebocoran memori.
     */
    override fun onDestroy() {
        super.onDestroy()
        (application as MyApplication).sdkManager.onBarcodeScanned = null
        Log.d("ReadBarcodeActivity", "Layar dihancurkan, pendengar sensor dilepaskan.")
    }
}
