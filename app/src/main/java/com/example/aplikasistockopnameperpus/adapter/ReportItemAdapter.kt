package com.example.aplikasistockopnameperpus.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.aplikasistockopnameperpus.R
import com.example.aplikasistockopnameperpus.databinding.ItemReportDetailRowBinding
import com.example.aplikasistockopnameperpus.viewmodel.BookMasterDisplayWrapper

/**
 * Adapter untuk menampilkan daftar item detail dalam sebuah laporan ([BookMasterDisplayWrapper])
 * di RecyclerView.
 *
 * @property onItemClick Lambda yang dieksekusi saat sebuah item diklik.
 */
class ReportItemAdapter(
    private val onItemClick: (BookMasterDisplayWrapper) -> Unit
) : ListAdapter<BookMasterDisplayWrapper, ReportItemAdapter.ReportItemViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ReportItemViewHolder {
        val binding = ItemReportDetailRowBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ReportItemViewHolder(binding, onItemClick)
    }

    override fun onBindViewHolder(holder: ReportItemViewHolder, position: Int) {
        val currentWrapper = getItem(position)
        holder.bind(currentWrapper)
    }

    /**
     * ViewHolder untuk satu item detail laporan.
     * @property binding Objek ViewBinding untuk layout item.
     */
    class ReportItemViewHolder(
        private val binding: ItemReportDetailRowBinding,
        private val onItemClickCallback: (BookMasterDisplayWrapper) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        /**
         * Mengikat data [BookMasterDisplayWrapper] ke view holder.
         * @param wrapper Data wrapper yang akan ditampilkan.
         */
        fun bind(wrapper: BookMasterDisplayWrapper) {
            val context = itemView.context
            val book = wrapper.bookMaster

            binding.textViewItemTitle.text = book.title ?: context.getString(R.string.title_not_available)
            binding.textViewItemCode.text = context.getString(R.string.prefix_item_code, book.itemCode ?: "-")
            binding.textViewItemEpc.text = context.getString(R.string.prefix_epc, book.rfidTagHex ?: context.getString(R.string.epc_not_available_short))

            binding.textViewItemOpnameStatus.text = context.getString(R.string.prefix_status_opname, wrapper.displayOpnameStatusText)
            binding.textViewItemOpnameStatus.setTextColor(wrapper.displayOpnameStatusColor)

            binding.textViewItemPairingStatus.text = context.getString(R.string.prefix_status_pairing, wrapper.displayPairingStatusText)
            binding.textViewItemPairingStatus.setTextColor(wrapper.displayPairingStatusColor)

            binding.textViewItemExpectedLocation.text = context.getString(R.string.prefix_expected_location, wrapper.displayExpectedLocation)

            val actualLocationText = book.actualScannedLocation?.takeIf { it.isNotBlank() }
                ?: context.getString(R.string.location_scan_not_recorded)
            binding.textViewItemActualLocation.text = context.getString(R.string.prefix_actual_location, actualLocationText)

            if (!wrapper.displayLastSeenInfo.isNullOrBlank()) {
                binding.textViewLastSeenInfo.text = context.getString(R.string.prefix_last_seen, wrapper.displayLastSeenInfo)
                binding.textViewLastSeenInfo.visibility = View.VISIBLE
            } else {
                binding.textViewLastSeenInfo.visibility = View.GONE
            }

            itemView.setOnClickListener {
                onItemClickCallback(wrapper)
            }
        }
    }

    companion object DiffCallback : DiffUtil.ItemCallback<BookMasterDisplayWrapper>() {
        override fun areItemsTheSame(oldWrapper: BookMasterDisplayWrapper, newWrapper: BookMasterDisplayWrapper): Boolean {
            return oldWrapper.bookMaster.id == newWrapper.bookMaster.id &&
                    (oldWrapper.bookMaster.id != 0L || oldWrapper.bookMaster.itemCode == newWrapper.bookMaster.itemCode)
        }

        override fun areContentsTheSame(oldWrapper: BookMasterDisplayWrapper, newWrapper: BookMasterDisplayWrapper): Boolean {
            return oldWrapper == newWrapper
        }
    }
}
