/**
 * @file AppDatabase.kt
 * @author Regi Saputra
 * @since 30 Oktober 2025
 * @version 1.0
 *
 * @brief File ini mendefinisikan struktur utama database lokal aplikasi menggunakan Room.
 *
 * @description
 * Anggap file ini sebagai "blue-print" atau "cetak biru" dari gedung arsip data aplikasi.
 * Ia menentukan semua "lemari" (tabel) yang ada untuk menyimpan data, yaitu:
 * 1.  [BookMaster]: Lemari untuk semua data induk buku.
 * 2.  [StockOpnameReport]: Lemari untuk semua riwayat laporan hasil stock opname.
 * 3.  [StockOpnameItem]: Lemari untuk rincian setiap buku dalam sebuah sesi opname.
 *
 * File ini juga bertanggung jawab untuk membuat dan menyediakan satu-satunya "kunci"
 * (koneksi database) yang aman untuk digunakan oleh seluruh bagian aplikasi. Ini memastikan
 * bahwa data tetap konsisten dan terorganisir dengan baik. Pengelolaan versi dan migrasi
 * juga didefinisikan di sini untuk menangani pembaruan struktur database di masa depan
 * tanpa kehilangan data pengguna.
 */
package com.example.aplikasistockopnameperpus.data.database

import android.content.Context
import android.util.Log
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Kelas abstrak utama yang merepresentasikan database Room aplikasi.
 *
 * @property entities Daftar semua kelas tabel (entity) yang termasuk dalam database ini.
 * @property version Nomor versi database. Harus dinaikkan setiap kali ada perubahan skema
 *           (misalnya menambah/mengubah kolom/tabel).
 * @property exportSchema Menginstruksikan Room untuk mengekspor skema database ke dalam
 *           folder JSON. Ini sangat berguna untuk melacak riwayat versi dan debug migrasi.
 * @property autoMigrations Daftar migrasi otomatis yang akan dijalankan oleh Room ketika
 *           `version` database dinaikkan.
 */
@Database(
    entities = [
        BookMaster::class,
        StockOpnameReport::class,
        StockOpnameItem::class
    ],
    version = 2, // Target versi database
    exportSchema = true,
    autoMigrations = [
        // AutoMigration menangani perubahan skema sederhana secara otomatis,
        // seperti penambahan kolom baru.
        AutoMigration(from = 1, to = 2)
    ]
)
abstract class AppDatabase : RoomDatabase() {

    /**
     * Menyediakan akses ke operasi-operasi database untuk tabel [BookMaster].
     * @return Sebuah objek [BookMasterDao] yang berisi fungsi-fungsi seperti `insert`, `update`, `delete`, dan `query`.
     */
    abstract fun bookMasterDao(): BookMasterDao

    /**
     * Menyediakan akses ke operasi-operasi database untuk tabel [StockOpnameReport].
     * @return Sebuah objek [StockOpnameReportDao].
     */
    abstract fun stockOpnameReportDao(): StockOpnameReportDao

    /**
     * Menyediakan akses ke operasi-operasi database untuk tabel [StockOpnameItem].
     * @return Sebuah objek [StockOpnameItemDao].
     */
    abstract fun stockOpnameItemDao(): StockOpnameItemDao

    /**
     * Objek pendamping yang mengelola pembuatan instance database tunggal (Singleton).
     * Ini memastikan bahwa hanya ada satu koneksi database yang aktif di seluruh aplikasi
     * pada satu waktu untuk mencegah konflik data dan masalah performa.
     */
    companion object {
        /**
         * Variabel untuk menyimpan satu-satunya instance dari [AppDatabase].
         * `@Volatile` memastikan bahwa perubahan pada variabel ini langsung terlihat
         * oleh semua thread.
         */
        @Volatile
        private var INSTANCE: AppDatabase? = null

        /**
         * Fungsi untuk mendapatkan instance tunggal dari database.
         * Jika instance belum ada, fungsi ini akan membuatnya secara aman (thread-safe).
         *
         * @param context Context dari aplikasi, digunakan untuk membuat database builder.
         * @return Instance tunggal dari [AppDatabase].
         */
        fun getDatabase(context: Context): AppDatabase {
            // Menggunakan pola "double-checked locking" untuk memastikan thread-safety
            // dan efisiensi.
            return INSTANCE ?: synchronized(this) {
                val currentInstance = INSTANCE
                if (currentInstance != null) {
                    return currentInstance
                }
                Log.d("AppDatabase_SETUP", "Creating new database instance. Target Version: 2")
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "stock_opname_perpus_db" // Nama file database di perangkat.
                )
                    // Strategi migrasi yang akan menghapus dan membuat ulang database jika
                    // migrasi dari versi lama ke versi baru tidak disediakan.
                    // Berguna selama pengembangan, tetapi harus diganti dengan migrasi manual
                    // di aplikasi produksi untuk menghindari kehilangan data pengguna.
                    .fallbackToDestructiveMigration()
                    .setJournalMode(JournalMode.TRUNCATE) // Mode jurnal untuk pengelolaan transaksi.
                    .build()
                INSTANCE = instance
                Log.d("AppDatabase_SETUP", "Database instance created.")
                instance
            }
        }
    }
}
