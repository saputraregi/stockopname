package com.example.aplikasistockopnameperpus.fragment

import android.content.Context
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.aplikasistockopnameperpus.R
import com.example.aplikasistockopnameperpus.ReadWriteTagActivity
import com.example.aplikasistockopnameperpus.databinding.FragmentReadTagBinding
import com.example.aplikasistockopnameperpus.interfaces.PhysicalTriggerListener
import com.example.aplikasistockopnameperpus.viewmodel.ReadWriteTagViewModel

/**
 * Fragment untuk fungsionalitas membaca tag RFID.
 *
 * Menangani UI untuk mode baca tunggal dan kontinu, menampilkan hasil pembacaan,
 * dan mendelegasikan aksi ke [ReadWriteTagViewModel].
 *
 * @property _binding Binding untuk layout fragment (nullable).
 * @property binding Versi non-null dari _binding.
 * @property viewModel ViewModel yang di-share dengan activity induk.
 * @property epcListAdapter Adapter untuk menampilkan daftar EPC yang dibaca secara kontinu.
 * @property parentActivity Referensi ke activity induk ([ReadWriteTagActivity]).
 */
class ReadTagFragment : Fragment(), PhysicalTriggerListener {

    private var _binding: FragmentReadTagBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ReadWriteTagViewModel by activityViewModels()
    private lateinit var epcListAdapter: MySimpleStringAdapter

    private var parentActivity: ReadWriteTagActivity? = null

    /** Dipanggil saat fragment di-attach ke context. */
    override fun onAttach(context: Context) {
        super.onAttach(context)
        if (context is ReadWriteTagActivity) {
            parentActivity = context
        } else {
            throw RuntimeException("$context must be ReadWriteTagActivity")
        }
    }

    /** Membuat dan mengembalikan view untuk fragment. */
    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentReadTagBinding.inflate(inflater, container, false)
        return binding.root
    }

    /** Dipanggil setelah view dibuat. */
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupUI()
        observeViewModel()
    }

    /** Dipanggil saat fragment menjadi visible. Mendaftarkan listener untuk trigger fisik. */
    override fun onResume() {
        super.onResume()
        Log.d("ReadTagFragment", "onResume - Mendaftarkan diri sebagai active trigger listener.")
        parentActivity?.setActiveTriggerListener(this)
    }

    /** Dipanggil saat fragment tidak lagi visible. Membatalkan pendaftaran listener dan menghentikan pembacaan. */
    override fun onPause() {
        super.onPause()
        Log.d("ReadTagFragment", "onPause - Membatalkan pendaftaran listener dan menghentikan pembacaan.")
        parentActivity?.setActiveTriggerListener(null)
        viewModel.stopContinuousReading()
    }

    /** Dipanggil saat fragment di-detach dari activity. */
    override fun onDetach() {
        super.onDetach()
        parentActivity = null
    }

    /** Menginisialisasi komponen UI dan listener-nya. */
    private fun setupUI() {
        epcListAdapter = MySimpleStringAdapter(mutableListOf())
        binding.recyclerViewReadEpcs.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerViewReadEpcs.adapter = epcListAdapter

        binding.radioGroupReadMode.setOnCheckedChangeListener { _, checkedId ->
            viewModel.stopContinuousReading()
            binding.textViewLastEpcValue.text = ""
            epcListAdapter.clearItems()

            when (checkedId) {
                R.id.radioButtonSingleRead -> {
                    binding.textViewListOfEpcsLabel.visibility = View.GONE
                    binding.recyclerViewReadEpcs.visibility = View.GONE
                    binding.buttonStopRead.visibility = View.GONE
                    binding.buttonStartRead.text = getString(R.string.baca_tunggal)
                }
                R.id.radioButtonContinuousRead -> {
                    binding.textViewListOfEpcsLabel.visibility = View.VISIBLE
                    binding.recyclerViewReadEpcs.visibility = View.VISIBLE
                    binding.buttonStopRead.visibility = View.VISIBLE
                    binding.buttonStartRead.text = getString(R.string.mulai_baca_kontinu)
                }
            }
        }
        if (binding.radioGroupReadMode.checkedRadioButtonId == -1) {
            binding.radioButtonContinuousRead.isChecked = true
        }

        binding.buttonStartRead.setOnClickListener {
            handleReadAction()
        }

        binding.buttonStopRead.setOnClickListener {
            viewModel.stopContinuousReading()
        }

        binding.buttonClearList.setOnClickListener {
            epcListAdapter.clearItems()
            viewModel.clearContinuousListFromUI()
            binding.textViewLastEpcValue.text = ""
        }
    }

    /** Menangani logika saat tombol baca/stop utama ditekan. */
    private fun handleReadAction() {
        if (!isAdded) return

        val isContinuousMode = binding.radioButtonContinuousRead.isChecked
        val isCurrentlyReading = viewModel.isReadingContinuous.value ?: false
        val isLoading = viewModel.isLoading.value ?: false

        if (isCurrentlyReading || (isLoading && !isContinuousMode)) {
            viewModel.stopContinuousReading()
        } else {
            viewModel.startReading(isContinuousMode)
        }
    }

    /** Mengamati perubahan data dari [viewModel] dan memperbarui UI. */
    private fun observeViewModel() {
        viewModel.lastReadEpc.observe(viewLifecycleOwner) { epc ->
            if (! (viewModel.isLoading.value == true && viewModel.isReadingContinuous.value == true && epc.isNullOrEmpty()) ) {
                binding.textViewLastEpcValue.text = epc ?: ""
            }
        }

        viewModel.continuousEpcList.observe(viewLifecycleOwner) { epcSet ->
            if (binding.radioButtonContinuousRead.isChecked) {
                epcListAdapter.updateItems(epcSet?.toList()?.sortedDescending() ?: emptyList())
            } else {
                epcListAdapter.clearItems()
            }
        }

        viewModel.isLoading.observe(viewLifecycleOwner) { updateUIBasedOnScanState() }
        viewModel.isReadingContinuous.observe(viewLifecycleOwner) { updateUIBasedOnScanState() }

        viewModel.readError.observe(viewLifecycleOwner) { errorMsg ->
            errorMsg?.let {
                if (isAdded) {
                    Toast.makeText(requireContext(), it, Toast.LENGTH_LONG).show()
                }
                binding.textViewStatus.text = getString(R.string.status_error)
                binding.textViewStatus.setTextColor(resources.getColor(R.color.colorError, requireActivity().theme))
            }
        }
    }

    /** Memperbarui status UI (tombol, teks, status) berdasarkan state pembacaan. */
    private fun updateUIBasedOnScanState() {
        val isLoading = viewModel.isLoading.value ?: false
        val isReadingContinuous = viewModel.isReadingContinuous.value ?: false

        if (isLoading || isReadingContinuous) {
            binding.textViewStatus.text = getString(R.string.status_membaca)
            binding.textViewStatus.setTextColor(resources.getColor(R.color.colorScanning, requireActivity().theme))

            if (binding.radioButtonContinuousRead.isChecked) {
                binding.buttonStartRead.text = getString(R.string.button_stop_read)
                binding.buttonStartRead.isEnabled = true
                binding.buttonStopRead.visibility = View.GONE
            } else {
                binding.buttonStartRead.text = getString(R.string.status_membaca)
                binding.buttonStartRead.isEnabled = false
                binding.buttonStopRead.visibility = View.GONE
            }
            binding.radioGroupReadMode.isEnabled = false
            (0 until binding.radioGroupReadMode.childCount).forEach {
                binding.radioGroupReadMode.getChildAt(it).isEnabled = false
            }
        } else {
            binding.textViewStatus.text = getString(R.string.status_idle)
            binding.textViewStatus.setTextColor(resources.getColor(R.color.colorIdle, requireActivity().theme))

            if (binding.radioButtonContinuousRead.isChecked) {
                binding.buttonStartRead.text = getString(R.string.mulai_baca_kontinu)
                binding.buttonStopRead.visibility = View.VISIBLE
                binding.buttonStopRead.isEnabled = false
            } else {
                binding.buttonStartRead.text = getString(R.string.baca_tunggal)
                binding.buttonStopRead.visibility = View.GONE
            }
            binding.buttonStartRead.isEnabled = true
            binding.radioGroupReadMode.isEnabled = true
            (0 until binding.radioGroupReadMode.childCount).forEach {
                binding.radioGroupReadMode.getChildAt(it).isEnabled = true
            }
        }
    }

    /** Dipanggil saat view dari fragment dihancurkan. */
    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    /** Implementasi dari [PhysicalTriggerListener] untuk menangani penekanan tombol fisik. */
    override fun onPhysicalTriggerPressed() {
        Log.i("ReadTagFragment", "Tombol fisik ditekan di ReadTagFragment.")
        if (isAdded) {
            handleReadAction()
        }
    }

    companion object {
        /** Factory method untuk membuat instance baru dari fragment ini. */
        @JvmStatic
        fun newInstance() = ReadTagFragment()
    }

    /** Adapter sederhana untuk menampilkan daftar string dengan DiffUtil. */
    class MySimpleStringAdapter(private var items: MutableList<String>) :
        RecyclerView.Adapter<MySimpleStringAdapter.ViewHolder>() {

        class ViewHolder(val textView: TextView) : RecyclerView.ViewHolder(textView)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val textView = LayoutInflater.from(parent.context)
                .inflate(android.R.layout.simple_list_item_1, parent, false) as TextView
            return ViewHolder(textView)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            holder.textView.text = items[position]
            holder.textView.setPadding(16, 12, 16, 12)
            holder.textView.setTextIsSelectable(true)
        }

        override fun getItemCount() = items.size

        fun updateItems(newItems: List<String>) {
            val diffCallback = MyStringDiffCallback(this.items, newItems)
            val diffResult = DiffUtil.calculateDiff(diffCallback)
            this.items.clear()
            this.items.addAll(newItems)
            diffResult.dispatchUpdatesTo(this)
        }

        fun clearItems() {
            val oldSize = items.size
            if (oldSize > 0) {
                items.clear()
                notifyItemRangeRemoved(0, oldSize)
            }
        }

        private class MyStringDiffCallback(
            private val oldList: List<String>,
            private val newList: List<String>
        ) : DiffUtil.Callback() {
            override fun getOldListSize(): Int = oldList.size
            override fun getNewListSize(): Int = newList.size
            override fun areItemsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean {
                return oldList[oldItemPosition] == newList[newItemPosition]
            }
            override fun areContentsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean {
                return oldList[oldItemPosition] == newList[newItemPosition]
            }
        }
    }
}
