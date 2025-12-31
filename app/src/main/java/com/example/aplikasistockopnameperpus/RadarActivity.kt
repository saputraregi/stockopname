/**
 * @file RadarActivity.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief "Mata Visual" Pelacakan: Antarmuka radar untuk melacak keberadaan tag RFID.
 *
 * @description
 * Activity ini bertugas sebagai wajah dari fitur "Radar RFID". Layar ini memungkinkan pengguna
 * untuk melacak posisi buku secara visual melalui tampilan radar yang dinamis.
 *
 * Fitur utama:
 * 1. Visualisasi Radar: Menampilkan titik-titik lokasi tag RFID di sekitar alat.
 * 2. Pencarian Target: Memungkinkan pengguna memilih buku tertentu dari daftar atau mengetikkan EPC.
 * 3. Indikator Arah: Menampilkan panah penunjuk arah dan sudut jika target spesifik ditemukan.
 * 4. Kontrol Jarak: Mengatur sensitivitas jangkauan radar melalui slider (SeekBar).
 * 5. Integrasi Tombol Fisik: Menggunakan tombol pemicu pada perangkat untuk mulai/berhenti melacak.
 *
 * Seluruh data deteksi dikelola oleh [RadarViewModel] dan digambarkan secara real-time pada
 * komponen kustom [RadarView].
 */

package com.example.aplikasistockopnameperpus

import android.os.Bundle
import android.util.Log
import android.view.KeyEvent
import android.view.MenuItem
import android.view.View
import android.widget.SeekBar
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import com.example.aplikasistockopnameperpus.databinding.ActivityRadarBinding
import com.example.aplikasistockopnameperpus.fragment.SelectTagDialogFragment
import com.example.aplikasistockopnameperpus.viewmodel.RadarViewModel

/**
 * Kelas UI utama yang mengelola tampilan dan interaksi fitur Radar.
 */
class RadarActivity : AppCompatActivity(), SelectTagDialogFragment.OnTagSelectedListener {

    /** Objek untuk mengakses elemen tampilan di layar (Binding). */
    private lateinit var binding: ActivityRadarBinding

    /** Objek pengelola logika Radar (ViewModel). */
    private val radarViewModel: RadarViewModel by viewModels()

    companion object {
        /** Label identitas untuk catatan log sistem. */
        private const val TAG = "RadarActivity"
        /** Kode tombol fisik pemicu pindaian (Utama). */
        private const val TRIGGER_KEY_MAIN = 293
        /** Kode tombol fisik pemicu pindaian (Cadangan). */
        private const val TRIGGER_KEY_BACKUP = 139
    }

    /**
     * Dipanggil saat layar pertama kali dibuat.
     * Menyiapkan tampilan, toolbar, dan mulai pemantauan data.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRadarBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupToolbar()
        setupListeners()
        observeViewModel()
    }

    /**
     * Menyiapkan bagian atas layar (Toolbar) termasuk tombol kembali.
     */
    private fun setupToolbar() {
        setSupportActionBar(binding.toolbarRadar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
    }

    /**
     * Menyiapkan pendengar (listener) untuk setiap interaksi tombol dan slider di layar.
     */
    private fun setupListeners() {
        // Tombol untuk membuka daftar buku yang sudah terpasang RFID
        binding.buttonSelectTagFromListRadar.setOnClickListener {
            showSelectTagDialog()
        }

        // Tombol untuk memulai proses pelacakan radar
        binding.buttonStartRadar.setOnClickListener {
            val targetEpcFromInput = binding.editTextEpcTargetRadar.text.toString().trim().uppercase()
            radarViewModel.setTargetEpc(targetEpcFromInput.ifEmpty { null })
            radarViewModel.startTracking(this)
        }

        // Tombol untuk menghentikan proses pelacakan
        binding.buttonStopRadar.setOnClickListener {
            radarViewModel.stopTracking()
        }

        // Slider untuk mengatur jangkauan atau sensitivitas jarak radar
        binding.seekBarSearchRangeRadar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {}
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                seekBar?.let {
                    Log.d(TAG, "SeekBar dilepas pada posisi: ${it.progress}")
                    radarViewModel.setSearchParameter(it.progress)
                }
            }
        })
    }

    /**
     * Menghubungkan tampilan layar dengan aliran data dari ViewModel.
     * Memastikan radar dan indikator arah diperbarui secara otomatis.
     */
    private fun observeViewModel() {
        // Memantau perubahan kode target (EPC) yang ingin dicari
        radarViewModel.targetEpcForRadar.observe(this) { epc ->
            if (binding.editTextEpcTargetRadar.text.toString() != (epc ?: "")) {
                binding.editTextEpcTargetRadar.setText(epc ?: "")
            }
        }

        // Memantau apakah radar sedang aktif melacak atau diam
        radarViewModel.isTracking.observe(this) { isTracking ->
            binding.buttonStartRadar.isEnabled = !isTracking
            binding.buttonStopRadar.isEnabled = isTracking
            binding.buttonSelectTagFromListRadar.isEnabled = !isTracking
            binding.editTextEpcTargetRadar.isEnabled = !isTracking
            binding.seekBarSearchRangeRadar.isEnabled = !isTracking

            if (isTracking) {
                binding.radarView.startRadarAnimation()
                val currentTarget = radarViewModel.targetEpcForRadar.value
                val currentProgress = radarViewModel.searchRangeProgress.value ?: binding.seekBarSearchRangeRadar.progress

                // Memperbarui teks status di bawah radar
                binding.textViewRadarStatus.text = if (currentTarget.isNullOrBlank()) {
                    if (currentProgress == 0) getString(R.string.status_radar_searching_all)
                    else getString(R.string.status_radar_idle_no_target_set_but_specific_range)
                } else {
                    getString(R.string.status_radar_searching_epc, currentTarget)
                }
            } else {
                binding.radarView.stopRadarAnimation()
                binding.radarView.clearPanel()
                binding.textViewRadarStatus.text = getString(R.string.status_radar_idle)
            }
        }

        // Memantau daftar tag yang berhasil ditangkap oleh sensor alat
        radarViewModel.detectedTags.observe(this) { tags ->
            Log.d(TAG, "Menerima ${tags.size} tag untuk ditampilkan di radar.")

            val targetEpc = radarViewModel.targetEpcForRadar.value
            binding.radarView.bindingData(tags, targetEpc)

            if (targetEpc.isNullOrEmpty()) {
                binding.imageViewArrow.visibility = View.INVISIBLE
                binding.textViewAngle.text = ""
                return@observe
            }

            // Mencari apakah target spesifik ada di dalam daftar tangkapan sensor
            val targetTag = tags.find { it.epc.equals(targetEpc, ignoreCase = true) }

            if (targetTag != null) {
                // Menghitung sudut untuk memutar gambar panah penunjuk
                val rawAngle = targetTag.uiAngle
                val canvasAngle = rawAngle - 180

                binding.imageViewArrow.visibility = View.VISIBLE
                binding.imageViewArrow.rotation = canvasAngle.toFloat() + 90f
                binding.textViewAngle.text = getString(R.string.angle_display_format, canvasAngle)

                // Mengatur ukuran panah (semakin dekat, semakin besar)
                val scale = 1.0f + (targetTag.distanceValue / 100.0f)
                binding.imageViewArrow.scaleX = scale
                binding.imageViewArrow.scaleY = scale
            } else {
                // Sembunyikan panah jika target tidak terdeteksi dalam pindaian terakhir
                binding.imageViewArrow.visibility = View.INVISIBLE
            }
        }

        // Memantau pesan pemberitahuan (Toast)
        radarViewModel.toastMessage.observe(this) { message ->
            message?.let {
                Toast.makeText(this, it, Toast.LENGTH_SHORT).show()
                radarViewModel.clearToastMessage()
            }
        }

        // Sinkronisasi posisi slider (SeekBar) dengan data ViewModel
        radarViewModel.searchRangeProgress.observe(this) { progress ->
            if (binding.seekBarSearchRangeRadar.progress != progress) {
                binding.seekBarSearchRangeRadar.progress = progress
            }
        }
    }

    /**
     * Menangkap penekanan tombol fisik (pelatuk) pada perangkat hardware.
     */
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (event == null) return super.onKeyDown(keyCode, event)

        if (keyCode == TRIGGER_KEY_MAIN || keyCode == TRIGGER_KEY_BACKUP) {
            if (event.repeatCount == 0) {
                Log.i(TAG, "Tombol fisik (pelatuk) ditekan.")
                handlePhysicalTriggerPress()
            }
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    /**
     * Logika pengoperasian radar melalui tombol fisik (Mulai jika mati, Berhenti jika nyala).
     */
    private fun handlePhysicalTriggerPress() {
        if (radarViewModel.isTracking.value == true) {
            radarViewModel.stopTracking()
        } else {
            val targetEpcFromInput = binding.editTextEpcTargetRadar.text.toString().trim().uppercase()
            radarViewModel.setTargetEpc(targetEpcFromInput.ifEmpty { null })
            radarViewModel.startTracking(this.applicationContext)
        }
    }

    /**
     * Memunculkan kotak dialog untuk memilih buku dari daftar yang sudah terdaftar RFID-nya.
     */
    private fun showSelectTagDialog() {
        val dialogFragment = SelectTagDialogFragment.newInstance()
        dialogFragment.listener = this
        dialogFragment.show(supportFragmentManager, SelectTagDialogFragment.TAG)
    }

    /**
     * Dipanggil setelah pengguna memilih satu buku dari kotak dialog.
     * @param selectedEpc Kode EPC buku yang dipilih.
     */
    override fun onTagSelected(selectedEpc: String) {
        radarViewModel.setTargetEpc(selectedEpc)
        Toast.makeText(this, getString(R.string.toast_epc_selected, selectedEpc), Toast.LENGTH_SHORT).show()
    }

    /**
     * Menangani aksi saat tombol navigasi di toolbar ditekan.
     */
    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            onBackPressedDispatcher.onBackPressed()
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    /**
     * Dipanggil saat aplikasi berpindah ke layar lain atau latar belakang.
     * Secara otomatis menghentikan pelacakan radar demi menghemat baterai.
     */
    override fun onPause() {
        super.onPause()
        if (radarViewModel.isTracking.value == true) {
            Log.d(TAG, "Layar dijeda, menghentikan pelacakan radar otomatis.")
            radarViewModel.stopTracking()
        }
    }
}
