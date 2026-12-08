package com.allenshiina.chronoloop

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Handler
import android.os.Looper
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val Ink = Color(0xFF111827)
private val NightSurface = Color(0xFF182235)
private val DoneBlue = Color(0xFF607BC8)
private val ActiveLilac = Color(0xFFA5B4FC)
private val UpcomingAmber = Color(0xFFD6A35C)
private val MutedTrack = Color(0xFF344258)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ChronoLoopApp() }
    }
}

private enum class Destination(val label: String) {
    Reminder("提醒"), Presets("预设"), Settings("设置")
}

private enum class TimerStatus { Idle, Running, Paused, Finished }

@Composable
private fun ChronoLoopApp() {
    var dark by remember { mutableStateOf(true) }
    var destination by remember { mutableStateOf(Destination.Reminder) }
    var config by remember { mutableStateOf(TimerConfig()) }
    var status by remember { mutableStateOf(TimerStatus.Idle) }
    var elapsed by remember { mutableLongStateOf(0L) }
    var lastCueCycle by remember { mutableIntStateOf(-1) }
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val colors = if (dark) darkColorScheme(
        primary = ActiveLilac,
        onPrimary = Ink,
        background = Ink,
        surface = NightSurface,
        onSurface = Color(0xFFE8ECF5),
        secondary = UpcomingAmber
    ) else lightColorScheme(
        primary = Color(0xFF5268B8),
        secondary = Color(0xFF9A682B),
        background = Color(0xFFF4F6FB),
        surface = Color.White
    )

    LaunchedEffect(status) {
        if (status == TimerStatus.Running) {
            var previous = android.os.SystemClock.elapsedRealtime()
            while (status == TimerStatus.Running) {
                delay(50)
                val now = android.os.SystemClock.elapsedRealtime()
                val delta = now - previous
                previous = now
                val previousElapsed = elapsed
                elapsed = (elapsed + delta).coerceAtMost(config.totalSeconds * 1000L)

                // Fire once when elapsed time crosses each cycle's end-minus-cue threshold.
                // The final short cycle uses its real duration, not the nominal cycle length.
                val firstCycle = (previousElapsed / (config.cycleSeconds * 1000L)).toInt()
                val lastCycle = ((elapsed - 1L).coerceAtLeast(0L) / (config.cycleSeconds * 1000L)).toInt()
                for (cycleIndex in firstCycle..lastCycle) {
                    val cueAt = cueThresholdMillis(cycleIndex, config)
                    if (cueAt != null && previousElapsed < cueAt && elapsed >= cueAt &&
                        cycleIndex != lastCueCycle
                    ) {
                        lastCueCycle = cycleIndex
                        if (config.vibration) vibrate(context)
                        if (config.sound) playCue()
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                message = "第 ${cycleIndex + 1} 周期即将结束",
                                withDismissAction = true,
                                duration = SnackbarDuration.Short
                            )
                        }
                    }
                }
                if (elapsed >= config.totalSeconds * 1000L) {
                    status = TimerStatus.Finished
                    break
                }
            }
        }
    }

    MaterialTheme(colorScheme = colors) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    Destination.entries.forEach { item ->
                        NavigationBarItem(
                            selected = destination == item,
                            onClick = { destination = item },
                            icon = {
                                Icon(
                                    when (item) {
                                        Destination.Reminder -> Icons.Rounded.Alarm
                                        Destination.Presets -> Icons.Rounded.Tune
                                        Destination.Settings -> Icons.Rounded.Settings
                                    }, contentDescription = item.label
                                )
                            },
                            label = { Text(item.label) }
                        )
                    }
                }
            }
        ) { padding ->
            AnimatedContent(destination, modifier = Modifier.padding(padding), label = "destination") { page ->
                when (page) {
                    Destination.Reminder -> ReminderScreen(
                        config, status, elapsed,
                        onStart = {
                            if (status == TimerStatus.Idle || status == TimerStatus.Finished) {
                                elapsed = 0L
                                lastCueCycle = -1
                            }
                            status = TimerStatus.Running
                        },
                        onPause = { status = TimerStatus.Paused },
                        onResume = { status = TimerStatus.Running },
                        onStop = { status = TimerStatus.Idle; elapsed = 0L },
                        onReset = { status = TimerStatus.Idle; elapsed = 0L }
                    )
                    Destination.Presets -> PresetsScreen(
                        config,
                        onChange = { config = it },
                        onTestReminder = {
                            if (config.vibration) vibrate(context)
                            if (config.sound) playCue()
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    message = "提醒测试已触发",
                                    withDismissAction = true,
                                    duration = SnackbarDuration.Short
                                )
                            }
                        }
                    )
                    Destination.Settings -> SettingsScreen(dark, onDarkChange = { dark = it })
                }
            }
        }
    }
}

@Composable
private fun ReminderScreen(
    config: TimerConfig,
    status: TimerStatus,
    elapsed: Long,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit,
    onReset: () -> Unit
) {
    val totalMs = config.totalSeconds * 1000L
    val currentIndex = (elapsed / (config.cycleSeconds * 1000L)).toInt()
        .coerceAtMost(config.cycleCount - 1)
    val cycleDuration = config.durationOf(currentIndex)
    val cycleElapsed = (elapsed - currentIndex * config.cycleSeconds * 1000L)
        .coerceIn(0L, cycleDuration * 1000L)
    val progress = if (cycleDuration == 0) 0f else cycleElapsed.toFloat() / (cycleDuration * 1000f)
    val remaining = ((totalMs - elapsed).coerceAtLeast(0L) / 1000L).toInt()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("CHRONOLOOP", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, letterSpacing = 2.sp)
                    Text("循时", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                }
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface) {
                    Text(if (status == TimerStatus.Running) "● 运行中" else statusLabel(status), modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(28.dp)) {
                Column(Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("TOTAL REMAINING", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .6f), letterSpacing = 2.sp)
                    Text(formatTime(remaining), style = MaterialTheme.typography.displayLarge, fontWeight = FontWeight.Light, letterSpacing = 2.sp)
                    Text("第 ${currentIndex + 1} / ${config.cycleCount} 段 · ${config.cycleSeconds} 秒周期", color = MaterialTheme.colorScheme.onSurface.copy(alpha = .65f))
                    LinearProgressIndicator(progress = { (elapsed.toFloat() / totalMs).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("总时长 ${formatTime(config.totalSeconds)}", style = MaterialTheme.typography.labelSmall)
                        Text("已用 ${formatTime((elapsed / 1000).toInt())}", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("循环时间轴", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text("${config.cycleCount} 个周期", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .6f))
            }
        }
        items(
            (currentIndex + 1 until config.cycleCount).toList() +
                listOf(currentIndex) +
                (currentIndex - 1 downTo 0).toList()
        ) { index ->
            val duration = config.durationOf(index)
            val fraction = when {
                index < currentIndex || (elapsed >= totalMs) -> 1f
                index == currentIndex -> progress
                else -> 0f
            }
            val animated by animateFloatAsState(fraction, label = "cycle-progress")
            val isDone = fraction >= 1f
            val isActive = index == currentIndex && status != TimerStatus.Finished && elapsed < totalMs
            val tint = when {
                isDone -> DoneBlue
                isActive -> ActiveLilac
                index == currentIndex + 1 -> UpcomingAmber
                else -> MutedTrack
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${(index + 1).toString().padStart(2, '0')}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .55f))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(if (duration < config.cycleSeconds) "收尾周期 · ${duration}s" else "周期 ${index + 1} · ${duration}s", style = MaterialTheme.typography.labelMedium)
                        Text(when { isDone -> "已完成"; isActive -> "进行中"; index == currentIndex + 1 -> "即将开始"; else -> "等待中" }, style = MaterialTheme.typography.labelSmall, color = tint)
                    }
                    Box(Modifier.fillMaxWidth().height(11.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)) {
                        Box(Modifier.fillMaxWidth(animated.coerceIn(0f, 1f)).fillMaxHeight().clip(CircleShape).background(tint))
                    }
                }
                if (isDone) Icon(Icons.Rounded.Check, contentDescription = "已完成", tint = DoneBlue, modifier = Modifier.size(17.dp))
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(22.dp)) {
                Row(Modifier.fillMaxWidth().padding(18.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("当前周期剩余", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .6f))
                        Text(formatTime(((cycleDuration * 1000L - cycleElapsed).coerceAtLeast(0L) / 1000L).toInt()), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("本段时长", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .6f))
                        Text("${durationLabel(cycleDuration)}", style = MaterialTheme.typography.titleLarge)
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = when (status) {
                        TimerStatus.Running -> onPause
                        TimerStatus.Paused -> onResume
                        else -> onStart
                    },
                    modifier = Modifier.weight(1f).height(54.dp),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Icon(if (status == TimerStatus.Running) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(when (status) { TimerStatus.Running -> "暂停"; TimerStatus.Paused -> "继续"; TimerStatus.Finished -> "重新开始"; else -> "开始计时" })
                }
                OutlinedButton(onClick = onStop, modifier = Modifier.height(54.dp), shape = RoundedCornerShape(18.dp)) {
                    Icon(Icons.Rounded.Stop, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("结束")
                }
            }
            if (status == TimerStatus.Finished) {
                Text("本次计时已完成", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun PresetsScreen(
    config: TimerConfig,
    onChange: (TimerConfig) -> Unit,
    onTestReminder: () -> Unit
) {
    var total by remember(config.totalSeconds) { mutableStateOf(config.totalSeconds.toString()) }
    var cycle by remember(config.cycleSeconds) { mutableStateOf(config.cycleSeconds.toString()) }
    var cue by remember(config.cueSeconds) { mutableStateOf(config.cueSeconds.toString()) }
    Column(Modifier.fillMaxSize().padding(22.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Text("预设", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text("设置总时长、循环周期与提醒窗口。")
        OutlinedTextField(total, { total = it.filter(Char::isDigit) }, label = { Text("总时长（秒）") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(cycle, { cycle = it.filter(Char::isDigit) }, label = { Text("循环周期（秒）") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(cue, { cue = it.filter(Char::isDigit) }, label = { Text("周期结束前提醒（秒）") }, modifier = Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("声音提醒")
            Switch(checked = config.sound, onCheckedChange = { onChange(config.copy(sound = it)) })
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("震动提醒")
            Switch(checked = config.vibration, onCheckedChange = { onChange(config.copy(vibration = it)) })
        }
        Text("提醒会在每个周期结束前指定秒数触发一次。例如 15 秒周期、提前 3 秒提醒，会在本轮第 12 秒提醒。最后的短周期按实际长度计算；若短于或等于提醒秒数，则跳过提醒。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .65f))
        Text("示例：60 秒总时长 ÷ 15 秒周期 = 4 轮；每轮在结束前 3 秒提醒。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .65f))
        OutlinedButton(onClick = onTestReminder, modifier = Modifier.fillMaxWidth()) {
            Text("测试提醒效果（按当前声音 / 震动开关）")
        }
        Button(
            onClick = {
                val t = total.toIntOrNull()?.coerceIn(1, 86400) ?: config.totalSeconds
                val c = cycle.toIntOrNull()?.coerceIn(1, 3600) ?: config.cycleSeconds
                val a = cue.toIntOrNull()?.coerceIn(0, c) ?: config.cueSeconds
                onChange(config.copy(totalSeconds = t, cycleSeconds = c, cueSeconds = a))
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("保存参数") }
    }
}

@Composable
private fun SettingsScreen(dark: Boolean, onDarkChange: (Boolean) -> Unit) {
    Column(Modifier.fillMaxSize().padding(22.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Text("设置", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Card {
            Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f)) {
                    Text("深色主题", fontWeight = FontWeight.SemiBold)
                    Text("切换浅色与深色外观", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .65f))
                }
                Switch(checked = dark, onCheckedChange = onDarkChange)
            }
        }
        Card {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("关于 ChronoLoop", fontWeight = FontWeight.SemiBold)
                Text("循时 · 周期提醒计时器", style = MaterialTheme.typography.bodyMedium)
                Text("版本 0.1.0 · Kotlin + Jetpack Compose", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .65f))
            }
        }
    }
}

private fun statusLabel(status: TimerStatus) = when (status) {
    TimerStatus.Idle -> "待开始"
    TimerStatus.Running -> "运行中"
    TimerStatus.Paused -> "已暂停"
    TimerStatus.Finished -> "已完成"
}

private fun formatTime(seconds: Int): String = "%02d:%02d".format(seconds / 60, seconds % 60)
private fun durationLabel(seconds: Int) = if (seconds < 60) "${seconds} 秒" else formatTime(seconds)

private fun playCue() {
    runCatching {
        val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 75)
        if (tone.startTone(ToneGenerator.TONE_PROP_BEEP, 180)) {
            Handler(Looper.getMainLooper()).postDelayed({ tone.release() }, 300)
        } else {
            tone.release()
        }
    }
}

private fun vibrate(context: Context) {
    runCatching {
        val vibrator = if (android.os.Build.VERSION.SDK_INT >= 31) {
            context.getSystemService(VibratorManager::class.java).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        if (!vibrator.hasVibrator()) return@runCatching
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            vibrator.vibrate(VibrationEffect.createOneShot(180, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(120)
        }
    }
}
