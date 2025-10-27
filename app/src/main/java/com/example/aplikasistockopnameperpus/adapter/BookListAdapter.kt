package com.example.aplikasistockopnameperpus.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.aplikasistockopnameperpus.R
import com.example.aplikasistockopnameperpus.databinding.ItemBookRowBinding
import com.example.aplikasistockopnameperpus.viewmodel.BookMasterDisplayWrapper
import com.example.aplikasistockopnameperpus.data.database.OpnameStatus

/**
 * Adapter untuk menampilkan daftar [BookMasterDisplayWrapper] dalam sebuah RecyclerView.
 *
 * Menggunakan [ListAdapter] dengan [BookMasterDisplayWrapperDiffCallback] untuk performa optimal
 * saat daftar diperbarui.
 *
 * @property onItemClick Lambda yang dieksekusi saat item diklik.
 * @property onItemLongClick Lambda yang dieksekusi saat item diklik lama.
 */
class BookListAdapter(
    private val onItemClick: (BookMasterDisplayWrapper) -> Unit,
    private val onItemLongClick: (BookMasterDisplayWrapper) -> Boolean
) : ListAdapter<BookMasterDisplayWrapper, BookListAdapter.BookViewHolder>(BookMasterDisplayWrapperDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): BookViewHolder {
        val binding = ItemBookRowBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return BookViewHolder(binding)
    }

    override fun onBindViewHolder(holder: BookViewHolder, position: Int) {
        val wrapperItem = getItem(position)
        holder.bind(wrapperItem, onItemClick, onItemLongClick)
    }

    /**
     * ViewHolder untuk satu item buku.
     * @property binding Objek ViewBinding untuk layout item.
     */
    class BookViewHolder(private val binding: ItemBookRowBinding) : RecyclerView.ViewHolder(binding.root) {
        /**
         * Mengikat data [BookMasterDisplayWrapper] ke view holder.
         * @param wrapper Data wrapper yang akan ditampilkan.
         * @param onItemClick Listener untuk klik item.
         * @param onItemLongClick Listener untuk klik lama item.
         */
        fun bind(
            wrapper: BookMasterDisplayWrapper,
            onItemClick: (BookMasterDisplayWrapper) -> Unit,
            onItemLongClick: (BookMasterDisplayWrapper) -> Boolean
        ) {
            val bookMaster = wrapper.bookMaster

            val statusIconResId = when (bookMaster.opnameStatus) {
                OpnameStatus.FOUND -> R.drawable.ic_check_circle_green
                OpnameStatus.MISSING -> R.drawable.ic_missing_red
                OpnameStatus.NEW_ITEM -> R.drawable.ic_new_item
                OpnameStatus.NOT_SCANNED -> R.drawable.ic_hourglass_empty_gray
            }
            binding.imageViewStatusIcon.setImageResource(statusIconResId)

            binding.textViewItemCode.text = bookMaster.itemCode
            binding.textViewBookTitle.text = bookMaster.title

            if (bookMaster.rfidTagHex != null) {
                binding.textViewRfidTag.text = "EPC: ${bookMaster.rfidTagHex}"
                binding.textViewRfidTag.visibility = View.VISIBLE
            } else {
                binding.textViewRfidTag.text = "EPC: -"
                binding.textViewRfidTag.visibility = View.GONE
            }

            binding.textViewBookLocation.text = "Lokasi: ${wrapper.displayExpectedLocation}"

            binding.textViewRfidPairingStatus.text = wrapper.displayPairingStatusText
            binding.textViewRfidPairingStatus.setTextColor(wrapper.displayPairingStatusColor)
            binding.textViewRfidPairingStatus.visibility = View.VISIBLE

            binding.textViewScanStatus.text = wrapper.displayOpnameStatusText
            binding.textViewScanStatus.setTextColor(wrapper.displayOpnameStatusColor)

            if (wrapper.displayLastSeenInfo != null) {
                binding.textViewScanTime.text = wrapper.displayLastSeenInfo
                binding.textViewScanTime.visibility = View.VISIBLE
            } else {
                binding.textViewScanTime.visibility = View.GONE
            }

            itemView.setOnClickListener {
                onItemClick(wrapper)
            }

            itemView.setOnLongClickListener {
                onItemLongClick(wrapper)
            }
        }
    }

    /**
     * Callback untuk [DiffUtil] guna menghitung perbedaan antar [BookMasterDisplayWrapper].
     */
    class BookMasterDisplayWrapperDiffCallback : DiffUtil.ItemCallback<BookMasterDisplayWrapper>() {
        override fun areItemsTheSame(oldItem: BookMasterDisplayWrapper, newItem: BookMasterDisplayWrapper): Boolean {
            return oldItem.bookMaster.id == newItem.bookMaster.id
        }

        override fun areContentsTheSame(oldItem: BookMasterDisplayWrapper, newItem: BookMasterDisplayWrapper): Boolean {
            return oldItem == newItem
        }
    }
}
