package com.nannan.plans.data

import android.content.Context
import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

class PlansRepository(context: Context) {
    private val db = PlansDatabase.get(context)
    private val dao = db.plansDao()

    fun observePlans(): Flow<List<PlanEntity>> = dao.observePlans()

    fun observeTasks(planId: Long): Flow<List<PlanTaskEntity>> = dao.observeTasks(planId)

    fun observeTasksForDate(dateEpochDay: Long): Flow<List<PlanTaskEntity>> =
        dao.observeTasksForDate(dateEpochDay)

    suspend fun createPlan(name: String): Long {
        val today = LocalDate.now().toEpochDay()
        val nextOrder = dao.maxSortOrder() + 1
        return dao.insertPlan(
            PlanEntity(name = name, createdAtEpochDay = today, sortOrder = nextOrder)
        )
    }

    // 在当天任务末尾追加一条任务
    suspend fun addTask(planId: Long, dateEpochDay: Long, content: String): Long {
        val nextOrder = dao.maxTaskSortOrder(planId, dateEpochDay) + 1
        return dao.insertTask(
            PlanTaskEntity(
                planId = planId,
                dateEpochDay = dateEpochDay,
                content = content,
                sortOrder = nextOrder
            )
        )
    }

    // 在指定任务之后插入一条空任务（回车换行新建任务）
    suspend fun insertTaskAfter(taskId: Long): Long? {
        val task = dao.getTask(taskId) ?: return null
        return db.withTransaction {
            dao.shiftTaskOrdersAfter(task.planId, task.dateEpochDay, task.sortOrder)
            dao.insertTask(
                PlanTaskEntity(
                    planId = task.planId,
                    dateEpochDay = task.dateEpochDay,
                    content = "",
                    sortOrder = task.sortOrder + 1
                )
            )
        }
    }

    suspend fun setTaskContent(id: Long, content: String) = dao.setTaskContent(id, content)

    suspend fun setTaskDone(id: Long, done: Boolean) = dao.setTaskDone(id, done)

    suspend fun deleteTask(id: Long) = dao.deleteTask(id)

    // 保存编辑时，用草稿整体替换某一天的任务
    suspend fun saveDayTasks(planId: Long, dateEpochDay: Long, tasks: List<PlanTaskEntity>) {
        db.withTransaction {
            dao.deleteTasksForDay(planId, dateEpochDay)
            tasks.forEach { dao.insertTask(it.copy(planId = planId, dateEpochDay = dateEpochDay)) }
        }
    }

    suspend fun renamePlan(id: Long, name: String) = dao.renamePlan(id, name)

    // 按传入顺序重排所有计划（数组下标即新的排序值）
    suspend fun reorderPlans(orderedIds: List<Long>) {
        db.withTransaction {
            orderedIds.forEachIndexed { index, id -> dao.updateSortOrder(id, index) }
        }
    }

    suspend fun deletePlan(id: Long) {
        dao.deleteTasksForPlan(id)
        dao.deletePlan(id)
    }
}
