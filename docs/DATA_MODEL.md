# ChronoLoop 领域数据模型（建议实现基线）

本文定义领域层数据结构，不绑定具体 UI 组件或数据库表。所有时间均为相对于战斗轴起点的毫秒值（Long），所有实体使用稳定 ID。

## 1. 模型关系

~~~text
CharacterProfile
  ├── SkillProfile*
  └── BuffProfile*

TeamPreset
  └── TeamMember* -> CharacterProfile

CombatPlan
  ├── TeamMemberSnapshot*
  ├── TimelineTrack*
  │    ├── ActionEvent*
  │    └── BuffInstance*
  ├── OutputWindow*
  └── PlanMarker*

CombatRun (一次运行状态，不一定持久化)
  ├── elapsedMs
  ├── triggeredEventIds
  └── activeBuffStates
~~~

资料模板和战斗轴实例必须分离。编辑轴时可以从角色资料导入技能/Buff 默认值，但写入 CombatPlan 的应是实例快照，避免资料库更新后悄悄改变旧轴。

## 2. Kotlin 领域模型

以下代码是建议的纯 Kotlin 初始模型。首版可以放在独立的 domain/model 包中；数据库注解、JSON 序列化注解和 UI 状态不放进领域模型。

~~~kotlin
@JvmInline
value class EntityId(val value: String)

enum class ActionType {
    ENTRY, BASIC_ATTACK, HEAVY_ATTACK,
    RESONANCE_SKILL, RESONANCE_LIBERATION,
    INTRO_SKILL, OUTRO_SKILL, DODGE, OTHER
}

enum class TrackType { ACTION, BUFF, COOLDOWN, NOTE, OUTPUT_WINDOW }

enum class BuffTargetType { SELF, TEAM, CHARACTER, CUSTOM }

enum class BuffRefreshRule {
    REPLACE_DURATION,       // 刷新时从新触发点重新计时
    EXTEND_DURATION,        // 在原结束时间上延长
    KEEP_EXISTING,          // 已存在时不改变结束时间
    STACK                   // 叠层；层数规则后续补充
}

data class CharacterProfile(
    val id: EntityId,
    val name: String,
    val iconUri: String? = null,
    val element: String? = null,
    val weapon: String? = null,
    val gameVersion: String? = null,
    val sourceNote: String? = null
)

data class SkillProfile(
    val id: EntityId,
    val characterId: EntityId,
    val name: String,
    val actionType: ActionType,
    val defaultDurationMs: Long? = null,
    val cooldownMs: Long? = null,
    val buffProfileIds: List<EntityId> = emptyList(),
    val sourceNote: String? = null
)

data class BuffProfile(
    val id: EntityId,
    val name: String,
    val iconUri: String? = null,
    val colorArgb: Long? = null,
    val defaultDurationMs: Long,
    val targetType: BuffTargetType = BuffTargetType.TEAM,
    val refreshRule: BuffRefreshRule = BuffRefreshRule.REPLACE_DURATION,
    val maxStacks: Int = 1,
    val gameVersion: String? = null,
    val sourceNote: String? = null
)

data class TeamMember(
    val characterId: EntityId,
    val slot: Int
)

data class TeamPreset(
    val id: EntityId,
    val name: String,
    val members: List<TeamMember>
)

data class CombatPlan(
    val id: EntityId,
    val name: String,
    val durationMs: Long,
    val teamPresetId: EntityId? = null,
    val members: List<PlanMemberSnapshot> = emptyList(),
    val tracks: List<TimelineTrack> = emptyList(),
    val outputWindows: List<OutputWindow> = emptyList(),
    val markers: List<PlanMarker> = emptyList(),
    val notes: String? = null,
    val schemaVersion: Int = 1,
    val gameVersion: String? = null
)

data class PlanMemberSnapshot(
    val characterId: EntityId,
    val characterName: String,
    val iconUri: String? = null,
    val slot: Int
)

data class TimelineTrack(
    val id: EntityId,
    val ownerCharacterId: EntityId? = null,
    val type: TrackType,
    val name: String,
    val order: Int,
    val isVisible: Boolean = true,
    val isCollapsed: Boolean = false
)

data class ActionEvent(
    val id: EntityId,
    val trackId: EntityId,
    val characterId: EntityId,
    val skillProfileId: EntityId? = null,
    val name: String,
    val actionType: ActionType,
    val startMs: Long,
    val durationMs: Long = 0L, // 0 means a point event
    val reminderEnabled: Boolean = true,
    val note: String? = null
)

data class BuffInstance(
    val id: EntityId,
    val trackId: EntityId,
    val buffProfileId: EntityId? = null,
    val sourceCharacterId: EntityId,
    val targetType: BuffTargetType,
    val targetCharacterIds: List<EntityId> = emptyList(),
    val name: String,
    val startMs: Long,
    val durationMs: Long,
    val refreshRule: BuffRefreshRule = BuffRefreshRule.REPLACE_DURATION,
    val stacks: Int = 1,
    val triggeredByActionId: EntityId? = null,
    val reminderBeforeEndMs: Long = 0L,
    val note: String? = null
) {
    val endMs: Long get() = startMs + durationMs
}

data class OutputWindow(
    val id: EntityId,
    val name: String,
    val startMs: Long,
    val endMs: Long,
    val targetCharacterId: EntityId? = null
)

data class PlanMarker(
    val id: EntityId,
    val name: String,
    val timeMs: Long,
    val note: String? = null
)

data class CombatRunState(
    val planId: EntityId,
    val status: RunStatus,
    val elapsedMs: Long,
    val triggeredEventIds: Set<EntityId> = emptySet()
)

enum class RunStatus { IDLE, RUNNING, PAUSED, FINISHED }
~~~

## 3. 关键约束与计算

### 时间约束
- durationMs >= 0；Buff 的 durationMs > 0。
- startMs >= 0。
- OutputWindow.endMs > startMs。
- 事件可以位于计划时长边界；超出计划范围时由编辑器提示，是否允许保留由产品决定。
- 时间轴 UI 的像素位置由 startMs 和统一缩放比例计算，不能为每条轨道单独计算时间比例。

### Buff 区间
统一采用半开区间 [startMs, endMs)，这样一个 Buff 在 10s 结束、另一个在 10s 开始时不会被误判为重叠。

两个区间的重叠时长：
~~~kotlin
fun overlapMs(aStart: Long, aEnd: Long, bStart: Long, bEnd: Long): Long =
    (minOf(aEnd, bEnd) - maxOf(aStart, bStart)).coerceAtLeast(0L)
~~~

单 Buff 覆盖率：
~~~kotlin
fun coverageRatio(
    buffStartMs: Long,
    buffEndMs: Long,
    windowStartMs: Long,
    windowEndMs: Long
): Double {
    val windowDuration = windowEndMs - windowStartMs
    require(windowDuration > 0)
    return overlapMs(buffStartMs, buffEndMs, windowStartMs, windowEndMs)
        .toDouble() / windowDuration
}
~~~

多个 Buff 的共同覆盖率需要先求所有区间的交集，不能把每个 Buff 覆盖率相加。若 Buff 有刷新或叠层，应先根据 refreshRule 计算实际生效区间，再进行覆盖率统计。

### 时间轴坐标
- x = contentOriginPx + timeMs * pixelsPerMs
- 时间刻度、动作片段、Buff 片段、输出窗口和播放头必须使用同一个 pixelsPerMs。
- 左侧轨道标题区单独固定；右侧时间内容横向滚动。
- 左右两部分纵向滚动必须共享同一 scroll state，确保行对齐。

## 4. 持久化建议

- Room：角色资料、技能、Buff 模板、队伍、战斗轴、轨道、动作、Buff 实例和输出窗口。
- DataStore：主题、默认提醒方式、时间轴缩放偏好等轻量设置。
- JSON 导入导出：使用独立 DTO，带 schemaVersion；不要直接把 Room Entity 当作长期公开格式。
- 关系型数据中的 List 字段（例如 targetCharacterIds）落库时可用关联表或 TypeConverter；建议对核心关系使用关联表，便于查询。
- 删除角色模板时，已有战斗轴中的 PlanMemberSnapshot 和实例快照不应丢失。

## 5. 首版最小实现顺序

1. 实现 EntityId、CombatPlan、PlanMemberSnapshot、TimelineTrack、ActionEvent。
2. 用假数据绘制统一时间尺、角色固定标题列、动作轨道和播放头；先完成只读预览。
3. 增加 BuffProfile、BuffInstance 和 Buff 时间片段。
4. 实现当前时间计算、事件触发去重和 Buff 剩余时间卡片。
5. 加入 Room/DataStore 持久化。
6. 最后实现拖拽、缩放、吸附、覆盖率和 JSON 分享。

## 6. 尚待产品确认的规则

- 游戏中不同 Buff 的真实刷新、叠层、快照和动态数值规则，需要逐个角色/技能核实；数据模型保留扩展字段，但首版不要假装已完整支持。
- Buff 是按角色、全队还是指定目标生效，需由每个 Buff 模板定义。
- 动作持续时间是用户估算值，不等同于游戏帧数据；允许用户手动校准。
