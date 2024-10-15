package com.reachtechlabs.crackers

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update

@Entity(tableName = "inventory")
data class InventoryItem(
    @PrimaryKey val id: Int,
    val name: String,
    val mrp: Double,
    val sellingPrice: Double
)

@Entity(tableName = "bills")
data class Bill(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val items: String,
    val totalAmount: Double,
    val date: Long, // Store the date in milliseconds
    val discount: Double = 0.0
)

data class DailySales(
    val date: Long,
    val totalSales: Double
)

@Dao
interface InventoryDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(item: InventoryItem)

    @Query("SELECT * FROM inventory WHERE id = :id")
    suspend fun getItemById(id: Int): InventoryItem?

    @Query("SELECT * FROM inventory")
    suspend fun getAllItems(): List<InventoryItem>

    @Query("SELECT COUNT(*) FROM inventory")
    suspend fun getItemCount(): Int

    @Update
    suspend fun updateItem(item: InventoryItem)

    @Delete
    suspend fun deleteItem(item: InventoryItem)
}

@Dao
interface BillDao {
    @Insert
    suspend fun insertBill(bill: Bill)

    @Query("SELECT * FROM bills ORDER BY date DESC")
    suspend fun getAllBills(): List<Bill>

    @Query("SELECT date, SUM(totalAmount) as totalSales FROM bills GROUP BY date ORDER BY date DESC")
    suspend fun getTotalSalesByDate(): List<DailySales>

    @Query("SELECT * FROM bills ORDER BY id DESC LIMIT 1")
    suspend fun getLastInsertedBill(): Bill?

    @Query("SELECT * FROM bills WHERE id = :id")
    suspend fun getBillById(id: Int): Bill?

    @Update
    suspend fun updateBill(bill: Bill)
}

@Database(entities = [InventoryItem::class, Bill::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun inventoryDao(): InventoryDao
    abstract fun billDao(): BillDao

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
