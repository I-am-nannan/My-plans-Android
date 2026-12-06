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
    tableName = "plan_tasks",
    indices = [Index(value = ["planId", "dateEpochDay"])]
)
data class PlanTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val planId: Long,
    val dateEpochDay: Long,
    val content: String,
    @ColumnInfo(defaultValue = "0") val isDone: Boolean = false,
    @ColumnInfo(defaultValue = "0") val sortOrder: Int = 0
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

    // 任务按“未完成在前、已完成在后”输出，组内保持原始顺序
    @Query(
        "SELECT * FROM plan_tasks WHERE planId = :planId " +
            "ORDER BY dateEpochDay DESC, isDone ASC, sortOrder ASC, id ASC"
    )
    fun observeTasks(planId: Long): Flow<List<PlanTaskEntity>>

    @Query(
        "SELECT * FROM plan_tasks WHERE dateEpochDay = :date " +
            "ORDER BY isDone ASC, sortOrder ASC, id ASC"
    )
    fun observeTasksForDate(date: Long): Flow<List<PlanTaskEntity>>

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM plan_tasks WHERE planId = :planId AND dateEpochDay = :date")
    suspend fun maxTaskSortOrder(planId: Long, date: Long): Int

    @Query("SELECT * FROM plan_tasks WHERE id = :id")
    suspend fun getTask(id: Long): PlanTaskEntity?

    @Query(
        "UPDATE plan_tasks SET sortOrder = sortOrder + 1 " +
            "WHERE planId = :planId AND dateEpochDay = :date AND sortOrder > :sortOrder"
    )
    suspend fun shiftTaskOrdersAfter(planId: Long, date: Long, sortOrder: Int)

    @Insert
    suspend fun insertTask(task: PlanTaskEntity): Long

    @Query("UPDATE plan_tasks SET content = :content WHERE id = :id")
    suspend fun setTaskContent(id: Long, content: String)

    @Query("UPDATE plan_tasks SET isDone = :done WHERE id = :id")
    suspend fun setTaskDone(id: Long, done: Boolean)

    @Query("DELETE FROM plan_tasks WHERE id = :id")
    suspend fun deleteTask(id: Long)

    @Query("DELETE FROM plan_tasks WHERE planId = :planId AND dateEpochDay = :date")
    suspend fun deleteTasksForDay(planId: Long, date: Long)

    @Query("DELETE FROM plan_tasks WHERE planId = :planId")
    suspend fun deleteTasksForPlan(planId: Long)
}

@Database(
    entities = [PlanEntity::class, PlanTaskEntity::class],
    version = 3,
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

        // v2 -> v3：把“每天一段多行文本”拆成一条条任务，空行忽略
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `plan_tasks` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`planId` INTEGER NOT NULL, " +
                        "`dateEpochDay` INTEGER NOT NULL, " +
                        "`content` TEXT NOT NULL, " +
                        "`isDone` INTEGER NOT NULL DEFAULT 0, " +
                        "`sortOrder` INTEGER NOT NULL DEFAULT 0)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_plan_tasks_planId_dateEpochDay` " +
                        "ON `plan_tasks` (`planId`, `dateEpochDay`)"
                )

                val entries = mutableListOf<Triple<Long, Long, String>>()
                db.query("SELECT planId, dateEpochDay, content FROM plan_entries").use { cursor ->
                    val planIdIndex = cursor.getColumnIndexOrThrow("planId")
                    val dateIndex = cursor.getColumnIndexOrThrow("dateEpochDay")
                    val contentIndex = cursor.getColumnIndexOrThrow("content")
                    while (cursor.moveToNext()) {
                        entries += Triple(
                            cursor.getLong(planIdIndex),
                            cursor.getLong(dateIndex),
                            cursor.getString(contentIndex)
                        )
                    }
                }

                val nextOrderByDay = mutableMapOf<Pair<Long, Long>, Int>()
                entries.forEach { (planId, date, content) ->
                    val key = planId to date
                    var order = nextOrderByDay.getOrDefault(key, 0)
                    content.lines().forEach { line ->
                        val text = line.trim()
                        if (text.isNotEmpty()) {
                            db.execSQL(
                                "INSERT INTO plan_tasks (planId, dateEpochDay, content, isDone, sortOrder) " +
                                    "VALUES (?, ?, ?, 0, ?)",
                                arrayOf<Any>(planId, date, text, order)
                            )
                            order += 1
                        }
                    }
                    nextOrderByDay[key] = order
                }

                db.execSQL("DROP TABLE `plan_entries`")
            }
        }

        fun get(context: Context): PlansDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    PlansDatabase::class.java,
                    "plans.db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3).build().also { instance = it }
            }
        }
    }
}
