package com.example.aplikasistockopnameperpus.model

import android.os.Parcelable
import com.example.aplikasistockopnameperpus.data.database.OpnameStatus
import kotlinx.parcelize.Parcelize

/**
 * Merepresentasikan sekumpulan kriteria yang digunakan untuk memfilter daftar buku.
 *
 * Objek dari kelas ini dapat dikirim antar Activity karena mengimplementasikan [Parcelable].
 * Setiap properti yang bernilai `null` dianggap tidak aktif dan tidak akan digunakan dalam query filter.
 *
 * @property opnameStatus Filter berdasarkan status opname ([OpnameStatus]).
 * @property titleQuery Filter berdasarkan judul buku (pencarian teks parsial).
 * @property itemCodeQuery Filter berdasarkan kode item buku (pencarian teks parsial).
 * @property locationQuery Filter berdasarkan lokasi buku (pencarian teks parsial).
 * @property epcQuery Filter berdasarkan EPC tag RFID (pencarian teks parsial).
 * @property scanStartDateMillis Filter untuk item yang dipindai setelah tanggal ini (dalam milidetik).
 * @property scanEndDateMillis Filter untuk item yang dipindai sebelum tanggal ini (dalam milidetik).
 * @property isNewOrUnexpected Filter untuk item yang ditandai sebagai baru atau tidak terduga (`true`), atau yang tidak (`false`).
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
