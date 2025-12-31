/**
 * @file FileParser.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief Mendefinisikan kontrak (interface) dan model hasil untuk semua jenis parser file.
 *
 * @description
 * Anggap file ini sebagai "Kontrak Impor" universal. Ia tidak melakukan proses
 * parsing secara langsung, melainkan mendefinisikan standar kemampuan yang harus dimiliki
 * oleh kelas mana pun yang ingin berfungsi sebagai pembaca file (misalnya,
 * CsvFileParser, ExcelFileParser).
 *
 * Dengan mendefinisikan `sealed class` [ParseResult], ia juga menetapkan semua
 * kemungkinan hasil dari setiap operasi parsing, membuatnya lebih aman dan
 * terprediksi untuk ditangani oleh komponen lain seperti ViewModel.
 */
package com.example.aplikasistockopnameperpus.util.parser

import com.example.aplikasistockopnameperpus.data.database.BookMaster
import java.io.InputStream

/**
 * Representasi dari hasil operasi parsing file.
 * Ini adalah kelas tertutup (sealed class) yang memastikan semua kemungkinan hasil
 * dapat ditangani secara eksplisit dan aman.
 */
sealed class ParseResult {
    /**
     * Menandakan bahwa operasi parsing berhasil.
     * @property books Daftar objek [BookMaster] yang berhasil di-parse dari file.
     * @property warnings Daftar pesan peringatan yang terkumpul selama proses (misal: baris yang dilewati).
     */
    data class Success(val books: List<BookMaster>, val warnings: List<String> = emptyList()) : ParseResult()

    /**
     * Menandakan bahwa terjadi kesalahan fatal selama operasi parsing.
     * @property errorMessage Pesan yang menjelaskan kesalahan yang terjadi.
     * @property lineNumber Nomor baris (opsional) di mana kesalahan terjadi.
     */
    data class Error(val errorMessage: String, val lineNumber: Int? = null) : ParseResult()

    /**
     * Menandakan bahwa format file tidak valid atau tidak sesuai dengan yang diharapkan.
     * Contoh: header wajib tidak ditemukan.
     * @property message Pesan yang menjelaskan mengapa format dianggap tidak valid.
     */
    data class InvalidFormat(val message: String) : ParseResult()
}

/**
 * Interface yang mendefinisikan kontrak untuk semua kelas yang berfungsi sebagai
 * parser file. Setiap kelas yang mengimplementasikan interface ini harus menyediakan
 * logika untuk metode `parse`.
 */
interface FileParser {
    /**
     * Mem-parsing data dari sebuah [InputStream] dan mengubahnya menjadi daftar [BookMaster].
     *
     * @param inputStream Stream dari file yang akan di-parse.
     * @param onProgress Callback opsional untuk melaporkan kemajuan proses (misalnya, per jumlah baris yang diproses).
     * @return [ParseResult] yang berisi hasil dari operasi parsing, baik itu sukses, error, atau format tidak valid.
     */
    suspend fun parse(inputStream: InputStream, onProgress: ((Int) -> Unit)? = null): ParseResult
}
