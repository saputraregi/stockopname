package com.example.aplikasistockopnameperpus.fragment

import android.app.Dialog
import android.content.Context
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.aplikasistockopnameperpus.MyApplication
import com.example.aplikasistockopnameperpus.R
import com.example.aplikasistockopnameperpus.adapter.SelectableBookAdapter
import com.example.aplikasistockopnameperpus.databinding.DialogSelectRfidTagBinding
import com.example.aplikasistockopnameperpus.viewmodel.SelectTagUiState
import com.example.aplikasistockopnameperpus.viewmodel.SelectTagViewModel
import com.example.aplikasistockopnameperpus.viewmodel.SelectTagViewModelFactory
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

/**
 * DialogFragment untuk menampilkan daftar buku yang dapat dipilih.
 *
 * Dialog ini memungkinkan pengguna untuk mencari dan memilih buku yang sudah memiliki EPC (RFID tag)
 * untuk digunakan dalam operasi lain, seperti pencarian radar.
 *
 * @property _binding Binding untuk layout dialog (nullable).
 * @property binding Versi non-null dari _binding.
 * @property viewModel ViewModel untuk mengelola logika dan data dialog.
 * @property selectableBookAdapter Adapter untuk menampilkan daftar buku.
 * @property listener Listener untuk mengirimkan EPC yang dipilih kembali ke host (Activity/Fragment).
 */
class SelectTagDialogFragment : DialogFragment() {

    private var _binding: DialogSelectRfidTagBinding? = null
    private val binding get() = _binding!!

    private val viewModel: SelectTagViewModel by viewModels {
        SelectTagViewModelFactory(
            (requireActivity().application as MyApplication).bookRepository
        )
    }
    private lateinit var selectableBookAdapter: SelectableBookAdapter

    /** Antarmuka untuk mengirimkan EPC yang dipilih ke host. */
    interface OnTagSelectedListener {
        fun onTagSelected(selectedEpc: String)
    }

    var listener: OnTagSelectedListener? = null

    companion object {
        const val TAG = "SelectTagDialogFragment"
        /** Factory method untuk membuat instance baru dari dialog ini. */
        fun newInstance(): SelectTagDialogFragment {
            return SelectTagDialogFragment()
        }
    }

    override fun onAttach(context: Context) {
        super.onAttach(context)
        if (context is OnTagSelectedListener) {
            listener = context
        } else if (parentFragment is OnTagSelectedListener) {
            listener = parentFragment as OnTagSelectedListener
        }
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        _binding = DialogSelectRfidTagBinding.inflate(LayoutInflater.from(requireContext()))

        if (savedInstanceState == null) {
            viewModel.initialLoad()
        }

        return MaterialAlertDialogBuilder(requireContext())
            .setTitle(getString(R.string.title_select_rfid_tag_dialog))
            .setView(binding.root)
            .setNegativeButton(getString(R.string.action_cancel)) { _, _ -> dismiss() }
            .create()
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        // Karena view sudah di-inflate di onCreateDialog, kita hanya mengembalikannya di sini.
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupRecyclerView()
        setupSearch()
        observeViewModelState()
    }

    /** Menginisialisasi RecyclerView dan adapternya. */
    private fun setupRecyclerView() {
        selectableBookAdapter = SelectableBookAdapter { selectedBook ->
            selectedBook.rfidTagHex?.let {
                if (it.isNotBlank()) {
                    listener?.onTagSelected(it)
                    dismiss()
                } 
            }
        }
        binding.recyclerViewSelectableBooks.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = selectableBookAdapter
            setHasFixedSize(true)
        }
    }

    /** Menginisialisasi listener untuk field pencarian. */
    private fun setupSearch() {
        binding.editTextSearchBookQuery.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                viewModel.setSearchQuery(s.toString())
            }
            override fun afterTextChanged(s: Editable?) {}
        })
    }

    /** Mengamati perubahan state dari ViewModel untuk memperbarui UI. */
    private fun observeViewModelState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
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
                            }
                            is SelectTagUiState.Error -> {
                                currentBinding.progressBarLoadingBooks.visibility = View.GONE
                                currentBinding.recyclerViewSelectableBooks.visibility = View.GONE
                                currentBinding.textViewNoBooksFound.visibility = View.VISIBLE
                                currentBinding.textViewNoBooksFound.text = getString(R.string.error_loading_books_message, state.message)
                            }
                            is SelectTagUiState.Empty -> {
                                currentBinding.progressBarLoadingBooks.visibility = View.GONE
                                currentBinding.recyclerViewSelectableBooks.visibility = View.GONE
                                currentBinding.textViewNoBooksFound.visibility = View.VISIBLE
                                currentBinding.textViewNoBooksFound.text = getString(R.string.message_no_books_found_or_tagged)
                                selectableBookAdapter.submitList(emptyList())
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding?.recyclerViewSelectableBooks?.adapter = null
        _binding = null
    }

    override fun onDetach() {
        super.onDetach()
        listener = null
    }
}
