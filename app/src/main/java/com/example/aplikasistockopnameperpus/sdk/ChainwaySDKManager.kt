/**
 * @file ChainwaySDKManager.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief "Manajer Perangkat Keras": Jembatan utama antara aplikasi dan hardware pemindai.
 *
 * @description
 * Kelas ini mengelola seluruh interaksi dengan SDK Chainway (RSCJA). Ia bertugas untuk
 * mengontrol modul fisik RFID (UHF) dan Barcode Scanner yang ada pada perangkat.
 *
 * Tanggung jawab utama kelas ini:
 * 1. Inisialisasi & Koneksi: Membuka jalur komunikasi ke modul UHF dan Barcode.
 * 2. Operasi Pemindaian: Menjalankan pindaian massal (RFID Inventory) dan tunggal (Barcode).
 * 3. Manipulasi Tag: Membaca (Read), menulis (Write), dan mengunci (Lock) memori tag RFID.
 * 4. Radar RFID: Mengelola fitur pelacakan lokasi buku secara visual.
 * 5. Konfigurasi Hardware: Mengatur daya pancar (Power), wilayah frekuensi, dan protokol komunikasi.
 * 6. Manajemen Sumber Daya: Memastikan alat dimatikan dengan benar untuk menghemat baterai.
 *
 * Semua hasil dari hardware (seperti kode buku yang terbaca) dikirimkan kembali ke aplikasi
 * melalui sistem "Callback" agar tampilan layar (UI) bisa langsung diperbarui.
 */

package com.example.aplikasistockopnameperpus.sdk

import android.app.Application
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.rscja.deviceapi.RFIDWithUHFUART
import com.rscja.deviceapi.entity.Gen2Entity
import com.rscja.deviceapi.entity.InventoryModeEntity
import com.rscja.deviceapi.entity.UHFTAGInfo
import com.rscja.deviceapi.interfaces.IUHFInventoryCallback
import com.rscja.deviceapi.exception.ConfigurationException
import com.rscja.barcode.BarcodeDecoder
import com.rscja.barcode.BarcodeFactory
import com.rscja.deviceapi.entity.BarcodeEntity
import com.rscja.deviceapi.entity.RadarLocationEntity
import com.rscja.deviceapi.interfaces.ConnectionStatus
import com.rscja.deviceapi.interfaces.IUHF
import com.rscja.deviceapi.interfaces.IUHFRadarLocationCallback
import com.example.aplikasistockopnameperpus.model.RadarUiTag

/**
 * Objek pembantu untuk menerjemahkan angka kode kesalahan (Error Code) dari SDK
 * menjadi pesan teks yang mudah dipahami oleh manusia.
 */
object ErrorCodeManage {
    // ... (Implementasi ErrorCodeManage.getMessage tetap sama seperti yang terakhir kita diskusikan)
    // Konstanta berdasarkan UhfBase$ErrorCode.java
    private const val SUCCESS = 0
    private const val FAILURE = -1
    private const val ERROR_NO_TAG = 1
    private const val ERROR_INSUFFICIENT_PRIVILEGES = 2
    private const val ERROR_MEMORY_OVERRUN = 3
    private const val ERROR_MEMORY_LOCK = 4
    private const val ERROR_TAG_NO_REPLY = 5
    private const val ERROR_PASSWORD_IS_INCORRECT = 6
    private const val ERROR_RESPONSE_BUFFER_OVERFLOW = 7
    private const val ERROR_NO_ENOUGH_POWER_ON_TAG = 11
    private const val ERROR_OPERATION_FAILED = 255
    private const val ERROR_SEND_FAIL = 252
    private const val ERROR_RECV_FAIL = 253

    /**
     * Mengambil pesan deskriptif berdasarkan angka error dari SDK.
     * @param errorCode Angka kode error yang dihasilkan alat.
     * @return String pesan penjelasan kesalahan.
     */
    fun getMessage(errorCode: Int?): String {
        if (errorCode == null) {
            Log.w("ErrorCodeManage", "Received null error code.")
            return "Unknown SDK error (code not available)"
        }
        val message = when (errorCode) {
            SUCCESS -> "Operation successful"
            FAILURE -> "Operation failed (general failure, code: -1)"
            ERROR_NO_TAG -> "No tag found or detected"
            ERROR_INSUFFICIENT_PRIVILEGES -> "Insufficient privileges for the operation"
            ERROR_MEMORY_OVERRUN -> "Memory overrun"
            ERROR_MEMORY_LOCK -> "Memory is locked"
            ERROR_TAG_NO_REPLY -> "Tag did not reply"
            ERROR_PASSWORD_IS_INCORRECT -> "Access password incorrect"
            ERROR_RESPONSE_BUFFER_OVERFLOW -> "Response buffer overflow"
            ERROR_NO_ENOUGH_POWER_ON_TAG -> "Insufficient power on tag"
            ERROR_OPERATION_FAILED -> "Operation failed (specific, code: 255)"
            ERROR_SEND_FAIL -> "Failed to send command to UHF module"
            ERROR_RECV_FAIL -> "Failed to receive response from UHF module"
            else -> "Unknown or Unmapped SDK Error (Code: $errorCode)"
        }
        Log.d("ErrorCodeManage", "Mapping Error Code: $errorCode -> Message: '$message'")
        return message
    }
}

/**
 * Kelas utama pengelola operasional perangkat keras pemindai.
 */
class ChainwaySDKManager(private val application: Application) {

    /** Objek pengontrol modul RFID UHF. */
    private var uhfReader: RFIDWithUHFUART? = null
    /** Objek pengontrol modul Barcode Scanner. */
    private var barcodeDecoder: BarcodeDecoder? = null

    /** Status apakah sistem perangkat lunak (SDK) UHF sudah dimuat ke memori. */
    private var isUhfSdkInitialized: Boolean = false
    /** Status apakah sistem perangkat lunak (SDK) Barcode sudah dimuat ke memori. */
    private var isBarcodeSdkInitialized: Boolean = false
    /** Status koneksi fisik antara aplikasi dan modul UHF di dalam alat. */
    private var isUhfConnected: Boolean = false
    /** Status koneksi fisik antara aplikasi dan modul Barcode di dalam alat. */
    private var isBarcodeConnected: Boolean = false

    /** Menandakan apakah alat UHF sedang aktif memindai banyak tag (Inventory) atau melacak posisi (Radar). */
    var isUhfDeviceScanning: Boolean = false
        private set
    /** Menandakan apakah laser pemindai Barcode sedang aktif memancar. */
    var isBarcodeDeviceScanning: Boolean = false
        private set
    /** Menandakan apakah sistem pelacakan lokasi visual (Radar) sedang berjalan. */
    var isUhfRadarActive: Boolean = false
        private set

    // --- Kumpulan Pintu Keluar Data (Callbacks) ---
    // Properti ini digunakan oleh layar (Activity/ViewModel) untuk menangkap hasil dari alat.

    /** Dipanggil setiap kali alat menangkap kode identitas (EPC) dari buku melalui sinyal RFID. */
    var onUhfTagScanned: ((epc: String) -> Unit)? = null
    /** Dipanggil saat laser barcode berhasil menerjemahkan kode batang menjadi teks data. */
    var onBarcodeScanned: ((barcodeData: String) -> Unit)? = null
    /** Dipanggil jika terjadi gangguan operasional pada perangkat keras. */
    var onError: ((message: String) -> Unit)? = null
    /** Dipanggil saat proses pindaian massal (Inventory) resmi berakhir. */
    var onUhfInventoryFinished: (() -> Unit)? = null
    /** Dipanggil saat status kabel/koneksi alat berubah (misal: alat dicabut atau mati tiba-tiba). */
    var onDeviceStatusChanged: ((isConnected: Boolean, deviceType: String) -> Unit)? = null
    /** Dipanggil saat proses penulisan identitas baru ke stiker RFID berhasil dilakukan. */
    var onTagWriteSuccess: ((writtenEpc: String) -> Unit)? = null
    /** Dipanggil saat proses penulisan ke stiker RFID gagal (misal: tag menjauh saat proses tulis). */
    var onTagWriteFailed: ((errorMessage: String) -> Unit)? = null
    /** Dipanggil saat kode unik pabrikan (TID) berhasil dibaca dari stiker RFID. */
    var onTagReadTidSuccess: ((tid: String, epcOfTagRead: String?) -> Unit)? = null
    /** Dipanggil jika pembacaan kode unik pabrikan (TID) mengalami kegagalan. */
    var onTagReadTidFailed: ((errorMessage: String) -> Unit)? = null
    /** Dipanggil saat pemindaian satu tag tunggal berhasil mendapatkan kode EPC. */
    var onSingleUhfTagEpcRead: ((epc: String, tidOfTagRead: String?) -> Unit)? = null
    /** Dipanggil jika pemindaian satu tag tunggal gagal menemukan target di sekitar alat. */
    var onSingleUhfTagReadFailed: ((errorMessage: String) -> Unit)? = null
    /** Dipanggil jika penguncian keamanan (Lock) pada memori RFID berhasil. */
    var onTagLockSuccess: (() -> Unit)? = null
    /** Dipanggil jika penguncian keamanan pada memori RFID gagal. */
    var onTagLockFailed: ((errorMessage: String) -> Unit)? = null
    /** Dipanggil saat segala bentuk operasi modul UHF resmi berhenti bekerja. */
    var onUhfOperationStopped: (() -> Unit)? = null
    /** Dipanggil berkali-kali untuk mengirimkan data koordinat tag selama fitur Radar aktif. */
    var onUhfRadarDataUpdated: ((tags: List<RadarUiTag>) -> Unit)? = null
    /** Dipanggil jika terjadi kesalahan teknis saat menjalankan fitur Radar. */
    var onUhfRadarError: ((message: String) -> Unit)? = null
    /** Dipanggil saat fitur Radar visual resmi dimulai. */
    var onUhfRadarStarted: (() -> Unit)? = null
    /** Dipanggil saat fitur Radar visual resmi dihentikan. */
    var onUhfRadarStopped: (() -> Unit)? = null

    companion object {
        /** Label identitas kelas untuk catatan riwayat (log) sistem. */
        private val TAG = ChainwaySDKManager::class.java.simpleName

        // --- Daftar Wilayah Frekuensi UHF ---
        // Konstanta ini menentukan frekuensi radio yang digunakan sesuai standar negara masing-masing.

        /** Standar frekuensi China (840-845MHz). */
        const val REGION_CHINA_840_845 = 0x01
        /** Standar frekuensi China (920-925MHz). */
        const val REGION_CHINA_920_925 = 0x02
        /** Standar frekuensi Eropa (ETSI). */
        const val REGION_ETSI_STANDARD = 0x04
        /** Standar frekuensi Amerika Serikat (FCC). */
        const val REGION_USA_STANDARD = 0x08
        /** Standar frekuensi Korea. */
        const val REGION_KOREA = 0x16
        /** Standar frekuensi Jepang. */
        const val REGION_JAPAN = 0x32
        /** Standar frekuensi Afrika Selatan (915-919MHz). */
        const val REGION_SOUTH_AFRICA_915_919 = 0x33
        /** Standar frekuensi Selandia Baru. */
        const val REGION_NEW_ZEALAND = 0x34
        /** Standar frekuensi Maroko. */
        const val REGION_MOROCCO = 0x80

        /** Pilihan wilayah frekuensi default jika tidak diatur secara manual. */
        const val REGION_DEFAULT = REGION_USA_STANDARD

        /** Protokol komunikasi standar untuk EPC Class 1 Gen 2 (ISO18000-6C). */
        const val PROTOCOL_GEN2 = 0
        /** Nilai koreksi posisi pembacaan awal dari SDK (umumnya 0). */
        private const val SDK_FRONT_OFFSET = 0
    }

    /** Menyimpan nilai sudut mentah yang diterima langsung dari sensor radar hardware. */
    private var sdkRawRadarAngle: Int = 0


    /**
     * Jembatan internal untuk menerima data lokasi radar dari SDK.
     * Mengonversi sudut mentah alat menjadi data yang bisa digambar di layar.
     */
    private val radarCallbackInternal = object : IUHFRadarLocationCallback {
        override fun getAngleValue(angle: Int) {
            // Abaikan
        }

        override fun getLocationValue(list: MutableList<RadarLocationEntity>?) {
            if (list == null) {
                Handler(Looper.getMainLooper()).post { onUhfRadarDataUpdated?.invoke(emptyList()) }
                return
            }

            val processedTags = list.mapNotNull { sdkTag ->
                val rawAngle = sdkTag.angle // SDK: 0 (kiri) -> 90 (depan) -> 180 (kanan)

                // Formula konversi yang benar dan sederhana:
                //val finalUiAngle = rawAngle - 180

                if (sdkTag == list.firstOrNull()){
                    Log.d(TAG, "Konversi Sudut (FINAL) -> Raw: $rawAngle, Final UI: $rawAngle")
                }

                RadarUiTag(
                    epc = sdkTag.tag,
                    distanceValue = sdkTag.value,
                    uiAngle = rawAngle
                )
            }

            Handler(Looper.getMainLooper()).post {
                onUhfRadarDataUpdated?.invoke(processedTags)
            }
        }
    }

// Pastikan callback di Activity/ViewModel Anda mengharapkan sudut yang sudah disesuaikan:
// var onUhfRadarDataUpdated: ((tags: List<RadarLocationEntity>, adjustedUiAngle: Int) -> Unit)? = null

    init {
        Log.d(TAG, "ChainwaySDKManager constructor called.")
    }

    /** Mendapatkan pesan kesalahan terakhir dari modul UHF dalam bentuk teks. */
    private fun getUhfLastErrorString(): String {
        return try {
            val errorCode = uhfReader?.getErrCode()
            ErrorCodeManage.getMessage(errorCode)
        } catch (e: Exception) {
            "Error getting SDK error message: ${e.message}"
        }
    }

    /** Memastikan modul radar siap digunakan, melakukan inisialisasi jika perlu. */
    private fun initUhfRadarIfNeeded(contextPassed: Context): Boolean {
        if (!isDeviceReady("uhf")) {
            initializeModules() // Ini akan mencoba menginisialisasi dan menghubungkan
            if (!isDeviceReady("uhf")) { // Cek lagi setelah upaya
                Log.e(TAG, "UHF Reader tidak siap untuk radar setelah upaya inisialisasi.")
                Handler(Looper.getMainLooper()).post { onUhfRadarError?.invoke("UHF Reader tidak siap.") }
                return false
            }
        }
        return true
    }

    /**
     * Membuka koneksi ke modul hardware UHF dan Barcode.
     * Fungsi ini harus dipanggil di awal aplikasi agar alat bisa bekerja.
     */
    fun initializeModules() {
        Log.i(TAG, "Initializing SDK modules...")
        // Inisialisasi UHF
        try {
            if (uhfReader == null) {
                uhfReader = RFIDWithUHFUART.getInstance()
                Log.d(TAG, "RFIDWithUHFUART.getInstance() called.")
            }
            val currentStatus = try { uhfReader?.getConnectStatus() } catch (e: Exception) { null }

            if (currentStatus == ConnectionStatus.CONNECTED && isUhfSdkInitialized) {
                isUhfConnected = true
                Handler(Looper.getMainLooper()).post { onDeviceStatusChanged?.invoke(true, "UHF") }
                Log.i(TAG, "UHF Reader already initialized and connected.")
            } else {
                Log.d(TAG, "Attempting uhfReader.init(). Current status: $currentStatus, isUhfSdkInitialized: $isUhfSdkInitialized")
                val initSuccess = uhfReader?.init(application.applicationContext) ?: false
                isUhfSdkInitialized = true

                if (initSuccess) {
                    val postInitStatus = try { uhfReader?.getConnectStatus() } catch (e: Exception) { null }
                    isUhfConnected = (postInitStatus == ConnectionStatus.CONNECTED)
                    if (isUhfConnected) {
                        setupUhfListener()
                        Handler(Looper.getMainLooper()).post { onDeviceStatusChanged?.invoke(true, "UHF") }
                        Log.i(TAG, "UHF Reader SDK initialized and connected successfully.")
                    } else {
                        Handler(Looper.getMainLooper()).post { onError?.invoke("UHF SDK initialized, but device not connected (status: $postInitStatus). ${getUhfLastErrorString()}") }
                        Log.e(TAG, "UHF SDK initialized, but device not connected (status: $postInitStatus). ${getUhfLastErrorString()}")
                    }
                } else {
                    isUhfConnected = false
                    Handler(Looper.getMainLooper()).post { onError?.invoke("Gagal inisialisasi modul UHF. ${getUhfLastErrorString()}") }
                    Log.e(TAG, "Failed to initialize UHF Reader SDK. ${getUhfLastErrorString()}")
                }
            }
        } catch (e: ConfigurationException) {
            isUhfSdkInitialized = false; isUhfConnected = false
            Handler(Looper.getMainLooper()).post { onError?.invoke("Error Konfigurasi SDK UHF: ${e.message}") }
            Log.e(TAG, "ConfigurationException during UHF SDK getInstance or init", e)
        } catch (e: Exception) {
            isUhfSdkInitialized = false; isUhfConnected = false
            Handler(Looper.getMainLooper()).post { onError?.invoke("Error saat inisialisasi modul UHF: ${e.message}") }
            Log.e(TAG, "Exception during UHF SDK module initialization", e)
        }

        // Inisialisasi Barcode
        try {
            if (barcodeDecoder == null) {
                barcodeDecoder = BarcodeFactory.getInstance().getBarcodeDecoder()
            }
            if (!isBarcodeSdkInitialized || !isBarcodeConnected) {
                val barcodeOpenSuccess = barcodeDecoder?.open(application.applicationContext) ?: false
                isBarcodeSdkInitialized = true
                isBarcodeConnected = barcodeOpenSuccess
                if (barcodeOpenSuccess) {
                    setupBarcodeListener()
                    Handler(Looper.getMainLooper()).post { onDeviceStatusChanged?.invoke(true, "Barcode") }
                    Log.i(TAG, "Barcode Scanner SDK initialized and opened successfully.")
                } else {
                    Handler(Looper.getMainLooper()).post { onError?.invoke("Gagal membuka modul Barcode.") }
                    Log.e(TAG, "Failed to open Barcode Scanner SDK.")
                }
            } else {
                Log.i(TAG, "Barcode Scanner SDK already initialized and connected.")
            }
        } catch (e: Exception) {
            isBarcodeSdkInitialized = false; isBarcodeConnected = false
            Handler(Looper.getMainLooper()).post { onError?.invoke("Error kritis saat inisialisasi modul Barcode: ${e.message}") }
            Log.e(TAG, "Exception during Barcode Scanner SDK module initialization", e)
        }
    }

    fun connectDevices(): Boolean {
        if (!isUhfConnected || !isBarcodeConnected) {
            Log.w(TAG, "One or more devices not connected. Calling initializeModules(). UHF: $isUhfConnected, Barcode: $isBarcodeConnected")
            initializeModules()
        }
        return isUhfConnected || isBarcodeConnected
    }

    /**
     * Memeriksa apakah modul tertentu siap untuk melakukan pindaian.
     * @param type Jenis modul ("uhf", "barcode", atau "any").
     * @return True jika alat siap.
     */
    fun isDeviceReady(type: String = "any"): Boolean {
        val uhfEffectivelyReady = if (uhfReader != null && isUhfSdkInitialized) {
            try {
                uhfReader?.getConnectStatus() == ConnectionStatus.CONNECTED
            } catch (e: Exception) {
                Log.w(TAG, "Exception checking UHF connect status for isDeviceReady: ${e.message}")
                false
            }
        } else { false }
        if (isUhfConnected != uhfEffectivelyReady) { isUhfConnected = uhfEffectivelyReady }

        val barcodeEffectivelyReady = isBarcodeConnected && barcodeDecoder != null
        return when (type.lowercase()) {
            "uhf" -> uhfEffectivelyReady
            "barcode" -> barcodeEffectivelyReady
            "any" -> uhfEffectivelyReady || barcodeEffectivelyReady
            else -> false
        }
    }

    /**
     * Memulai pemindaian massal tag RFID (Inventory Mode).
     * Alat akan terus mencari tag di sekitar sampai dihentikan.
     */
    fun startUhfInventory() {
        if (!isDeviceReady("uhf")) { Handler(Looper.getMainLooper()).post { onError?.invoke("UHF: Not ready for inventory.") }; return }
        if (isBarcodeDeviceScanning) { Handler(Looper.getMainLooper()).post { onError?.invoke("Hentikan scan barcode dahulu.")}; return }
        if (isUhfRadarActive) {
            Handler(Looper.getMainLooper()).post { onError?.invoke("Hentikan radar dahulu sebelum inventory.") }; return
        }
        if (isUhfDeviceScanning) {
            Log.w(TAG, "UHF inventory scan sudah berjalan (mungkin dari instance/panggilan lain).");
            return
        }

        // --- INI ADALAH PERUBAHAN YANG SANGAT PENTING ---
        Log.d(TAG, "Setting inventory callback to 'inventoryCallback' before starting inventory.")
        uhfReader?.setInventoryCallback(inventoryCallback) // Pastikan 'inventoryCallback' adalah implementasi IUHFInventoryCallback Anda yang benar
        // ---------------------------------------------

        Log.d(TAG, "Attempting to call uhfReader.startInventoryTag(). uhfReader is null: ${uhfReader == null}")
        val started = uhfReader?.startInventoryTag()
        Log.d(TAG, "uhfReader.startInventoryTag() returned: $started")

        if (started == true) {
            isUhfDeviceScanning = true
            Log.i(TAG, "Inventarisasi UHF SDK DIMULAI.")
        } else {
            isUhfDeviceScanning = false
            // ... (blok error Anda) ...
        }
    }

    /** Objek pendengar hasil pemindaian massal RFID dari alat. */
    private val inventoryCallback = object : IUHFInventoryCallback {
        override fun callback(uhfTagInfo: UHFTAGInfo?) { // Nama parameter mungkin berbeda di SDK Anda, sesuaikan
            if (uhfTagInfo != null && !uhfTagInfo.epc.isNullOrEmpty()) {
                Log.d(TAG, "SDK_CALLBACK (inventoryCallback): EPC: ${uhfTagInfo.epc}")
                Handler(Looper.getMainLooper()).post {
                    onUhfTagScanned?.invoke(uhfTagInfo.epc)
                }
            } else {
                Log.w(TAG, "SDK_CALLBACK (inventoryCallback): uhfTagInfo is null or EPC is empty.")
            }
        }
        // Jika ada metode lain di IUHFInventoryCallback (seperti onInventoryStop), implementasikan juga
        // Berdasarkan definisi Anda, sepertinya hanya ada satu metode `callback`.
        // SDK Anda di RFIDWithUHFUART.java juga memiliki metode onInventoryStop di IUHFInventoryCallback yang diimplementasikan di UhfBase.
        // Jadi, callback object Anda mungkin perlu seperti ini jika itu adalah IUHFInventoryCallback yang sama yang digunakan oleh SDK:
    }

    /**
     * Menulis ulang identitas (EPC) baru ke dalam chip RFID.
     * @param epcDataHex Kode identitas baru dalam format Hexadecimal (24 karakter).
     * @param passwordAccess Kata sandi akses tag (default "00000000").
     */
    fun writeUhfTag(epcDataHex: String, currentEpcFilter: String? = null, passwordAccess: String = "00000000") {
        if (!isDeviceReady("uhf")) { Handler(Looper.getMainLooper()).post { onTagWriteFailed?.invoke("UHF not ready for write") }; return }
        if (isUhfDeviceScanning || isBarcodeDeviceScanning) { Handler(Looper.getMainLooper()).post { onTagWriteFailed?.invoke("Device busy") }; return }
        val hexToWrite = epcDataHex.replace(" ", "").uppercase()
        if (hexToWrite.length != 24 || !hexToWrite.matches(Regex("^[0-9A-Fa-f]*$"))) { Handler(Looper.getMainLooper()).post { onTagWriteFailed?.invoke("Format EPC tidak valid: $hexToWrite") }; return }
        if (uhfReader?.isInventorying() == true) {
            Log.w(TAG, "Inventory is running. Stopping before writing tag.")
            uhfReader?.stopInventory()
            try { Thread.sleep(100) } catch (e: InterruptedException) { Thread.currentThread().interrupt() }
        }
        isUhfDeviceScanning = true
        Log.d(TAG, "Attempting to write EPC: $hexToWrite")
        val bankEpc = IUHF.Bank_EPC
        val ptrWordEpc = 2
        val lenWordEpc = hexToWrite.length / 4
        val success = uhfReader?.writeData(passwordAccess, bankEpc, ptrWordEpc, lenWordEpc, hexToWrite)
        if (success == true) { Handler(Looper.getMainLooper()).post { onTagWriteSuccess?.invoke(hexToWrite) } }
        else { Handler(Looper.getMainLooper()).post { onTagWriteFailed?.invoke("Gagal menulis EPC. ${getUhfLastErrorString()}") } }
        isUhfDeviceScanning = false
        Handler(Looper.getMainLooper()).post { onUhfOperationStopped?.invoke() }
    }

    /** Mencari satu tag RFID terdekat dan membaca EPC beserta TID-nya. */
    fun readSingleUhfTagEpcNearby() {
        if (!isDeviceReady("uhf")) { Handler(Looper.getMainLooper()).post { onSingleUhfTagReadFailed?.invoke("UHF not ready") }; return }
        if (isUhfDeviceScanning || isBarcodeDeviceScanning) { Handler(Looper.getMainLooper()).post { onSingleUhfTagReadFailed?.invoke("Device busy") }; return }
        if (uhfReader?.isInventorying() == true) {
            Log.w(TAG, "Inventory is running. Stopping before single tag read.")
            uhfReader?.stopInventory()
            try { Thread.sleep(100) } catch (e: InterruptedException) { Thread.currentThread().interrupt() }
        }
        isUhfDeviceScanning = true
        Log.d(TAG, "Attempting to read single EPC from nearby tag.")
        val tagInfo = uhfReader?.inventorySingleTag()
        if (tagInfo != null && !tagInfo.epc.isNullOrEmpty()) { Handler(Looper.getMainLooper()).post { onSingleUhfTagEpcRead?.invoke(tagInfo.epc, tagInfo.tid) } }
        else { val errorMsg = if (tagInfo != null) "EPC kosong/tidak terbaca." else "Tag tidak ditemukan. ${getUhfLastErrorString()}"; Handler(Looper.getMainLooper()).post { onSingleUhfTagReadFailed?.invoke(errorMsg) } }
        isUhfDeviceScanning = false
        Handler(Looper.getMainLooper()).post { onUhfOperationStopped?.invoke() }
    }

    /**
     * Membaca kode unik pabrikan (TID) dari sebuah tag RFID yang sudah diketahui EPC-nya.
     * Digunakan untuk memastikan keaslian tag atau fitur "Pairing".
     */
    fun readTidFromTagWithEpc(epcToFilterHex: String?, passwordAccess: String = "00000000", tidReadLengthInWords: Int = 6) {
        Log.d(TAG, "readTidFromTagWithEpc called. EPC: $epcToFilterHex, Length: $tidReadLengthInWords words")
        if (!isDeviceReady("uhf")) { Handler(Looper.getMainLooper()).post { onTagReadTidFailed?.invoke("UHF not ready for TID read.") }; return }
        if (epcToFilterHex.isNullOrBlank() || epcToFilterHex.length != 24) { Handler(Looper.getMainLooper()).post { onTagReadTidFailed?.invoke("Valid 24-char EPC filter required. Received: '$epcToFilterHex'") }; return }
        if (isUhfDeviceScanning || isBarcodeDeviceScanning) { Handler(Looper.getMainLooper()).post { onTagReadTidFailed?.invoke("Device busy") }; return }
        if (uhfReader?.isInventorying() == true) {
            Log.i(TAG, "Stopping active UHF inventory before reading TID...")
            uhfReader?.stopInventory()
            try { Thread.sleep(200) } catch (e: InterruptedException) { Thread.currentThread().interrupt(); Handler(Looper.getMainLooper()).post { onTagReadTidFailed?.invoke("Operation interrupted.") }; return }
        }
        isUhfDeviceScanning = true
        try {
            val filterBankSelection = IUHF.Bank_EPC
            val filterPtrBit: Int = 32
            val filterLengthBit: Int = epcToFilterHex.length * 4
            val filterDataHex: String = epcToFilterHex
            val targetBankRead = IUHF.Bank_TID
            val targetPtrWord: Int = 0
            Log.i(TAG, "Reading TID. Filter EPC: $filterDataHex (Bank:$filterBankSelection, PtrBit:$filterPtrBit, LenBit:$filterLengthBit)")
            Log.i(TAG, "Target Read: TID Bank:$targetBankRead, PtrWord:$targetPtrWord, LenWord:$tidReadLengthInWords")
            val tidDataHex = uhfReader?.readData(passwordAccess, filterBankSelection, filterPtrBit, filterLengthBit, filterDataHex, targetBankRead, targetPtrWord, tidReadLengthInWords)
            if (tidDataHex != null) {
                Log.i(TAG, "SDK readData (filter) for TID returned: '$tidDataHex'")
                if (tidDataHex.isNotBlank() && !tidDataHex.all { it == '0' }) { Handler(Looper.getMainLooper()).post { onTagReadTidSuccess?.invoke(tidDataHex, epcToFilterHex) } }
                else { val errorMsg = "Gagal baca TID. SDK return empty/zero: '$tidDataHex'. ${getUhfLastErrorString()}"; Handler(Looper.getMainLooper()).post { onTagReadTidFailed?.invoke(errorMsg) } }
            } else { val errorMsg = "Gagal baca TID. SDK return null. ${getUhfLastErrorString()}"; Handler(Looper.getMainLooper()).post { onTagReadTidFailed?.invoke(errorMsg) } }
        } catch (e: Exception) {
            val errorMsg = "Exception during filtered TID read: ${e.message}"; Log.e(TAG, errorMsg, e); Handler(Looper.getMainLooper()).post { onTagReadTidFailed?.invoke(errorMsg) }
        } finally {
            isUhfDeviceScanning = false; Handler(Looper.getMainLooper()).post { onUhfOperationStopped?.invoke() }
        }
    }

    /**
     * Membaca kode unik pabrikan (TID) dari satu tag RFID yang berada paling dekat dengan alat.
     *
     * Berbeda dengan pembacaan terfilter, fungsi ini akan mencari tag apa pun yang memberikan
     * sinyal terkuat (biasanya yang paling dekat) tanpa mempedulikan kode EPC-nya.
     *
     * @param passwordAccess Kata sandi untuk mengakses area memori tag (default: "00000000").
     * @param tidReadLengthInWords Jumlah kata (words) yang akan dibaca dari bank TID (default: 6 words).
     */
    fun readTidFromNearbyTag(passwordAccess: String = "00000000", tidReadLengthInWords: Int = 6) {
        if (!isDeviceReady("uhf")) { Handler(Looper.getMainLooper()).post { onTagReadTidFailed?.invoke("UHF not ready") }; return }
        if (isUhfDeviceScanning || isBarcodeDeviceScanning) { Handler(Looper.getMainLooper()).post { onTagReadTidFailed?.invoke("Device busy") }; return }
        if (uhfReader?.isInventorying() == true) {
            Log.w(TAG, "Inventory is running. Stopping before reading nearby TID.")
            uhfReader?.stopInventory(); try { Thread.sleep(100) } catch (e: InterruptedException) { Thread.currentThread().interrupt() }
        }
        isUhfDeviceScanning = true
        var tidData: String? = null; var epcOfTag: String? = null
        try {
            val tagInfo = uhfReader?.inventorySingleTag()
            if (tagInfo != null) { epcOfTag = tagInfo.epc; tidData = tagInfo.tid; Log.i(TAG, "Nearby tag: EPC='${epcOfTag}', Reported TID='${tidData}'") }
            if (!tidData.isNullOrBlank() && !tidData.all { it == '0' }) { Handler(Looper.getMainLooper()).post { onTagReadTidSuccess?.invoke(tidData, epcOfTag) } }
            else { val errorMsg = if (tagInfo != null) "TID kosong/tidak terbaca (nearby). ${getUhfLastErrorString()}" else "Tag tidak ditemukan (nearby). ${getUhfLastErrorString()}"; Handler(Looper.getMainLooper()).post { onTagReadTidFailed?.invoke(errorMsg) } }
        } catch (e: Exception) { val errorMsg = "Exception reading TID (nearby): ${e.message}"; Handler(Looper.getMainLooper()).post { onTagReadTidFailed?.invoke(errorMsg) }
        } finally { isUhfDeviceScanning = false; Handler(Looper.getMainLooper()).post { onUhfOperationStopped?.invoke() } }
    }

    /**
     * Membaca kode unik pabrikan (TID) dari tag RFID tertentu dengan menggunakan penyaring EPC.
     *
     * Fungsi ini sangat berguna untuk memastikan bahwa data TID yang dibaca berasal dari tag
     * yang benar-benar diinginkan (tertarget), bukan tag lain yang berada di sekitarnya.
     *
     * @param epcToFilterHex Kode identitas (EPC) 24 karakter yang digunakan sebagai kriteria pencarian tag target.
     * @param passwordAccess Kata sandi akses memori tag (default: "00000000").
     * @param tidReadLengthInWords Jumlah kata (words) yang ingin dibaca dari area memori TID (default: 6 words).
     */
    fun readTidUsingEpcFilter(
        epcToFilterHex: String,
        // Anda mungkin tidak butuh password di sini jika default,
        // atau bisa tambahkan jika readData membutuhkannya & tidak ada default di SDK.
        // Untuk Chainway, password biasanya diperlukan untuk readData.
        passwordAccess: String = "00000000", // Default password
        tidReadLengthInWords: Int = 6 // Default 6 words untuk TID (12 bytes / 24 hex chars)
    ) {
        if (!isDeviceReady("uhf")) {
            Handler(Looper.getMainLooper()).post { onTagReadTidFailed?.invoke("UHF not ready for TID read (filter).") }
            return
        }
        if (epcToFilterHex.isBlank() || epcToFilterHex.length != 24) { // Validasi panjang EPC
            Handler(Looper.getMainLooper()).post { onTagReadTidFailed?.invoke("Invalid EPC format for TID read filter.") }
            return
        }
        if (isUhfDeviceScanning || isBarcodeDeviceScanning) { // Atau hanya isUhfDeviceScanning jika tidak ingin bentrok dengan radar
            Handler(Looper.getMainLooper()).post { onTagReadTidFailed?.invoke("Device busy, cannot read TID (filter).") }
            return
        }
        if (uhfReader?.isInventorying() == true) {
            Log.w(TAG, "Inventory is running. Stopping before filtered TID read.")
            uhfReader?.stopInventory()
            try { Thread.sleep(100) } catch (e: InterruptedException) { Thread.currentThread().interrupt() }
        }

        Log.i(TAG, "Attempting to read TID using EPC filter: $epcToFilterHex")
        val tidDataHex = uhfReader?.readData(
            passwordAccess, // Password
            IUHF.Bank_EPC,  // Bank untuk filter
            32,             // Pointer awal filter (setelah PC word) dalam bit
            epcToFilterHex.length * 4, // Panjang data filter dalam bit
            epcToFilterHex, // Data EPC untuk filter
            IUHF.Bank_TID,  // Bank yang akan dibaca (TID)
            0,              // Alamat awal baca di TID bank (word)
            tidReadLengthInWords  // Jumlah word yang akan dibaca
        )

        Log.i(TAG, "SDK readData (filter) for TID returned: '$tidDataHex'")

        if (tidDataHex != null && tidDataHex.isNotBlank() && !tidDataHex.all { it == '0' }) {
            // EPC yang digunakan untuk filter bisa dikirim kembali sebagai epcAssociated
            Handler(Looper.getMainLooper()).post { onTagReadTidSuccess?.invoke(tidDataHex, epcToFilterHex) }
        } else {
            val errorMsg = if (tidDataHex == null) "Tag tidak merespons atau error SDK. ${getUhfLastErrorString()}"
            else "TID yang dibaca kosong atau tidak valid."
            Handler(Looper.getMainLooper()).post { onTagReadTidFailed?.invoke(errorMsg) }
        }
        // Operasi ini singkat, tidak perlu set isUhfDeviceScanning = false secara eksplisit di sini
        // kecuali Anda menyetelnya true di awal fungsi ini.
        // Jika Anda menambahkan isUhfDeviceScanning = true di awal, jangan lupa set false dan panggil onUhfOperationStopped
    }

    /**
     * Mengunci memori tag (Lock) agar tidak bisa diubah-ubah lagi.
     * @param targetEpc Tag yang akan dikunci.
     * @param passwordAccess Password akses tag.
     * @param lockBank Area memori yang akan dikunci (EPC, USER, TID, dll).
     * @param lockAction Jenis penguncian (Lock, Unlock, Permanent Lock, dll).
     */
    fun lockUhfTag(targetEpc: String?, passwordAccess: String, lockBank: Int, lockAction: Int) {
        if (!isDeviceReady("uhf")) { Handler(Looper.getMainLooper()).post { onTagLockFailed?.invoke("UHF not ready for lock") }; return }
        if (isUhfDeviceScanning || isBarcodeDeviceScanning) { Handler(Looper.getMainLooper()).post { onTagLockFailed?.invoke("Device busy") }; return }
        if (uhfReader?.isInventorying() == true) {
            Log.w(TAG, "Inventory is running. Stopping before lock operation.")
            uhfReader?.stopInventory(); try { Thread.sleep(100) } catch (e: InterruptedException) { Thread.currentThread().interrupt() }
        }
        isUhfDeviceScanning = true
        Log.i(TAG, "Attempting lock: TargetEPC=$targetEpc, BankMask=$lockBank, ActionMask=$lockAction. AccessPwd: $passwordAccess")
        var success = false
        try {
            val banksToModify = ArrayList<Int>() // ArrayList<Integer> in Java
            // TODO: VERIFIKASI PEMETAAN lockBank dan lockAction ke parameter generateLockCode.
            // Ini adalah placeholder dan mungkin perlu logika yang lebih kompleks
            // tergantung bagaimana Anda ingin UI mengontrol bank dan aksi lock.
            // Contoh: if (lockBank == IUHF.LockBank_EPC) banksToModify.add(IUHF.LockBank_EPC)
            // Untuk sekarang, asumsikan lockBank adalah bank yang akan di-pass langsung.
            banksToModify.add(lockBank)

            val lockPayloadString = uhfReader?.generateLockCode(banksToModify, lockAction)
            if (lockPayloadString != null) {
                if (!targetEpc.isNullOrBlank()) {
                    val filterBankForLock = IUHF.Bank_EPC
                    val filterPtrForLock = 32
                    val filterLenForLock = targetEpc.length * 4
                    success = uhfReader?.lockMem(passwordAccess, filterBankForLock, filterPtrForLock, filterLenForLock, targetEpc, lockPayloadString) ?: false
                } else {
                    success = uhfReader?.lockMem(passwordAccess, lockPayloadString) ?: false
                }
            } else { Log.e(TAG, "Gagal membuat lock payload.") }
        } catch (e: Exception) { Log.e(TAG, "Exception selama operasi lock: ${e.message}", e); success = false }
        if (!success) { Handler(Looper.getMainLooper()).post { onTagLockFailed?.invoke("Gagal melakukan lock. ${getUhfLastErrorString()}") } }
        else { Handler(Looper.getMainLooper()).post { onTagLockSuccess?.invoke() } }
        isUhfDeviceScanning = false
        Handler(Looper.getMainLooper()).post { onUhfOperationStopped?.invoke() }
    }

    /**
     * Menjalankan fitur Radar Visual untuk mencari keberadaan sebuah buku (EPC) tertentu.
     * @param context Konteks aplikasi.
     * @param targetEpc Kode EPC buku yang ingin dicari lokasinya.
     */
    fun startUhfRadar(context: Context, targetEpc: String?) {
        if (!initUhfRadarIfNeeded(context)) return
        if (isUhfRadarActive) { Log.w(TAG, "Radar UHF sudah aktif."); return }
        if (isUhfDeviceScanning && !isUhfRadarActive) { Handler(Looper.getMainLooper()).post { onUhfRadarError?.invoke("Hentikan inventory dahulu.") }; return }
        if (uhfReader?.isInventorying() == true) {
            Log.w(TAG, "Inventory is running. Stopping before starting radar.")
            uhfReader?.stopInventory(); try { Thread.sleep(100) } catch (e: InterruptedException) { Thread.currentThread().interrupt() }
        }

        // Penyesuaian di sini:
        sdkRawRadarAngle = 0 // Reset sudut mentah SDK saat memulai radar baru

        val bank = IUHF.Bank_EPC
        val address = 32
        // val tidak perlu lagi di sini jika currentRadarAngle sudah diganti namanya
        // menjadi sdkRawRadarAngle dan merupakan variabel kelas.

        Log.d(TAG, "Starting radar. Initial sdkRawRadarAngle set to 0.")
        val success = uhfReader?.startRadarLocation(context, targetEpc, bank, address, radarCallbackInternal)

        if (success == true) {
            isUhfRadarActive = true
            isUhfDeviceScanning = true // Radar juga dianggap sebagai operasi "scanning" pada perangkat UHF
            Handler(Looper.getMainLooper()).post { onUhfRadarStarted?.invoke() }
            Log.i(TAG, "Pelacakan radar UHF DIMULAI untuk EPC: $targetEpc")
        } else {
            isUhfRadarActive = false
            isUhfDeviceScanning = false
            val errorMsg = "Gagal memulai radar. ${getUhfLastErrorString()}"
            Handler(Looper.getMainLooper()).post { onUhfRadarError?.invoke(errorMsg) }
            Log.e(TAG, errorMsg)
        }
    }

    /** Menghentikan fitur radar visual. */
    fun stopUhfRadar() {
        if (!isUhfRadarActive) { Log.w(TAG, "Radar UHF tidak aktif."); return }
        Log.d(TAG, "Attempting to stop UHF Radar.")
        val result = uhfReader?.stopRadarLocation()
        // uhfReader?.stopInventory() // Opsional: coba tambahkan ini untuk melihat apakah berpengaruh

        isUhfRadarActive = false
        isUhfDeviceScanning = false // Ini sudah benar
        Log.i(TAG, "Perintah stop radar dikirim. Hasil SDK: $result. UHF Radar DIHENTIKAN.")
        Handler(Looper.getMainLooper()).post { onUhfRadarStopped?.invoke() }
        if (result != true) { Handler(Looper.getMainLooper()).post { onUhfRadarError?.invoke("SDK gagal stop radar. ${getUhfLastErrorString()}") } }

        // Pertimbangkan juga untuk me-null-kan callback radar di sini jika SDK tidak melakukannya
        // uhfReader?.setRadarLocationCallback(null) // Atau apa pun metode untuk clear callback radar
    }

    /** Mengatur sensitivitas jarak deteksi radar (parameter 0-100). */
    fun setUhfRadarDynamicDistance(parameter: Int): Boolean {
        if (!isDeviceReady("uhf")) { Handler(Looper.getMainLooper()).post { onUhfRadarError?.invoke("UHF: Gagal Set Jarak Radar (Not Ready)") }; return false }
        val success = uhfReader?.setDynamicDistance(parameter)
        if (success == true) { Log.i(TAG, "Jarak dinamis radar diatur: $parameter") }
        else { val errorMsg = "SDK gagal set jarak dinamis radar. ${getUhfLastErrorString()}"; Handler(Looper.getMainLooper()).post { onUhfRadarError?.invoke(errorMsg) }; Log.e(TAG, errorMsg) }
        return success ?: false
    }

    /** Menghentikan seluruh operasi aktif pada modul RFID (Inventory atau Radar). */
    fun stopUhfOperation() {
        if (isUhfRadarActive) { stopUhfRadar() }
        else if (isUhfDeviceScanning) {
            uhfReader?.stopInventory(); isUhfDeviceScanning = false
            Handler(Looper.getMainLooper()).post { onUhfOperationStopped?.invoke(); onUhfInventoryFinished?.invoke() }; Log.i(TAG, "Operasi UHF inventory dihentikan.")
        } else { Handler(Looper.getMainLooper()).post { onUhfOperationStopped?.invoke() }; Log.i(TAG, "Tidak ada operasi UHF aktif untuk dihentikan.") }
    }

    /** Menyalakan laser pemindai Barcode. */
    fun startBarcodeScan() {
        if (!isDeviceReady("barcode")) { Handler(Looper.getMainLooper()).post { onError?.invoke("Barcode: Not ready.")}; return }
        if (isUhfDeviceScanning) { Handler(Looper.getMainLooper()).post { onError?.invoke("Hentikan operasi UHF dahulu.")}; return }
        if (isBarcodeDeviceScanning) { Log.w(TAG, "Barcode scan sudah berjalan."); return }
        val success = barcodeDecoder?.startScan();Log.i(TAG, "Metode startBarcodeScan() SDK Manager dipanggil.")
        if (success == true) { isBarcodeDeviceScanning = true; Log.i(TAG, "Scan barcode DIMULAI.") }
        else { Handler(Looper.getMainLooper()).post { onError?.invoke("Gagal memulai scan barcode.")}; Log.e(TAG, "Gagal memulai scan barcode.") }
    }

    /** Mematikan laser pemindai Barcode. */
    fun stopBarcodeScan() {
        if (isBarcodeDeviceScanning) { // Hanya jika memang sedang aktif
            barcodeDecoder?.stopScan()     // Perintah SDK untuk berhenti
            isBarcodeDeviceScanning = false // Set status internal
            Log.i(TAG, "Scan barcode DIHENTIKAN (otomatis setelah decode/atau oleh pengguna).")
            // ...
        }
    }

    /**
     * Mengambil kekuatan daya pancar (Output Power) modul UHF saat ini.
     * @return Nilai daya dalam satuan dBm (misal: 30), atau null jika alat tidak siap.
     */
    fun getUhfPower(): Int? {
        if (!isDeviceReady("uhf")) {
            Handler(Looper.getMainLooper()).post { onError?.invoke("UHF: Gagal Ambil Power (Alat Belum Siap)") }
            return null
        }
        return try { uhfReader?.power } catch (e: Exception) {
            Handler(Looper.getMainLooper()).post { onError?.invoke("UHF: Error Ambil Power (${e.message})") }
            null
        }
    }

    /**
     * Mengatur kekuatan daya pancar modul UHF (mengatur jarak jangkauan baca).
     * @param power Nilai daya yang diinginkan (umumnya rentang 5 - 30 dBm).
     * @return True jika pengaturan berhasil diterapkan ke hardware.
     */
    fun setUhfPower(power: Int): Boolean {
        if (!isDeviceReady("uhf")) {
            Handler(Looper.getMainLooper()).post { onError?.invoke("UHF: Gagal Atur Power (Alat Belum Siap)") }
            return false
        }
        return try { uhfReader?.setPower(power) ?: false } catch (e: Exception) {
            Handler(Looper.getMainLooper()).post { onError?.invoke("UHF: Error Atur Power (${e.message})") }
            false
        }
    }

    /**
     * Mendapatkan mode wilayah frekuensi (Region) yang sedang aktif pada alat.
     * @return Kode angka wilayah (misal: China, USA, Europe), atau null jika error.
     */
    fun getUhfFrequencyModeInt(): Int? {
        if (!isDeviceReady("uhf")) {
            Handler(Looper.getMainLooper()).post { onError?.invoke("UHF: Gagal Ambil Frekuensi (Alat Belum Siap)") }
            return null
        }
        return try { uhfReader?.frequencyMode } catch (e: Exception) {
            Handler(Looper.getMainLooper()).post { onError?.invoke("UHF: Error Ambil Frekuensi (${e.message})") }
            null
        }
    }

    /**
     * Mengatur wilayah frekuensi kerja alat (Region) sesuai standar negara.
     * @param regionInt Kode angka wilayah frekuensi.
     * @return True jika wilayah frekuensi berhasil diubah.
     */
    fun setUhfFrequencyModeInt(regionInt: Int): Boolean {
        if (!isDeviceReady("uhf")) {
            Handler(Looper.getMainLooper()).post { onError?.invoke("UHF: Gagal Atur Frekuensi (Alat Belum Siap)") }
            return false
        }
        return try { uhfReader?.setFrequencyMode(regionInt) ?: false } catch (e: Exception) {
            Handler(Looper.getMainLooper()).post { onError?.invoke("UHF: Error Atur Frekuensi (${e.message})") }
            false
        }
    }

    /**
     * Mengatur fitur Frequency Hopping (lompatan frekuensi) untuk stabilitas sinyal.
     * @param frequencyValue Nilai frekuensi kustom.
     */
    fun setUhfFreHop(frequencyValue: Float): Boolean {
        if (!isDeviceReady("uhf")) {
            Handler(Looper.getMainLooper()).post { onError?.invoke("UHF: Gagal Atur FreHop (Alat Belum Siap)") }
            return false
        }
        return try { uhfReader?.setFreHop(frequencyValue) ?: false } catch (e: Exception) {
            Handler(Looper.getMainLooper()).post { onError?.invoke("UHF: Error Atur FreHop (${e.message})") }
            false
        }
    }

    /** Mendapatkan protokol komunikasi yang sedang digunakan (misal: EPC Gen2). */
    fun getUhfProtocolInt(): Int? {
        if (!isDeviceReady("uhf")) {
            Handler(Looper.getMainLooper()).post { onError?.invoke("UHF: Gagal Ambil Protokol (Alat Belum Siap)") }
            return null
        }
        return try { uhfReader?.protocol } catch (e: Exception) {
            Handler(Looper.getMainLooper()).post { onError?.invoke("UHF: Error Ambil Protokol (${e.message})") }
            null
        }
    }

    /** Mengatur protokol komunikasi hardware. */
    fun setUhfProtocolInt(protocolInt: Int): Boolean {
        if (!isDeviceReady("uhf")) {
            Handler(Looper.getMainLooper()).post { onError?.invoke("UHF: Gagal Atur Protokol (Alat Belum Siap)") }
            return false
        }
        return try { uhfReader?.setProtocol(protocolInt) ?: false } catch (e: Exception) {
            Handler(Looper.getMainLooper()).post { onError?.invoke("UHF: Error Atur Protokol (${e.message})") }
            false
        }
    }

    /** Mendapatkan profil tautan radio (RFLink) yang menentukan kecepatan data. */
    fun getUhfRFLinkInt(): Int? {
        if (!isDeviceReady("uhf")) {
            Handler(Looper.getMainLooper()).post { onError?.invoke("UHF: Gagal Ambil RFLink (Alat Belum Siap)") }
            return null
        }
        return try { uhfReader?.rfLink } catch (e: Exception) {
            Handler(Looper.getMainLooper()).post { onError?.invoke("UHF: Error Ambil RFLink (${e.message})") }
            null
        }
    }

    /** Mengatur profil RFLink pada hardware. */
    fun setUhfRFLinkInt(rfLinkInt: Int): Boolean {
        if (!isDeviceReady("uhf")) {
            Handler(Looper.getMainLooper()).post { onError?.invoke("UHF: Gagal Atur RFLink (Alat Belum Siap)") }
            return false
        }
        return try { uhfReader?.setRFLink(rfLinkInt) ?: false } catch (e: Exception) {
            Handler(Looper.getMainLooper()).post { onError?.invoke("UHF: Error Atur RFLink (${e.message})") }
            false
        }
    }

    /** Mendapatkan konfigurasi Memory Bank yang sedang dipantau saat inventarisasi. */
    fun getUhfInventoryMode(): InventoryModeEntity? {
        if (!isDeviceReady("uhf")) {
            Handler(Looper.getMainLooper()).post { onError?.invoke("UHF: Gagal Ambil Mode Inv (Alat Belum Siap)") }
            return null
        }
        return try { uhfReader?.getEPCAndTIDUserMode() } catch (e: Exception) {
            Handler(Looper.getMainLooper()).post { onError?.invoke("UHF: Error Ambil Mode Inv (${e.message})") }
            null
        }
    }

    /** Mengatur alat agar hanya membaca area EPC saat melakukan pindaian massal. */
    fun setUhfInventoryModeEpcOnly(): Boolean {
        if (!isDeviceReady("uhf")) {
            Handler(Looper.getMainLooper()).post { onError?.invoke("UHF: Gagal Set Mode EPC (Alat Belum Siap)") }
            return false
        }
        return try { uhfReader?.setEPCMode() ?: false } catch (e: Exception) {
            Handler(Looper.getMainLooper()).post { onError?.invoke("UHF: Error Set Mode EPC (${e.message})") }
            false
        }
    }

    /** Mengatur alat agar membaca EPC dan TID sekaligus saat melakukan pindaian massal. */
    fun setUhfInventoryModeEpcAndTid(): Boolean {
        if (!isDeviceReady("uhf")) {
            Handler(Looper.getMainLooper()).post { onError?.invoke("UHF: Gagal Set Mode EPC+TID (Alat Belum Siap)") }
            return false
        }
        return try { uhfReader?.setEPCAndTIDMode() ?: false } catch (e: Exception) {
            Handler(Looper.getMainLooper()).post { onError?.invoke("UHF: Error Set Mode EPC+TID (${e.message})") }
            false
        }
    }

    /** Mengatur pindaian massal untuk membaca area User Bank dengan jarak (offset) dan panjang tertentu. */
    fun setUhfInventoryReadUserBank(offset: Int, length: Int): Boolean {
        if (!isDeviceReady("uhf")) {
            Handler(Looper.getMainLooper()).post { onError?.invoke("UHF: Gagal Set Mode User (Alat Belum Siap)") }
            return false
        }
        return try { uhfReader?.setEPCAndTIDUserMode(offset, length) ?: false } catch (e: Exception) {
            Handler(Looper.getMainLooper()).post { onError?.invoke("UHF: Error Set Mode User (${e.message})") }
            false
        }
    }

    /** Mengatur pindaian massal untuk membaca area Reserved Bank (misal: Password). */
    fun setUhfInventoryReadReservedBank(offset: Int, length: Int): Boolean {
        if (!isDeviceReady("uhf")) {
            Handler(Looper.getMainLooper()).post { onError?.invoke("UHF: Gagal Set Mode Reserved (Alat Belum Siap)") }
            return false
        }
        return try {
            val modeEntity = InventoryModeEntity.Builder()
                .setMode(InventoryModeEntity.MODE_EPC_RESERVED)
                .setReservedOffset(offset)
                .setReservedLength(length)
                .build()
            uhfReader?.setEPCAndTIDUserMode(modeEntity) ?: false
        } catch (e: Exception) {
            Handler(Looper.getMainLooper()).post { onError?.invoke("UHF: Error Set Mode Reserved (${e.message})") }
            false
        }
    }

    /** Mendapatkan pengaturan tingkat lanjut EPC Gen2 (Session, Target, Q Value). */
    fun getUhfGen2Settings(): Gen2Entity? {
        if (!isDeviceReady("uhf")) {
            Handler(Looper.getMainLooper()).post { onError?.invoke("UHF: Gagal Ambil Gen2 (Alat Belum Siap)") }
            return null
        }
        return try { uhfReader?.getGen2() } catch (e: Exception) {
            Handler(Looper.getMainLooper()).post { onError?.invoke("UHF: Error Ambil Gen2 (${e.message})") }
            null
        }
    }

    /**
     * Mengatur parameter algoritma pencacahan tag (Gen2).
     * @param session Sesi pindaian (0-3).
     * @param target Target inventaris (A atau B).
     * @param qValue Nilai Q untuk menentukan slot pembacaan (umumnya 4).
     */
    fun setUhfGen2Settings(session: Int, target: Int, qValue: Int = 4): Boolean {
        if (!isDeviceReady("uhf")) {
            Handler(Looper.getMainLooper()).post { onError?.invoke("UHF: Gagal Set Gen2 (Alat Belum Siap)") }
            return false
        }
        return try {
            val gen2Entity = uhfReader?.getGen2() ?: Gen2Entity()
            gen2Entity.querySession = session
            gen2Entity.queryTarget = target
            gen2Entity.q = qValue
            uhfReader?.setGen2(gen2Entity) ?: false
        } catch (e: Exception) {
            Handler(Looper.getMainLooper()).post { onError?.invoke("UHF: Error Set Gen2 (${e.message})") }
            false
        }
    }

    /** Mendapatkan status mode Fast Inventory (pindaian cepat). */
    fun getUhfFastInventoryStatusInt(): Int? {
        if (!isDeviceReady("uhf")) {
            Handler(Looper.getMainLooper()).post { onError?.invoke("UHF: Gagal Ambil FastInv (Alat Belum Siap)") }
            return null
        }
        return try { uhfReader?.fastInventoryMode } catch (e: Exception) {
            Handler(Looper.getMainLooper()).post { onError?.invoke("UHF: Error Ambil FastInv (${e.message})") }
            null
        }
    }

    /** Mengaktifkan atau menonaktifkan mode pindaian cepat (Fast Inventory). */
    fun setUhfFastInventoryEnabled(enabled: Boolean): Boolean {
        if (!isDeviceReady("uhf")) {
            Handler(Looper.getMainLooper()).post { onError?.invoke("UHF: Gagal Set FastInv (Alat Belum Siap)") }
            return false
        }
        return try { uhfReader?.setFastInventoryMode(enabled) ?: false } catch (e: Exception) {
            Handler(Looper.getMainLooper()).post { onError?.invoke("UHF: Error Set FastInv (${e.message})") }
            false
        }
    }

    /** Mengatur fitur Tag Focus untuk menghindari pembacaan berulang pada tag yang sama. */
    fun setUhfTagFocusEnabled(enabled: Boolean): Boolean {
        if (!isDeviceReady("uhf")) {
            Handler(Looper.getMainLooper()).post { onError?.invoke("UHF: Gagal Set TagFocus (Alat Belum Siap)") }
            return false
        }
        return try { uhfReader?.setTagFocus(enabled) ?: false } catch (e: Exception) {
            Handler(Looper.getMainLooper()).post { onError?.invoke("UHF: Error Set TagFocus (${e.message})") }
            false
        }
    }

    /** Mengaktifkan fitur FastID untuk pembacaan identitas chip yang lebih cepat. */
    fun setUhfFastIDEnabled(enabled: Boolean): Boolean {
        if (!isDeviceReady("uhf")) {
            Handler(Looper.getMainLooper()).post { onError?.invoke("UHF: Gagal Set FastID (Alat Belum Siap)") }
            return false
        }
        return try { uhfReader?.setFastID(enabled) ?: false } catch (e: Exception) {
            Handler(Looper.getMainLooper()).post { onError?.invoke("UHF: Error Set FastID (${e.message})") }
            false
        }
    }

    /** Mengembalikan seluruh pengaturan internal modul UHF ke kondisi awal pabrikan. */
    fun performUhfFactoryReset(): Boolean {
        if (!isDeviceReady("uhf")) {
            Handler(Looper.getMainLooper()).post { onError?.invoke("UHF: Gagal Reset Pabrik (Alat Belum Siap)") }
            return false
        }
        return try { uhfReader?.factoryReset() ?: false } catch (e: Exception) {
            Handler(Looper.getMainLooper()).post { onError?.invoke("UHF: Error Reset Pabrik (${e.message})") }
            false
        }
    }

    /** Mengambil instansi objek pembaca UHF mentah dari SDK untuk kebutuhan tingkat lanjut. */
    fun getUhfReaderInstance(): RFIDWithUHFUART? { return if (isDeviceReady("uhf")) uhfReader else null }

    /**
     * Menghubungkan pendengar (listener) internal SDK agar setiap tag yang terbaca dikirim ke aplikasi.
     * Logika ini memastikan tag hanya diproses saat mode Scan aktif dan bukan saat mode Radar.
     */
    private fun setupUhfListener() {
        uhfReader?.setInventoryCallback(object : IUHFInventoryCallback {
            override fun callback(tagInfo: UHFTAGInfo?) {
                tagInfo?.epc?.let { epc ->
                    if (epc.isNotEmpty()) {
                        // Hanya teruskan data jika sedang memindai dan bukan dalam mode Radar visual
                        if (isUhfDeviceScanning && !isUhfRadarActive) {
                            Handler(Looper.getMainLooper()).post { onUhfTagScanned?.invoke(epc) }
                        }
                    }
                }
            }
        })
    }

    /** Menyiapkan pendengar internal untuk hasil pembacaan Barcode. */
    private fun setupBarcodeListener() {
        // Di dalam setupBarcodeListener()
        barcodeDecoder?.setDecodeCallback(object : BarcodeDecoder.DecodeCallback {
            override fun onDecodeComplete(barcodeEntity: BarcodeEntity?) {
                Handler(Looper.getMainLooper()).post {
                    Log.d(TAG, "INTERNAL SDK CB: onDecodeComplete - ResultCode: ${barcodeEntity?.resultCode}") // LOG BARU
                    if (barcodeEntity?.resultCode == BarcodeDecoder.DECODE_SUCCESS) {
                        barcodeEntity.barcodeData?.let { data ->
                            if (data.isNotEmpty()) {
                                Log.i(TAG, "BARCODE DECODED (SDK Manager): '$data'") // LOG BARU
                                onBarcodeScanned?.invoke(data)
                                Log.i(TAG, "Callback onBarcodeScanned (VM) CALLED with: '$data'") // LOG BARU
                            } else {
                                Log.w(TAG, "BARCODE DECODED (SDK Manager): Data is empty.")
                            }
                        } ?: Log.w(TAG, "BARCODE DECODED (SDK Manager): BarcodeData is null.")
                    } else {
                        val errorMsg = "Barcode scan failed. ResultCode: ${barcodeEntity?.resultCode}"
                        Log.e(TAG, "BARCODE ERROR (SDK Manager): $errorMsg")
                        onError?.invoke(errorMsg)
                    }
                    // Hentikan scan jika ini adalah operasi sekali tembak
                    if (isBarcodeDeviceScanning) {
                        Log.d(TAG, "Stopping barcode scan from onDecodeComplete as it's a single shot.")
                        stopBarcodeScan() // Panggil fungsi stop Anda yang sudah ada
                    }
                }
            }
            // override fun onError(errorCode: Int, message: String?) {
            //     Log.e(TAG, "BARCODE SCAN ERROR (SDK Manager CB): $errorCode - $message")
            //     Handler(Looper.getMainLooper()).post {
            //         onError?.invoke("Barcode Decode Error: $message ($errorCode)")
            //         isBarcodeDeviceScanning = false
            //     }
            // }
        })
        Log.i(TAG, "BarcodeDecoder DecodeCallback has been SET via setupBarcodeListener().")
    }

    /**
     * Melepaskan seluruh sumber daya hardware dan mematikan jalur komunikasi.
     * Fungsi ini wajib dipanggil saat aplikasi ditutup agar tidak merusak modul hardware
     * dan menghemat penggunaan baterai secara signifikan.
     */
    fun releaseResources() {
        Log.i(TAG, "Releasing ChainwaySDKManager resources...")
        if (isUhfRadarActive) { stopUhfRadar() }
        else if (isUhfDeviceScanning) { uhfReader?.stopInventory(); isUhfDeviceScanning = false }
        if (isBarcodeDeviceScanning) { stopBarcodeScan() }
        if (uhfReader != null) {
            uhfReader?.setInventoryCallback(null)
            try { uhfReader?.free(); Log.i(TAG, "UHF Reader free() called.") }
            catch (e: Exception) { Log.e(TAG, "Exception during uhfReader.free()", e) }
            uhfReader = null
        }
        isUhfSdkInitialized = false; isUhfConnected = false
        Handler(Looper.getMainLooper()).post { onDeviceStatusChanged?.invoke(false, "UHF") }
        if (barcodeDecoder != null) {
            try { barcodeDecoder?.setDecodeCallback(null); barcodeDecoder?.close(); Log.i(TAG, "Barcode Scanner closed.") }
            catch (e: Exception) { Log.e(TAG, "Exception during barcodeDecoder cleanup", e) }
            barcodeDecoder = null
        }
        isBarcodeSdkInitialized = false; isBarcodeConnected = false
        Handler(Looper.getMainLooper()).post { onDeviceStatusChanged?.invoke(false, "Barcode") }
        Log.i(TAG, "All SDK Manager resources released.")
    }
}
