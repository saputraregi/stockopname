/**
 * @file ReadWriteTagActivity.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief "Layar Operasi Tag RFID": Antarmuka dengan sistem tab untuk membaca dan menulis data ke tag.
 *
 * @description
 * Activity ini bertindak sebagai wadah utama untuk fitur manipulasi tag RFID secara mandiri.
 * Menggunakan sistem Tab ([ViewPager2]), layar ini membagi dua fungsi utama:
 * 1. Read Tag: Untuk melihat isi data EPC dan TID dari tag yang ada di dekat alat.
 * 2. Write Tag: Untuk mengubah atau menulis kode EPC baru ke dalam tag.
 *
 * Fitur utama:
 * - Manajemen Tab: Berpindah antar fungsi baca dan tulis dengan mudah.
 * - Delegasi Tombol Fisik: Menangkap penekanan tombol pelatuk (trigger) alat dan meneruskannya
 *   ke fragment yang sedang aktif (Read atau Write).
 * - Sinkronisasi Status: Memantau kesiapan alat pemindai secara global di seluruh tab.
 * - Keamanan Operasi: Memastikan pemindaian berhenti otomatis jika pengguna keluar dari layar.
 */

package com.example.aplikasistockopnameperpus

import android.os.Bundle
import android.util.Log
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.viewpager2.adapter.FragmentStateAdapter
import androidx.viewpager2.widget.ViewPager2
import com.example.aplikasistockopnameperpus.R
import com.example.aplikasistockopnameperpus.databinding.ActivityReadWriteTagBinding
import com.example.aplikasistockopnameperpus.fragment.ReadTagFragment
import com.example.aplikasistockopnameperpus.fragment.WriteTagFragment
import com.example.aplikasistockopnameperpus.interfaces.PhysicalTriggerListener
import com.example.aplikasistockopnameperpus.viewmodel.ReadWriteTagViewModel
import com.google.android.material.tabs.TabLayoutMediator

/**
 * Activity yang mengelola sistem navigasi tab untuk pembacaan dan penulisan tag RFID.
 */
class ReadWriteTagActivity : AppCompatActivity() {

    /** Objek untuk mengakses elemen tampilan (View Binding). */
    private lateinit var binding: ActivityReadWriteTagBinding

    /** Objek pengelola logika (ViewModel) yang dipakai bersama oleh kedua tab. */
    private val viewModel: ReadWriteTagViewModel by viewModels()

    /** Kode tombol fisik pemicu pindaian utama. */
    private val TRIGGER_KEY_MAIN = 293
    /** Kode tombol fisik pemicu pindaian cadangan. */
    private val TRIGGER_KEY_BACKUP = 139

    /** Judul untuk masing-masing tab yang akan ditampilkan. */
    private val tabTitles by lazy {
        arrayOf(
            getString(R.string.tab_title_read_tag),
            getString(R.string.tab_title_write_tag)
        )
    }

    /** Referensi ke Fragment yang saat ini sedang tampil untuk menangani tombol fisik. */
    private var currentActiveFragment: PhysicalTriggerListener? = null

    /**
     * Dipanggil saat layar pertama kali dibuat.
     * Menyiapkan antarmuka, toolbar, tab, dan pemantauan status alat.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityReadWriteTagBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Konfigurasi Toolbar
        setSupportActionBar(binding.toolbarReadWrite)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = getString(R.string.title_activity_read_write_tag)
        binding.toolbarReadWrite.setNavigationOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }

        setupViewPagerAndTabs()        // Menyiapkan sistem tab
        observeViewModelGlobalStates() // Memantau status alat pemindai
    }

    /**
     * Menangkap penekanan tombol fisik (pelatuk) pada perangkat hardware.
     * Perintah "Scan" akan diteruskan ke fragment yang sedang dibuka oleh pengguna.
     */
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (event == null) return super.onKeyDown(keyCode, event)

        if (keyCode == TRIGGER_KEY_MAIN || keyCode == TRIGGER_KEY_BACKUP) {
            if (event.repeatCount == 0) {
                Log.d("ReadWriteTagActivity", "Tombol fisik ditekan, meneruskan ke tab aktif.")
                // Delegasikan perintah scan ke fragment yang sedang aktif
                currentActiveFragment?.onPhysicalTriggerPressed()
                    ?: Log.w("ReadWriteTagActivity", "Tidak ada fragment aktif untuk menangani tombol.")
            }
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    /**
     * Menyiapkan penggeser layar ([ViewPager2]) dan menghubungkannya dengan label tab ([TabLayout]).
     */
    private fun setupViewPagerAndTabs() {
        val adapter = ViewPagerAdapter(this)
        binding.viewPagerReadWrite.adapter = adapter

        // Mendengarkan perpindahan tab
        binding.viewPagerReadWrite.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                super.onPageSelected(position)
                // Catatan: Fragment akan mendaftarkan dirinya sendiri sebagai 'currentActiveFragment' saat onResume
            }
        })

        // Menghubungkan judul teks dengan masing-masing tab
        TabLayoutMediator(binding.tabLayoutReadWrite, binding.viewPagerReadWrite) { tab, position ->
            tab.text = tabTitles[position]
            val contentDescriptionPrefix = getString(R.string.tab_description_prefix)
            tab.contentDescription = "$contentDescriptionPrefix ${tabTitles[position]}"
        }.attach()
    }

    /**
     * Menentukan fragment mana yang berhak menerima sinyal dari tombol fisik.
     * Fungsi ini dipanggil oleh Fragment (ReadTag/WriteTag) saat mereka aktif di layar.
     *
     * @param listener Objek fragment yang mengimplementasikan [PhysicalTriggerListener].
     */
    fun setActiveTriggerListener(listener: PhysicalTriggerListener?) {
        currentActiveFragment = listener
        Log.d("ReadWriteTagActivity", "Fragment aktif berubah: ${listener?.javaClass?.simpleName}")
    }

    /**
     * Memantau status kesehatan alat pemindai secara global.
     * Memberitahu pengguna jika alat tiba-tiba terputus saat sedang digunakan.
     */
    private fun observeViewModelGlobalStates() {
        viewModel.isReaderReady.observe(this) { isReady ->
            Log.i("ReadWriteTagActivity", "Status Alat: ${if (isReady) "Siap" else "Terputus"}")
            if (!isReady) {
                // Bisa ditambahkan peringatan visual global di sini jika diperlukan
            }
        }
    }

    /**
     * Dipanggil saat aplikasi berpindah ke layar lain atau latar belakang.
     * Secara otomatis menghentikan pindaian RFID terus-menerus demi keamanan dan baterai.
     */
    override fun onPause() {
        super.onPause()
        Log.d("ReadWriteTagActivity", "Layar dijeda, menghentikan operasi pindaian.")
        viewModel.stopContinuousReading()
    }

    /**
     * Pembersihan akhir saat layar dihancurkan.
     */
    override fun onDestroy() {
        super.onDestroy()
        Log.d("ReadWriteTagActivity", "Layar dihancurkan.")
    }

    /**
     * Kelas internal untuk mengelola urutan dan pembuatan Fragment di dalam Tab.
     */
    private inner class ViewPagerAdapter(activity: AppCompatActivity) : FragmentStateAdapter(activity) {
        /** Menentukan jumlah total tab. */
        override fun getItemCount(): Int = tabTitles.size

        /**
         * Membuat instansi fragment baru sesuai dengan posisi tab yang dipilih.
         * @param position Indeks tab (0 untuk Read, 1 untuk Write).
         */
        override fun createFragment(position: Int): Fragment {
            Log.d("ViewPagerAdapter", "Membuat fragment posisi: $position")
            return when (position) {
                0 -> ReadTagFragment.newInstance()  // Tab Baca
                1 -> WriteTagFragment.newInstance() // Tab Tulis
                else -> throw IllegalStateException("Posisi tab tidak ditemukan.")
            }
        }
    }
}
