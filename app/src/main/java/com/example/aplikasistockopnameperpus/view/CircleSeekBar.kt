/**
 * @file CircleSeekBar.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief Komponen UI kustom yang meng-extend AppCompatSeekBar dengan tampilan spesifik.
 *
 * @description
 * Anggap file ini sebagai "Slider Kustom dengan Thumb Bulat". Kelas ini adalah
 * sebuah Custom View yang mewarisi [AppCompatSeekBar] untuk memberikan tampilan
 * yang konsisten dengan desain aplikasi, terutama pada bagian thumb (gagang geser)
 * dan progress track (jalur progres).
 *
 * Logika utamanya adalah mengatur drawable untuk thumb dan progress secara
 * programatik jika belum diatur melalui XML, memastikan tampilan yang diinginkan
 * selalu diterapkan.
 */
package com.example.aplikasistockopnameperpus.view

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import androidx.appcompat.widget.AppCompatSeekBar
import androidx.core.content.ContextCompat
import com.example.aplikasistockopnameperpus.R // Pastikan R.drawable.shape_seekbar_circle dan R.drawable.seekbar_bg ada

/**
 * Sebuah [AppCompatSeekBar] kustom yang menggunakan drawable lingkaran untuk thumb-nya
 * dan drawable latar belakang kustom untuk track-nya.
 *
 * @param context Context dari view.
 * @param attrs Atribut yang di-set dari XML layout.
 * @param defStyleAttr Atribut style default yang akan diterapkan.
 */
class CircleSeekBar @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = android.R.attr.seekBarStyle // Menggunakan style default seekbar sebagai basis
) : AppCompatSeekBar(context, attrs, defStyleAttr) {

    init {
        // Blok inisialisasi ini dipanggil saat view dibuat.
        // Tujuannya adalah untuk mengatur drawable default jika tidak dispesifikasikan di XML.

        // Jika thumb (gagang geser) belum diatur di layout XML (android:thumb),
        // atur secara programatik menggunakan drawable lingkaran.
        if (thumb == null) {
            ContextCompat.getDrawable(context, R.drawable.shape_seekbar_circle)?.let {
                thumb = it
            }
        }

        // Jika progressDrawable (track/jalur seekbar) belum diatur di layout XML (android:progressDrawable),
        // atur secara programatik menggunakan drawable latar belakang kustom.
        if (progressDrawable == null){
            ContextCompat.getDrawable(context, R.drawable.seekbar_bg)?.let {
                progressDrawable = it
            }
        }

        // Placeholder jika Anda ingin menambahkan atribut kustom di masa depan.
        // Contoh: <com...CircleSeekBar app:custom_attribute="value" />
        // attrs?.let {
        //     val typedArray = context.obtainStyledAttributes(it, R.styleable.CircleSeekBar, 0, 0)
        //     // ... ambil nilai atribut kustom di sini ...
        //     typedArray.recycle()
        // }
    }

    // Override onDraw() tidak diperlukan saat ini karena kita hanya mengandalkan
    // penggambaran standar yang dilakukan oleh superclass (AppCompatSeekBar)
    // berdasarkan thumb dan progressDrawable yang telah kita set.
    // Jika Anda perlu menggambar elemen tambahan di atas atau di bawah seekbar
    // (misalnya, label atau titik-titik), Anda bisa menambahkan logikanya di sini.
    // override fun onDraw(canvas: Canvas) {
    //     super.onDraw(canvas)
    //     // Logika drawing kustom di sini jika perlu.
    // }
}
