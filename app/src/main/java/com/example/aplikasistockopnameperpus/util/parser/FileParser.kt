package com.example.aplikasistockopnameperpus.util.parser

import com.example.aplikasistockopnameperpus.data.database.BookMaster
import java.io.InputStream

/**
 * Kelas tersegel (sealed class) yang merepresentasikan hasil dari operasi parsing file.
 */
sealed class ParseResult {
    /**
     * Menandakan operasi parsing berhasil.
     * @property books Daftar [BookMaster] yang berhasil diparsing.
     * @property warnings Daftar pesan peringatan yang mungkin muncul selama parsing (misalnya, baris yang dilewati).
     */
    data class Success(val books: List<BookMaster>, val warnings: List<String> = emptyList()) : ParseResult()

    /**
     * Menandakan terjadi error selama parsing.
     * @property errorMessage Pesan error yang menjelaskan masalah.
     * @property lineNumber Nomor baris (jika relevan) tempat error terjadi.
     */
    data class Error(val errorMessage: String, val lineNumber: Int? = null) : ParseResult()

    /**
     * Menandakan format file tidak valid atau tidak didukung.
     * @property message Pesan yang menjelaskan mengapa format tidak valid.
     */
    data class InvalidFormat(val message: String) : ParseResult()
}

/**
 * Antarmuka (interface) untuk semua jenis parser file.
 *
 * Setiap kelas yang mengimplementasikan antarmuka ini harus menyediakan logika untuk
 * mem-parsing sebuah [InputStream] menjadi [ParseResult].
 */
interface FileParser {
    /**
     * Mem-parsing sebuah [InputStream] dan mengubahnya menjadi daftar [BookMaster].
     *
     * @param inputStream Stream input dari file yang akan diparsing.
     * @param onProgress Callback opsional untuk melaporkan kemajuan parsing (misalnya, per baris).
     * @return Sebuah [ParseResult] yang berisi daftar buku jika sukses, atau informasi error jika gagal.
     */
    suspend fun parse(inputStream: InputStream, onProgress: ((Int) -> Unit)? = null): ParseResult
}