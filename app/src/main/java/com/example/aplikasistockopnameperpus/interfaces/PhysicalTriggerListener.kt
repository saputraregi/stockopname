/**
 * @file PhysicalTriggerListener.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief Mendefinisikan sebuah kontrak untuk komponen yang dapat merespons tombol fisik.
 *
 * @description
 * Anggap file ini sebagai sebuah "kontrak" atau "standar prosedur" untuk komunikasi.
 * Tujuannya adalah untuk menciptakan jembatan antara Activity (yang mendeteksi penekanan
 * tombol fisik pada perangkat) dan Fragment (yang perlu melakukan sesuatu saat tombol
 * itu ditekan).
 *
 * Activity tidak perlu tahu apa yang harus dilakukan; tugasnya hanya mendeteksi
 * tombol dan memanggil fungsi `onPhysicalTriggerPressed()`. Fragment yang sedang aktif
 * dan mengimplementasikan interface ini akan bertanggung jawab untuk menjalankan
 * aksinya sendiri, seperti memulai atau menghentikan pemindaian.
 */
package com.example.aplikasistockopnameperpus.interfaces // atau package lain

/**
 * Interface yang harus diimplementasikan oleh setiap komponen (biasanya Fragment)
 * yang ingin menerima dan menangani event dari penekanan tombol pemicu fisik
 * pada perangkat.
 */
interface PhysicalTriggerListener {
    /**
     * Fungsi ini akan dipanggil oleh Activity induk ketika tombol pemicu fisik
     * pada perangkat ditekan.
     */
    fun onPhysicalTriggerPressed()
}
