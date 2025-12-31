/**
 * @file ReportItemAdapter.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief File ini bertanggung jawab untuk menampilkan daftar detail item buku di dalam sebuah laporan.
 *
 * @description
 * Anggap file ini sebagai "pengatur rincian laporan". Ketika seorang petugas membuka
 * sebuah laporan hasil stock opname dari daftar riwayat, file inilah yang bertugas
 * menampilkan setiap buku yang terlibat dalam sesi opname tersebut.
 *
 * Setiap baris dalam daftar ini akan menampilkan informasi yang sangat rinci tentang satu
 * buku, seperti judul, kode item, kode EPC RFID, status akhir opname (apakah buku itu
 * 'Ditemukan' atau 'Hilang' pada saat laporan dibuat), status pemasangan tag RFID,
 * lokasi seharusnya, hingga lokasi aktual di mana buku itu terakhir dipindai.
 * Ini sangat berguna untuk keperluan audit dan analisis mendalam.
 */
package com.example.aplikasistockopnameperpus.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.aplikasistockopnameperpus.R
import com.example.aplikasistockopnameperpus.databinding.ItemReportDetailRowBinding
import com.example.aplikasistockopnameperpus.viewmodel.BookMasterDisplayWrapper // Pastikan path ini benar

/**
 * Merupakan kelas utama yang menjadi "jembatan" antara data detail item laporan
 * dan tampilan daftarnya di layar. Kelas ini secara khusus digunakan pada layar
 * detail laporan untuk menampilkan semua buku yang terlibat dalam sesi opname tersebut.
 *
 * @param onItemClick Sebuah fungsi yang akan dijalankan ketika petugas mengetuk (klik)
 *                    salah satu baris item buku di dalam rincian laporan.
 */
class ReportItemAdapter(
    private val onItemClick: (BookMasterDisplayWrapper) -> Unit
) : ListAdapter<BookMasterDisplayWrapper, ReportItemAdapter.ReportItemViewHolder>(DiffCallback) {

    /**
     * Fungsi ini dipanggil ketika `RecyclerView` perlu membuat sebuah "wadah" atau "cetakan"
     * baru untuk satu baris item buku.
     *
     * @param parent Grup tampilan tempat baris baru ini akan ditambahkan.
     * @param viewType Tipe tampilan, berguna jika ada beberapa jenis desain baris.
     * @return Sebuah objek [ReportItemViewHolder] yang siap diisi dengan data item buku.
     */
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ReportItemViewHolder {
        val binding = ItemReportDetailRowBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ReportItemViewHolder(binding, onItemClick)
    }

    /**
     * Fungsi ini dipanggil untuk mengisi data dari satu item buku ke dalam satu "wadah"
     * (baris) yang sudah disiapkan.
     *
     * @param holder Wadah ([ReportItemViewHolder]) yang akan diisi data.
     * @param position Posisi atau urutan item dalam daftar rincian laporan.
     */
    override fun onBindViewHolder(holder: ReportItemViewHolder, position: Int) {
        val currentWrapper = getItem(position)
        holder.bind(currentWrapper)
    }

    /**
     * Kelas ini merepresentasikan satu baris tunggal dalam daftar rincian item laporan.
     * Ia bertanggung jawab untuk memegang referensi ke semua elemen tampilan (seperti teks judul,
     * status, lokasi, dll.) dan mengisinya dengan data yang sesuai.
     *
     * @property binding Objek yang berisi akses langsung ke semua komponen UI di dalam layout `item_report_detail_row.xml`.
     * @property onItemClickCallback Referensi ke fungsi yang akan dijalankan saat baris ini diklik.
     */
    class ReportItemViewHolder(
        private val binding: ItemReportDetailRowBinding,
        private val onItemClickCallback: (BookMasterDisplayWrapper) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        /**
         * Fungsi yang bertugas untuk "mengikat" atau mengisi data dari satu item buku
         * ke dalam komponen-komponen UI di baris ini.
         *
         * @param wrapper Data item buku yang sudah diolah dan siap ditampilkan.
         */
        fun bind(wrapper: BookMasterDisplayWrapper) {
            val context = itemView.context
            val book = wrapper.bookMaster // Mengakses data asli buku dari dalam "pembungkus".

            binding.textViewItemTitle.text = book.title ?: context.getString(R.string.title_not_available)
            binding.textViewItemCode.text = context.getString(R.string.prefix_item_code, book.itemCode ?: "-")
            binding.textViewItemEpc.text = context.getString(R.string.prefix_epc, book.rfidTagHex ?: context.getString(R.string.epc_not_available_short))

            // Menampilkan status opname akhir dari buku ini (misal: "Ditemukan", "Hilang").
            // Data teks dan warna sudah diolah sebelumnya di dalam `wrapper`.
            binding.textViewItemOpnameStatus.text = context.getString(R.string.prefix_status_opname, wrapper.displayOpnameStatusText)
            binding.textViewItemOpnameStatus.setTextColor(wrapper.displayOpnameStatusColor)

            // Menampilkan status pemasangan tag RFID pada buku ini.
            binding.textViewItemPairingStatus.text = context.getString(R.string.prefix_status_pairing, wrapper.displayPairingStatusText)
            binding.textViewItemPairingStatus.setTextColor(wrapper.displayPairingStatusColor)

            // Menampilkan lokasi di mana buku ini seharusnya berada menurut data master.
            binding.textViewItemExpectedLocation.text = context.getString(R.string.prefix_expected_location, wrapper.displayExpectedLocation)

            // Menampilkan lokasi aktual di mana buku ini dipindai selama sesi opname.
            val actualLocationText = book.actualScannedLocation?.takeIf { it.isNotBlank() }
                ?: context.getString(R.string.location_scan_not_recorded)
            binding.textViewItemActualLocation.text = context.getString(R.string.prefix_actual_location, actualLocationText)

            // Menampilkan informasi kapan buku ini terakhir kali terlihat, jika ada.
            if (!wrapper.displayLastSeenInfo.isNullOrBlank()) {
                binding.textViewLastSeenInfo.text = context.getString(R.string.prefix_last_seen, wrapper.displayLastSeenInfo)
                binding.textViewLastSeenInfo.visibility = View.VISIBLE
            } else {
                binding.textViewLastSeenInfo.visibility = View.GONE
            }

            // Mendaftarkan aksi klik pada seluruh area baris.
            itemView.setOnClickListener {
                onItemClickCallback(wrapper)
            }
        }
    }

    /**
     * Objek ini adalah "petugas pemeriksa" internal yang membantu `ListAdapter` bekerja
     * secara sangat efisien. Tugasnya adalah membandingkan daftar item yang lama dengan
     * daftar yang baru untuk mengetahui perubahan apa saja yang terjadi.
     */
    companion object DiffCallback : DiffUtil.ItemCallback<BookMasterDisplayWrapper>() {
        /**
         * Mengecek apakah dua item buku adalah item yang sama, berdasarkan ID uniknya.
         * Terdapat logika tambahan untuk menangani kasus jika ada item baru yang belum
         * memiliki ID dari database, dengan membandingkan `itemCode`-nya.
         *
         * @param oldWrapper Item dari daftar lama.
         * @param newWrapper Item dari daftar baru.
         * @return `true` jika kedua item merujuk pada buku yang sama, `false` jika berbeda.
         */
        override fun areItemsTheSame(oldWrapper: BookMasterDisplayWrapper, newWrapper: BookMasterDisplayWrapper): Boolean {
            // Identifier unik BookMaster. Jika bisa 0 untuk item baru, itemCode bisa jadi fallback.
            return oldWrapper.bookMaster.id == newWrapper.bookMaster.id &&
                    (oldWrapper.bookMaster.id != 0L || // Jika bukan ID default (0L)
                            oldWrapper.bookMaster.itemCode == newWrapper.bookMaster.itemCode) // Maka bandingkan itemCode
        }

        /**
         * Setelah memastikan dua item adalah item yang sama (berdasarkan ID), fungsi ini
         * mengecek apakah konten atau isi dari dua item tersebut ada yang berubah.
         *
         * @param oldWrapper Item dari daftar lama.
         * @param newWrapper Item dari daftar baru.
         * @return `true` jika semua datanya sama persis, `false` jika ada yang berbeda.
         */
        override fun areContentsTheSame(oldWrapper: BookMasterDisplayWrapper, newWrapper: BookMasterDisplayWrapper): Boolean {
            // Karena `BookMasterDisplayWrapper` adalah `data class`, perbandingan `==`
            // secara otomatis akan memeriksa kesamaan semua propertinya.
            return oldWrapper == newWrapper
        }
    }
}
