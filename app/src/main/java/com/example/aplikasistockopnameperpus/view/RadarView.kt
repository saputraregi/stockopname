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
 * Custom view komposit yang menggabungkan [RadarBackgroundView] dan [RadarPanelView]
 * untuk menciptakan tampilan radar RFID yang fungsional.
 *
 * View ini bertindak sebagai container yang menumpuk latar belakang (garis-garis dan sapuan)
 * dan panel depan (titik-titik yang merepresentasikan tag RFID).
 *
 * @property radarBackgroundView View untuk latar belakang radar dan animasi sapuan.
 * @property radarPanelView View untuk menampilkan titik-titik tag.
 * @property centerImageView ImageView opsional untuk gambar di tengah radar.
 */
class RadarView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private var radarBackgroundView: RadarBackgroundView
    private var radarPanelView: RadarPanelView
    private var centerImageView: ImageView // Opsional

    init {
        radarBackgroundView = RadarBackgroundView(context, attrs)
        addView(radarBackgroundView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        radarPanelView = RadarPanelView(context, attrs)
        addView(radarPanelView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        centerImageView = ImageView(context)
        val centerImageSize = (60 * resources.displayMetrics.density).toInt()
        val centerParams = LayoutParams(centerImageSize, centerImageSize)
        centerParams.gravity = android.view.Gravity.CENTER
        // addView(centerImageView, centerParams) // Uncomment jika ingin menambahkan gambar di tengah

        attrs?.let {
            val typedArray = context.obtainStyledAttributes(it, R.styleable.RadarView, 0, 0)
            val centerDrawable = typedArray.getDrawable(R.styleable.RadarView_centerImage)
            if (centerDrawable != null) {
                // centerImageView.setImageDrawable(centerDrawable)
            }
            typedArray.recycle()
        }
    }

    /**
     * Mengikat data tag yang terdeteksi ke [RadarPanelView] untuk ditampilkan.
     *
     * @param tags Daftar [RadarUiTag] yang akan ditampilkan sebagai titik di radar.
     * @param targetEpc EPC dari tag yang sedang dicari (untuk penandaan khusus).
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
     * Mengatur rotasi untuk seluruh view radar.
     * @param angle Sudut rotasi dalam derajat.
     */
    fun setRadarRotation(angle: Float) {
        this.rotation = angle
    }

    /**
     * Membersihkan semua titik tag yang ditampilkan di [RadarPanelView].
     */
    fun clearPanel() {
        radarPanelView.clear()
    }
}
