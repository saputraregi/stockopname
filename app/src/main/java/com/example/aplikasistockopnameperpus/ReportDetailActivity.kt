/**
 * @file ReportDetailActivity.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief "Layar Rincian Laporan": Menampilkan daftar lengkap hasil pindaian dari satu sesi opname.
 *
 * @description
 * Activity ini bertindak sebagai lembar detail dari sebuah laporan Stock Opname. Di sini, pengguna
 * dapat melihat status setiap buku (Ditemukan, Hilang, atau Baru) yang terekam pada sesi tersebut.
 *
 * Fitur utama:
 * 1. Ringkasan Statistik: Menampilkan total buku yang seharusnya ada vs hasil temuan di lapangan.
 * 2. Daftar Item Rinci: Menampilkan setiap buku menggunakan [ReportItemAdapter].
 * 3. Penyaringan Data: Memungkinkan pencarian buku spesifik di dalam laporan melalui [FilterActivity].
 * 4. Ekspor Data: Fitur untuk mengubah daftar buku yang ditemukan menjadi file teks (.txt).
 * 5. Integrasi File: Mampu membuka file hasil ekspor secara langsung menggunakan aplikasi pembaca teks.
 */

package com.example.aplikasistockopnameperpus

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.aplikasistockopnameperpus.adapter.ReportItemAdapter
import com.example.aplikasistockopnameperpus.databinding.ActivityReportDetailBinding
import com.example.aplikasistockopnameperpus.model.FilterCriteria
import com.example.aplikasistockopnameperpus.viewmodel.BookMasterDisplayWrapper
import com.example.aplikasistockopnameperpus.viewmodel.ReportDetailGlobalState
import com.example.aplikasistockopnameperpus.viewmodel.ReportDetailViewModel
import com.example.aplikasistockopnameperpus.viewmodel.ReportDetailViewModelFactory
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.io.File

/**
 * Kelas UI yang mengelola tampilan rincian item dalam sebuah laporan stock opname.
 */
class ReportDetailActivity : AppCompatActivity() {

    /** Objek untuk mengakses elemen tampilan di layar. */
    private lateinit var binding: ActivityReportDetailBinding

    /** ID unik laporan yang sedang dibuka. */
    private var currentReportId: Long = -1L

    /** Nama sesi laporan untuk kebutuhan judul dan penamaan file. */
    private var currentReportSessionName: String = "Laporan Detail"

    /** Alat bantu untuk menempelkan daftar buku ke dalam daftar di layar. */
    private lateinit var reportItemAdapter: ReportItemAdapter

    /**
     * Pemicu untuk membuka layar Filter dan menangkap hasilnya.
     * Hasil filter akan langsung diterapkan ke daftar rincian laporan.
     */
    private val filterActivityLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val returnedFilterCriteria = result.data?.getParcelableExtra<FilterCriteria>(FilterActivity.EXTRA_RESULT_FILTER_CRITERIA)
            returnedFilterCriteria?.let {
                Log.d(TAG, "Kriteria filter diterima untuk laporan.")
                reportDetailViewModel.applyFilterToReportItems(it)
            }
        }
    }

    /** Objek pengelola logika data rincian laporan (ViewModel). */
    private val reportDetailViewModel: ReportDetailViewModel by lazy {
        ViewModelProvider(
            this,
            ReportDetailViewModelFactory(application, currentReportId)
        )[ReportDetailViewModel::class.java]
    }

    companion object {
        /** Kunci identitas untuk menerima ID laporan dari layar daftar laporan. */
        const val EXTRA_REPORT_ID = "extra_report_id"
        /** Kunci identitas untuk menerima judul laporan. */
        const val EXTRA_TITLE = "extra_title"
        private const val TAG = "ReportDetailActivity"
    }

    /**
     * Dipanggil saat layar pertama kali dibuat.
     * Mengambil data dari layar sebelumnya dan menginisialisasi komponen layar.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityReportDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Mengambil kiriman data ID dan Nama dari layar Daftar Laporan
        currentReportId = intent.getLongExtra(EXTRA_REPORT_ID, -1L)
        currentReportSessionName = intent.getStringExtra(EXTRA_TITLE) ?: getString(R.string.title_activity_report_detail_default)

        // Jika ID tidak valid, batalkan pembukaan layar
        if (currentReportId == -1L) {
            Toast.makeText(this, getString(R.string.error_invalid_report_id), Toast.LENGTH_LONG).show()
            finish()
            return
        }

        setupToolbar()         // Siapkan bagian atas layar
        setupRecyclerView()    // Siapkan wadah daftar buku
        setupButtonListeners() // Siapkan tombol klik
        observeViewModel()     // Pantau aliran data otomatis
        loadReportHeaderDetails() // Ambil statistik ringkasan laporan
    }

    /** Menyiapkan menu pilihan pada toolbar (tombol ekspor). */
    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.report_detail_menu, menu)
        return true
    }

    /** Menangani aksi saat tombol ekspor atau tombol kembali ditekan. */
    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_export_found_items_txt -> {
                // Bersihkan nama file dari karakter ilegal sebelum diekspor
                val baseFileName = currentReportSessionName.take(50).replace("[^a-zA-Z0-9_.-]".toRegex(), "_")
                reportDetailViewModel.exportFilteredItemCodesToTxt(baseFileName)
                true
            }
            android.R.id.home -> {
                onBackPressedDispatcher.onBackPressed()
                return true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    /** Konfigurasi Toolbar dan tombol kembali. */
    private fun setupToolbar() {
        setSupportActionBar(binding.toolbarReportDetail)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = getString(R.string.title_report_detail_loading)
        binding.toolbarReportDetail.setNavigationOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }
    }

    /** Menyiapkan daftar (RecyclerView) untuk menampilkan baris rincian buku. */
    private fun setupRecyclerView() {
        reportItemAdapter = ReportItemAdapter { wrapper ->
            // Menampilkan toast singkat saat salah satu baris buku diklik
            Toast.makeText(this, "Item: ${wrapper.bookMaster.title ?: wrapper.bookMaster.itemCode}", Toast.LENGTH_SHORT).show()
        }
        binding.recyclerViewReportItems.apply {
            adapter = reportItemAdapter
            layoutManager = LinearLayoutManager(this@ReportDetailActivity)
            setHasFixedSize(true)
        }
    }

    /** Menyiapkan aksi saat tombol filter ditekan. */
    private fun setupButtonListeners() {
        binding.buttonShowFilterPageReportDetail.setOnClickListener {
            openFilterPageForReport()
        }
    }

    /**
     * Menghubungkan antarmuka layar dengan aliran data dari ViewModel.
     * Mengatur pembaruan daftar buku, status loading, dan status ekspor secara otomatis.
     */
    private fun observeViewModel() {
        // 1. Memantau Daftar Item: Diperbarui jika ada pencarian atau filter
        lifecycleScope.launch {
            reportDetailViewModel.filteredReportDisplayItems.collectLatest { displayItems ->
                reportItemAdapter.submitList(displayItems)
                updateEmptyStateView(displayItems.isEmpty())
            }
        }

        // 2. Memantau Status Global: Menampilkan loading spinner atau pesan error
        lifecycleScope.launch {
            reportDetailViewModel.globalListState.collectLatest { state ->
                when (state) {
                    is ReportDetailGlobalState.Idle -> binding.progressBarReportDetail.visibility = View.GONE
                    is ReportDetailGlobalState.Loading -> {
                        binding.progressBarReportDetail.visibility = View.VISIBLE
                        binding.textViewEmptyReportItems.visibility = View.GONE
                    }
                    is ReportDetailGlobalState.Error -> {
                        binding.progressBarReportDetail.visibility = View.GONE
                        Toast.makeText(this@ReportDetailActivity, state.message, Toast.LENGTH_LONG).show()
                        updateEmptyStateView(reportItemAdapter.itemCount == 0, state.message)
                    }
                    is ReportDetailGlobalState.Success -> binding.progressBarReportDetail.visibility = View.GONE
                }
            }
        }

        // 3. Memantau Status Ekspor TXT
        lifecycleScope.launch {
            reportDetailViewModel.exportTxtState.collectLatest { state ->
                val exportMenuItem = binding.toolbarReportDetail.menu.findItem(R.id.action_export_found_items_txt)
                when (state) {
                    is ReportDetailGlobalState.Idle -> exportMenuItem?.isEnabled = true
                    is ReportDetailGlobalState.Loading -> {
                        exportMenuItem?.isEnabled = false
                        Toast.makeText(this@ReportDetailActivity, getString(R.string.message_exporting_data), Toast.LENGTH_SHORT).show()
                    }
                    is ReportDetailGlobalState.Error -> {
                        exportMenuItem?.isEnabled = true
                        Toast.makeText(this@ReportDetailActivity, state.message, Toast.LENGTH_LONG).show()
                        reportDetailViewModel.clearExportState()
                    }
                    is ReportDetailGlobalState.Success -> {
                        exportMenuItem?.isEnabled = true
                        state.message?.let { Toast.makeText(this@ReportDetailActivity, it, Toast.LENGTH_LONG).show() }
                        reportDetailViewModel.clearExportState()
                    }
                }
            }
        }

        // 4. Memantau Kriteria Filter: Memperbarui teks keterangan filter di atas daftar
        lifecycleScope.launch {
            reportDetailViewModel.currentReportFilterCriteria.collectLatest {
                updateActiveFilterInfo()
            }
        }
    }

    /**
     * Memuat rincian statistik laporan (jumlah buku ditemukan, hilang, dll)
     * untuk ditampilkan pada bagian header.
     */
    private fun loadReportHeaderDetails() {
        lifecycleScope.launch {
            try {
                val report = reportDetailViewModel.getReportHeaderDetails(currentReportId)
                if (report != null) {
                    currentReportSessionName = report.reportName
                    supportActionBar?.title = getString(R.string.title_report_detail_prefix, currentReportSessionName.take(30))
                    binding.textViewReportNameHeader.text = getString(R.string.report_session_name_prefix, currentReportSessionName)
                    binding.textViewReportStatsHeader.text = getString(
                        R.string.report_stats_format,
                        report.totalItemsExpected,
                        report.totalItemsFound,
                        report.totalItemsMissing,
                        report.totalItemsNewOrUnexpected
                    )
                } else {
                    supportActionBar?.title = getString(R.string.title_report_not_found)
                    binding.textViewReportNameHeader.text = getString(R.string.error_report_not_found_detail)
                    binding.textViewReportStatsHeader.visibility = View.GONE
                    binding.buttonShowFilterPageReportDetail.isEnabled = false
                }
            } catch (e: Exception) {
                Log.e(TAG, "Gagal memuat header laporan.", e)
                supportActionBar?.title = getString(R.string.title_report_error)
                binding.textViewReportNameHeader.text = getString(R.string.error_loading_report_header)
                binding.textViewReportStatsHeader.visibility = View.GONE
            }
        }
    }

    /** Membuka layar penyaringan (Filter) khusus untuk rincian laporan ini. */
    private fun openFilterPageForReport() {
        val intent = Intent(this, FilterActivity::class.java)
        val currentCriteria = reportDetailViewModel.currentReportFilterCriteria.value
        intent.putExtra(FilterActivity.EXTRA_CURRENT_FILTER_CRITERIA, currentCriteria)
        intent.putExtra(FilterActivity.EXTRA_CONTEXT_USAGE, FilterActivity.CONTEXT_REPORT_DETAIL)
        filterActivityLauncher.launch(intent)
    }

    /** Memperbarui label teks yang menjelaskan filter apa yang sedang aktif di layar. */
    private fun updateActiveFilterInfo() {
        val filterDescription = reportDetailViewModel.buildActiveFilterDescription()
        if (filterDescription != null) {
            binding.textViewActiveFilterInfo.text = filterDescription
            binding.textViewActiveFilterInfo.visibility = View.VISIBLE
        } else {
            binding.textViewActiveFilterInfo.text = getString(R.string.filter_not_active_placeholder)
            binding.textViewActiveFilterInfo.visibility = View.GONE
        }
    }

    /** Menangani tampilan saat daftar buku kosong agar tidak membingungkan pengguna. */
    private fun updateEmptyStateView(isEmpty: Boolean, customMessage: String? = null) {
        if (isEmpty) {
            binding.recyclerViewReportItems.visibility = View.GONE
            binding.textViewEmptyReportItems.visibility = View.VISIBLE
            binding.textViewEmptyReportItems.text = customMessage ?:
                    if (reportDetailViewModel.currentReportFilterCriteria.value != FilterCriteria()) {
                        getString(R.string.message_no_items_match_filter)
                    } else {
                        getString(R.string.message_no_items_in_report_initial)
                    }
        } else {
            binding.recyclerViewReportItems.visibility = View.VISIBLE
            binding.textViewEmptyReportItems.visibility = View.GONE
        }
    }

    /**
     * Membuka file TXT hasil ekspor menggunakan aplikasi pembaca teks eksternal.
     * @param fileUri Lokasi file di dalam penyimpanan perangkat.
     */
    private fun openExportedFile(fileUri: Uri) {
        try {
            val authority = "${applicationContext.packageName}.provider"
            val fileToOpen = File(fileUri.path!!)
            val contentUri = FileProvider.getUriForFile(this, authority, fileToOpen)

            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "text/plain")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            if (intent.resolveActivity(packageManager) != null) {
                startActivity(intent)
            } else {
                Toast.makeText(this, getString(R.string.error_no_app_to_open_file), Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Gagal membuka file hasil ekspor: $fileUri", e)
            Toast.makeText(this, getString(R.string.error_failed_to_open_file, e.message), Toast.LENGTH_SHORT).show()
        }
    }
}
