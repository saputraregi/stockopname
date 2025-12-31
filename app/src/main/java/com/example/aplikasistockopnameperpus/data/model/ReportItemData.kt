/**
 * @file ReportItemData.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief Mendefinisikan struktur data untuk menggabungkan hasil query dari beberapa tabel.
 *
 * @description
 * Anggap file ini sebagai "Formulir Gabungan". Kelas ini bukanlah sebuah tabel di dalam
 * database, melainkan sebuah DTO (Data Transfer Object). Fungsinya adalah sebagai wadah
 * sementara untuk menampung data yang berasal dari penggabungan (JOIN) antara tabel
 * [StockOpnameItem] dan tabel [BookMaster].
 *
 * Saat DAO menjalankan query untuk mengambil rincian laporan, ia akan mengisi objek ini.
 * Dengan demikian, bagian lain dari aplikasi (seperti ViewModel) dapat dengan mudah mengakses
 * informasi dari kedua tabel tersebut melalui satu objek tunggal, tanpa perlu melakukan
 * query atau pemrosesan tambahan.
 */
package com.example.aplikasistockopnameperpus.data.model // Atau package yang sesuai

import androidx.room.Embedded
import com.example.aplikasistockopnameperpus.data.database.BookMaster
import com.example.aplikasistockopnameperpus.data.database.StockOpnameItem

/**
 * Sebuah Data Transfer Object (DTO) yang menggabungkan data dari [StockOpnameItem]
 * dan [BookMaster] yang terkait.
 *
 * @property stockOpnameItem Objek yang berisi data dari tabel `stock_opname_items`.
 *           Anotasi `@Embedded` dengan `prefix` digunakan untuk memberi nama unik pada
 *           setiap kolom dari tabel ini dalam hasil query, menghindari konflik jika
 *           ada nama kolom yang sama dengan tabel [BookMaster].
 * @property bookMaster Objek yang berisi data dari tabel `book_master`. Dibuat nullable (`?`)
 *           karena query menggunakan `LEFT JOIN`, yang berarti mungkin saja sebuah
 *           [StockOpnameItem] (misalnya dari tag asing) tidak memiliki padanan di [BookMaster].
 */
data class ReportItemData(
    @Embedded(prefix = "soi_")
    val stockOpnameItem: StockOpnameItem,

    @Embedded(prefix = "bm_")
    val bookMaster: BookMaster?
)
