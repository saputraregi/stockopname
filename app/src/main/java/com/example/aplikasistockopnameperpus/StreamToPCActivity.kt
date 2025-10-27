package com.example.aplikasistockopnameperpus

import android.content.Context
import android.os.Bundle
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.example.aplikasistockopnameperpus.databinding.ActivityStreamToPcBinding
import com.example.aplikasistockopnameperpus.viewmodel.StreamToPcViewModel
import kotlinx.coroutines.launch

/**
 * Activity untuk melakukan streaming data RFID ke PC.
 *
 * Activity ini memungkinkan pengguna untuk:
 * - Memasukkan alamat IP PC tujuan.
 * - Menghubungkan dan memutuskan koneksi ke PC.
 * - Melihat status koneksi.
 *
 * @property binding Binding untuk layout activity_stream_to_pc.
 * @property viewModel ViewModel yang menangani logika bisnis untuk streaming ke PC.
 */
class StreamToPcActivity : AppCompatActivity() {

    private lateinit var binding: ActivityStreamToPcBinding
    private val viewModel: StreamToPcViewModel by viewModels()

    /**
     * Dipanggil saat activity dibuat.
     *
     * @param savedInstanceState State yang disimpan dari instance sebelumnya.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityStreamToPcBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbarStreamToPc)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        binding.toolbarStreamToPc.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }

        binding.editTextPcIpAddress.setText(getSavedIpAddress())

        observeConnectionStatus()
        setupButton()
    }

    /**
     * Mengamati perubahan status koneksi dari [viewModel].
     */
    private fun observeConnectionStatus() {
        lifecycleScope.launch {
            viewModel.connectionStatus.collect { status ->
                binding.textViewStreamStatus.text = status
                updateUiBasedOnStatus(status)
            }
        }
    }

    /**
     * Mengatur listener untuk tombol koneksi.
     */
    private fun setupButton() {
        binding.buttonConnectToggle.setOnClickListener {
            val status = viewModel.connectionStatus.value
            if (status.startsWith("Terhubung")) {
                viewModel.disconnect()
            } else {
                val ipAddress = binding.editTextPcIpAddress.text.toString()
                if (ipAddress.count { it == '.' } == 3 && ipAddress.split(".").all { it.isNotEmpty() }) {
                    saveIpAddress(ipAddress)
                    viewModel.connect(ipAddress)
                } else {
                    binding.editTextPcIpAddress.error = "Format alamat IP tidak valid"
                }
            }
        }
    }

    /**
     * Memperbarui UI berdasarkan status koneksi.
     *
     * @param status Status koneksi saat ini.
     */
    private fun updateUiBasedOnStatus(status: String) {
        val isConnected = status.startsWith("Terhubung")
        if (isConnected) {
            binding.buttonConnectToggle.text = "Putuskan"
            binding.buttonConnectToggle.backgroundTintList = ContextCompat.getColorStateList(this, R.color.merah_warning)
            binding.editTextPcIpAddress.isEnabled = false
        } else {
            binding.buttonConnectToggle.text = "Hubungkan"
            binding.buttonConnectToggle.backgroundTintList = ContextCompat.getColorStateList(this, R.color.design_default_color_primary)
            binding.editTextPcIpAddress.isEnabled = true
        }
    }

    /**
     * Menyimpan alamat IP terakhir yang digunakan.
     *
     * @param ip Alamat IP yang akan disimpan.
     */
    private fun saveIpAddress(ip: String) {
        val prefs = getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
        prefs.edit().putString("last_pc_ip", ip).apply()
    }

    /**
     * Mengambil alamat IP terakhir yang disimpan.
     *
     * @return Alamat IP yang disimpan, atau default jika tidak ada.
     */
    private fun getSavedIpAddress(): String {
        val prefs = getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
        return prefs.getString("last_pc_ip", "192.168.1.") ?: "192.168.1."
    }
}
