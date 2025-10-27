package com.example.aplikasistockopnameperpus.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.RecyclerView
import com.example.aplikasistockopnameperpus.R
import com.example.aplikasistockopnameperpus.model.MenuItem
import com.example.aplikasistockopnameperpus.model.MenuAction

/**
 * Adapter untuk menampilkan daftar item menu utama di RecyclerView.
 *
 * Adapter ini menangani logika untuk mengaktifkan atau menonaktifkan item menu
 * berdasarkan status koneksi reader RFID.
 *
 * @property menuItems Daftar [MenuItem] yang akan ditampilkan.
 * @property isReaderConnected Status koneksi reader saat ini.
 * @property onItemClick Lambda yang akan dieksekusi saat item menu yang aktif diklik.
 */
class MenuAdapter(
    private var menuItems: List<MenuItem>,
    private var isReaderConnected: Boolean,
    private val onItemClick: (MenuAction) -> Unit
) : RecyclerView.Adapter<MenuAdapter.MenuViewHolder>() {

    /** Daftar aksi yang memerlukan koneksi reader untuk bisa aktif. */
    private val readerRequiredActions = setOf(
        MenuAction.STOCK_OPNAME,
        MenuAction.READ_WRITE_TAG,
        MenuAction.RADAR,
        MenuAction.PAIRING_WRITE,
        MenuAction.SETUP,
        MenuAction.BOOK_CHECK,
        MenuAction.STREAM_TO_PC,
        MenuAction.READ_BARCODE
    )

    /**
     * Memperbarui status koneksi reader dan me-refresh tampilan adapter.
     * @param isConnected Status koneksi baru.
     */
    fun setReaderConnected(isConnected: Boolean) {
        if (this.isReaderConnected != isConnected) {
            this.isReaderConnected = isConnected
            notifyDataSetChanged() // Me-refresh seluruh dataset
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MenuViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_menu, parent, false)
        return MenuViewHolder(view)
    }

    override fun onBindViewHolder(holder: MenuViewHolder, position: Int) {
        val menuItem = menuItems[position]
        holder.bind(menuItem)
    }

    override fun getItemCount(): Int = menuItems.size

    /**
     * ViewHolder untuk satu item menu.
     */
    inner class MenuViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val imageViewIcon: ImageView = itemView.findViewById(R.id.imageViewMenuItemIcon)
        private val textViewTitle: TextView = itemView.findViewById(R.id.textViewMenuItemTitle)

        /**
         * Mengikat data [MenuItem] ke view holder.
         * @param menuItem Item menu yang akan ditampilkan.
         */
        fun bind(menuItem: MenuItem) {
            textViewTitle.text = menuItem.title
            imageViewIcon.setImageResource(menuItem.iconResId)

            val requiresReader = readerRequiredActions.contains(menuItem.actionId)
            val isEnabled = !requiresReader || isReaderConnected

            itemView.isEnabled = isEnabled
            itemView.isClickable = isEnabled
            itemView.alpha = if (isEnabled) 1.0f else 0.5f

            itemView.setOnClickListener {
                if (isEnabled) {
                    onItemClick(menuItem.actionId)
                } else {
                    Toast.makeText(itemView.context, "Harap hubungkan reader terlebih dahulu.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
}
