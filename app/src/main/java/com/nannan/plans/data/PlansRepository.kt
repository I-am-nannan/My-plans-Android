package com.nannan.plans.data

import android.content.Context
import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

class PlansRepository(context: Context) {
    private val db = PlansDatabase.get(context)
    private val dao = db.plansDao()

    fun observePlans(): Flow<List<PlanEntity>> = dao.observePlans()

    fun observeEntries(planId: Long): Flow<List<PlanEntryEntity>> =
        dao.observeEntries(planId)

    suspend fun createPlan(name: String): Long {
        val today = LocalDate.now().toEpochDay()
        val nextOrder = dao.maxSortOrder() + 1
        val id = dao.insertPlan(
            PlanEntity(name = name, createdAtEpochDay = today, sortOrder = nextOrder)
        )
        ensureEntry(id, today)
        return id
    }

    suspend fun ensureEntry(planId: Long, dateEpochDay: Long) {
        if (dao.getEntry(planId, dateEpochDay) == null) {
            dao.insertEntryIgnore(
                PlanEntryEntity(
                    planId = planId,
                    dateEpochDay = dateEpochDay,
                    content = ""
                )
            )
        }
    }

    suspend fun ensureTodayForAll(plans: List<PlanEntity>) {
        val today = LocalDate.now().toEpochDay()
        plans.forEach { ensureEntry(it.id, today) }
    }

    suspend fun setContent(planId: Long, dateEpochDay: Long, content: String) {
        ensureEntry(planId, dateEpochDay)
        dao.setContent(planId, dateEpochDay, content)
    }

    suspend fun renamePlan(id: Long, name: String) = dao.renamePlan(id, name)

    // 按传入顺序重排所有计划（数组下标即新的排序值）
    suspend fun reorderPlans(orderedIds: List<Long>) {
        db.withTransaction {
            orderedIds.forEachIndexed { index, id -> dao.updateSortOrder(id, index) }
        }
    }

    suspend fun deletePlan(id: Long) {
        dao.deleteEntries(id)
        dao.deletePlan(id)
    }
}
