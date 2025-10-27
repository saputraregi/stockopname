package com.example.aplikasistockopnameperpus.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.aplikasistockopnameperpus.data.database.BookMaster
import com.example.aplikasistockopnameperpus.data.repository.BookRepository
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

/** Sealed class untuk merepresentasikan state UI di [SelectTagDialogFragment]. */
sealed class SelectTagUiState {
    /** State saat sedang memuat data. */
    object Loading : SelectTagUiState()
    /** State saat data berhasil dimuat. */
    data class Success(val books: List<BookMaster>) : SelectTagUiState()
    /** State saat terjadi error. */
    data class Error(val message: String) : SelectTagUiState()
    /** State saat tidak ada data yang cocok dengan kriteria. */
    object Empty : SelectTagUiState()
}

/**
 * ViewModel untuk [SelectTagDialogFragment].
 *
 * Mengelola logika untuk mencari dan menampilkan daftar buku yang dapat dipilih.
 * @property bookRepository Repository untuk akses data.
 */
@OptIn(FlowPreview::class)
class SelectTagViewModel(private val bookRepository: BookRepository) : ViewModel() {

    private val _uiState = MutableStateFlow<SelectTagUiState>(SelectTagUiState.Empty)
    val uiState: StateFlow<SelectTagUiState> = _uiState.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    init {
        viewModelScope.launch {
            _searchQuery
                .debounce(300) // Memberi jeda sebelum memproses query
                .distinctUntilChanged()
                .collectLatest { query ->
                    loadBooks(query)
                }
        }
    }

    /** Mengatur query pencarian baru. */
    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    /** Memuat buku berdasarkan query pencarian. */
    private fun loadBooks(query: String) {
        viewModelScope.launch {
            _uiState.value = SelectTagUiState.Loading
            try {
                // Ambil hanya buku yang sudah memiliki EPC
                val allTaggedBooks = bookRepository.getAllBookMastersList().filter { !it.rfidTagHex.isNullOrBlank() }

                if (query.isBlank()) {
                    _uiState.value = if (allTaggedBooks.isNotEmpty()) SelectTagUiState.Success(allTaggedBooks) else SelectTagUiState.Empty
                } else {
                    val filteredBooks = allTaggedBooks.filter {
                        it.title.contains(query, ignoreCase = true) ||
                        it.itemCode.contains(query, ignoreCase = true) ||
                        (it.rfidTagHex?.contains(query, ignoreCase = true) == true)
                    }
                    _uiState.value = if (filteredBooks.isNotEmpty()) SelectTagUiState.Success(filteredBooks) else SelectTagUiState.Empty
                }
            } catch (e: Exception) {
                _uiState.value = SelectTagUiState.Error("Gagal memuat daftar buku: ${e.message}")
            }
        }
    }

    /** Memuat daftar buku awal saat dialog dibuka. */
    fun initialLoad() {
        loadBooks("")
    }
}

/** Factory untuk membuat instance [SelectTagViewModel]. */
class SelectTagViewModelFactory(private val bookRepository: BookRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(SelectTagViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return SelectTagViewModel(bookRepository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
