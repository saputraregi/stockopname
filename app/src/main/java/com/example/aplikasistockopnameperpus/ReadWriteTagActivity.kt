package com.example.aplikasistockopnameperpus

import android.os.Bundle
import android.util.Log
import android.view.KeyEvent // Pastikan import ini ada
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.viewpager2.adapter.FragmentStateAdapter
import androidx.viewpager2.widget.ViewPager2 // Pastikan import ini ada
import com.example.aplikasistockopnameperpus.R
import com.example.aplikasistockopnameperpus.databinding.ActivityReadWriteTagBinding
import com.example.aplikasistockopnameperpus.fragment.ReadTagFragment
import com.example.aplikasistockopnameperpus.fragment.WriteTagFragment
import com.example.aplikasistockopnameperpus.interfaces.PhysicalTriggerListener // Pastikan path interface benar
import com.example.aplikasistockopnameperpus.viewmodel.ReadWriteTagViewModel
import com.google.android.material.tabs.TabLayoutMediator

/**
 * Activity yang menjadi host untuk [ReadTagFragment] dan [WriteTagFragment].
 *
 * Menggunakan ViewPager2 dan TabLayout untuk navigasi antar fragment.
 * Bertanggung jawab untuk mendelegasikan event penekanan tombol fisik (trigger)
 * ke fragment yang sedang aktif.
 */
class ReadWriteTagActivity : AppCompatActivity() {

    private lateinit var binding: ActivityReadWriteTagBinding
    private val viewModel: ReadWriteTagViewModel by viewModels()

    private val TRIGGER_KEY_MAIN = 293
    private val TRIGGER_KEY_BACKUP = 139

    private val tabTitles by lazy {
        arrayOf(
            getString(R.string.tab_title_read_tag),
            getString(R.string.tab_title_write_tag)
        )
    }

    /** Menyimpan referensi ke fragment yang aktif saat ini yang mengimplementasikan [PhysicalTriggerListener]. */
    private var currentActiveFragment: PhysicalTriggerListener? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityReadWriteTagBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbarReadWrite)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = getString(R.string.title_activity_read_write_tag)
        binding.toolbarReadWrite.setNavigationOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }

        setupViewPagerAndTabs()
        observeViewModelGlobalStates()
    }

    /**
     * Menangani event penekanan tombol.
     * Jika tombol trigger fisik ditekan, event akan diteruskan ke fragment yang aktif.
     */
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (event == null) return super.onKeyDown(keyCode, event)

        if (keyCode == TRIGGER_KEY_MAIN || keyCode == TRIGGER_KEY_BACKUP) {
            if (event.repeatCount == 0) {
                Log.d("ReadWriteTagActivity", "Tombol fisik ditekan, mendelegasikan ke fragment: ${currentActiveFragment?.javaClass?.simpleName}")
                currentActiveFragment?.onPhysicalTriggerPressed()
            }
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    /** Menginisialisasi ViewPager2 dan TabLayout. */
    private fun setupViewPagerAndTabs() {
        val adapter = ViewPagerAdapter(this)
        binding.viewPagerReadWrite.adapter = adapter

        TabLayoutMediator(binding.tabLayoutReadWrite, binding.viewPagerReadWrite) { tab, position ->
            tab.text = tabTitles[position]
        }.attach()
    }

    /**
     * Mengatur fragment mana yang saat ini aktif untuk menerima event trigger fisik.
     * Dipanggil oleh `onResume` dari setiap fragment.
     * @param listener Fragment yang akan menerima event.
     */
    fun setActiveTriggerListener(listener: PhysicalTriggerListener?) {
        currentActiveFragment = listener
        Log.d("ReadWriteTagActivity", "Active trigger listener diubah menjadi: ${listener?.javaClass?.simpleName}")
    }

    /** Mengamati LiveData global dari ViewModel. */
    private fun observeViewModelGlobalStates() {
        viewModel.isReaderReady.observe(this) { isReady ->
            Log.i("ReadWriteTagActivity", "Status Reader dari ViewModel: ${if (isReady) "Siap" else "Tidak Siap"}")
            if (!isReady) {
                // Opsi: Tampilkan pesan global jika reader terputus
            }
        }
    }

    override fun onPause() {
        super.onPause()
        // Memastikan pembacaan kontinu berhenti saat activity dijeda.
        viewModel.stopContinuousReading()
    }

    override fun onDestroy() {
        super.onDestroy()
        // Pembersihan listener SDK ditangani di onCleared() ViewModel.
    }

    /** Adapter internal untuk ViewPager2. */
    private inner class ViewPagerAdapter(activity: AppCompatActivity) : FragmentStateAdapter(activity) {
        override fun getItemCount(): Int = tabTitles.size

        override fun createFragment(position: Int): Fragment {
            return when (position) {
                0 -> ReadTagFragment.newInstance()
                1 -> WriteTagFragment.newInstance()
                else -> throw IllegalStateException("Posisi tab tidak valid: $position")
            }
        }
    }
}
