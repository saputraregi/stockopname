package com.example.aplikasistockopnameperpus.util

/**
 * Enum yang mendefinisikan tipe file yang didukung untuk operasi impor dan ekspor.
 *
 * Setiap tipe file memiliki properti untuk MIME types, ekstensi, nama tampilan,
 * serta flag untuk menandakan apakah tipe tersebut bisa diimpor atau diekspor.
 *
 * @property mimeTypes Array dari string MIME type yang terkait dengan tipe file ini.
 * @property extension Ekstensi file standar (misalnya, "csv", "xlsx").
 * @property displayName Nama yang mudah dibaca untuk ditampilkan di UI (misalnya, "Excel (XLSX)").
 * @property canImport `true` jika tipe file ini didukung untuk operasi impor.
 * @property canExport `true` jika tipe file ini didukung untuk operasi ekspor.
 */
enum class FileType(val mimeTypes: Array<String>, val extension: String, val displayName: String, val canImport: Boolean = true, val canExport: Boolean = true) {
    CSV(arrayOf("text/csv", "text/comma-separated-values"), "csv", "CSV"),
    EXCEL_XLSX(arrayOf("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"), "xlsx", "Excel (XLSX)"),
    EXCEL_XLS(arrayOf("application/vnd.ms-excel"), "xls", "Excel (XLS)"),
    TXT(arrayOf("text/plain"), "txt", "TXT");

    companion object {
        /**
         * Mendapatkan instance [FileType] dari ekstensi file.
         *
         * @param extension Ekstensi file (misalnya, "csv"). Pencarian tidak case-sensitive.
         * @return [FileType] yang cocok, atau `null` jika tidak ada yang cocok.
         */
        fun fromExtension(extension: String?): FileType? {
            if (extension == null) return null
            return entries.find { it.extension.equals(extension, ignoreCase = true) }
        }

        /**
         * Mendapatkan instance [FileType] dari MIME type.
         *
         * @param mimeType MIME type (misalnya, "text/csv"). Pencarian tidak case-sensitive.
         * @return [FileType] yang cocok, atau `null` jika tidak ada yang cocok.
         */
        fun fromMimeType(mimeType: String?): FileType? {
            if (mimeType == null) return null
            return entries.find { it.mimeTypes.any { type -> type.equals(mimeType, ignoreCase = true) } }
        }
    }
}
