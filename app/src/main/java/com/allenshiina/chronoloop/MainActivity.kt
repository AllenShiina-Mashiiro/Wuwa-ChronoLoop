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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Edit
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

private val Ink = Color(0xFF000000)
private val NightSurface = Color(0xFF171717)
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
    Reminder("提醒"), Timeline("轴编辑"), Presets("预设"), Settings("设置")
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
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Surface(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0xFF292929),
                        tonalElevation = 8.dp,
                        shadowElevation = 8.dp
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 15.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(ActiveLilac))
                            Text(data.visuals.message, color = Color.White, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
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
                                        Destination.Timeline -> Icons.Rounded.Edit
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
                    Destination.Timeline -> CombatTimelineScreen()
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
    val isRunning = status == TimerStatus.Running

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 22.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("CHRONOLOOP", style = MaterialTheme.typography.labelSmall, color = ActiveLilac, letterSpacing = 2.sp)
                    Text("计时", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Medium)
                }
                Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surface) {
                    Text(
                        statusLabel(status),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isRunning) ActiveLilac else MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("剩余时间", style = MaterialTheme.typography.labelMedium, color = Color.Gray)
                Text(
                    formatTime(remaining),
                    style = MaterialTheme.typography.displayLarge,
                    fontWeight = FontWeight.Light,
                    letterSpacing = 2.sp,
                    color = Color.White
                )
                Text("总时长 " + formatTime(config.totalSeconds), style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                LinearProgressIndicator(
                    progress = { (elapsed.toFloat() / totalMs).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(0.82f).height(3.dp).clip(CircleShape),
                    color = ActiveLilac,
                    trackColor = Color(0xFF353535)
                )
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(22.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(13.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("周期进度", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            (currentIndex + 1).toString() + " / " + config.cycleCount,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.Gray
                        )
                    }
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        items(count = config.cycleCount) { index ->
                            val segmentColor = when {
                                index < currentIndex -> DoneBlue
                                index == currentIndex -> ActiveLilac
                                else -> Color(0xFF454545)
                            }
                            Box(
                                modifier = Modifier.width(19.dp).height(8.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF383838))
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxWidth(
                                        when {
                                            index < currentIndex -> 1f
                                            index == currentIndex -> progress.coerceIn(0f, 1f)
                                            else -> 0f
                                        }
                                    ).fillMaxHeight()
                                        .clip(CircleShape)
                                        .background(segmentColor)
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("当前周期", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                            Text("第 " + (currentIndex + 1) + " 周期", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("本段剩余", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                            Text(
                                formatTime(((cycleDuration * 1000L - cycleElapsed).coerceAtLeast(0L) / 1000L).toInt()),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = ActiveLilac
                            )
                        }
                    }
                    Text(
                        durationLabel(cycleDuration) + " 周期 · 提前 " + config.cueSeconds + " 秒提醒",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("计时设置", style = MaterialTheme.typography.titleSmall, color = Color.Gray)
                Text(
                    config.cycleCount.toString() + " 个周期 · 每段 " + config.cycleSeconds + " 秒",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.Gray
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                onClick = when (status) {
                    TimerStatus.Running -> onPause
                    TimerStatus.Paused -> onResume
                    else -> onStart
                },
                modifier = Modifier.weight(1f).height(56.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFE5E5E5),
                    contentColor = Color(0xFF111111)
                )
            ) {
                Icon(if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    when (status) {
                        TimerStatus.Running -> "暂停"
                        TimerStatus.Paused -> "继续"
                        TimerStatus.Finished -> "重新开始"
                        else -> "开始"
                    },
                    fontWeight = FontWeight.SemiBold
                )
            }
            OutlinedButton(
                onClick = onStop,
                modifier = Modifier.width(112.dp).height(56.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
            ) {
                Icon(Icons.Rounded.Stop, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("结束")
            }
        }
        if (status == TimerStatus.Finished) {
            Text(
                "本次计时已完成",
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                textAlign = TextAlign.Center,
                color = ActiveLilac,
                fontWeight = FontWeight.SemiBold
            )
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
        // Use the alarm stream and a two-part cue so the reminder is easier to notice.
        val tone = ToneGenerator(AudioManager.STREAM_ALARM, 90)
        if (!tone.startTone(ToneGenerator.TONE_PROP_BEEP, 420)) {
            tone.release()
            return@runCatching
        }
        Handler(Looper.getMainLooper()).postDelayed({
            runCatching { tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 420) }
        }, 520)
        Handler(Looper.getMainLooper()).postDelayed({ runCatching { tone.release() } }, 1050)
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
            // Three distinct pulses make the cue more noticeable without continuous vibration.
            vibrator.vibrate(
                VibrationEffect.createWaveform(
                    longArrayOf(0, 180, 100, 180, 100, 260),
                    intArrayOf(0, 190, 0, 220, 0, 255),
                    -1
                )
            )
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(longArrayOf(0, 180, 100, 180, 100, 260), -1)
        }
    }
}
