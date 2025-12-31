/**
 * @file FilterCriteria.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief Mendefinisikan struktur data untuk menampung kriteria pemfilteran.
 *
 * @description
 * Anggap file ini sebagai "Formulir Filter" digital. Ini adalah sebuah `data class`
 * yang berfungsi untuk membungkus semua pilihan filter yang ditetapkan oleh pengguna
 * di halaman filter. Misalnya, jika pengguna memilih untuk hanya melihat buku yang
 * "HILANG" dengan judul yang mengandung kata "pemrograman", semua informasi itu
 * akan disimpan dalam satu objek [FilterCriteria] ini.
 *
 * Karena mengimplementasikan `Parcelable`, objek ini dapat dengan mudah dikirimkan
 * antar Activity, misalnya dari `StockOpnameActivity` ke `FilterActivity` dan kembali lagi.
 */
package com.example.aplikasistockopnameperpus.model // atau package yang sesuai

import android.os.Parcelable
import com.example.aplikasistockopnameperpus.data.database.OpnameStatus // Sesuaikan dengan path OpnameStatus Anda
import kotlinx.parcelize.Parcelize

/**
 * Sebuah `data class` yang dapat di-parcel (dikirim antar komponen Android) untuk
 * menampung semua kriteria yang digunakan untuk memfilter daftar buku atau laporan.
 *
 * @property opnameStatus Filter berdasarkan status opname buku (misal: FOUND, MISSING).
 * @property titleQuery Filter berdasarkan teks yang terkandung dalam judul buku.
 * @property itemCodeQuery Filter berdasarkan teks yang terkandung dalam kode item buku.
 * @property locationQuery Filter berdasarkan teks yang terkandung dalam nama lokasi.
 * @property epcQuery Filter berdasarkan teks yang terkandung dalam kode EPC RFID.
 * @property scanStartDateMillis Filter untuk item yang dipindai pada atau setelah waktu ini (dalam milidetik).
 * @property scanEndDateMillis Filter untuk item yang dipindai pada atau sebelum waktu ini (dalam milidetik).
 * @property isNewOrUnexpected Filter untuk menampilkan hanya item yang baru/tidak terduga (`true`),
 *                             atau hanya item yang ada di master (`false`). `null` berarti tidak memfilter.
 */
@Parcelize
data class FilterCriteria(
    val opnameStatus: OpnameStatus? = null,
    val titleQuery: String? = null,
    val itemCodeQuery: String? = null,
    val locationQuery: String? = null,
    val epcQuery: String? = null,
    val scanStartDateMillis: Long? = null,
    val scanEndDateMillis: Long? = null,
    val isNewOrUnexpected: Boolean? = null
) : Parcelable
