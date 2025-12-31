/**
 * @file StreamToPcActivity.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief "Layar Pengirim Data ke PC": Mengelola antarmuka untuk menghubungkan alat ke komputer.
 *
 * @description
 * Activity ini bertindak sebagai panel kendali untuk fitur "Stream ke PC". Fitur ini
 * memungkinkan setiap data buku yang dipindai (RFID/Barcode) dikirimkan secara otomatis
 * ke aplikasi penerima di komputer melalui jaringan Wi-Fi.
 *
 * Fitur utama:
 * 1. Konfigurasi IP: Memasukkan dan menyimpan alamat IP komputer target.
 * 2. Kontrol Koneksi: Tombol tunggal untuk menghubungkan atau memutuskan aliran data.
 * 3. Pemantauan Status: Menampilkan status koneksi real-time (Terhubung/Terputus).
 * 4. persistensi Data: Mengingat alamat IP terakhir yang digunakan demi kenyamanan pengguna.
 *
 * Komunikasi jaringan dijalankan di latar belakang menggunakan [StreamToPcViewModel].
 */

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
 * Kelas UI yang mengelola tampilan fitur pengiriman data ke komputer.
 */
class StreamToPcActivity : AppCompatActivity() {

    /** Objek untuk mengakses elemen tampilan di layar (Binding). */
    private lateinit var binding: ActivityStreamToPcBinding

    /** Objek pengelola logika aliran data (ViewModel). */
    private val viewModel: StreamToPcViewModel by viewModels()

    /**
     * Dipanggil saat layar pertama kali dibuat.
     * Menyiapkan antarmuka, memuat IP terakhir, dan mulai memantau koneksi.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityStreamToPcBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Konfigurasi Toolbar dan tombol kembali
        setSupportActionBar(binding.toolbarStreamToPc)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        binding.toolbarStreamToPc.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }

        // Memuat alamat IP terakhir yang pernah diketik pengguna
        binding.editTextPcIpAddress.setText(getSavedIpAddress())

        observeConnectionStatus() // Memantau perubahan status koneksi
        setupButton()              // Menyiapkan aksi tombol hubungkan
    }

    /**
     * Menghubungkan elemen teks di layar dengan aliran data status dari ViewModel.
     * Memperbarui teks status secara otomatis (misal: "Terhubung ke 192.168.1.10").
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
     * Menyiapkan logika tombol "Hubungkan/Putuskan".
     * Melakukan validasi format alamat IP sebelum mencoba menyambungkan.
     */
    private fun setupButton() {
        binding.buttonConnectToggle.setOnClickListener {
            val status = viewModel.connectionStatus.value

            if (status.startsWith("Terhubung")) {
                // Jika sudah terhubung, maka aksi tombol adalah memutuskan koneksi
                viewModel.disconnect()
            } else {
                // Jika belum terhubung, validasi format IP (harus ada 3 titik dan angka lengkap)
                val ipAddress = binding.editTextPcIpAddress.text.toString()
                if (ipAddress.count { it == '.' } == 3 && ipAddress.split(".").all { it.isNotEmpty() }) {
                    saveIpAddress(ipAddress) // Simpan IP agar tidak perlu mengetik ulang nanti
                    viewModel.connect(ipAddress)
                } else {
                    binding.editTextPcIpAddress.error = "Format alamat IP tidak valid"
                }
            }
        }
    }

    /**
     * Memperbarui tampilan visual tombol dan kolom input berdasarkan status koneksi.
     * @param status Teks status koneksi saat ini.
     */
    private fun updateUiBasedOnStatus(status: String) {
        val isConnected = status.startsWith("Terhubung")

        if (isConnected) {
            // Jika terhubung: Tombol jadi merah (Warning), teks "Putuskan", input IP dikunci
            binding.buttonConnectToggle.text = "Putuskan"
            binding.buttonConnectToggle.backgroundTintList = ContextCompat.getColorStateList(this, R.color.merah_warning)
            binding.editTextPcIpAddress.isEnabled = false
        } else {
            // Jika terputus: Tombol jadi biru (Primary), teks "Hubungkan", input IP dibuka
            binding.buttonConnectToggle.text = "Hubungkan"
            binding.buttonConnectToggle.backgroundTintList = ContextCompat.getColorStateList(this, R.color.design_default_color_primary)
            binding.editTextPcIpAddress.isEnabled = true
        }
    }

    /**
     * Menyimpan alamat IP ke memori internal aplikasi (SharedPreferences).
     * @param ip Alamat IP yang ingin disimpan.
     */
    private fun saveIpAddress(ip: String) {
        val prefs = getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
        prefs.edit().putString("last_pc_ip", ip).apply()
    }

    /**
     * Mengambil alamat IP terakhir yang disimpan.
     * @return Alamat IP string, atau nilai default "192.168.1." jika belum ada.
     */
    private fun getSavedIpAddress(): String {
        val prefs = getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
        return prefs.getString("last_pc_ip", "192.168.1.") ?: "192.168.1."
    }
}
