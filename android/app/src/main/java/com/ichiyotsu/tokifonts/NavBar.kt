@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.ichiyotsu.tokifonts

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

data class NavEntry(val icon: String, val label: String)

/**
 * 按压缩放：幅度 0.92，动画规格不写死弹簧常数，直接读当前主题的
 * MotionScheme.fastSpatialSpec() —— 切换 expressive/standard 或开减少
 * 动效时，全 App 的按压手感随主题一起变。
 */
@Composable
fun Modifier.pressScale(
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    scale: Float = 0.92f,
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val s by animateFloatAsState(
        targetValue = if (pressed) scale else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "pressScale",
    )
    return this.graphicsLayer {
        scaleX = s
        scaleY = s
        clip = true
    }
}

/**
 * 只显示图标的控件，长按弹出功能名称。Material 3 的 [PlainTooltip]：
 * 短按仍走原来的点击，长按才出现名称。名称同时是无障碍朗读文本。
 */
@Composable
fun TokiLongPressLabel(
    label: String,
    modifier: Modifier = Modifier,
    below: Boolean = false,
    content: @Composable () -> Unit,
) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(
            if (below) TooltipAnchorPosition.Below else TooltipAnchorPosition.Above,
        ),
        tooltip = { PlainTooltip { Text(label) } },
        state = rememberTooltipState(),
        modifier = modifier,
    ) {
        content()
    }
}

/**
 * 底部导航：悬浮毛玻璃胶囊，条目纯图标，选中态只靠 pill 背景表达。
 *（条目形态对照 TokiMusic `ui/components/FloatingNavBar.kt` 的 NavItem；
 * 胶囊骨架对照 TokiStudio `ui/components/Common.kt` 的 TokiFloatingNavBar。）
 *
 * - 条目：固定 64dp 宽 × 56dp 高，纯图标无文字——名称只在长按 tooltip
 *   与无障碍朗读里出现（见 [TokiLongPressLabel] 与条目的 semantics）；
 *   图标 24dp；
 * - 图标：单套样式恒 filled，不再选中实心 / 未选描边两套切换；着色恒为
 *   当前 MD3E ColorScheme 的 onSurface，选中与未选中同色；
 * - 选中态：只有条目盒子本身的 pill 背景（条目盒子即 pill，CircleShape
 *   裁剪，未选中透明）——色值照搬 TokiMusic 的 tokiPillColor（深色
 *   #54545F / 浅色 #D9D6E2，见本文件的 [tokiPillColor]），不再用 primary
 *   实色加粗体文字标签；涟漪仍为 primary 28%；
 * - 弹簧：不写死数值，映射到 MaterialTheme.motionScheme 的槽位——
 *   胶囊尺寸变化 → defaultSpatialSpec；按压缩放走 [pressScale] 的
 *   fastSpatialSpec；
 * - 形状：胶囊 = MD3E 的 full 角（50% 圆角）；条目 pill = CircleShape；
 * - 玻璃：胶囊只挂一层 [barGlass]（内容源采样的 chrome，见
 *   `tokiContentChrome`——平台窗口背景采样在尺寸动画里边缘会发黑）。
 *   磨砂打开时胶囊不加粗描边；[solidStroke] 为真（玻璃关闭或采样不可用）
 *   时，外沿加一道与滚动标题色块同粗的强调色描边，pill 和描边之间留出
 *   [TokiChromeStroke.barGap]。pill 是实色块，可读性不依赖模糊；
 *   独立按钮走固定尺寸的 [glass]；
 * - 高度：条目 56dp + 胶囊内边距。磨砂时上下各 8dp，总高 72dp；实心描边时
 *   内边距含描边厚度和间隙。悬浮间距在本组件内挂载：navigationBarsPadding()
 *   + 底部 8dp（TokiMusic BottomChrome 同款口径，见 [ExpressiveBottomBar] 实现处注释）。
 *
 * 尺寸动画与裁剪分离：胶囊的玻璃跟动画尺寸走（裁成胶囊形），
 * 条目行是撑起胶囊的唯一普通子项——matchParentSize 的子项不参与
 * Box 尺寸测量，两个子项都挂它会把胶囊压成 0。裁剪护栏保留挂在条目
 * 行上：以行宽为界，只允许伸进与侧钮之间的 8dp 缝隙，再往外切掉——
 * 否则内容滑到侧钮的玻璃底下，右边看起来缺一块。护栏不挂在外层 Box
 * 上：玻璃盒子不能被动画中的裁剪矩形切到，否则胶囊边缘在动画里会发黑。
 *
 * 胶囊实测高 72.dp（56.dp 导航项 + 上下各 8.dp），内容区底部留白按这个高度算，
 * 见 TokiApp。
 */
val BottomBarHeight = 72.dp

@Composable
fun ExpressiveBottomBar(
    entries: List<NavEntry>,
    selected: Int,
    onSelect: (Int) -> Unit,
    actionIcon: String,
    actionDescription: String,
    onAction: () -> Unit,
    glass: Modifier,
    barGlass: Modifier,
    solidStroke: Boolean,
    modifier: Modifier = Modifier,
) {
    // 悬浮间距照 TokiMusic BottomChrome 的挂载口径：只用 navigationBarsPadding()
    // 再加 8dp 底部 padding。旧写法把 systemGestures 的底部 inset 也取 max 掺进来，
    // 手势导航设备上 systemGestures 底部比 navigationBars 大，底栏下方会多空出
    // 一条（真机反馈），TokiMusic 只用 navigationBars 所以没有这条空带。
    Row(
        modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
            .semantics { contentDescription = "主导航" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        val shape = RoundedCornerShape(percent = 50)
        val barInset = if (solidStroke) TokiChromeStroke.width + TokiChromeStroke.barGap else 8.dp
        Box(
            modifier = Modifier
                .animateContentSize(animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec()),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .matchParentSize()
                    .clip(shape)
                    .then(barGlass)
                    .then(
                        if (solidStroke) {
                            Modifier.border(TokiChromeStroke.width, MaterialTheme.colorScheme.primary, shape)
                        } else {
                            Modifier
                        },
                    ),
            )
            Row(
                modifier = Modifier
                    .padding(horizontal = barInset, vertical = barInset)
                    .drawWithContent {
                        val slack = 8.dp.toPx()
                        clipRect(left = -slack, top = 0f, right = size.width + slack, bottom = size.height) {
                            this@drawWithContent.drawContent()
                        }
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                entries.forEachIndexed { index, entry ->
                    ExpressiveNavItem(entry, index == selected) { onSelect(index) }
                }
            }
        }
        TokiSideActionButton(
            icon = actionIcon,
            contentDescription = actionDescription,
            onClick = onAction,
            glass = glass,
            solidFill = solidStroke,
        )
    }
}

/**
 * 宽窗口导航：官方 NavigationRail（TokiStudio 同款结构），动作钮放 header。
 * 替换掉之前的自绘侧栏，目的地与动作钮保持不变。
 */
@Composable
fun TokiNavRail(
    entries: List<NavEntry>,
    selected: Int,
    onSelect: (Int) -> Unit,
    actionIcon: String,
    actionDescription: String,
    onAction: () -> Unit,
    glass: Modifier,
    solidFill: Boolean,
    modifier: Modifier = Modifier,
) {
    NavigationRail(
        modifier = modifier.fillMaxHeight(),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        header = {
            TokiSideActionButton(
                icon = actionIcon,
                contentDescription = actionDescription,
                onClick = onAction,
                glass = glass,
                solidFill = solidFill,
            )
        },
    ) {
        entries.forEachIndexed { index, entry ->
            NavigationRailItem(
                selected = index == selected,
                onClick = { onSelect(index) },
                icon = {
                    Symbol(entry.icon, filled = index == selected, size = 22.dp)
                },
                label = { Text(entry.label) },
            )
        }
    }
}

/**
 * 选中 pill 色（照搬 TokiMusic `ui/theme/TokiMusicColors.kt` 的
 * tokiPillColor）：深色 #54545F / 浅色 #D9D6E2，按 [LocalDarkTheme] 取。
 */
@Composable
private fun tokiPillColor(): Color =
    if (LocalDarkTheme.current) Color(0xFF54545F) else Color(0xFFD9D6E2)

/**
 * 导航项：固定 64dp × 56dp 的纯图标盒子，盒子本身就是 pill
 *（对照 TokiMusic FloatingNavBar 的 NavItem）。选中态只看 pill
 * 背景，图标恒 filled、恒 onSurface，两态同款同色。
 */
@Composable
private fun ExpressiveNavItem(entry: NavEntry, selected: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val haptic = LocalHapticFeedback.current
    val scheme = MaterialTheme.colorScheme
    TokiLongPressLabel(entry.label) {
        Box(
            Modifier
                .size(width = 64.dp, height = 56.dp)
                .clip(CircleShape)
                .background(if (selected) tokiPillColor() else Color.Transparent)
                .clickable(
                    interactionSource = interaction,
                    indication = ripple(color = scheme.primary.copy(alpha = 0.28f)),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onClick()
                    },
                )
                .pressScale(interaction)
                .semantics {
                    role = Role.Tab
                    this.selected = selected
                    contentDescription = entry.label
                },
            contentAlignment = Alignment.Center,
        ) {
            Symbol(
                entry.icon,
                filled = true,
                size = 24.dp,
                tint = scheme.onSurface,
            )
        }
    }
}

/**
 * 底栏旁的独立圆形玻璃按钮：胶囊外右侧、与胶囊间隔 8dp 的一颗独立按钮，
 * 56dp 圆形玻璃，与胶囊条目同高，玻璃与胶囊同一层 tokiGlass。
 * 玻璃关闭时（莫奈悬浮底栏）：不画玻璃也不描边，整个圆填当前底栏边框色
 * （primary），图标改 onPrimary。调用方用 [solidFill] 与底栏的 solidStroke
 * 取同一个状态。
 *（对照 TokiStudio `ui/components/Common.kt` 的 TokiSideActionButton。）
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TokiSideActionButton(
    icon: String,
    contentDescription: String,
    onClick: () -> Unit,
    glass: Modifier,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    solidFill: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val haptic = LocalHapticFeedback.current
    val tooltipState = rememberTooltipState()
    // 布局和命中都锁在 56dp 圆里。模糊和按压缩放不能画出这个圆，
    // 否则动画过程中会盖住旁边的胶囊。可见间距仍由外层 8dp 决定。
    Box(modifier.requiredSize(56.dp).clipToBounds()) {
        TooltipBox(
            positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
            tooltip = { PlainTooltip { Text(contentDescription) } },
            state = tooltipState,
            // 已有长按菜单时，菜单自己占用长按，名称提示不再一起弹出——
            // 提示浮在按钮上方，会被随后弹出的菜单盖住。
            enableUserInput = onLongClick == null,
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .then(if (solidFill) Modifier.background(MaterialTheme.colorScheme.primary) else glass)
                    .combinedClickable(
                        interactionSource = interaction,
                        indication = ripple(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onClick()
                        },
                        onLongClick = onLongClick?.let { action ->
                            {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                action()
                            }
                        },
                    )
                    .pressScale(interaction),
                contentAlignment = Alignment.Center,
            ) {
                Symbol(
                    icon,
                    filled = true,
                    size = 24.dp,
                    tint = if (solidFill) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}
