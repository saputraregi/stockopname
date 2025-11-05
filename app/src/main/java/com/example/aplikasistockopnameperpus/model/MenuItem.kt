package com.example.aplikasistockopnameperpus.model

/**
 * Merepresentasikan satu item dalam menu utama aplikasi.
 *
 * @property title Teks yang akan ditampilkan untuk item menu.
 * @property iconResId Resource ID dari ikon drawable untuk item menu.
 * @property actionId Aksi [MenuAction] yang akan dieksekusi saat item ini dipilih.
 */
data class MenuItem(
    val title: String,
    val iconResId: Int,
    val actionId: MenuAction
)
