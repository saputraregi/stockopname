package com.example.aplikasistockopnameperpus.interfaces

/**
 * Antarmuka (interface) untuk mendelegasikan event penekanan tombol fisik (trigger)
 * dari sebuah Activity ke Fragment yang sedang aktif.
 */
interface PhysicalTriggerListener {
    /**
     * Dipanggil ketika tombol trigger fisik pada perangkat keras ditekan.
     */
    fun onPhysicalTriggerPressed()
}
