/**
 * @file ReportAdapter.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief File ini bertanggung jawab untuk menampilkan daftar riwayat laporan stock opname.
 *
 * @description
 * Anggap file ini sebagai "pengatur arsip laporan". Tugasnya adalah mengambil semua
 * data laporan hasil stock opname yang telah tersimpan di database, lalu menampilkannya
 * dalam bentuk daftar yang rapi di layar. Setiap baris dalam daftar ini merepresentasikan
 * satu sesi stock opname yang telah selesai.
 *
 * Dengan melihat daftar ini, petugas perpustakaan dapat dengan cepat melihat ringkasan
 * dari setiap sesi opname, seperti kapan sesi itu dilakukan, dan berapa jumlah buku
 * yang ditemukan serta yang hilang. Petugas juga bisa mengetuk salah satu laporan
 * untuk melihat rincian yang lebih lengkap.
 *
 * Seperti adapter lainnya, file ini menggunakan teknologi yang efisien (`ListAdapter`)
 * untuk memastikan daftar tetap berjalan lancar dan cepat, bahkan jika ada banyak sekali
 * riwayat laporan yang tersimpan.
 */
package com.example.aplikasistockopnameperpus.adapter // Sesuaikan package jika perlu

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
// Import Entity StockOpnameReport Anda
import com.example.aplikasistockopnameperpus.data.database.StockOpnameReport
// Import ViewBinding untuk item layout Anda (misalnya ItemReportBinding)
import com.example.aplikasistockopnameperpus.databinding.ItemReportBinding
import java.text.SimpleDateFormat
import java.util.Date // Pastikan import java.util.Date
import java.util.Locale

/**
 * Merupakan kelas utama yang menjadi "jembatan" antara data laporan dan tampilan daftar
 * riwayat laporan di layar. Kelas ini menerima daftar laporan ([StockOpnameReport])
 * dan menampilkannya dalam format `RecyclerView` (daftar yang bisa di-scroll).
 *
 * @param onItemClicked Sebuah fungsi yang akan dijalankan ketika petugas mengetuk (klik)
 *                      salah satu baris laporan. Biasanya digunakan untuk membuka
 *                      halaman detail dari laporan tersebut.
 */
class ReportAdapter(
    private val onItemClicked: (StockOpnameReport) -> Unit
) : ListAdapter<StockOpnameReport, ReportAdapter.ReportViewHolder>(DiffCallback) {

    /**
     * Fungsi ini dipanggil ketika `RecyclerView` perlu membuat sebuah "wadah" atau "cetakan"
     * baru untuk satu baris laporan. Ini terjadi di awal saat daftar pertama kali ditampilkan,
     * atau saat men-scroll dan baris baru perlu muncul di layar.
     *
     * @param parent Grup tampilan tempat baris baru ini akan ditambahkan.
     * @param viewType Tipe tampilan, berguna jika ada lebih dari satu jenis desain baris.
     * @return Sebuah objek [ReportViewHolder] yang siap diisi dengan data laporan.
     */
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ReportViewHolder {
        // Menggunakan ItemReportBinding yang dihasilkan dari item_report.xml
        val binding = ItemReportBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ReportViewHolder(binding, onItemClicked)
    }

    /**
     * Fungsi ini adalah inti dari proses penampilan data. Ia dipanggil untuk mengisi data dari
     * satu laporan ke dalam satu "wadah" (baris) yang sudah disiapkan.
     *
     * @param holder Wadah ([ReportViewHolder]) yang akan diisi data.
     * @param position Posisi atau urutan laporan dalam daftar yang akan ditampilkan.
     */
    override fun onBindViewHolder(holder: ReportViewHolder, position: Int) {
        val currentReport = getItem(position)
        holder.bind(currentReport)
    }

    /**
     * Kelas ini merepresentasikan satu baris tunggal dalam daftar laporan.
     * Ia bertanggung jawab untuk memegang referensi ke semua elemen tampilan (seperti teks nama laporan,
     * tanggal, dll.) dan mengisi elemen-elemen tersebut dengan data yang sesuai.
     *
     * @property binding Objek yang berisi akses langsung ke semua komponen UI di dalam layout `item_report.xml`.
     * @property onItemClicked Referensi ke fungsi yang akan dijalankan saat baris ini diklik.
     */
    class ReportViewHolder(
        private val binding: ItemReportBinding, // Menggunakan ViewBinding
        private val onItemClicked: (StockOpnameReport) -> Unit // Untuk callback klik
    ) : RecyclerView.ViewHolder(binding.root) {

        /**
         * Objek untuk memformat tanggal agar mudah dibaca oleh manusia.
         * Dideklarasikan di sini agar tidak perlu dibuat berulang kali setiap kali
         * sebuah baris di-render, sehingga lebih efisien.
         */
        private val dateFormat = SimpleDateFormat("dd MMMM yyyy, HH:mm", Locale.getDefault())

        /**
         * Fungsi yang bertugas untuk "mengikat" atau mengisi data dari satu laporan
         * ke dalam komponen-komponen UI di baris ini.
         *
         * @param report Objek data laporan yang berisi semua informasi yang akan ditampilkan.
         */
        fun bind(report: StockOpnameReport) {
            // Mengisi nama laporan, contoh: "Opname Sesi 20251030_143000"
            binding.textViewReportName.text = report.reportName

            // Mengubah data waktu (dalam format Angka Panjang/Long) menjadi format tanggal yang mudah dibaca.
            binding.textViewReportDate.text = "Tanggal: ${dateFormat.format(Date(report.startTimeMillis))}"

            // Mengisi ringkasan jumlah buku berdasarkan data dari laporan.
            binding.textViewReportTotalMaster.text = report.totalItemsExpected.toString()
            binding.textViewReportTotalFound.text = report.totalItemsFound.toString()
            binding.textViewReportTotalMissing.text = report.totalItemsMissing.toString()

            // Baris ini dikomentari, tapi bisa diaktifkan jika Anda ingin menampilkan
            // jumlah buku baru/tidak terduga yang ditemukan saat opname.
            // binding.textViewReportTotalNew.text = report.totalItemsNewOrUnexpected.toString()

            // Mendaftarkan aksi klik pada seluruh area baris. Ketika baris ini diklik,
            // ia akan memanggil fungsi `onItemClicked` dan mengirimkan data laporan yang diklik.
            itemView.setOnClickListener {
                onItemClicked(report)
            }
        }
    }

    /**
     * Objek ini adalah "petugas pemeriksa" internal yang membantu `ListAdapter` bekerja
     * secara sangat efisien. Tugasnya adalah membandingkan daftar laporan yang lama dengan
     * daftar yang baru untuk mengetahui perubahan apa saja yang terjadi.
     */
    companion object {
        private val DiffCallback = object : DiffUtil.ItemCallback<StockOpnameReport>() {
            /**
             * Mengecek apakah dua item laporan adalah item yang sama, berdasarkan ID uniknya.
             * Ini adalah langkah pertama untuk melihat apakah sebuah item perlu diperbarui.
             *
             * @param oldItem Item dari daftar lama.
             * @param newItem Item dari daftar baru.
             * @return `true` jika kedua item merujuk pada laporan yang sama, `false` jika berbeda.
             */
            override fun areItemsTheSame(oldItem: StockOpnameReport, newItem: StockOpnameReport): Boolean {
                // `reportId` adalah kunci utama (PrimaryKey), jadi ini adalah cara terbaik
                // untuk memastikan kita membandingkan item yang benar.
                return oldItem.reportId == newItem.reportId
            }

            /**
             * Setelah memastikan dua item adalah item yang sama (berdasarkan ID), fungsi ini
             * mengecek apakah konten atau isi dari dua item tersebut ada yang berubah.
             *
             * @param oldItem Item dari daftar lama.
             * @param newItem Item dari daftar baru.
             * @return `true` jika semua datanya sama persis, `false` jika ada yang berbeda.
             */
            override fun areContentsTheSame(oldItem: StockOpnameReport, newItem: StockOpnameReport): Boolean {
                // Karena `StockOpnameReport` adalah sebuah `data class`, perbandingan `==`
                // secara otomatis akan memeriksa kesamaan semua propertinya.
                return oldItem == newItem
            }
        }
    }
}
