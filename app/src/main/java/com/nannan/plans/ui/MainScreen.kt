package com.nannan.plans.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nannan.plans.R
import com.nannan.plans.data.PlanEntity
import com.nannan.plans.data.PlanTaskEntity
import com.nannan.plans.ui.theme.MyPlansTheme
import java.time.LocalDate

private val AccentBlue = Color(0xFF3A8BFE)
private val InactiveGray = Color(0xFF666666)

private val weekChars = charArrayOf('一', '二', '三', '四', '五', '六', '日')

private fun formatDateHeader(date: LocalDate): String {
    val w = weekChars[date.dayOfWeek.value - 1]
    return "%d年%02d月%02d日 星期%s".format(date.year, date.monthValue, date.dayOfMonth, w)
}

private data class MainTab(
    @StringRes val labelRes: Int,
    @DrawableRes val iconRes: Int
)

private val mainTabs = listOf(
    MainTab(R.string.tab_today, R.drawable.ic_tab_today),
    MainTab(R.string.tab_my_plans, R.drawable.ic_tab_my_plans)
)

@Composable
fun MyPlansApp() {
    val viewModel: PlansViewModel = viewModel()
    var selectedIndex by rememberSaveable { mutableIntStateOf(0) }
    val saveableStateHolder = rememberSaveableStateHolder()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            saveableStateHolder.SaveableStateProvider(key = selectedIndex) {
                when (selectedIndex) {
                    0 -> TodayPlansScreen(viewModel)
                    else -> MyPlansScreen(viewModel)
                }
            }
        }
        MainBottomBar(
            selectedIndex = selectedIndex,
            onTabSelected = { selectedIndex = it }
        )
    }
}

/* ============================== My plans ============================== */

@Composable
private fun MyPlansScreen(viewModel: PlansViewModel) {
    val plans by viewModel.plans.collectAsStateWithLifecycle()
    var adding by rememberSaveable { mutableStateOf(false) }
    var currentPlanId by rememberSaveable { mutableStateOf<Long?>(null) }

    BackHandler(enabled = currentPlanId != null) { currentPlanId = null }

    val plan = currentPlanId?.let { id -> plans.firstOrNull { it.id == id } }

    if (plan != null) {
        PlanDetailScreen(
            viewModel = viewModel,
            plan = plan,
            onBack = { currentPlanId = null }
        )
    } else {
        PlanListScreen(
            viewModel = viewModel,
            plans = plans,
            adding = adding,
            onAddingChange = { adding = it },
            onOpenPlan = { currentPlanId = it }
        )
    }
}

@Composable
private fun PlanListScreen(
    viewModel: PlansViewModel,
    plans: List<PlanEntity>,
    adding: Boolean,
    onAddingChange: (Boolean) -> Unit,
    onOpenPlan: (Long) -> Unit
) {
    val listState = rememberLazyListState()
    // 拖动时使用本地顺序，松手后再落库
    var localPlans by remember { mutableStateOf(plans) }
    var draggingId by remember { mutableStateOf<Long?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    // 非拖动状态下，跟随数据库顺序（含跨天的自动补全等变化）
    LaunchedEffect(plans) {
        if (draggingId == null) localPlans = plans
    }

    // 点击“+”新建事件时把列表滚到顶部，保证能看到输入框
    LaunchedEffect(adding) {
        if (adding) listState.animateScrollToItem(0)
    }

    Column(Modifier.fillMaxSize()) {
        AppTopBar(
            title = stringResource(R.string.tab_my_plans),
            actions = {
                IconButton(onClick = { onAddingChange(true) }) {
                    Icon(
                        Icons.Filled.Add,
                        contentDescription = stringResource(R.string.action_create)
                    )
                }
            }
        )
        if (plans.isEmpty() && !adding) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    stringResource(R.string.empty_my_plans),
                    color = InactiveGray,
                    fontSize = 14.sp
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                if (adding) {
                    item(key = "adding") {
                        NewPlanRow(
                            onConfirm = { name ->
                                viewModel.createPlan(name)
                                onAddingChange(false)
                            },
                            onCancel = { onAddingChange(false) }
                        )
                    }
                }
                itemsIndexed(localPlans, key = { _, plan -> plan.id }) { _, plan ->
                    PlanRow(
                        plan = plan,
                        onClick = { onOpenPlan(plan.id) },
                        modifier = Modifier
                            .zIndex(if (plan.id == draggingId) 1f else 0f)
                            .graphicsLayer {
                                translationY = if (plan.id == draggingId) dragOffsetY else 0f
                            }
                            .pointerInput(plan.id) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        draggingId = plan.id
                                        dragOffsetY = 0f
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        dragOffsetY += dragAmount.y
                                        val from = localPlans.indexOfFirst { it.id == plan.id }
                                        if (from < 0) return@detectDragGesturesAfterLongPress
                                        val info = listState.layoutInfo.visibleItemsInfo
                                            .firstOrNull { it.key == plan.id }
                                            ?: return@detectDragGesturesAfterLongPress
                                        val itemHeight = info.size.toFloat()
                                        if (itemHeight <= 0f) return@detectDragGesturesAfterLongPress
                                        if (dragOffsetY > itemHeight / 2f && from < localPlans.lastIndex) {
                                            val moved = localPlans.toMutableList()
                                            val tmp = moved[from]
                                            moved[from] = moved[from + 1]
                                            moved[from + 1] = tmp
                                            localPlans = moved
                                            dragOffsetY -= itemHeight
                                        } else if (dragOffsetY < -itemHeight / 2f && from > 0) {
                                            val moved = localPlans.toMutableList()
                                            val tmp = moved[from]
                                            moved[from] = moved[from - 1]
                                            moved[from - 1] = tmp
                                            localPlans = moved
                                            dragOffsetY += itemHeight
                                        }
                                    },
                                    onDragEnd = {
                                        draggingId = null
                                        dragOffsetY = 0f
                                        viewModel.reorderPlans(localPlans.map { it.id })
                                    },
                                    onDragCancel = {
                                        draggingId = null
                                        dragOffsetY = 0f
                                        localPlans = plans
                                    }
                                )
                            }
                    )
                }
            }
        }
    }
}

@Composable
private fun NewPlanRow(onConfirm: (String) -> Unit, onCancel: () -> Unit) {
    var text by remember { mutableStateOf("") }
    var committed by remember { mutableStateOf(false) }
    var hasBeenFocused by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    fun commit() {
        if (committed) return
        committed = true
        keyboard?.hide()
        if (text.isNotBlank()) onConfirm(text.trim()) else onCancel()
    }

    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequester)
                .onFocusChanged {
                    if (it.isFocused) {
                        hasBeenFocused = true
                    } else if (hasBeenFocused) {
                        commit()
                    }
                },
            placeholder = {
                Text(stringResource(R.string.new_plan_placeholder), color = InactiveGray)
            },
            singleLine = true,
            textStyle = TextStyle(fontSize = 15.sp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { commit() })
        )
    }
}

@Composable
private fun PlanRow(plan: PlanEntity, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = plan.name,
            fontSize = 16.sp,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Icon(
            Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = InactiveGray
        )
    }
    HorizontalDivider(thickness = 0.5.dp, color = Color(0xFFF2F2F2))
}

/* ============================== 计划详情 ============================== */

private data class DraftTask(
    val uid: Long,
    val content: String,
    val done: Boolean
)

private class DetailListRow(
    val key: String,
    val day: Long,
    val header: Boolean = false,
    val placeholder: Boolean = false,
    val task: DraftTask? = null,
    val showDivider: Boolean = false
)

@Composable
private fun PlanDetailScreen(
    viewModel: PlansViewModel,
    plan: PlanEntity,
    onBack: () -> Unit
) {
    val tasksFlow = remember(plan.id) { viewModel.tasks(plan.id) }
    // null 表示任务还没从数据库读出，避免把“未加载”误当成“没有任务”而清空草稿
    val loadedTasks: List<PlanTaskEntity>? by
        tasksFlow.collectAsStateWithLifecycle(initialValue = null)
    val tasks = loadedTasks.orEmpty()
    val today by viewModel.today.collectAsStateWithLifecycle()
    val todayEpochDay = today.toEpochDay()

    var editing by rememberSaveable { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    var showRename by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }

    val listState = rememberSaveableLazyListState()

    val tasksByDay = remember(tasks) { tasks.groupBy { it.dateEpochDay } }
    val days = remember(plan.createdAtEpochDay, todayEpochDay) {
        (todayEpochDay downTo plan.createdAtEpochDay).toList()
    }

    // 编辑草稿：值为该天任务的基础顺序，勾选只影响展示位置，不改变基础顺序
    var drafts by remember { mutableStateOf<Map<Long, List<DraftTask>>>(emptyMap()) }
    var draftsLoaded by remember { mutableStateOf(false) }
    var nextDraftId by remember { mutableStateOf(-1L) }
    var focusTaskId by remember { mutableStateOf<Long?>(null) }

    // 进入编辑时，等数据库真正返回任务后再生成草稿：切 Tab / 旋转后 editing 会恢复为 true，
    // 但此时任务还没读出来，不能把“未加载”当成“没有任务”，否则保存会清空数据
    LaunchedEffect(editing, loadedTasks != null) {
        if (!editing) {
            drafts = emptyMap()
            draftsLoaded = false
        } else if (!draftsLoaded) {
            if (loadedTasks == null) return@LaunchedEffect
            draftsLoaded = true
            val draftMap = mutableMapOf<Long, List<DraftTask>>()
            days.forEach { day ->
                val list = (tasksByDay[day] ?: emptyList())
                    .sortedBy { it.sortOrder }
                    .map { DraftTask(uid = it.id, content = it.content, done = it.isDone) }
                draftMap[day] = if (list.isEmpty()) {
                    val uid = nextDraftId
                    nextDraftId -= 1
                    listOf(DraftTask(uid = uid, content = "", done = false))
                } else {
                    list
                }
            }
            drafts = draftMap
        }
    }

    fun updateDraftTask(day: Long, uid: Long, transform: (DraftTask) -> DraftTask) {
        val list = drafts[day] ?: return
        drafts = drafts + (day to list.map { if (it.uid == uid) transform(it) else it })
    }

    fun insertDraftAfter(day: Long, uid: Long) {
        val list = drafts[day].orEmpty()
        val index = list.indexOfFirst { it.uid == uid }
        val newUid = nextDraftId
        nextDraftId -= 1
        val newTask = DraftTask(uid = newUid, content = "", done = false)
        val insertIndex = if (index >= 0) index + 1 else list.size
        val updated = list.toMutableList().apply { add(insertIndex, newTask) }
        drafts = drafts + (day to updated)
        focusTaskId = newUid
    }

    // 空白任务按退格：删除该行，焦点回到上一行末尾
    fun deleteDraftTask(day: Long, uid: Long) {
        val list = drafts[day].orEmpty()
        val index = list.indexOfFirst { it.uid == uid }
        if (index < 0) return
        val display = list.withIndex()
            .sortedWith(compareBy({ it.value.done }, { it.index }))
            .map { it.value }
        val displayIndex = display.indexOfFirst { it.uid == uid }
        val previous = if (displayIndex > 0) display[displayIndex - 1] else null
        val updated = list.toMutableList().apply { removeAt(index) }
        if (updated.isEmpty()) {
            val newUid = nextDraftId
            nextDraftId -= 1
            val newTask = DraftTask(uid = newUid, content = "", done = false)
            drafts = drafts + (day to listOf(newTask))
            focusTaskId = newUid
        } else {
            drafts = drafts + (day to updated)
            val newDisplay = updated.withIndex()
                .sortedWith(compareBy({ it.value.done }, { it.index }))
                .map { it.value }
            focusTaskId = previous?.uid ?: newDisplay.firstOrNull()?.uid
        }
    }

    val rows = buildList {
        var emptyPlaceholderAdded = false
        days.forEach { day ->
            add(DetailListRow(key = "day-$day", day = day, header = true))
            val dayTasks = if (editing) {
                val base = drafts[day].orEmpty()
                base.withIndex()
                    .sortedWith(compareBy({ it.value.done }, { it.index }))
                    .map { it.value }
            } else {
                (tasksByDay[day] ?: emptyList())
                    .sortedWith(compareBy({ it.isDone }, { it.sortOrder }, { it.id }))
                    .map { DraftTask(uid = it.id, content = it.content, done = it.isDone) }
            }
            if (dayTasks.isEmpty()) {
                // 整条计划都没有任务时，只在第一条日期下显示一次“无计划”
                if (!emptyPlaceholderAdded && loadedTasks != null && tasks.isEmpty()) {
                    emptyPlaceholderAdded = true
                    add(DetailListRow(key = "empty-$day", day = day, placeholder = true, showDivider = true))
                }
            } else {
                dayTasks.forEachIndexed { index, task ->
                    add(
                        DetailListRow(
                            key = "task-${task.uid}",
                            day = day,
                            task = task,
                            showDivider = index == dayTasks.lastIndex
                        )
                    )
                }
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        AppTopBar(
            title = plan.name,
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.action_back)
                    )
                }
            },
            actions = {
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            Icons.Filled.MoreVert,
                            contentDescription = stringResource(R.string.action_more)
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        if (editing) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.menu_save_edit)) },
                                onClick = {
                                    menuExpanded = false
                                    drafts.forEach { (day, list) ->
                                        val tasksToSave = list
                                            .filter { it.content.isNotBlank() }
                                            .mapIndexed { index, task ->
                                                PlanTaskEntity(
                                                    planId = plan.id,
                                                    dateEpochDay = day,
                                                    content = task.content.trim(),
                                                    isDone = task.done,
                                                    sortOrder = index
                                                )
                                            }
                                        viewModel.saveDayTasks(plan.id, day, tasksToSave)
                                    }
                                    editing = false
                                }
                            )
                        } else {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.menu_edit)) },
                                onClick = { editing = true; menuExpanded = false }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.menu_rename)) },
                                onClick = { showRename = true; menuExpanded = false }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.menu_delete)) },
                                onClick = { showDelete = true; menuExpanded = false }
                            )
                        }
                    }
                }
            }
        )

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize()
        ) {
            items(rows, key = { it.key }) { row ->
                when {
                    row.header -> DayHeader(row.day, Modifier.animateItem())
                    row.placeholder -> DayPlaceholder(Modifier.animateItem())
                    else -> {
                        val task = row.task ?: return@items
                        if (editing) {
                            DetailEditableTaskRow(
                                task = task,
                                showDivider = row.showDivider,
                                requestFocus = focusTaskId == task.uid,
                                onFocusHandled = {
                                    if (focusTaskId == task.uid) focusTaskId = null
                                },
                                onDoneChange = { done ->
                                    updateDraftTask(row.day, task.uid) { it.copy(done = done) }
                                },
                                onContentChange = { text ->
                                    updateDraftTask(row.day, task.uid) { it.copy(content = text) }
                                },
                                onEnter = { insertDraftAfter(row.day, task.uid) },
                                onBackspaceOnEmpty = { deleteDraftTask(row.day, task.uid) },
                                modifier = Modifier.animateItem()
                            )
                        } else {
                            DetailReadonlyTaskRow(
                                task = task,
                                showDivider = row.showDivider,
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                }
            }
        }
    }

    if (showRename) {
        RenameDialog(
            initial = plan.name,
            onDismiss = { showRename = false },
            onConfirm = { name ->
                if (name.isNotBlank()) viewModel.renamePlan(plan.id, name.trim())
                showRename = false
            }
        )
    }
    if (showDelete) {
        DeleteDialog(
            planName = plan.name,
            onDismiss = { showDelete = false },
            onConfirm = {
                viewModel.deletePlan(plan.id)
                showDelete = false
                onBack()
            }
        )
    }
}

@Composable
private fun DayHeader(dayEpochDay: Long, modifier: Modifier = Modifier) {
    val date = LocalDate.ofEpochDay(dayEpochDay)
    Text(
        text = formatDateHeader(date),
        color = AccentBlue,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 2.dp)
    )
}

@Composable
private fun DayPlaceholder(modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.no_plan),
            color = InactiveGray,
            fontSize = 14.sp,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
        )
        HorizontalDivider(thickness = 0.5.dp, color = Color(0xFFF2F2F2))
    }
}

@Composable
private fun TaskCheckbox(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier
) {
    Checkbox(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier.size(22.dp),
        colors = CheckboxDefaults.colors(
            checkedColor = AccentBlue,
            uncheckedColor = InactiveGray,
            checkmarkColor = Color.White
        )
    )
}

@Composable
private fun DetailReadonlyTaskRow(
    task: DraftTask,
    showDivider: Boolean,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TaskCheckbox(checked = task.done, onCheckedChange = null)
            Spacer(Modifier.width(8.dp))
            Text(
                text = task.content,
                fontSize = 14.sp,
                color = if (task.done) InactiveGray else Color.Black,
                modifier = Modifier.weight(1f)
            )
        }
        if (showDivider) HorizontalDivider(thickness = 0.5.dp, color = Color(0xFFF2F2F2))
    }
}

@Composable
private fun DetailEditableTaskRow(
    task: DraftTask,
    showDivider: Boolean,
    requestFocus: Boolean,
    onFocusHandled: () -> Unit,
    onDoneChange: (Boolean) -> Unit,
    onContentChange: (String) -> Unit,
    onEnter: () -> Unit,
    onBackspaceOnEmpty: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusRequester = remember { FocusRequester() }
    var value by remember(task.uid) { mutableStateOf(TextFieldValue(task.content)) }

    LaunchedEffect(task.content) {
        if (value.text != task.content) {
            value = TextFieldValue(task.content, TextRange(task.content.length))
        }
    }

    LaunchedEffect(requestFocus) {
        if (requestFocus) {
            // 光标放到末尾
            value = value.copy(selection = TextRange(value.text.length))
            focusRequester.requestFocus()
            onFocusHandled()
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TaskCheckbox(checked = task.done, onCheckedChange = onDoneChange)
            Spacer(Modifier.width(8.dp))
            BasicTextField(
                value = value,
                onValueChange = { newValue ->
                    value = newValue
                    if (newValue.text != task.content) onContentChange(newValue.text)
                },
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester)
                    .onPreviewKeyEvent { event ->
                        if (value.text.isEmpty() &&
                            event.nativeKeyEvent.repeatCount == 0 &&
                            event.type == KeyEventType.KeyDown &&
                            event.key == Key.Backspace
                        ) {
                            onBackspaceOnEmpty()
                            true
                        } else {
                            false
                        }
                    },
                textStyle = TextStyle(
                    fontSize = 14.sp,
                    color = if (task.done) InactiveGray else Color.Black
                ),
                cursorBrush = SolidColor(AccentBlue),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(onNext = { onEnter() }),
                decorationBox = { innerTextField ->
                    Box {
                        if (value.text.isEmpty()) {
                            Text(
                                text = stringResource(R.string.task_input_hint),
                                color = InactiveGray,
                                fontSize = 14.sp
                            )
                        }
                        innerTextField()
                    }
                }
            )
        }
        if (showDivider) HorizontalDivider(thickness = 0.5.dp, color = Color(0xFFF2F2F2))
    }
}

@Composable
private fun RenameDialog(
    initial: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_rename_title)) },
        text = {
            TextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(name) }) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

@Composable
private fun DeleteDialog(
    planName: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_delete_title)) },
        text = {
            Text(stringResource(R.string.dialog_delete_confirm, planName))
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

/* ============================== 今日计划 ============================== */

private sealed class TodayRow(val key: String)
private class TodayHeaderRow(val plan: PlanEntity) : TodayRow("plan-${plan.id}")
private class TodayTaskRow(val task: PlanTaskEntity) : TodayRow("task-${task.id}")
private class TodayAddRow(val planId: Long) : TodayRow("add-$planId")

@Composable
private fun TodayPlansScreen(viewModel: PlansViewModel) {
    val plans by viewModel.plans.collectAsStateWithLifecycle()
    val today by viewModel.today.collectAsStateWithLifecycle()
    val todayEpochDay = today.toEpochDay()

    val tasksFlow = remember(todayEpochDay) { viewModel.tasksForDate(todayEpochDay) }
    val tasks by tasksFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val tasksByPlan = remember(tasks) { tasks.groupBy { it.planId } }
    var focusTaskId by remember { mutableStateOf<Long?>(null) }

    val rows = remember(plans, tasksByPlan) {
        buildList {
            plans.forEach { plan ->
                add(TodayHeaderRow(plan))
                tasksByPlan[plan.id].orEmpty().forEach { add(TodayTaskRow(it)) }
                add(TodayAddRow(plan.id))
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        AppTopBar(title = stringResource(R.string.tab_today))
        if (plans.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    stringResource(R.string.empty_today),
                    color = InactiveGray,
                    fontSize = 14.sp
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                items(rows, key = { it.key }) { row ->
                    when (row) {
                        is TodayHeaderRow -> TodayPlanHeader(row.plan)
                        is TodayTaskRow -> {
                            val planTasks = tasksByPlan[row.task.planId].orEmpty()
                            TodayTaskItem(
                                task = row.task,
                                requestFocus = focusTaskId == row.task.id,
                                onFocusHandled = {
                                    if (focusTaskId == row.task.id) focusTaskId = null
                                },
                                onToggle = { done -> viewModel.setTaskDone(row.task.id, done) },
                                onContentChange = { content ->
                                    viewModel.setTaskContent(row.task.id, content)
                                },
                                onEnter = {
                                    viewModel.insertTaskAfter(row.task.id) { newId ->
                                        focusTaskId = newId
                                    }
                                },
                                onBackspaceOnEmpty = {
                                    val index = planTasks.indexOfFirst { it.id == row.task.id }
                                    val previousId =
                                        if (index > 0) planTasks[index - 1].id else null
                                    viewModel.deleteTask(row.task.id)
                                    focusTaskId = previousId
                                },
                                modifier = Modifier.animateItem()
                            )
                        }
                        is TodayAddRow -> TodayAddTaskItem(
                            planId = row.planId,
                            onCommit = { content ->
                                // 提交后焦点留在“添加任务”行，方便继续输入下一条
                                viewModel.addTask(row.planId, todayEpochDay, content)
                            },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TodayPlanHeader(plan: PlanEntity) {
    Text(
        text = plan.name,
        color = AccentBlue,
        fontSize = 15.sp,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 2.dp)
    )
}

@Composable
private fun TodayTaskItem(
    task: PlanTaskEntity,
    requestFocus: Boolean,
    onFocusHandled: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onContentChange: (String) -> Unit,
    onEnter: () -> Unit,
    onBackspaceOnEmpty: () -> Unit,
    modifier: Modifier = Modifier
) {
    var value by remember(task.id) { mutableStateOf(TextFieldValue(task.content)) }
    var isFocused by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(requestFocus) {
        if (requestFocus) {
            // 光标放到末尾
            value = value.copy(selection = TextRange(value.text.length))
            focusRequester.requestFocus()
            onFocusHandled()
        }
    }

    // 外部（如迁移、跨天）内容变化时同步到输入框；正在输入时不要让旧回显覆盖新内容
    LaunchedEffect(task.content) {
        if (!isFocused && value.text != task.content) {
            value = TextFieldValue(task.content, TextRange(task.content.length))
        }
    }
    // 输入即保存：停止输入 300ms 后写入
    LaunchedEffect(value.text) {
        if (value.text != task.content) {
            kotlinx.coroutines.delay(300)
            onContentChange(value.text)
        }
    }
    // 条目被回收或页面切换时，补写尚未防抖保存的内容
    DisposableEffect(task.id) {
        onDispose {
            if (value.text != task.content) onContentChange(value.text)
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TaskCheckbox(checked = task.isDone, onCheckedChange = onToggle)
        Spacer(Modifier.width(8.dp))
        BasicTextField(
            value = value,
            onValueChange = { value = it },
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequester)
                .onFocusChanged { isFocused = it.isFocused }
                .onPreviewKeyEvent { event ->
                    if (value.text.isEmpty() &&
                        event.nativeKeyEvent.repeatCount == 0 &&
                        event.type == KeyEventType.KeyDown &&
                        event.key == Key.Backspace
                    ) {
                        onBackspaceOnEmpty()
                        true
                    } else {
                        false
                    }
                },
            textStyle = TextStyle(
                fontSize = 14.sp,
                color = if (task.isDone) InactiveGray else Color.Black
            ),
            cursorBrush = SolidColor(AccentBlue),
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { onEnter() })
        )
    }
}

@Composable
private fun TodayAddTaskItem(
    planId: Long,
    onCommit: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var value by remember(planId) { mutableStateOf(TextFieldValue("")) }
    var wasFocused by remember(planId) { mutableStateOf(false) }

    fun submit(text: String) {
        val content = text.trim()
        if (content.isNotEmpty()) onCommit(content)
    }

    // 把输入框里的文字提交成任务（输入法还在组词时不提交，避免把拼音当成任务）
    fun commit() {
        if (value.composition == null && value.text.isNotBlank()) {
            val text = value.text
            value = TextFieldValue("")
            submit(text)
        }
    }

    // 页面切换或条目回收时，避免未提交的输入丢失
    DisposableEffect(planId) {
        onDispose { commit() }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (value.text.isEmpty()) {
                Spacer(Modifier.width(30.dp))
            } else {
                // 一开始输入就显示复选框：这一行已经是一条任务
                TaskCheckbox(checked = false, onCheckedChange = null)
                Spacer(Modifier.width(8.dp))
            }
            BasicTextField(
                value = value,
                onValueChange = { newValue ->
                    val newlineIndex = newValue.text.indexOf('\n')
                    if (newlineIndex >= 0) {
                        // 换行键 / 多行粘贴：每一行都新建一条任务
                        value = TextFieldValue("")
                        newValue.text.split('\n').forEach { line -> submit(line) }
                    } else {
                        value = newValue
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .onFocusChanged { state ->
                        if (state.isFocused) {
                            wasFocused = true
                        } else if (wasFocused) {
                            commit()
                        }
                    },
                textStyle = TextStyle(fontSize = 14.sp, color = Color.Black),
                cursorBrush = SolidColor(AccentBlue),
                singleLine = false,
                maxLines = 1,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default),
                decorationBox = { innerTextField ->
                    Box {
                        if (value.text.isEmpty()) {
                            Text(
                                text = stringResource(R.string.add_task_hint),
                                color = InactiveGray,
                                fontSize = 14.sp
                            )
                        }
                        innerTextField()
                    }
                }
            )
        }
        if (value.text.isNotEmpty()) {
            // 输入内容已经成为任务，“新建计划”的空行显示在下一行（始终是最后一行）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Spacer(Modifier.width(30.dp))
                Text(
                    text = stringResource(R.string.add_task_hint),
                    color = InactiveGray,
                    fontSize = 14.sp
                )
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = Color(0xFFF2F2F2))
    }
}

/* ============================== 顶部栏 / 底部栏 ============================== */

@Composable
private fun AppTopBar(
    title: String,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(48.dp),
                contentAlignment = Alignment.Center
            ) { navigationIcon() }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = title,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier.size(48.dp),
                contentAlignment = Alignment.Center
            ) { actions() }
        }
        HorizontalDivider(thickness = 0.5.dp, color = Color(0xFFECECEC))
    }
}

@Composable
private fun rememberSaveableLazyListState(
    initialFirstVisibleItemIndex: Int = 0,
    initialFirstVisibleItemScrollOffset: Int = 0
): LazyListState {
    return rememberSaveable(saver = LazyListState.Saver) {
        LazyListState(initialFirstVisibleItemIndex, initialFirstVisibleItemScrollOffset)
    }
}

@Composable
private fun MainBottomBar(
    selectedIndex: Int,
    onTabSelected: (Int) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White)
    ) {
        HorizontalDivider(thickness = 0.5.dp, color = Color(0xFFECECEC))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(68.dp)
                .selectableGroup()
        ) {
            mainTabs.forEachIndexed { index, tab ->
                val isSelected = index == selectedIndex
                val contentColor = if (isSelected) AccentBlue else InactiveGray
                val interactionSource = remember { MutableInteractionSource() }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .selectable(
                            selected = isSelected,
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = { onTabSelected(index) },
                            role = Role.Tab
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Box(
                            modifier = Modifier
                                .requiredSize(36.dp)
                                .clip(CircleShape)
                                .indication(
                                    interactionSource = interactionSource,
                                    indication = ripple(bounded = true, radius = 18.dp)
                                )
                        )
                        Icon(
                            painter = painterResource(tab.iconRes),
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = stringResource(tab.labelRes),
                        color = contentColor,
                        fontSize = 10.sp,
                        fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun MyPlansAppPreview() {
    MyPlansTheme {
        MyPlansApp()
    }
}
