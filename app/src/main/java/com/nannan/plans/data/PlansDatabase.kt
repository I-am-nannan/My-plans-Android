package com.nannan.plans.data

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "plans")
data class PlanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAtEpochDay: Long,
    @ColumnInfo(defaultValue = "0") val sortOrder: Int = 0
)

@Entity(
    tableName = "plan_entries",
    indices = [Index(value = ["planId", "dateEpochDay"], unique = true)]
)
data class PlanEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val planId: Long,
    val dateEpochDay: Long,
    val content: String
)

@Dao
interface PlansDao {
    @Query("SELECT * FROM plans ORDER BY sortOrder ASC, id ASC")
    fun observePlans(): Flow<List<PlanEntity>>

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM plans")
    suspend fun maxSortOrder(): Int

    @Query("UPDATE plans SET sortOrder = :sortOrder WHERE id = :id")
    suspend fun updateSortOrder(id: Long, sortOrder: Int)

    @Insert
    suspend fun insertPlan(plan: PlanEntity): Long

    @Query("UPDATE plans SET name = :name WHERE id = :id")
    suspend fun renamePlan(id: Long, name: String)

    @Query("DELETE FROM plans WHERE id = :id")
    suspend fun deletePlan(id: Long)

    @Query("DELETE FROM plan_entries WHERE planId = :planId")
    suspend fun deleteEntries(planId: Long)

    @Query("SELECT * FROM plan_entries WHERE planId = :planId ORDER BY dateEpochDay DESC")
    fun observeEntries(planId: Long): Flow<List<PlanEntryEntity>>

    @Query("SELECT * FROM plan_entries WHERE planId = :planId AND dateEpochDay = :date LIMIT 1")
    suspend fun getEntry(planId: Long, date: Long): PlanEntryEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertEntryIgnore(entry: PlanEntryEntity): Long

    @Query("UPDATE plan_entries SET content = :content WHERE planId = :planId AND dateEpochDay = :date")
    suspend fun setContent(planId: Long, date: Long, content: String)
}

@Database(
    entities = [PlanEntity::class, PlanEntryEntity::class],
    version = 2,
    exportSchema = false
)
abstract class PlansDatabase : RoomDatabase() {
    abstract fun plansDao(): PlansDao

    companion object {
        @Volatile
        private var instance: PlansDatabase? = null

        // v1 -> v2：为 plans 表新增排序字段
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE plans ADD COLUMN sortOrder INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun get(context: Context): PlansDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    PlansDatabase::class.java,
                    "plans.db"
                ).addMigrations(MIGRATION_1_2).build().also { instance = it }
            }
        }
    }
}
