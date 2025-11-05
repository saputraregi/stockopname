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
 * Custom view yang bertanggung jawab untuk menggambar titik-titik yang merepresentasikan tag RFID
 * di atas sebuah panel radar.
 *
 * View ini menghitung posisi setiap tag berdasarkan sudut dan jarak yang diterima,
 * lalu menggambarkannya sebagai lingkaran di atas canvas.
 *
 * @property defaultTagPaint Paint untuk tag biasa.
 * @property targetTagPaint Paint untuk tag yang menjadi target pencarian.
 * @property tagsToDisplay Daftar [RadarUiTag] yang akan ditampilkan.
 * @property currentTargetEpc EPC dari tag yang menjadi target.
 */
class RadarPanelView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val defaultTagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#8000AFFF") // Biru
        style = Paint.Style.FILL
    }
    private val targetTagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFFFD700") // Kuning/Emas
        style = Paint.Style.FILL
    }

    private var tagsToDisplay: List<RadarUiTag> = emptyList()
    private var currentTargetEpc: String? = null

    private var centerX: Float = 0f
    private var centerY: Float = 0f
    private var radius: Float = 0f

    private val defaultTagRadius = 12f
    private val targetTagRadius = 18f

    private val maxValue = 100 // Nilai jarak maksimum dari SDK (paling dekat)
    private val minValue = 0   // Nilai jarak minimum dari SDK (paling jauh)

    /**
     * Dipanggil saat ukuran view berubah. Digunakan untuk menghitung ulang
     * dimensi pusat dan radius radar.
     */
    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        centerX = w / 2f
        centerY = h / 2f
        radius = (minOf(w, h) / 2f) * 0.9f // Radius efektif 90% dari ukuran view
        Log.d("RadarPanelView", "onSizeChanged: w=$w, h=$h, radius=$radius")
    }

    /**
     * Metode utama untuk menggambar view.
     * Menggambar setiap tag dari [tagsToDisplay] sebagai lingkaran pada posisi yang sesuai.
     */
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (radius <= 0) return

        tagsToDisplay.forEach { uiTag ->
            val distanceValue = uiTag.distanceValue
            val epc = uiTag.epc
            val uiAngle = uiTag.uiAngle

            // Normalisasi jarak: nilai 100 (dekat) -> jarak kecil, nilai 0 (jauh) -> jarak besar
            val normalizedDistance = (maxValue - distanceValue).toFloat() / (maxValue - minValue).toFloat()
            val distanceOnRadar = normalizedDistance * radius

            // Konversi sudut ke radian (dengan koreksi 90 derajat karena 0 di Android adalah ke kanan)
            val angleInRad = Math.toRadians(uiAngle.toDouble() - 90.0)

            val tagX = centerX + (distanceOnRadar * cos(angleInRad)).toFloat()
            val tagY = centerY + (distanceOnRadar * sin(angleInRad)).toFloat()

            val paintToUse: Paint
            val pointRadius: Float
            if (epc == currentTargetEpc && !currentTargetEpc.isNullOrEmpty()) {
                paintToUse = targetTagPaint
                pointRadius = targetTagRadius
            } else {
                paintToUse = defaultTagPaint
                pointRadius = defaultTagRadius
            }

            canvas.drawCircle(tagX, tagY, pointRadius, paintToUse)
            Log.d("RadarPanelView_Draw", "Tag EPC: $epc, Angle: $uiAngle, Dist: $distanceOnRadar, X: $tagX, Y: $tagY")
        }
    }

    /**
     * Mengatur daftar tag yang akan ditampilkan dan memicu penggambaran ulang.
     * @param newTags Daftar [RadarUiTag] yang baru.
     * @param targetEpc EPC dari tag yang menjadi target.
     */
    fun setTags(newTags: List<RadarUiTag>, targetEpc: String?) {
        this.tagsToDisplay = newTags
        this.currentTargetEpc = targetEpc
        invalidate() // Memicu onDraw()
        Log.d("RadarPanelView", "setTags called. Tag count: ${newTags.size}, Target: $targetEpc")
    }

    /**
     * Menghapus semua tag dari tampilan dan memicu penggambaran ulang.
     */
    fun clear() {
        this.tagsToDisplay = emptyList()
        this.currentTargetEpc = null
        invalidate()
        Log.d("RadarPanelView", "Panel cleared")
    }
}
