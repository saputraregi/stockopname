/**
 * @file ReportDetailViewModelFactory.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief "Pabrik Pembuat Otak Laporan": Menyiapkan dan merakit ReportDetailViewModel.
 *
 * @description
 * Dalam sistem Android, kita tidak bisa membuat "Otak" (ViewModel) secara sembarangan jika
 * otak tersebut membutuhkan informasi tambahan sejak awal (seperti ID laporan yang ingin dibuka).
 *
 * Kelas Factory ini bertindak seperti seorang teknisi atau "Pabrik" yang:
 * 1. Menerima bahan-bahan yang dibutuhkan (Konteks Aplikasi dan ID Laporan spesifik).
 * 2. Merakit [ReportDetailViewModel] dengan bahan-bahan tersebut.
 * 3. Memberikan hasil rakitan tersebut kepada layar (Activity) agar rincian laporan
 *    yang benar bisa ditampilkan.
 *
 * Tanpa pabrik ini, sistem tidak akan tahu laporan nomor berapa yang harus dimuat oleh ViewModel.
 */

package com.example.aplikasistockopnameperpus.viewmodel

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider

/**
 * Kelas pabrik untuk menciptakan instansi dari ReportDetailViewModel.
 *
 * @param application Konteks aplikasi global yang dibutuhkan oleh ViewModel.
 * @param reportId ID unik laporan yang ingin dibuka (bahan utama untuk memuat data).
 */
class ReportDetailViewModelFactory(
    private val application: Application,
    private val reportId: Long
) : ViewModelProvider.Factory {

    /**
     * Prosedur pembuatan ViewModel di dalam pabrik.
     *
     * @param modelClass Jenis kelas ViewModel yang diminta oleh sistem Android.
     * @return Mengembalikan objek ViewModel yang sudah siap (sudah berisi reportId).
     * @throws IllegalArgumentException Jika sistem meminta kelas yang tidak dikenal oleh pabrik ini.
     */
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        // Memastikan bahwa yang diminta memang benar ReportDetailViewModel
        if (modelClass.isAssignableFrom(ReportDetailViewModel::class.java)) {
            // Merakit dan mengirimkan ViewModel yang sudah diisi bahan-bahannya
            return ReportDetailViewModel(application, reportId) as T
        }
        // Jika yang diminta bukan ReportDetailViewModel, pabrik menolak memberikan hasil
        throw IllegalArgumentException("Kelas ViewModel tidak dikenali oleh pabrik ini: ${modelClass.name}")
    }
}
