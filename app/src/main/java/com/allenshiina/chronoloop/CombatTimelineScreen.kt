package com.allenshiina.chronoloop

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private data class DemoTimelineTrack(
    val id: Long,
    val character: String,
    val initials: String,
    val tint: Color,
    val actions: List<DemoTimelineBlock>,
    val buffs: List<DemoTimelineBlock>
)

private data class DemoTimelineBlock(
    val id: Long,
    val title: String,
    val startSeconds: Int,
    val durationSeconds: Int,
    val color: Color,
    val detail: String,
    val isBuff: Boolean
)

private fun TimelineTrackWithBlocks.toUiTrack() = DemoTimelineTrack(
    id = track.id,
    character = track.character,
    initials = track.initials,
    tint = Color(track.tintArgb),
    actions = blocks.filterNot { it.isBuff }.map { it.toUiBlock() },
    buffs = blocks.filter { it.isBuff }.map { it.toUiBlock() }
)

private fun TimelineBlockEntity.toUiBlock() = DemoTimelineBlock(
    id = id,
    title = title,
    startSeconds = startSeconds,
    durationSeconds = durationSeconds,
    color = Color(colorArgb),
    detail = detail,
    isBuff = isBuff
)

@Composable
internal fun CombatTimelineScreen() {
    val context = LocalContext.current
    val database = remember(context) { TimelineDatabase.getInstance(context) }
    val dao = remember(database) { database.timelineDao() }
    val scope = rememberCoroutineScope()
    var tracks by remember { mutableStateOf<List<DemoTimelineTrack>>(emptyList()) }
    var selectedBlock by remember { mutableStateOf<DemoTimelineBlock?>(null) }
    var selectedTrackId by remember { mutableLongStateOf(-1L) }
    var showHelp by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showAddTrackDialog by remember { mutableStateOf(false) }
    var addAsBuff by remember { mutableStateOf(false) }
    var editingBlock by remember { mutableStateOf<DemoTimelineBlock?>(null) }
    var editingTrackIndex by remember { mutableIntStateOf(0) }
    val verticalState = rememberScrollState()
    val horizontalState = rememberScrollState()
    val labelWidth = 108.dp
    val pixelsPerSecond = 42.dp
    val timelineWidth = pixelsPerSecond * 32

    LaunchedEffect(database) {
        database.seedIfEmpty()
        dao.observeTimeline().collect { rows -> tracks = rows.map { it.toUiTrack() } }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(top = 18.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("COMBAT TIMELINE", color = MaterialTheme.colorScheme.primary, fontSize = 10.sp, letterSpacing = 1.5.sp)
                Text("战斗轴编辑", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            }
            Row {
                TextButton(onClick = { showHelp = true }) { Text("说明") }
                OutlinedButton(onClick = { showAddTrackDialog = true }) { Text("＋ 角色") }
                Button(onClick = { addAsBuff = false; editingBlock = null; editingTrackIndex = 0; showAddDialog = true }, enabled = tracks.isNotEmpty()) { Text("＋ 片段") }
            }
        }

        Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(labelWidth).height(38.dp).padding(start = 14.dp), contentAlignment = Alignment.CenterStart) {
                Text("角色 / 轨道", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
            }
            Row(Modifier.weight(1f).horizontalScroll(horizontalState), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.width(timelineWidth).height(38.dp)) {
                    for (second in 0 until 32) {
                        Box(Modifier.width(pixelsPerSecond).fillMaxHeight(), contentAlignment = Alignment.CenterStart) {
                            if (second % 5 == 0) Text("${second}s", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f))

        if (tracks.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
            Row(Modifier.weight(1f).fillMaxWidth()) {
                Column(Modifier.width(labelWidth).fillMaxHeight().verticalScroll(verticalState)) {
                    tracks.forEach { track ->
                        Column {
                            Row(Modifier.fillMaxWidth().height(42.dp).padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                Surface(Modifier.size(27.dp), shape = RoundedCornerShape(9.dp), color = track.tint.copy(alpha = .22f)) {
                                    Box(contentAlignment = Alignment.Center) { Text(track.initials, color = track.tint, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                                }
                                Text(track.character, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            TrackNameRow("动作")
                            TrackNameRow("Buff")
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .35f))
                        }
                    }
                }
                Column(Modifier.weight(1f).fillMaxHeight().horizontalScroll(horizontalState).verticalScroll(verticalState)) {
                    Column(Modifier.width(timelineWidth)) {
                        tracks.forEach { track ->
                            Column {
                                Box(Modifier.fillMaxWidth().height(42.dp).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .25f))) {
                                    TimelineGrid(pixelsPerSecond)
                                }
                                TimelineTrackRow(track.actions, pixelsPerSecond, MaterialTheme.colorScheme.surface) {
                                    selectedBlock = it
                                    selectedTrackId = track.id
                                }
                                TimelineTrackRow(track.buffs, pixelsPerSecond, MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .28f)) {
                                    selectedBlock = it
                                    selectedTrackId = track.id
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .35f))
                            }
                        }
                    }
                }
            }
        }

        selectedBlock?.let { block ->
            Surface(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(14.dp)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text(block.title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text(block.detail, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                    }
                    TextButton(onClick = {
                        editingTrackIndex = tracks.indexOfFirst { it.id == selectedTrackId }.coerceAtLeast(0)
                        addAsBuff = block.isBuff
                        editingBlock = block
                        showAddDialog = true
                    }) { Text("编辑") }
                    TextButton(onClick = {
                        scope.launch { dao.deleteBlock(block.id) }
                        selectedBlock = null
                    }) { Text("删除") }
                }
            }
        } ?: Text("点击时间片段查看详情 · 修改内容会自动保存到本机", Modifier.fillMaxWidth().padding(vertical = 12.dp), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
    }

    if (showAddTrackDialog) {
        AddTimelineTrackDialog(
            onDismiss = { showAddTrackDialog = false },
            onCreate = { name ->
                val palette = listOf(0xFF8DA8E8.toInt(), 0xFFE0B47D.toInt(), 0xFFB5A0E8.toInt(), 0xFF75B7A6.toInt(), 0xFFD98C9B.toInt())
                scope.launch {
                    dao.insertTrack(
                        TimelineTrackEntity(
                            position = tracks.size,
                            character = name,
                            initials = name.take(1),
                            tintArgb = palette[tracks.size % palette.size]
                        )
                    )
                }
                showAddTrackDialog = false
            }
        )
    }

    if (showAddDialog && tracks.isNotEmpty()) {
        TimelineBlockDialog(
            characterNames = tracks.map { it.character },
            initial = editingBlock,
            initialBuff = addAsBuff,
            initialCharacterIndex = editingTrackIndex,
            onDismiss = { showAddDialog = false; editingBlock = null },
            onSave = { characterIndex, title, start, duration, isBuff ->
                val targetTrack = tracks[characterIndex]
                val color = if (isBuff) Color(0xFF5E9F91) else targetTrack.tint
                val detail = "$title · $start–${start + duration} 秒"
                scope.launch {
                    val entity = TimelineBlockEntity(
                        id = editingBlock?.id ?: 0L,
                        trackId = targetTrack.id,
                        isBuff = isBuff,
                        title = title,
                        startSeconds = start,
                        durationSeconds = duration,
                        colorArgb = color.toArgbInt(),
                        detail = detail
                    )
                    if (editingBlock == null) dao.insertBlock(entity) else dao.updateBlock(entity)
                }
                selectedBlock = null
                showAddDialog = false
                editingBlock = null
            }
        )
    }

    if (showHelp) {
        AlertDialog(
            onDismissRequest = { showHelp = false },
            title = { Text("时间轴操作说明") },
            text = { Text("左侧显示角色和轨道名称，右侧为统一时间刻度。点击「添加」可为角色创建动作或 Buff 片段；点击已有片段可编辑或删除。所有修改会自动保存到本机数据库，重新打开应用后仍会保留。") },
            confirmButton = { TextButton(onClick = { showHelp = false }) { Text("知道了") } }
        )
    }
}

private fun Color.toArgbInt(): Int = android.graphics.Color.argb(
    (alpha * 255).toInt(), (red * 255).toInt(), (green * 255).toInt(), (blue * 255).toInt()
)


@Composable
private fun AddTimelineTrackDialog(
    onDismiss: () -> Unit,
    onCreate: (String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("添加角色轨道") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("创建后即可为该角色添加动作和 Buff。", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(12) },
                    label = { Text("角色名称") },
                    placeholder = { Text("例如：今汐") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = { onCreate(name.trim()) }) { Text("创建") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun TimelineBlockDialog(
    characterNames: List<String>,
    initial: DemoTimelineBlock?,
    initialBuff: Boolean,
    initialCharacterIndex: Int,
    onDismiss: () -> Unit,
    onSave: (Int, String, Int, Int, Boolean) -> Unit
) {
    var characterIndex by remember(initial, initialCharacterIndex) { mutableIntStateOf(initialCharacterIndex.coerceIn(0, (characterNames.size - 1).coerceAtLeast(0))) }
    var title by remember(initial) { mutableStateOf(initial?.title ?: "") }
    var start by remember(initial) { mutableStateOf(initial?.startSeconds?.toString() ?: "0") }
    var duration by remember(initial) { mutableStateOf(initial?.durationSeconds?.toString() ?: "2") }
    var isBuff by remember(initial, initialBuff) { mutableStateOf(initial?.isBuff ?: initialBuff) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "添加时间片段" else "编辑时间片段") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("归属角色", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    characterNames.forEachIndexed { index, name ->
                        FilterChip(selected = characterIndex == index, onClick = { characterIndex = index }, label = { Text(name) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !isBuff, onClick = { isBuff = false }, label = { Text("动作") })
                    FilterChip(selected = isBuff, onClick = { isBuff = true }, label = { Text("Buff") })
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("名称") }, singleLine = true)
                OutlinedTextField(value = start, onValueChange = { start = it.filter(Char::isDigit).take(4) }, label = { Text("开始时间（秒）") }, singleLine = true)
                OutlinedTextField(value = duration, onValueChange = { duration = it.filter(Char::isDigit).take(4) }, label = { Text("持续时间（秒）") }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(enabled = title.isNotBlank() && (start.toIntOrNull() ?: -1) >= 0 && (duration.toIntOrNull() ?: 0) > 0,
                onClick = { onSave(characterIndex, title.trim(), start.toInt(), duration.toInt(), isBuff) }) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun TrackNameRow(name: String) {
    Row(Modifier.fillMaxWidth().height(44.dp).padding(start = 45.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(name, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
    }
}

@Composable
private fun TimelineGrid(pixelsPerSecond: androidx.compose.ui.unit.Dp) {
    Row(Modifier.fillMaxSize()) {
        for (second in 0 until 32) {
            Box(Modifier.width(pixelsPerSecond).fillMaxHeight(), contentAlignment = Alignment.CenterStart) {
                Box(Modifier.width(1.dp).fillMaxHeight().background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (second % 5 == 0) .55f else .18f)))
            }
        }
    }
}

@Composable
private fun TimelineTrackRow(
    blocks: List<DemoTimelineBlock?>,
    pixelsPerSecond: androidx.compose.ui.unit.Dp,
    rowColor: Color,
    onSelect: (DemoTimelineBlock) -> Unit
) {
    Box(Modifier.fillMaxWidth().height(44.dp).background(rowColor)) {
        blocks.filterNotNull().forEach { block ->
            Box(
                Modifier.offset(x = pixelsPerSecond * block.startSeconds, y = 7.dp)
                    .width((pixelsPerSecond * block.durationSeconds).coerceAtLeast(46.dp))
                    .height(30.dp).clip(RoundedCornerShape(7.dp)).background(block.color)
                    .clickable { onSelect(block) }.padding(horizontal = 6.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(block.title, color = Color(0xFF10151D), fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
