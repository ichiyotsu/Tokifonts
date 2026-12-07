package com.ichiyotsu.tokifonts

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties

/**
 * 全 App 弹窗（AlertDialog）的统一宽度口径。M3 AlertDialog 默认走平台
 * 窗口宽度，内容里有 fillMaxWidth 的元素（如更新弹窗的下载进度条）时
 * 会被撑到接近全屏宽。这里统一关掉平台默认宽度，改用 modifier 硬顶：
 * 左右各留至少 24dp 边距，内容最宽 432dp，弹窗本身仍居中。
 * 背景一律是 AlertDialog 自己的实色容器（surfaceContainerHigh），不叠渐变。
 */
val TokiDialogProperties = DialogProperties(usePlatformDefaultWidth = false)

/** 弹窗宽度上限：24dp 侧边距 + 最宽 432dp。与 [TokiDialogProperties] 成对使用。 */
fun Modifier.tokiDialogWidth(): Modifier = this
    .padding(horizontal = 24.dp)
    .widthIn(max = 432.dp)
