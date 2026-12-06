package com.nannan.plans.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nannan.plans.data.PlanEntity
import com.nannan.plans.data.PlanTaskEntity
import com.nannan.plans.data.PlansRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

class PlansViewModel(app: Application) : AndroidViewModel(app) {
    private val repository = PlansRepository(app)

    val plans: StateFlow<List<PlanEntity>> =
        repository.observePlans().stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    private val _today = MutableStateFlow(LocalDate.now())
    val today: StateFlow<LocalDate> = _today

    init {
        // 每分钟检查一次是否跨天；跨天后更新 today
        viewModelScope.launch {
            while (true) {
                val now = LocalDate.now()
                if (now != _today.value) _today.value = now
                delay(60_000)
            }
        }
    }

    fun tasks(planId: Long): Flow<List<PlanTaskEntity>> = repository.observeTasks(planId)

    fun tasksForDate(dateEpochDay: Long): Flow<List<PlanTaskEntity>> =
        repository.observeTasksForDate(dateEpochDay)

    fun createPlan(name: String) = viewModelScope.launch {
        repository.createPlan(name)
    }

    fun renamePlan(id: Long, name: String) = viewModelScope.launch {
        repository.renamePlan(id, name)
    }

    fun deletePlan(id: Long) = viewModelScope.launch {
        repository.deletePlan(id)
    }

    fun addTask(
        planId: Long,
        dateEpochDay: Long,
        content: String,
        onCreated: (Long) -> Unit = {}
    ) = viewModelScope.launch {
        val newId = repository.addTask(planId, dateEpochDay, content)
        onCreated(newId)
    }

    // 回车换行：在当前任务后插入一条空任务，并回调新任务 id 用于聚焦
    fun insertTaskAfter(taskId: Long, onCreated: (Long) -> Unit) = viewModelScope.launch {
        val newId = repository.insertTaskAfter(taskId)
        if (newId != null) onCreated(newId)
    }

    fun setTaskContent(id: Long, content: String) = viewModelScope.launch {
        repository.setTaskContent(id, content)
    }

    fun setTaskDone(id: Long, done: Boolean) = viewModelScope.launch {
        repository.setTaskDone(id, done)
    }

    fun deleteTask(id: Long) = viewModelScope.launch {
        repository.deleteTask(id)
    }

    fun saveDayTasks(planId: Long, dateEpochDay: Long, tasks: List<PlanTaskEntity>) =
        viewModelScope.launch {
            repository.saveDayTasks(planId, dateEpochDay, tasks)
        }

    fun reorderPlans(orderedIds: List<Long>) = viewModelScope.launch {
        repository.reorderPlans(orderedIds)
    }
}
