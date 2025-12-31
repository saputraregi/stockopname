/**
 * @file BookCheckActivity.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief "Layar Cek Detail Buku": Mengelola antarmuka untuk mencari dan menampilkan informasi lengkap sebuah buku.
 *
 * @description
 * Activity ini bertugas sebagai wajah dari fitur "Cek Detail Buku". Di sini, pengguna dapat memindai
 * buku menggunakan alat (RFID atau Barcode) untuk melihat informasi seperti judul, lokasi, dan status inventarisnya.
 *
 * Fitur utama:
 * 1. Mendukung dua mode pindaian: UHF (RFID) untuk jarak jauh dan Barcode untuk jarak dekat.
 * 2. Mengintegrasikan tombol fisik alat sebagai pemicu pemindaian.
 * 3. Menampilkan rincian buku secara otomatis setelah pindaian berhasil.
 * 4. Memantau status koneksi alat pemindai secara real-time.
 *
 * Alur kerja UI ini dikontrol sepenuhnya oleh [BookCheckViewModel] untuk memastikan data tetap sinkron
 * meskipun layar diputar atau aplikasi berpindah sementara.
 */

package com.example.aplikasistockopnameperpus

import android.app.Application
import android.graphics.Typeface
import android.os.Bundle
import android.util.Log
import android.view.KeyEvent
import android.view.MenuItem
import android.view.View
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.aplikasistockopnameperpus.data.database.BookMaster
import com.example.aplikasistockopnameperpus.data.database.PairingStatus
import com.example.aplikasistockopnameperpus.data.database.OpnameStatus
import com.example.aplikasistockopnameperpus.databinding.ActivityBookCheckBinding
import com.example.aplikasistockopnameperpus.viewmodel.BookCheckUiState
import com.example.aplikasistockopnameperpus.viewmodel.BookCheckViewModel
import com.example.aplikasistockopnameperpus.data.repository.BookRepository
import com.example.aplikasistockopnameperpus.sdk.ChainwaySDKManager

/**
 * Kelas UI utama untuk fitur pengecekan buku.
 */
class BookCheckActivity : AppCompatActivity() {

    /** Objek untuk mengakses elemen-elemen tampilan di layar. */
    private lateinit var binding: ActivityBookCheckBinding

    /** Objek pengelola logika (ViewModel) yang dihubungkan dengan Pabrik (Factory). */
    private val viewModel: BookCheckViewModel by viewModels {
        BookCheckViewModelFactory(
            application,
            (application as MyApplication).bookRepository,
            (application as MyApplication).sdkManager
        )
    }

    /** Kode tombol fisik pemicu pindaian (Utama). */
    private val TRIGGER_KEY_MAIN = 293
    /** Kode tombol fisik pemicu pindaian (Cadangan). */
    private val TRIGGER_KEY_BACKUP = 139

    /**
     * Dipanggil saat layar pertama kali dibuat.
     * Menyiapkan tampilan, toolbar, dan memulai pemantauan data.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityBookCheckBinding.inflate(layoutInflater)
        setContentView(binding.root)
        Log.d(TAG, "onCreate: ViewBinding initialized.")

        // Menyiapkan toolbar dengan tombol kembali
        setSupportActionBar(binding.toolbarBookCheck)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        setupListeners() // Menyiapkan tombol-tombol
        observeViewModel() // Mulai memantau perubahan data
        Log.d(TAG, "onCreate: Setup methods completed.")
    }

    /**
     * Menangani aksi saat menu atau tombol kembali di toolbar ditekan.
     */
    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            android.R.id.home -> {
                onBackPressedDispatcher.onBackPressed()
                return true
            }
        }
        return super.onOptionsItemSelected(item)
    }

    /**
     * Menyiapkan pendengar (listener) untuk setiap interaksi tombol di layar.
     */
    private fun setupListeners() {
        // Mendengarkan perubahan saklar (Switch) Mode Pindai
        binding.switchBookCheckScanMode.setOnCheckedChangeListener { _, isChecked ->
            // isChecked = true (UHF), isChecked = false (Barcode)
            viewModel.setBookCheckScanMode(isChecked)
            Log.d(TAG, "Switch mode UI diubah, isChecked (UHF): $isChecked")
        }

        // Mendengarkan klik pada tombol Mulai/Berhenti Pindai
        binding.buttonToggleBookCheckScan.setOnClickListener {
            Log.d(TAG, "Tombol UI Toggle Scan Buku diklik.")
            viewModel.toggleSelectedBookCheckScan()
        }

        // Mendengarkan klik pada tombol Bersihkan (Clear)
        binding.buttonClearCheck.setOnClickListener {
            Log.d(TAG, "Tombol Clear diklik.")
            viewModel.clearPreviousResult()
        }
        Log.d(TAG, "setupListeners: Listeners set.")
    }

    /**
     * Menghubungkan tampilan layar dengan aliran data dari ViewModel.
     * Fungsi ini memastikan layar selalu "segar" dan otomatis memperbarui diri jika data berubah.
     */
    private fun observeViewModel() {
        /**
         * Memperbarui seluruh elemen visual berdasarkan status pindaian dan data buku.
         */
        fun refreshAllUiElements() {
            val isUhfScanning = viewModel.isUhfScanningForCheckActive.value ?: false
            val isBarcodeScanning = viewModel.isBarcodeScanningForCheckActive.value ?: false
            val anyScanActive = isUhfScanning || isBarcodeScanning
            val currentMainUiState = viewModel.uiState.value

            Log.d(TAG, "UI Refresh - UHF: $isUhfScanning, Barcode: $isBarcodeScanning, AnyActive: $anyScanActive")

            // Mengubah teks tombol pemicu (Mulai vs Berhenti)
            binding.buttonToggleBookCheckScan.text = if (anyScanActive) {
                getString(R.string.button_stop_scan_book)
            } else {
                getString(R.string.button_start_scan_book)
            }

            // Menonaktifkan tombol jika sedang dalam proses pencarian database
            binding.buttonToggleBookCheckScan.isEnabled = (currentMainUiState !is BookCheckUiState.Searching || anyScanActive)

            // Saklar mode tidak boleh diubah saat pindaian sedang aktif
            binding.switchBookCheckScanMode.isEnabled = !anyScanActive

            // Menentukan kapan tombol "Bersihkan" boleh muncul
            val canShowClearButton = (currentMainUiState is BookCheckUiState.BookFound ||
                    currentMainUiState is BookCheckUiState.BookNotFound ||
                    currentMainUiState is BookCheckUiState.Error)
            binding.buttonClearCheck.isEnabled = canShowClearButton && !anyScanActive
            binding.buttonClearCheck.visibility = if (binding.buttonClearCheck.isEnabled) View.VISIBLE else View.GONE

            // Menampilkan loading spinner saat mencari di database
            binding.progressBarBookCheck.visibility = if (currentMainUiState is BookCheckUiState.Searching) View.VISIBLE else View.GONE

            // Memperbarui kartu rincian buku
            if (currentMainUiState != null) {
                updateUiWithNewToggle(currentMainUiState)
            }
        }

        // Memantau status global layar
        viewModel.uiState.observe(this) { refreshAllUiElements() }
        // Memantau apakah alat RFID sedang bekerja
        viewModel.isUhfScanningForCheckActive.observe(this) { refreshAllUiElements() }
        // Memantau apakah alat Barcode sedang bekerja
        viewModel.isBarcodeScanningForCheckActive.observe(this) { refreshAllUiElements() }

        // Memantau perubahan mode (Switch) untuk memperbarui gaya teks (Tebal/Warna)
        viewModel.isUhfModeSelectedByUi.observe(this) { isUhfSelectedByUi ->
            Log.d(TAG, "Observer: isUhfModeSelectedByUi changed to: $isUhfSelectedByUi")
            binding.switchBookCheckScanMode.isChecked = isUhfSelectedByUi
            val activeColor = ContextCompat.getColor(this, R.color.design_default_color_primary)
            val inactiveColor = ContextCompat.getColor(this, R.color.default_text_color)

            // Memberikan efek visual pada label mode yang aktif
            binding.labelScanModeUhfCheck.setTextColor(if (isUhfSelectedByUi) activeColor else inactiveColor)
            binding.labelScanModeUhfCheck.setTypeface(null, if (isUhfSelectedByUi) Typeface.BOLD else Typeface.NORMAL)
            binding.labelScanModeBarcodeCheck.setTextColor(if (!isUhfSelectedByUi) activeColor else inactiveColor)
            binding.labelScanModeBarcodeCheck.setTypeface(null, if (!isUhfSelectedByUi) Typeface.BOLD else Typeface.NORMAL)
        }

        // Memantau pesan status untuk ditampilkan di bagian bawah layar
        viewModel.statusMessage.observe(this) { message ->
            binding.textViewStatusBookCheck.text = message
        }
    }

    /**
     * Memperbarui visibilitas kartu detail buku dan menampilkan pesan pemberitahuan (Toast).
     * @param state Status UI saat ini dari ViewModel.
     */
    private fun updateUiWithNewToggle(state: BookCheckUiState) {
        // Kartu rincian buku hanya muncul jika buku berhasil ditemukan
        binding.cardViewBookDetailsCheck.visibility = if (state is BookCheckUiState.BookFound) View.VISIBLE else View.GONE

        if (state is BookCheckUiState.BookFound) {
            displayBookDetails(state.book)
        }

        // Menampilkan pesan kesalahan jika terjadi gangguan
        if (state is BookCheckUiState.Error) {
            Toast.makeText(this, state.message, Toast.LENGTH_LONG).show()
        }

        // Menampilkan pesan jika buku tidak ada di database
        if (state is BookCheckUiState.BookNotFound) {
            Toast.makeText(this, getString(R.string.status_book_not_found) + " (ID: ${state.searchedIdentifier})", Toast.LENGTH_LONG).show()
        }
    }

    /**
     * Mengisi informasi buku ke dalam elemen-elemen TextView di layar.
     * @param book Objek data buku dari database.
     */
    private fun displayBookDetails(book: BookMaster) {
        binding.textViewDetailTitle.text = book.title ?: getString(R.string.text_not_available_short)
        binding.textViewDetailItemCode.text = book.itemCode ?: getString(R.string.text_not_available_short)
        binding.textViewDetailLocation.text = book.locationName ?: getString(R.string.text_not_available_short)
        binding.textViewDetailRfidTag.text = book.rfidTagHex ?: getString(R.string.text_not_available_short)
        binding.textViewDetailTid.text = book.tid ?: getString(R.string.text_not_available_short)

        // Menerjemahkan kode status pairing menjadi bahasa yang dimengerti
        binding.textViewDetailPairingStatus.text = when (book.pairingStatus) {
            PairingStatus.NOT_PAIRED -> getString(R.string.pairing_status_not_paired)
            PairingStatus.PAIRED_WRITE_SUCCESS -> getString(R.string.pairing_status_paired_write_success)
            else -> book.pairingStatus.name
        }

        // Menerjemahkan kode status inventaris (Opname)
        binding.textViewDetailOpnameStatus.text = when (book.opnameStatus) {
            OpnameStatus.NOT_SCANNED -> getString(R.string.opname_status_not_scanned)
            OpnameStatus.FOUND -> getString(R.string.opname_status_found)
            OpnameStatus.MISSING -> getString(R.string.opname_status_missing)
            OpnameStatus.NEW_ITEM -> getString(R.string.opname_status_new_item_detected_check)
            else -> book.opnameStatus.name
        }

        // Menampilkan waktu terakhir buku terlihat
        binding.textViewDetailLastSeen.text = viewModel.formatDisplayDate(book.lastSeenTimestamp) +
                if (!book.actualScannedLocation.isNullOrBlank()) " di ${book.actualScannedLocation}" else ""
    }

    /**
     * Menangkap penekanan tombol fisik pada perangkat (tombol pemicu samping/belakang).
     */
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (event == null) return super.onKeyDown(keyCode, event)

        if (keyCode == TRIGGER_KEY_MAIN || keyCode == TRIGGER_KEY_BACKUP) {
            if (event.repeatCount == 0) {
                Log.d(TAG, "Tombol fisik ditekan. Memanggil handlePhysicalTrigger().")
                handlePhysicalTrigger()
            }
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    /**
     * Menangani logika saat tombol fisik ditekan: Memulai pindaian atau menghentikannya.
     */
    private fun handlePhysicalTrigger() {
        val mainUiState = viewModel.uiState.value
        val isUhfCurrentlyScanning = viewModel.isUhfScanningForCheckActive.value == true
        val isBarcodeCurrentlyScanning = viewModel.isBarcodeScanningForCheckActive.value == true
        val isAnyScanActive = isUhfCurrentlyScanning || isBarcodeCurrentlyScanning

        // Jangan izinkan pindaian baru jika sistem sedang sibuk mencari di database
        if (mainUiState is BookCheckUiState.Searching && !isAnyScanActive) {
            Toast.makeText(this, "Proses pencarian lain sedang berjalan.", Toast.LENGTH_SHORT).show()
            return
        }

        if (isAnyScanActive) {
            // Jika sedang nyala, maka matikan
            Log.d(TAG, "Tombol fisik: Menghentikan scan aktif.")
            viewModel.toggleSelectedBookCheckScan()
        } else {
            // Jika sedang mati, maka nyalakan sesuai mode yang terpilih di Switch UI
            val isUhfSelectedBySwitchInActivity = binding.switchBookCheckScanMode.isChecked
            Log.d(TAG, "Tombol fisik: Memulai scan baru (Mode UHF: $isUhfSelectedBySwitchInActivity).")
            viewModel.setBookCheckScanMode(isUhfSelectedBySwitchInActivity)
            viewModel.toggleSelectedBookCheckScan()
        }
    }

    /**
     * Dipanggil saat aplikasi berpindah ke latar belakang (misal: tombol home ditekan).
     * Memastikan alat pindaian dimatikan demi keamanan dan hemat baterai.
     */
    override fun onPause() {
        super.onPause()
        Log.d(TAG, "Layar dijeda (onPause). Memastikan scan berhenti.")
        if (viewModel.isUhfScanningForCheckActive.value == true || viewModel.isBarcodeScanningForCheckActive.value == true) {
            viewModel.toggleSelectedBookCheckScan()
        }
    }

    /**
     * Pembersihan akhir saat layar dihancurkan.
     */
    override fun onDestroy() {
        super.onDestroy()
        Log.d(TAG, "BookCheckActivity hancur.")
    }

    /**
     * Pabrik (Factory) khusus untuk merakit BookCheckViewModel.
     * Dibutuhkan karena ViewModel ini memerlukan data Master (Repository) dan Alat (SDK).
     */
    class BookCheckViewModelFactory(
        private val application: Application,
        private val bookRepository: BookRepository,
        private val sdkManager: ChainwaySDKManager
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(BookCheckViewModel::class.java)) {
                @Suppress("UNCHECKED_CAST")
                return BookCheckViewModel(application, bookRepository, sdkManager) as T
            }
            throw IllegalArgumentException("Kelas ViewModel tidak dikenal.")
        }
    }

    companion object {
        /** Label identitas untuk catatan log sistem. */
        private const val TAG = "BookCheckActivityLog"
    }
}