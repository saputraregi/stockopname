package com.example.aplikasistockopnameperpus.model

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/**
 * Merepresentasikan data sebuah tag RFID yang telah diproses dan siap untuk ditampilkan
 * di UI radar.
 *
 * @property epc EPC dari tag RFID.
 * @property distanceValue Nilai jarak yang dilaporkan oleh SDK (biasanya 0-100).
 * @property uiAngle Sudut yang telah dikonversi dan siap digunakan untuk rotasi di UI.
 */
@Parcelize
data class RadarUiTag(
    val epc: String,
    val distanceValue: Int,
    val uiAngle: Int
) : Parcelable
