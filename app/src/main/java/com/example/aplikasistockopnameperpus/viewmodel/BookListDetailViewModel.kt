/**
 * @file BookListDetailViewModel.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief Menyediakan data dan menangani logika bisnis untuk layar "Daftar Detail Buku".
 *
 * @description
 * Anggap file ini sebagai "Otak dari Layar Daftar Detail Buku". ViewModel ini bertugas untuk
 * mengambil daftar buku dari `BookRepository` berdasarkan kriteria filter yang diberikan,
 * mengubah data mentah tersebut menjadi data yang siap ditampilkan (menggunakan `BookMasterDisplayWrapper`),
 * dan menyediakannya ke UI melalui `LiveData` atau `StateFlow`.
 *
 * Ia juga bertanggung jawab untuk memetakan status internal (seperti [PairingStatus] dan [OpnameStatus])
 * menjadi teks dan warna yang ramah pengguna.
 */
package com.example.aplikasistockopnameperpus.viewmodel // Sesuaikan package

import android.app.Application
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.lifecycle.*
import com.example.aplikasistockopnameperpus.MyApplication
import com.example.aplikasistockopnameperpus.R
import com.example.aplikasistockopnameperpus.data.database.BookMaster
import com.example.aplikasistockopnameperpus.data.database.OpnameStatus
import com.example.aplikasistockopnameperpus.data.database.PairingStatus
import com.example.aplikasistockopnameperpus.data.repository.BookRepository
import com.example.aplikasistockopnameperpus.model.FilterCriteria
import com.example.aplikasistockopnameperpus.util.Constants
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * ViewModel untuk `BookListDetailActivity`.
 *
 * @param bookRepository Repositori untuk mengakses data buku.
 * @param application Referensi ke Application untuk mengakses konteks global.
 */
class BookListDetailViewModel(private val bookRepository: BookRepository, application: Application) : AndroidViewModel(application) {

    /**
     * Merepresentasikan berbagai kemungkinan state dari UI layar Daftar Detail Buku.
     */
    sealed class UiState {
        /** State saat data sedang dimuat. */
        object Loading : UiState()

        /** State saat data berhasil dimuat. */
        data class Success(val books: List<BookMasterDisplayWrapper>) : UiState()

        /** State saat terjadi kesalahan saat memuat data. */
        data class Error(val message: String) : UiState()
    }

    private val _uiState = MutableLiveData<UiState>()
    val uiState: LiveData<UiState> = _uiState

    /**
     * Memuat daftar buku dari repositori berdasarkan kriteria filter yang diberikan.
     * Hasilnya akan dipetakan ke [BookMasterDisplayWrapper] dan diposting ke [uiState].
     *
     * @param filterCriteria Objek yang berisi semua kriteria filter yang akan diterapkan.
     */
    fun loadBooks(filterCriteria: FilterCriteria) {
        _uiState.value = UiState.Loading
        viewModelScope.launch {
            try {
                bookRepository.getBooksByFilterCriteria(filterCriteria)
                    .map { bookList ->
                        // Ubah setiap BookMaster menjadi BookMasterDisplayWrapper
                        bookList.map { book -> mapBookMasterToDisplayWrapper(book, getApplication()) }
                    }
                    .collect { displayWrappers ->
                        _uiState.postValue(UiState.Success(displayWrappers))
                    }
            } catch (e: Exception) {
                _uiState.postValue(UiState.Error("Gagal memuat buku: ${e.message}"))
            }
        }
    }

    /**
     * Fungsi mapper privat untuk mengubah objek data [BookMaster] mentah menjadi
     * [BookMasterDisplayWrapper] yang berisi data siap tampil seperti teks dan warna yang sudah diterjemahkan.
     *
     * @param book Objek [BookMaster] sumber.
     * @param context Konteks untuk mengakses string dan resource warna.
     * @return Objek [BookMasterDisplayWrapper] yang siap ditampilkan di UI.
     */
    private fun mapBookMasterToDisplayWrapper(book: BookMaster, context: Context): BookMasterDisplayWrapper {
        val displayPairingStatusText: String
        val displayPairingStatusColor: Int

        when (book.pairingStatus) {
            PairingStatus.NOT_PAIRED -> {
                displayPairingStatusText = context.getString(R.string.pairing_status_not_paired)
                displayPairingStatusColor = ContextCompat.getColor(context, R.color.pairing_status_not_paired_color)
            }
            PairingStatus.PAIRING_PENDING -> {
                displayPairingStatusText = context.getString(R.string.pairing_status_pending)
                displayPairingStatusColor = ContextCompat.getColor(context, R.color.pairing_status_pending_color)
            }
            PairingStatus.PAIRED_WRITE_PENDING -> {
                displayPairingStatusText = context.getString(R.string.pairing_status_paired_write_pending)
                displayPairingStatusColor = ContextCompat.getColor(context, R.color.pairing_status_pending_color)
            }
            PairingStatus.PAIRED_WRITE_SUCCESS -> {
                displayPairingStatusText = context.getString(R.string.pairing_status_paired_write_success)
                displayPairingStatusColor = ContextCompat.getColor(context, R.color.pairing_status_success_color)
            }
            PairingStatus.PAIRED_WRITE_FAILED -> {
                displayPairingStatusText = context.getString(R.string.pairing_status_paired_write_failed)
                displayPairingStatusColor = ContextCompat.getColor(context, R.color.pairing_status_failed_color)
            }
            PairingStatus.PAIRING_FAILED -> {
                displayPairingStatusText = context.getString(R.string.pairing_status_pairing_failed)
                displayPairingStatusColor = ContextCompat.getColor(context, R.color.pairing_status_failed_color)
            }
        }

        val displayOpnameStatusText: String
        val displayOpnameStatusColor: Int
        var displayLastSeenInfo: String? = null
        val dateFormat = SimpleDateFormat(Constants.DISPLAY_DATE_TIME_FORMAT, Locale.getDefault())

        when (book.opnameStatus) {
            OpnameStatus.NOT_SCANNED -> {
                displayOpnameStatusText = context.getString(R.string.opname_status_not_scanned_simplified)
                displayOpnameStatusColor = ContextCompat.getColor(context, R.color.opname_status_not_scanned_color)
            }
            OpnameStatus.FOUND -> {
                displayOpnameStatusText = context.getString(R.string.opname_status_found_simplified)
                displayOpnameStatusColor = ContextCompat.getColor(context, R.color.opname_status_found_correct_color)
                book.lastSeenTimestamp?.let {
                    var seenInfo = dateFormat.format(Date(it))
                    if (!book.actualScannedLocation.isNullOrBlank()) {
                        seenInfo += " ${context.getString(R.string.opname_last_seen_at_location_prefix_short, book.actualScannedLocation)}"
                    }
                    displayLastSeenInfo = seenInfo.trim()
                }
            }
            OpnameStatus.MISSING -> {
                displayOpnameStatusText = context.getString(R.string.opname_status_missing_simplified)
                displayOpnameStatusColor = ContextCompat.getColor(context, R.color.opname_status_missing_color)
            }
            OpnameStatus.NEW_ITEM -> {
                displayOpnameStatusText = context.getString(R.string.opname_status_new_item_simplified)
                displayOpnameStatusColor = ContextCompat.getColor(context, R.color.opname_status_new_item_color)
                book.lastSeenTimestamp?.let {
                    var seenInfo = context.getString(R.string.opname_detected_at_prefix, dateFormat.format(Date(it)))
                    if (!book.actualScannedLocation.isNullOrBlank()) {
                        seenInfo += " ${context.getString(R.string.opname_last_seen_at_location_prefix_short, book.actualScannedLocation)}"
                    }
                    displayLastSeenInfo = seenInfo.trim()
                }
            }
        }
        val displayExpectedLocation = book.locationName ?: context.getString(R.string.location_not_available)
        val isSelectableForMissing = book.opnameStatus == OpnameStatus.NOT_SCANNED && !book.isNewOrUnexpected

        return BookMasterDisplayWrapper(
            bookMaster = book,
            displayPairingStatusText = displayPairingStatusText,
            displayPairingStatusColor = displayPairingStatusColor,
            displayOpnameStatusText = displayOpnameStatusText,
            displayOpnameStatusColor = displayOpnameStatusColor,
            displayLastSeenInfo = displayLastSeenInfo,
            displayExpectedLocation = displayExpectedLocation,
            isSelectableForMissing = isSelectableForMissing
        )
    }
}

/**
 * Factory untuk membuat instance [BookListDetailViewModel].
 * Pola ini diperlukan saat ViewModel memiliki dependensi dalam konstruktornya.
 *
 * @param repository Repositori yang akan diinjeksikan ke ViewModel.
 * @param application Konteks Application yang akan diinjeksikan ke ViewModel.
 */
class BookListDetailViewModelFactory(
    private val repository: BookRepository,
    private val application: Application
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(BookListDetailViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return BookListDetailViewModel(repository, application) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
