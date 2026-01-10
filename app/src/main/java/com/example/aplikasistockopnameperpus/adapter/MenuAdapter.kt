/**
 * @file MenuAdapter.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief File ini berfungsi sebagai pengatur tampilan untuk menu utama aplikasi.
 *
 * @description
 * Anggap file ini sebagai "Manajer Menu Utama". Tugas utamanya adalah mengambil daftar
 * menu (seperti "Stock Opname", "Report", dll.) dan menampilkannya sebagai petak ikon
 * yang bisa diklik oleh pengguna di layar utama.
 *
 * Salah satu fitur terpenting dari file ini adalah kemampuannya untuk secara cerdas
 * mengaktifkan atau menonaktifkan menu tertentu. Jika perangkat reader belum terhubung,
 * menu-menu yang memerlukan reader (misalnya untuk memindai RFID) akan ditampilkan redup
 * dan tidak bisa diklik. Ini membantu petugas perpustakaan untuk mengetahui menu mana saja
 * yang siap digunakan dan mencegah error karena mencoba menjalankan fitur yang belum siap.
 */
package com.example.aplikasistockopnameperpus.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast // Digunakan untuk memberi pesan singkat ke pengguna.
import androidx.recyclerview.widget.RecyclerView
import com.example.aplikasistockopnameperpus.R
import com.example.aplikasistockopnameperpus.model.MenuItem // Model data untuk satu item menu.
import com.example.aplikasistockopnameperpus.model.MenuAction // Model untuk mendefinisikan aksi dari setiap menu.

/**
 * Kelas utama yang menjadi "jembatan" antara data menu dan tampilan daftar menu di layar.
 * Kelas ini mengatur bagaimana setiap item menu ditampilkan dan berperilaku, terutama
 * berdasarkan status koneksi perangkat reader.
 *
 * @param menuItems Daftar item menu yang akan ditampilkan. Setiap item berisi judul, ikon, dan aksi.
 * @param isReaderConnected Status awal koneksi reader saat adapter pertama kali dibuat.
 * @param onItemClick Sebuah fungsi yang akan dijalankan ketika petugas mengetuk (klik) salah satu item menu yang aktif.
 */
class MenuAdapter(
    private var menuItems: List<MenuItem>,
    private var isReaderConnected: Boolean,
    private val onItemClick: (MenuAction) -> Unit
) : RecyclerView.Adapter<MenuAdapter.MenuViewHolder>() {

    /**
     * Sebuah daftar internal yang berisi "aksi-aksi" menu yang wajib memerlukan koneksi reader.
     * Daftar ini digunakan untuk menentukan apakah sebuah menu harus dinonaktifkan
     * ketika reader tidak terhubung.
     */
    private val readerRequiredActions = setOf(
        MenuAction.STOCK_OPNAME,
        MenuAction.READ_WRITE_TAG,
        MenuAction.RADAR,
        MenuAction.PAIRING_WRITE,
        //MenuAction.SETUP,
        MenuAction.BOOK_CHECK,
        MenuAction.STREAM_TO_PC,
        MenuAction.READ_BARCODE
    )

    /**
     * Fungsi untuk memperbarui status koneksi reader dari luar (misalnya dari `UhfInitActivity`).
     * Jika status koneksi berubah, fungsi ini akan memerintahkan seluruh daftar menu
     * untuk memperbarui tampilannya agar sesuai dengan status koneksi yang baru.
     *
     * @param isConnected `true` jika reader terhubung, `false` jika tidak.
     */
    fun setReaderConnected(isConnected: Boolean) {
        if (this.isReaderConnected != isConnected) {
            this.isReaderConnected = isConnected
            notifyDataSetChanged() // Memerintahkan RecyclerView untuk menggambar ulang semua item yang terlihat.
        }
    }

    /**
     * Fungsi ini dipanggil untuk membuat sebuah "wadah" atau "cetakan" baru untuk satu item menu.
     * Bayangkan ini seperti menyiapkan satu kotak kosong di dalam petak menu utama.
     *
     * @param parent Grup tampilan tempat item menu ini akan ditambahkan.
     * @param viewType Tipe tampilan, berguna jika ada beberapa jenis desain item menu.
     * @return Sebuah objek [MenuViewHolder] yang siap diisi dengan data menu (ikon dan judul).
     */
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MenuViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_menu, parent, false)
        return MenuViewHolder(view)
    }

    /**
     * Fungsi ini dipanggil untuk mengisi data dari satu menu ke dalam satu "wadah" yang sudah disiapkan.
     * Di sinilah ikon dan judul menu ditampilkan, dan diatur apakah menu tersebut aktif atau tidak.
     *
     * @param holder Wadah ([MenuViewHolder]) yang akan diisi data.
     * @param position Posisi atau urutan menu dalam daftar yang akan ditampilkan.
     */
    override fun onBindViewHolder(holder: MenuViewHolder, position: Int) {
        val menuItem = menuItems[position]
        holder.bind(menuItem)
    }

    /**
     * Fungsi yang memberitahu sistem berapa total item menu yang akan ditampilkan.
     *
     * @return Jumlah total item dalam daftar [menuItems].
     */
    override fun getItemCount(): Int = menuItems.size

    /**
     * Kelas ini merepresentasikan satu buah kotak item menu di layar.
     * Ia bertanggung jawab untuk memegang referensi ke elemen tampilan (ikon dan teks)
     * dan mengatur bagaimana item tersebut berperilaku saat diklik.
     *
     * Dideklarasikan sebagai `inner class` agar dapat mengakses properti dari [MenuAdapter],
     * seperti [isReaderConnected] dan [onItemClick], tanpa perlu meneruskannya berulang kali.
     *
     * @property itemView Tampilan dasar untuk satu item menu.
     */
    inner class MenuViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val imageViewIcon: ImageView = itemView.findViewById(R.id.imageViewMenuItemIcon)
        private val textViewTitle: TextView = itemView.findViewById(R.id.textViewMenuItemTitle)

        /**
         * Fungsi yang bertugas untuk "mengikat" atau mengisi data dari satu menu
         * ke dalam komponen UI (ikon dan judul) di kotak menu ini.
         * Fungsi ini juga berisi logika utama untuk mengaktifkan/menonaktifkan item menu.
         *
         * @param menuItem Objek data menu yang berisi judul, ID ikon, dan aksi yang akan dijalankan.
         */
        fun bind(menuItem: MenuItem) {
            textViewTitle.text = menuItem.title
            imageViewIcon.setImageResource(menuItem.iconResId)

            // Langkah 1: Cek apakah menu ini termasuk dalam daftar yang memerlukan reader.
            val requiresReader = readerRequiredActions.contains(menuItem.actionId)

            // Langkah 2: Tentukan apakah menu ini harus aktif.
            // Menu akan aktif jika salah satu dari dua kondisi ini terpenuhi:
            // a) Menu tersebut TIDAK memerlukan reader sama sekali (seperti menu "Report" atau "Import/Export").
            // b) Menu tersebut MEMERLUKAN reader, DAN status reader saat ini adalah "terhubung".
            val isEnabled = !requiresReader || (requiresReader && isReaderConnected)

            // Langkah 3: Terapkan status aktif/non-aktif ke tampilan.
            itemView.isEnabled = isEnabled
            itemView.isClickable = isEnabled // Memastikan item tidak bisa diklik jika non-aktif.
            itemView.alpha = if (isEnabled) 1.0f else 0.5f // Membuat item terlihat redup jika non-aktif.

            // Langkah 4: Atur apa yang terjadi ketika item menu diklik.
            itemView.setOnClickListener {
                if (isEnabled) {
                    // Jika menu aktif, jalankan aksi yang telah ditentukan.
                    onItemClick(menuItem.actionId)
                } else {
                    // Jika menu non-aktif, beri pesan singkat kepada pengguna.
                    Toast.makeText(itemView.context, "Harap hubungkan reader terlebih dahulu.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
}
