/**
 * @file RadarView.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief Komponen UI komposit yang menggabungkan beberapa view untuk menciptakan antarmuka radar.
 *
 * @description
 * Anggap file ini sebagai "Sutradara Panggung Radar". Sebagai sebuah [FrameLayout],
 * kelas ini tidak menggambar elemen radar secara langsung. Sebaliknya, ia bertugas
 * untuk menggabungkan dan mengelola child view lain:
 * 1. [RadarBackgroundView]: Untuk menggambar latar belakang statis dan animasi sapuan.
 * 2. [RadarPanelView]: Untuk menggambar titik-titik dinamis yang merepresentasikan tag.
 *
 * Ia menyediakan antarmuka (API) yang sederhana untuk dikontrol oleh Activity atau ViewModel.
 */
package com.example.aplikasistockopnameperpus.view

import android.content.Context
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.util.Log
import android.widget.FrameLayout
import android.widget.ImageView
import com.example.aplikasistockopnameperpus.R
import com.example.aplikasistockopnameperpus.model.RadarUiTag

/**
 * Sebuah View komposit yang menggabungkan [RadarBackgroundView] dan [RadarPanelView]
 * untuk menciptakan sebuah antarmuka radar yang fungsional.
 *
 * @param context Context dari view.
 * @param attrs Atribut yang di-set dari XML layout.
 * @param defStyleAttr Atribut style default yang akan diterapkan.
 */
class RadarView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    // View anak yang menyusun RadarView ini.
    private var radarBackgroundView: RadarBackgroundView
    private var radarPanelView: RadarPanelView
    private var centerImageView: ImageView // Opsional, untuk ikon di tengah.

    init {
        // 1. Buat dan tambahkan RadarBackgroundView sebagai lapisan paling bawah.
        radarBackgroundView = RadarBackgroundView(context, attrs)
        addView(radarBackgroundView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        // 2. Buat dan tambahkan RadarPanelView di atas background.
        radarPanelView = RadarPanelView(context, attrs)
        addView(radarPanelView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        // 3. (Opsional) Inisialisasi dan tambahkan ImageView di tengah.
        centerImageView = ImageView(context)
        val centerImageSize = (60 * resources.displayMetrics.density).toInt() // Contoh ukuran 60dp
        val centerParams = LayoutParams(centerImageSize, centerImageSize)
        centerParams.gravity = android.view.Gravity.CENTER
        // addView(centerImageView, centerParams) // Uncomment jika ingin ada gambar di tengah.

        // Logika untuk mengambil atribut kustom dari XML.
        attrs?.let {
            val typedArray = context.obtainStyledAttributes(it, R.styleable.RadarView, 0, 0)
            try {
                // Contoh: Ambil drawable untuk gambar tengah dari atribut XML.
                val centerDrawable = typedArray.getDrawable(R.styleable.RadarView_centerImage)
                if (centerDrawable != null) {
                    // centerImageView.setImageDrawable(centerDrawable)
                }
            } finally {
                typedArray.recycle() // Selalu recycle TypedArray setelah digunakan.
            }
        }
    }

    /**
     * Meneruskan data tag yang terdeteksi ke [RadarPanelView] untuk digambar.
     *
     * @param tags Daftar objek [RadarUiTag] yang berisi informasi posisi tag.
     * @param targetEpc EPC dari tag yang sedang dicari, untuk penandaan visual.
     */
    fun bindingData(tags: List<RadarUiTag>, targetEpc: String?) {
        radarPanelView.setTags(tags, targetEpc)
    }

    /**
     * Memulai animasi sapuan pada [RadarBackgroundView].
     */
    fun startRadarAnimation() {
        radarBackgroundView.start()
    }

    /**
     * Menghentikan animasi sapuan pada [RadarBackgroundView].
     */
    fun stopRadarAnimation() {
        radarBackgroundView.stop()
    }

    /**
     * Membersihkan semua titik tag yang ditampilkan pada [RadarPanelView].
     * Berguna untuk mereset tampilan radar.
     */
    fun clearPanel() {
        radarPanelView.clear()
    }
}
