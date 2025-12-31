/**
 * @file ImportExportActivity.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief "Layar Pengelola Data": Antarmuka untuk memasukkan (Impor) dan mengeluarkan (Ekspor) data buku.
 *
 * @description
 * Activity ini berfungsi sebagai pusat sinkronisasi data antara aplikasi dan file dokumen luar.
 * Di sini, petugas dapat memperbarui koleksi buku secara massal atau mencadangkan laporan hasil kerja.
 *
 * Fitur utama:
 * 1. Impor Master Data: Mengambil daftar buku dari file Excel/CSV untuk dimasukkan ke database aplikasi.
 * 2. Ekspor Master Data: Menyimpan seluruh daftar buku dari aplikasi ke dalam file dokumen.
 * 3. Ekspor Hasil Opname: Menyimpan laporan rinci pengerjaan Stock Opname terbaru ke dalam file.
 *
 * Seluruh proses pemilihan file menggunakan sistem Android Storage Access Framework (SAF)
 * agar keamanan data pengguna tetap terjaga.
 */

package com.example.aplikasistockopnameperpus

import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.aplikasistockopnameperpus.databinding.ActivityImportExportBinding
import com.example.aplikasistockopnameperpus.util.FileType
import com.example.aplikasistockopnameperpus.util.StorageHelper
import com.example.aplikasistockopnameperpus.viewmodel.ImportExportStatus
import com.example.aplikasistockopnameperpus.viewmodel.ImportExportViewModel
import kotlinx.coroutines.launch

/**
 * Kelas UI yang mengelola interaksi tombol dan pemilihan file untuk proses Impor/Ekspor.
 */
class ImportExportActivity : AppCompatActivity() {

    /** Objek untuk mengakses elemen tampilan (tombol, teks, progress bar). */
    private lateinit var binding: ActivityImportExportBinding

    /** Objek pengelola logika (ViewModel). */
    private val viewModel: ImportExportViewModel by viewModels()

    /** Peluncur (Launcher) sistem untuk memilih file dari penyimpanan HP. */
    private lateinit var importFileLauncher: ActivityResultLauncher<Array<String>>

    /** Peluncur (Launcher) sistem untuk menentukan lokasi penyimpanan file baru. */
    private lateinit var exportFileLauncher: ActivityResultLauncher<String>

    /** Format file yang sedang dipilih untuk ekspor (Excel/CSV/TXT). */
    private var currentExportType: FileType? = null

    /** Jenis data yang sedang ingin diekspor (Master Data atau Hasil Opname). */
    private var currentExportAction: ExportAction? = null

    /**
     * Dipanggil saat layar pertama kali dibuat.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityImportExportBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupLaunchers()      // Menyiapkan peluncur file pemilih
        setupClickListeners() // Menyiapkan aksi tombol-tombol
        observeViewModel()    // Memantau status proses dari sistem
    }

    /**
     * Menyiapkan prosedur pemilihan file (Import) dan pembuatan file (Export).
     * Prosedur ini otomatis berjalan setelah pengguna memilih file di sistem Android.
     */
    private fun setupLaunchers() {
        // Logika saat file untuk Impor terpilih
        importFileLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            uri?.let { selectedUri ->
                lifecycleScope.launch {
                    // Mendapatkan nama file yang dipilih
                    val fileName = StorageHelper.getFileName(this@ImportExportActivity, selectedUri)
                    binding.textViewSelectedFileImportMaster.text = "File terpilih: ${fileName ?: selectedUri.lastPathSegment ?: "Tidak diketahui"}"
                    binding.buttonStartImportMaster.isEnabled = true

                    // Melaporkan file terpilih ke sistem logika
                    viewModel.setSelectedFileForImport(selectedUri)
                    binding.textViewImportExportStatus.text = "Status: File dipilih, siap untuk import."
                }
            } ?: run {
                binding.textViewSelectedFileImportMaster.text = "Tidak ada file dipilih"
                binding.buttonStartImportMaster.isEnabled = false
                viewModel.clearSelectedFileForImport()
                binding.textViewImportExportStatus.text = "Status: Siap"
            }
        }

        // Logika saat lokasi tujuan Ekspor ditentukan oleh pengguna
        exportFileLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri: Uri? ->
            uri?.let { outputUri ->
                currentExportType?.let { fileType ->
                    // Menjalankan proses ekspor berdasarkan jenis data yang dipilih
                    when (currentExportAction) {
                        ExportAction.MASTER_DATA -> viewModel.startExportMasterData(outputUri, fileType)
                        ExportAction.OPNAME_RESULT -> viewModel.startExportOpnameResult(outputUri, fileType)
                        null -> Toast.makeText(this, "Aksi export tidak diketahui", Toast.LENGTH_SHORT).show()
                    }
                } ?: Toast.makeText(this, "Tipe file export tidak dipilih", Toast.LENGTH_SHORT).show()
            } ?: Toast.makeText(this, "Pembuatan file export dibatalkan", Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Menyiapkan aksi saat setiap tombol di layar ditekan.
     */
    private fun setupClickListeners() {
        // Tombol Pilih File Impor
        binding.buttonSelectFileImportMaster.setOnClickListener {
            viewModel.clearSelectedFileForImport()
            binding.textViewImportExportStatus.text = "Status: Memilih file..."
            importFileLauncher.launch(arrayOf(
                "text/csv",
                "application/vnd.ms-excel",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                "text/plain",
                "*/*"
            ))
        }

        // Tombol Mulai Impor (dengan konfirmasi)
        binding.buttonStartImportMaster.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("Konfirmasi Import")
                .setMessage("Apakah Anda yakin ingin mengimpor data dari file ini? Data master yang ada mungkin akan terganti atau diperbarui.")
                .setPositiveButton("Import") { _, _ ->
                    viewModel.startImportMasterData()
                }
                .setNegativeButton("Batal", null)
                .show()
        }

        // Tombol Ekspor Master Data
        binding.buttonExportMasterData.setOnClickListener {
            currentExportAction = ExportAction.MASTER_DATA
            showExportFormatDialog("DataMasterBuku")
        }

        // Tombol Ekspor Hasil Opname
        binding.buttonExportStockOpnameResult.setOnClickListener {
            currentExportAction = ExportAction.OPNAME_RESULT
            showExportFormatDialog("HasilStockOpname")
        }
    }

    /**
     * Menampilkan pilihan format file (Excel, CSV, TXT) sebelum melakukan ekspor.
     * @param defaultFileNamePrefix Nama awal file yang disarankan.
     */
    private fun showExportFormatDialog(defaultFileNamePrefix: String) {
        val availableFileTypes = FileType.values().filter { it.canExport }
        if (availableFileTypes.isEmpty()) {
            Toast.makeText(this, "Tidak ada format export yang tersedia.", Toast.LENGTH_SHORT).show()
            return
        }
        val formats = availableFileTypes.map { it.displayName }.toTypedArray()

        AlertDialog.Builder(this)
            .setTitle("Pilih Format Export")
            .setItems(formats) { _, which ->
                currentExportType = availableFileTypes[which]
                val suggestedName = "$defaultFileNamePrefix.${currentExportType?.extension}"
                exportFileLauncher.launch(suggestedName)
            }
            .show()
    }

    /**
     * Menghubungkan tampilan layar dengan aliran informasi dari ViewModel.
     * Memastikan status loading, sukses, atau error muncul di layar secara real-time.
     */
    private fun observeViewModel() {
        // Memantau alamat file yang sedang dipilih
        viewModel.selectedImportFileUri.observe(this) { uri ->
            if (uri == null) {
                binding.textViewSelectedFileImportMaster.text = "Tidak ada file dipilih"
                binding.buttonStartImportMaster.isEnabled = false
            } else {
                lifecycleScope.launch {
                    val fileName = StorageHelper.getFileName(this@ImportExportActivity, uri)
                    binding.textViewSelectedFileImportMaster.text = "File terpilih: ${fileName ?: uri.lastPathSegment ?: "Tidak diketahui"}"
                    binding.buttonStartImportMaster.isEnabled = true
                }
            }
        }

        // Memantau jalannya proses Impor (Membaca file)
        viewModel.importStatus.observe(this) { status ->
            when (status) {
                is ImportExportStatus.Loading -> {
                    binding.progressBarImportMaster.visibility = View.VISIBLE
                    binding.progressBarImportMaster.isIndeterminate = true
                    binding.buttonStartImportMaster.isEnabled = false
                    binding.buttonSelectFileImportMaster.isEnabled = false
                    binding.textViewImportExportStatus.text = "Status: Sedang memproses import..."
                }
                is ImportExportStatus.Success -> {
                    binding.progressBarImportMaster.visibility = View.GONE
                    binding.buttonStartImportMaster.isEnabled = false
                    binding.buttonSelectFileImportMaster.isEnabled = true

                    val baseMessage = status.message
                    if (status.warnings.isNullOrEmpty()) {
                        binding.textViewImportExportStatus.text = "Status: $baseMessage"
                        Toast.makeText(this, baseMessage, Toast.LENGTH_LONG).show()
                    } else {
                        val warningsText = status.warnings.joinToString("\n- ")
                        val fullMessageToDisplay = "$baseMessage\n\nNamun terdapat beberapa catatan/peringatan:\n- $warningsText"
                        binding.textViewImportExportStatus.text = "Status: $baseMessage (dengan catatan)"
                        AlertDialog.Builder(this)
                            .setTitle("Import Selesai dengan Catatan")
                            .setMessage(fullMessageToDisplay)
                            .setPositiveButton("OK", null)
                            .show()
                    }
                    binding.textViewSelectedFileImportMaster.text = "Pilih file untuk import baru"
                    viewModel.clearSelectedFileForImport()
                }
                is ImportExportStatus.Error -> {
                    binding.progressBarImportMaster.visibility = View.GONE
                    binding.buttonStartImportMaster.isEnabled = true
                    binding.buttonSelectFileImportMaster.isEnabled = true
                    binding.textViewImportExportStatus.text = "Status: Error Import"
                    AlertDialog.Builder(this)
                        .setTitle("Import Gagal")
                        .setMessage(status.errorMessage)
                        .setPositiveButton("OK", null)
                        .show()
                }
                is ImportExportStatus.Progress -> {
                    binding.progressBarImportMaster.visibility = View.VISIBLE
                    binding.progressBarImportMaster.isIndeterminate = false
                    binding.progressBarImportMaster.progress = status.percentage
                    binding.textViewImportExportStatus.text = "Status: Import ${status.percentage}% (${status.processedItems}/${status.totalItems})"
                    binding.buttonStartImportMaster.isEnabled = false
                    binding.buttonSelectFileImportMaster.isEnabled = false
                }
                null -> {
                    binding.progressBarImportMaster.visibility = View.GONE
                    binding.buttonStartImportMaster.isEnabled = viewModel.selectedImportFileUri.value != null
                    binding.buttonSelectFileImportMaster.isEnabled = true
                    binding.textViewImportExportStatus.text = "Status: Siap"
                }
            }
        }

        // Memantau jalannya proses Ekspor (Menyimpan file)
        viewModel.exportStatus.observe(this) { status ->
            val isExporting = status is ImportExportStatus.Loading || status is ImportExportStatus.Progress
            binding.buttonExportMasterData.isEnabled = !isExporting
            binding.buttonExportStockOpnameResult.isEnabled = !isExporting

            when (status) {
                is ImportExportStatus.Loading -> {
                    binding.textViewImportExportStatus.text = "Status: Sedang mengekspor data..."
                }
                is ImportExportStatus.Progress -> {
                    binding.textViewImportExportStatus.text = "Status: Ekspor ${status.percentage}% (${status.processedItems}/${status.totalItems})"
                }
                is ImportExportStatus.Success -> {
                    binding.textViewImportExportStatus.text = "Status: ${status.message}"
                    Toast.makeText(this, status.message, Toast.LENGTH_LONG).show()
                    if (!status.warnings.isNullOrEmpty()){
                        AlertDialog.Builder(this)
                            .setTitle("Export Selesai dengan Catatan")
                            .setMessage("Peringatan:\n- ${status.warnings.joinToString("\n- ")}")
                            .setPositiveButton("OK", null)
                            .show()
                    }
                    viewModel.clearExportStatus()
                }
                is ImportExportStatus.Error -> {
                    binding.textViewImportExportStatus.text = "Status: Error Export"
                    AlertDialog.Builder(this)
                        .setTitle("Export Gagal")
                        .setMessage(status.errorMessage)
                        .setPositiveButton("OK", null)
                        .show()
                    viewModel.clearExportStatus()
                }
                null -> {
                    binding.textViewImportExportStatus.text = "Status: Siap"
                }
            }
        }
    }

    /**
     * Kumpulan aksi ekspor yang tersedia di layar ini.
     */
    private enum class ExportAction {
        /** Ekspor seluruh database master buku. */
        MASTER_DATA,
        /** Ekspor rincian hasil pengerjaan stock opname. */
        OPNAME_RESULT
    }
}
