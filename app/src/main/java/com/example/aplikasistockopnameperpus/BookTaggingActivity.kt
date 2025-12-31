/**
 * @file BookTaggingActivity.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief "Layar Penandaan Buku": Antarmuka utama untuk memasangkan identitas buku ke tag RFID.
 *
 * @description
 * Activity ini merupakan wajah dari fitur "Pair & Write Tag". Layar ini memungkinkan petugas
 * perpustakaan untuk menghubungkan sebuah buku fisik dengan sebuah stiker RFID (Tag).
 *
 * Alur kerja pada layar ini meliputi:
 * 1. Mengidentifikasi buku: Melalui pindaian barcode atau input manual kode item.
 * 2. Mendeteksi Tag RFID: Membaca identitas awal (EPC) dan kode unik pabrikan (TID) dari stiker RFID.
 * 3. Menulis Data: Memasukkan kode identitas buku yang baru ke dalam chip RFID.
 * 4. Verifikasi: Memastikan data berhasil tertulis dan menyimpannya ke database sistem.
 *
 * Layar ini menggunakan "State Machine" yang dikelola oleh [BookTaggingViewModel] untuk memastikan
 * urutan langkah-langkah penandaan dilakukan secara aman dan tidak tumpang tindih.
 */

package com.example.aplikasistockopnameperpus

import android.app.Application
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.view.KeyEvent
import android.view.View
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.aplikasistockopnameperpus.data.database.PairingStatus
import com.example.aplikasistockopnameperpus.databinding.ActivityBookTaggingBinding
import com.example.aplikasistockopnameperpus.data.database.BookMaster
import com.example.aplikasistockopnameperpus.sdk.ChainwaySDKManager
import com.example.aplikasistockopnameperpus.viewmodel.BookTaggingViewModel
import com.example.aplikasistockopnameperpus.viewmodel.TaggingState
import com.example.aplikasistockopnameperpus.data.repository.BookRepository

class BookTaggingActivity : AppCompatActivity() {

    /** Objek untuk mengakses elemen-elemen tampilan di layar. */
    private lateinit var binding: ActivityBookTaggingBinding

    /** Objek pengelola logika (ViewModel) yang dihubungkan dengan Pabrik (Factory). */
    private val viewModel: BookTaggingViewModel by viewModels {
        BookTaggingViewModelFactory(
            application,
            (application as MyApplication).bookRepository,
            (application as MyApplication).sdkManager
        )
    }

    /** Kode tombol fisik pemicu (pelatuk) pada perangkat hardware. */
    private val TRIGGER_KEY_MAIN = 293
    private val TRIGGER_KEY_BACKUP = 139

    /**
     * Dipanggil saat layar pertama kali dibuat.
     * Menyiapkan tampilan awal dan mulai mendengarkan perubahan data dari ViewModel.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityBookTaggingBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupUIListeners() // Menyiapkan tombol-tombol di layar
        observeViewModel() // Memantau perubahan data/status

        // Reset proses ke awal jika aplikasi baru dibuka
        if (savedInstanceState == null && viewModel.taggingState.value == TaggingState.IDLE) {
            viewModel.clearProcessAndPrepareForNext()
        }
        Log.d(TAG, "onCreate completed. Initial State: ${viewModel.taggingState.value}")
    }

    /**
     * Menangkap penekanan tombol fisik (pelatuk) pada perangkat.
     * Tombol ini berfungsi sebagai pengganti tombol "Scan" atau "Mulai" di layar.
     */
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (event == null) return super.onKeyDown(keyCode, event)

        if (keyCode == TRIGGER_KEY_MAIN || keyCode == TRIGGER_KEY_BACKUP) {
            if (event.repeatCount == 0) {
                Log.d(TAG, "Tombol fisik ditekan (keyCode: $keyCode), memanggil onPhysicalTriggerPressed.")
                onPhysicalTriggerPressed()
            }
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    /**
     * Menentukan aksi apa yang harus dilakukan saat tombol fisik ditekan berdasarkan status proses saat ini.
     * Misalnya: Jika di awal, maka nyalakan laser Barcode. Jika buku sudah ketemu, maka mulai baca RFID.
     */
    private fun onPhysicalTriggerPressed() {
        val currentState = viewModel.taggingState.value
        Log.i(TAG, "Physical trigger pressed. Current tagging state: $currentState")

        val isCurrentlyLoading = viewModel.isLoading.value == true
        // Daftar status di mana proses tidak boleh diganggu oleh tombol fisik
        val isUninterruptibleState = currentState in listOf(
            TaggingState.BOOK_SEARCHING,
            TaggingState.READING_INITIAL_EPC,
            TaggingState.READING_TID_WITH_FILTER,
            TaggingState.WRITING_EPC,
            TaggingState.SAVING_TO_DB
        )

        if (isCurrentlyLoading || isUninterruptibleState) {
            showToast(getString(R.string.toast_operation_in_progress))
            return
        }

        when (currentState) {
            TaggingState.IDLE,
            TaggingState.ERROR_BOOK_NOT_FOUND,
            TaggingState.PROCESS_SUCCESS -> {
                // Tahap Awal: Lakukan Scan Barcode buku
                viewModel.triggerBarcodeScan()
            }
            TaggingState.BOOK_FOUND_UNTAGGED,
            TaggingState.BOOK_FOUND_ALREADY_TAGGED -> {
                // Tahap Kedua: Buku ketemu, mulailah mencari sinyal RFID
                viewModel.userRequestsStartTaggingProcess()
            }
            TaggingState.EPC_CONFIRMED_AWAITING_WRITE -> {
                // Tahap Ketiga: RFID cocok, lakukan penulisan data ke Tag
                viewModel.userConfirmsWriteOperation()
            }
            TaggingState.PROCESS_FAILED,
            TaggingState.ERROR_SDK,
            TaggingState.ERROR_CONVERSION -> {
                // Tahap Pemulihan: Coba lagi proses pindaian
                if (viewModel.currentBook.value != null) {
                    showToast(getString(R.string.toast_retrying_process))
                    viewModel.userRequestsStartTaggingProcess()
                } else {
                    viewModel.triggerBarcodeScan()
                }
            }
            else -> {
                showToast(getString(R.string.toast_action_not_available_for_state, currentState.toString()))
            }
        }
    }

    /**
     * Menghubungkan setiap tombol di layar dengan fungsinya masing-masing.
     */
    private fun setupUIListeners() {
        // Mendengarkan ketikan manual pada kolom Kode Item
        binding.editTextItemCode.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {}
        })

        // Tombol Scan Barcode (ikon barcode)
        binding.buttonScanBarcode.setOnClickListener {
            Log.d(TAG, "Tombol UI Scan Barcode diklik.")
            if (viewModel.isLoading.value == true ||
                viewModel.taggingState.value in listOf(
                    TaggingState.BOOK_SEARCHING,
                    TaggingState.READING_INITIAL_EPC,
                    TaggingState.READING_TID_WITH_FILTER,
                    TaggingState.WRITING_EPC
                )
            ) {
                showToast(getString(R.string.toast_operation_in_progress))
                return@setOnClickListener
            }
            viewModel.triggerBarcodeScan()
        }

        // Tombol Aksi Utama (Mulai / Tulis / Coba Lagi)
        binding.buttonStartTagging.setOnClickListener {
            if (viewModel.isLoading.value == true) {
                showToast(getString(R.string.toast_operation_in_progress))
                return@setOnClickListener
            }
            handleMainActionButtonClick()
        }

        // Tombol Bersihkan (Clear)
        binding.buttonClear.setOnClickListener {
            val currentState = viewModel.taggingState.value
            if (viewModel.currentBook.value == null ||
                currentState == TaggingState.IDLE ||
                currentState == TaggingState.PROCESS_SUCCESS ||
                currentState == TaggingState.PROCESS_FAILED ||
                currentState == TaggingState.ERROR_BOOK_NOT_FOUND ||
                currentState == TaggingState.ERROR_SDK ||
                currentState == TaggingState.ERROR_CONVERSION
            ) {
                viewModel.clearProcessAndPrepareForNext()
            } else {
                showClearConfirmationDialog()
            }
        }

        // Tombol Batalkan (Cancel)
        binding.buttonCancel.setOnClickListener {
            viewModel.cancelCurrentOperation()
        }
    }

    /**
     * Mengatur logika ketika tombol besar di bagian bawah (Start Tagging) ditekan.
     * Tombol ini dinamis dan berubah fungsinya sesuai dengan [TaggingState].
     */
    private fun handleMainActionButtonClick() {
        val currentState = viewModel.taggingState.value
        val isCurrentlyLoading = viewModel.isLoading.value == true
        val isUninterruptibleState = currentState in listOf(
            TaggingState.BOOK_SEARCHING,
            TaggingState.READING_INITIAL_EPC,
            TaggingState.READING_TID_WITH_FILTER,
            TaggingState.WRITING_EPC,
            TaggingState.SAVING_TO_DB
        )

        if (isCurrentlyLoading || isUninterruptibleState) {
            showToast(getString(R.string.toast_operation_in_progress))
            return
        }

        when (currentState) {
            TaggingState.BOOK_FOUND_UNTAGGED, TaggingState.BOOK_FOUND_ALREADY_TAGGED -> {
                viewModel.userRequestsStartTaggingProcess()
            }
            TaggingState.EPC_CONFIRMED_AWAITING_WRITE -> {
                viewModel.userConfirmsWriteOperation()
            }
            TaggingState.PROCESS_FAILED, TaggingState.ERROR_SDK, TaggingState.ERROR_CONVERSION -> {
                if (viewModel.currentBook.value != null) {
                    showToast(getString(R.string.toast_retrying_process))
                    viewModel.userRequestsStartTaggingProcess()
                } else {
                    showToast(getString(R.string.toast_no_book_to_retry))
                }
            }
            else -> {
                showToast(getString(R.string.toast_action_not_available_for_state, currentState.toString()))
            }
        }
    }

    /**
     * Memunculkan kotak dialog konfirmasi sebelum menghapus data yang sedang diproses di layar.
     */
    private fun showClearConfirmationDialog() {
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.dialog_title_confirm_clear))
            .setMessage(getString(R.string.dialog_message_confirm_clear))
            .setPositiveButton(getString(R.string.dialog_button_yes_clear)) { _, _ ->
                viewModel.clearProcessAndPrepareForNext()
            }
            .setNegativeButton(getString(R.string.dialog_button_cancel), null)
            .show()
    }

    /**
     * Menghubungkan tampilan layar dengan aliran data dari ViewModel.
     * Memastikan layar selalu memperbarui informasinya secara otomatis.
     */
    private fun observeViewModel() {
        // Pantau status proses saat ini
        viewModel.taggingState.observe(this) { state ->
            updateUIBasedOnTaggingState(state)
        }

        // Pantau data buku yang ditemukan
        viewModel.currentBook.observe(this) { book ->
            displayBookDetails(book)
        }

        // Pantau kode identitas (EPC) yang terbaca dari Tag RFID
        viewModel.displayedEpc.observe(this) { epc ->
            binding.textViewScannedEpcValue.text = epc ?: ""
        }

        // Pantau kode unik pabrikan (TID) yang terbaca dari Tag RFID
        viewModel.displayedTid.observe(this) { tid ->
            binding.textViewScannedTidValue.text = tid ?: ""
        }

        // Pantau pesan petunjuk/status sistem
        viewModel.statusMessage.observe(this) { message ->
            binding.textViewProcessStatus.text = message ?: getString(R.string.status_ready)
            message?.let {
                // Menampilkan Toast hanya untuk pesan-pesan penting tertentu
                if (it.startsWith(getString(R.string.confirm_write_tag_prefix_toast)) ||
                    it.contains(getString(R.string.successfully_saved_indicator_toast), ignoreCase = true) ||
                    it.contains(getString(R.string.error_indicator_toast), ignoreCase = true) ||
                    it.contains(getString(R.string.failed_indicator_toast), ignoreCase = true) ||
                    it.contains(getString(R.string.timeout_indicator_toast), ignoreCase = true) ||
                    it.contains(getString(R.string.not_found_indicator_toast), ignoreCase = true)) {

                    val duration = if (it.startsWith(getString(R.string.confirm_write_tag_prefix_toast)) ||
                        it.contains(getString(R.string.successfully_saved_indicator_toast))) {
                        Toast.LENGTH_LONG
                    } else {
                        Toast.LENGTH_SHORT
                    }
                    showToast(it, duration)
                }
            }
        }
    }

    /**
     * Memperbarui visual antarmuka (tombol, warna, loading) berdasarkan [TaggingState].
     * Fungsi ini memastikan elemen-elemen UI hanya aktif pada saat yang tepat.
     */
    private fun updateUIBasedOnTaggingState(state: TaggingState?) {
        Log.i(TAG, "Memperbarui UI untuk state: $state.")

        // Pengaturan Awal (Default)
        binding.editTextItemCode.isEnabled = true
        binding.buttonScanBarcode.isEnabled = true
        binding.buttonStartTagging.visibility = View.GONE
        binding.buttonStartTagging.text = getString(R.string.button_default_action)
        binding.buttonStartTagging.isEnabled = false
        binding.buttonClear.isEnabled = true
        binding.buttonCancel.isEnabled = false

        binding.textViewScannedTidLabel.visibility = View.GONE
        binding.textViewScannedTidValue.visibility = View.GONE
        binding.textViewScannedEpcLabel.visibility = View.GONE
        binding.textViewScannedEpcValue.visibility = View.GONE
        binding.textViewScannedEpcLabel.text = getString(R.string.label_epc_scanned_on_tag)

        // Menentukan kapan lingkaran loading (ProgressBar) harus muncul
        val showProgressBar = viewModel.isLoading.value == true ||
                state in listOf(
            TaggingState.BOOK_SEARCHING,
            TaggingState.READING_INITIAL_EPC,
            TaggingState.READING_TID_WITH_FILTER,
            TaggingState.WRITING_EPC,
            TaggingState.SAVING_TO_DB
        )
        binding.progressBarTagging.visibility = if (showProgressBar) View.VISIBLE else View.GONE
        if (showProgressBar) binding.buttonCancel.isEnabled = true

        when (state) {
            TaggingState.IDLE -> {
                binding.layoutBookDetails.visibility = View.GONE
                binding.editTextItemCode.text = null
                binding.editTextItemCode.requestFocus()
            }
            TaggingState.BOOK_SEARCHING -> {
                binding.editTextItemCode.isEnabled = false
                binding.buttonScanBarcode.isEnabled = false
                binding.buttonClear.isEnabled = false
                binding.layoutBookDetails.visibility = View.GONE
            }
            TaggingState.BOOK_FOUND_UNTAGGED -> {
                binding.layoutBookDetails.visibility = View.VISIBLE
                binding.editTextItemCode.isEnabled = false
                binding.buttonScanBarcode.isEnabled = false
                binding.buttonStartTagging.visibility = View.VISIBLE
                binding.buttonStartTagging.isEnabled = true
                binding.buttonStartTagging.text = getString(R.string.button_start_tagging_process_untagged)
                binding.buttonCancel.isEnabled = true
            }
            TaggingState.BOOK_FOUND_ALREADY_TAGGED -> {
                binding.layoutBookDetails.visibility = View.VISIBLE
                binding.editTextItemCode.isEnabled = false
                binding.buttonScanBarcode.isEnabled = false
                binding.buttonStartTagging.visibility = View.VISIBLE
                binding.buttonStartTagging.isEnabled = true
                binding.buttonStartTagging.text = getString(R.string.button_reprocess_tag)
                binding.buttonCancel.isEnabled = true
            }
            TaggingState.READING_INITIAL_EPC -> {
                binding.layoutBookDetails.visibility = View.VISIBLE
                binding.editTextItemCode.isEnabled = false
                binding.buttonScanBarcode.isEnabled = false
                binding.buttonStartTagging.visibility = View.VISIBLE
                binding.buttonStartTagging.isEnabled = false
                binding.buttonStartTagging.text = getString(R.string.button_reading_initial_epc)
                binding.buttonCancel.isEnabled = true
            }
            TaggingState.READING_TID_WITH_FILTER -> {
                binding.layoutBookDetails.visibility = View.VISIBLE
                binding.editTextItemCode.isEnabled = false
                binding.buttonScanBarcode.isEnabled = false
                binding.buttonStartTagging.visibility = View.VISIBLE
                binding.buttonStartTagging.isEnabled = false
                binding.buttonStartTagging.text = getString(R.string.button_reading_tid_with_filter)

                binding.textViewScannedEpcLabel.visibility = View.VISIBLE
                binding.textViewScannedEpcLabel.text = getString(R.string.label_epc_initial_read)
                binding.textViewScannedEpcValue.visibility = View.VISIBLE
                binding.buttonCancel.isEnabled = true
            }
            TaggingState.EPC_CONFIRMED_AWAITING_WRITE -> {
                binding.layoutBookDetails.visibility = View.VISIBLE
                binding.textViewScannedTidLabel.visibility = View.VISIBLE
                binding.textViewScannedTidValue.visibility = View.VISIBLE
                binding.textViewScannedEpcLabel.visibility = View.VISIBLE
                binding.textViewScannedEpcLabel.text = getString(R.string.label_epc_current_on_tag)
                binding.textViewScannedEpcValue.visibility = View.VISIBLE

                binding.editTextItemCode.isEnabled = false
                binding.buttonScanBarcode.isEnabled = false
                binding.buttonStartTagging.visibility = View.VISIBLE
                binding.buttonStartTagging.isEnabled = true
                binding.buttonStartTagging.text = getString(R.string.button_confirm_write_tag)
                binding.buttonCancel.isEnabled = true
            }
            TaggingState.WRITING_EPC -> {
                binding.layoutBookDetails.visibility = View.VISIBLE
                binding.textViewScannedTidLabel.visibility = View.VISIBLE
                binding.textViewScannedTidValue.visibility = View.VISIBLE
                binding.textViewScannedEpcLabel.visibility = View.VISIBLE
                binding.textViewScannedEpcLabel.text = getString(R.string.label_epc_target_to_write)
                binding.textViewScannedEpcValue.visibility = View.VISIBLE

                binding.editTextItemCode.isEnabled = false
                binding.buttonScanBarcode.isEnabled = false
                binding.buttonStartTagging.visibility = View.VISIBLE
                binding.buttonStartTagging.isEnabled = false
                binding.buttonStartTagging.text = getString(R.string.button_writing_to_tag)
                binding.buttonCancel.isEnabled = true
            }
            TaggingState.SAVING_TO_DB -> {
                binding.layoutBookDetails.visibility = View.VISIBLE
                binding.textViewScannedTidLabel.visibility = View.VISIBLE
                binding.textViewScannedTidValue.visibility = View.VISIBLE
                binding.textViewScannedEpcLabel.visibility = View.VISIBLE
                binding.textViewScannedEpcLabel.text = getString(R.string.label_epc_newly_written)
                binding.textViewScannedEpcValue.visibility = View.VISIBLE

                binding.editTextItemCode.isEnabled = false
                binding.buttonScanBarcode.isEnabled = false
                binding.buttonStartTagging.visibility = View.GONE
                binding.buttonCancel.isEnabled = false
            }
            TaggingState.PROCESS_SUCCESS -> {
                binding.layoutBookDetails.visibility = View.VISIBLE
                binding.textViewScannedTidLabel.visibility = View.VISIBLE
                binding.textViewScannedTidValue.visibility = View.VISIBLE
                binding.textViewScannedEpcLabel.visibility = View.VISIBLE
                binding.textViewScannedEpcLabel.text = getString(R.string.label_epc_newly_written)
                binding.textViewScannedEpcValue.visibility = View.VISIBLE

                binding.editTextItemCode.isEnabled = true
                binding.buttonScanBarcode.isEnabled = true
                binding.buttonStartTagging.visibility = View.GONE
                binding.editTextItemCode.text = null
                binding.editTextItemCode.requestFocus()
                binding.buttonCancel.isEnabled = false
            }
            TaggingState.PROCESS_FAILED, TaggingState.ERROR_SDK, TaggingState.ERROR_CONVERSION -> {
                val bookExists = viewModel.currentBook.value != null
                binding.editTextItemCode.isEnabled = !bookExists
                binding.buttonScanBarcode.isEnabled = !bookExists
                binding.buttonStartTagging.visibility = if (bookExists) View.VISIBLE else View.GONE
                binding.buttonStartTagging.isEnabled = bookExists
                binding.buttonStartTagging.text = if (bookExists) getString(R.string.button_retry_process) else getString(R.string.button_default_action)

                binding.layoutBookDetails.visibility = if (bookExists) View.VISIBLE else View.GONE
                binding.buttonCancel.isEnabled = true
            }
            TaggingState.ERROR_BOOK_NOT_FOUND -> {
                binding.layoutBookDetails.visibility = View.GONE
                binding.editTextItemCode.isEnabled = true
                binding.buttonScanBarcode.isEnabled = true
                binding.buttonStartTagging.visibility = View.GONE
                binding.buttonCancel.isEnabled = true
            }
            null -> {
                binding.layoutBookDetails.visibility = View.GONE
                binding.editTextItemCode.isEnabled = true
                binding.buttonScanBarcode.isEnabled = true
                binding.buttonCancel.isEnabled = false
            }
        }

        // Logika penguncian tombol Bersihkan (Clear) agar tidak mengganggu proses kritis
        val isCriticalProcessActive = state in listOf(
            TaggingState.BOOK_SEARCHING,
            TaggingState.READING_INITIAL_EPC,
            TaggingState.READING_TID_WITH_FILTER,
            TaggingState.WRITING_EPC,
            TaggingState.SAVING_TO_DB
        )
        binding.buttonClear.isEnabled = !isCriticalProcessActive
    }

    /**
     * Menampilkan rincian data buku (Judul, Status, EPC lama) pada kartu informasi di layar.
     * @param book Objek data buku dari database.
     */
    private fun displayBookDetails(book: BookMaster?) {
        if (book != null) {
            binding.layoutBookDetails.visibility = View.VISIBLE
            binding.textViewBookTitle.text = book.title
            binding.textViewItemCodeValue.text = book.itemCode

            val statusText = when (book.pairingStatus) {
                PairingStatus.NOT_PAIRED -> getString(R.string.status_pairing_not_paired)
                PairingStatus.PAIRING_PENDING -> getString(R.string.status_pairing_pending)
                PairingStatus.PAIRED_WRITE_PENDING -> getString(R.string.status_pairing_write_pending)
                PairingStatus.PAIRED_WRITE_SUCCESS -> getString(R.string.status_pairing_write_success)
                PairingStatus.PAIRED_WRITE_FAILED -> getString(R.string.status_pairing_write_failed)
                PairingStatus.PAIRING_FAILED -> getString(R.string.status_pairing_failed)
            }
            binding.textViewCurrentRfidStatus.text = statusText
            binding.textViewCurrentRfidTag.text = book.rfidTagHex ?: getString(R.string.status_no_rfid_data)
            binding.textViewCurrentTid.text = book.tid ?: getString(R.string.status_no_tid_data)
        } else {
            binding.layoutBookDetails.visibility = View.GONE
            binding.textViewItemCodeValue.text = ""
            binding.textViewCurrentRfidStatus.text = ""
            binding.textViewCurrentRfidTag.text = ""
            binding.textViewCurrentTid.text = ""
        }

        // Membersihkan tampilan nilai EPC/TID sementara jika sedang tidak dalam proses pindaian tag
        if (viewModel.taggingState.value !in listOf(
                TaggingState.READING_TID_WITH_FILTER,
                TaggingState.EPC_CONFIRMED_AWAITING_WRITE,
                TaggingState.WRITING_EPC,
                TaggingState.SAVING_TO_DB,
                TaggingState.PROCESS_SUCCESS
            )
        ) {
            binding.textViewScannedTidValue.text = ""
            binding.textViewScannedEpcValue.text = ""
        }
    }

    /**
     * Menampilkan pesan pemberitahuan singkat (Toast) di layar.
     */
    private fun showToast(message: String, duration: Int = Toast.LENGTH_SHORT) {
        Toast.makeText(this, message, duration).show()
    }

    /**
     * Pabrik (Factory) untuk merakit BookTaggingViewModel.
     * Dibutuhkan karena ViewModel ini memerlukan koneksi ke database dan alat hardware.
     */
    @Suppress("UNCHECKED_CAST")
    class BookTaggingViewModelFactory(
        private val application: Application,
        private val bookRepository: BookRepository,
        private val sdkManager: ChainwaySDKManager
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(BookTaggingViewModel::class.java)) {
                return BookTaggingViewModel(application, bookRepository, sdkManager) as T
            }
            throw IllegalArgumentException("Kelas ViewModel tidak dikenal.")
        }
    }

    companion object {
        private const val TAG = "BookTaggingActivity"
    }

    /**
     * Dipanggil saat layar dijeda (onPause).
     * Secara otomatis menghentikan segala aktivitas alat hardware demi keamanan.
     */
    override fun onPause() {
        super.onPause()
        Log.d(TAG, "onPause called.")
        val currentTaggingState = viewModel.taggingState.value
        if (viewModel.isLoading.value == true || currentTaggingState in listOf(
                TaggingState.BOOK_SEARCHING,
                TaggingState.READING_INITIAL_EPC,
                TaggingState.READING_TID_WITH_FILTER,
                TaggingState.WRITING_EPC
            )) {
            Log.i(TAG, "onPause: Membatalkan operasi hardware yang sedang aktif.")
            viewModel.cancelCurrentOperation()
        }
    }

    /**
     * Pembersihan saat layar ditutup.
     */
    override fun onDestroy() {
        super.onDestroy()
        Log.d(TAG, "onDestroy called.")
    }
}
