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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class DemoTimelineTrack(
    val character: String,
    val initials: String,
    val tint: Color,
    val actions: List<DemoTimelineBlock>,
    val buffs: List<DemoTimelineBlock>
)

private data class DemoTimelineBlock(
    val title: String,
    val startSeconds: Int,
    val durationSeconds: Int,
    val color: Color,
    val detail: String
)

private val initialDemoTracks = listOf(
    DemoTimelineTrack("角色 A", "A", Color(0xFF8DA8E8),
        listOf(
            DemoTimelineBlock("登场", 0, 2, Color(0xFF8097D6), "角色 A 登场 · 0 秒"),
            DemoTimelineBlock("共鸣技能", 4, 2, Color(0xFF8097D6), "角色 A 共鸣技能 · 4 秒"),
            DemoTimelineBlock("切换", 10, 1, Color(0xFF8097D6), "切换至下一位角色 · 10 秒")
        ),
        listOf(DemoTimelineBlock("团队增益 A", 4, 10, Color(0xFF5E9F91), "团队增益 A · 4–14 秒"))
    ),
    DemoTimelineTrack("角色 B", "B", Color(0xFFE0B47D),
        listOf(
            DemoTimelineBlock("登场", 10, 2, Color(0xFFC18B55), "角色 B 登场 · 10 秒"),
            DemoTimelineBlock("强化技能", 13, 3, Color(0xFFC18B55), "角色 B 强化技能 · 13 秒")
        ),
        listOf(DemoTimelineBlock("伤害增益", 13, 8, Color(0xFF5E9F91), "伤害增益 · 13–21 秒"))
    ),
    DemoTimelineTrack("主输出", "C", Color(0xFFB5A0E8),
        listOf(
            DemoTimelineBlock("输出启动", 21, 2, Color(0xFF9A83D1), "主输出开始 · 21 秒"),
            DemoTimelineBlock("共鸣解放", 25, 3, Color(0xFF9A83D1), "主输出共鸣解放 · 25 秒")
        ),
        listOf(DemoTimelineBlock("爆发窗口", 21, 9, Color(0xFFB18A54), "主输出爆发窗口 · 21–30 秒"))
    )
)

@Composable
internal fun CombatTimelineScreen() {
    var tracks by remember { mutableStateOf(initialDemoTracks) }
    val verticalState = rememberScrollState()
    val horizontalState = rememberScrollState()
    var selectedBlock by remember { mutableStateOf<DemoTimelineBlock?>(null) }
    var showHelp by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var addAsBuff by remember { mutableStateOf(false) }
    var editingBlock by remember { mutableStateOf<DemoTimelineBlock?>(null) }
    val labelWidth = 108.dp
    val pixelsPerSecond = 42.dp
    val timelineWidth = pixelsPerSecond * 32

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
                Button(onClick = { addAsBuff = false; editingBlock = null; showAddDialog = true }) { Text("＋ 添加") }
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
                            TimelineTrackRow(track.actions, pixelsPerSecond, MaterialTheme.colorScheme.surface) { selectedBlock = it }
                            TimelineTrackRow(track.buffs, pixelsPerSecond, MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .28f)) { selectedBlock = it }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .35f))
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
                    TextButton(onClick = { selectedBlock = null; addAsBuff = block.color == Color(0xFF5E9F91) || block.color == Color(0xFFB18A54); editingBlock = block; showAddDialog = true }) { Text("编辑") }
                    TextButton(onClick = {
                        tracks = tracks.map { t -> t.copy(actions = t.actions - block, buffs = t.buffs - block) }
                        selectedBlock = null
                    }) { Text("删除") }
                }
            }
        } ?: Text("点击时间片段查看详情 · 示例数据仅用于界面预览", Modifier.fillMaxWidth().padding(vertical = 12.dp), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
    }

    if (showAddDialog) {
        TimelineBlockDialog(
            characterNames = tracks.map { it.character },
            initial = editingBlock,
            initialBuff = addAsBuff,
            onDismiss = { showAddDialog = false; editingBlock = null },
            onSave = { characterIndex, title, start, duration, isBuff ->
                val color = if (isBuff) Color(0xFF5E9F91) else tracks[characterIndex].tint
                val block = DemoTimelineBlock(title, start, duration, color, "$title · $start–${start + duration} 秒")
                tracks = tracks.mapIndexed { index, track ->
                    if (index != characterIndex) track.copy(
                        actions = if (editingBlock != null) track.actions - editingBlock else track.actions,
                        buffs = if (editingBlock != null) track.buffs - editingBlock else track.buffs
                    ) else if (isBuff) track.copy(actions = track.actions - (editingBlock ?: block), buffs = (track.buffs - (editingBlock ?: block)) + block)
                    else track.copy(buffs = track.buffs - (editingBlock ?: block), actions = (track.actions - (editingBlock ?: block)) + block)
                }
                selectedBlock = block
                showAddDialog = false
                editingBlock = null
            }
        )
    }

    if (showHelp) {
        AlertDialog(onDismissRequest = { showHelp = false }, title = { Text("时间轴操作说明") },
            text = { Text("左侧显示角色和轨道名称，右侧为统一时间刻度。点击「添加」可为角色创建动作或 Buff 片段；点击已有片段可编辑或删除。当前数据仅保存在本次页面状态中，退出页面后不会持久化。") },
            confirmButton = { TextButton(onClick = { showHelp = false }) { Text("知道了") } })
    }
}

@Composable
private fun TimelineBlockDialog(
    characterNames: List<String>,
    initial: DemoTimelineBlock?,
    initialBuff: Boolean,
    onDismiss: () -> Unit,
    onSave: (Int, String, Int, Int, Boolean) -> Unit
) {
    var characterIndex by remember { mutableIntStateOf(0) }
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var start by remember { mutableStateOf(initial?.startSeconds?.toString() ?: "0") }
    var duration by remember { mutableStateOf(initial?.durationSeconds?.toString() ?: "2") }
    var isBuff by remember { mutableStateOf(initialBuff) }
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
    blocks: List<DemoTimelineBlock>,
    pixelsPerSecond: androidx.compose.ui.unit.Dp,
    rowColor: Color,
    onSelect: (DemoTimelineBlock) -> Unit
) {
    Box(Modifier.fillMaxWidth().height(44.dp).background(rowColor)) {
        blocks.forEach { block ->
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
