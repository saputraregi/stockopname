/**
 * @file BookListAdapter.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief File ini bertanggung jawab untuk menampilkan daftar buku ke layar.
 *
 * @description
 * Anggap file ini sebagai "pengatur tampilan daftar buku". Tugas utamanya adalah mengambil
 * data dari setiap buku yang akan ditampilkan, lalu menatanya menjadi baris-baris yang rapi
 * dalam sebuah daftar. Setiap baris akan menampilkan informasi penting seperti judul buku,
 * kode item, status pemindaian (apakah sudah ditemukan, hilang, atau belum dipindai),
 * serta informasi teknis seperti status RFID.
 *
 * Cara kerjanya mirip seperti petugas yang menata kartu katalog buku ke dalam laci.
 * Adapter ini menerima "kartu" data (dalam bentuk [BookMasterDisplayWrapper]), membuat "wadah"
 * untuk setiap kartu (satu baris di daftar), lalu mengisi informasi dari kartu ke dalam wadah tersebut.
 *
 * Adapter ini sangat efisien karena hanya memperbarui baris yang datanya berubah,
 * sehingga aplikasi terasa lebih cepat dan responsif, bahkan saat menampilkan ratusan buku.
 */
package com.example.aplikasistockopnameperpus.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.aplikasistockopnameperpus.R
import com.example.aplikasistockopnameperpus.databinding.ItemBookRowBinding
import com.example.aplikasistockopnameperpus.viewmodel.BookMasterDisplayWrapper
import com.example.aplikasistockopnameperpus.data.database.OpnameStatus

/**
 * Merupakan kelas utama yang menjadi "jembatan" antara data buku dan tampilan daftar di layar.
 * Kelas ini menerima daftar buku (yang sudah diolah dalam bentuk [BookMasterDisplayWrapper])
 * dan menampilkannya dalam format `RecyclerView` (daftar yang bisa di-scroll).
 *
 * @param onItemClick Sebuah fungsi yang akan dijalankan ketika petugas mengetuk (klik) salah satu baris buku.
 *                    Biasanya digunakan untuk melihat detail lebih lanjut.
 * @param onItemLongClick Sebuah fungsi yang akan dijalankan ketika petugas menekan-dan-menahan salah satu baris buku.
 *                        Biasanya digunakan untuk menampilkan opsi tambahan, seperti menandai buku sebagai "Hilang".
 */
class BookListAdapter(
    private val onItemClick: (BookMasterDisplayWrapper) -> Unit,
    private val onItemLongClick: (BookMasterDisplayWrapper) -> Boolean
) : ListAdapter<BookMasterDisplayWrapper, BookListAdapter.BookViewHolder>(BookMasterDisplayWrapperDiffCallback()) {

    /**
     * Fungsi ini dipanggil ketika `RecyclerView` perlu membuat sebuah "wadah" atau "cetakan" baru
     * untuk satu baris buku. Ini terjadi di awal saat daftar pertama kali ditampilkan,
     * atau saat men-scroll dan baris baru perlu muncul di layar.
     *
     * @param parent Grup tampilan tempat baris baru ini akan ditambahkan (dalam hal ini, adalah `RecyclerView` itu sendiri).
     * @param viewType Tipe tampilan, berguna jika ada lebih dari satu jenis baris dalam daftar (di sini kita hanya punya satu tipe).
     * @return Sebuah objek [BookViewHolder] yang siap diisi dengan data buku.
     */
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): BookViewHolder {
        val binding = ItemBookRowBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return BookViewHolder(binding)
    }

    /**
     * Fungsi ini adalah inti dari proses penampilan data. Ia dipanggil untuk mengisi data dari
     * satu buku ke dalam satu "wadah" (baris) yang sudah disiapkan.
     *
     * @param holder Wadah ([BookViewHolder]) yang akan diisi data.
     * @param position Posisi atau urutan buku dalam daftar yang akan ditampilkan.
     */
    override fun onBindViewHolder(holder: BookViewHolder, position: Int) {
        val wrapperItem = getItem(position)
        holder.bind(wrapperItem, onItemClick, onItemLongClick)
    }

    /**
     * Kelas ini merepresentasikan satu baris tunggal dalam daftar buku.
     * Ia bertanggung jawab untuk memegang referensi ke semua elemen tampilan (seperti teks judul,
     * ikon status, dll.) dan mengisi elemen-elemen tersebut dengan data yang sesuai.
     *
     * @property binding Objek yang berisi akses langsung ke semua komponen UI di dalam layout `item_book_row.xml`.
     *                   Ini adalah cara modern untuk menghindari pemanggilan `findViewById`.
     */
    class BookViewHolder(private val binding: ItemBookRowBinding) : RecyclerView.ViewHolder(binding.root) {

        /**
         * Fungsi yang bertugas untuk "mengikat" atau mengisi data dari satu buku
         * ke dalam komponen-komponen UI di baris ini.
         *
         * @param wrapper Data buku yang sudah diolah dan siap ditampilkan.
         * @param onItemClick Fungsi yang akan dijalankan saat baris ini diklik.
         * @param onItemLongClick Fungsi yang akan dijalankan saat baris ini ditekan lama.
         */
        fun bind(
            wrapper: BookMasterDisplayWrapper,
            onItemClick: (BookMasterDisplayWrapper) -> Unit,
            onItemLongClick: (BookMasterDisplayWrapper) -> Boolean
        ) {
            val bookMaster = wrapper.bookMaster // Mengambil data asli buku dari dalam "pembungkus".

            // Menentukan ikon status mana yang akan ditampilkan berdasarkan status opname buku.
            // Misalnya, jika statusnya `FOUND` (Ditemukan), maka akan menampilkan ikon centang hijau.
            val statusIconResId = when (bookMaster.opnameStatus) {
                OpnameStatus.FOUND -> R.drawable.ic_check_circle_green
                OpnameStatus.MISSING -> R.drawable.ic_missing_red
                OpnameStatus.NEW_ITEM -> R.drawable.ic_new_item
                OpnameStatus.NOT_SCANNED -> R.drawable.ic_hourglass_empty_gray
            }
            binding.imageViewStatusIcon.setImageResource(statusIconResId)

            // Mengisi teks untuk kode item dan judul buku.
            binding.textViewItemCode.text = bookMaster.itemCode
            binding.textViewBookTitle.text = bookMaster.title

            // Menampilkan kode unik RFID (EPC) jika ada. Jika tidak, sembunyikan.
            if (bookMaster.rfidTagHex != null) {
                binding.textViewRfidTag.text = "EPC: ${bookMaster.rfidTagHex}"
                binding.textViewRfidTag.visibility = View.VISIBLE
            } else {
                binding.textViewRfidTag.text = "EPC: -"
                binding.textViewRfidTag.visibility = View.GONE
            }

            // Menampilkan lokasi yang seharusnya dari buku tersebut.
            binding.textViewBookLocation.text = "Lokasi: ${wrapper.displayExpectedLocation}"

            // Menampilkan status pairing RFID (misal: "Sudah Terpasang", "Belum Terpasang") beserta warnanya.
            binding.textViewRfidPairingStatus.text = wrapper.displayPairingStatusText
            binding.textViewRfidPairingStatus.setTextColor(wrapper.displayPairingStatusColor)
            binding.textViewRfidPairingStatus.visibility = View.VISIBLE

            // Menampilkan status pemindaian saat proses stock opname (misal: "DITEMUKAN", "BELUM DICEK") beserta warnanya.
            binding.textViewScanStatus.text = wrapper.displayOpnameStatusText
            binding.textViewScanStatus.setTextColor(wrapper.displayOpnameStatusColor)

            // Menampilkan informasi kapan dan di mana buku terakhir kali dipindai, jika ada.
            if (wrapper.displayLastSeenInfo != null) {
                binding.textViewScanTime.text = wrapper.displayLastSeenInfo
                binding.textViewScanTime.visibility = View.VISIBLE
            } else {
                binding.textViewScanTime.visibility = View.GONE
            }

            // Mendaftarkan aksi klik pada seluruh area baris.
            itemView.setOnClickListener {
                onItemClick(wrapper)
            }

            // Mendaftarkan aksi tekan-dan-tahan pada seluruh area baris.
            itemView.setOnLongClickListener {
                onItemLongClick(wrapper)
            }
        }
    }

    /**
     * Kelas ini adalah "petugas pemeriksa" internal yang membantu `ListAdapter` bekerja secara efisien.
     * Tugasnya adalah membandingkan daftar buku yang lama dengan daftar yang baru untuk mengetahui
     * perubahan apa saja yang terjadi.
     */
    class BookMasterDisplayWrapperDiffCallback : DiffUtil.ItemCallback<BookMasterDisplayWrapper>() {
        /**
         * Mengecek apakah dua item buku adalah item yang sama. Pengecekan ini didasarkan pada
         * ID unik dari buku, bukan kontennya.
         *
         * @param oldItem Item dari daftar lama.
         * @param newItem Item dari daftar baru.
         * @return `true` jika kedua item merujuk pada buku yang sama, `false` jika berbeda.
         */
        override fun areItemsTheSame(oldItem: BookMasterDisplayWrapper, newItem: BookMasterDisplayWrapper): Boolean {
            return oldItem.bookMaster.id == newItem.bookMaster.id
        }

        /**
         * Mengecek apakah konten atau isi dari dua item buku yang sama telah berubah.
         * Misalnya, ID bukunya sama, tetapi statusnya berubah dari `NOT_SCANNED` menjadi `FOUND`.
         *
         * @param oldItem Item dari daftar lama.
         * @param newItem Item dari daftar baru.
         * @return `true` jika semua data di dalam item sama persis, `false` jika ada satu saja yang berubah.
         */
        override fun areContentsTheSame(oldItem: BookMasterDisplayWrapper, newItem: BookMasterDisplayWrapper): Boolean {
            return oldItem == newItem
        }
    }
}
