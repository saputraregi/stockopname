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
 * Kelas database utama untuk aplikasi yang dibuat menggunakan Room.
 *
 * Kelas abstrak ini mewarisi [RoomDatabase] dan berfungsi sebagai titik akses sentral
 * ke data persisten aplikasi. Ini mendefinisikan entitas yang akan digunakan, versi database,
 * dan menyediakan akses ke Data Access Objects (DAOs).
 *
 * @property bookMasterDao Menyediakan akses ke operasi data untuk entitas [BookMaster].
 * @property stockOpnameReportDao Menyediakan akses ke operasi data untuk entitas [StockOpnameReport].
 * @property stockOpnameItemDao Menyediakan akses ke operasi data untuk entitas [StockOpnameItem].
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
        // Mendefinisikan migrasi otomatis dari database versi 1 ke 2.
        AutoMigration(from = 1, to = 2)
    ]
)
abstract class AppDatabase : RoomDatabase() {

    /**
     * Mengembalikan instance dari [BookMasterDao] untuk mengakses data master buku.
     * @return Data Access Object untuk tabel `book_master`.
     */
    abstract fun bookMasterDao(): BookMasterDao

    /**
     * Mengembalikan instance dari [StockOpnameReportDao] untuk mengakses data laporan.
     * @return Data Access Object untuk tabel `stock_opname_reports`.
     */
    abstract fun stockOpnameReportDao(): StockOpnameReportDao

    /**
     * Mengembalikan instance dari [StockOpnameItemDao] untuk mengakses data item laporan.
     * @return Data Access Object untuk tabel `stock_opname_items`.
     */
    abstract fun stockOpnameItemDao(): StockOpnameItemDao

    companion object {
        /**
         * Instance singleton dari [AppDatabase].
         * `@Volatile` memastikan bahwa perubahan pada variabel ini langsung terlihat oleh semua thread lain.
         */
        @Volatile
        private var INSTANCE: AppDatabase? = null

        /**
         * Mendapatkan instance singleton dari database.
         *
         * Metode ini menggunakan pola "double-checked locking" untuk membuat instance database
         * secara thread-safe, hanya jika belum ada. Jika database perlu migrasi dan migrasi tidak ditemukan,
         * `fallbackToDestructiveMigration()` akan menghapus database dan membuatnya ulang.
         *
         * @param context Konteks aplikasi.
         * @return instance singleton dari [AppDatabase].
         */
        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val currentInstance = INSTANCE
                if (currentInstance != null) {
                    return currentInstance
                }
                Log.d("AppDatabase_SETUP", "Creating new database instance. Target Version: 2")
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "stock_opname_perpus_db"
                )
                    .fallbackToDestructiveMigration()
                    .setJournalMode(JournalMode.TRUNCATE)
                    .build()
                INSTANCE = instance
                Log.d("AppDatabase_SETUP", "Database instance created.")
                instance
            }
        }
    }
}
