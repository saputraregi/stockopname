package com.example.aplikasistockopnameperpus.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.aplikasistockopnameperpus.data.database.BookMaster
import com.example.aplikasistockopnameperpus.databinding.ItemSelectableBookBinding

/**
 * Adapter untuk menampilkan daftar [BookMaster] yang dapat dipilih dalam sebuah RecyclerView.
 *
 * Item dalam daftar ini hanya dapat diklik jika buku tersebut sudah memiliki EPC (rfidTagHex).
 * Digunakan dalam dialog untuk memilih tag yang akan dicari di radar.
 *
 * @property onItemClick Lambda yang dieksekusi saat item yang valid (memiliki EPC) diklik.
 */
class SelectableBookAdapter(
    private val onItemClick: (BookMaster) -> Unit
) : ListAdapter<BookMaster, SelectableBookAdapter.BookViewHolder>(BookDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): BookViewHolder {
        val binding = ItemSelectableBookBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return BookViewHolder(binding)
    }

    override fun onBindViewHolder(holder: BookViewHolder, position: Int) {
        val book = getItem(position)
        holder.bind(book)
    }

    /**
     * ViewHolder untuk satu item buku yang dapat dipilih.
     * @property binding Objek ViewBinding untuk layout item.
     */
    inner class BookViewHolder(private val binding: ItemSelectableBookBinding) : RecyclerView.ViewHolder(binding.root) {
        init {
            binding.root.setOnClickListener {
                val position = adapterPosition
                if (position != RecyclerView.NO_POSITION) {
                    onItemClick(getItem(position))
                }
            }
        }

        /**
         * Mengikat data [BookMaster] ke view holder.
         * @param book Buku yang akan ditampilkan.
         */
        fun bind(book: BookMaster) {
            binding.textViewBookTitleSelectable.text = book.title
            binding.textViewItemCodeSelectable.text = "Kode: ${book.itemCode}"
            binding.textViewRfidTagSelectable.text = "EPC: ${book.rfidTagHex ?: "Belum Ditag"}"
            
            val isSelectable = !book.rfidTagHex.isNullOrBlank()
            binding.root.isEnabled = isSelectable
            binding.root.isClickable = isSelectable
            binding.root.alpha = if (isSelectable) 1.0f else 0.5f // Efek visual untuk item non-aktif
            binding.textViewRfidTagSelectable.visibility = if (book.rfidTagHex.isNullOrBlank()) View.GONE else View.VISIBLE
        }
    }

    /**
     * Callback untuk [DiffUtil] guna menghitung perbedaan antar [BookMaster].
     */
    class BookDiffCallback : DiffUtil.ItemCallback<BookMaster>() {
        override fun areItemsTheSame(oldItem: BookMaster, newItem: BookMaster): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: BookMaster, newItem: BookMaster): Boolean {
            return oldItem == newItem
        }
    }
}
