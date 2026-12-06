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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nannan.plans.R
import com.nannan.plans.data.PlanEntity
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

@Composable
private fun PlanDetailScreen(
    viewModel: PlansViewModel,
    plan: PlanEntity,
    onBack: () -> Unit
) {
    val entriesFlow = remember(plan.id) { viewModel.entries(plan.id) }
    val entries by entriesFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val today by viewModel.today.collectAsStateWithLifecycle()
    val todayEpochDay = today.toEpochDay()

    var editing by rememberSaveable { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    var showRename by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }

    val listState = rememberSaveableLazyListState()
    val draft = remember { mutableStateMapOf<Long, String>() }

    val contentByDate = remember(entries) {
        entries.associate { it.dateEpochDay to it.content }
    }
    val days = remember(plan.createdAtEpochDay, todayEpochDay) {
        (todayEpochDay downTo plan.createdAtEpochDay).toList()
    }

    // 进入编辑或数据变化时，用当前内容填充草稿
    LaunchedEffect(editing, entries, days) {
        if (editing) {
            draft.clear()
            days.forEach { day -> draft[day] = contentByDate[day] ?: "" }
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
                                    draft.forEach { (day, text) ->
                                        viewModel.setContent(plan.id, day, text)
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
            items(days, key = { it }) { day ->
                DayRow(
                    dayEpochDay = day,
                    content = contentByDate[day] ?: "",
                    editing = editing,
                    draft = draft,
                    onDraftChange = { d, t -> draft[d] = t }
                )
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
private fun DayRow(
    dayEpochDay: Long,
    content: String,
    editing: Boolean,
    draft: SnapshotStateMap<Long, String>,
    onDraftChange: (Long, String) -> Unit
) {
    val date = LocalDate.ofEpochDay(dayEpochDay)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(
            text = formatDateHeader(date),
            color = AccentBlue,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
        Spacer(Modifier.height(6.dp))
        if (editing) {
            val text = draft[dayEpochDay] ?: content
            TextField(
                value = text,
                onValueChange = { onDraftChange(dayEpochDay, it) },
                modifier = Modifier.fillMaxWidth(),
                textStyle = TextStyle(fontSize = 14.sp)
            )
        } else if (content.isBlank()) {
            Text(stringResource(R.string.no_plan), color = InactiveGray, fontSize = 14.sp)
        } else {
            Text(content, fontSize = 14.sp)
        }
    }
    HorizontalDivider(thickness = 0.5.dp, color = Color(0xFFF2F2F2))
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

@Composable
private fun TodayPlansScreen(viewModel: PlansViewModel) {
    val plans by viewModel.plans.collectAsStateWithLifecycle()
    val today by viewModel.today.collectAsStateWithLifecycle()
    val todayEpochDay = today.toEpochDay()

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
                items(plans, key = { it.id }) { plan ->
                    TodayPlanRow(
                        viewModel = viewModel,
                        plan = plan,
                        todayEpochDay = todayEpochDay
                    )
                }
            }
        }
    }
}

@Composable
private fun TodayPlanRow(
    viewModel: PlansViewModel,
    plan: PlanEntity,
    todayEpochDay: Long
) {
    val entriesFlow = remember(plan.id) { viewModel.entries(plan.id) }
    val entries by entriesFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val current = entries.firstOrNull { it.dateEpochDay == todayEpochDay }?.content ?: ""

    var text by remember(plan.id, todayEpochDay) { mutableStateOf(current) }

    // 外部（如跨天）内容变化时同步到输入框
    LaunchedEffect(current) {
        if (current != text) text = current
    }
    // 输入即保存：停止输入 300ms 后写入
    LaunchedEffect(text) {
        kotlinx.coroutines.delay(300)
        viewModel.setContent(plan.id, todayEpochDay, text)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(
            text = plan.name,
            color = AccentBlue,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium
        )
        Spacer(Modifier.height(6.dp))
        TextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = {
                Text(stringResource(R.string.today_hint), color = InactiveGray)
            },
            textStyle = TextStyle(fontSize = 14.sp)
        )
    }
    HorizontalDivider(thickness = 0.5.dp, color = Color(0xFFF2F2F2))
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
