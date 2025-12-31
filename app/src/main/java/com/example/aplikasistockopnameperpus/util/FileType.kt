/**
 * @file FileType.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief Mendefinisikan tipe-tipe file yang didukung oleh aplikasi untuk impor dan ekspor.
 *
 * @description
 * Anggap file ini sebagai "Kamus Tipe File". Enum [FileType] ini berfungsi sebagai
 * pusat definisi untuk semua format file yang dikenali oleh aplikasi. Setiap entri
 * tidak hanya mendefinisikan nama dan ekstensi, tetapi juga tipe MIME terkait
 * dan kapabilitasnya (apakah bisa diimpor atau diekspor).
 *
 * Objek pendamping (companion object) menyediakan fungsi helper untuk dengan mudah
 * menemukan tipe file berdasarkan ekstensi atau MIME type-nya.
 */
package com.example.aplikasistockopnameperpus.util

/**
 * Enum yang merepresentasikan tipe file yang didukung oleh aplikasi untuk
 * operasi impor dan ekspor.
 *
 * @property mimeTypes Array dari string tipe MIME standar untuk tipe file ini.
 * @property extension Ekstensi file tanpa titik (misalnya, "csv").
 * @property displayName Nama yang ramah pengguna untuk ditampilkan di UI.
 * @property canImport `true` jika aplikasi mendukung impor dari format file ini.
 * @property canExport `true` jika aplikasi mendukung ekspor ke format file ini.
 */
enum class FileType(val mimeTypes: Array<String>, val extension: String, val displayName: String, val canImport: Boolean = true, val canExport: Boolean = true) {
    /** Representasi untuk file Comma-Separated Values. */
    CSV(arrayOf("text/csv", "text/comma-separated-values"), "csv", "CSV"),

    /** Representasi untuk file Excel format modern (OpenXML). */
    EXCEL_XLSX(arrayOf("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"), "xlsx", "Excel (XLSX)"),

    /** Representasi untuk file Excel format lama (BIFF). */
    EXCEL_XLS(arrayOf("application/vnd.ms-excel"), "xls", "Excel (XLS)"),

    /** Representasi untuk file teks biasa. */
    TXT(arrayOf("text/plain"), "txt", "TXT");

    // Tambahkan tipe lain jika perlu di masa depan.

    /**
     * Objek pendamping yang berisi fungsi utilitas untuk [FileType].
     */
    companion object {
        /**
         * Menemukan enum [FileType] yang cocok berdasarkan ekstensi file.
         * Pencarian tidak case-sensitive.
         *
         * @param extension Ekstensi file (misalnya, "csv", "xlsx").
         * @return [FileType] yang cocok, atau `null` jika tidak ada yang ditemukan.
         */
        fun fromExtension(extension: String?): FileType? {
            if (extension == null) return null
            return entries.find { it.extension.equals(extension, ignoreCase = true) }
        }

        /**
         * Menemukan enum [FileType] yang cocok berdasarkan tipe MIME.
         * Pencarian tidak case-sensitive.
         *
         * @param mimeType String tipe MIME dari file (misalnya, "text/csv").
         * @return [FileType] yang cocok, atau `null` jika tidak ada yang ditemukan.
         */
        fun fromMimeType(mimeType: String?): FileType? {
            if (mimeType == null) return null
            return entries.find { it.mimeTypes.any { type -> type.equals(mimeType, ignoreCase = true) } }
        }
    }
}
