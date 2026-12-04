@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.ichiyotsu.tokifonts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * 设置页的行语言，照 TokiMusic「我的」页（ui/settings 的 SubRow 与二级页行）：
 * 同组卡片用分段圆角（组首上 28 / 下 4、中间 4、组末上 4 / 下 28、单项 28），
 * 组内行距 4dp，行高 64dp；说明文字不塞进卡片，移到卡外单独一行
 * （bodySmall、onSurfaceVariant、水平 4dp）。
 */
enum class SettingsSegment { First, Middle, Last, Single }

fun settingsSegmentShape(segment: SettingsSegment): Shape = when (segment) {
    SettingsSegment.First -> RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 4.dp, bottomEnd = 4.dp)
    SettingsSegment.Middle -> RoundedCornerShape(4.dp)
    SettingsSegment.Last -> RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 28.dp, bottomEnd = 28.dp)
    SettingsSegment.Single -> RoundedCornerShape(28.dp)
}

/** 设置入口行：标题 + 右侧 chevron，整卡可点（TokiMusic 的 SubRow）。 */
@Composable
fun SettingsEntryRow(
    title: String,
    segment: SettingsSegment,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Card(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        shape = settingsSegmentShape(segment),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 24.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.weight(1f))
            Symbol("chevron_right", size = 24.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** 设置开关行：整卡可点切换，右侧是 Switch（TokiMusic 二级页的开关行）。 */
@Composable
fun SettingsSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    segment: SettingsSegment,
    enabled: Boolean = true,
) {
    Card(
        onClick = { onCheckedChange(!checked) },
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        shape = settingsSegmentShape(segment),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Row(
            Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
        }
    }
}

/** 设置动作行：整卡可点的纯标题行（如「清除下载」），无 chevron、无控件。 */
@Composable
private fun SettingsActionRow(
    title: String,
    segment: SettingsSegment,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Card(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        shape = settingsSegmentShape(segment),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Row(
            Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        }
    }
}

/** 卡外说明行：跟在对应卡片下方（TokiMusic 把备注移到栏外的做法）。 */
@Composable
fun SettingsNote(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

/**
 * 设置索引页（settingsPage = "main"）：入口组（通用 / 存储 / 关于）+ 全局预览文字。
 * 去向：外观 → 通用页（SettingsGeneralScreen）；存储整段（计数 / 一键下载 /
 * 文件管理 / 清除 / 卸载模块）→ 存储页（SettingsStorageScreen）；更新与关于
 * 合并进「关于」页（SettingsAboutScreen）。全局预览文字原在通用页，本轮按
 * 用户要求搬到索引页、放在入口组下方（关于入口之下）。
 */
@Composable
fun SettingsScreen(vm: FontsViewModel, padding: PaddingValues) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(padding.asPagePadding()),
        verticalArrangement = Arrangement.spacedBy(TokiSpacing.lg),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SettingsEntryRow("通用", SettingsSegment.First) { vm.settingsPage = "general" }
            SettingsEntryRow("存储", SettingsSegment.Middle) { vm.settingsPage = "storage" }
            SettingsEntryRow("关于", SettingsSegment.Last) { vm.settingsPage = "about" }
        }
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = settingsSegmentShape(SettingsSegment.Single),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        ) {
            Column(Modifier.padding(24.dp)) {
                OutlinedTextField(
                    value = vm.previewText,
                    onValueChange = vm::updatePreview,
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    // 输入框圆角用平台默认值（TokiUI 语义：shape 只用于自己画的表面）。
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                    label = { Text("全局预览文字") },
                )
            }
        }
        SettingsNote("字体列表和还没单独改过的详情页都用这段文字。某一套字体在详情页改过的，不会被这里覆盖。")
        // 恢复默认与关于页的检查更新同一套按钮样式（56dp 实心按钮、粗体标题字）。
        Button(
            onClick = vm::resetPreview,
            modifier = Modifier.heightIn(min = 56.dp),
        ) {
            Text("恢复默认", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
}

/**
 * 关于页（settingsPage = "about"）：原索引页的「更新」与「关于」两段合并到这里，
 * 仍用 Section 卡：更新段是检查更新按钮，关于段是应用名与版本号。
 */
@Composable
fun SettingsAboutScreen(vm: FontsViewModel, padding: PaddingValues) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(padding.asPagePadding()),
        verticalArrangement = Arrangement.spacedBy(TokiSpacing.lg),
    ) {
        Section(title = "更新") {
            Button(
                onClick = { vm.checkUpdate(manual = true) },
                enabled = !vm.updateChecking,
                modifier = Modifier.heightIn(min = 56.dp),
            ) {
                Text(
                    if (vm.updateChecking) "正在检查" else "检查更新",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        Section(title = "关于") {
            Text("TokiFonts", style = MaterialTheme.typography.headlineMedium)
            Text("版本 ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleMedium)
            Text("versionCode ${BuildConfig.VERSION_CODE}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * 通用页（settingsPage = "general"）：原「外观」一段（预览文字已搬到索引页）。
 * 每个开关一张 Single 分段卡 + 一条卡外说明；主题组是一张 Single 卡，
 * 控件与标签收进卡内。
 */
@Composable
fun SettingsGeneralScreen(vm: FontsViewModel, padding: PaddingValues) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(padding.asPagePadding()),
        verticalArrangement = Arrangement.spacedBy(TokiSpacing.lg),
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = settingsSegmentShape(SettingsSegment.Single),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        ) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("主题", style = MaterialTheme.typography.bodyLarge)
                val options = listOf("跟随系统", "浅色", "深色")
                TokiToggleButtonGroup(options, vm.themeMode, vm::persistTheme)
            }
        }
        SettingsSwitchRow(
            "动态取色",
            vm.dynamicColor && supportsDynamicColor,
            { vm.setDynamic(it) },
            SettingsSegment.Single,
            enabled = supportsDynamicColor,
        )
        SettingsNote(if (supportsDynamicColor) "用壁纸颜色生成界面配色" else "当前系统不支持动态取色")
        SettingsSwitchRow("减少动效", vm.reduceMotion, vm::persistReduceMotion, SettingsSegment.Single)
        SettingsNote("动效方案切换为 standard 弹簧")
        SettingsSwitchRow("玻璃模糊", vm.backdropBlur, vm::persistBackdropBlur, SettingsSegment.Single)
        SettingsNote("关闭后底栏改为不透明表面，并加上略厚描边")
    }
}

/**
 * 存储页（settingsPage = "storage"）：原「存储」整段。
 * 计数 / 文件管理 / 清除下载是一组分段卡（首 / 中 / 末），说明在卡外；
 * 一键下载入口与卸载字体模块沿用原来的控件形态，两个确认弹窗随页搬来。
 */
@Composable
fun SettingsStorageScreen(vm: FontsViewModel, padding: PaddingValues) {
    val catalog = vm.catalog
    var confirmClear by remember { mutableStateOf(false) }
    var confirmUninstallModule by remember { mutableStateOf(false) }
    val downloaded = catalog?.families?.flatMap { it.faces }?.count { vm.status(it.id) is FaceStatus.Ready } ?: 0
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(padding.asPagePadding()),
        verticalArrangement = Arrangement.spacedBy(TokiSpacing.lg),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = settingsSegmentShape(SettingsSegment.First),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            ) {
                Row(
                    Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("已下载字体", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Text("$downloaded 个 · ${vm.cacheBytes.toSizeLabel()}", style = MaterialTheme.typography.titleMedium)
                }
            }
            SettingsEntryRow("字体文件管理", SettingsSegment.Middle, enabled = downloaded > 0) { vm.settingsPage = "files" }
            SettingsActionRow("清除下载", SettingsSegment.Last, enabled = downloaded > 0 || vm.cacheBytes > 0) { confirmClear = true }
        }
        SettingsNote("文件保存在下载目录的 TokiFonts 文件夹。清除后需要重新下载。界面附带的 Google Sans 三档字重会在下次启动时自动补回。")
        BulkDownloadEntry(vm)
        vm.bulk?.let { bulk ->
            BulkProgressCard(bulk, onCancel = vm::cancelBulkDownload)
        }
        SettingsNote("之前版本换过系统字体的话，手机里可能还装着 Inter 字体模块。换字体功能已移除，这里只能把它卸掉，恢复原厂字体。")
        OutlinedButton(
            onClick = { confirmUninstallModule = true },
            enabled = !vm.uninstallWorking,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        ) {
            Text(
                if (vm.uninstallWorking) "正在卸载…" else "卸载已装字体模块",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        }
        if (vm.uninstallNeedsReboot) {
            Text(
                "模块已删，但软重启没确认，请重启手机让原厂字体生效。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = vm::rebootPhone,
                modifier = Modifier.heightIn(min = 56.dp),
            ) {
                Text("重启手机", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        }
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("清除下载") },
            text = { Text("删除已经下载到本应用的字体文件。系统下载目录里另存的副本不会被删掉。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    vm.clearAll()
                }) { Text("清除") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("取消") } },
        )
    }
    if (confirmUninstallModule) {
        AlertDialog(
            onDismissRequest = { confirmUninstallModule = false },
            title = { Text("卸载已装字体模块") },
            text = { Text("删掉已装的 Inter 字体模块（/data/adb/modules/tokifonts-font），然后软重启 zygote，恢复原厂字体。需要 root 授权；没有装模块时会直接提示，不做任何改动。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmUninstallModule = false
                    vm.uninstallInstalledModule()
                }) { Text("卸载") }
            },
            dismissButton = { TextButton(onClick = { confirmUninstallModule = false }) { Text("取消") } },
        )
    }
}

/**
 * MD3E 官方 ButtonGroup 的单选封装：组内是 toggleableItem（选中态由组管理）。
 *（对照 TokiStudio `ui/components/Common.kt` 的 TokiToggleButtonGroup。）
 */
@Composable
private fun TokiToggleButtonGroup(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    ButtonGroup(
        overflowIndicator = { state ->
            TokiLongPressLabel("更多选项") {
                IconButton(
                    onClick = { state.show() },
                    modifier = Modifier.semantics { contentDescription = "更多选项" },
                ) {
                    Symbol("more_vert", size = 24.dp)
                }
            }
        },
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEachIndexed { i, label ->
            toggleableItem(
                checked = i == selectedIndex,
                label = label,
                onCheckedChange = { checked -> if (checked) onSelect(i) },
                weight = 1f,
            )
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Surface(shape = TokiCardShape, color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(TokiSpacing.xl), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            content()
        }
    }
}

/**
 * 字体文件管理（设置 → 存储 → 字体文件管理）：只列已经下载到本机的字体文件，
 * 按套分组，每行一个文件，点删除就卸载这个文件（删本机文件，可重新下载）。
 */
@Composable
fun FontFileManagerScreen(vm: FontsViewModel, padding: PaddingValues) {
    val catalog = vm.catalog
    val groups = catalog?.families?.mapNotNull { family ->
        val ready = family.faces.filter { vm.status(it.id) is FaceStatus.Ready }
        if (ready.isEmpty()) null else family to ready
    }.orEmpty()
    val total = groups.sumOf { it.second.size }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = padding.asPagePadding(),
        verticalArrangement = Arrangement.spacedBy(TokiSpacing.lg),
    ) {
        item {
            Text(
                if (total == 0) "还没有下载的字体文件。" else "已下载 $total 个字体文件，占用 ${vm.cacheBytes.toSizeLabel()}。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        groups.forEach { (family, faces) ->
            item {
                Text(family.name, style = MaterialTheme.typography.titleLarge)
            }
            items(faces, key = { it.id }) { face ->
                Surface(shape = TokiCardShape, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = TokiSpacing.xl, vertical = TokiSpacing.lg),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                if (face.variable) "可变" else face.weightLabel,
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                face.fileName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(onClick = { vm.delete(face) }) { Text("删除") }
                    }
                }
            }
        }
    }
}
