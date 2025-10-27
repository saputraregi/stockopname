package com.example.aplikasistockopnameperpus.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.aplikasistockopnameperpus.R

/**
 * Adapter sederhana untuk menampilkan daftar string dalam sebuah RecyclerView.
 *
 * @property items Daftar string yang akan ditampilkan.
 */
class SimpleTextAdapter(private var items: List<String>) :
    RecyclerView.Adapter<SimpleTextAdapter.ViewHolder>() {

    /**
     * ViewHolder untuk satu item teks.
     */
    class ViewHolder(val textView: TextView) : RecyclerView.ViewHolder(textView)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val textView = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_simple_list_text, parent, false) as TextView
        return ViewHolder(textView)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = items[items.size - 1 - position] // Menampilkan item terbaru di atas
        holder.textView.text = item
    }

    override fun getItemCount() = items.size

    /**
     * Memperbarui data dalam adapter dan me-refresh RecyclerView.
     * @param newItems Daftar string yang baru.
     */
    fun updateData(newItems: List<String>) {
        items = newItems
        notifyDataSetChanged()
    }
}
