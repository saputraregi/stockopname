/**
 * @file ReadTagFragment.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief Mengatur tampilan dan logika untuk fitur pembacaan tag RFID.
 *
 * @description
 * Anggap file ini sebagai "Layar Pembaca Tag". Ini adalah Fragment yang menangani semua
 * interaksi pengguna untuk membaca kode EPC dari tag RFID. Ia menyediakan dua mode utama:
 * 1.  **Baca Tunggal (Single Read):** Untuk membaca satu tag terdekat dengan cepat.
 * 2.  **Baca Kontinu (Continuous Read):** Untuk menginventarisasi semua tag yang ada di
 *     sekitar dan menampilkannya dalam sebuah daftar.
 *
 * Fragment ini berkomunikasi dengan [ReadWriteTagViewModel] untuk memulai atau menghentikan
 * proses pemindaian dan menerima hasilnya untuk ditampilkan di layar. Ia juga mampu
 * merespons tombol pemicu fisik pada perangkat.
 */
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
import com.example.aplikasistockopnameperpus.ReadWriteTagActivity // Import Activity Induk
import com.example.aplikasistockopnameperpus.databinding.FragmentReadTagBinding
import com.example.aplikasistockopnameperpus.interfaces.PhysicalTriggerListener // Import interface
import com.example.aplikasistockopnameperpus.viewmodel.ReadWriteTagViewModel

/**
 * Kelas Fragment yang bertanggung jawab atas UI dan interaksi pada tab "Baca Tag".
 * Ia mengimplementasikan [PhysicalTriggerListener] untuk dapat merespons penekanan
 * tombol fisik dari [ReadWriteTagActivity].
 */
class ReadTagFragment : Fragment(), PhysicalTriggerListener {

    private var _binding: FragmentReadTagBinding? = null
    private val binding get() = _binding!!

    // Menggunakan activityViewModels() untuk berbagi ViewModel dengan Activity dan Fragment lain dalam Activity yang sama.
    private val viewModel: ReadWriteTagViewModel by activityViewModels()
    private lateinit var epcListAdapter: MySimpleStringAdapter

    // Referensi ke Activity induk untuk komunikasi, terutama untuk mendaftarkan listener.
    private var parentActivity: ReadWriteTagActivity? = null

    /**
     * Dipanggil saat Fragment pertama kali di-attach ke Activity.
     * Memastikan bahwa Activity induk adalah [ReadWriteTagActivity].
     */
    override fun onAttach(context: Context) {
        super.onAttach(context)
        if (context is ReadWriteTagActivity) {
            parentActivity = context
        } else {
            throw RuntimeException("$context must be ReadWriteTagActivity")
        }
    }

    /**
     * Membuat dan mengembalikan hierarki tampilan yang terkait dengan fragment.
     */
    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentReadTagBinding.inflate(inflater, container, false)
        return binding.root
    }

    /**
     * Dipanggil segera setelah onCreateView() selesai.
     * Tempat yang ideal untuk setup UI dan mengobservasi ViewModel.
     */
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupUI()
        observeViewModel()
    }

    /**
     * Dipanggil saat fragment terlihat oleh pengguna.
     * Mendaftarkan fragment ini sebagai listener aktif untuk tombol fisik ke Activity induk.
     */
    override fun onResume() {
        super.onResume()
        Log.d("ReadTagFragment", "onResume - Mendaftarkan diri sebagai active trigger listener.")
        parentActivity?.setActiveTriggerListener(this)
    }

    /**
     * Dipanggil saat fragment tidak lagi terlihat.
     * Membatalkan pendaftaran listener dan memastikan proses pemindaian berhenti.
     */
    override fun onPause() {
        super.onPause()
        Log.d("ReadTagFragment", "onPause - Membatalkan pendaftaran listener dan menghentikan pembacaan.")
        parentActivity?.setActiveTriggerListener(null)
        viewModel.stopContinuousReading() // Panggil stopContinuousReading dari ViewModel
    }

    /**
     * Dipanggil saat fragment di-detach dari Activity.
     * Membersihkan referensi untuk mencegah memory leak.
     */
    override fun onDetach() {
        super.onDetach()
        parentActivity = null // Hindari memory leak
    }

    /**
     * Menginisialisasi semua komponen UI dan listener-nya.
     */
    private fun setupUI() {
        epcListAdapter = MySimpleStringAdapter(mutableListOf())
        binding.recyclerViewReadEpcs.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerViewReadEpcs.adapter = epcListAdapter

        // Mengatur listener untuk pilihan mode baca (Tunggal atau Kontinu)
        binding.radioGroupReadMode.setOnCheckedChangeListener { _, checkedId ->
            viewModel.stopContinuousReading()
            binding.textViewLastEpcValue.text = ""
            epcListAdapter.clearItems()

            when (checkedId) {
                R.id.radioButtonSingleRead -> {
                    // Sembunyikan daftar untuk mode tunggal
                    binding.textViewListOfEpcsLabel.visibility = View.GONE
                    binding.recyclerViewReadEpcs.visibility = View.GONE
                    binding.buttonStopRead.visibility = View.GONE
                    binding.buttonStartRead.text = getString(R.string.baca_tunggal)
                }
                R.id.radioButtonContinuousRead -> {
                    // Tampilkan daftar untuk mode kontinu
                    binding.textViewListOfEpcsLabel.visibility = View.VISIBLE
                    binding.recyclerViewReadEpcs.visibility = View.VISIBLE
                    binding.buttonStopRead.visibility = View.VISIBLE
                    binding.buttonStartRead.text = getString(R.string.mulai_baca_kontinu)
                }
            }
        }
        // Set default ke mode kontinu jika belum ada yang dipilih
        if (binding.radioGroupReadMode.checkedRadioButtonId == -1) {
            binding.radioButtonContinuousRead.isChecked = true
        }

        binding.buttonStartRead.setOnClickListener {
            Log.d("ReadTagFragment", "Tombol UI Start/Single Read diklik.")
            handleReadAction()
        }

        binding.buttonStopRead.setOnClickListener {
            Log.d("ReadTagFragment", "Tombol UI Stop Read diklik.")
            viewModel.stopContinuousReading()
        }

        binding.buttonClearList.setOnClickListener {
            Log.d("ReadTagFragment", "Tombol UI Clear List diklik.")
            epcListAdapter.clearItems()
            viewModel.clearContinuousListFromUI()
            binding.textViewLastEpcValue.text = ""
        }
    }

    /**
     * Logika sentral untuk memulai atau menghentikan aksi pembacaan.
     * Dipanggil baik oleh tombol UI maupun tombol fisik.
     */
    private fun handleReadAction() {
        if (!isAdded || context == null) {
            Log.w("ReadTagFragment", "Aksi baca diabaikan, fragment tidak ter-attach atau context null.")
            return
        }

        val isContinuousMode = binding.radioButtonContinuousRead.isChecked
        val isCurrentlyReading = viewModel.isReadingContinuous.value ?: false
        val isLoading = viewModel.isLoading.value ?: false

        // Jika sedang memindai, hentikan. Jika tidak, mulai.
        if (isCurrentlyReading || (isLoading && !isContinuousMode)) {
            Log.d("ReadTagFragment", "handleReadAction: Menghentikan pembacaan.")
            viewModel.stopContinuousReading()
        } else {
            Log.d("ReadTagFragment", "handleReadAction: Memulai pembacaan (kontinu: $isContinuousMode).")
            viewModel.startReading(isContinuousMode)
        }
    }

    /**
     * Mengobservasi semua LiveData dari [ReadWriteTagViewModel] dan memperbarui UI sesuai perubahan.
     */
    private fun observeViewModel() {
        // Mengamati EPC terakhir yang dibaca
        viewModel.lastReadEpc.observe(viewLifecycleOwner) { epc ->
            if (! (viewModel.isLoading.value == true && viewModel.isReadingContinuous.value == true && epc.isNullOrEmpty()) ) {
                binding.textViewLastEpcValue.text = epc ?: ""
            }
        }

        // Mengamati daftar EPC yang terkumpul selama pembacaan kontinu
        viewModel.continuousEpcList.observe(viewLifecycleOwner) { epcSet ->
            if (binding.radioButtonContinuousRead.isChecked) {
                epcListAdapter.updateItems(epcSet?.toList()?.sortedDescending() ?: emptyList())
            } else {
                epcListAdapter.clearItems()
            }
        }

        // Mengamati status loading dan pembacaan untuk memperbarui UI
        viewModel.isLoading.observe(viewLifecycleOwner) { updateUIBasedOnScanState() }
        viewModel.isReadingContinuous.observe(viewLifecycleOwner) { updateUIBasedOnScanState() }

        // Mengamati pesan error
        viewModel.readError.observe(viewLifecycleOwner) { errorMsg ->
            errorMsg?.let {
                if (isAdded && context != null) {
                    Toast.makeText(requireContext(), it, Toast.LENGTH_LONG).show()
                }
                binding.textViewStatus.text = getString(R.string.status_error)
                binding.textViewStatus.setTextColor(resources.getColor(R.color.colorError, requireActivity().theme))
            }
        }
    }

    /**
     * Memperbarui tampilan UI (teks tombol, status, warna, dll.) berdasarkan status
     * pemindaian saat ini dari ViewModel.
     */
    private fun updateUIBasedOnScanState() {
        val isLoading = viewModel.isLoading.value ?: false
        val isReadingContinuous = viewModel.isReadingContinuous.value ?: false

        if (isLoading || isReadingContinuous) {
            // UI saat sedang memindai
            binding.textViewStatus.text = getString(R.string.status_membaca)
            binding.textViewStatus.setTextColor(resources.getColor(R.color.colorScanning, requireActivity().theme))

            if (binding.radioButtonContinuousRead.isChecked) {
                binding.buttonStartRead.text = getString(R.string.button_stop_read)
                binding.buttonStartRead.isEnabled = true
                binding.buttonStopRead.visibility = View.GONE
            } else { // Mode Tunggal
                binding.buttonStartRead.text = getString(R.string.status_membaca)
                binding.buttonStartRead.isEnabled = false // Tombol dinonaktifkan selama proses baca tunggal
                binding.buttonStopRead.visibility = View.GONE
            }
            // Menonaktifkan pilihan mode saat memindai
            binding.radioGroupReadMode.isEnabled = false
            (0 until binding.radioGroupReadMode.childCount).forEach {
                binding.radioGroupReadMode.getChildAt(it).isEnabled = false
            }
        } else {
            // UI saat idle (tidak memindai)
            binding.textViewStatus.text = getString(R.string.status_idle)
            binding.textViewStatus.setTextColor(resources.getColor(R.color.colorIdle, requireActivity().theme))

            if (binding.radioButtonContinuousRead.isChecked) {
                binding.buttonStartRead.text = getString(R.string.mulai_baca_kontinu)
                binding.buttonStopRead.visibility = View.VISIBLE
                binding.buttonStopRead.isEnabled = false // Tombol stop hanya aktif saat membaca
            } else {
                binding.buttonStartRead.text = getString(R.string.baca_tunggal)
                binding.buttonStopRead.visibility = View.GONE
            }
            binding.buttonStartRead.isEnabled = true
            // Mengaktifkan kembali pilihan mode
            binding.radioGroupReadMode.isEnabled = true
            (0 until binding.radioGroupReadMode.childCount).forEach {
                binding.radioGroupReadMode.getChildAt(it).isEnabled = true
            }
        }
    }

    /**
     * Dipanggil saat hierarki tampilan fragment dihancurkan.
     * Membersihkan _binding untuk mencegah memory leak.
     */
    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
        Log.d("ReadTagFragment", "onDestroyView.")
    }

    /**
     * Implementasi dari [PhysicalTriggerListener].
     * Meneruskan aksi penekanan tombol fisik ke [handleReadAction].
     */
    override fun onPhysicalTriggerPressed() {
        Log.i("ReadTagFragment", "Tombol fisik ditekan di ReadTagFragment.")
        if (!isAdded || context == null) {
            Log.w("ReadTagFragment", "Tombol fisik diabaikan, fragment tidak ter-attach atau context null.")
            return
        }
        handleReadAction()
    }

    companion object {
        /**
         * Factory method untuk membuat instance baru dari fragment ini.
         */
        @JvmStatic
        fun newInstance() = ReadTagFragment()
    }

    /**
     * Adapter RecyclerView sederhana yang hanya menampilkan daftar String.
     * Dibuat sebagai inner class untuk kesederhanaan dalam konteks fragment ini.
     */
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
            holder.textView.setTextIsSelectable(true) // Memungkinkan teks EPC disalin
        }

        override fun getItemCount() = items.size

        /**
         * Memperbarui daftar item dengan efisien menggunakan DiffUtil.
         */
        fun updateItems(newItems: List<String>) {
            val diffCallback = MyStringDiffCallback(this.items, newItems)
            val diffResult = DiffUtil.calculateDiff(diffCallback)
            this.items.clear()
            this.items.addAll(newItems)
            diffResult.dispatchUpdatesTo(this)
        }

        /**
         * Membersihkan semua item dari daftar.
         */
        fun clearItems() {
            val oldSize = items.size
            if (oldSize > 0) {
                items.clear()
                notifyItemRangeRemoved(0, oldSize)
            }
        }

        /**
         * Callback untuk DiffUtil agar dapat menghitung perbedaan antara daftar lama dan baru
         * secara efisien, sehingga RecyclerView hanya memperbarui item yang berubah.
         */
        private class MyStringDiffCallback(
            private val oldList: List<String>,
            private val newList: List<String>
        ) : DiffUtil.Callback() {
            override fun getOldListSize(): Int = oldList.size
            override fun getNewListSize(): Int = newList.size
            override fun areItemsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean {
                // Dalam kasus daftar string, item dan kontennya adalah sama.
                return oldList[oldItemPosition] == newList[newItemPosition]
            }
            override fun areContentsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean {
                return oldList[oldItemPosition] == newList[newItemPosition]
            }
        }
    }
}
