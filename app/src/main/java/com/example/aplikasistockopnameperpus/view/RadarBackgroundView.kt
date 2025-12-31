/**
 * @file RadarBackgroundView.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief Komponen UI kustom yang menggambar latar belakang radar dengan animasi sapuan.
 *
 * @description
 * Anggap file ini sebagai "Layar Radar Animasi". Kelas ini adalah sebuah Custom View
 * yang bertanggung jawab penuh untuk menggambar semua elemen visual dari sebuah
 * antarmuka radar, termasuk lingkaran skala, garis sumbu, label sudut, dan
 * efek sapuan (sweep) yang berputar.
 *
 * Animasi sapuan dikelola oleh sebuah Coroutine yang secara berkala memperbarui
 * sudut rotasi dan memicu penggambaran ulang (redraw) pada View.
 */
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
 * Sebuah View kustom yang menampilkan latar belakang bergaya radar, lengkap dengan
 * lingkaran konsentris, garis sumbu, dan animasi sapuan yang berputar.
 *
 * @param context Context dari view.
 * @param attrs Atribut yang di-set dari XML layout.
 * @param defStyleAttr Atribut style default yang akan diterapkan.
 */
class RadarBackgroundView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    // Kumpulan objek Paint untuk menggambar elemen yang berbeda.
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val scanPaint = Paint(Paint.ANTI_ALIAS_FLAG) // Untuk efek sapuan radar.

    private var sweepShader: SweepGradient? = null
    private var matrixScan = Matrix()

    // Variabel untuk geometri dan status.
    private var centerX: Float = 0f
    private var centerY: Float = 0f
    private var radius: Float = 0f
    private var currentScanAngle = 0f // Sudut sapuan saat ini dalam derajat.

    private var animationJob: Job? = null
    private var isScanning = false

    // Konfigurasi tampilan radar.
    private val scaleCount = 4 // Jumlah lingkaran skala.
    private val angleLabels = listOf("0°", "90°", "180°", "270°") // Label sudut.

    init {
        // Inisialisasi properti untuk setiap Paint.
        linePaint.color = Color.parseColor("#4DFFFFFF") // Putih transparan untuk garis.
        linePaint.style = Paint.Style.STROKE
        linePaint.strokeWidth = 2f

        textPaint.color = Color.parseColor("#B3FFFFFF") // Putih lebih jelas untuk teks.
        textPaint.textSize = 28f
        textPaint.textAlign = Paint.Align.CENTER

        // Paint untuk sapuan akan diisi oleh shader.
        scanPaint.style = Paint.Style.FILL_AND_STROKE
    }

    /**
     * Dipanggil saat ukuran view berubah. Digunakan untuk menghitung ulang dimensi
     * seperti titik tengah dan radius.
     */
    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        centerX = w / 2f
        centerY = h / 2f
        radius = (Math.min(w, h) / 2f) * 0.9f // Radius 90% dari setengah dimensi terkecil.

        if (radius > 0) {
            // Inisialisasi SweepGradient untuk efek sapuan radar setelah ukuran valid.
            sweepShader = SweepGradient(
                centerX, centerY,
                intArrayOf(
                    Color.TRANSPARENT,
                    Color.parseColor("#0D00FF00"), // Hijau sangat transparan
                    Color.parseColor("#8000FF00"), // Hijau semi-transparan (puncak)
                    Color.parseColor("#0D00FF00"), // Kembali ke hijau sangat transparan
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.15f, 0.25f, 0.35f, 1f) // Distribusi warna untuk sapuan lebar.
            )
            scanPaint.shader = sweepShader
        }
        Log.d("RadarBackgroundView", "onSizeChanged: w=$w, h=$h, radius=$radius")
    }

    /**
     * Metode utama untuk menggambar semua elemen visual dari radar ke Canvas.
     */
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (radius <= 0) return // Jangan menggambar jika ukuran belum valid.

        // 1. Gambar lingkaran skala konsentris.
        linePaint.alpha = 100 // Transparansi untuk garis skala.
        for (i in 1..scaleCount) {
            canvas.drawCircle(centerX, centerY, radius * (i.toFloat() / scaleCount), linePaint)
        }
        // Gambar lingkaran terluar dengan opasitas lebih tinggi.
        linePaint.alpha = 200
        canvas.drawCircle(centerX, centerY, radius, linePaint)

        // 2. Gambar garis sumbu (horizontal dan vertikal).
        canvas.drawLine(centerX - radius, centerY, centerX + radius, centerY, linePaint)
        canvas.drawLine(centerX, centerY - radius, centerX, centerY + radius, linePaint)

        // 3. Gambar label sudut di luar lingkaran terluar.
        val textRadiusOffset = textPaint.textSize / 3
        val textPathRadius = radius + textPaint.textSize / 2 + textRadiusOffset
        canvas.drawText(angleLabels[0], centerX + textPathRadius - textRadiusOffset * 2, centerY + textPaint.textSize / 3, textPaint) // Kanan (0°)
        canvas.drawText(angleLabels[1], centerX, centerY + textPathRadius, textPaint) // Bawah (90°)
        canvas.drawText(angleLabels[2], centerX - textPathRadius + textRadiusOffset * 2, centerY + textPaint.textSize / 3, textPaint) // Kiri (180°)
        canvas.drawText(angleLabels[3], centerX, centerY - textPathRadius + textPaint.textSize, textPaint) // Atas (270°)

        // 4. Gambar sapuan radar jika animasi sedang berjalan.
        if (isScanning && sweepShader != null) {
            // Rotasi matriks shader sesuai sudut saat ini, dengan offset -90 agar mulai dari atas.
            matrixScan.setRotate(currentScanAngle - 90, centerX, centerY)
            sweepShader?.setLocalMatrix(matrixScan)
            canvas.drawCircle(centerX, centerY, radius, scanPaint)
        }
    }

    /**
     * Memulai animasi sapuan radar. Jika sudah berjalan, tidak melakukan apa-apa.
     */
    fun start() {
        if (isScanning) return
        isScanning = true
        Log.d("RadarBackgroundView", "Starting scan animation")
        animationJob?.cancel() // Batalkan job sebelumnya untuk keamanan.
        animationJob = CoroutineScope(Dispatchers.Main).launch {
            while (isScanning && isActive) {
                currentScanAngle = (currentScanAngle + 2f) % 360 // Perbarui sudut (mengontrol kecepatan).
                postInvalidate() // Minta penggambaran ulang pada UI thread.
                delay(16) // Target sekitar 60 FPS.
            }
        }
    }

    /**
     * Menghentikan animasi sapuan radar dan mereset sudutnya.
     */
    fun stop() {
        if (!isScanning) return
        isScanning = false
        animationJob?.cancel()
        animationJob = null
        currentScanAngle = 0f // Reset sudut.
        postInvalidate() // Gambar ulang sekali lagi untuk menghapus sapuan terakhir.
        Log.d("RadarBackgroundView", "Scan animation stopped")
    }

    /**
     * Dipanggil saat view dilepas dari window. Penting untuk menghentikan animasi
     * untuk mencegah memory leak dan penggunaan CPU yang tidak perlu.
     */
    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        stop()
    }
}
