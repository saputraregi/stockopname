/**
 * @file SelectTagDialogFragment.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief Menampilkan dialog untuk mencari dan memilih buku dari database.
 *
 * @description
 * Anggap file ini sebagai "Jendela Pemilihan Buku". Ini adalah sebuah DialogFragment
 * yang berfungsi untuk menampilkan sebuah jendela pop-up di mana petugas dapat mencari
 * dan memilih satu buku dari daftar buku yang ada di database.
 *
 * Fitur ini sangat berguna dalam skenario seperti "Pair & Write Tag", di mana petugas
 * perlu memilih buku mana yang akan dihubungkan dengan tag RFID yang baru dipindai.
 * Dialog ini dilengkapi dengan fitur pencarian real-time dan akan mengembalikan
 * EPC dari buku yang dipilih ke pemanggilnya.
 */
package com.example.aplikasistockopnameperpus.fragment // atau package yang sesuai

import android.app.Dialog
import android.content.Context
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.widget.addTextChangedListener
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.aplikasistockopnameperpus.MyApplication
import com.example.aplikasistockopnameperpus.R // Pastikan R diimpor jika menggunakan resource string
import com.example.aplikasistockopnameperpus.adapter.SelectableBookAdapter
import com.example.aplikasistockopnameperpus.databinding.DialogSelectRfidTagBinding
import com.example.aplikasistockopnameperpus.viewmodel.SelectTagUiState
import com.example.aplikasistockopnameperpus.viewmodel.SelectTagViewModel
import com.example.aplikasistockopnameperpus.viewmodel.SelectTagViewModelFactory
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

/**
 * Sebuah DialogFragment yang menampilkan daftar buku yang dapat dicari dan dipilih.
 * Digunakan untuk memungkinkan pengguna memilih sebuah buku yang sudah memiliki tag RFID
 * dari database.
 */
class SelectTagDialogFragment : DialogFragment() {

    private var _binding: DialogSelectRfidTagBinding? = null
    private val binding get() = _binding!!

    // Menginisialisasi ViewModel menggunakan factory untuk meneruskan BookRepository.
    private val viewModel: SelectTagViewModel by viewModels {
        SelectTagViewModelFactory(
            (requireActivity().application as MyApplication).bookRepository
        )
    }
    private lateinit var selectableBookAdapter: SelectableBookAdapter

    /**
     * Interface untuk mengirimkan kembali hasil EPC yang dipilih ke Activity atau Fragment pemanggil.
     */
    interface OnTagSelectedListener {
        fun onTagSelected(selectedEpc: String)
    }

    var listener: OnTagSelectedListener? = null

    companion object {
        const val TAG = "SelectTagDialogFragment"

        /**
         * Factory method untuk membuat instance baru dari dialog ini.
         */
        fun newInstance(): SelectTagDialogFragment {
            return SelectTagDialogFragment()
        }
        private val LOG_TAG_LIFECYCLE = "${TAG}_Lifecycle"
    }

    /**
     * Dipanggil saat Fragment di-attach ke Context.
     * Mengatur listener untuk callback, baik dari Activity maupun parent Fragment.
     */
    override fun onAttach(context: Context) {
        super.onAttach(context)
        Log.d(LOG_TAG_LIFECYCLE, "onAttach called")
        // Mencoba mendapatkan listener dari Activity atau parent Fragment
        if (context is OnTagSelectedListener) {
            listener = context
        } else if (parentFragment is OnTagSelectedListener) {
            listener = parentFragment as OnTagSelectedListener
        }
    }

    /**
     * Membuat dialog itu sendiri.
     * Di sini kita mengatur judul, view kustom, dan tombol negatif.
     */
    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        Log.d(LOG_TAG_LIFECYCLE, "onCreateDialog called")
        _binding = DialogSelectRfidTagBinding.inflate(LayoutInflater.from(requireContext()))

        // Memuat data awal hanya jika dialog baru dibuat, bukan saat re-creation (misal: rotasi layar).
        if (savedInstanceState == null) {
            viewModel.initialLoad()
            Log.d(TAG, "Initial data load requested.")
        }

        return MaterialAlertDialogBuilder(requireContext())
            .setTitle(getString(R.string.title_select_rfid_tag_dialog))
            .setView(binding.root) // Menggunakan view yang sudah di-inflate.
            .setNegativeButton(getString(R.string.action_cancel)) { _, _ ->
                Log.d(TAG, "Cancel button clicked.")
                this.dismiss()
            }
            .create()
    }

    /**
     * Membuat dan mengembalikan view untuk fragment.
     * Karena view sudah di-inflate di onCreateDialog(), fungsi ini hanya mengembalikan root dari binding.
     */
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        Log.d(LOG_TAG_LIFECYCLE, "onCreateView called")
        // Penjagaan jika _binding null, meskipun seharusnya tidak terjadi dalam alur normal.
        if (_binding == null) {
            Log.d(TAG, "Inflating binding in onCreateView as it was null.")
            _binding = DialogSelectRfidTagBinding.inflate(inflater, container, false)
        }
        return binding.root
    }

    /**
     * Dipanggil setelah view berhasil dibuat. Ini adalah tempat yang tepat untuk
     * menginisialisasi UI seperti RecyclerView, listener, dan observer.
     */
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        Log.d(LOG_TAG_LIFECYCLE, "onViewCreated called")

        setupRecyclerView()
        setupSearch()
        observeViewModelState()
    }

    /**
     * Menginisialisasi RecyclerView dan adapter-nya.
     * Adapter akan menangani aksi klik pada item buku.
     */
    private fun setupRecyclerView() {
        if (_binding == null) {
            Log.e(TAG, "setupRecyclerView called when _binding is null.")
            return
        }
        Log.d(TAG, "setupRecyclerView called")
        selectableBookAdapter = SelectableBookAdapter { selectedBook ->
            selectedBook.rfidTagHex?.let { epc ->
                if (epc.isNotBlank()) {
                    Log.i(TAG, "Book selected: ${selectedBook.title}, EPC: $epc")
                    listener?.onTagSelected(epc) // Kirim EPC kembali ke pemanggil
                    dismiss() // Tutup dialog
                } else {
                    Log.w(TAG, "Selected book '${selectedBook.title}' has blank EPC, selection ignored.")
                }
            } ?: run {
                Log.w(TAG, "Selected book '${selectedBook.title}' has null EPC, selection ignored.")
            }
        }
        binding.recyclerViewSelectableBooks.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = selectableBookAdapter
            setHasFixedSize(true)
        }
    }

    /**
     * Mengatur listener pada EditText untuk fitur pencarian.
     * Setiap kali teks berubah, query akan dikirim ke ViewModel.
     */
    private fun setupSearch() {
        if (_binding == null) {
            Log.e(TAG, "setupSearch called when _binding is null.")
            return
        }
        Log.d(TAG, "setupSearch called")
        binding.editTextSearchBookQuery.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val query = s.toString()
                Log.d(TAG, "Search query changed: $query")
                viewModel.setSearchQuery(query)
            }
            override fun afterTextChanged(s: Editable?) {}
        })
    }

    /**
     * Mengobservasi [SelectTagViewModel.uiState] untuk memperbarui UI
     * sesuai dengan state saat ini (Loading, Success, Empty, Error).
     */
    private fun observeViewModelState() {
        Log.d(TAG, "observeViewModelState called")
        // Menggunakan lifecycleScope untuk meluncurkan coroutine yang terikat pada lifecycle view.
        viewLifecycleOwner.lifecycleScope.launch {
            // repeatOnLifecycle memastikan koleksi data hanya terjadi saat fragment minimal dalam state STARTED.
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    Log.d(TAG, "New UI State received: ${state::class.java.simpleName}")
                    _binding?.let { currentBinding ->
                        when (state) {
                            is SelectTagUiState.Loading -> {
                                currentBinding.progressBarLoadingBooks.visibility = View.VISIBLE
                                currentBinding.recyclerViewSelectableBooks.visibility = View.GONE
                                currentBinding.textViewNoBooksFound.visibility = View.GONE
                            }
                            is SelectTagUiState.Success -> {
                                currentBinding.progressBarLoadingBooks.visibility = View.GONE
                                currentBinding.recyclerViewSelectableBooks.visibility = View.VISIBLE
                                currentBinding.textViewNoBooksFound.visibility = View.GONE
                                selectableBookAdapter.submitList(state.books)
                                Log.d(TAG, "Success state: Displaying ${state.books.size} books.")
                            }
                            is SelectTagUiState.Error -> {
                                currentBinding.progressBarLoadingBooks.visibility = View.GONE
                                currentBinding.recyclerViewSelectableBooks.visibility = View.GONE
                                currentBinding.textViewNoBooksFound.visibility = View.VISIBLE
                                currentBinding.textViewNoBooksFound.text = getString(R.string.error_loading_books_message, state.message)
                                Log.e(TAG, "Error state: ${state.message}")
                            }
                            is SelectTagUiState.Empty -> {
                                currentBinding.progressBarLoadingBooks.visibility = View.GONE
                                currentBinding.recyclerViewSelectableBooks.visibility = View.GONE
                                currentBinding.textViewNoBooksFound.visibility = View.VISIBLE
                                currentBinding.textViewNoBooksFound.text = getString(R.string.message_no_books_found_or_tagged)
                                selectableBookAdapter.submitList(emptyList())
                                Log.d(TAG, "Empty state: No books to display.")
                            }
                        }
                    } ?: run {
                        Log.e(TAG, "observeViewModelState collected new state but _binding was null. UI will not update.")
                    }
                }
            }
        }
    }

    /**
     * Dipanggil saat view dari fragment akan dihancurkan.
     * Penting untuk membersihkan _binding untuk mencegah memory leak.
     */
    override fun onDestroyView() {
        super.onDestroyView()
        Log.d(LOG_TAG_LIFECYCLE, "onDestroyView called, _binding is nulled.")
        _binding?.recyclerViewSelectableBooks?.adapter = null // Melepaskan referensi adapter
        _binding = null
    }

    /**
     * Dipanggil saat fragment tidak lagi terhubung dengan Activity.
     * Membersihkan listener untuk mencegah memory leak.
     */
    override fun onDetach() {
        super.onDetach()
        Log.d(LOG_TAG_LIFECYCLE, "onDetach called, listener is nulled.")
        listener = null
    }
}
