package com.example.aplikasistockopnameperpus.viewmodel

/**
 * Kelas data sederhana yang merepresentasikan entitas lokasi radar.
 *
 * Digunakan sebagai model data internal untuk informasi radar, memisahkan dari
 * kelas entitas SDK yang mungkin lebih kompleks atau terikat pada library eksternal.
 *
 * @property tag EPC dari tag yang terdeteksi.
 * @property value Nilai kekuatan sinyal atau jarak yang dilaporkan SDK.
 * @property angle Sudut deteksi tag (biasanya 0-359 derajat).
 */
data class MyRadarLocationEntity(
    val tag: String,
    val value: Int,
    val angle: Int
)
