package com.nannan.plans.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nannan.plans.data.PlanEntity
import com.nannan.plans.data.PlanEntryEntity
import com.nannan.plans.data.PlansRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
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
        // 每分钟检查一次是否跨天；跨天后更新 today，并为每个计划自动新建当天的空记录
        viewModelScope.launch {
            while (true) {
                val now = LocalDate.now()
                if (now != _today.value) _today.value = now
                delay(60_000)
            }
        }
        // 计划列表或当天变化时，保证每个计划都有“今天”这一行（空内容，等待填写）
        viewModelScope.launch {
            combine(repository.observePlans(), _today) { plans, _ -> plans }
                .collect { repository.ensureTodayForAll(it) }
        }
    }

    fun entries(planId: Long): Flow<List<PlanEntryEntity>> =
        repository.observeEntries(planId)

    fun createPlan(name: String) = viewModelScope.launch {
        repository.createPlan(name)
    }

    fun renamePlan(id: Long, name: String) = viewModelScope.launch {
        repository.renamePlan(id, name)
    }

    fun deletePlan(id: Long) = viewModelScope.launch {
        repository.deletePlan(id)
    }

    fun setContent(planId: Long, dateEpochDay: Long, content: String) =
        viewModelScope.launch {
            repository.setContent(planId, dateEpochDay, content)
        }

    fun reorderPlans(orderedIds: List<Long>) = viewModelScope.launch {
        repository.reorderPlans(orderedIds)
    }
}
