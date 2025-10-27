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
 * Fragment untuk fungsionalitas menulis dan mengunci tag RFID.
 *
 * Menangani UI untuk membaca EPC target, memasukkan EPC baru, dan memicu operasi
 * tulis atau kunci melalui [ReadWriteTagViewModel].
 *
 * @property _binding Binding untuk layout fragment (nullable).
 * @property binding Versi non-null dari _binding.
 * @property viewModel ViewModel yang di-share dengan activity induk.
 * @property currentTargetEpcForOperations Menyimpan EPC dari tag target yang terakhir dibaca.
 */
class WriteTagFragment : Fragment() {

    private var _binding: FragmentWriteTagBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ReadWriteTagViewModel by activityViewModels()
    private var currentTargetEpcForOperations: String? = null

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentWriteTagBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupListeners()
        setupSpinner()
        observeViewModel()
        previewHexToAscii(binding.editTextNewEpcHex.text.toString())
        disableWriteUI(false)
    }

    /**
     * Mengaktifkan atau menonaktifkan elemen UI terkait operasi tulis.
     * @param disabled `true` untuk menonaktifkan, `false` untuk mengaktifkan.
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

    /** Menginisialisasi listener untuk semua komponen UI yang interaktif. */
    private fun setupListeners() {
        binding.buttonReadTargetTag.setOnClickListener {
            binding.editTextCurrentEpc.setText(getString(R.string.status_membaca_target))
            binding.textViewWriteStatus.text = getString(R.string.status_membaca_tag_target_detail)
            viewModel.readTargetTagForWrite()
        }

        binding.buttonWriteNewEpc.setOnClickListener { attemptWriteNewEpc() }
        binding.buttonLockTag.setOnClickListener { attemptLockTag() }

        binding.editTextNewEpcHex.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val hexInput = s.toString().uppercase()
                previewHexToAscii(hexInput)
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

    /** Memvalidasi input dan mencoba melakukan operasi tulis EPC. */
    private fun attemptWriteNewEpc() {
        val newEpcHex = binding.editTextNewEpcHex.text.toString().uppercase()
        val accessPassword = binding.editTextAccessPassword.text.toString().uppercase()

        if (currentTargetEpcForOperations.isNullOrEmpty() || currentTargetEpcForOperations == getString(R.string.status_membaca_target)) {
            Toast.makeText(requireContext(), getString(R.string.error_read_target_tag_first), Toast.LENGTH_SHORT).show()
            binding.textViewWriteStatus.text = getString(R.string.status_target_epc_undefined)
            return
        }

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

        if (accessPassword.isNotEmpty() && (accessPassword.length != 8 || !accessPassword.all { it.isDigit() || it in 'A'..'F' })) {
            binding.textInputLayoutAccessPassword.error = getString(R.string.error_invalid_password_format_8_hex)
            Toast.makeText(requireContext(), getString(R.string.error_invalid_password_format_8_hex), Toast.LENGTH_SHORT).show()
            return
        } else {
            binding.textInputLayoutAccessPassword.error = null
        }

        binding.textViewWriteStatus.text = getString(R.string.status_writing_new_epc)
        viewModel.writeEpcToTag(currentTargetEpcForOperations!!, newEpcHex, accessPassword.ifEmpty { "00000000" })
    }

    /** Memvalidasi input dan mencoba melakukan operasi penguncian (lock) tag. */
    private fun attemptLockTag() {
        val accessPassword = binding.editTextAccessPassword.text.toString().uppercase()
        val selectedLockTypeItem = binding.spinnerLockType.selectedItem.toString()

        if (currentTargetEpcForOperations.isNullOrEmpty() || currentTargetEpcForOperations == getString(R.string.status_membaca_target)) {
            Toast.makeText(requireContext(), getString(R.string.error_read_target_tag_for_lock), Toast.LENGTH_SHORT).show()
            binding.textViewWriteStatus.text = getString(R.string.status_target_epc_undefined)
            return
        }

        if (accessPassword.length != 8 || !accessPassword.all { it.isDigit() || it in 'A'..'F' }) {
            binding.textInputLayoutAccessPassword.error = getString(R.string.error_invalid_password_format_8_hex)
            Toast.makeText(requireContext(), getString(R.string.error_invalid_access_password_for_lock), Toast.LENGTH_SHORT).show()
            return
        } else {
            binding.textInputLayoutAccessPassword.error = null
        }

        var lockBankInt = -1
        var lockActionInt = -1

        when (selectedLockTypeItem) {
            "User - Lock" -> { 
                lockBankInt = 0
                lockActionInt = 0
            }
            "EPC - Permanent Lock" -> {
                lockBankInt = 2
                lockActionInt = 2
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

        Log.d("WriteTagFragment", "Attempting to lock tag. Target: $currentTargetEpcForOperations, PW: $accessPassword, BankInt: $lockBankInt, ActionInt: $lockActionInt")
        binding.textViewWriteStatus.text = getString(R.string.status_locking_tag)
        viewModel.lockTagMemory(currentTargetEpcForOperations!!, accessPassword, lockBankInt, lockActionInt)
    }

    /** Menginisialisasi spinner untuk tipe kunci (lock type). */
    private fun setupSpinner() {
        binding.spinnerLockType.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val selectedValue = parent?.getItemAtPosition(position).toString()
                Log.d("WriteTagFragment", "Spinner item selected: position $position, value: $selectedValue")
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
    }

    /** Mengamati perubahan data dari [viewModel] dan memperbarui UI. */
    private fun observeViewModel() {
        viewModel.targetTagEpc.observe(viewLifecycleOwner) { epc ->
            currentTargetEpcForOperations = epc
            binding.editTextCurrentEpc.setText(epc ?: getString(R.string.no_tag_found_placeholder))

            if (epc != null && epc != getString(R.string.status_membaca_target)) {
                binding.textViewWriteStatus.text = getString(R.string.target_epc_status, epc)
            } else if (epc == null && binding.editTextCurrentEpc.text.toString() != getString(R.string.status_membaca_target_simple)) {
                binding.textViewWriteStatus.text = getString(R.string.target_epc_not_found_or_failed)
            }
        }

        viewModel.writeStatus.observe(viewLifecycleOwner) { result ->
            val (success, message) = result
            val displayMessage = message ?: (if (success) getString(R.string.operation_successful) else getString(R.string.operation_failed))
            if (isAdded) Toast.makeText(requireContext(), displayMessage, Toast.LENGTH_LONG).show()
            binding.textViewWriteStatus.text = getString(R.string.status_prefix, displayMessage)
            if (success) {
                binding.editTextNewEpcHex.text?.clear()
                previewHexToAscii("")
            }
        }

        viewModel.lockStatus.observe(viewLifecycleOwner) { result ->
            val (success, message) = result
            val displayMessage = message ?: (if (success) getString(R.string.lock_operation_successful) else getString(R.string.lock_operation_failed))
            if (isAdded) Toast.makeText(requireContext(), displayMessage, Toast.LENGTH_LONG).show()
            binding.textViewWriteStatus.text = getString(R.string.status_prefix, displayMessage)
        }
    }

    /** Menampilkan pratinjau ASCII dari string heksadesimal. */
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

    /** Dipanggil saat view dari fragment dihancurkan. */
    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        /** Factory method untuk membuat instance baru dari fragment ini. */
        @JvmStatic
        fun newInstance() = WriteTagFragment()
    }
}
