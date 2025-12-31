/**
 * @file SelectTagViewModel.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief "Pencari Buku Terpilih": Mengelola daftar pilihan buku yang sudah memiliki identitas RFID.
 *
 * @description
 * ViewModel ini bertugas melayani layar atau dialog "Pilih Tag". Fungsinya adalah untuk
 * menampilkan daftar seluruh buku yang sudah pernah ditandai (tagging) dan memungkinkan
 * pengguna untuk mencari buku tertentu melalui kolom pencarian.
 *
 * Alur kerjanya meliputi:
 * 1. Mengambil daftar buku dari database yang hanya memiliki data RFID.
 * 2. Menyediakan fitur pencarian otomatis yang responsif (menunggu user selesai mengetik).
 * 3. Mengelola berbagai kondisi layar (sedang memuat, data kosong, atau terjadi kesalahan).
 *
 * Fitur pencarian mencakup pencarian berdasarkan Judul, Kode Item (Barcode), maupun Kode EPC RFID.
 */

package com.example.aplikasistockopnameperpus.viewmodel

import androidx.lifecycle.*
import com.example.aplikasistockopnameperpus.data.database.BookMaster
import com.example.aplikasistockopnameperpus.data.repository.BookRepository
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

/**
 * Kumpulan status (State) yang menggambarkan kondisi tampilan daftar pilihan buku.
 */
sealed class SelectTagUiState {
    /** Sedang memproses data dari database. */
    object Loading : SelectTagUiState()
    /** Berhasil mendapatkan daftar buku sesuai kriteria. */
    data class Success(val books: List<BookMaster>) : SelectTagUiState()
    /** Terjadi kegagalan sistem saat mengambil data. */
    data class Error(val message: String) : SelectTagUiState()
    /** Kondisi saat tidak ada buku yang cocok dengan pencarian atau database kosong. */
    object Empty : SelectTagUiState()
}

/**
 * Kelas pengelola logika untuk memilih buku yang sudah terpasang tag RFID.
 */
@OptIn(FlowPreview::class)
class SelectTagViewModel(private val bookRepository: BookRepository) : ViewModel() {

    /** Aliran status layar yang dipantau oleh tampilan (UI). */
    private val _uiState = MutableStateFlow<SelectTagUiState>(SelectTagUiState.Empty)
    val uiState: StateFlow<SelectTagUiState> = _uiState.asStateFlow()

    /** Aliran teks pencarian yang dimasukkan pengguna. */
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    /**
     * Inisialisasi: Mengatur agar pencarian tidak dijalankan terlalu sering saat mengetik.
     */
    init {
        viewModelScope.launch {
            _searchQuery
                .debounce(300) // Menunggu 0.3 detik setelah berhenti mengetik baru mencari (efisiensi)
                .distinctUntilChanged() // Hanya cari jika teks benar-benar berubah
                .collectLatest { query ->
                    loadBooks(query)
                }
        }
    }

    /**
     * Memperbarui kata kunci pencarian berdasarkan input pengguna di layar.
     */
    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    /**
     * Proses internal untuk mengambil data buku dari database dan menyaringnya.
     *
     * @param query Teks yang dicari oleh pengguna (judul, barcode, atau EPC).
     */
    private fun loadBooks(query: String) {
        viewModelScope.launch {
            _uiState.value = SelectTagUiState.Loading
            try {
                // Ambil semua buku dan saring hanya buku yang SUDAH memiliki identitas RFID
                val allTaggedBooks = bookRepository.getAllBookMastersList().filter { !it.rfidTagHex.isNullOrBlank() }

                if (query.isBlank()) {
                    // Jika kolom pencarian kosong, tampilkan semua buku yang sudah ditag
                    if (allTaggedBooks.isNotEmpty()) {
                        _uiState.value = SelectTagUiState.Success(allTaggedBooks)
                    } else {
                        _uiState.value = SelectTagUiState.Empty
                    }
                } else {
                    // Saring buku berdasarkan Judul, Kode Item, atau Kode RFID (EPC)
                    val filteredBooks = allTaggedBooks.filter { book ->
                        book.title.contains(query, ignoreCase = true) ||
                                book.itemCode.contains(query, ignoreCase = true) ||
                                (book.rfidTagHex?.contains(query, ignoreCase = true) == true)
                    }

                    if (filteredBooks.isNotEmpty()) {
                        _uiState.value = SelectTagUiState.Success(filteredBooks)
                    } else {
                        _uiState.value = SelectTagUiState.Empty
                    }
                }
            } catch (e: Exception) {
                _uiState.value = SelectTagUiState.Error("Gagal memuat daftar buku: ${e.message}")
            }
        }
    }

    /**
     * Memuat data untuk pertama kali saat layar dibuka (tanpa filter pencarian).
     */
    fun initialLoad() {
        loadBooks("")
    }
}

/**
 * Pabrik (Factory) untuk merakit SelectTagViewModel agar memiliki akses ke BookRepository.
 */
class SelectTagViewModelFactory(private val bookRepository: BookRepository) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(SelectTagViewModel::class.java)) {
            return SelectTagViewModel(bookRepository) as T
        }
        throw IllegalArgumentException("Kelas ViewModel tidak dikenali")
    }
}