package com.example.aplikasistockopnameperpus.view

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.util.Log
import android.view.View
import kotlinx.coroutines.*
import kotlin.math.cos
import kotlin.math.sin

/**
 * Custom view yang bertanggung jawab untuk menggambar latar belakang statis dan
 * animasi sapuan (sweep) dari sebuah tampilan radar.
 *
 * Ini termasuk menggambar lingkaran-lingkaran konsentris, garis sumbu, label sudut,
 * dan animasi gradien berputar.
 *
 * @property linePaint Paint untuk garis skala dan sumbu.
 * @property textPaint Paint untuk label sudut.
 * @property scanPaint Paint untuk animasi sapuan gradien.
 * @property sweepShader Gradien yang digunakan untuk efek sapuan.
 * @property isScanning Menandakan apakah animasi sapuan sedang berjalan.
 */
class RadarBackgroundView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val scanPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private var sweepShader: SweepGradient? = null
    private var matrixScan = Matrix()

    private var centerX: Float = 0f
    private var centerY: Float = 0f
    private var radius: Float = 0f
    private var currentScanAngle = 0f

    private var animationJob: Job? = null
    private var isScanning = false

    private val scaleCount = 4
    private val angleLabels = listOf("0°", "90°", "180°", "270°")

    init {
        linePaint.color = Color.parseColor("#4DFFFFFF") // Putih transparan
        linePaint.style = Paint.Style.STROKE
        linePaint.strokeWidth = 2f

        textPaint.color = Color.parseColor("#B3FFFFFF") // Putih lebih jelas
        textPaint.textSize = 28f
        textPaint.textAlign = Paint.Align.CENTER

        scanPaint.style = Paint.Style.FILL_AND_STROKE
    }

    /**
     * Dipanggil saat ukuran view berubah. Digunakan untuk menginisialisasi ulang dimensi,
     * radius, dan shader gradien.
     */
    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        centerX = w / 2f
        centerY = h / 2f
        radius = (minOf(w, h) / 2f) * 0.9f

        if (radius > 0) {
            sweepShader = SweepGradient(
                centerX, centerY,
                intArrayOf(
                    Color.TRANSPARENT,
                    Color.parseColor("#0D00FF00"),
                    Color.parseColor("#8000FF00"),
                    Color.parseColor("#0D00FF00"),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.15f, 0.25f, 0.35f, 1f)
            )
            scanPaint.shader = sweepShader
        }
        Log.d("RadarBackgroundView", "onSizeChanged: w=$w, h=$h, radius=$radius")
    }

    /**
     * Metode utama untuk menggambar view.
     * Menggambar semua elemen latar belakang statis dan animasi sapuan jika aktif.
     */
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (radius <= 0) return

        // Gambar lingkaran skala
        linePaint.alpha = 100
        for (i in 1..scaleCount) {
            canvas.drawCircle(centerX, centerY, radius * (i.toFloat() / scaleCount), linePaint)
        }
        linePaint.alpha = 200
        canvas.drawCircle(centerX, centerY, radius, linePaint)

        // Gambar garis sumbu
        canvas.drawLine(centerX - radius, centerY, centerX + radius, centerY, linePaint)
        canvas.drawLine(centerX, centerY - radius, centerX, centerY + radius, linePaint)

        // Gambar label sudut
        val textRadiusOffset = textPaint.textSize / 3
        val textPathRadius = radius + textPaint.textSize / 2 + textRadiusOffset
        canvas.drawText(angleLabels[0], centerX + textPathRadius - textRadiusOffset * 2, centerY + textPaint.textSize / 3, textPaint)
        canvas.drawText(angleLabels[1], centerX, centerY + textPathRadius, textPaint)
        canvas.drawText(angleLabels[2], centerX - textPathRadius + textRadiusOffset * 2, centerY + textPaint.textSize / 3, textPaint)
        canvas.drawText(angleLabels[3], centerX, centerY - textPathRadius + textPaint.textSize, textPaint)

        // Gambar sapuan radar
        if (isScanning && sweepShader != null) {
            matrixScan.setRotate(currentScanAngle - 90, centerX, centerY) // -90 untuk mulai dari atas
            sweepShader?.setLocalMatrix(matrixScan)
            canvas.drawCircle(centerX, centerY, radius, scanPaint)
        }
    }

    /**
     * Memulai animasi sapuan radar.
     */
    fun start() {
        if (isScanning) return
        isScanning = true
        Log.d("RadarBackgroundView", "Starting scan animation")
        animationJob?.cancel()
        animationJob = CoroutineScope(Dispatchers.Main).launch {
            while (isScanning && isActive) {
                currentScanAngle = (currentScanAngle + 2f) % 360
                postInvalidate()
                delay(16) // ~60 FPS
            }
        }
    }

    /**
     * Menghentikan animasi sapuan radar.
     */
    fun stop() {
        if (!isScanning) return
        isScanning = false
        animationJob?.cancel()
        animationJob = null
        currentScanAngle = 0f
        postInvalidate()
        Log.d("RadarBackgroundView", "Scan animation stopped")
    }

    /**
     * Dipanggil saat view dilepas dari window. Memastikan animasi berhenti.
     */
    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        stop()
    }
}
