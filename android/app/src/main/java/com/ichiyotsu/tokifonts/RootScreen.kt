package com.ichiyotsu.tokifonts

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay

/**
 * Root 页（2026-12-08 设计图重做 + 精修轮）：
 * 内容卡按设置页的分段拼接语言连成一组（大外圆角、段间 4dp 缝）：
 * 我的设备 → 自动匹配合适的构建 → Root 状态卡（三态：未获得 / 成功 /
 * 失败，成功失败为上深下浅的竖向渐变）→ 机型列表入口 → 社区工具入口；
 * 组外是 feed 状态行与字体模块（root 后动作）。
 *
 * 设备卡与匹配卡可折叠（标题行右端 chevron，prefs 持久化，只藏卡身、
 * 不动任何状态）；状态卡的启动钮是标题行右侧的圆角矩形，载荷条点按
 * 进固件选择（三级下钻）选载荷。首次进入 Root 页先过打字确认的风险
 * 弹窗（见 [RootRiskGateDialog]，挂在 TokiApp 的 tab 1 上）。
 *
 * 逻辑与数据接线全部沿用既有实现（设备检测 / matchChoice / 载荷守卫 /
 * Shizuku / EmbeddedRoot 执行链 / KernelSU 3.2.5 / 校验 / 日志导出 / feed），
 * 机型/地区/固件身份走共享机型库 [ModelDb]（内置 + 联网更新）。
 *
 * 红线（与研究报告一致）：运行时内存 root、不熔 Knox、不刷 BL；
 * 匹配 fail-closed，未知机型/构建/内核一律拒绝，绝不猜测尝试；
 * 98260 一次开机只跑一次，失败只给「重启手机后重试」。
 */

/** 读 Samsung 的 One UI 版本（ro.build.version.oneui，整数编码 90000 = One UI 9、85000 = 8.5）；读不到返回 null。 */
private fun readOneUiVersion(): String? {
    val raw = runCatching {
        val cls = Class.forName("android.os.SystemProperties")
        cls.getMethod("get", String::class.java).invoke(null, "ro.build.version.oneui") as? String
    }.getOrNull()?.trim().orEmpty()
    val value = raw.toIntOrNull() ?: return null
    if (value <= 0) return null
    val major = value / 10000
    val minor = (value % 10000) / 1000
    return if (minor > 0) "One UI $major.$minor" else "One UI $major"
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(start = 4.dp, top = 8.dp),
    )
}

// ============================ 设计图卡片系统 ============================

/**
 * 设计图卡片配色：深色下用图里的深紫灰卡面，浅色下回落主题容器色。
 * 成功/失败态带竖向渐变（[brush]）：顶部深绿/深红，向下渐到深底色；
 * 渐变态在浅色下也保持深卡面与白字（照设计图的状态卡处理）。
 */
private data class RootCardPalette(
    val container: Color,
    val content: Color,
    val subContent: Color,
    val circle: Color,
    val circleContent: Color,
    val payloadBar: Color,
    val brush: Brush? = null,
)

@Composable
private fun rootCardPalette(success: Boolean = false, failed: Boolean = false): RootCardPalette {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() < 0.5f
    val neutral = if (dark) {
        RootCardPalette(
            container = Color(0xFF292129), content = Color.White,
            subContent = Color(0xFFBDB2BE), circle = Color(0xFF5B545E),
            circleContent = Color.White, payloadBar = Color(0xFF59535C),
        )
    } else {
        RootCardPalette(
            container = scheme.surfaceContainer, content = scheme.onSurface,
            subContent = scheme.onSurfaceVariant, circle = scheme.surfaceContainerHighest,
            circleContent = scheme.onSurface, payloadBar = scheme.surfaceContainerHighest,
        )
    }
    return when {
        success -> neutral.copy(
            container = Color(0xFF0B3D24), content = Color.White,
            subContent = Color(0xFFBFE3CF), circle = Color(0xFF5B545E),
            circleContent = Color.White, payloadBar = Color(0xFF59535C),
            brush = Brush.verticalGradient(listOf(Color(0xFF0B3D24), Color(0xFF292129))),
        )
        failed -> neutral.copy(
            container = Color(0xFF4A1016), content = Color.White,
            subContent = Color(0xFFF0C4C9), circle = Color(0xFF5B545E),
            circleContent = Color.White, payloadBar = Color(0xFF59535C),
            brush = Brush.verticalGradient(listOf(Color(0xFF4A1016), Color(0xFF292129))),
        )
        else -> neutral
    }
}

/**
 * 分段拼接卡（设置页语言）：组内大外圆角、段间小圆角相接，
 * 调用方把整组放进 spacedBy(4.dp) 的 Column 里。
 */
@Composable
private fun RootSegmentCard(
    segment: SettingsSegment,
    palette: RootCardPalette,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val shape = settingsSegmentShape(segment)
    var modifier = Modifier.fillMaxWidth().clip(shape)
    modifier = if (palette.brush != null) {
        modifier.background(palette.brush)
    } else {
        modifier.background(palette.container)
    }
    if (onClick != null) modifier = modifier.clickable(onClick = onClick)
    Box(modifier.padding(20.dp)) { content() }
}

/** 卡片右上的灰圆按钮（设计图签名元素）：功能键，不是装饰。 */
@Composable
private fun CircleAction(
    icon: String,
    palette: RootCardPalette,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(if (enabled) palette.circle else palette.circle.copy(alpha = 0.45f))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Symbol(icon, size = 20.dp, tint = palette.circleContent)
    }
}

/** 折叠/展开的小 chevron（设备卡与匹配卡标题行右端；点按只切卡身显隐）。 */
@Composable
private fun CollapseChevron(collapsed: Boolean, palette: RootCardPalette, onToggle: () -> Unit) {
    Box(
        Modifier
            .size(36.dp)
            .clip(CircleShape)
            .clickable(onClick = onToggle),
        contentAlignment = Alignment.Center,
    ) {
        Symbol(if (collapsed) "expand_more" else "expand_less", size = 22.dp, tint = palette.subContent)
    }
}

/** 眉题 + 大标题（卡片头）。 */
@Composable
private fun CardHeadline(eyebrow: String, title: String, palette: RootCardPalette) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(eyebrow, style = MaterialTheme.typography.labelLarge, color = palette.content)
        Text(title, style = MaterialTheme.typography.headlineSmall, color = palette.content)
    }
}

/** Root 卡里的三列状态格：列名粗体、下方小字是状态值；整列可点（带动作时）。 */
@Composable
private fun StatusColumn(
    header: String,
    value: String,
    palette: RootCardPalette,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    Column(
        modifier.then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(header, style = MaterialTheme.typography.titleMedium, color = palette.content)
        Text(value, style = MaterialTheme.typography.bodySmall, color = palette.subContent)
    }
}

/** 引擎在匹配卡里的短名（设计图口径：98260 · POSIX / 43499 · GhostLock / 43284 · DirtyFrag）。 */
private fun RootEngine.shortDisplay(): String = when (this) {
    RootEngine.E98260 -> "98260 · POSIX"
    RootEngine.E43499 -> "43499 · GhostLock"
    RootEngine.E43284 -> "43284 · DirtyFrag"
}

/** 引擎行右侧的状态词（设计图口径）。 */
private fun SupportLevel.matchStatusLabel(): String = when (this) {
    SupportLevel.TESTED -> "已实测"
    SupportLevel.COMMUNITY -> "社区实测"
    SupportLevel.ARCHIVE -> "待验证版本"
    SupportLevel.NONE -> "暂无公开数据"
}

private fun AutoStatus.matchStatusLabel(): String = when (this) {
    AutoStatus.EXECUTABLE -> "可执行"
    AutoStatus.ARCHIVE -> "待验证版本"
    AutoStatus.UNSUPPORTED -> "暂无公开数据"
}

/** 完整构建号 → 短格式展示：「OneUI {版本} {末 4 位短号}」，如 S9280ZHD6DZE2 →「OneUI 8 DZE2」。 */
fun shortBuildLabel(build: String, oneUiVersion: String): String =
    "OneUI $oneUiVersion ${build.takeLast(4)}"

// ============================ 首次风险确认弹窗 ============================

/** 风险确认正文（与弹窗输入框的核对文本逐字一致，改一处必须两处同改）。 */
const val ROOT_RISK_STATEMENT = "我已确认了解Root可能导致设备出现问题的风险，并自行承担。"

/**
 * 首次进入 Root 页的风险确认（prefs 持久化，确认后不再弹）：
 * 小标题 + 正文声明 + 打字核对（输入必须与正文逐字相同）+ 继续键
 * 5 秒倒计时，两道条件都满足才能继续；取消直接退回字体库 tab，
 * Root 页在确认前不可用。与页内「验证载荷风险」列的确认是两回事，
 * 互不合并。
 */
@Composable
fun RootRiskGateDialog(vm: FontsViewModel) {
    var input by remember { mutableStateOf("") }
    var secondsLeft by remember { mutableIntStateOf(5) }
    LaunchedEffect(Unit) {
        while (secondsLeft > 0) {
            delay(1000)
            secondsLeft--
        }
    }
    AlertDialog(
        onDismissRequest = { /* 不可点外/返回关闭：只能取消或确认 */ },
        modifier = Modifier.tokiDialogWidth(),
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
        ),
        title = {
            Text(
                "当前 Root 功能为 AI 移植，未经任何测试，无法保证可用性和故障效率，如要使用，请确认以下信息：",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(ROOT_RISK_STATEMENT, style = MaterialTheme.typography.bodyLarge)
                TextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = {
                        Text(
                            "如需继续请阅读以上文本并输入上面这段文字。",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { vm.acceptRootRisk() },
                enabled = secondsLeft <= 0 && input == ROOT_RISK_STATEMENT,
            ) {
                Text(if (secondsLeft > 0) "继续（$secondsLeft）" else "继续")
            }
        },
        dismissButton = {
            TextButton(onClick = { vm.tab = 0 }) { Text("取消") }
        },
    )
}

// ============================ Root 主页 ============================

@Composable
fun RootScreen(vm: FontsViewModel, padding: PaddingValues) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        if (vm.sysFontDevice == null) vm.checkSystemFontDevice()
        vm.checkWizardApps()
        if (vm.sysFontRoot == null) vm.checkRoot()
    }
    val device = vm.sysFontDevice
    val autoMatch = remember(device, vm.sysFontToolRecommendation) {
        device?.let { RootSupport.autoMatchDevice(it, vm.sysFontToolRecommendation) }
    }
    var showTokiFontsIntro by remember { mutableStateOf(false) }

    fun openShizuku() {
        if (!launchApp(context, WizardApps.SHIZUKU_PACKAGE)) {
            InstallerTools.firstOrNull { it.id == "shizuku" }?.let { tool ->
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(tool.downloadUrl)))
            }
        }
    }

    fun openKernelSu() {
        if (!launchApp(context, WizardApps.KERNELSU_MANAGER_PACKAGE)) {
            InstallerTools.firstOrNull { it.id == "kernelsu" }?.let { tool ->
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(tool.downloadUrl)))
            }
        }
    }

    Column(
        Modifier.fillMaxSize().contentEdgeFade().verticalScroll(rememberScrollState()).padding(padding.asPagePadding()),
        verticalArrangement = Arrangement.spacedBy(TokiSpacing.lg),
    ) {
        // ---------- 拼接卡组（设置页分段语言，段间 4dp 缝） ----------
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            // 卡 1 · 我的设备（可折叠，无右上按钮）
            val devicePalette = rootCardPalette()
            RootSegmentCard(SettingsSegment.First, devicePalette) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                        Box(Modifier.weight(1f)) {
                            CardHeadline(
                                "我的设备",
                                device?.let { RootSupport.marketingName(it.model) } ?: "正在读取…",
                                devicePalette,
                            )
                        }
                        CollapseChevron(vm.rootDeviceCollapsed, devicePalette) { vm.toggleRootDeviceCollapsed() }
                    }
                    if (!vm.rootDeviceCollapsed && device != null) {
                        Row(Modifier.fillMaxWidth()) {
                            Column(
                                Modifier.weight(1.25f),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                DeviceSpec("机型", device.model, devicePalette)
                                DeviceSpec("固件", device.firmwareIncremental.ifBlank { device.firmwareDisplay.ifBlank { "读不到" } }, devicePalette)
                                DeviceSpec(
                                    "内核",
                                    device.kernelVersion.substringBefore("-").ifBlank { "读不到" },
                                    devicePalette,
                                )
                                DeviceSpec(
                                    "构建",
                                    RootSupport.kernelBuildNumber(device.kernelVersion) ?: "读不到",
                                    devicePalette,
                                )
                            }
                            Column(
                                Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                DeviceSpec(
                                    "OneUI",
                                    readOneUiVersion()?.removePrefix("One UI ") ?: "读不到",
                                    devicePalette,
                                )
                                DeviceSpec(
                                    "Android",
                                    "${Build.VERSION.RELEASE} API ${Build.VERSION.SDK_INT}",
                                    devicePalette,
                                )
                            }
                        }
                    }
                }
            }

            // 卡 2 · 自动匹配合适的构建（可折叠；匹配完成后无刷新钮）
            val matchPalette = rootCardPalette()
            var matched by remember { mutableStateOf(false) }
            RootSegmentCard(SettingsSegment.Middle, matchPalette) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val best = autoMatch?.engine
                    val matchTitle = when {
                        !matched -> "点击右侧按钮开始匹配"
                        autoMatch == null -> "等待设备信息…"
                        else -> best?.shortDisplay() ?: "暂无匹配"
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                        Box(Modifier.weight(1f)) {
                            CardHeadline("自动匹配合适的构建", matchTitle, matchPalette)
                        }
                        CollapseChevron(vm.rootMatchCollapsed, matchPalette) { vm.toggleRootMatchCollapsed() }
                        if (!matched) {
                            CircleAction("search", matchPalette) { matched = true }
                        }
                    }
                    if (matched && autoMatch != null && !vm.rootMatchCollapsed) {
                        // 三引擎逐行列状态：状态词统一右对齐成一列（最佳引擎也在列内）。
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            RootEngine.entries.forEach { engine ->
                                val isBest = engine == best
                                val status = if (isBest) {
                                    autoMatch.status.matchStatusLabel()
                                } else {
                                    device?.let {
                                        RootSupport.matchChoice(engine, it.model, it.firmwareIncremental)
                                    }?.level?.matchStatusLabel() ?: "暂无公开数据"
                                }
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        engine.shortDisplay(),
                                        style = if (isBest) {
                                            MaterialTheme.typography.titleMedium
                                        } else {
                                            MaterialTheme.typography.titleSmall
                                        },
                                        fontWeight = if (isBest) FontWeight.Bold else FontWeight.Normal,
                                        color = matchPalette.content,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        status,
                                        style = if (isBest) {
                                            MaterialTheme.typography.titleSmall
                                        } else {
                                            MaterialTheme.typography.bodySmall
                                        },
                                        color = if (isBest) matchPalette.content else matchPalette.subContent,
                                    )
                                }
                            }
                        }
                        Text(
                            autoMatch.reason,
                            style = MaterialTheme.typography.bodySmall,
                            color = matchPalette.subContent,
                        )
                    }
                }
            }

            // 卡 3 · Root 状态
            RootStatusCard(
                vm = vm,
                autoMatch = autoMatch,
                onOpenShizuku = { openShizuku() },
                onOpenKernelSu = { openKernelSu() },
            )

            // 卡 4 · 机型列表入口
            RootEntryCard("查看支持的机型列表", "Galaxy Device", SettingsSegment.Middle) {
                vm.installPage = "support"
            }

            // 卡 5 · 社区工具入口（点按先弹介绍确认，不直达）
            RootEntryCard("使用其他的成熟社区工具获取权限", "TokiFonts", SettingsSegment.Last) {
                showTokiFontsIntro = true
            }
        }

        // feed 状态行（沿用既有设备列表更新接线）
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                vm.feedStatus,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f).padding(start = 4.dp),
            )
            TextButton(onClick = { vm.refreshFeed() }, enabled = !vm.feedUpdating) {
                Text(if (vm.feedUpdating) "更新中…" else "更新设备列表")
            }
        }

        // ---------- 字体模块（root 后动作） ----------
        SectionTitle("字体模块（取得 root 后）")
        FontModuleSection(vm)
        Spacer(Modifier.height(24.dp))
    }

    if (showTokiFontsIntro) {
        AlertDialog(
            onDismissRequest = { showTokiFontsIntro = false },
            modifier = Modifier.tokiDialogWidth(),
            properties = TokiDialogProperties,
            title = { Text("TokiFonts（标准版）") },
            text = {
                Text(
                    "TokiFonts 是本系列的标准版应用：字体库浏览与下载、字体安装方案、" +
                        "机型支持查询都在那边完成，不带 Root 执行功能；它和 Pro 版共用" +
                        "同一份机型/固件数据库。是否前往 GitHub 下载 TokiFonts？",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showTokiFontsIntro = false
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/ichiyotsu/Tokifonts/releases")),
                    )
                }) { Text("下载") }
            },
            dismissButton = {
                TextButton(onClick = { showTokiFontsIntro = false }) { Text("取消") }
            },
        )
    }
}

/** 设备卡的规格对：小标签在上、粗体值在下（左右两列同一格式）。 */
@Composable
private fun DeviceSpec(label: String, value: String, palette: RootCardPalette) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = palette.subContent)
        Text(
            value,
            style = MaterialTheme.typography.titleSmall,
            color = palette.content,
            fontFamily = FontFamily.Monospace,
        )
    }
}

/** 入口卡（卡 4 / 卡 5）：眉题 + 大字，整卡可点，无圆按钮（按设计图）。 */
@Composable
private fun RootEntryCard(
    eyebrow: String,
    bigText: String,
    segment: SettingsSegment,
    onClick: () -> Unit,
) {
    val palette = rootCardPalette()
    RootSegmentCard(segment, palette, onClick = onClick) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(eyebrow, style = MaterialTheme.typography.labelLarge, color = palette.content)
            Text(bigText, style = MaterialTheme.typography.headlineSmall, color = palette.content)
        }
    }
}

/**
 * 卡 3 · Root 状态卡（三态，拼接组中段）：
 * - 未获得（中性卡面）：Shizuku / 验证载荷风险（确认状态）/ 设备检查（预检结果）；
 * - 已运行过（成功深绿渐变 / 失败深红渐变）：Shizuku / KernelSU / 设备检查；
 * 标题行右侧是圆角矩形启动钮（IDLE = 运行预检，READY = 开始 Root，
 * 运行中禁用，FAILED 按一次开机一次规则禁用，SUCCEEDED 显示已完成）；
 * 卡底载荷条点按进固件选择页选载荷，条内恒显完整构建号。
 */
@Composable
private fun RootStatusCard(
    vm: FontsViewModel,
    autoMatch: AutoMatch?,
    onOpenShizuku: () -> Unit,
    onOpenKernelSu: () -> Unit,
) {
    val context = LocalContext.current
    val device = vm.sysFontDevice
    val state = vm.embeddedRootState
    val hasRoot = vm.sysFontRoot == true
    val runAttempted = state == EmbeddedRootState.LOADING || state == EmbeddedRootState.RUNNING ||
        state == EmbeddedRootState.VERIFYING || state == EmbeddedRootState.SUCCEEDED ||
        state == EmbeddedRootState.FAILED
    val success = state == EmbeddedRootState.SUCCEEDED || hasRoot
    val failed = state == EmbeddedRootState.FAILED
    val palette = rootCardPalette(success = success, failed = failed)

    val eyebrow = when {
        state == EmbeddedRootState.SUCCEEDED -> "Succeeded"
        failed -> "Failed"
        else -> "Root"
    }
    val title = when {
        success -> "已取得 Root 权限"
        failed -> "未取得 Root 权限"
        else -> "未获得权限"
    }

    val needsConfirm = device?.support == DeviceSupport.CALIBRATED ||
        device?.support == DeviceSupport.PORTED ||
        device?.support == DeviceSupport.CANDIDATE
    val shizukuValue = when {
        vm.sysFontShizukuInstalled != true -> "未安装"
        vm.sysFontShizukuRunning == true -> "运行中 · 打开"
        vm.sysFontShizukuRunning == false -> "未运行"
        else -> "状态未知"
    }
    val deviceCheckValue = when {
        state == EmbeddedRootState.CHECKING -> "检查中"
        vm.embeddedRootChecks.isEmpty() -> "未确认"
        vm.embeddedRootChecks.allPassed() -> "正常运行"
        else -> "未通过"
    }

    val (startLabel, startEnabled) = when (state) {
        EmbeddedRootState.IDLE -> "运行预检" to (autoMatch?.status != AutoStatus.UNSUPPORTED)
        EmbeddedRootState.CHECKING -> "检查中" to false
        EmbeddedRootState.READY -> "开始 Root" to true
        EmbeddedRootState.LOADING -> "加载中" to false
        EmbeddedRootState.RUNNING -> "运行中" to false
        EmbeddedRootState.VERIFYING -> "校验中" to false
        EmbeddedRootState.SUCCEEDED -> "已完成" to false
        EmbeddedRootState.FAILED -> "已失败" to false
    }

    RootSegmentCard(SettingsSegment.Middle, palette) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { CardHeadline(eyebrow, title, palette) }
                Box(
                    Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (startEnabled) Color.Black else Color.Black.copy(alpha = 0.45f))
                        .clickable(enabled = startEnabled) {
                            when (state) {
                                EmbeddedRootState.IDLE -> vm.runEmbeddedRootPrecheck()
                                EmbeddedRootState.READY -> vm.runEmbeddedRoot()
                                else -> {}
                            }
                        }
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        startLabel,
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                    )
                }
            }
            Row(Modifier.fillMaxWidth()) {
                StatusColumn("Shizuku", shizukuValue, palette, Modifier.weight(1f)) { onOpenShizuku() }
                if (!runAttempted && !hasRoot) {
                    StatusColumn(
                        "验证载荷风险",
                        when {
                            !needsConfirm -> "无需确认"
                            vm.sysFontCalibratedConfirmed -> "已确认"
                            else -> "未确认"
                        },
                        palette,
                        Modifier.weight(1f),
                        onClick = if (needsConfirm) {
                            { vm.sysFontCalibratedConfirmed = !vm.sysFontCalibratedConfirmed }
                        } else {
                            null
                        },
                    )
                } else {
                    StatusColumn("KernelSU", "v.3.2.5 · 打开", palette, Modifier.weight(1f)) { onOpenKernelSu() }
                }
                StatusColumn("设备检查", deviceCheckValue, palette, Modifier.weight(1f))
            }
            if (needsConfirm && !vm.sysFontCalibratedConfirmed && !runAttempted && !hasRoot) {
                Text(
                    "该固件是已定标 / 移植行，未经真机实测。点「验证载荷风险」列确认风险后继续。",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.subContent,
                )
            }
            when (state) {
                EmbeddedRootState.CHECKING, EmbeddedRootState.LOADING,
                EmbeddedRootState.RUNNING, EmbeddedRootState.VERIFYING -> {
                    LinearProgressIndicator(Modifier.fillMaxWidth(), color = palette.content)
                    Text(
                        when (state) {
                            EmbeddedRootState.CHECKING -> "预检中…"
                            EmbeddedRootState.LOADING -> "正在 staging 载荷…"
                            EmbeddedRootState.RUNNING -> "正在运行 libtimer（最长 180 秒，跑起来后没有暂停）…"
                            else -> "正在校验（su uid=0 + kernelsu 模块）…"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.content,
                    )
                }
                EmbeddedRootState.READY -> Text(
                    "预检通过。一次开机只能跑一次，失败必须重启再试；驱动锁定 3.2.5（3.3.0 在 6.1.162 上会让 system_server 崩溃循环）。",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.subContent,
                )
                EmbeddedRootState.FAILED -> {
                    vm.embeddedRootFailureReason?.let {
                        Text(it, style = MaterialTheme.typography.bodyMedium, color = palette.content)
                    }
                    Text(
                        "98260 一次开机只能尝试一次：失败后请重启手机再重试，本页不提供立即重试。",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.subContent,
                    )
                }
                EmbeddedRootState.SUCCEEDED -> Text(
                    "已取得 root 并通过校验：su 返回 uid=0、kernelsu 模块已加载。可以到下方装字体模块。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.content,
                )
                EmbeddedRootState.IDLE -> {}
            }
            if (vm.embeddedRootChecks.isNotEmpty() && state != EmbeddedRootState.SUCCEEDED) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    vm.embeddedRootChecks.forEach { check ->
                        Row(Modifier.fillMaxWidth()) {
                            Symbol(
                                if (check.passed) "check_circle" else "cancel",
                                size = 18.dp,
                                tint = if (check.passed) Color(0xFF8FD694) else Color(0xFFFFB59D),
                            )
                            Column(Modifier.padding(start = 10.dp)) {
                                Text(check.label, style = MaterialTheme.typography.bodyMedium, color = palette.content)
                                if (check.reason.isNotBlank()) {
                                    Text(
                                        check.reason,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.subContent,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            // 载荷条（恒在卡底）：点按进固件选择页选载荷；条内是完整构建号（载荷身份）。
            val payloadBuild = vm.payloadChoice?.second
                ?: vm.sysFontToolRecommendation?.rms24Entry?.firmwareBuild?.takeIf { it.isNotBlank() }
                ?: device?.firmwareIncremental?.takeIf { it.isNotBlank() }
                ?: "暂无可选载荷"
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.payloadBar)
                    .clickable { vm.installPage = "picker" }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        payloadBuild,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontFamily = FontFamily.Monospace,
                    )
                    Text("选择的载荷", style = MaterialTheme.typography.bodySmall, color = Color(0xFFD8D2D9))
                }
                Symbol("chevron_right", size = 20.dp, tint = Color(0xFFD8D2D9))
            }
            if (vm.embeddedRootLog.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("运行日志", style = MaterialTheme.typography.titleSmall, color = palette.content)
                    Text(
                        vm.embeddedRootLog.joinToString("\n"),
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = palette.subContent,
                    )
                    TextButton(onClick = {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, vm.embeddedRootLog.joinToString("\n"))
                        }
                        context.startActivity(Intent.createChooser(send, "导出运行日志"))
                    }) { Text("导出日志", color = palette.content) }
                }
            }
        }
    }
}

/**
 * 换字体模块区：原向导第 4 步的能力原样保留为 Root 后的动作
 * （脚本开关 → 下载 → 生成 → 安装 → 回滚），不单独建页。
 * 本节只有标题 + 功能本身，不带介绍文字；未取得 root 时不渲染内容。
 */
@Composable
private fun FontModuleSection(vm: FontsViewModel) {
    if (vm.sysFontRoot != true) return
    val scripts = SystemFontScript.entries
    scripts.forEachIndexed { index, script ->
        SettingsSwitchRow(
            script.displayName,
            vm.sysFontScripts[script] ?: script.defaultEnabled,
            { vm.setSystemFontScript(script, it) },
            when {
                scripts.size == 1 -> SettingsSegment.Single
                index == 0 -> SettingsSegment.First
                index == scripts.lastIndex -> SettingsSegment.Last
                else -> SettingsSegment.Middle
            },
        )
    }
    Spacer(Modifier.height(TokiSpacing.sm))
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = settingsSegmentShape(SettingsSegment.Single),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                "模块状态：${when (vm.sysFontModuleState) {
                    SystemFontModuleState.NOT_GENERATED -> "未生成"
                    SystemFontModuleState.GENERATED -> "已生成、未安装"
                    SystemFontModuleState.INSTALLED -> "已安装"
                    SystemFontModuleState.FAILED -> "失败"
                }}",
                style = MaterialTheme.typography.bodyLarge,
            )
            vm.sysFontStep?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            if (vm.sysFontWorking) {
                LinearProgressIndicator(progress = { vm.sysFontProgress }, modifier = Modifier.fillMaxWidth())
            }
            vm.sysFontError?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            }
            vm.sysFontVerifyWarning?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
            }
            Button(
                onClick = { vm.oneClickChangeFont() },
                modifier = Modifier.fillMaxWidth(),
                enabled = !vm.sysFontWorking,
            ) { Text("一键换字体（下载 + 生成 + 安装）") }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { vm.downloadSystemFontFiles() },
                    enabled = !vm.sysFontWorking,
                    modifier = Modifier.weight(1f),
                ) { Text("下载字体") }
                OutlinedButton(
                    onClick = { vm.generateSystemFontModule() },
                    enabled = !vm.sysFontWorking,
                    modifier = Modifier.weight(1f),
                ) { Text("生成模块") }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { vm.installSystemFontModule() },
                    enabled = !vm.sysFontWorking && vm.sysFontInstallAllowed() &&
                        vm.sysFontModuleState == SystemFontModuleState.GENERATED,
                    modifier = Modifier.weight(1f),
                ) { Text("安装模块") }
                OutlinedButton(
                    onClick = { vm.adjustAndReinstallModule() },
                    enabled = !vm.sysFontWorking && vm.sysFontModuleState == SystemFontModuleState.INSTALLED,
                    modifier = Modifier.weight(1f),
                ) { Text("调整并重装") }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { vm.rollbackSystemFont() },
                    enabled = !vm.sysFontWorking && vm.sysFontModuleState == SystemFontModuleState.INSTALLED,
                    modifier = Modifier.weight(1f),
                ) { Text("回滚") }
                OutlinedButton(
                    onClick = { vm.rebootSystemFontPhone() },
                    enabled = !vm.sysFontWorking,
                    modifier = Modifier.weight(1f),
                ) { Text("重启手机") }
            }
            val blockers = vm.sysFontInstallBlockers()
            if (vm.sysFontModuleState == SystemFontModuleState.GENERATED && blockers.isNotEmpty()) {
                Text(
                    "安装门禁：" + blockers.joinToString("；"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (vm.sysFontChangeList.isNotEmpty()) {
                Text(
                    "改动清单：${vm.sysFontChangeList.size} 个文件",
                    style = MaterialTheme.typography.titleSmall,
                )
                SystemFont.groupChangesByWeight(vm.sysFontChangeList).forEach { group ->
                    Text(
                        "字重 ${group.weight}：" + group.changes.joinToString("、") { change ->
                            "${change.script.displayName} → ${change.newFile}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (vm.sysFontNeedsReboot) {
                Text(
                    "模块已装好，需要重启手机生效。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
        }
    }
}

// ============================ 固件选择（三级下钻） ============================

/**
 * 固件选择的一级系列（用户口径）：S24 系 / S25 系 / S26 系 / Z Fold / Z Flip / 其他。
 * 机型库里 Fold/Flip 同属「Galaxy Z 系」，按机型名拆开；其余系列归「其他」。
 */
fun pickerSeriesOf(model: GalaxyModel): String = when {
    model.name.startsWith("Galaxy Z Fold") -> "Z Fold"
    model.name.startsWith("Galaxy Z Flip") -> "Z Flip"
    model.series.contains("S24") -> "S24 系"
    model.series.contains("S25") -> "S25 系"
    model.series.contains("S26") -> "S26 系"
    else -> "其他"
}

/** 一个型号代码 + 它所属的全部地区标签（共用代码的地区合并，如 0 系的国行/港版/台版）。 */
data class RegionCodeGroup(val code: String, val regionLabels: List<String>, val note: String?)

/** 机型的代码按代码去重分组：同一代码只出现一次，地区标签合并展示。 */
fun regionCodeGroups(model: GalaxyModel): List<RegionCodeGroup> {
    val byCode = LinkedHashMap<String, MutableList<ModelVariant>>()
    model.variants.forEach { variant ->
        variant.codes.forEach { code -> byCode.getOrPut(code) { mutableListOf() }.add(variant) }
    }
    return byCode.map { (code, variants) ->
        RegionCodeGroup(
            code = code,
            regionLabels = variants.map { it.region.label }.distinct(),
            note = variants.firstNotNullOfOrNull { it.note },
        )
    }
}

/** OneUI 版本排序键（零填充后可直接按字符串比大小："9" > "8.5" > "8" > "6.1"）。 */
private fun oneUiVersionKey(version: String): String =
    version.split('.').joinToString(".") { it.padStart(4, '0') }

/**
 * 固件选择：三级下钻——一级系列 → 二级机型 → 三级地区/固件。
 * 机型与固件全部来自共享机型库 [ModelDb]（内置 + 联网更新，进页静默拉取）；
 * 构建号以短格式「OneUI {版本} {短号}」展示，点选即设为 Root 页的载荷
 * （[FontsViewModel.payloadChoice]），下方同步给出该组合的三引擎判定
 * （[RootSupport.matchChoice]）；内部匹配仍用完整构建号。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RootFirmwarePickerScreen(vm: FontsViewModel, padding: PaddingValues) {
    LaunchedEffect(Unit) { vm.refreshModelDb() }
    val allModels = ModelDb.models()
    val seriesOrder = listOf("S24 系", "S25 系", "S26 系", "Z Fold", "Z Flip", "其他")
    val seriesList = seriesOrder.filter { series -> allModels.any { pickerSeriesOf(it) == series } }
    var seriesSel by remember { mutableStateOf<String?>(null) }
    var modelSel by remember { mutableStateOf<GalaxyModel?>(null) }
    var buildSel by remember { mutableStateOf<Pair<String, String>?>(null) }
    var manualBuild by remember { mutableStateOf("") }

    // 点选构建号即写回 Root 页载荷条。
    LaunchedEffect(buildSel) {
        buildSel?.let { vm.payloadChoice = it }
    }

    Column(
        Modifier.fillMaxSize().contentEdgeFade().verticalScroll(rememberScrollState()).padding(padding.asPagePadding()),
        verticalArrangement = Arrangement.spacedBy(TokiSpacing.lg),
    ) {
        val series = seriesSel
        val model = modelSel
        when {
            series == null -> {
                SectionTitle("系列")
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    seriesList.forEachIndexed { index, name ->
                        val count = allModels.count { pickerSeriesOf(it) == name }
                        SettingsEntryRow(
                            "$name（$count 款机型）",
                            when {
                                seriesList.size == 1 -> SettingsSegment.Single
                                index == 0 -> SettingsSegment.First
                                index == seriesList.lastIndex -> SettingsSegment.Last
                                else -> SettingsSegment.Middle
                            },
                        ) { seriesSel = name }
                    }
                }
            }
            model == null -> {
                PickerBackRow("全部系列") { seriesSel = null }
                SectionTitle(series)
                val models = allModels.filter { pickerSeriesOf(it) == series }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    models.forEachIndexed { index, candidate ->
                        SettingsEntryRow(
                            candidate.name,
                            when {
                                models.size == 1 -> SettingsSegment.Single
                                index == 0 -> SettingsSegment.First
                                index == models.lastIndex -> SettingsSegment.Last
                                else -> SettingsSegment.Middle
                            },
                        ) { modelSel = candidate; buildSel = null }
                    }
                }
            }
            else -> {
                PickerBackRow("机型列表") { modelSel = null; buildSel = null }
                SectionTitle(model.name)
                SettingsNote("点选构建号即设为 Root 页的载荷，判定随选随显；构建号以短格式展示，内部匹配用完整号。")
                val groups = remember(model, ModelDb.snapshot) { regionCodeGroups(model) }
                groups.forEach { group ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            group.regionLabels.forEach { RegionTagBox(it) }
                            Text(
                                group.code,
                                style = MaterialTheme.typography.titleSmall,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                        group.note?.let {
                            Text(
                                it,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        val firmware = modelFirmware(group.code)
                        if (firmware.isEmpty()) {
                            SettingsNote("该代码暂无公开固件记录。")
                        } else {
                            firmware.entries
                                .sortedWith(compareByDescending { oneUiVersionKey(it.key) })
                                .forEach { (version, builds) ->
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(top = 4.dp),
                                    ) {
                                        builds.forEach { build ->
                                            val selected = buildSel == (group.code to build)
                                            Box(
                                                Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(
                                                        if (selected) MaterialTheme.colorScheme.primaryContainer
                                                        else MaterialTheme.colorScheme.surfaceContainer,
                                                    )
                                                    .clickable { buildSel = group.code to build }
                                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                            ) {
                                                Text(
                                                    shortBuildLabel(build, version),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontFamily = FontFamily.Monospace,
                                                    color = if (selected) {
                                                        MaterialTheme.colorScheme.onPrimaryContainer
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurface
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }
                        }
                    }
                }

                SectionTitle("三引擎判定")
                val effectiveBuild = (buildSel?.second ?: manualBuild.trim()).uppercase()
                val verdictCode = buildSel?.first ?: groups.firstOrNull()?.code ?: ""
                LaunchedEffect(effectiveBuild, verdictCode) {
                    if (manualBuild.isNotBlank() && effectiveBuild.isNotBlank()) {
                        vm.payloadChoice = verdictCode to effectiveBuild
                    }
                }
                TextField(
                    value = manualBuild,
                    onValueChange = { manualBuild = it; if (it.isNotBlank()) buildSel = null },
                    label = { Text("或手动输入完整构建号（如 S9260ZHS6EZK1）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (effectiveBuild.isBlank()) {
                    SettingsNote("先在上方点选一个构建号，或手动输入完整构建号。")
                } else {
                    RootEngine.entries.forEach { engine ->
                        EngineVerdictCard(engine, verdictCode, effectiveBuild)
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

/** 下钻页的返回行（页内层级返回；回 Root 主页走顶栏返回）。 */
@Composable
private fun PickerBackRow(label: String, onClick: () -> Unit) {
    TextButton(onClick = onClick) {
        Symbol("arrow_back", size = 18.dp, tint = MaterialTheme.colorScheme.primary)
        Text("  $label", style = MaterialTheme.typography.titleSmall)
    }
}

/** 固件选择三级页底部的单引擎判定卡。 */
@Composable
private fun EngineVerdictCard(engine: RootEngine, code: String, build: String) {
    val verdict = remember(engine, code, build) { RootSupport.matchChoice(engine, code, build) }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = settingsSegmentShape(SettingsSegment.Single),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(engine.displayName, style = MaterialTheme.typography.titleSmall)
                Text(
                    verdict.level.label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (verdict.level == SupportLevel.NONE) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                )
            }
            Text(verdict.reason, style = MaterialTheme.typography.bodyMedium)
            if (engine != RootEngine.E98260 && verdict.level != SupportLevel.NONE) {
                Text(
                    "注：该引擎本轮仅匹配与数据，执行未接入。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
        }
    }
}

// ============================ 机型支持 ============================

/**
 * 机型支持：三引擎模块逐个浏览——模块卡（机制/约束）→ 按机型展开。
 * 机型/地区/代码身份由共享机型库（[ModelDb]，进页静默联网更新）给定：
 * 卡片代码行用库里的地区标签；引擎支持分组（来源/等级/限定语）仍走
 * [RootSupport] 的清单数据，按统一格式渲染——每个 OneUI 版本与其固件
 * 构建同组展示，完整构建号自动转成「OneUI {版本} {短号}」短格式
 * （版本取机型库里该构建的分组），限定语单独一行，社区条目带 -CE* 脚注。
 * 43284 先列 KMI 主轴表，再列逐机型记录。无查看开关；本引擎下完全无
 * 支持的机型不列（见 [EngineSupport.listedModels]）。
 */
@Composable
fun RootSupportBrowserScreen(vm: FontsViewModel, padding: PaddingValues) {
    LaunchedEffect(Unit) { vm.refreshModelDb() }
    var engine by remember { mutableStateOf(RootEngine.E98260) }
    val support = RootSupport.support(engine)

    Column(
        Modifier.fillMaxSize().contentEdgeFade().verticalScroll(rememberScrollState()).padding(padding.asPagePadding()),
        verticalArrangement = Arrangement.spacedBy(TokiSpacing.lg),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RootEngine.entries.forEach { candidate ->
                OutlinedButton(
                    onClick = { engine = candidate },
                    enabled = candidate != engine,
                ) { Text(candidate.cve.removePrefix("CVE-2026-")) }
            }
        }
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = settingsSegmentShape(SettingsSegment.Single),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        ) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(support.engine.displayName, style = MaterialTheme.typography.titleMedium)
                Text("机制：" + support.mechanism, style = MaterialTheme.typography.bodyMedium)
                Text("约束：" + support.constraints, style = MaterialTheme.typography.bodyMedium)
                if (engine == RootEngine.E43499) {
                    Text(
                        "GhostSam 上游仓库：${RootSupport.GHOSTSAM_REPO}（本轮数据按 Main 线移植，正在对上游复核，后续可能有数据刷新）。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
            }
        }

        if (support.kmiTable.isNotEmpty()) {
            SectionTitle("KMI 模块（DirtyFrag 预置，共 ${support.kmiTable.size} 个）")
            support.kmiTable.forEach { row ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = settingsSegmentShape(SettingsSegment.Single),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(row.kmi, style = MaterialTheme.typography.titleSmall)
                            Text(row.status, style = MaterialTheme.typography.bodyMedium)
                        }
                        Text(
                            row.moduleFile,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // 只列本引擎下有支持的机型（档案级及以上）；完全无支持的不出现。
        val bySeries = remember(support) { support.listedModels.groupBy { it.series } }
        bySeries.forEach { (seriesName, models) ->
            SectionTitle(seriesName)
            models.forEach { model ->
                SupportModelCard(engine, model)
            }
        }
        if (support.footnote.isNotBlank()) {
            SettingsNote(support.footnote)
        }
        Spacer(Modifier.height(24.dp))
    }
}

/**
 * 机型支持卡（统一格式）：第 1 行营销名 + 最佳等级；代码行由机型库给身份
 * （库里代码在前、地区标签取库的地区口径；支持条目独有的代码随后，标签按
 * 既有后缀判读兜底）；固件行消费 [FirmwareRow] 投影——版本与其构建同组，
 * 完整构建号转短格式（见 [supportFirmwareLines]）；含社区条目时卡底加
 * -CE* 脚注。
 */
@Composable
private fun SupportModelCard(engine: RootEngine, model: ModelEntry) {
    val displayName = supportDisplayName(model.name)
    val dbModel = remember(displayName, ModelDb.snapshot) {
        ModelDb.models().firstOrNull { it.name == displayName }
    }
    val codes = remember(model, dbModel) {
        ((dbModel?.variants?.flatMap { it.codes } ?: emptyList()) + model.allCodes).distinct()
    }
    val rows = remember(engine, model) {
        RootSupport.firmwareRows(model, chinaBlock = true) + RootSupport.firmwareRows(model, chinaBlock = false)
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = settingsSegmentShape(SettingsSegment.Single),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    displayName,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    model.bestLevel.label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (model.bestLevel == SupportLevel.NONE) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                )
            }
            codes.forEach { code ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    RegionTagBox(
                        ModelDb.ownerOf(code)?.variant?.region?.label
                            ?: regionTagFor(code, code in model.chinaCodes),
                    )
                    Text(
                        code,
                        style = MaterialTheme.typography.bodyMedium,
                        fontFamily = FontFamily.Monospace,
                    )
                }
            }
            if (rows.isEmpty()) {
                listOf(model.chinaNote, model.intlNote).distinct().forEach { note ->
                    Text(
                        note,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                rows.forEach { row ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        supportFirmwareLines(row, codes).forEach { line ->
                            Text(
                                line,
                                style = MaterialTheme.typography.bodyMedium,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                        Text(
                            listOf(row.source, row.level.label, row.note)
                                .filter { it.isNotBlank() }
                                .joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (RootSupport.modelHasCe(engine, model)) {
                Text(
                    RootSupport.CE_FOOTNOTE,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
        }
    }
}

/** 卡片标题只用营销名：数据里的括号后缀（「（亚太版）」「（国行）」等）按统一格式去掉，地区信息走标签框。 */
private fun supportDisplayName(name: String): String =
    name.substringBefore("（").substringBefore(" (").trim()

/**
 * 型号代码的地区标签兜底（机型库查不到的代码用）：
 * 代码地区位 B 欧版 / N 韩版 / U 美版 / E 亚太版 / W 加版 / SC 日版 / 0 国行；
 * 其余运营商/地区变体一律 [其他]，不用括号后缀。国行块里解析不出的代码按国行。
 */
private fun regionTagFor(code: String, chinaBlock: Boolean): String {
    val upper = code.uppercase()
    if (upper.startsWith("SC-") || upper.startsWith("SCG")) return "日版"
    val regionChar = Regex("""^(?:SM-)?[A-Z]\d{3,4}([A-Z0-9])""").find(upper)?.groupValues?.get(1)
    return when (regionChar) {
        "0" -> "国行"
        "B" -> "欧版"
        "N" -> "韩版"
        "U" -> "美版"
        "E" -> "亚太版"
        "W" -> "加版"
        else -> if (chinaBlock) "国行" else "其他"
    }
}

/** 描边地区标签框（统一格式第 2 行的标签）。 */
@Composable
private fun RegionTagBox(tag: String) {
    Box(
        Modifier
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(tag, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** token 是不是纯型号代码（不进固件行）：与卡片代码行同源的代码，或 SM-/SC- 开头的代码形态。 */
private fun isCodeToken(clean: String, codes: List<String>): Boolean =
    clean in codes || clean.startsWith("SM-") || clean.startsWith("SC-") || clean.startsWith("SCG")

/** 完整构建号在机型库里的 OneUI 版本分组（按该机型的代码逐个查）；查不到返回 null。 */
private fun dbVersionOf(build: String, codes: List<String>): String? =
    codes.firstNotNullOfOrNull { code ->
        ModelDb.firmware(code).entries.firstOrNull { (_, builds) -> build in builds }?.key
    }

/**
 * 一个分组的固件展示行（用户口径：版本与对应固件放在一起、完整构建号
 * 自动转短格式）：
 * - OneUI 版本分组 / 无版本行：把构建按版本归组（版本优先取分组自带，
 *   完整构建号取机型库里该构建的版本分组），一行一个版本：
 *   「OneUI {版本} {短号} {短号}…」，如 S9280ZHD6DZE2 → 归入「OneUI 8 DZE2」；
 * - 内核/KMI 等非版本分组：分组标签在前，行内的完整构建号就地转成
 *   「OneUI {版本} {短号}」（版本查机型库，查不到只留短号）；
 * - 纯型号代码 token 不进固件行；-CE* 后缀保留。
 */
fun supportFirmwareLines(row: FirmwareRow, codes: List<String>): List<String> {
    val versioned = row.oneUiVersion != null || row.groupLabel.startsWith("（无版本行")
    if (!versioned) {
        val parts = row.builds.map { token ->
            val ce = token.endsWith("-CE*")
            val clean = token.removeSuffix("-CE*")
            val suffix = if (ce) "-CE*" else ""
            when {
                clean.startsWith("OneUI") -> {
                    val version = clean.removePrefix("OneUI").substringBefore('-')
                    "OneUI $version ${clean.substringAfterLast('-')}$suffix"
                }
                isCodeToken(clean, codes) -> clean
                clean.length > 8 -> dbVersionOf(clean, codes)?.let { version ->
                    "${shortBuildLabel(clean, version)}$suffix"
                } ?: (clean.takeLast(4) + suffix)
                else -> token
            }
        }
        return listOf((row.groupLabel + " " + parts.joinToString(" ")).trim())
    }
    val byVersion = LinkedHashMap<String?, MutableList<String>>()
    row.builds.forEach { token ->
        val ce = token.endsWith("-CE*")
        val clean = token.removeSuffix("-CE*")
        val suffix = if (ce) "-CE*" else ""
        when {
            clean.startsWith("OneUI") -> {
                val version = clean.removePrefix("OneUI").substringBefore('-')
                byVersion.getOrPut(version) { mutableListOf() }
                    .add(clean.substringAfterLast('-') + suffix)
            }
            isCodeToken(clean, codes) -> Unit // 纯型号代码不进固件行
            clean.length > 8 -> {
                val version = dbVersionOf(clean, codes) ?: row.oneUiVersion
                byVersion.getOrPut(version) { mutableListOf() }.add(clean.takeLast(4) + suffix)
            }
            else -> byVersion.getOrPut(row.oneUiVersion) { mutableListOf() }.add(clean + suffix)
        }
    }
    if (byVersion.isEmpty()) return listOf(firmwareLine(row))
    return byVersion.map { (version, shorts) ->
        if (version != null) "OneUI $version " + shorts.joinToString(" ") else shorts.joinToString(" ")
    }
}

/** token → 固件短号：OneUI 分组 token 取尾段；全构建号取末 4 位；-CE* 后缀保留。 */
private fun buildShortcode(token: String): String {
    val ce = token.endsWith("-CE*")
    val clean = token.removeSuffix("-CE*")
    val short = when {
        clean.startsWith("OneUI") -> clean.substringAfterLast('-')
        clean.matches(Regex("""(SM-)?[A-Z]{1,3}\d{3,4}[A-Z0-9]*""")) -> "" // 纯型号代码不进固件行
        clean.length > 8 -> clean.takeLast(4)
        else -> clean
    }
    return if (short.isEmpty()) "" else short + if (ce) "-CE*" else ""
}

/**
 * 一个分组的固件行（旧格式，作 [supportFirmwareLines] 的兜底）：
 * OneUI 分组写作「OneUI {版本}」+ 空格 + 该版本全部短号（同行空格分隔）；
 * 内核/KMI/无版本行按 分组行 + token 原样。
 */
private fun firmwareLine(row: FirmwareRow): String {
    if (row.oneUiVersion != null) {
        val shorts = row.builds.map { buildShortcode(it) }.filter { it.isNotEmpty() }
        return ("OneUI ${row.oneUiVersion} " + shorts.joinToString(" ")).trim()
    }
    if (row.groupLabel.startsWith("（无版本行")) {
        return row.builds.joinToString(" ")
    }
    return (row.groupLabel + " " + row.builds.joinToString(" ")).trim()
}
