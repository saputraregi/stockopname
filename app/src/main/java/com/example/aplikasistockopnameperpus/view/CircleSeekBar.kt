package com.example.aplikasistockopnameperpus.view

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import androidx.appcompat.widget.AppCompatSeekBar
import androidx.core.content.ContextCompat
import com.example.aplikasistockopnameperpus.R

/**
 * Custom SeekBar dengan thumb (pegangan) berbentuk lingkaran.
 *
 * Kelas ini mewarisi [AppCompatSeekBar] dan memungkinkan kustomisasi tampilan thumb
 * dan progress drawable melalui kode atau layout XML. Secara fungsionalitas, ia bekerja
 * sama seperti SeekBar standar.
 */
class CircleSeekBar @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = android.R.attr.seekBarStyle
) : AppCompatSeekBar(context, attrs, defStyleAttr) {

    init {
        // Atur thumb dan progress drawable dari resource jika belum diatur di XML.
        if (thumb == null) {
            ContextCompat.getDrawable(context, R.drawable.shape_seekbar_circle)?.let {
                thumb = it
            }
        }
        if (progressDrawable == null){
            ContextCompat.getDrawable(context, R.drawable.seekbar_bg)?.let {
                progressDrawable = it
            }
        }
    }
}
