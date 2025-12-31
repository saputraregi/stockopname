/**
 * @file ReportViewModel.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief "Manajer Riwayat Laporan": Mengelola daftar sesi stock opname yang tersimpan.
 *
 * @description
 * ViewModel ini adalah pusat kendali untuk layar "Report" (Daftar Laporan).
 * Tugas utamanya adalah mengambil daftar seluruh hasil sesi stock opname dari database
 * dan menyediakannya ke layar dalam urutan yang diinginkan pengguna.
 *
 * Fitur utama:
 * 1. Menampilkan daftar laporan secara real-time.
 * 2. Mengurutkan laporan (berdasarkan tanggal terbaru, terlama, atau nama A-Z).
 * 3. Menyaring laporan berdasarkan rentang tanggal tertentu atau kata kunci nama sesi.
 *
 * ViewModel ini menggunakan teknologi "Flow" yang digabungkan (combine), sehingga jika
 * pengguna mengubah urutan atau filter, daftar di layar akan langsung diperbarui secara otomatis.
 */

package com.example.aplikasistockopnameperpus.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.asLiveData
import com.example.aplikasistockopnameperpus.data.database.AppDatabase
import com.example.aplikasistockopnameperpus.data.database.StockOpnameReport
import com.example.aplikasistockopnameperpus.data.repository.BookRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import java.util.Date

/**
 * Pilihan urutan tampilan untuk daftar laporan.
 */
enum class ReportSortOrder {
    /** Menampilkan laporan dari yang paling baru selesai. */
    DATE_DESC,
    /** Menampilkan laporan dari yang paling lama. */
    DATE_ASC,
    /** Mengurutkan nama sesi berdasarkan abjad A ke Z. */
    NAME_ASC,
    /** Mengurutkan nama sesi berdasarkan abjad Z ke A. */
    NAME_DESC
}

/**
 * Kriteria untuk membatasi laporan apa saja yang ingin ditampilkan di layar.
 *
 * @property startDate Batas awal tanggal laporan.
 * @property endDate Batas akhir tanggal laporan.
 * @property nameQuery Kata kunci nama sesi yang dicari.
 */
data class ReportFilterCriteria(
    val startDate: Date? = null,
    val endDate: Date? = null,
    val nameQuery: String? = null
)

/**
 * Kelas pengelola logika untuk layar daftar laporan stock opname.
 */
class ReportViewModel(application: Application) : AndroidViewModel(application) {

    /** Akses ke gudang data untuk mengambil data laporan. */
    private val bookRepository: BookRepository

    /** Penyimpan status urutan yang sedang dipilih pengguna (Default: Terbaru). */
    private val _currentSortOrder = MutableStateFlow(ReportSortOrder.DATE_DESC)
    val currentSortOrder: StateFlow<ReportSortOrder> = _currentSortOrder.asStateFlow()

    /** Penyimpan kriteria penyaringan (filter) yang sedang aktif. */
    private val _currentFilterCriteria = MutableStateFlow<ReportFilterCriteria?>(null)
    val currentFilterCriteria: StateFlow<ReportFilterCriteria?> = _currentFilterCriteria.asStateFlow()

    /**
     * Jendela data laporan yang dipantau oleh layar.
     * Otomatis berubah isinya jika filter atau urutan diubah.
     */
    val allStockOpnameReports: LiveData<List<StockOpnameReport>>

    /**
     * Inisialisasi: Menghubungkan database dan mengatur alur pengambilan data otomatis.
     */
    init {
        // Menghubungkan ke tabel-tabel database yang diperlukan
        val bookMasterDao = AppDatabase.getDatabase(application).bookMasterDao()
        val stockOpnameReportDao = AppDatabase.getDatabase(application).stockOpnameReportDao()
        val stockOpnameItemDao = AppDatabase.getDatabase(application).stockOpnameItemDao()

        // Menyiapkan Repository (Gudang Data)
        bookRepository = BookRepository(bookMasterDao, stockOpnameReportDao, stockOpnameItemDao)

        /**
         * Logika Penggabungan Otomatis:
         * Menggabungkan urutan (Sort) dan saringan (Filter). Setiap kali salah satu berubah,
         * sistem akan memanggil database untuk mengambil data yang sesuai secara asinkron.
         */
        allStockOpnameReports = combine(
            _currentSortOrder,
            _currentFilterCriteria
        ) { sortOrder, filterCriteria ->
            Pair(sortOrder, filterCriteria)
        }.flatMapLatest { (sortOrder, filterCriteria) ->
            Log.d("ReportViewModel", "Memuat laporan. Urutan: $sortOrder, Filter: $filterCriteria")
            // Meminta daftar laporan ke gudang data berdasarkan pilihan pengguna
            bookRepository.getFilteredAndSortedStockOpnameReportsFlow(filterCriteria, sortOrder)
        }.catch { exception ->
            Log.e("ReportViewModel", "Gagal memuat daftar laporan", exception)
            emit(emptyList()) // Jika error, tampilkan daftar kosong agar aplikasi tidak crash
        }.asLiveData() // Mengubah aliran data menjadi format yang dimengerti layar (LiveData)
    }

    /**
     * Mengubah urutan tampilan laporan di layar.
     * @param sortOrder Pilihan urutan baru (misal: Nama A-Z).
     */
    fun applySortOrder(sortOrder: ReportSortOrder) {
        _currentSortOrder.value = sortOrder
    }

    /**
     * Menerapkan saringan (filter) data laporan.
     * @param filterCriteria Kriteria baru, kirim 'null' untuk membatalkan filter.
     */
    fun applyFilterCriteria(filterCriteria: ReportFilterCriteria?) {
        _currentFilterCriteria.value = filterCriteria
    }

    /**
     * Mengembalikan tampilan ke kondisi awal (Tanpa filter dan Urutan Terbaru).
     */
    fun clearFiltersAndSort() {
        _currentFilterCriteria.value = null
        _currentSortOrder.value = ReportSortOrder.DATE_DESC
    }
}
