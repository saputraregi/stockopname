package com.example.aplikasistockopnameperpus.data.database

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

/**
 * Merepresentasikan satu item yang tercatat dalam sebuah sesi (laporan) stock opname.
 *
 * Entitas ini adalah "snapshot" dari status sebuah item pada saat sesi opname disimpan.
 * Ini digunakan untuk mencatat setiap tag yang dipindai (atau yang tidak dipindai) dalam konteks
 * sebuah [StockOpnameReport].
 *
 * @property reportId ID dari laporan ([StockOpnameReport]) induk. Bagian dari composite primary key.
 * @property rfidTagHexScanned EPC dari tag RFID yang dipindai. Bagian dari composite primary key.
 * @property tidScanned TID dari tag RFID yang dipindai, jika tersedia.
 * @property itemCodeMaster Kode item dari data master ([BookMaster]) yang cocok dengan tag ini. Bisa null jika ini tag asing.
 * @property titleMaster Judul dari data master ([BookMaster]) yang cocok. Bisa null jika ini tag asing.
 * @property scanTimestamp Waktu (dalam milidetik) saat item ini dipindai atau statusnya dicatat.
 * @property status Status akhir dari item ini dalam laporan (misalnya, "FOUND", "MISSING", "NEW_ITEM").
 * @property actualLocationIfDifferent Lokasi aktual tempat item ini dipindai jika berbeda dari lokasi yang diharapkan.
 * @property expectedLocationMaster Lokasi yang diharapkan dari item ini berdasarkan data master.
 * @property isNewOrUnexpectedItem Menandakan `true` jika item ini adalah item baru atau tidak terduga yang tidak ada di master data awal.
 */
@Entity(
    tableName = "stock_opname_items",
    primaryKeys = ["reportId", "rfidTagHexScanned"], // Kunci utama komposit
    foreignKeys = [
        ForeignKey(
            entity = StockOpnameReport::class,
            parentColumns = ["reportId"],
            childColumns = ["reportId"],
            onDelete = ForeignKey.CASCADE // Jika laporan dihapus, item-itemnya juga ikut terhapus.
        )
    ],
    indices = [Index(value = ["reportId"]), Index(value = ["rfidTagHexScanned"])]
)
data class StockOpnameItem(
    var reportId: Long,
    val rfidTagHexScanned: String,
    val tidScanned: String? = null,
    val itemCodeMaster: String?,
    val titleMaster: String?,
    val scanTimestamp: Long,
    val status: String,
    val actualLocationIfDifferent: String? = null,
    val expectedLocationMaster: String? = null,
    val isNewOrUnexpectedItem: Boolean = false
)
