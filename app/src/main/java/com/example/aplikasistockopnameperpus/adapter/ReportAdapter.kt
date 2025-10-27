package com.example.aplikasistockopnameperpus.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.aplikasistockopnameperpus.data.database.StockOpnameReport
import com.example.aplikasistockopnameperpus.databinding.ItemReportBinding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Adapter untuk menampilkan daftar [StockOpnameReport] dalam sebuah RecyclerView.
 *
 * Menggunakan [ListAdapter] untuk efisiensi saat memperbarui daftar.
 *
 * @property onItemClicked Lambda yang akan dieksekusi saat sebuah item laporan diklik.
 */
class ReportAdapter(
    private val onItemClicked: (StockOpnameReport) -> Unit
) : ListAdapter<StockOpnameReport, ReportAdapter.ReportViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ReportViewHolder {
        val binding = ItemReportBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ReportViewHolder(binding, onItemClicked)
    }

    override fun onBindViewHolder(holder: ReportViewHolder, position: Int) {
        val currentReport = getItem(position)
        holder.bind(currentReport)
    }

    /**
     * ViewHolder untuk satu item laporan.
     * @property binding Objek ViewBinding untuk layout item.
     */
    class ReportViewHolder(
        private val binding: ItemReportBinding,
        private val onItemClicked: (StockOpnameReport) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        private val dateFormat = SimpleDateFormat("dd MMMM yyyy, HH:mm", Locale.getDefault())

        /**
         * Mengikat data [StockOpnameReport] ke view holder.
         * @param report Laporan yang akan ditampilkan.
         */
        fun bind(report: StockOpnameReport) {
            binding.textViewReportName.text = report.reportName
            binding.textViewReportDate.text = "Tanggal: ${dateFormat.format(Date(report.startTimeMillis))}"
            binding.textViewReportTotalMaster.text = report.totalItemsExpected.toString()
            binding.textViewReportTotalFound.text = report.totalItemsFound.toString()
            binding.textViewReportTotalMissing.text = report.totalItemsMissing.toString()

            itemView.setOnClickListener {
                onItemClicked(report)
            }
        }
    }

    companion object {
        /**
         * Callback untuk [DiffUtil] guna menghitung perbedaan antar item dalam daftar.
         */
        private val DiffCallback = object : DiffUtil.ItemCallback<StockOpnameReport>() {
            override fun areItemsTheSame(oldItem: StockOpnameReport, newItem: StockOpnameReport): Boolean {
                return oldItem.reportId == newItem.reportId
            }

            override fun areContentsTheSame(oldItem: StockOpnameReport, newItem: StockOpnameReport): Boolean {
                return oldItem == newItem
            }
        }
    }
}
