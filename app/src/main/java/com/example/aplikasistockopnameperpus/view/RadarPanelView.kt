/**
 * @file RadarPanelView.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief Komponen UI kustom yang menggambar titik-titik tag pada antarmuka radar.
 *
 * @description
 * Anggap file ini sebagai "Layar Titik Radar". Kelas ini adalah sebuah Custom View
 * yang bertugas untuk memvisualisasikan data posisi tag RFID yang terdeteksi.
 * Ia menerima daftar objek [RadarUiTag], kemudian menghitung dan menggambar posisi
 * setiap tag sebagai sebuah titik (lingkaran) di atas latar belakang radar.
 *
 * View ini juga mampu membedakan antara tag biasa dengan tag target,
 * menggambarnya dengan warna dan ukuran yang berbeda untuk penekanan visual.
 */
package com.example.aplikasistockopnameperpus.view

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.util.Log
import android.view.View
import com.example.aplikasistockopnameperpus.model.RadarUiTag
import kotlin.math.cos
import kotlin.math.sin

/**
 * Sebuah View kustom yang menampilkan titik-titik representasi dari tag RFID yang
 * terdeteksi pada sebuah panel radar.
 *
 * @param context Context dari view.
 * @param attrs Atribut yang di-set dari XML layout.
 * @param defStyleAttr Atribut style default yang akan diterapkan.
 */
class RadarPanelView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    // Paint untuk menggambar tag biasa (bukan target).
    private val defaultTagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#8000AFFF") // Biru semi-transparan
        style = Paint.Style.FILL
    }
    // Paint untuk menggambar tag yang sedang dicari (target).
    private val targetTagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFFFD700") // Kuning/Emas solid
        style = Paint.Style.FILL
    }

    private var tagsToDisplay: List<RadarUiTag> = emptyList()
    private var currentTargetEpc: String? = null

    // Variabel untuk geometri radar.
    private var centerX: Float = 0f
    private var centerY: Float = 0f
    private var radius: Float = 0f

    // Konfigurasi ukuran titik.
    private val defaultTagRadius = 12f
    private val targetTagRadius = 18f

    // Nilai rentang kekuatan sinyal dari SDK.
    private val maxValue = 100 // Nilai sinyal terkuat (paling dekat).
    private val minValue = 0   // Nilai sinyal terlemah (paling jauh).

    /**
     * Dipanggil saat ukuran view berubah. Digunakan untuk menghitung ulang dimensi
     * seperti titik tengah dan radius.
     */
    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        centerX = w / 2f
        centerY = h / 2f
        radius = (minOf(w, h) / 2f) * 0.9f // Radius 90% dari setengah dimensi terkecil.
        Log.d("RadarPanelView", "onSizeChanged: w=$w, h=$h, radius=$radius")
    }

    /**
     * Metode utama untuk menggambar semua titik tag ke Canvas.
     */
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (radius <= 0) return // Jangan menggambar jika ukuran belum valid.

        tagsToDisplay.forEach { uiTag ->
            val distanceValue = uiTag.distanceValue
            val epc = uiTag.epc
            val rawAngle = uiTag.uiAngle // Sudut dari SDK (0-180)

            // 1. Normalisasi jarak: Mengubah nilai sinyal (0-100) menjadi fraksi (0.0-1.0).
            //    Nilai 100 (paling dekat) akan menjadi 0.0 (di pusat).
            //    Nilai 0 (paling jauh) akan menjadi 1.0 (di tepi).
            val normalizedDistance = (maxValue - distanceValue).toFloat() / (maxValue - minValue).toFloat()
            val distanceOnRadar = normalizedDistance * radius

            // 2. Konversi sudut SDK ke sudut Canvas.
            //    Sudut SDK (0=kiri, 90=depan, 180=kanan) perlu disesuaikan dengan
            //    sistem koordinat Canvas (0=kanan, 90=bawah, 180=kiri, 270=atas).
            //    Offset -180 memetakan 180 (kanan) ke 0 (kanan di canvas).
            val canvasAngle = rawAngle - 180
            val angleInRad = Math.toRadians(canvasAngle.toDouble())

            // 3. Hitung posisi X dan Y menggunakan trigonometri.
            val tagX = centerX + (distanceOnRadar * cos(angleInRad)).toFloat()
            val tagY = centerY + (distanceOnRadar * sin(angleInRad)).toFloat()

            // 4. Pilih Paint dan radius berdasarkan apakah tag ini adalah target atau bukan.
            val paintToUse = if (epc == currentTargetEpc && !currentTargetEpc.isNullOrEmpty()) {
                targetTagPaint
            } else {
                defaultTagPaint
            }
            val pointRadius = if (epc == currentTargetEpc && !currentTargetEpc.isNullOrEmpty()) {
                targetTagRadius
            } else {
                defaultTagRadius
            }

            // 5. Gambar titik (lingkaran) di posisi yang telah dihitung.
            canvas.drawCircle(tagX, tagY, pointRadius, paintToUse)

            if (tagsToDisplay.firstOrNull() == uiTag) {
                Log.d("RadarPanelView_Draw", "Raw: $rawAngle, CanvasAngle: $canvasAngle, X: $tagX, Y: $tagY")
            }
        }
    }

    /**
     * Mengatur daftar tag yang akan ditampilkan dan EPC dari tag target.
     * Setelah data diatur, metode ini akan memicu penggambaran ulang (redraw) pada View.
     *
     * @param newTags Daftar [RadarUiTag] baru yang akan digambar.
     * @param targetEpc EPC dari tag yang sedang dicari, untuk penandaan visual.
     */
    fun setTags(newTags: List<RadarUiTag>, targetEpc: String?) {
        this.tagsToDisplay = newTags
        this.currentTargetEpc = targetEpc
        invalidate() // Meminta View untuk menggambar ulang dengan data yang baru.
    }

    /**
     * Menghapus semua titik tag dari panel dan memicu penggambaran ulang.
     */
    fun clear() {
        this.tagsToDisplay = emptyList()
        this.currentTargetEpc = null
        invalidate()
    }
}
