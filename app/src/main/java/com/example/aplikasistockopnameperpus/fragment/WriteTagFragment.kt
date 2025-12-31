/**
 * @file WriteTagFragment.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief Mengatur tampilan dan logika untuk fitur penulisan dan penguncian tag RFID.
 *
 * @description
 * Anggap file ini sebagai "Layar Teknisi Tag". Ini adalah Fragment yang menangani semua
 * interaksi pengguna untuk operasi tingkat lanjut pada tag RFID, yaitu:
 * 1.  **Menulis EPC Baru:** Mengganti data EPC yang ada di dalam sebuah tag dengan data baru.
 * 2.  **Mengunci Tag:** Mengunci area memori tertentu pada tag (misalnya area EPC)
 *     agar tidak bisa diubah lagi (permanen) atau dilindungi password.
 *
 * Fragment ini memandu pengguna melalui alur kerja yang aman: baca tag target terlebih dahulu,
 * validasi input, lalu eksekusi. Semua operasi berat didelegasikan ke [ReadWriteTagViewModel]
 * dan hasilnya ditampilkan kembali ke pengguna.
 */
package com.example.aplikasistockopnameperpus.fragment

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import com.example.aplikasistockopnameperpus.R
import com.example.aplikasistockopnameperpus.databinding.FragmentWriteTagBinding
import com.example.aplikasistockopnameperpus.viewmodel.ReadWriteTagViewModel
import java.nio.charset.StandardCharsets

/**
 * Kelas Fragment yang bertanggung jawab atas UI dan interaksi pada tab "Tulis Tag".
 * Tidak seperti `ReadTagFragment`, fragment ini tidak perlu merespons tombol fisik
 * karena operasinya lebih manual dan memerlukan input dari pengguna.
 */
class WriteTagFragment : Fragment() {

    private var _binding: FragmentWriteTagBinding? = null
    private val binding get() = _binding!!

    // Menggunakan activityViewModels() untuk berbagi ViewModel dengan Activity dan Fragment lain.
    private val viewModel: ReadWriteTagViewModel by activityViewModels()

    // Menyimpan EPC dari tag yang akan menjadi target operasi tulis atau kunci.
    private var currentTargetEpcForOperations: String? = null

    /**
     * Membuat dan mengembalikan hierarki tampilan yang terkait dengan fragment.
     */
    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentWriteTagBinding.inflate(inflater, container, false)
        return binding.root
    }

    /**
     * Dipanggil segera setelah onCreateView() selesai.
     * Tempat yang ideal untuk setup UI dan mengobservasi ViewModel.
     */
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupListeners()
        setupSpinner()
        observeViewModel()
        previewHexToAscii(binding.editTextNewEpcHex.text.toString())

        // Secara default, UI diaktifkan. ViewModel akan mengontrol state yang lebih kompleks.
        disableWriteUI(false)
    }

    /**
     * Menonaktifkan atau mengaktifkan semua komponen UI yang terkait dengan operasi tulis/kunci.
     * Berguna untuk mencegah interaksi pengguna saat operasi sedang berlangsung.
     * @param disabled `true` untuk menonaktifkan UI, `false` untuk mengaktifkan.
     */
    private fun disableWriteUI(disabled: Boolean) {
        binding.buttonReadTargetTag.isEnabled = !disabled
        binding.textInputLayoutNewEpcHex.isEnabled = !disabled
        binding.editTextNewEpcHex.isEnabled = !disabled
        binding.textInputLayoutAccessPassword.isEnabled = !disabled
        binding.editTextAccessPassword.isEnabled = !disabled
        binding.spinnerLockType.isEnabled = !disabled
        binding.buttonWriteNewEpc.isEnabled = !disabled
        binding.buttonLockTag.isEnabled = !disabled
    }

    /**
     * Menginisialisasi semua listener untuk tombol dan input teks.
     */
    private fun setupListeners() {
        // Tombol untuk membaca tag yang akan menjadi target operasi.
        binding.buttonReadTargetTag.setOnClickListener {
            binding.editTextCurrentEpc.setText(getString(R.string.status_membaca_target))
            binding.textViewWriteStatus.text = getString(R.string.status_membaca_tag_target_detail)
            viewModel.readTargetTagForWrite()
        }

        binding.buttonWriteNewEpc.setOnClickListener { attemptWriteNewEpc() }
        binding.buttonLockTag.setOnClickListener { attemptLockTag() }

        // Listener untuk input EPC baru, melakukan validasi dan pratinjau ASCII secara real-time.
        binding.editTextNewEpcHex.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val hexInput = s.toString().uppercase()
                previewHexToAscii(hexInput)
                // Validasi format (harus kelipatan 4) dan panjang.
                val maxLength = binding.textInputLayoutNewEpcHex.counterMaxLength
                if (hexInput.isNotEmpty()) {
                    if (hexInput.length % 4 != 0 || !hexInput.all { it.isDigit() || it in 'A'..'F' }) {
                        binding.textInputLayoutNewEpcHex.error = getString(R.string.error_invalid_hex_format_multiple_of_4)
                    } else if (maxLength > 0 && hexInput.length > maxLength) {
                        binding.textInputLayoutNewEpcHex.error = getString(R.string.error_epc_length_exceeded, maxLength)
                    } else {
                        binding.textInputLayoutNewEpcHex.error = null
                    }
                } else {
                    binding.textInputLayoutNewEpcHex.error = null
                }
            }
        })

        // Listener untuk input Access Password, memvalidasi format (8 karakter hex).
        binding.editTextAccessPassword.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val hexInput = s.toString().uppercase()
                if (hexInput.isNotEmpty() && (hexInput.length != 8 || !hexInput.all { it.isDigit() || it in 'A'..'F' })) {
                    binding.textInputLayoutAccessPassword.error = getString(R.string.error_invalid_password_format_8_hex)
                } else {
                    binding.textInputLayoutAccessPassword.error = null
                }
            }
        })
    }

    /**
     * Melakukan validasi input sebelum mencoba menulis EPC baru ke tag.
     * Jika valid, permintaan akan dikirim ke ViewModel.
     */
    private fun attemptWriteNewEpc() {
        val newEpcHex = binding.editTextNewEpcHex.text.toString().uppercase()
        val accessPassword = binding.editTextAccessPassword.text.toString().uppercase()

        // 1. Validasi: Pastikan tag target sudah dibaca.
        if (currentTargetEpcForOperations.isNullOrEmpty() || currentTargetEpcForOperations == getString(R.string.status_membaca_target)) {
            Toast.makeText(requireContext(), getString(R.string.error_read_target_tag_first), Toast.LENGTH_SHORT).show()
            binding.textViewWriteStatus.text = getString(R.string.status_target_epc_undefined)
            return
        }

        // 2. Validasi: Pastikan format EPC baru benar.
        val maxLengthNewEpc = binding.textInputLayoutNewEpcHex.counterMaxLength
        if (newEpcHex.isEmpty() || newEpcHex.length % 4 != 0 || !newEpcHex.all { it.isDigit() || it in 'A'..'F' }) {
            binding.textInputLayoutNewEpcHex.error = getString(R.string.error_invalid_hex_format_multiple_of_4)
            Toast.makeText(requireContext(), getString(R.string.error_invalid_new_epc_hex_format), Toast.LENGTH_SHORT).show()
            return
        } else if (maxLengthNewEpc > 0 && newEpcHex.length > maxLengthNewEpc) {
            binding.textInputLayoutNewEpcHex.error = getString(R.string.error_epc_length_exceeded, maxLengthNewEpc)
            Toast.makeText(requireContext(), getString(R.string.error_epc_length_exceeded, maxLengthNewEpc), Toast.LENGTH_SHORT).show()
            return
        } else {
            binding.textInputLayoutNewEpcHex.error = null
        }

        // 3. Validasi: Pastikan format password benar jika diisi.
        if (accessPassword.isNotEmpty() && (accessPassword.length != 8 || !accessPassword.all { it.isDigit() || it in 'A'..'F' })) {
            binding.textInputLayoutAccessPassword.error = getString(R.string.error_invalid_password_format_8_hex)
            Toast.makeText(requireContext(), getString(R.string.error_invalid_password_format_8_hex), Toast.LENGTH_SHORT).show()
            return
        } else {
            binding.textInputLayoutAccessPassword.error = null
        }

        // Jika semua valid, kirim permintaan ke ViewModel.
        binding.textViewWriteStatus.text = getString(R.string.status_writing_new_epc)
        viewModel.writeEpcToTag(currentTargetEpcForOperations!!, newEpcHex, accessPassword.ifEmpty { "00000000" })
    }

    /**
     * Melakukan validasi input sebelum mencoba mengunci memori tag.
     * Jika valid, permintaan akan dikirim ke ViewModel.
     */
    private fun attemptLockTag() {
        val accessPassword = binding.editTextAccessPassword.text.toString().uppercase()
        val selectedLockTypeItem = binding.spinnerLockType.selectedItem.toString()

        // 1. Validasi: Pastikan tag target sudah dibaca.
        if (currentTargetEpcForOperations.isNullOrEmpty() || currentTargetEpcForOperations == getString(R.string.status_membaca_target)) {
            Toast.makeText(requireContext(), getString(R.string.error_read_target_tag_for_lock), Toast.LENGTH_SHORT).show()
            binding.textViewWriteStatus.text = getString(R.string.status_target_epc_undefined)
            return
        }

        // 2. Validasi: Pastikan password diisi dengan format yang benar.
        if (accessPassword.length != 8 || !accessPassword.all { it.isDigit() || it in 'A'..'F' }) {
            binding.textInputLayoutAccessPassword.error = getString(R.string.error_invalid_password_format_8_hex)
            Toast.makeText(requireContext(), getString(R.string.error_invalid_access_password_for_lock), Toast.LENGTH_SHORT).show()
            return
        } else {
            binding.textInputLayoutAccessPassword.error = null
        }

        // 3. Memetakan pilihan Spinner ke parameter yang dimengerti oleh SDK.
        // Logika ini harus disesuaikan dengan isi dari R.array.lock_options Anda.
        var lockBankInt = -1
        var lockActionInt = -1

        // CONTOH KASAR: Anda harus mengganti string dan nilai ini sesuai dokumentasi SDK.
        when (selectedLockTypeItem) {
            "User - Lock" -> { // Ganti dengan string yang ada di R.array.lock_options
                lockBankInt = 3 // Ganti dengan nilai int SDK untuk User bank
                lockActionInt = 2 // Ganti dengan nilai int SDK untuk aksi "Lock"
            }
            "EPC - Permanent Lock" -> {
                lockBankInt = 2 // Ganti dengan nilai int SDK untuk EPC bank
                lockActionInt = 3 // Ganti dengan nilai int SDK untuk aksi "Permanent Lock"
            }
            else -> {
                Toast.makeText(requireContext(), "Tipe kunci tidak valid dipilih.", Toast.LENGTH_SHORT).show()
                return
            }
        }
        if (lockBankInt == -1 || lockActionInt == -1) {
            Toast.makeText(requireContext(), "Gagal memetakan tipe kunci.", Toast.LENGTH_SHORT).show()
            return
        }

        // Jika semua valid, kirim permintaan ke ViewModel.
        Log.d("WriteTagFragment", "Attempting to lock tag. Target: $currentTargetEpcForOperations, PW: $accessPassword, BankInt: $lockBankInt, ActionInt: $lockActionInt")
        binding.textViewWriteStatus.text = getString(R.string.status_locking_tag)
        viewModel.lockTagMemory(
            currentTargetEpcForOperations!!,
            accessPassword,
            lockBankInt,
            lockActionInt
        )
    }

    /**
     * Mengatur Spinner (dropdown) untuk pilihan tipe kunci.
     * Data untuk spinner diambil dari resource array.
     */
    private fun setupSpinner() {
        // Implementasi ini memerlukan array R.array.lock_options di strings.xml.
        // Contoh implementasi dinonaktifkan karena memerlukan resource tersebut.
        // ArrayAdapter.createFromResource(
        //     requireContext(),
        //     R.array.lock_options,
        //     android.R.layout.simple_spinner_item
        // ).also { adapter ->
        //     adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        //     binding.spinnerLockType.adapter = adapter
        // }

        binding.spinnerLockType.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val selectedValue = parent?.getItemAtPosition(position).toString()
                Log.d("WriteTagFragment", "Spinner item selected: position $position, value: $selectedValue")
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
    }

    /**
     * Mengobservasi semua LiveData dari [ReadWriteTagViewModel] dan memperbarui
     * UI sesuai perubahan, terutama untuk status operasi tulis dan kunci.
     */
    private fun observeViewModel() {
        // Mengamati EPC dari tag yang dijadikan target.
        viewModel.targetTagEpc.observe(viewLifecycleOwner) { epc ->
            currentTargetEpcForOperations = epc
            binding.editTextCurrentEpc.setText(epc ?: getString(R.string.no_tag_found_placeholder))

            if (epc != null && epc != getString(R.string.status_membaca_target)) {
                binding.textViewWriteStatus.text = getString(R.string.target_epc_status, epc)
            } else if (epc == null && binding.editTextCurrentEpc.text.toString() != getString(R.string.status_membaca_target_simple)) {
                binding.textViewWriteStatus.text = getString(R.string.target_epc_not_found_or_failed)
            }
        }

        // Mengamati hasil dari operasi penulisan EPC.
        viewModel.writeStatus.observe(viewLifecycleOwner) { result ->
            val (success, message) = result
            val displayMessage = message ?: (if (success) getString(R.string.operation_successful) else getString(R.string.operation_failed))
            if (isAdded) Toast.makeText(requireContext(), displayMessage, Toast.LENGTH_LONG).show()
            binding.textViewWriteStatus.text = getString(R.string.status_prefix, displayMessage)
            if (success) {
                // Bersihkan input EPC baru setelah berhasil ditulis.
                binding.editTextNewEpcHex.text?.clear()
                previewHexToAscii("")
            }
        }

        // Mengamati hasil dari operasi penguncian tag.
        viewModel.lockStatus.observe(viewLifecycleOwner) { result ->
            val (success, message) = result
            val displayMessage = message ?: (if (success) getString(R.string.lock_operation_successful) else getString(R.string.lock_operation_failed))
            if (isAdded) Toast.makeText(requireContext(), displayMessage, Toast.LENGTH_LONG).show()
            binding.textViewWriteStatus.text = getString(R.string.status_prefix, displayMessage)
        }
    }

    /**
     * Menampilkan pratinjau teks (ASCII) dari input heksadesimal.
     * @param hexString String heksadesimal yang akan dikonversi.
     */
    private fun previewHexToAscii(hexString: String) {
        if (hexString.isEmpty()) {
            binding.textViewAsciiPreviewValue.text = ""
            return
        }
        if (hexString.length % 2 != 0 || !hexString.all { it.isDigit() || it in 'A'..'F' || it in 'a'..'f' }) {
            binding.textViewAsciiPreviewValue.text = getString(R.string.invalid_hex_for_ascii_preview)
            return
        }

        try {
            val bytes = ByteArray(hexString.length / 2)
            for (i in bytes.indices) {
                val index = i * 2
                val byteStr = hexString.substring(index, index + 2)
                bytes[i] = byteStr.toInt(16).toByte()
            }
            binding.textViewAsciiPreviewValue.text = String(bytes, StandardCharsets.UTF_8)
        } catch (e: Exception) {
            Log.e("WriteTagFragment", "Error converting hex to ASCII: ${e.message}")
            binding.textViewAsciiPreviewValue.text = getString(R.string.ascii_conversion_error)
        }
    }

    /**
     * Dipanggil saat hierarki tampilan fragment dihancurkan.
     * Membersihkan _binding untuk mencegah memory leak.
     */
    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        /**
         * Factory method untuk membuat instance baru dari fragment ini.
         */
        @JvmStatic
        fun newInstance() = WriteTagFragment()
    }
}
