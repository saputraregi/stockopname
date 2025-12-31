/**
 * @file BookListDetailActivity.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief "Layar Daftar Buku Terfilter": Menampilkan daftar buku berdasarkan kriteria tertentu.
 *
 * @description
 * Activity ini bertugas sebagai wadah untuk menampilkan hasil pencarian atau penyaringan buku
 * secara massal. Layar ini bersifat dinamis, artinya judul dan isi daftarnya bergantung pada
 * instruksi yang dikirimkan oleh layar sebelumnya (seperti dari fitur Statistik atau Pencarian).
 *
 * Fitur utama:
 * 1. Menampilkan daftar buku menggunakan [BookListAdapter].
 * 2. Menangani status tampilan (Sedang Memuat, Data Kosong, atau Terjadi Kesalahan).
 * 3. Menerima kriteria penyaringan (Filter) melalui sistem "Intent" Android.
 * 4. Mendukung navigasi kembali ke layar sebelumnya.
 *
 * Seluruh data diambil dan diolah di latar belakang oleh [BookListDetailViewModel].
 */

package com.example.aplikasistockopnameperpus

import android.os.Bundle
import android.view.MenuItem
import android.view.View
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Observer
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.aplikasistockopnameperpus.adapter.BookListAdapter
import com.example.aplikasistockopnameperpus.databinding.ActivityBookListDetailBinding
import com.example.aplikasistockopnameperpus.model.FilterCriteria
import com.example.aplikasistockopnameperpus.viewmodel.BookListDetailViewModel
import com.example.aplikasistockopnameperpus.viewmodel.BookListDetailViewModelFactory

/**
 * Kelas UI untuk menampilkan daftar buku hasil penyaringan.
 */
class BookListDetailActivity : AppCompatActivity() {

    /** Objek untuk mengakses elemen tampilan di layar. */
    private lateinit var binding: ActivityBookListDetailBinding

    /** Pengelola logika (ViewModel) yang diatur menggunakan Factory. */
    private val viewModel: BookListDetailViewModel by viewModels {
        BookListDetailViewModelFactory(
            (application as MyApplication).bookRepository,
            application
        )
    }

    /** Alat bantu untuk menempelkan daftar buku ke dalam daftar di layar (RecyclerView). */
    private lateinit var bookListAdapter: BookListAdapter

    companion object {
        /** Kunci identitas untuk menerima kriteria filter dari layar lain. */
        const val EXTRA_FILTER_CRITERIA = "extra_filter_criteria"
        /** Kunci identitas untuk menerima judul layar yang diinginkan. */
        const val EXTRA_TITLE = "extra_title"
    }

    /**
     * Dipanggil saat layar pertama kali dibuat.
     * Mengambil instruksi filter, menyiapkan toolbar, dan memuat data.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityBookListDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Mengambil data instruksi dari layar sebelumnya
        val filterCriteria = intent.getParcelableExtra<FilterCriteria>(EXTRA_FILTER_CRITERIA)
        val title = intent.getStringExtra(EXTRA_TITLE) ?: getString(R.string.title_activity_book_list_detail_default)

        setupToolbar(title) // Atur judul layar
        setupRecyclerView() // Siapkan wadah daftar
        observeViewModel()  // Mulai pantau perubahan data

        // Mulai memuat buku jika instruksi filternya tersedia
        if (filterCriteria != null) {
            viewModel.loadBooks(filterCriteria)
        } else {
            // Jika tidak ada instruksi, tampilkan pesan peringatan
            binding.textViewNoBooksDetail.text = getString(R.string.error_filter_not_provided)
            binding.textViewNoBooksDetail.visibility = View.VISIBLE
        }
    }

    /**
     * Menyiapkan bagian atas layar (Toolbar) termasuk tombol kembali.
     * @param title Judul yang ingin ditampilkan (misal: "Daftar Buku Hilang").
     */
    private fun setupToolbar(title: String) {
        setSupportActionBar(binding.toolbarBookListDetail)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = title
    }

    /**
     * Menyiapkan daftar di layar agar bisa diisi dengan data buku.
     */
    private fun setupRecyclerView() {
        bookListAdapter = BookListAdapter(
            onItemClick = { bookWrapper ->
                // Bisa diisi aksi jika salah satu baris buku diklik
            },
            onItemLongClick = { /* Aksi klik tahan jika perlu */ true }
        )
        binding.recyclerViewBookDetailList.apply {
            adapter = bookListAdapter
            layoutManager = LinearLayoutManager(this@BookListDetailActivity)
        }
    }

    /**
     * Menghubungkan layar dengan aliran data dari ViewModel.
     * Secara otomatis memperbarui tampilan saat data selesai dimuat dari database.
     */
    private fun observeViewModel() {
        viewModel.uiState.observe(this, Observer { state ->
            when (state) {
                // Kondisi 1: Sistem sedang mengambil data (tampilkan loading)
                is BookListDetailViewModel.UiState.Loading -> {
                    binding.progressBarBookListDetail.visibility = View.VISIBLE
                    binding.recyclerViewBookDetailList.visibility = View.GONE
                    binding.textViewNoBooksDetail.visibility = View.GONE
                }

                // Kondisi 2: Data berhasil diambil
                is BookListDetailViewModel.UiState.Success -> {
                    binding.progressBarBookListDetail.visibility = View.GONE
                    if (state.books.isEmpty()) {
                        // Jika ternyata tidak ada buku yang cocok dengan filter
                        binding.textViewNoBooksDetail.text = getString(R.string.message_no_books_match_filter)
                        binding.textViewNoBooksDetail.visibility = View.VISIBLE
                        binding.recyclerViewBookDetailList.visibility = View.GONE
                    } else {
                        // Jika ada buku, tampilkan daftar tersebut
                        binding.textViewNoBooksDetail.visibility = View.GONE
                        binding.recyclerViewBookDetailList.visibility = View.VISIBLE
                        bookListAdapter.submitList(state.books)
                    }
                }

                // Kondisi 3: Terjadi kegagalan sistem (tampilkan pesan error)
                is BookListDetailViewModel.UiState.Error -> {
                    binding.progressBarBookListDetail.visibility = View.GONE
                    binding.recyclerViewBookDetailList.visibility = View.GONE
                    binding.textViewNoBooksDetail.text = state.message
                    binding.textViewNoBooksDetail.visibility = View.VISIBLE
                }
            }
        })
    }

    /**
     * Menangani aksi saat tombol "Kembali" di bagian atas layar ditekan.
     */
    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            onBackPressedDispatcher.onBackPressed()
            return true
        }
        return super.onOptionsItemSelected(item)
    }
}
