/**
 * @file FilterActivity.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief "Layar Pengaturan Penyaringan": Menyediakan antarmuka untuk membatasi data yang ditampilkan.
 *
 * @description
 * Activity ini berfungsi sebagai formulir pencarian canggih (Filter). Pengguna dapat menentukan
 * kriteria tertentu agar daftar buku yang muncul di layar Stock Opname atau Laporan menjadi
 * lebih ringkas dan relevan.
 *
 * Fitur penyaringan meliputi:
 * 1. Status Inventaris: (Semua, Ditemukan, Belum Discan, Hilang, atau Item Baru).
 * 2. Pencarian Teks: Berdasarkan Judul Buku, Kode Item (Barcode), atau Lokasi Rak.
 * 3. Kode RFID: Mencari berdasarkan nomor identitas elektronik (EPC) tertentu.
 * 4. Item Baru: Opsi untuk hanya menampilkan buku yang tidak terdaftar di database utama.
 *
 * Setelah pengguna menekan tombol "Terapkan", kriteria ini dikemas dalam objek [FilterCriteria]
 * dan dikirimkan kembali ke layar pemanggil.
 */

package com.example.aplikasistockopnameperpus

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.MenuItem
import android.widget.RadioButton
import androidx.appcompat.app.AppCompatActivity
import com.example.aplikasistockopnameperpus.R
import com.example.aplikasistockopnameperpus.data.database.OpnameStatus
import com.example.aplikasistockopnameperpus.databinding.ActivityFilterStockOpnameBinding
import com.example.aplikasistockopnameperpus.model.FilterCriteria

/**
 * Kelas UI untuk mengatur kriteria penyaringan data.
 */
class FilterActivity : AppCompatActivity() {

    /** Objek untuk mengakses elemen tampilan di layar (seperti tombol, input teks, dll). */
    private lateinit var binding: ActivityFilterStockOpnameBinding

    /** Menyimpan kriteria filter yang sedang aktif saat ini. */
    private var currentFilterCriteria: FilterCriteria? = null

    companion object {
        /** Kode permintaan untuk identifikasi hasil pindaian filter. */
        const val REQUEST_CODE_FILTER = 101
        /** Kunci untuk mengirim kriteria filter yang ada ke layar ini. */
        const val EXTRA_CURRENT_FILTER_CRITERIA = "current_filter_criteria"
        /** Kunci untuk mengirimkan hasil kriteria filter baru kembali ke layar asal. */
        const val EXTRA_RESULT_FILTER_CRITERIA = "result_filter_criteria"

        // Konstanta identitas konteks penggunaan (opsional)
        const val EXTRA_CONTEXT_USAGE = "extra_context_usage"
        const val CONTEXT_STOCK_OPNAME = "context_stock_opname"
        const val CONTEXT_REPORT_DETAIL = "context_report_detail"
    }

    /**
     * Dipanggil saat layar pertama kali dibuka.
     * Menyiapkan tampilan, memuat kriteria filter yang sudah ada, dan menyiapkan tombol.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityFilterStockOpnameBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Menyiapkan bagian atas layar (Toolbar)
        setSupportActionBar(binding.toolbarFilter)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        // Mengambil kriteria filter yang dikirim dari layar sebelumnya (jika ada)
        if (intent.hasExtra(EXTRA_CURRENT_FILTER_CRITERIA)) {
            currentFilterCriteria = intent.getParcelableExtra(EXTRA_CURRENT_FILTER_CRITERIA)
        }

        // Mengisi formulir di layar sesuai dengan data filter yang ada
        populateUiWithCriteria(currentFilterCriteria ?: FilterCriteria())

        // Tombol "Terapkan Filter"
        binding.buttonApplyFilter.setOnClickListener {
            applyAndReturnFilters()
        }

        // Tombol "Reset" (Menghapus semua saringan)
        binding.buttonResetFilter.setOnClickListener {
            resetFilters()
        }
    }

    /**
     * Mengisi kolom-kolom input di layar berdasarkan data kriteria yang diberikan.
     * @param criteria Objek yang berisi data saringan (status, judul, dll).
     */
    private fun populateUiWithCriteria(criteria: FilterCriteria) {
        // 1. Mengatur Pilihan Status (Radio Button)
        when (criteria.opnameStatus) {
            OpnameStatus.FOUND -> binding.radioGroupOpnameStatus.check(R.id.radioButtonStatusFound)
            OpnameStatus.MISSING -> binding.radioGroupOpnameStatus.check(R.id.radioButtonStatusMissing)
            OpnameStatus.NOT_SCANNED -> binding.radioGroupOpnameStatus.check(R.id.radioButtonStatusNotScanned)
            OpnameStatus.NEW_ITEM -> binding.radioGroupOpnameStatus.check(R.id.radioButtonStatusNew)
            null -> binding.radioGroupOpnameStatus.check(R.id.radioButtonStatusAll)
        }

        // 2. Mengisi Kolom Teks (Judul, Barcode, Lokasi, EPC)
        binding.editTextFilterTitle.setText(criteria.titleQuery)
        binding.editTextFilterItemCode.setText(criteria.itemCodeQuery)
        binding.editTextFilterLocation.setText(criteria.locationQuery)
        binding.editTextFilterEpc.setText(criteria.epcQuery)

        // 3. Mengatur Centang untuk Item Baru/Tak Terduga
        binding.checkboxFilterIsNewOrUnexpected.isChecked = criteria.isNewOrUnexpected ?: false
    }

    /**
     * Mengembalikan seluruh pilihan di layar ke kondisi awal (kosong/semua data).
     */
    private fun resetFilters() {
        populateUiWithCriteria(FilterCriteria())
    }

    /**
     * Mengumpulkan semua input dari pengguna, membungkusnya menjadi objek [FilterCriteria],
     * dan mengirimkannya kembali ke layar asal untuk diterapkan ke daftar buku.
     */
    private fun applyAndReturnFilters() {
        // Mengambil ID Radio Button yang dipilih untuk status
        val selectedStatusId = binding.radioGroupOpnameStatus.checkedRadioButtonId
        val selectedRadioButton = findViewById<RadioButton>(selectedStatusId)

        // Mengonversi pilihan tombol menjadi status database
        val opnameStatusFilter: OpnameStatus? = when (selectedRadioButton.id) {
            R.id.radioButtonStatusFound -> OpnameStatus.FOUND
            R.id.radioButtonStatusMissing -> OpnameStatus.MISSING
            R.id.radioButtonStatusNotScanned -> OpnameStatus.NOT_SCANNED
            R.id.radioButtonStatusNew -> OpnameStatus.NEW_ITEM
            else -> null // "Semua" dipilih
        }

        // Mengambil teks dari kolom input (menghapus spasi di awal/akhir)
        val titleQuery = binding.editTextFilterTitle.text.toString().trim().ifEmpty { null }
        val itemCodeQuery = binding.editTextFilterItemCode.text.toString().trim().ifEmpty { null }
        val locationQuery = binding.editTextFilterLocation.text.toString().trim().ifEmpty { null }
        val epcQuery = binding.editTextFilterEpc.text.toString().trim().ifEmpty { null }

        // Menentukan kriteria "Item Baru"
        val finalIsNewOrUnexpectedCriteria = if (binding.checkboxFilterIsNewOrUnexpected.isChecked) true else null

        // Membuat objek kriteria final
        val newFilterCriteria = FilterCriteria(
            opnameStatus = opnameStatusFilter,
            titleQuery = titleQuery,
            itemCodeQuery = itemCodeQuery,
            locationQuery = locationQuery,
            epcQuery = epcQuery,
            isNewOrUnexpected = finalIsNewOrUnexpectedCriteria
        )

        // Mengirimkan hasil kembali ke layar asal (Activity Result)
        val resultIntent = Intent()
        resultIntent.putExtra(EXTRA_RESULT_FILTER_CRITERIA, newFilterCriteria)
        setResult(Activity.RESULT_OK, resultIntent)
        finish() // Menutup layar ini
    }

    /**
     * Menangani aksi saat tombol navigasi di toolbar ditekan.
     */
    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            android.R.id.home -> {
                // Jika tombol kembali (tanda panah) ditekan, cukup tutup layar tanpa mengubah filter
                finish()
                return true
            }
        }
        return super.onOptionsItemSelected(item)
    }
}
