/**
 * @file SelectableBookAdapter.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief File ini bertanggung jawab untuk menampilkan daftar buku yang dapat dipilih.
 *
 * @description
 * Anggap file ini sebagai "pengatur daftar pilihan buku". Tugasnya adalah menampilkan
 * daftar buku dalam sebuah dialog atau layar khusus di mana petugas perpustakaan perlu
 * memilih satu buku spesifik dari beberapa pilihan yang ada.
 *
 * Contoh penggunaannya adalah pada fitur "Pair & Write Tag". Jika petugas mencari buku
 * berdasarkan judul dan ada beberapa hasil yang cocok, daftar inilah yang akan muncul
 * agar petugas bisa memilih buku yang benar sebelum melanjutkan proses pemasangan tag.
 *
 * Adapter ini juga memiliki logika cerdas: ia hanya akan mengizinkan petugas untuk
 * memilih buku yang sudah memiliki tag RFID. Buku yang belum memiliki tag akan
 * ditampilkan dalam daftar tetapi tidak dapat diklik.
 */
package com.example.aplikasistockopnameperpus.adapter // atau package yang sesuai

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.aplikasistockopnameperpus.data.database.BookMaster
import com.example.aplikasistockopnameperpus.databinding.ItemSelectableBookBinding // Buat layout item ini

/**
 * Merupakan kelas utama yang menjadi "jembatan" antara data buku dari database dan
 * tampilan daftar pilihan di layar.
 *
 * @param onItemClick Sebuah fungsi yang akan dijalankan ketika petugas memilih (mengetuk)
 *                    salah satu buku dari daftar.
 */
class SelectableBookAdapter(
    private val onItemClick: (BookMaster) -> Unit
) : ListAdapter<BookMaster, SelectableBookAdapter.BookViewHolder>(BookDiffCallback()) {

    /**
     * Fungsi ini dipanggil untuk membuat sebuah "wadah" atau "cetakan" baru untuk
     * satu baris buku di dalam daftar pilihan.
     *
     * @param parent Grup tampilan tempat baris baru ini akan ditambahkan.
     * @param viewType Tipe tampilan, berguna jika ada beberapa jenis desain baris.
     * @return Sebuah objek [BookViewHolder] yang siap diisi dengan data buku.
     */
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): BookViewHolder {
        val binding = ItemSelectableBookBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return BookViewHolder(binding)
    }

    /**
     * Fungsi ini dipanggil untuk mengisi data dari satu buku ke dalam satu "wadah"
     * (baris) yang sudah disiapkan.
     *
     * @param holder Wadah ([BookViewHolder]) yang akan diisi data.
     * @param position Posisi atau urutan buku dalam daftar pilihan.
     */
    override fun onBindViewHolder(holder: BookViewHolder, position: Int) {
        val book = getItem(position)
        holder.bind(book)
    }

    /**
     * Kelas ini merepresentasikan satu baris tunggal dalam daftar buku yang bisa dipilih.
     * Ia bertanggung jawab untuk memegang elemen UI dan mengatur perilakunya.
     * Dideklarasikan sebagai `inner class` agar bisa mengakses properti dari [SelectableBookAdapter]
     * seperti [onItemClick].
     *
     * @property binding Objek yang berisi akses langsung ke semua komponen UI di dalam
     *                   layout `item_selectable_book.xml`.
     */
    inner class BookViewHolder(private val binding: ItemSelectableBookBinding) : RecyclerView.ViewHolder(binding.root) {
        /**
         * Blok inisialisasi yang langsung mengatur listener klik pada setiap baris yang dibuat.
         * Ini adalah cara yang efisien untuk menangani klik tanpa perlu membuatnya berulang kali.
         */
        init {
            binding.root.setOnClickListener {
                val position = adapterPosition
                // Memastikan posisi valid sebelum mengambil item, untuk mencegah error
                if (position != RecyclerView.NO_POSITION) {
                    onItemClick(getItem(position))
                }
            }
        }

        /**
         * Fungsi yang bertugas untuk "mengikat" atau mengisi data dari satu buku
         * ke dalam komponen-komponen UI di baris ini.
         *
         * @param book Objek data buku mentah dari database.
         */
        fun bind(book: BookMaster) {
            binding.textViewBookTitleSelectable.text = book.title
            binding.textViewItemCodeSelectable.text = "Kode: ${book.itemCode}"
            binding.textViewRfidTagSelectable.text = "EPC: ${book.rfidTagHex ?: "Belum Ditag"}"

            // Logika penting: Hanya aktifkan item jika buku sudah memiliki tag RFID.
            // Jika `rfidTagHex` kosong, item akan terlihat redup dan tidak bisa diklik.
            val hasTag = !book.rfidTagHex.isNullOrBlank()
            binding.root.isEnabled = hasTag
            binding.root.isClickable = hasTag

            // Sembunyikan teks EPC jika memang tidak ada tag, agar tampilan lebih bersih.
            binding.textViewRfidTagSelectable.visibility = if (hasTag) View.VISIBLE else View.GONE
        }
    }

    /**
     * Kelas ini adalah "petugas pemeriksa" internal yang membantu `ListAdapter` bekerja
     * secara efisien dengan membandingkan daftar lama dan baru.
     */
    class BookDiffCallback : DiffUtil.ItemCallback<BookMaster>() {
        /**
         * Mengecek apakah dua item adalah item yang sama berdasarkan ID uniknya.
         *
         * @param oldItem Item dari daftar lama.
         * @param newItem Item dari daftar baru.
         * @return `true` jika kedua item merujuk pada buku yang sama.
         */
        override fun areItemsTheSame(oldItem: BookMaster, newItem: BookMaster): Boolean {
            return oldItem.id == newItem.id
        }

        /**
         * Mengecek apakah konten dari dua item buku yang sama telah berubah.
         *
         * @param oldItem Item dari daftar lama.
         * @param newItem Item dari daftar baru.
         * @return `true` jika semua datanya sama persis.
         */
        override fun areContentsTheSame(oldItem: BookMaster, newItem: BookMaster): Boolean {
            // Karena `BookMaster` adalah `data class`, perbandingan `==` akan memeriksa semua propertinya.
            return oldItem == newItem
        }
    }
}
