/**
 * @file RadarUiTag.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief Mendefinisikan struktur data untuk satu tag yang ditampilkan di UI Radar.
 *
 * @description
 * Anggap file ini sebagai "Objek Data Titik Radar". Ini adalah sebuah `data class`
 * yang berfungsi untuk membungkus informasi yang relevan dari sebuah tag RFID
 * agar siap ditampilkan di antarmuka pengguna (UI) fitur Radar.
 *
 * Daripada menggunakan objek data mentah dari SDK, kelas ini menyederhanakannya
 * menjadi data yang siap pakai: EPC tag, nilai jarak/kekuatan sinyal, dan sudut
 * di mana tag terdeteksi.
 */
package com.example.aplikasistockopnameperpus.model // atau lokasi model Anda

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/**
 * Sebuah `data class` yang dapat di-parcel (dikirim antar komponen Android) untuk
 * merepresentasikan satu tag yang terdeteksi dalam mode Radar.
 * Kelas ini menyederhanakan data dari SDK menjadi format yang siap digunakan oleh UI.
 *
 * @property epc Kode EPC unik dari tag yang terdeteksi.
 * @property distanceValue Nilai kekuatan sinyal atau jarak yang diterima dari SDK (biasanya 0-100).
 *                       Ini digunakan untuk menentukan posisi vertikal/jarak titik di UI radar.
 * @property uiAngle Sudut deteksi tag yang sudah diolah dan siap digunakan oleh UI
 *                   untuk menentukan posisi horizontal titik di radar.
 */
@Parcelize
data class RadarUiTag(
    val epc: String,
    val distanceValue: Int,
    val uiAngle: Int
) : Parcelable
