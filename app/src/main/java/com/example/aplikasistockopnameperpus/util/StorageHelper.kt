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
 * Objek utilitas untuk membantu operasi terkait penyimpanan file.
 *
 * Menyediakan fungsi-fungsi untuk berinteraksi dengan Storage Access Framework (SAF),
 * mendapatkan nama file dari URI, menyalin file ke cache, dan membuat file di penyimpanan publik.
 */
object StorageHelper {

    /**
     * Mendapatkan nama file dari sebuah URI.
     *
     * Fungsi ini aman dipanggil dari main thread karena operasinya dijalankan di [Dispatchers.IO].
     * @param context Konteks aplikasi.
     * @param uri URI dari file.
     * @return Nama file sebagai String, atau `null` jika tidak dapat ditemukan.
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
                null
            }
            ContentResolver.SCHEME_FILE -> uri.lastPathSegment
            else -> null
        }
    }

    /**
     * Menyalin file dari sebuah URI ke direktori cache internal aplikasi.
     *
     * Berguna untuk bekerja dengan file yang dipilih melalui Storage Access Framework (SAF).
     * @param context Konteks aplikasi.
     * @param uri URI dari file sumber.
     * @param desiredName Nama file yang diinginkan di cache (opsional).
     * @return Objek [File] yang merujuk ke file yang telah disalin di cache, atau `null` jika terjadi error.
     */
    suspend fun copyFileToInternalCache(context: Context, uri: Uri, desiredName: String? = null): File? = withContext(Dispatchers.IO) {
        try {
            context.contentResolver.openInputStream(uri)?.use { inputStream ->
                val actualFileName = desiredName
                    ?: getFileName(context, uri)
                    ?: "temp_${UUID.randomUUID()}"

                val outputFile = File(context.cacheDir, actualFileName.takeLast(128).replace("[^a-zA-Z0-9._-]".toRegex(), "_"))

                FileOutputStream(outputFile).use { outputStream ->
                    inputStream.copyTo(outputStream)
                }
                return@withContext outputFile
            }
            Log.w("StorageHelper", "Gagal membuka InputStream dari URI: $uri")
            null
        } catch (e: IOException) {
            Log.e("StorageHelper", "Error copying file to cache: ${e.message}", e)
            null
        } catch (e: SecurityException) {
            Log.e("StorageHelper", "Security exception copying file to cache: ${e.message}", e)
            null
        }
    }

    /**
     * Membuat file di direktori eksternal publik (misalnya, Documents atau Downloads).
     *
     * Menggunakan MediaStore untuk Android 10 (Q) ke atas dan penyimpanan eksternal biasa untuk versi di bawahnya.
     * @param context Konteks aplikasi.
     * @param directoryType Tipe direktori dari [Environment] (misalnya, [Environment.DIRECTORY_DOWNLOADS]).
     * @param fileNamePrefix Awalan untuk nama file.
     * @param extension Ekstensi file (misalnya, "csv").
     * @param mimeType MIME type dari file (misalnya, "text/csv").
     * @return [Uri] ke file yang baru dibuat, atau `null` jika gagal.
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
            val resolver = context.contentResolver
            val contentValues = android.content.ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, directoryType + File.separator)
            }

            val collection = when (directoryType) {
                Environment.DIRECTORY_DOWNLOADS -> MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                Environment.DIRECTORY_DOCUMENTS -> MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                else -> MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            }

            try {
                return@withContext resolver.insert(collection, contentValues)
            } catch (e: Exception) {
                Log.e("StorageHelper", "Error creating public export file with MediaStore: ${e.message}", e)
                return@withContext null
            }
        } else {
            @Suppress("DEPRECATION")
            val publicDir = Environment.getExternalStoragePublicDirectory(directoryType)
            val storageDir = File(publicDir, "YourAppName")

            if (!storageDir.exists() && !storageDir.mkdirs()) {
                Log.e("StorageHelper", "Failed to create directory for <Q: ${storageDir.absolutePath}")
                return@withContext null
            }
            val file = File(storageDir, fileName)
            try {
                if (file.createNewFile() || file.exists()) {
                    return@withContext Uri.fromFile(file)
                } else {
                    Log.e("StorageHelper", "Failed to create file for <Q: ${file.absolutePath}")
                    return@withContext null
                }
            } catch (e: IOException) {
                Log.e("StorageHelper", "Error creating file for <Q: ${e.message}", e)
                return@withContext null
            }
        }
    }

    /**
     * Mendapatkan [InputStream] dari sebuah URI.
     *
     * @param context Konteks aplikasi.
     * @param uri URI dari file.
     * @return Sebuah [InputStream] untuk membaca data dari URI, atau `null` jika terjadi error.
     */
    suspend fun getInputStreamFromUri(context: Context, uri: Uri): InputStream? = withContext(Dispatchers.IO) {
        try {
            context.contentResolver.openInputStream(uri)
        } catch (e: IOException) {
            Log.e("StorageHelper", "Error opening input stream from URI: ${e.message}", e)
            null
        } catch (e: SecurityException) {
            Log.e("StorageHelper", "Security exception opening input stream from URI: ${e.message}", e)
            null
        }
    }
}
