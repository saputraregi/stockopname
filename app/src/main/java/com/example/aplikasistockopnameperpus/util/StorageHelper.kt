/**
 * @file StorageHelper.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief Menyediakan fungsi-fungsi utilitas untuk mengelola penyimpanan dan file.
 *
 * @description
 * Anggap file ini sebagai "Manajer Berkas" atau "Juru Kunci Penyimpanan" untuk aplikasi.
 * Objek [StorageHelper] ini membungkus logika kompleks yang berkaitan dengan interaksi
 * file di Android, seperti mendapatkan nama file dari Uri, menyalin file ke cache,
 * dan membuat file baru di penyimpanan publik menggunakan API yang sesuai dengan versi Android.
 *
 * Tujuannya adalah untuk menyediakan antarmuka yang bersih dan terpusat untuk semua
 * operasi file, sehingga komponen lain tidak perlu berurusan langsung dengan
 * kerumitan ContentResolver atau MediaStore.
 */
package com.example.aplikasistockopnameperpus.util

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Objek singleton yang berisi fungsi-fungsi helper untuk berinteraksi dengan
 * sistem penyimpanan file Android.
 */
object StorageHelper {

    /**
     * Mendapatkan nama file yang dapat ditampilkan dari sebuah Uri.
     * Fungsi ini menangani skema URI yang berbeda (content:// dan file://).
     *
     * @param context Context aplikasi.
     * @param uri Uri dari file yang dipilih.
     * @return Nama file sebagai String, atau null jika tidak dapat ditemukan.
     */
    suspend fun getFileName(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        when (uri.scheme) {
            ContentResolver.SCHEME_CONTENT -> {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val displayNameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (displayNameIndex != -1) {
                            return@withContext cursor.getString(displayNameIndex)
                        }
                    }
                }
                null // Jika cursor null atau kolom tidak ditemukan
            }
            ContentResolver.SCHEME_FILE -> uri.lastPathSegment // Untuk URI file:// biasa
            else -> null // Skema lain tidak didukung
        }
    }

    /**
     * Menyalin konten dari sebuah Uri ke file baru di dalam direktori cache internal aplikasi.
     * Ini berguna untuk mendapatkan akses file yang stabil dari Uri yang diberikan oleh Storage Access Framework.
     *
     * @param context Context aplikasi.
     * @param uri Uri sumber file.
     * @param desiredName Nama file yang diinginkan untuk file di cache. Jika null, akan menggunakan nama asli dari URI.
     * @return Objek [File] yang merujuk ke file di cache, atau null jika terjadi error.
     */
    suspend fun copyFileToInternalCache(context: Context, uri: Uri, desiredName: String? = null): File? = withContext(Dispatchers.IO) {
        try {
            context.contentResolver.openInputStream(uri)?.use { inputStream ->
                // Tentukan nama file, gunakan nama dari URI atau nama sementara jika tidak ada.
                val actualFileName = desiredName
                    ?: getFileName(context, uri)
                    ?: "temp_${UUID.randomUUID()}"

                // Sanitasi nama file untuk menghindari karakter ilegal.
                val sanitizedFileName = actualFileName.takeLast(128).replace("[^a-zA-Z0-9._-]".toRegex(), "_")
                val outputFile = File(context.cacheDir, sanitizedFileName)

                FileOutputStream(outputFile).use { outputStream ->
                    inputStream.copyTo(outputStream)
                }
                return@withContext outputFile
            }
            Log.w("StorageHelper", "Gagal membuka InputStream dari URI: $uri")
            null
        } catch (e: IOException) {
            Log.e("StorageHelper", "Error saat menyalin file ke cache: ${e.message}", e)
            null
        } catch (e: SecurityException) {
            Log.e("StorageHelper", "Security exception saat menyalin file ke cache: ${e.message}", e)
            null
        }
    }

    /**
     * Membuat placeholder file di direktori publik (seperti Downloads atau Documents).
     * Menggunakan [MediaStore] untuk Android 10+ dan metode legacy untuk versi sebelumnya.
     *
     * @param context Context aplikasi.
     * @param directoryType Direktori publik target (misal: [Environment.DIRECTORY_DOWNLOADS]).
     * @param fileNamePrefix Awalan untuk nama file.
     * @param extension Ekstensi file (tanpa titik).
     * @param mimeType Tipe MIME dari file yang akan dibuat.
     * @return [Uri] ke file yang berhasil dibuat dan siap untuk ditulis, atau null jika gagal.
     */
    suspend fun createPublicExportFile(
        context: Context,
        directoryType: String,
        fileNamePrefix: String,
        extension: String,
        mimeType: String
    ): Uri? = withContext(Dispatchers.IO) {
        val timestamp = SimpleDateFormat(Constants.EXPORT_DATE_FORMAT, Locale.getDefault()).format(Date())
        val fileName = "${fileNamePrefix}_$timestamp.$extension"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            // Cara modern dan direkomendasikan untuk Android 10+
            val resolver = context.contentResolver
            val contentValues = android.content.ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, directoryType + File.separator)
            }

            val collection = when (directoryType) {
                Environment.DIRECTORY_DOWNLOADS -> MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                Environment.DIRECTORY_DOCUMENTS -> MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                else -> MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY) // Fallback
            }

            try {
                return@withContext resolver.insert(collection, contentValues)
            } catch (e: Exception) {
                Log.e("StorageHelper", "Error membuat file publik dengan MediaStore: ${e.message}", e)
                return@withContext null
            }
        } else {
            // Cara lama untuk Android < 10 (memerlukan izin WRITE_EXTERNAL_STORAGE)
            @Suppress("DEPRECATION")
            val publicDir = Environment.getExternalStoragePublicDirectory(directoryType)
            val storageDir = File(publicDir, "AplikasiStockOpname") // Subdirektori spesifik aplikasi

            if (!storageDir.exists() && !storageDir.mkdirs()) {
                Log.e("StorageHelper", "Gagal membuat direktori untuk <Q: ${storageDir.absolutePath}")
                return@withContext null
            }
            val file = File(storageDir, fileName)
            try {
                if (file.createNewFile() || file.exists()) {
                    return@withContext Uri.fromFile(file)
                } else {
                    Log.e("StorageHelper", "Gagal membuat file untuk <Q: ${file.absolutePath}")
                    return@withContext null
                }
            } catch (e: IOException) {
                Log.e("StorageHelper", "Error membuat file untuk <Q: ${e.message}", e)
                return@withContext null
            }
        }
    }


    /**
     * Membuka [InputStream] dari sebuah [Uri].
     * Wrapper sederhana di sekitar `contentResolver.openInputStream` dengan penanganan error.
     *
     * @param context Context aplikasi.
     * @param uri Uri sumber.
     * @return Sebuah [InputStream] yang siap dibaca, atau null jika gagal.
     */
    suspend fun getInputStreamFromUri(context: Context, uri: Uri): InputStream? = withContext(Dispatchers.IO) {
        try {
            context.contentResolver.openInputStream(uri)
        } catch (e: IOException) {
            Log.e("StorageHelper", "Error membuka input stream dari URI: ${e.message}", e)
            null
        } catch (e: SecurityException) {
            Log.e("StorageHelper", "Security exception membuka input stream dari URI: ${e.message}", e)
            null
        }
    }
}
