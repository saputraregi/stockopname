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
 * Activity untuk menampilkan daftar buku secara detail berdasarkan kriteria filter yang diterima.
 *
 * Activity ini digunakan untuk menampilkan hasil dari pemilihan kategori statistik
 * di [StockOpnameActivity] (misalnya, saat pengguna menekan jumlah item 'Ditemukan' atau 'Hilang').
 *
 * @property binding Objek ViewBinding untuk layout `activity_book_list_detail`.
 * @property viewModel Instance dari [BookListDetailViewModel] yang bertanggung jawab atas logika UI.
 * @property bookListAdapter Adapter untuk menampilkan daftar buku di RecyclerView.
 */
class BookListDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityBookListDetailBinding
    private val viewModel: BookListDetailViewModel by viewModels {
        BookListDetailViewModelFactory(
            (application as MyApplication).bookRepository,
            application
        )
    }
    private lateinit var bookListAdapter: BookListAdapter

    companion object {
        /** Kunci untuk Intent extra yang berisi objek [FilterCriteria]. */
        const val EXTRA_FILTER_CRITERIA = "extra_filter_criteria"
        /** Kunci untuk Intent extra yang berisi judul untuk toolbar. */
        const val EXTRA_TITLE = "extra_title"
    }

    /**
     * Dipanggil saat activity pertama kali dibuat.
     *
     * Mengambil data dari intent, menginisialisasi UI (toolbar, RecyclerView),
     * mengamati ViewModel, dan memuat data buku berdasarkan filter yang diterima.
     * @param savedInstanceState State yang disimpan dari instance sebelumnya, jika ada.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityBookListDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val filterCriteria = intent.getParcelableExtra<FilterCriteria>(EXTRA_FILTER_CRITERIA)
        val title = intent.getStringExtra(EXTRA_TITLE) ?: getString(R.string.title_activity_book_list_detail_default)

        setupToolbar(title)
        setupRecyclerView()
        observeViewModel()

        if (filterCriteria != null) {
            viewModel.loadBooks(filterCriteria)
        } else {
            binding.textViewNoBooksDetail.text = getString(R.string.error_filter_not_provided)
            binding.textViewNoBooksDetail.visibility = View.VISIBLE
        }
    }

    /**
     * Mengatur toolbar untuk activity, termasuk judul dan tombol kembali (up button).
     * @param title Judul yang akan ditampilkan di toolbar.
     */
    private fun setupToolbar(title: String) {
        setSupportActionBar(binding.toolbarBookListDetail)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = title
    }

    /**
     * Menginisialisasi RecyclerView dan [BookListAdapter] yang akan digunakan untuk menampilkan daftar buku.
     */
    private fun setupRecyclerView() {
        bookListAdapter = BookListAdapter(
            onItemClick = { /* Tidak ada aksi klik spesifik di halaman ini */ },
            onItemLongClick = { true }
        )
        binding.recyclerViewBookDetailList.apply {
            adapter = bookListAdapter
            layoutManager = LinearLayoutManager(this@BookListDetailActivity)
        }
    }

    /**
     * Mengamati perubahan [BookListDetailViewModel.UiState] dari ViewModel.
     * Memperbarui UI (progress bar, daftar, teks status) berdasarkan state yang diterima.
     */
    private fun observeViewModel() {
        viewModel.uiState.observe(this, Observer { state ->
            when (state) {
                is BookListDetailViewModel.UiState.Loading -> {
                    binding.progressBarBookListDetail.visibility = View.VISIBLE
                    binding.recyclerViewBookDetailList.visibility = View.GONE
                    binding.textViewNoBooksDetail.visibility = View.GONE
                }
                is BookListDetailViewModel.UiState.Success -> {
                    binding.progressBarBookListDetail.visibility = View.GONE
                    if (state.books.isEmpty()) {
                        binding.textViewNoBooksDetail.text = getString(R.string.message_no_books_match_filter)
                        binding.textViewNoBooksDetail.visibility = View.VISIBLE
                        binding.recyclerViewBookDetailList.visibility = View.GONE
                    } else {
                        binding.textViewNoBooksDetail.visibility = View.GONE
                        binding.recyclerViewBookDetailList.visibility = View.VISIBLE
                        bookListAdapter.submitList(state.books)
                    }
                }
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
     * Menangani aksi ketika item pada menu di toolbar dipilih.
     * @param item Item menu yang dipilih.
     * @return `true` jika aksi telah ditangani, jika tidak panggil implementasi superclass.
     */
    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            onBackPressedDispatcher.onBackPressed()
            return true
        }
        return super.onOptionsItemSelected(item)
    }
}
