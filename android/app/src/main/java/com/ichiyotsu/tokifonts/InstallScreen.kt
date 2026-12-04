package com.ichiyotsu.tokifonts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
fun InstallResourcesScreen(vm: FontsViewModel, padding: PaddingValues) {
    val context = LocalContext.current
    // 工具按用途分两组展示：先 Root工具，再安装器；组内顺序就是 InstallerTools 的顺序。
    val groups = listOf(
        "Root工具" to InstallerTools.filter { it.category == ToolCategory.RootTool },
        "安装器" to InstallerTools.filter { it.category == ToolCategory.Installer },
    )
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = padding.asPagePadding(),
        verticalArrangement = Arrangement.spacedBy(TokiSpacing.lg),
    ) {
        item {
            Text(
                "普通应用不能把字体写成系统字体。下面是可以用的安装器，各自有下载页和官方页面。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        groups.forEach { (groupTitle, tools) ->
            item {
                Text(groupTitle, style = MaterialTheme.typography.titleLarge)
            }
            items(tools, key = { it.id }) { tool ->
                Surface(shape = TokiCardShape, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(TokiSpacing.xl), verticalArrangement = Arrangement.spacedBy(TokiSpacing.sm)) {
                        Text(tool.name, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                        Text(tool.summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            // 主入口不再直链某个写死的安装包：打开二级页面，读这个工具
                            // 的仓库 Release，列最近 5 个版本，点 apk 文件直接下载。
                            Button(onClick = { vm.installPage = "releases:${tool.id}" }) { Text("查看版本") }
                            OutlinedButton(onClick = { if (!openLink(context, tool.officialUrl)) vm.flash("没有可以打开链接的应用") }) { Text(tool.officialLabel) }
                        }
                    }
                }
            }
        }
    }
}
