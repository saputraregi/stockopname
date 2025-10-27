package com.example.aplikasistockopnameperpus.viewmodel // Sesuaikan package

import android.app.Application
import androidx.lifecycle.*
import com.example.aplikasistockopnameperpus.data.database.BookMaster
import com.example.aplikasistockopnameperpus.data.repository.BookRepository
import com.example.aplikasistockopnameperpus.model.FilterCriteria
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.example.aplikasistockopnameperpus.data.database.OpnameStatus
import com.example.aplikasistockopnameperpus.data.database.PairingStatus
import android.content.Context
import androidx.core.content.ContextCompat
import com.example.aplikasistockopnameperpus.MyApplication
import com.example.aplikasistockopnameperpus.R
import com.example.aplikasistockopnameperpus.util.Constants


/**
 * ViewModel untuk [BookListDetailActivity].
 *
 * Bertanggung jawab untuk memuat daftar buku berdasarkan kriteria filter tertentu,
 * mengubahnya menjadi data yang siap ditampilkan (DisplayWrapper), dan mengelola
 * state UI (Loading, Success, Error) untuk ditampilkan di layar detail.
 *
 * @property bookRepository Repositori untuk mengakses data buku.
 * @param application Instance dari [Application] yang diperlukan oleh [AndroidViewModel].
 */
class BookListDetailViewModel(private val bookRepository: BookRepository, application: Application) : AndroidViewModel(application) {

    private val myApplicationInstance: MyApplication = getApplication() // getApplication() adalah dari AndroidViewModel

    /**
     * Kelas tersegel yang merepresentasikan semua kemungkinan state untuk UI.
     * Ini memastikan UI hanya bisa berada dalam salah satu state yang terdefinisi dengan jelas.
     */
    sealed class UiState {
        /** State saat data sedang dimuat dari repository. */
        object Loading : UiState()
        /** State saat data berhasil dimuat dan siap ditampilkan. */
        data class Success(val books: List<BookMasterDisplayWrapper>) : UiState()
        /** State saat terjadi kesalahan selama proses pemuatan data. */
        data class Error(val message: String) : UiState()
    }

    /** [LiveData] privat yang menyimpan state UI saat ini. Hanya bisa diubah dari dalam ViewModel. */
    private val _uiState = MutableLiveData<UiState>()
    /** [LiveData] publik yang diekspos ke UI untuk diobservasi. Bersifat read-only. */
    val uiState: LiveData<UiState> = _uiState

    /**
     * Memulai proses pemuatan buku dari repository berdasarkan kriteria filter yang diberikan.
     * Fungsi ini akan memperbarui [uiState] secara berurutan: Loading -> Success atau Error.
     *
     * @param filterCriteria Kriteria yang digunakan untuk memfilter buku yang akan ditampilkan.
     */
    fun loadBooks(filterCriteria: FilterCriteria) {
        _uiState.value = UiState.Loading
        viewModelScope.launch {
            try {
                bookRepository.getBooksByFilterCriteria(filterCriteria)
                    .map { bookList ->
                        // Gunakan application context yang sudah ada dari AndroidViewModel
                        bookList.map { book -> mapBookMasterToDisplayWrapper(book, getApplication<Application>().applicationContext) }
                    }
                    .collect { displayWrappers ->
                        _uiState.postValue(UiState.Success(displayWrappers))
                    }
            } catch (e: Exception) {
                _uiState.postValue(UiState.Error("Error loading books: ${e.message}"))
            }
        }
    }

    // Fungsi mapper, bisa dipindahkan ke kelas utilitas jika digunakan di banyak tempat
    /**
     * Mengubah objek [BookMaster] mentah dari database menjadi [BookMasterDisplayWrapper]
     * yang berisi data yang sudah diformat dan siap untuk ditampilkan di UI.
     *
     * @param book Objek [BookMaster] yang akan diubah.
     * @param context Konteks aplikasi untuk mengakses resource seperti string dan warna.
     * @return Objek [BookMasterDisplayWrapper] yang siap ditampilkan.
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
                if (book.lastSeenTimestamp != null) {
                    var seenInfo = dateFormat.format(Date(book.lastSeenTimestamp!!))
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
                if (book.lastSeenTimestamp != null) {
                    var seenInfo = context.getString(R.string.opname_detected_at_prefix, dateFormat.format(Date(book.lastSeenTimestamp!!)))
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
 *
 * Diperlukan karena [BookListDetailViewModel] memiliki dependensi ([BookRepository] dan [Application])
 * yang perlu di-supply secara manual saat ViewModel dibuat.
 *
 * @property repository Instance [BookRepository] yang akan diinjeksikan ke ViewModel.
 * @property application Instance [Application] yang akan diinjeksikan ke ViewModel.
 */
class BookListDetailViewModelFactory(
    private val repository: BookRepository,
    private val application: Application // Terima Application di sini
) : ViewModelProvider.Factory { // Atau ViewModelProvider.AndroidViewModelFactory jika hanya Application
    /**
     * Membuat instance baru dari ViewModel yang diminta.
     *
     * @param modelClass Kelas dari ViewModel yang akan dibuat.
     * @return Instance baru dari ViewModel T.
     * @throws IllegalArgumentException jika modelClass tidak diketahui.
     */
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(BookListDetailViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            // Sekarang kirim 'application' yang diterima factory
            return BookListDetailViewModel(repository, application) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
