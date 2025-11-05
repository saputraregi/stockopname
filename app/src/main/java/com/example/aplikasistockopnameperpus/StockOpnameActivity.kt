package com.example.aplikasistockopnameperpus // Sesuaikan dengan package Anda

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.KeyEvent
import android.view.View
//import android.widget.AdapterView
//import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
// import androidx.compose.ui.geometry.isEmpty // Tidak digunakan, bisa dihapus
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.aplikasistockopnameperpus.adapter.BookListAdapter
import com.example.aplikasistockopnameperpus.databinding.ActivityStockOpnameBinding
import com.example.aplikasistockopnameperpus.viewmodel.StockOpnameUiState
import com.example.aplikasistockopnameperpus.viewmodel.StockOpnameViewModel
import com.example.aplikasistockopnameperpus.data.database.OpnameStatus
import com.example.aplikasistockopnameperpus.FilterActivity // Pastikan import ini benar
import com.example.aplikasistockopnameperpus.model.FilterCriteria // Pastikan import ini benar
import com.google.android.material.switchmaterial.SwitchMaterial
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Activity utama untuk proses stock opname.
 *
 * Activity ini bertanggung jawab untuk menampilkan daftar buku, statistik opname,
 * dan mengelola interaksi pengguna seperti memulai/menghentikan pemindaian (UHF & Barcode),
 * memulai sesi baru, menyimpan hasil, dan menerapkan filter.
 * Ia berkomunikasi dengan [StockOpnameViewModel] untuk semua logika bisnis dan pembaruan data.
 */
class StockOpnameActivity : AppCompatActivity() {

    /** Properti untuk view binding, memungkinkan akses aman ke view di layout. */
    private lateinit var binding: ActivityStockOpnameBinding
    /** Instance ViewModel yang terikat dengan lifecycle Activity ini. */
    private val stockViewModel: StockOpnameViewModel by viewModels()
    /** Adapter untuk menampilkan daftar buku dalam RecyclerView. */
    private lateinit var bookListAdapter: BookListAdapter

    // --- AWAL PENAMBAHAN UNTUK TOMBOL FISIK & MODE SCAN ---
    /** Kode tombol untuk trigger utama pemindai fisik pada perangkat. */
    private val TRIGGER_KEY_MAIN = 293
    /** Kode tombol untuk trigger cadangan/sekunder pemindai fisik. */
    private val TRIGGER_KEY_BACKUP = 139

    /**
     * Enum untuk merepresentasikan mode pemindaian yang aktif.
     */
    private enum class ScanMode { UHF, BARCODE }
    /** Menyimpan mode pemindaian saat ini (UHF atau Barcode). Defaultnya adalah UHF. */
    private var currentScanMode = ScanMode.UHF // Default mode, bisa Anda sesuaikan
    // --- AKHIR PENAMBAHAN UNTUK TOMBOL FISIK & MODE SCAN ---


    /**
     * Companion object untuk menyimpan konstanta yang digunakan dalam aplikasi.
     */
    object AppConstants {
        /** Format tanggal yang digunakan untuk nama file ekspor dan nama sesi default. */
        const val EXPORT_DATE_FORMAT = "yyyyMMdd_HHmmss"
    }

    /**
     * Dipanggil saat Activity pertama kali dibuat.
     * Menginisialisasi layout, view binding, toolbar, RecyclerView, listener tombol,
     * dan memulai observasi pada ViewModel.
     * @param savedInstanceState State yang disimpan dari instance sebelumnya.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityStockOpnameBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbarStockOpname)

        Log.d("StockOpnameActivity", "onCreate: ViewBinding initialized.")

        // --- AWAL PENAMBAHAN: Inisialisasi Switch Mode Scan ---
        // Asumsikan Anda telah menambahkan <com.google.android.material.switchmaterial.SwitchMaterial
        // android:id="@+id/switchScanMode" ... /> di activity_stock_opname.xml
        // Jika belum, Anda perlu menambahkannya.
        // Pastikan binding.switchScanMode merujuk ke ID yang benar.

        // Defaultkan switch ke mode UHF (jika isChecked = true berarti BARCODE)
        // Menginisialisasi switch untuk memilih mode pindai (UHF/Barcode)
        binding.switchScanModeInternal.isChecked = (currentScanMode == ScanMode.BARCODE) // Sesuaikan jika perlu
        binding.switchScanModeInternal.setOnCheckedChangeListener { _, isChecked ->
             currentScanMode = if (isChecked) {
                 Log.d("StockOpnameActivity", "Mode Pindai diubah ke BARCODE melalui Switch")
                 ScanMode.BARCODE
             } else {
                 Log.d("StockOpnameActivity", "Mode Pindai diubah ke UHF melalui Switch")
                 ScanMode.UHF
             }
        //     // Anda mungkin ingin menonaktifkan tombol scan lain di UI jika ada
             updateScanButtonUIBasedOnMode()
         }
         updateScanButtonUIBasedOnMode() // Panggil untuk set tampilan awal tombol
        // --- AKHIR PENAMBAHAN: Inisialisasi Switch Mode Scan ---

        setupRecyclerView()
        setupButtonListeners()
        observeViewModelState()

        // Jika ini adalah pembuatan Activity pertama kali, minta ViewModel untuk memulai sesi opname baru.
        if (stockViewModel.uiState.value is StockOpnameUiState.Initial) {
            stockViewModel.startNewOpnameSession()
            Log.d("StockOpnameActivity", "onCreate: Initial opname session requested from Activity.")
        }

        Log.d("StockOpnameActivity", "onCreate: Setup methods completed.")
    }

    /**
     * Mendeteksi penekanan tombol fisik.
     * Jika tombol yang ditekan adalah trigger pemindai, maka akan memanggil [onPhysicalTriggerPressed].
     * @param keyCode Kode dari tombol yang ditekan.
     * @param event Objek KeyEvent yang mendeskripsikan event penekanan tombol.
     * @return `true` jika event telah ditangani, `false` jika tidak.
     */
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (event == null) return super.onKeyDown(keyCode, event)

        // Cek apakah tombol yang ditekan adalah salah satu trigger pemindai.
        if (keyCode == TRIGGER_KEY_MAIN || keyCode == TRIGGER_KEY_BACKUP) {
            // Pastikan aksi hanya dijalankan sekali per penekanan (bukan saat ditahan).
            if (event.repeatCount == 0) {
                Log.d("StockOpnameActivity", "Tombol fisik ditekan (keyCode: $keyCode), memanggil onPhysicalTriggerPressed.")
                onPhysicalTriggerPressed()
            }
            return true // Event sudah ditangani
        }
        return super.onKeyDown(keyCode, event)
    }

    /**
     * Logika yang dijalankan saat tombol trigger fisik ditekan.
     * Fungsi ini akan memeriksa state UI saat ini dan mode pindai yang aktif,
     * lalu memanggil fungsi `toggleScan` yang sesuai di ViewModel.
     */
    private fun onPhysicalTriggerPressed() {
        // Pastikan Anda mendapatkan state terbaru dari switchScanMode jika listenernya
        // tidak langsung mengupdate currentScanMode atau jika ada race condition.
        // Untuk sekarang, kita asumsikan currentScanMode sudah benar dari listener switch.
        // Sinkronisasi mode pindai berdasarkan state terakhir dari switch UI.
        currentScanMode = if (binding.switchScanModeInternal.isChecked) ScanMode.BARCODE else ScanMode.UHF


        val currentState = stockViewModel.uiState.value
        // Mencegah aksi jika aplikasi sedang dalam proses loading.
        if (currentState is StockOpnameUiState.Loading) {
            showToast(getString(R.string.wait_for_loading_to_finish))
            Log.d("StockOpnameActivity", "Tombol fisik: Aksi dibatalkan, sedang loading.")
            return
        }

        // Pengecekan silang scan (jika UHF mau scan tapi Barcode aktif, atau sebaliknya)
        // Mencegah pemindaian silang (misalnya, menekan trigger untuk UHF saat scan Barcode aktif).
        if (currentState is StockOpnameUiState.Success) {
            if (currentScanMode == ScanMode.UHF && currentState.isBarcodeScanning) {
                showToast(getString(R.string.stop_barcode_scan_before_uhf)) // Tambahkan string ini
                Log.d("StockOpnameActivity", "Tombol fisik: Aksi UHF dibatalkan, scan Barcode sedang aktif.")
                return
            }
            if (currentScanMode == ScanMode.BARCODE && currentState.isUhfScanning) {
                showToast(getString(R.string.stop_uhf_scan_before_barcode)) // Tambahkan string ini
                Log.d("StockOpnameActivity", "Tombol fisik: Aksi Barcode dibatalkan, scan UHF sedang aktif.")
                return
            }
        }


        // Jalankan aksi scan berdasarkan mode yang aktif.
        when (currentScanMode) {
            ScanMode.UHF -> {
                Log.i("StockOpnameActivity", "Tombol fisik: Mode UHF aktif, memanggil toggleUhfScan.")
                stockViewModel.toggleUhfScan()
            }
            ScanMode.BARCODE -> {
                Log.i("StockOpnameActivity", "Tombol fisik: Mode BARCODE aktif, memanggil toggleBarcodeScan.")
                stockViewModel.toggleBarcodeScan()
            }
        }
    }

    // --- AKHIR PENAMBAHAN: Metode untuk menangani onKeyDown dan aksi tombol fisik ---

    // Metode helper untuk mengupdate UI tombol scan di layout (jika Anda masih memilikinya)
    // berdasarkan mode switch. Ini opsional.
    /**
     * Memperbarui visibilitas tombol pindai pada UI (UHF/Barcode)
     * berdasarkan [currentScanMode] yang sedang aktif.
     */
    private fun updateScanButtonUIBasedOnMode() {
         if (currentScanMode == ScanMode.UHF) {
             binding.buttonStartUhfScan.visibility = View.VISIBLE
             binding.buttonStartBarcodeScan.visibility = View.GONE // Atau set isEnabled = false
         } else {
             binding.buttonStartUhfScan.visibility = View.GONE // Atau set isEnabled = false
             binding.buttonStartBarcodeScan.visibility = View.VISIBLE
         }
     }

    /**
     * Dipanggil ketika sebuah activity yang diluncurkan dengan `startActivityForResult` selesai.
     * Digunakan di sini untuk menerima kriteria filter dari [FilterActivity].
     * @param requestCode Kode permintaan yang digunakan saat memulai activity.
     * @param resultCode Kode hasil yang dikembalikan oleh activity (misalnya, RESULT_OK).
     * @param data Intent yang mungkin berisi data hasil.
     */
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == FilterActivity.REQUEST_CODE_FILTER) {
            if (resultCode == Activity.RESULT_OK) {
                val returnedFilterCriteria = data?.getParcelableExtra<FilterCriteria>(FilterActivity.EXTRA_RESULT_FILTER_CRITERIA)
                if (returnedFilterCriteria != null) {
                    Log.d("StockOpnameActivity", "Filter criteria received: $returnedFilterCriteria")
                    stockViewModel.applyFilterCriteria(returnedFilterCriteria) // Panggil fungsi di ViewModel
                    updateFilterButtonText(true) // Contoh fungsi
                } else {
                    Log.d("StockOpnameActivity", "No filter criteria returned, but result was OK.")
                }
            } else if (resultCode == Activity.RESULT_CANCELED) {
                Log.d("StockOpnameActivity", "Filter page was canceled.")
            }
        }
    }

    // Contoh fungsi untuk update teks tombol filter (opsional)
    /**
     * Mengubah teks pada tombol filter untuk memberikan indikasi visual
     * apakah ada filter yang sedang aktif atau tidak.
     * @param isFilterActive Menandakan apakah ada filter yang baru saja diterapkan.
     */
    private fun updateFilterButtonText(isFilterActive: Boolean) {
        if (isFilterActive) {
            // Cek apakah filter benar-benar memiliki kriteria selain default
            val currentCriteria = stockViewModel.currentFilterCriteria.value
            val isDefaultCriteria = currentCriteria.opnameStatus == null &&
                    currentCriteria.titleQuery.isNullOrBlank() &&
                    currentCriteria.itemCodeQuery.isNullOrBlank() &&
                    currentCriteria.locationQuery.isNullOrBlank() &&
                    currentCriteria.epcQuery.isNullOrBlank() &&
                    currentCriteria.isNewOrUnexpected == null

            if (!isDefaultCriteria) {
                binding.buttonShowFilterPage.text = getString(R.string.button_filter_label_active) // Tambahkan string "Filter (Aktif)"
                // Anda juga bisa mengubah ikon atau style tombol
            } else {
                binding.buttonShowFilterPage.text = getString(R.string.button_filter_label)
            }
        } else {
            binding.buttonShowFilterPage.text = getString(R.string.button_filter_label)
        }
    }

    /**
     * Menginisialisasi RecyclerView, adapter, dan layout manager.
     * Juga mendefinisikan aksi untuk klik pendek dan klik panjang pada item di daftar.
     */
    private fun setupRecyclerView() {
        bookListAdapter = BookListAdapter(
            onItemClick = { bookWrapper ->
                showToast("Buku: ${bookWrapper.bookMaster.title}, Status: ${bookWrapper.displayOpnameStatusText}")
            },
            onItemLongClick = { bookWrapper ->
                // PENYESUAIAN: Logika canMarkAsMissing disesuaikan dengan status baru
                val canMarkAsMissing = when (bookWrapper.bookMaster.opnameStatus) {
                    OpnameStatus.NOT_SCANNED,
                    OpnameStatus.FOUND -> true // Buku yang sudah FOUND juga bisa ditandai hilang jika salah scan
                    else -> false
                }
                if (canMarkAsMissing) {
                    showMarkAsMissingConfirmationDialog(bookWrapper.bookMaster.id, bookWrapper.bookMaster.title ?: getString(R.string.unknown_title))
                }
                true
            }
        )
        binding.recyclerViewBooks.apply {
            adapter = bookListAdapter
            layoutManager = LinearLayoutManager(this@StockOpnameActivity)
        }
        Log.d("StockOpnameActivity", "setupRecyclerView: RecyclerView initialized.")
    }

    /**
     * Menampilkan dialog konfirmasi sebelum menandai sebuah buku sebagai 'Hilang'.
     * @param bookId ID dari buku yang akan ditandai.
     * @param bookTitle Judul buku untuk ditampilkan di pesan dialog.
     */
    private fun showMarkAsMissingConfirmationDialog(bookId: Long, bookTitle: String) {
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.dialog_mark_missing_title))
            .setMessage(getString(R.string.dialog_mark_missing_message, bookTitle))
            .setPositiveButton(getString(R.string.action_mark_missing)) { _, _ ->
                stockViewModel.markSelectedMissing(listOf(bookId))
            }
            .setNegativeButton(getString(R.string.cancel), null)
            .show()
    }



    /**
     * Mengatur semua listener untuk elemen UI interaktif seperti tombol dan view statistik.
     */
    private fun setupButtonListeners() {
        binding.buttonStartNewSession.setOnClickListener {
            Log.d("StockOpnameActivity", "Start New Session button clicked.")
            showStartNewSessionDialog()
        }

        binding.buttonImportData.setOnClickListener {
            Log.d("StockOpnameActivity", "Import Data button clicked.")
            // Mencegah aksi jika sedang loading atau scanning.
            val currentState = stockViewModel.uiState.value
            if (currentState is StockOpnameUiState.Loading) {
                showToast(getString(R.string.wait_for_loading_to_finish))
                return@setOnClickListener
            }
            if (currentState is StockOpnameUiState.Success && (currentState.isUhfScanning || currentState.isBarcodeScanning)) {
                showToast(getString(R.string.stop_scan_before_action))
                return@setOnClickListener
            }
            // Membuka halaman Import/Export
            try {
                val intent = Intent(this, ImportExportActivity::class.java)
                startActivity(intent)
            } catch (e: Exception) {
                Log.e("StockOpnameActivity", "Error starting ImportExportActivity", e)
                showToast(getString(R.string.error_opening_import_export_page))
            }
        }

        // Listener untuk panel statistik
        binding.buttonShowFilterPage.setOnClickListener { // Gunakan ID tombol filter baru Anda
            openFilterPage()
        }
        Log.d("StockOpnameActivity", "setupButtonListeners: Listeners set.")

        binding.gridLayoutStatistics.setOnClickListener {
            navigateToBookListDetail(getString(R.string.title_all_books), stockViewModel.currentFilterCriteria.value)
        }

        binding.textViewFoundBooksValue.setOnClickListener {
            val foundFilter = FilterCriteria(opnameStatus = OpnameStatus.FOUND)
            // Anda mungkin ingin menggabungkan dengan filter yang sudah aktif:
            val currentGlobalFilter = stockViewModel.currentFilterCriteria.value
            val combinedFilter = foundFilter.copy( // Salin filter global
                titleQuery = currentGlobalFilter.titleQuery,
                itemCodeQuery = currentGlobalFilter.itemCodeQuery,
                locationQuery = currentGlobalFilter.locationQuery,
                epcQuery = currentGlobalFilter.epcQuery
                // Jangan override isNewOrUnexpected kecuali memang diinginkan
            )
            navigateToBookListDetail(getString(R.string.stat_found), combinedFilter)
        }

        binding.textViewMissingBooksValue.setOnClickListener {
            val missingFilter = FilterCriteria(opnameStatus = OpnameStatus.MISSING)
            val currentGlobalFilter = stockViewModel.currentFilterCriteria.value
            val combinedFilter = missingFilter.copy(
                titleQuery = currentGlobalFilter.titleQuery,
                itemCodeQuery = currentGlobalFilter.itemCodeQuery,
                locationQuery = currentGlobalFilter.locationQuery,
                epcQuery = currentGlobalFilter.epcQuery
            )
            navigateToBookListDetail(getString(R.string.stat_missing), combinedFilter)
        }

        binding.textViewNewOrUnexpectedBooksValue.setOnClickListener {
            val newFilter = FilterCriteria(isNewOrUnexpected = true) // Ini mungkin perlu disesuaikan dengan bagaimana Anda menandai buku baru/tak terduga
            val currentGlobalFilter = stockViewModel.currentFilterCriteria.value
            val combinedFilter = newFilter.copy(
                titleQuery = currentGlobalFilter.titleQuery,
                itemCodeQuery = currentGlobalFilter.itemCodeQuery,
                locationQuery = currentGlobalFilter.locationQuery,
                epcQuery = currentGlobalFilter.epcQuery
            )
            // Jika ingin semua yang 'isNewOrUnexpected' tanpa peduli status opname lain:
            // val specificNewFilter = FilterCriteria(isNewOrUnexpected = true)
            navigateToBookListDetail(getString(R.string.stat_new_unexpected), combinedFilter)
        }

        binding.textViewTotalBooksValue.setOnClickListener {
            val totalMasterFilter = stockViewModel.currentFilterCriteria.value.copy(
                opnameStatus = null, // Tampilkan semua status opname
                isNewOrUnexpected = null // Tampilkan yang diharapkan dan tidak diharapkan
            )
            navigateToBookListDetail(getString(R.string.stat_total_master), totalMasterFilter)
        }


        // Listener untuk tombol pindai
        binding.buttonStartUhfScan.setOnClickListener {
            Log.d("StockOpnameActivity", "UHF Scan button clicked.")
            // Jika mode Barcode aktif, pindahkan switch ke UHF
                if (::binding.isInitialized && binding.switchScanModeInternal.isChecked) { // Jika BARCODE aktif
                    binding.switchScanModeInternal.isChecked = false // Pindah ke UHF
                }
            currentScanMode = ScanMode.UHF // Pastikan mode sesuai
            stockViewModel.toggleUhfScan()
        }

        binding.buttonStartBarcodeScan.setOnClickListener {
            Log.d("StockOpnameActivity", "Barcode Scan button clicked.")
            // Jika mode UHF aktif, pindahkan switch ke Barcode
                if (::binding.isInitialized && !binding.switchScanModeInternal.isChecked) { // Jika UHF aktif
                    binding.switchScanModeInternal.isChecked = true // Pindah ke BARCODE
                }
             currentScanMode = ScanMode.BARCODE // Pastikan mode sesuai
            stockViewModel.toggleBarcodeScan()
        }

        binding.buttonSaveAndExport.setOnClickListener {
            Log.d("StockOpnameActivity", "Save button clicked.")
            handleSaveOpname()
        }

        binding.buttonSaveSessionName.setOnClickListener {
            val newName = binding.editTextSessionName.text.toString().trim()
            if (newName.isNotEmpty()) {
                stockViewModel.updateCurrentOpnameSessionName(newName)
                showToast(getString(R.string.toast_session_name_updated))
            } else {
                showToast(getString(R.string.toast_session_name_cannot_be_empty))
            }
        }
        Log.d("StockOpnameActivity", "setupButtonListeners: Listeners set.")
    }

    /**
     * Membuka [BookListDetailActivity] untuk menampilkan daftar buku yang lebih detail
     * berdasarkan kriteria filter yang diberikan.
     * @param title Judul yang akan ditampilkan di toolbar halaman detail.
     * @param filterCriteria Objek [FilterCriteria] yang akan digunakan untuk query data.
     */
    private fun navigateToBookListDetail(title: String, filterCriteria: FilterCriteria) {
        val intent = Intent(this, BookListDetailActivity::class.java).apply {
            putExtra(BookListDetailActivity.EXTRA_FILTER_CRITERIA, filterCriteria)
            putExtra(BookListDetailActivity.EXTRA_TITLE, title)
        }
        startActivity(intent)
    }

    /**
     * Membuka [FilterActivity] untuk memungkinkan pengguna mengatur filter.
     * Kriteria filter yang aktif saat ini dikirimkan ke halaman filter.
     */
    private fun openFilterPage() {
        val intent = Intent(this, FilterActivity::class.java)
        // Ambil kriteria filter yang aktif saat ini dari ViewModel
        val currentCriteria = stockViewModel.currentFilterCriteria.value // Asumsi ViewModel sudah memiliki state ini
        intent.putExtra(FilterActivity.EXTRA_CURRENT_FILTER_CRITERIA, currentCriteria)
        startActivityForResult(intent, FilterActivity.REQUEST_CODE_FILTER)
    }

    /**
     * Menampilkan dialog konfirmasi sebelum memulai sesi opname baru.
     * Dialog akan memberikan peringatan jika ada data yang belum disimpan di sesi saat ini.
     */
    private fun showStartNewSessionDialog() {
        val currentState = stockViewModel.uiState.value
        // Mencegah jika sedang scan
        if (currentState is StockOpnameUiState.Success && (currentState.isUhfScanning || currentState.isBarcodeScanning)) {
            showToast(getString(R.string.stop_scan_before_new_session))
            return
        }

        // PENYESUAIAN: Hapus misplacedBooksInSession dari pengecekan hasUnsavedData
        // Cek apakah ada perubahan data di sesi saat ini
        val hasUnsavedData = (currentState as? StockOpnameUiState.Success)?.let {
            it.foundBooksInSession > 0 ||
                    // it.misplacedBooksInSession > 0 || // DIHAPUS
                    it.newOrUnexpectedBooksCount > 0 ||
                    it.allBooksInCurrentSessionForCalc.any { book -> book.opnameStatus == OpnameStatus.MISSING }
        } ?: false

        val dialogMessage = if (hasUnsavedData) {
            getString(R.string.dialog_new_session_warning_unsaved_data)
        } else {
            getString(R.string.dialog_new_session_confirmation)
        }

        AlertDialog.Builder(this)
            .setTitle(getString(R.string.dialog_new_session_title))
            .setMessage(dialogMessage)
            .setPositiveButton(getString(R.string.action_start_new)) { _, _ ->
                stockViewModel.startNewOpnameSession()
            }
            .setNegativeButton(getString(R.string.cancel), null)
            .show()
    }

    /**
     * Mengatur observer untuk [StockOpnameViewModel.uiState].
     * Setiap kali state berubah, fungsi ini akan memperbarui seluruh UI
     * sesuai dengan state yang baru (misalnya, menampilkan progress bar,
     * memperbarui daftar buku, statistik, dan status tombol).
     */
    private fun observeViewModelState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                stockViewModel.uiState.collect { state ->
                    Log.d("StockOpnameActivity", "New UI State: ${state::class.java.simpleName}")
                    binding.progressBarOpname.visibility = if (state is StockOpnameUiState.Loading) View.VISIBLE else View.GONE

                    when (state) {
                        is StockOpnameUiState.Initial -> {
                            setButtonStates(isLoading = false, isUhfScanning = false, isBarcodeScanning = false, canSave = false)
                            bookListAdapter.submitList(emptyList())
                            updateStatistics(0, 0, 0, 0) // PENYESUAIAN: Hapus parameter misplaced
                            binding.textViewLastScannedTag.text = getString(R.string.opname_session_not_started)
                            binding.textViewSessionNameValue.text = getString(R.string.default_session_name_prefix)
                            binding.editTextSessionName.setText("")
                            Log.d("StockOpnameActivity", "UIState.Initial: UI Reset")
                        }
                        is StockOpnameUiState.Loading -> {
                            setButtonStates(isLoading = true, isUhfScanning = false, isBarcodeScanning = false, canSave = false)
                            binding.textViewLastScannedTag.text = getString(R.string.status_loading_data)
                            Log.d("StockOpnameActivity", "UIState.Loading: UI Updated")
                        }
                        is StockOpnameUiState.Success -> {
                            // PENYESUAIAN: Hapus misplacedBooksInSession dari kalkulasi canSaveCurrentSession
                            // Tentukan apakah tombol simpan harus aktif
                            val canSaveCurrentSession = state.foundBooksInSession > 0 ||
                                    // state.misplacedBooksInSession > 0 || // DIHAPUS
                                    state.newOrUnexpectedBooksCount > 0 ||
                                    state.missingBooksInSession > 0 ||
                                    state.allBooksInCurrentSessionForCalc.any { it.opnameStatus == OpnameStatus.MISSING }

                            setButtonStates(
                                isLoading = false,
                                isUhfScanning = state.isUhfScanning,
                                isBarcodeScanning = state.isBarcodeScanning,
                                canSave = canSaveCurrentSession
                            )
                            bookListAdapter.submitList(state.displayedBooks)
                            // PENYESUAIAN: Hapus state.misplacedBooksInSession dari pemanggilan updateStatistics
                            updateStatistics(
                                state.totalBooksInMaster,
                                state.foundBooksInSession,
                                // state.misplacedBooksInSession, // DIHAPUS
                                state.missingBooksInSession,
                                state.newOrUnexpectedBooksCount
                            )
                            binding.textViewLastScannedTag.text = state.lastScanMessage.ifEmpty { getString(R.string.scan_ready_prompt) }
                            binding.textViewSessionNameValue.text = state.currentOpnameSessionName
                            if (binding.editTextSessionName.text.toString() != state.currentOpnameSessionName) {
                                binding.editTextSessionName.setText(state.currentOpnameSessionName)
                            }

                            // Tampilkan pesan Toast jika ada
                            state.toastMessage?.let { message ->
                                showToast(message)
                                stockViewModel.clearToastMessage()
                            }
                            Log.d("StockOpnameActivity", "UIState.Success: UHF=${state.isUhfScanning}, Barcode=${state.isBarcodeScanning}, Books=${state.displayedBooks.size}, Filter=${state.currentFilter}")
                        }
                        is StockOpnameUiState.Error -> {
                            setButtonStates(isLoading = false, isUhfScanning = false, isBarcodeScanning = false, canSave = false)
                            val errorMessage = getString(R.string.error_prefix_colon, state.message)
                            showToast(errorMessage, Toast.LENGTH_LONG)
                            binding.textViewLastScannedTag.text = errorMessage
                            Log.e("StockOpnameActivity", "UIState.Error: ${state.message}")
                        }
                    }
                }
            }
        }
        Log.d("StockOpnameActivity", "observeViewModelState: UI state observer setup.")
    }

    // PENYESUAIAN: Hapus parameter misplaced dan update UI yang sesuai
    /**
     * Memperbarui teks pada view statistik di UI.
     * @param total Jumlah total buku di master data.
     * @param found Jumlah buku yang ditemukan.
     * @param missing Jumlah buku yang hilang.
     * @param newOrUnexpected Jumlah buku baru atau tak terduga yang ditemukan.
     */
    private fun updateStatistics(total: Int, found: Int, /*misplaced: Int,*/ missing: Int, newOrUnexpected: Int) {
        binding.textViewTotalBooksValue.text = total.toString()
        binding.textViewFoundBooksValue.text = found.toString()
        binding.textViewMissingBooksValue.text = missing.toString()
        // Opsi: Sembunyikan atau set ke 0 untuk Misplaced Books
        //binding.textViewMisplacedBooksValue.text = "0" // Atau sembunyikan View: binding.textViewMisplacedBooksValue.visibility = View.GONE (dan labelnya)
        binding.textViewNewOrUnexpectedBooksValue.text = newOrUnexpected.toString()
    }

    /**
     * Mengatur status aktif/nonaktif (enabled/disabled) dan teks dari tombol-tombol utama
     * berdasarkan state aplikasi saat ini.
     * @param isLoading `true` jika aplikasi sedang memuat data.
     * @param isUhfScanning `true` jika pemindaian UHF sedang berlangsung.
     * @param isBarcodeScanning `true` jika pemindaian Barcode sedang berlangsung.
     * @param canSave `true` jika ada data yang bisa disimpan.
     */
    private fun setButtonStates(isLoading: Boolean, isUhfScanning: Boolean, isBarcodeScanning: Boolean, canSave: Boolean) {
        val enableGlobalActions = !isLoading && !isUhfScanning && !isBarcodeScanning

        binding.buttonStartNewSession.isEnabled = enableGlobalActions
        binding.buttonImportData.isEnabled = enableGlobalActions

        binding.buttonStartUhfScan.isEnabled = !isLoading && !isBarcodeScanning
        binding.buttonStartUhfScan.text = if (isUhfScanning) getString(R.string.button_stop_uhf_scan) else getString(R.string.button_start_uhf_scan)

        binding.buttonStartBarcodeScan.isEnabled = !isLoading && !isUhfScanning
        binding.buttonStartBarcodeScan.text = if (isBarcodeScanning) getString(R.string.button_stop_barcode_scan) else getString(R.string.button_start_barcode_scan)

        binding.buttonSaveAndExport.isEnabled = enableGlobalActions && canSave

        binding.editTextSessionName.isEnabled = enableGlobalActions
        binding.buttonSaveSessionName.isEnabled = enableGlobalActions
    }

    /**
     * Menangani logika saat tombol "Simpan" ditekan.
     * Memvalidasi state saat ini dan menampilkan dialog konfirmasi sebelum menyimpan.
     */
    private fun handleSaveOpname() {
        val currentState = stockViewModel.uiState.value
        if (currentState !is StockOpnameUiState.Success) {
            showToast(getString(R.string.no_active_session_to_save))
            return
        }

        // PENYESUAIAN: Hapus misplacedBooksInSession dari pengecekan hasDataToSave
        // val hasDataToSave = currentState.foundBooksInSession > 0 || // Ini sudah ada di canSaveCurrentSession
        //         currentState.newOrUnexpectedBooksCount > 0 ||
        //         // currentState.misplacedBooksInSession > 0 || // DIHAPUS
        //         currentState.allBooksInCurrentSessionForCalc.any { it.opnameStatus == OpnameStatus.MISSING }

        if (currentState.isUhfScanning || currentState.isBarcodeScanning) {
            showToast(getString(R.string.stop_scan_before_saving))
            return
        }

        // Kalkulasi canSaveCurrentSession dari observeViewModelState.Success sudah cukup.
        // Jika !canSave (dari setButtonStates), tombol save tidak akan aktif.
        // Jadi, jika fungsi ini dipanggil, kita asumsikan ada data yang bisa disimpan
        // atau pengguna tetap ingin menyimpan sesi kosong (jika diizinkan).
        // Untuk lebih aman, bisa cek ulang:
        // Validasi ulang apakah ada data yang perlu disimpan.
        val canSaveCurrentSession = currentState.foundBooksInSession > 0 ||
                currentState.newOrUnexpectedBooksCount > 0 ||
                currentState.missingBooksInSession > 0 || // missingBooksInSession dari state UI
                currentState.allBooksInCurrentSessionForCalc.any { it.opnameStatus == OpnameStatus.MISSING }
        if (!canSaveCurrentSession && currentState.allBooksInCurrentSessionForCalc.none { it.opnameStatus != OpnameStatus.NOT_SCANNED } ){
            showToast(getString(R.string.no_data_changes_to_save)) // Buat string resource ini
            return
        }


        // Tentukan nama sesi, gunakan format timestamp jika nama kosong.
        val opnameSessionName = currentState.currentOpnameSessionName.ifBlank {
            val timestamp = SimpleDateFormat(AppConstants.EXPORT_DATE_FORMAT, Locale.getDefault()).format(Date())
            getString(R.string.default_opname_session_name_format, timestamp)
        }

        AlertDialog.Builder(this)
            .setTitle(getString(R.string.save_opname_results_title))
            .setMessage(getString(R.string.save_confirmation_message_prefix, opnameSessionName))
            .setPositiveButton(getString(R.string.save_label)) { _, _ ->
                saveSessionAndHandleResult()
            }
            .setNegativeButton(getString(R.string.cancel), null)
            .show()
    }

    /**
     * Memanggil fungsi simpan di ViewModel dan menangani hasilnya
     * dengan menampilkan pesan Toast kepada pengguna.
     */
    private fun saveSessionAndHandleResult() {
        stockViewModel.saveCurrentOpnameSession { reportId, success, message ->
            if (success) {
                val displayMessage = if (reportId != null && reportId > 0) {
                    getString(R.string.opname_saved_report_id, reportId, message)
                } else {
                    message
                }
                showToast(displayMessage, Toast.LENGTH_LONG)
            } else {
                val failMessage = getString(R.string.failed_to_save_opname_session, message)
                showToast(failMessage, Toast.LENGTH_LONG)
            }
        }
    }

    /**
     * Helper function untuk menampilkan Toast dengan lebih ringkas.
     * @param message Pesan yang akan ditampilkan.
     * @param duration Durasi tampilan Toast (default: SHORT).
     */
    private fun showToast(message: String, duration: Int = Toast.LENGTH_SHORT) {
        Toast.makeText(this, message, duration).show()
    }

    /**
     * Dipanggil saat Activity masuk ke state Paused.
     */
    override fun onPause() {
        super.onPause()
        Log.d("StockOpnameActivity", "onPause called.")
    }

    /**
     * Dipanggil sebelum Activity dihancurkan.
     */
    override fun onDestroy() {
        super.onDestroy()
        Log.d("StockOpnameActivity", "onDestroy called.")
    }
}
