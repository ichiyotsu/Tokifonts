@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.ichiyotsu.tokifonts

import android.graphics.Typeface as AndroidTypeface
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily as ComposeFontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.Typeface as ComposeTypeface
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun LibraryScreen(vm: FontsViewModel, padding: PaddingValues) {
    val catalog = vm.catalog ?: return
    val query = vm.query.trim()
    val sections = catalog.sections.filter { vm.groupId == "all" || it.group == vm.groupId }
    val families = catalog.families.filter { family ->
        (vm.groupId == "all" || family.group == vm.groupId) &&
            (vm.sectionId == "all" || family.section == vm.sectionId) &&
            (query.isEmpty() || family.matches(query))
    }
    Column(Modifier.fillMaxSize()) {
        val bulk = vm.bulk
        bulk?.let {
            BulkProgressCard(
                it,
                onCancel = vm::cancelBulkDownload,
                modifier = Modifier.padding(
                    start = TokiSpacing.pageMargin,
                    end = TokiSpacing.pageMargin,
                    top = padding.calculateTopPadding() + TokiSpacing.sm,
                    bottom = TokiSpacing.sm,
                ),
            )
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = if (bulk != null) {
                // 进度卡已经占了顶栏之下的位置：列表不再重复垫顶栏高度，
                // 否则卡和第一项之间会空出一个顶栏的距离。
                val direction = LocalLayoutDirection.current
                PaddingValues(
                    start = padding.calculateStartPadding(direction) + TokiSpacing.pageMargin,
                    end = padding.calculateEndPadding(direction) + TokiSpacing.pageMargin,
                    top = 0.dp,
                    bottom = padding.calculateBottomPadding() + TokiSpacing.sm,
                )
            } else {
                padding.asPagePadding()
            },
            verticalArrangement = Arrangement.spacedBy(TokiSpacing.lg),
        ) {
        // 搜索输入已搬到左侧浮板（LibrarySearchPanel）：列表这里只按 vm.query 过滤，
        // 不再在列表顶端塞输入框——输入框一出现就把列表往下顶，边打字边看结果时画面跳动。
        item {
            // 分组行：大分类（公司字库 / 品牌主题 / …）已移到顶栏菜单打开的左边栏，
            // 这里只留分组（苹果 / 谷歌 / …）的横向行，边缘淡出。
            val sectionState = rememberLazyListState()
            LazyRow(
                state = sectionState,
                modifier = Modifier.horizontalEdgeFade(
                    showStart = sectionState.canScrollBackward,
                    showEnd = sectionState.canScrollForward,
                ),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    FilterChip(selected = vm.sectionId == "all", onClick = { vm.sectionId = "all" }, label = { Text("全部分组") })
                }
                items(sections, key = { it.id }) { section ->
                    FilterChip(
                        selected = vm.sectionId == section.id,
                        onClick = { vm.sectionId = section.id },
                        label = { Text(section.name) },
                    )
                }
            }
        }
        if (families.isEmpty()) {
            item {
                Text(
                    "没有匹配的字体",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(families, key = { it.id }) { family ->
            FamilyCard(vm, family)
        }
        }
    }
}

private fun FontFamily.matches(query: String): Boolean {
    val haystack = listOf(name, nameEn, alias, summary, credit, tags.joinToString(" "))
        .plus(faces.map { "${it.weightName} ${it.weightLabel} ${it.optical}" })
        .joinToString(" ")
    return haystack.contains(query, ignoreCase = true)
}

/** 搜索建议的两路结果：命中的品牌（分组）与命中的字体家族，分开成组展示。 */
data class SearchSuggestions(val brands: List<FontSection>, val families: List<FontFamily>)

/**
 * 左侧搜索面板的建议计算（纯函数，方便单测）。
 *
 * 只查三处：字体中文名、英文名、所属品牌名——建议是“打字过程中的导航”，
 * 查太宽（简介 / 标签 / 别名）会把列表淹掉；列表本身的过滤仍走 [FontFamily.matches]
 * 的全字段匹配，两边口径故意不同。品牌名命中是双路的：品牌本身进 [SearchSuggestions.brands]
 * （点它跳到该品牌的分组视图），它旗下的字体经品牌名也进 families（点它直达详情）。
 * families 上限 12 套：面板高度有限，超出的部分回到列表里按同一 query 也能看到。
 */
fun searchSuggestions(catalog: Catalog, query: String): SearchSuggestions {
    val q = query.trim()
    if (q.isEmpty()) return SearchSuggestions(emptyList(), emptyList())
    val brands = catalog.sections.filter { it.name.contains(q, ignoreCase = true) }
    val brandNames = catalog.sections.associate { it.id to it.name }
    val families = catalog.families.filter { family ->
        family.name.contains(q, ignoreCase = true) ||
            family.nameEn.contains(q, ignoreCase = true) ||
            brandNames[family.section].orEmpty().contains(q, ignoreCase = true)
    }.take(12)
    return SearchSuggestions(brands, families)
}

/**
 * 左侧搜索浮板的内容：输入框 + 实时建议（品牌组 + 字体组）。
 * 容器（浮板几何、玻璃背板）由 TokiApp 按分类抽屉同款规格给出，这里只出内容。
 * 输入即查：vm.query 一变，列表那边的过滤和这里的建议同步刷新。
 */
@Composable
fun LibrarySearchPanel(vm: FontsViewModel, onClose: () -> Unit) {
    // 打开面板就聚焦输入框并弹键盘：搜索是“点开就打字”的动作，不该再让用户点一下输入框。
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = TokiSpacing.lg, vertical = TokiSpacing.xl),
        verticalArrangement = Arrangement.spacedBy(TokiSpacing.sm),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = vm.query,
                onValueChange = { vm.query = it },
                modifier = Modifier.weight(1f).focusRequester(focusRequester),
                singleLine = true,
                label = { Text("搜索字体、厂商或品牌") },
                shape = RoundedCornerShape(28.dp),
            )
            IconButton(onClick = onClose) { Symbol("close", size = 24.dp) }
        }
        val catalog = vm.catalog
        when {
            // 目录还没加载完：只留输入行，下面什么都不出（加载完组合会自己刷新）。
            catalog == null -> Unit
            vm.query.isBlank() -> Text(
                "输入中文名、英文名或品牌，例如：苹方、PingFang、苹果",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            else -> {
                val suggestions = searchSuggestions(catalog, vm.query)
                if (suggestions.brands.isEmpty() && suggestions.families.isEmpty()) {
                    Text(
                        "没有匹配的字体",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (suggestions.brands.isNotEmpty()) {
                    Text(
                        "品牌",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    suggestions.brands.forEach { brand ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    // 赋值顺序不能反：setGroup 在当前品牌不属于目标分类时
                                    // 会把 sectionId 重置成 "all"，所以先切分类、再指定品牌；
                                    // query 清空，否则回到列表还被这个词过滤着，看不到品牌全量。
                                    vm.setGroup(brand.group)
                                    vm.sectionId = brand.id
                                    vm.query = ""
                                    onClose()
                                }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(brand.name, style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.weight(1f))
                            Text(
                                "${catalog.families.count { it.section == brand.id }} 套",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                if (suggestions.families.isNotEmpty()) {
                    Text(
                        "字体",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    suggestions.families.forEach { family ->
                        val sectionName = catalog.sections.firstOrNull { it.id == family.section }?.name.orEmpty()
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    // query 故意不清：点开详情再返回时，列表仍按这个词过滤，
                                    // 这套字体在结果里的上下文还在。
                                    vm.openFamilyId = family.id
                                    onClose()
                                }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(family.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    // 英文名缺失时只写品牌名，不留一个悬空的分隔符。
                                    if (family.nameEn.isBlank()) sectionName else "${family.nameEn} · $sectionName",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FamilyCard(vm: FontsViewModel, family: FontFamily) {
    // 预览用“已下载优先”的 face：在详情页下了别的字重，列表也要拿那个文件的字形来显示；
    // 旧逻辑只认 initialFace，下了非默认 face 时列表预览永远是系统字体，等于没按字体文件显示。
    val preview = vm.previewFace(family)
    val downloadTarget = family.initialFace()
    val ready = family.faces.count { vm.status(it.id) is FaceStatus.Ready }
    val previewReady = preview?.let { vm.status(it.id) is FaceStatus.Ready } ?: false
    var typeface by remember(preview?.id) { mutableStateOf(preview?.let { vm.cachedTypeface(it, null) }) }
    LaunchedEffect(preview?.id, previewReady) {
        typeface = if (previewReady) preview?.let { vm.typefaceFor(it, null) } else null
    }
    Surface(
        onClick = { vm.openFamilyId = family.id },
        shape = TokiCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(TokiSpacing.xl), verticalArrangement = Arrangement.spacedBy(TokiSpacing.sm)) {
            Text(
                family.name,
                style = MaterialTheme.typography.titleLarge,
            )
            Surface(shape = TokiCardShape, color = MaterialTheme.colorScheme.surfaceContainerHighest) {
                val loaded = typeface
                Text(
                    text = vm.previewFor(family.id).lineSequence().firstOrNull().orEmpty().ifBlank { DEFAULT_PREVIEW },
                    modifier = Modifier.fillMaxWidth().padding(TokiSpacing.lg),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontFamily = loaded?.let { ComposeFontFamily(ComposeTypeface(it)) },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            // 卡片只留下载：字体名只写中文名（不重复写英文名），
            // 文件数合到下载按钮右边，写成“已下载 n/全部”。
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!previewReady && downloadTarget != null) {
                    Button(onClick = { vm.download(downloadTarget) }) { Text("下载预览字体") }
                }
                if (family.faces.isNotEmpty()) {
                    Text(
                        "已下载 $ready/${family.faces.size}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
fun FontDetail(vm: FontsViewModel, familyId: String, padding: PaddingValues) {
    val context = LocalContext.current
    val catalog = vm.catalog ?: return
    val family = catalog.family(familyId) ?: return
    var selectedId by remember(family.id) { mutableStateOf(family.initialFace()?.id) }
    val selected = family.faces.firstOrNull { it.id == selectedId } ?: family.initialFace()
    var previewSize by remember(family.id) { mutableIntStateOf(32) }
    var axis by remember(selected?.id) { mutableFloatStateOf((selected?.weight ?: 400).toFloat()) }
    val state = selected?.let { vm.status(it.id) } ?: FaceStatus.Absent
    var typeface by remember(selected?.id) {
        mutableStateOf(selected?.let { vm.cachedTypeface(it, null) })
    }
    val selectedReady = state is FaceStatus.Ready
    LaunchedEffect(selected?.id, axis, selectedReady) {
        val face = selected ?: return@LaunchedEffect
        // 非 Ready 时必须把 typeface 清空：旧逻辑只在 Ready 时赋值，删掉本地文件后
        // 本地状态还攥着旧 Typeface 对象，预览会继续拿已删字体的字形充数。
        typeface = if (selectedReady) vm.typefaceFor(face, if (face.variable) axis.toInt() else null) else null
    }
    LaunchedEffect(selected?.id) {
        val face = selected ?: return@LaunchedEffect
        // 自动下载只在 Wi-Fi 下触发：移动数据下不静默耗流量，用户点卡片上的“下载”再下。
        if (face.bytes in 1..AUTO_PREVIEW_BYTES && vm.status(face.id) is FaceStatus.Absent && isWifiConnected(context)) vm.download(face)
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(padding.asPagePadding()),
        verticalArrangement = Arrangement.spacedBy(TokiSpacing.lg),
    ) {
        PreviewEditor(vm, family.id, typeface, previewSize)
        if (selected == null) {
            Text(family.statusDetail.ifBlank { "这个名字还没有字体文件。" }, style = MaterialTheme.typography.bodyMedium)
        } else {
            Text("字号 ${previewSize}px", style = MaterialTheme.typography.titleMedium)
            Slider(value = previewSize.toFloat(), onValueChange = { previewSize = it.toInt() }, valueRange = 18f..72f)
            if (selected.variable) {
                Text("可变字重 ${axis.toInt()}", style = MaterialTheme.typography.titleMedium)
                Slider(value = axis, onValueChange = { axis = it }, valueRange = 100f..900f)
            }
            val opticals = family.faces.map { it.optical to it.opticalLabel }.distinct().filter { it.first.isNotBlank() }
            if (opticals.size > 1) {
                Text("光学尺寸", style = MaterialTheme.typography.titleMedium)
                ChipRow(fadeColor = MaterialTheme.colorScheme.surface) {
                    opticals.forEach { (optical, label) ->
                        FilterChip(
                            selected = selected.optical == optical,
                            onClick = {
                                selectedId = family.faces.firstOrNull {
                                    it.optical == optical && it.weight == selected.weight && it.italic == selected.italic && it.variable == selected.variable
                                }?.id ?: family.faces.first { it.optical == optical }.id
                            },
                            label = { Text(label.ifBlank { optical }) },
                        )
                    }
                }
            }
            val pool = family.faces.filter { selected.optical.isBlank() || it.optical == selected.optical }
            val weights = pool.distinctBy { it.variable to it.weight }.sortedWith(compareBy({ it.variable }, { it.weight }))
            Text("字重", style = MaterialTheme.typography.titleMedium)
            ChipRow(fadeColor = MaterialTheme.colorScheme.surface) {
                weights.forEach { chip ->
                    FilterChip(
                        selected = selected.variable == chip.variable && selected.weight == chip.weight,
                        onClick = {
                            selectedId = (pool.firstOrNull {
                                it.variable == chip.variable && it.weight == chip.weight && it.italic == selected.italic
                            } ?: pool.first { it.variable == chip.variable && it.weight == chip.weight }).id
                        },
                        label = { Text(if (chip.variable) "可变" else chip.weightLabel) },
                    )
                }
                if (pool.any { it.italic }) {
                    val twin = pool.any { it.weight == selected.weight && it.variable == selected.variable && it.italic != selected.italic }
                    FilterChip(
                        selected = selected.italic,
                        onClick = {
                            if (twin) {
                                selectedId = pool.first {
                                    it.weight == selected.weight && it.variable == selected.variable && it.italic != selected.italic
                                }.id
                            }
                        },
                        enabled = twin,
                        label = { Text("斜体") },
                    )
                }
            }
            DownloadBlock(vm, family, selected, state)
        }
        InfoCard("介绍", family.summary)
        InfoCard("许可", family.license)
    }
}

/**
 * 详情页预览卡：点文字进入编辑态，写回即是这套字体单独的预览文字
 * （[FontsViewModel.setFamilyPreview]，与全局预览同一套持久化）；
 * 右下角 × 已按用户决定整个删掉——清空输入框再提交就是恢复全局预览的路子，
 * 框永远不会变空白。查看态仍是原来的字体 / 字号 / 行高渲染。
 */
@Composable
private fun PreviewEditor(vm: FontsViewModel, familyId: String, typeface: AndroidTypeface?, size: Int) {
    val current = vm.previewFor(familyId)
    var editing by remember(familyId) { mutableStateOf(false) }
    var draft by remember(familyId) { mutableStateOf(current) }
    // 外面改了预览文字（比如设置页改了全局预览）时跟上；正在编辑不碰草稿。
    LaunchedEffect(current) {
        if (!editing) draft = current
    }
    val focusRequester = remember(familyId) { FocusRequester() }
    val focusManager = LocalFocusManager.current
    // 失焦提交的守卫：onFocusChanged 进组合时先发一次初始未聚焦态，
    // 必须确认之前聚焦过才算“失焦”；editing 翻转时复位。
    var hadFocus by remember(editing) { mutableStateOf(false) }
    val textStyle = TextStyle(
        fontFamily = typeface?.let { ComposeFontFamily(ComposeTypeface(it)) },
        fontSize = size.sp,
        lineHeight = (size * 1.35f).sp,
        color = MaterialTheme.colorScheme.onSurface,
    )
    // 提交是幂等的：按完成和失焦可能连着触发两次，第二次 editing 已是 false 直接返回。
    fun commit() {
        if (!editing) return
        editing = false
        if (draft.isBlank()) vm.clearFamilyPreview(familyId) else vm.setFamilyPreview(familyId, draft)
    }
    LaunchedEffect(editing) {
        if (editing) focusRequester.requestFocus()
    }
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        if (editing) {
            BasicTextField(
                value = draft,
                onValueChange = { draft = it },
                modifier = Modifier.fillMaxWidth().padding(TokiSpacing.xl)
                    .focusRequester(focusRequester)
                    .onFocusChanged {
                        if (it.hasFocus) hadFocus = true
                        else if (hadFocus) {
                            hadFocus = false
                            commit()
                        }
                    },
                textStyle = textStyle,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { commit(); focusManager.clearFocus() }),
                minLines = 3,
                maxLines = 8,
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                decorationBox = { innerTextField ->
                    if (draft.isEmpty()) {
                        Text(
                            "清空后恢复全局预览",
                            style = textStyle.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
                        )
                    }
                    innerTextField()
                },
            )
        } else {
            Column(
                Modifier.fillMaxWidth().padding(TokiSpacing.xl).clickable { draft = current; editing = true },
                verticalArrangement = Arrangement.spacedBy(TokiSpacing.sm),
            ) {
                Text(
                    text = current,
                    modifier = Modifier.fillMaxWidth(),
                    style = textStyle,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
                // “可点编辑”的提示，顺带说明 × 删掉之后恢复全局预览的办法：清空再提交。
                Text(
                    "轻点文字可编辑，清空后恢复全局预览",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun DownloadBlock(vm: FontsViewModel, family: FontFamily, face: FontFace, state: FaceStatus) {
    // 下载入口：主按钮点开底部面板（FontDownloadSheet），每个字重在面板里单独
    // 下载、看状态和进度（旧的分体按钮 + 多选下拉菜单已被面板取代）。
    // 当前选中的字重正在下载时，主按钮变「取消」（掐这一个），与旧行为一致；
    // 已下载时主按钮右边保留删除 / 打开（针对当前选中字重）。
    var sheetOpen by remember(family.id) { mutableStateOf(false) }
    if (state is FaceStatus.Downloading && state.progress >= 0f) {
        LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth())
    } else if (state is FaceStatus.Downloading || state is FaceStatus.Queued) {
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        Button(
            onClick = {
                when (state) {
                    is FaceStatus.Downloading, FaceStatus.Queued -> vm.cancel(face)
                    else -> sheetOpen = true
                }
            },
            modifier = Modifier.weight(1f).heightIn(min = 56.dp),
            shape = RoundedCornerShape(28.dp),
        ) {
            Text(
                when (state) {
                    is FaceStatus.Downloading, FaceStatus.Queued -> "取消"
                    else -> "下载字体"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
            )
        }
        if (state is FaceStatus.Ready) {
            TextButton(onClick = { vm.delete(face) }) { Text("删除") }
            TextButton(onClick = { vm.openWith(face) }) { Text("打开") }
        }
    }
    if (sheetOpen) {
        FontDownloadSheet(vm, family, face, onDismiss = { sheetOpen = false })
    }
}

/**
 * 详情页的下载面板（底部弹出）：同一套字体的每个字重一行，各自下载、各自看状态。
 * 行内状态直接读 ViewModel 的 downloads——下载状态在 ViewModel 级，关掉面板、
 * 切到别的页面，下载都在后台继续；顶栏右端同时会出现「下载中」钮可以跳回来。
 * 下载中在对应行下方出进度条；到 100%（Ready）显示「完成」，并给出打开所在
 * 文件夹的入口（走 [FontsViewModel.openInFileManager]：文件本体就在公共下载
 * 目录的 TokiFonts 文件夹里，直接打开那个文件夹）。
 * 候选与旧下拉菜单同一口径：按当前选中字重的光学尺寸过滤后按字重去重。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FontDownloadSheet(
    vm: FontsViewModel,
    family: FontFamily,
    selected: FontFace,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState()
    val pool = family.faces.filter { selected.optical.isBlank() || it.optical == selected.optical }
    val weights = pool.distinctBy { it.variable to it.weight }
        .sortedWith(compareBy({ it.variable }, { it.weight }))
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(TokiSpacing.sm),
        ) {
            Text(family.name, style = MaterialTheme.typography.titleLarge)
            Text(
                "每个字重单独下载，关掉面板也会在后台继续。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            weights.forEach { face -> DownloadWeightRow(vm, face) }
        }
    }
}

/** 下载面板里的一行：一个字重的名字、状态（完成 / 下载中百分比 / 失败原因）和它自己的动作。 */
@Composable
private fun DownloadWeightRow(vm: FontsViewModel, face: FontFace) {
    val state = vm.status(face.id)
    Column(Modifier.fillMaxWidth().padding(vertical = TokiSpacing.sm)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    if (face.variable) "可变" else face.weightLabel,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    when (state) {
                        is FaceStatus.Ready -> "完成"
                        is FaceStatus.Downloading ->
                            if (state.progress >= 0f) "下载中 ${(state.progress * 100).toInt()}%" else "正在解压"
                        FaceStatus.Queued -> "排队中"
                        is FaceStatus.Failed -> "下载失败：${state.message}"
                        FaceStatus.Absent -> "未下载 · ${face.bytes.toSizeLabel()}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (state is FaceStatus.Ready) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            when (state) {
                is FaceStatus.Ready -> TextButton(onClick = { vm.openInFileManager(face) }) {
                    Symbol("folder_open", size = 18.dp)
                    Text("打开位置", modifier = Modifier.padding(start = 4.dp))
                }
                is FaceStatus.Downloading, FaceStatus.Queued ->
                    TextButton(onClick = { vm.cancel(face) }) { Text("取消") }
                is FaceStatus.Failed ->
                    TextButton(onClick = { vm.download(face) }) { Text("重试") }
                FaceStatus.Absent ->
                    Button(onClick = { vm.download(face) }) { Text("下载") }
            }
        }
        if (state is FaceStatus.Downloading || state is FaceStatus.Queued) {
            if (state is FaceStatus.Downloading && state.progress >= 0f) {
                LinearProgressIndicator(
                    progress = { state.progress },
                    modifier = Modifier.fillMaxWidth().padding(top = TokiSpacing.sm),
                )
            } else {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(top = TokiSpacing.sm))
            }
        }
    }
}

/**
 * 单行横向内容的边缘淡出：只在对应方向还能继续滚动时淡出该边；
 * 内容放得下时两边都不淡出。
 *
 * 淡出直接画背景色的透明度渐变盖在内容上（TokiUI/MD3E 做法）：
 * 边缘是实色背景色、向内淡到透明，只调透明度，不用 DstIn 遮罩——
 * 遮罩会把同一画布上已画好的页面渐变也一起擦掉，边缘发黑。
 * [color] 取这行所在位置的页面底色：列表顶部是 surfaceContainer，
 * 详情页中部传 surface。
 */
@Composable
private fun Modifier.horizontalEdgeFade(
    showStart: Boolean,
    showEnd: Boolean,
    fadeWidth: Dp = 24.dp,
    color: Color = MaterialTheme.colorScheme.surfaceContainer,
): Modifier =
    drawWithContent {
        drawContent()
        if ((!showStart && !showEnd) || size.width <= 0f) return@drawWithContent
        val fade = fadeWidth.toPx().coerceAtMost(size.width / 2f)
        val fraction = fade / size.width
        val ltr = layoutDirection == LayoutDirection.Ltr
        val fadeStart = if (ltr) showStart else showEnd
        val fadeEnd = if (ltr) showEnd else showStart
        drawRect(
            brush = Brush.horizontalGradient(
                0f to color.copy(alpha = if (fadeStart) 1f else 0f),
                fraction to color.copy(alpha = 0f),
                (1f - fraction) to color.copy(alpha = 0f),
                1f to color.copy(alpha = if (fadeEnd) 1f else 0f),
            ),
        )
    }

@Composable
private fun Modifier.horizontalEdgeFade(
    scroll: ScrollState,
    fadeWidth: Dp = 24.dp,
    color: Color = MaterialTheme.colorScheme.surfaceContainer,
): Modifier =
    horizontalEdgeFade(showStart = scroll.value > 0, showEnd = scroll.value < scroll.maxValue, fadeWidth = fadeWidth, color = color)

@Composable
private fun ChipRow(fadeColor: Color = MaterialTheme.colorScheme.surfaceContainer, content: @Composable () -> Unit) {
    val scroll = rememberScrollState()
    Row(
        Modifier.horizontalScroll(scroll).horizontalEdgeFade(scroll, color = fadeColor),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) { content() }
}

@Composable
private fun InfoCard(title: String, body: String) {
    Surface(shape = TokiCardShape, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(TokiSpacing.xl), verticalArrangement = Arrangement.spacedBy(TokiSpacing.sm)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(body, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/**
 * 字体页的左边栏内容：大分类（公司字库 / 品牌主题 / 城市主题 / 社区贡献）
 * 由顶栏的三条线打开；点一项就切分类并关抽屉。
 * 分组（苹果 / 谷歌 / …）仍留在页面里横向滚动，不进抽屉。
 * 容器不在这里：外层按 TokiNote 的悬浮模糊设计给一块浮板（见 TokiApp），
 * 这里只出内容，不贴边、不占满高。
 */
@Composable
fun LibraryDrawerContent(vm: FontsViewModel, onClose: () -> Unit) {
    val catalog = vm.catalog
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(vertical = TokiSpacing.xl),
        verticalArrangement = Arrangement.spacedBy(TokiSpacing.sm),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(start = 24.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("分类", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.weight(1f))
            TokiLongPressLabel("关闭") {
                IconButton(onClick = onClose) { Symbol("close", size = 24.dp) }
            }
        }
        // 对齐算术（不用 NavigationDrawerItem 的原因也在此）：M3 的 DrawerItem 自带内部
        // 左边距，label 起点比「分类」标题更靠右，两者左缘永远对不齐，所以改手写行自己算：
        // 标题行左 padding 24dp → 标题左缘在 24dp；
        // 条目外层行 padding 8dp + 内层胶囊水平 padding 16dp = 24dp → label 左缘同为 24dp；
        // 计数贴胶囊内行尾，右缘 = 宽 −(8+16) = 宽−24dp。
        // 关闭键与计数的对齐（真机反馈：× 看起来和数字不在一条线上）：IconButton 是
        // 48dp 盒、24dp 字形居中，字形右缘比盒右缘内缩 12dp——标题行右 padding 因此
        // 用 12dp 而不是 24dp，× 字形右缘 = 宽 −12 −12 = 宽−24dp，与计数右缘同线；
        // 标题行 min 高 52dp 与条目行同高（条目 = 上下 14dp + 文字 24dp），× 与计数
        // 都落在各自行的垂直中线（26dp）上。
        // Column 本身因此不设水平 padding，全部边距由每行自己承担。
        LibraryDrawerRow(
            label = "全部",
            count = catalog?.families?.size ?: 0,
            selected = vm.groupId == "all",
            onClick = { vm.setGroup("all"); onClose() },
        )
        catalog?.groups?.forEach { group ->
            LibraryDrawerRow(
                label = group.name,
                count = catalog.families.count { it.group == group.id },
                selected = vm.groupId == group.id,
                onClick = { vm.setGroup(group.id); onClose() },
            )
        }
    }
}

/** 分类抽屉的一行：全圆角胶囊选中态 + 名称 / 计数同行两端，几何见 [LibraryDrawerContent] 的对齐注释。 */
@Composable
private fun LibraryDrawerRow(label: String, count: Int, selected: Boolean, onClick: () -> Unit) {
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(percent = 50))
                .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = MaterialTheme.typography.titleMedium, color = contentColor)
            Spacer(Modifier.weight(1f))
            Text("$count", style = MaterialTheme.typography.labelLarge, color = contentColor)
        }
    }
}
