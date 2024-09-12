package com.reachtechlabs.crackers

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase

@Entity(tableName = "inventory")
data class InventoryItem(
    @PrimaryKey val id: Int,
    val name: String,
    val mrp: Double,
    val sellingPrice: Double
)

@Entity(tableName = "bills")
data class Bill(
    @PrimaryKey(autoGenerate = true) val billId: Int = 0,
    val date: Long,
    val total: Double
)

@Entity(
    tableName = "bill_items",
    foreignKeys = [
        ForeignKey(entity = Bill::class, parentColumns = ["billId"], childColumns = ["billId"]),
        ForeignKey(entity = InventoryItem::class, parentColumns = ["id"], childColumns = ["inventoryId"])
    ]
)

data class BillItem(
    @PrimaryKey(autoGenerate = true) val itemId: Int = 0,
    val billId: Int,
    val inventoryId: Int,
    val quantity: Int,
    val price: Double
)

@Dao
interface InventoryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: InventoryItem)

    @Query("SELECT * FROM inventory WHERE id = :id")
    suspend fun getItemById(id: Int): InventoryItem?

    @Insert
    suspend fun insertBill(bill: Bill): Long

    @Insert
    suspend fun insertBillItems(billItems: List<BillItem>)

    @Query("SELECT * FROM inventory")
    suspend fun getAllItems(): List<InventoryItem>
}

@Database(entities = [InventoryItem::class, Bill::class, BillItem::class], version = 1)
abstract class AppDatabase : RoomDatabase() {
    abstract fun inventoryDao(): InventoryDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "app_database"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
