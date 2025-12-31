/**
 * @file SimpleTextAdapter.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief File ini berfungsi untuk menampilkan daftar teks yang sederhana.
 *
 * @description
 * Anggap file ini sebagai "pengatur papan tulis digital". Tugasnya sangat mendasar,
 * yaitu mengambil serangkaian pesan teks (seperti daftar kode EPC yang baru dipindai)
 * dan menampilkannya sebagai daftar vertikal di layar.
 *
 * Salah satu ciri khasnya adalah ia selalu menampilkan item yang paling baru
 * di posisi paling atas, mirip seperti chat atau log aktivitas, sehingga pengguna
 * dapat dengan mudah melihat kejadian terakhir tanpa perlu scroll ke bawah.
 * Adapter ini biasanya digunakan untuk menampilkan informasi sementara atau log
 * di dalam sebuah halaman.
 */
package com.example.aplikasistockopnameperpus.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.aplikasistockopnameperpus.R

/**
 * Merupakan kelas adapter yang sangat sederhana, dirancang khusus untuk menampilkan
 * daftar data berupa [String] (teks).
 *
 * @param items Daftar awal teks yang akan ditampilkan.
 */
class SimpleTextAdapter(private var items: List<String>) :
    RecyclerView.Adapter<SimpleTextAdapter.ViewHolder>() {

    /**
     * Kelas ini merepresentasikan satu baris tunggal dalam daftar, yang hanya berisi
     * sebuah elemen teks.
     *
     * @property textView Komponen UI yang akan menampilkan teks untuk satu baris.
     */
    class ViewHolder(val textView: TextView) : RecyclerView.ViewHolder(textView)

    /**
     * Fungsi ini dipanggil untuk membuat sebuah "wadah" atau "cetakan" baru untuk
     * satu baris teks.
     *
     * @param parent Grup tampilan tempat baris baru ini akan ditambahkan.
     * @param viewType Tipe tampilan, berguna jika ada beberapa jenis desain baris.
     * @return Sebuah objek [ViewHolder] yang siap diisi dengan sebuah pesan teks.
     */
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val textView = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_simple_list_text, parent, false) as TextView
        return ViewHolder(textView)
    }

    /**
     * Fungsi ini dipanggil untuk mengisi data (teks) ke dalam satu baris yang
     * sudah disiapkan.
     *
     * @param holder Wadah ([ViewHolder]) yang akan diisi data.
     * @param position Posisi atau urutan item dalam daftar.
     */
    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        // Logika untuk menampilkan data terbaru di paling atas.
        // Ia mengambil item dari akhir daftar, bukan dari awal.
        val item = items[items.size - 1 - position]
        holder.textView.text = item
    }

    /**
     * Fungsi yang memberitahu sistem berapa total baris teks yang akan ditampilkan.
     *
     * @return Jumlah total item dalam daftar [items].
     */
    override fun getItemCount() = items.size

    /**
     * Fungsi untuk memperbarui seluruh daftar dengan data teks yang baru.
     *
     * @param newItems Daftar teks baru yang akan menggantikan yang lama.
     */
    fun updateData(newItems: List<String>) {
        items = newItems
        notifyDataSetChanged() // Memberi tahu RecyclerView untuk menggambar ulang seluruh daftar.
    }
}
