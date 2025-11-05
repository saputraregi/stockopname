package com.example.aplikasistockopnameperpus.data.model

import androidx.room.Embedded
import com.example.aplikasistockopnameperpus.data.database.BookMaster
import com.example.aplikasistockopnameperpus.data.database.StockOpnameItem

/**
 * Data Transfer Object (DTO) untuk menggabungkan data dari [StockOpnameItem] dan [BookMaster].
 *
 * Kelas ini digunakan oleh Room untuk memetakan hasil dari query JOIN antara tabel
 * `stock_opname_items` dan `book_master`. Ini memungkinkan untuk menampilkan informasi
 * lengkap dari sebuah item laporan dalam satu objek.
 *
 * @property stockOpnameItem Objek yang berisi data dari tabel [StockOpnameItem],
 *   seperti EPC yang dipindai dan status opname. Prefix "soi_" digunakan dalam query.
 * @property bookMaster Objek yang berisi data master buku dari tabel [BookMaster].
 *   Bisa `null` jika [StockOpnameItem] adalah item baru atau tidak terduga yang tidak
 *   memiliki entri di master data (hasil dari LEFT JOIN). Prefix "bm_" digunakan dalam query.
 */
data class ReportItemData(
    @Embedded(prefix = "soi_")
    val stockOpnameItem: StockOpnameItem,

    @Embedded(prefix = "bm_")
    val bookMaster: BookMaster?
)
