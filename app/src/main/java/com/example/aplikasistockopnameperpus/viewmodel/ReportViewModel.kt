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

/** Enum untuk menentukan urutan pengurutan laporan. */
enum class ReportSortOrder {
    DATE_DESC, // Terbaru dulu
    DATE_ASC,  // Terlama dulu
    NAME_ASC,  // Berdasarkan Nama A-Z
    NAME_DESC  // Berdasarkan Nama Z-A
}

/** Kelas data untuk menyimpan kriteria filter laporan. */
data class ReportFilterCriteria(
    val startDate: Date? = null,
    val endDate: Date? = null,
    val nameQuery: String? = null
)

/**
 * ViewModel untuk [ReportActivity].
 * Mengelola logika untuk menampilkan, memfilter, dan mengurutkan daftar laporan stock opname.
 */
class ReportViewModel(application: Application) : AndroidViewModel(application) {

    private val bookRepository: BookRepository

    private val _currentSortOrder = MutableStateFlow(ReportSortOrder.DATE_DESC)
    val currentSortOrder: StateFlow<ReportSortOrder> = _currentSortOrder.asStateFlow()

    private val _currentFilterCriteria = MutableStateFlow<ReportFilterCriteria?>(null)
    val currentFilterCriteria: StateFlow<ReportFilterCriteria?> = _currentFilterCriteria.asStateFlow()

    /** [LiveData] yang berisi daftar laporan yang telah difilter dan diurutkan. */
    val allStockOpnameReports: LiveData<List<StockOpnameReport>>

    init {
        val appDb = AppDatabase.getDatabase(application)
        bookRepository = BookRepository(appDb.bookMasterDao(), appDb.stockOpnameReportDao(), appDb.stockOpnameItemDao())

        allStockOpnameReports = combine(_currentSortOrder, _currentFilterCriteria) { sortOrder, filterCriteria ->
            Pair(sortOrder, filterCriteria)
        }.flatMapLatest { (sortOrder, filterCriteria) ->
            bookRepository.getFilteredAndSortedStockOpnameReportsFlow(filterCriteria, sortOrder)
        }.catch { exception ->
            Log.e("ReportViewModel", "Error getting sorted/filtered reports", exception)
            emit(emptyList())
        }.asLiveData()
    }

    /** Menerapkan urutan baru. */
    fun applySortOrder(sortOrder: ReportSortOrder) {
        _currentSortOrder.value = sortOrder
    }

    /** Menerapkan kriteria filter baru. */
    fun applyFilterCriteria(filterCriteria: ReportFilterCriteria?) {
        _currentFilterCriteria.value = filterCriteria
    }

    /** Menghapus semua filter dan mengembalikan urutan ke default. */
    fun clearFiltersAndSort() {
        _currentFilterCriteria.value = null
        _currentSortOrder.value = ReportSortOrder.DATE_DESC
    }
}
