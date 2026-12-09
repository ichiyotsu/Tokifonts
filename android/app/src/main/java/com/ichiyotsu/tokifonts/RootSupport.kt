package com.ichiyotsu.tokifonts

/**
 * Root 页的三引擎支持数据与匹配逻辑（纯逻辑，可单测）。
 *
 * 数据来源（零编造口径，与清单一致）：
 * - `~/workspace/your_files/三引擎模块支持清单.md`（2026-12-07 按机型整理的三引擎清单），
 *   其底层来源是 Main 线 InstallSolutions.kt 的 ToolModelSupport 与本仓库
 *   FirmwareSupport / docs/firmware-support.json；
 * - 研究报告 `~/workspace/work/multi-exploit-study/REPORT.md` 的引擎口径。
 * 条目只从上述来源转录；来源没写的组合一律「暂无公开数据」，匹配 fail-closed。
 *
 * 等级语义：
 * - [SupportLevel.TESTED]：项目清单/实测记录在案（●）；
 * - [SupportLevel.COMMUNITY]：社区实测条目，token 带 -CE* 后缀（◐ 的社区部分）；
 * - [SupportLevel.ARCHIVE]：仅机型 / 档案级——有条目但无逐固件实测（◐）；
 * - [SupportLevel.NONE]：无条目。
 *
 * GhostSam 的上游仓库为 snothin/ghostsam（用户 2026-12-08 更正）；
 * 本轮 GhostSam 数据仍按 Main 线移植，正在对 snothin 上游复核，后续可能有数据刷新。
 */

/** 三个 root 引擎模块。 */
enum class RootEngine(val cve: String, val displayName: String) {
    E98260("CVE-2026-98260", "98260 · POSIX timer UAF"),
    E43499("CVE-2026-43499", "43499 · GhostLock"),
    E43284("CVE-2026-43284", "43284 · DirtyFrag"),
}

/** 支持等级（由强到弱）。 */
enum class SupportLevel(val label: String) {
    TESTED("实测适配"),
    COMMUNITY("社区实测"),
    ARCHIVE("档案级 · 待真机验证"),
    NONE("暂无公开数据"),
}

/**
 * 一个来源在一个分组行下的一组构建 token。
 * token 保持来源的分组展示格式：短号分组写作 `OneUI9-EZIF`（社区条目带 `-CE*`），
 * 全构建号原样，RootMyGalaxy 系的「构建行」是型号代码（仅机型口径，等级为 ARCHIVE）。
 */
data class SupportGroup(
    val source: String,
    val label: String,
    val tokens: List<String>,
    val level: SupportLevel,
    val note: String = "",
)

/** 一个机型在某个引擎下的国行 / 外版支持条目。 */
data class ModelEntry(
    val name: String,
    val series: String,
    val chinaCodes: List<String>,
    val intlCodes: List<String>,
    val china: List<SupportGroup> = emptyList(),
    val intl: List<SupportGroup> = emptyList(),
    val chinaNote: String = "暂无公开数据",
    val intlNote: String = "暂无公开数据",
) {
    val allCodes: List<String> get() = chinaCodes + intlCodes

    /** 该机型在本引擎下的最佳等级（国行/外版取高）。 */
    val bestLevel: SupportLevel
        get() = (china + intl).maxByOrNull { it.level.ordinal.let { o -> -o } }?.level
            ?: SupportLevel.NONE
}

/** 43284 的 KMI 主轴行（该引擎按 KMI 而不是机型适配）。 */
data class KmiRow(val kmi: String, val moduleFile: String, val status: String, val level: SupportLevel)

/** 一个引擎的全部支持数据。 */
data class EngineSupport(
    val engine: RootEngine,
    val mechanism: String,
    val constraints: String,
    val models: List<ModelEntry>,
    val appendix: List<ModelEntry> = emptyList(),
    val kmiTable: List<KmiRow> = emptyList(),
    val footnote: String = "",
) {
    val allModels: List<ModelEntry> get() = models + appendix

    /**
     * 机型支持页实际列出的机型（用户口径）：本引擎下有任何等级支持
     * （档案级/待验证及以上）的才列；完全无支持（最佳等级为 NONE，
     * 含只有「暂无公开数据」备注的条目）不出现在支持列表里。
     * 仅影响机型支持的展示，匹配判定仍用 [allModels] 全量数据。
     */
    val listedModels: List<ModelEntry> get() = allModels.filter { it.bestLevel != SupportLevel.NONE }
}

/** 固件选择 / 自动匹配的判定结果。 */
data class MatchVerdict(
    val engine: RootEngine,
    val level: SupportLevel,
    val group: SupportGroup?,
    val reason: String,
)

object RootSupport {

    /** CE 脚注（与 Main 线口径一致）。 */
    const val CE_FOOTNOTE = "-CE* 为社区版：由社区实测支持，非官方清单。"

    /** GhostSam 上游归属（用户 2026-12-08 更正为 snothin/ghostsam）。 */
    const val GHOSTSAM_REPO = "snothin/ghostsam"

    val ENGINES: List<EngineSupport> = listOf(SUPPORT_98260, SUPPORT_43499, SUPPORT_43284)

    fun support(engine: RootEngine): EngineSupport = ENGINES.first { it.engine == engine }

    /**
     * 从内核 release 串里取构建号：Samsung 串形如
     * `6.1.162-android14-11-34343818`（构建号在 androidXX-YY- 之后），
     * 另有 `-g<hash>` 后缀形态。取不到返回 null（fail-closed 的输入之一）。
     */
    fun kernelBuildNumber(kernelRelease: String): String? {
        val match = Regex("""android\d+-\d+-g?(\d{5,})""").find(kernelRelease) ?: return null
        return match.groupValues[1]
    }

    /** 内核大版本线，如 `6.1.162-android14-11-…` → `6.1`。 */
    fun kernelLine(kernelRelease: String): String? =
        Regex("""^(\d+)\.(\d+)""").find(kernelRelease)?.let { "${it.groupValues[1]}.${it.groupValues[2]}" }

    /**
     * token 与完整构建号的匹配强度：2 = 构建级命中（全号相等、或短号结尾命中）；
     * 1 = 仅型号代码命中（构建号以型号代码开头——这类 token 只证明机型在册，
     * 命中等级封顶档案级，不能继承分组的实测级）；0 = 不命中。
     */
    private fun tokenMatchKind(token: String, build: String): Int {
        val clean = token.removeSuffix("-CE*").trim()
        if (clean.equals(build, ignoreCase = true)) return 2
        // OneUI 分组 token：OneUI9-EZIF → 短号 EZIF
        val short = clean.substringAfterLast('-')
        if (short.length in 4..6 && short.all { it.isLetterOrDigit() } &&
            build.uppercase().endsWith(short.uppercase())
        ) return 2
        // 型号代码 token（RMG 口径）：构建号以型号代码开头 → 仅机型命中
        if (clean.matches(Regex("""(SM-)?[A-Z]{1,3}\d{3,4}[A-Z0-9]*""")) &&
            build.uppercase().startsWith(clean.removePrefix("SM-").uppercase())
        ) return 1
        return 0
    }

    private fun tokenMatches(token: String, build: String): Boolean = tokenMatchKind(token, build) > 0

    private fun groupHasCe(group: SupportGroup): Boolean =
        group.tokens.any { it.endsWith("-CE*") } || group.level == SupportLevel.COMMUNITY

    /**
     * 固件选择匹配：给定引擎 + 型号代码 + 完整构建号，给出该组合的支持判定。
     * fail-closed：机型不在数据里 → NONE；构建号对不上任何 token → 至多档案级
     * （机型在册但构建未列）并说明原因，绝不抬高等级。
     */
    fun matchChoice(engine: RootEngine, modelCode: String, build: String): MatchVerdict {
        val support = support(engine)
        val code = modelCode.trim().uppercase()
        val fullBuild = build.trim().uppercase()
        val entry = support.allModels.firstOrNull { model ->
            model.allCodes.any { it.uppercase() == code } ||
                (fullBuild.isNotEmpty() && model.allCodes.any {
                    fullBuild.startsWith(it.removePrefix("SM-").uppercase())
                })
        } ?: return MatchVerdict(engine, SupportLevel.NONE, null, "该机型不在 $engine 数据中（暂无公开数据）。")

        val groups = entry.china + entry.intl
        if (groups.isEmpty()) {
            return MatchVerdict(engine, SupportLevel.NONE, null, "「${entry.name}」在 $engine 下暂无公开数据。")
        }
        // 1) token 命中：同一构建可能同时命中社区行与实测行（如 S928B 的 EZJ1），
        // 取所有命中里的最佳等级，不按排列顺序先到先得。仅型号代码命中的行
        // （如 SamTimer「SM-S928B EZIF」里的代码 token）等级封顶档案级。
        fun effectiveLevel(group: SupportGroup): SupportLevel {
            val kind = group.tokens.maxOf { tokenMatchKind(it, fullBuild) }
            if (kind == 1) return SupportLevel.ARCHIVE
            val ce = groupHasCe(group)
            return if (ce && group.level == SupportLevel.TESTED) SupportLevel.COMMUNITY else group.level
        }
        val hits = groups.filter { group -> group.tokens.any { tokenMatches(it, fullBuild) } }
        if (hits.isNotEmpty()) {
            val bestHit = hits.minByOrNull { effectiveLevel(it).ordinal }!!
            val level = effectiveLevel(bestHit)
            return MatchVerdict(
                engine, level, bestHit,
                "构建 $fullBuild 命中「${bestHit.source} · ${bestHit.label}」" +
                    if (level == SupportLevel.ARCHIVE) "（仅机型口径，非逐固件白名单）。" else "。",
            )
        }
        // 2) 机型在册但构建未列：档案级封顶
        val best = groups.maxByOrNull { -it.level.ordinal }!!
        return MatchVerdict(
            engine, SupportLevel.ARCHIVE, null,
            "「${entry.name}」在 $engine 下有条目（最佳 ${best.level.label}），但构建 $fullBuild 未列入任何分组——按 fail-closed 只给档案级，需以实际内核/定标为准。",
        )
    }

    /** 某机型在某引擎下是否含社区（-CE*）条目，机型支持页脚注用。 */
    fun modelHasCe(engine: RootEngine, entry: ModelEntry): Boolean =
        (entry.china + entry.intl).any { groupHasCe(it) }
}

/**
 * 共享机型/固件库的目标 schema 的一行投影：
 * **机型 → 地区代码 → OneUI 版本 → 构建号列表**，每行带引擎来源、等级与限定语。
 *
 * 用户口径（2026-12-08）：机型/地区/固件身份一律走自建机型库
 * （[ModelDatabase] + [ModelFirmware]，已从 Main 完成版整文件移植：全部名单
 * 机型 × 地区代码 × OneUI 6–9.5 真实固件）；Root 页的固件选择直接吃机型库，
 * 机型支持的机型/地区身份也由机型库给定。引擎支持分组（来源/等级/限定语）
 * 仍是清单转录（[RootSupport.ENGINES]），经 [firmwareRows] 投影成同一 schema
 * 渲染/匹配；支持构建号严格以来源为准，绝不由机型库生成。
 */
data class FirmwareRow(
    /** OneUI 版本（如 "9"、"8.5"、"9.5"）；内核/KMI/无版本分组为 null。 */
    val oneUiVersion: String?,
    /** 非 OneUI 分组的原分组行（内核版本 / KMI / 无版本说明）；OneUI 分组为空串。 */
    val groupLabel: String,
    /** 该版本的构建 token 列表（原样，短号化由 UI 按统一格式做）。 */
    val builds: List<String>,
    val source: String,
    val level: SupportLevel,
    val note: String = "",
)

/** 把一个机型条目的某地区分组投影成目标 schema 的行列表。 */
fun RootSupport.firmwareRows(entry: ModelEntry, chinaBlock: Boolean): List<FirmwareRow> {
    val groups = if (chinaBlock) entry.china else entry.intl
    return groups.map { group ->
        val version = if (group.label.startsWith("OneUI")) {
            group.label.removePrefix("OneUI").substringBefore("（").trim().ifBlank { null }
        } else {
            null
        }
        FirmwareRow(
            oneUiVersion = version,
            groupLabel = if (version != null) "" else group.label,
            builds = group.tokens,
            source = group.source,
            level = group.level,
            note = group.note,
        )
    }
}

// ============================ 98260 数据 ============================
// 转录自清单模块一（来源：Root-My-S24 / SamTimer / Time-My-Galaxy / RootMyGalaxyNext 单条档案）。

private fun g(
    source: String, label: String, tokens: String, level: SupportLevel, note: String = "",
) = SupportGroup(source, label, if (tokens.isBlank()) emptyList() else tokens.split(' '), level, note)

private fun m(
    name: String, series: String,
    chinaCodes: String = "", intlCodes: String = "",
    china: List<SupportGroup> = emptyList(), intl: List<SupportGroup> = emptyList(),
    chinaNote: String = "暂无公开数据", intlNote: String = "暂无公开数据",
) = ModelEntry(
    name, series,
    if (chinaCodes.isBlank()) emptyList() else chinaCodes.split(' '),
    if (intlCodes.isBlank()) emptyList() else intlCodes.split(' '),
    china, intl, chinaNote, intlNote,
)

private val SUPPORT_98260 = EngineSupport(
    engine = RootEngine.E98260,
    mechanism = "非 leader 线程 exec() 后 per-thread CPU timer 节点残留形成 UAF，转 pipe 读写原语、伪造 workqueue 调 call_usermodehelper 拉起 root 助手，晚加载 KernelSU。",
    constraints = "按内核构建号定标（同一构建号共用一份 libtimer，构建号变了才走 per-target 目录）；一次开机只能跑一次、失败必须重启再试；必须从 Shizuku shell 域（uid 2000）运行；KernelSU 驱动锁定 3.2.5；上游 6.1 分支 6.1.191 起已修复。",
    models = listOf(
        m("Galaxy S24", "Galaxy S24 系", "SM-S9210", "SM-S921B SM-S921N SM-S921E",
            china = listOf(
                g("Root-My-S24", "OneUI7", "OneUI7-BYH7", SupportLevel.TESTED),
                g("Root-My-S24", "（无版本行）", "S9210ZCS6DZI1", SupportLevel.TESTED),
            ),
            intl = listOf(
                g("SamTimer", "OneUI9", "SM-S921N", SupportLevel.ARCHIVE, "官方口径，无构建号——仅机型 / 档案级"),
                g("Root-My-S24", "OneUI9", "OneUI9-DZIF", SupportLevel.TESTED, "来源条目作「Galaxy S24（国际版）」，未注具体代码"),
                g("Root-My-S24", "OneUI9（社区）", "S921EXXU3DZIF-CE*", SupportLevel.COMMUNITY, "亚太版 SM-S921E"),
            )),
        m("Galaxy S24+", "Galaxy S24 系", "SM-S9260", "SM-S926B",
            china = listOf(
                g("Root-My-S24", "（无版本行）", "S9260ZHS6DZG1", SupportLevel.TESTED, "来源标注为台版固件，型号代码同为 SM-S9260"),
                g("研究报告", "OneUI9", "OneUI9-EZK1", SupportLevel.ARCHIVE, "EZK1 target 已按 boot.img 定标、标注待真机验证——App 数据中尚无 S9260 的 EZK1 条目"),
            ),
            intlNote = "暂无公开数据（本模块来源中无 SM-S926B 条目）"),
        m("Galaxy S24 Ultra", "Galaxy S24 系", "SM-S9280", "SM-S928B",
            china = listOf(
                g("Root-My-S24", "OneUI9", "OneUI9-DZJ3", SupportLevel.TESTED),
                g("Root-My-S24", "OneUI9（社区）", "OneUI9-EZIF-CE* OneUI9-EZJ1-CE*", SupportLevel.COMMUNITY),
                g("Root-My-S24", "OneUI9", "OneUI9-EZIF OneUI9-EZJ1", SupportLevel.TESTED, "来源条目作「港版/国行」"),
                g("Root-My-S24", "（无版本行，国行固件）", "S9280ZCS6DZF2 S9280ZCS6DZH3 S9280ZCS6DZG1 S9280ZCS4CZA1 S9280ZCS4CZB2", SupportLevel.TESTED),
                g("Root-My-S24", "（无版本行，港版/台版固件）", "S9280ZHS6DZE2 S9280ZHS6DZH3 S9280ZHS4CZA1", SupportLevel.TESTED),
            ),
            intl = listOf(
                g("SamTimer", "OneUI9（社区）", "OneUI9-EZJ1-CE* OneUI9-EZK1-CE*", SupportLevel.COMMUNITY, "EZK1 社区版为 SamTimer v1.6.3-ezk1（XDA 帖 4807764 多条成功报告，亦有失败报告）"),
                g("SamTimer", "OneUI8", "SM-S928B EZIF", SupportLevel.TESTED, "EZIF 的 OneUI 版本：fork README 标 OneUI8、社区索引标 OneUI9，按 README 取 OneUI8"),
                g("Root-My-S24", "OneUI9", "OneUI9-EZIF OneUI9-EZJ1 OneUI9-EZJB OneUI9-EZJD", SupportLevel.TESTED),
                g("Root-My-S24", "OneUI8", "OneUI8-CZA1", SupportLevel.TESTED),
                g("Root-My-S24", "OneUI7", "OneUI7-BYD9", SupportLevel.TESTED),
                g("Root-My-S24", "OneUI6.1", "OneUI6.1-AXK5", SupportLevel.TESTED),
            )),
        m("Galaxy S24 FE", "Galaxy S24 系", "", "SM-S721B SM-S721W",
            chinaNote = "暂无公开数据（型号代码未见于来源）",
            intl = listOf(
                g("Root-My-S24", "OneUI9", "OneUI9-EZIF", SupportLevel.TESTED, "欧版 SM-S721B"),
                g("Time-My-Galaxy", "内核 6.1.162-android14-11", "S721BXXUEEZIF S721BXXUFEZJ6", SupportLevel.TESTED),
                g("Time-My-Galaxy", "内核 6.1.162-android14-11", "S721WVLUEEZIF", SupportLevel.TESTED, "SM-S721W"),
            )),
        m("Galaxy S25", "Galaxy S25 系", "SM-S9310", "",
            china = listOf(g("Root-My-S24", "OneUI8.5", "OneUI8.5-CZG1", SupportLevel.TESTED)),
            intlNote = "暂无公开数据（本模块来源中无 S931 外版条目）"),
        m("Galaxy S25+", "Galaxy S25 系", "SM-S9360", "",
            china = listOf(g("Root-My-S24", "OneUI8.5", "OneUI8.5-CZG1", SupportLevel.TESTED)),
            intlNote = "暂无公开数据（本模块来源中无 S936 外版条目）"),
        m("Galaxy S25 Ultra", "Galaxy S25 系", "SM-S9380", "SM-S938U1",
            china = listOf(g("Root-My-S24", "OneUI8.5", "OneUI8.5-CZG1", SupportLevel.TESTED)),
            intl = listOf(
                g("RootMyGalaxyNext（借 98260 路线单条档案）", "内核 6.6.127", "S938U1UEUDDZJB", SupportLevel.ARCHIVE, "feed 原样标注为 CVE-2026-98260 载荷"),
            )),
        m("Galaxy S25 FE", "Galaxy S25 系", "", "SM-S731B SM-S731N SM-S731U1",
            chinaNote = "暂无公开数据（型号代码未见于来源）",
            intl = listOf(
                g("Time-My-Galaxy", "内核 6.1.162-android14-11", "S731BXXU9CZIF S731BXXS9CZJ2 S731BXXUACZJC S731BXXSBCZK3", SupportLevel.TESTED, "SM-S731B"),
                g("Time-My-Galaxy", "内核 6.1.157-android14-11", "S731BXXS8BZG1", SupportLevel.TESTED, "SM-S731B"),
                g("Time-My-Galaxy", "内核 6.1.162-android14-11", "S731NKSU9CZIF", SupportLevel.TESTED, "SM-S731N"),
                g("Time-My-Galaxy", "内核 6.1.157-android14-11", "S731NKSS9BZH2", SupportLevel.TESTED, "SM-S731N"),
                g("Time-My-Galaxy", "内核 6.1.157-android14-11", "S731U1UES7BZF3", SupportLevel.TESTED, "SM-S731U1"),
            )),
        m("Galaxy S25 Edge", "Galaxy S25 系", "SM-S9370", "",
            chinaNote = "暂无公开数据（本模块来源中无条目）",
            intlNote = "暂无公开数据（本模块来源中无条目）"),
        m("Galaxy S26", "Galaxy S26 系", "SM-S9420", ""),
        m("Galaxy S26+", "Galaxy S26 系", "SM-S9470", ""),
        m("Galaxy S26 Ultra", "Galaxy S26 系", "SM-S9480", "SM-S948N",
            intlNote = "暂无公开数据。研究报告注：98260 原始研究曾在韩版 SM-S948N 上演示提权，但其 Android 利用未公开发布——无公开载荷，不计适配"),
        m("Galaxy S26 FE", "Galaxy S26 系",
            chinaNote = "暂无公开数据（型号代码未见于来源）",
            intlNote = "暂无公开数据（型号代码未见于来源）"),
        m("Galaxy Z Fold 7", "Galaxy Z Fold 系", "SM-F9660", "SM-F966B SM-F966U SM-F966U1",
            chinaNote = "暂无公开数据（本模块来源中无条目）",
            intlNote = "暂无公开数据（本模块来源中无条目）"),
        m("Galaxy Z Fold 8", "Galaxy Z Fold 系", "SM-F9710 SM-F9760", "",
            chinaNote = "暂无公开数据（本模块来源中无条目）",
            intlNote = "暂无公开数据（本模块来源中无条目）"),
        m("Galaxy Z Flip 7", "Galaxy Z Flip 系", "SM-F7660", "",
            chinaNote = "暂无公开数据。研究报告注：Flip 7 为 Exynos 2500 平台，RootMyGalaxy 明示不支持，无其他公开链",
            intlNote = "暂无公开数据（型号代码未见于来源；同为 Exynos 平台、无公开链，见国行注）"),
        m("Galaxy Z Flip 8", "Galaxy Z Flip 系",
            chinaNote = "暂无公开数据（型号代码未见于来源，公开渠道无任何该机型的场景数据，内核版本亦无公开记录）",
            intlNote = "暂无公开数据（同左）"),
    ),
    appendix = listOf(
        m("Galaxy A55 5G（亚太版）", "名单外机型（附录）", "", "SM-A556E",
            intl = listOf(
                g("SamTimer", "OneUI9（社区）", "SM-A556E EZJ1-CE*", SupportLevel.COMMUNITY, "社区 port 版「SamTimer-a55x」；原版 SamTimer 在 A556E 上有实测失败记录"),
            )),
        m("Galaxy Z Fold6（国行）", "名单外机型（附录）", "SM-F9580", "",
            china = listOf(
                g("Root-My-S24", "（无版本行）", "共用 DZF2", SupportLevel.TESTED),
                g("Root-My-S24", "（型号坐实，社区）", "SM-F9580", SupportLevel.COMMUNITY),
            )),
        m("Galaxy Z Fold6（港版）", "名单外机型（附录）", "", "SM-F9560",
            intl = listOf(g("Root-My-S24", "（无版本行）", "F9560ZCS4DZH5", SupportLevel.TESTED))),
        m("Galaxy Z Fold6（韩版）", "名单外机型（附录）", "", "SM-F956N",
            intl = listOf(g("Root-My-S24", "（无版本行）", "F956NKSU4EZIH", SupportLevel.TESTED))),
        m("Galaxy Z Flip6（韩版）", "名单外机型（附录）", "", "SM-F741N",
            intl = listOf(g("Root-My-S24", "（无版本行）", "F741NKSS4DZE1", SupportLevel.TESTED))),
        m("Galaxy W25（国行）", "名单外机型（附录）", "SM-W9025", "",
            china = listOf(g("Root-My-S24", "（无版本行）", "W9025ZCS4DZH5 W9025ZCS4DZG3", SupportLevel.TESTED))),
        m("心系天下 W23（国行）", "名单外机型（附录）", "SM-W9023", "",
            china = listOf(g("Root-My-S24", "（无版本行）", "W9023ZCSAIZF1", SupportLevel.TESTED))),
        m("Galaxy A37 5G", "名单外机型（附录）", "", "SM-A376B",
            intl = listOf(
                g("Time-My-Galaxy", "内核 6.1.162-android14-11", "A376BXXS6BZJ1 A376BXXS7BZK1", SupportLevel.ARCHIVE, "未经实测验证"),
                g("Time-My-Galaxy", "内核 6.1.138-android14-11", "A376BXXU1AZB7", SupportLevel.ARCHIVE, "未经实测验证"),
            )),
        m("Galaxy A55 5G", "名单外机型（附录）", "", "SM-A556E SM-A556B",
            intl = listOf(
                g("Time-My-Galaxy", "内核 6.1.162-android14-11", "A556EXXUIEZJ1 A556EXXSJEZK2", SupportLevel.TESTED, "SM-A556E"),
                g("Time-My-Galaxy", "内核 6.1.162-android14-11", "A556BXXSJEZK2", SupportLevel.TESTED, "SM-A556B"),
            )),
        m("Galaxy Tab A9+", "名单外机型（附录）", "", "SM-X210",
            intl = listOf(
                g("Time-My-Galaxy", "内核 6.1.128-android14-11", "X210XXSCEZEB", SupportLevel.ARCHIVE, "未经实测验证"),
            )),
        m("Galaxy Tab A11+ 5G", "名单外机型（附录）", "", "SM-X236B",
            intl = listOf(
                g("Time-My-Galaxy", "内核 6.1.162-android14-11", "X236BXXU7CZK7", SupportLevel.TESTED),
                g("Time-My-Galaxy", "内核 6.1.145-android14-11", "X236BXXS7BZI3", SupportLevel.TESTED),
            )),
    ),
    footnote = "Root-My-S24 本身是双引擎工具：其 43499 引擎负责 S24 系 6.1.145 及更早固件，98260 引擎负责 6.1.162 / OneUI9 线。本表无 OneUI 版本行的全构建号行按研究报告口径属其 43499 引擎范围，此处按 App 数据原样呈现。",
)

// ============================ 43499 数据 ============================
// 转录自清单模块二（来源：RootMyGalaxy / RootMyGalaxyNext / RootMyGalaxyUltra /
// GhostSam（上游 snothin/ghostsam）/ Root-My-S24 43499 引擎交叉行）。
// 口径：RootMyGalaxy 系分组行统一为「内核 {版本}」、构建行是型号代码（仅机型口径，ARCHIVE）；
// GhostSam 的 builds 仅作展示、粗粒度匹配（TESTED，命中即按其构建表）。

private const val GS_S26_CN =
    "S9420ZCS2AZE1 S9420ZCS3AZF1 S9420ZCS4AZH3 S9420ZCS4AZI1 S9420ZCU1AZCG S9420ZHS2AZE1 S9420ZHS3AZF1 S9420ZHS4AZH3 S9420ZHU1AZCF"
private const val GS_S26_INTL =
    "S942BXXS1AZC7 S942BXXS2AZE2 S942BXXS3AZF1 S942BXXS3AZF4 S942BXXS4AZG5 S942BXXS4AZHA S942BXXS4BZIG S942BXXU1AZCF S942BXXU2AZDE S942NKSS1AZC7 S942NKSS2AZE1 S942NKSS3AZF1 S942NKSS4AZG5 S942NKSS4AZHA S942NKSU1AZCF S942NKSU2AZDE S942NKSU4BZI6 S942QOPS1AZF2 S942QOPS1AZH9 S942QOPU1AZDE S942U1UES1AZC7 S942U1UES2AZE1 S942U1UES3AZF1 S942U1UES4AZG3 S942U1UES4AZH5 S942U1UEU1AZCF S942U1UEU2AZDE S942USQS1AZC8 S942USQS2AZE1 S942USQS3AZF1 S942USQS4AZG3 S942USQS4AZH5 S942USQU1AZCF S942USQU2AZDI S942USQU4BZID S942WVLS1AZC7 S942WVLS2AZE1 S942WVLS3AZF1 S942WVLS4AZG3 S942WVLS4AZH5 S942WVLU1AZCF S942WVLU2AZDE S942ZSCS1AZF2 S942ZSCS1AZH9"
private const val GS_S26P_CN =
    "S9470ZCS2AZE1 S9470ZCS3AZF1 S9470ZCS4AZH3 S9470ZCS4AZI1 S9470ZCU1AZCG S9470ZHS2AZE1 S9470ZHS3AZF1 S9470ZHS4AZH3 S9470ZHU1AZCF"
private const val GS_S26P_INTL =
    "S947BXXS1AZC7 S947BXXS2AZE2 S947BXXS3AZF1 S947BXXS3AZF4 S947BXXS4AZG5 S947BXXS4AZHA S947BXXU1AZCF S947BXXU2AZDE S947NKSS1AZC7 S947NKSS2AZE1 S947NKSS3AZF1 S947NKSS4AZG5 S947NKSS4AZHA S947NKSU1AZCF S947NKSU2AZDE S947NKSU4BZI6 S947QOPS1AZF2 S947QOPS1AZH9 S947QOPU1AZDE S947U1UES1AZC7 S947U1UES2AZE1 S947U1UES3AZF1 S947U1UES4AZG3 S947U1UES4AZH5 S947U1UEU1AZCF S947U1UEU2AZDE S947USQS1AZC7 S947USQS2AZE1 S947USQS3AZF1 S947USQS4AZG3 S947USQS4AZH5 S947USQU1AZCF S947USQU2AZDI S947USQU4BZID S947WVLS1AZC7 S947WVLS2AZE1 S947WVLS3AZF1 S947WVLS4AZG3 S947WVLS4AZH5 S947WVLU1AZCF S947WVLU2AZDE S947ZSCS1AZF2 S947ZSCS1AZH9"
private const val GS_S26U_CN =
    "S9480ZCS2AZE1 S9480ZCS3AZF1 S9480ZCS4AZG1 S9480ZCS4AZHL S9480ZCS4AZI1 S9480ZCU1AZCG S9480ZHS2AZE1 S9480ZHS3AZF1 S9480ZHS4AZHL S9480ZHU1AZCF"
private const val GS_S26U_INTL =
    "S948BXXS1AZC7 S948BXXS2AZE2 S948BXXS2AZE3 S948BXXS3AZF1 S948BXXS3AZF4 S948BXXS4AZG6 S948BXXS4AZHL S948BXXS4AZHM S948BXXU1AZCF S948CONS1AZF2 S948CONS1AZHL S948NKSS1AZC7 S948NKSS2AZE1 S948NKSS3AZF1 S948NKSS4AZG3 S948NKSU1AZCF S948NKSU2AZDE S948NKSU4AZHJ S948NKSU4BZI6 S948QOPS1AZF2 S948QOPS1AZHL S948QOPU1AZDE S948U1UES1AZC7 S948U1UES2AZE1 S948U1UES3AZF1 S948U1UES4AZG3 S948U1UES4AZHL S948U1UEU1AZCF S948U1UEU2AZDE S948USQS2AZE1 S948USQS3AZF1 S948USQS4AZG3 S948USQS4AZHL S948USQU1AZCF S948USQU2AZDI S948USQU4BZID S948WVLS1AZC7 S948WVLS2AZE1 S948WVLS3AZF1 S948WVLS4AZG3 S948WVLS4AZHL S948WVLU1AZCF S948WVLU2AZDE S948ZSCS1AZF2 S948ZSCS1AZHL"
private const val GS_FOLD8_CN =
    "F9710ZCS2AZH8 F9710ZCU1AZFW F9710ZCU1AZGI F9710ZCU3AZI9 F9710ZSS2AZH7 F9710ZSU1AZFX F9710ZSU1AZGI F9710ZSU3AZI5 F9760ZCS2AZH8 F9760ZCU1AZFW F9760ZCU1AZGI F9760ZCU3AZI9 F9760ZSS2AZH7 F9760ZSU1AZFX F9760ZSU1AZGI F9760ZSU3AZI5"
private const val GS_FOLD8_INTL =
    "F971BXXS2AZH7 F971BXXU1AZFW F971BXXU1AZGI F971BXXU3AZI5 F971NKSS2AZH7 F971NKSU1AZFW F971NKSU1AZGI F971NKSU3AZI5 F971QOPS1AZH7 F971QOPU1AZFW F971QOPU1AZGI F971U1UES2AZH7 F971U1UEU1AZFW F971U1UEU1AZGI F971U1UEU3AZI5 F971U1UEU3AZI8 F971USQS2AZH7 F971USQS2AZH8 F971USQU1AZFW F971USQU1AZGI F971USQU3AZI5 F971USQU3AZI8 F971WVLS2AZH7 F971WVLU1AZFW F971WVLU1AZGJ F971WVLU3AZI5 F971ZSCS1AZH7 F971ZSCU1AZFW F971ZSCU1AZGI F976BXXS2AZH7 F976BXXU1AZFW F976BXXU1AZGI F976BXXU3AZI5 F976NKSS2AZH7 F976NKSU1AZFW F976NKSU1AZGI F976NKSU3AZI5 F976QOPS1AZH7 F976QOPU1AZFW F976QOPU1AZGI F976U1UES2AZH7 F976U1UEU1AZFW F976U1UEU1AZGI F976U1UEU3AZI5 F976U1UEU3AZI8 F976USQS2AZH7 F976USQU1AZFW F976USQU1AZGI F976USQU3AZI5 F976USQU3AZI8 F976WVLS2AZH7 F976WVLU1AZFW F976WVLU1AZGI F976WVLU3AZI5 F976ZSCS1AZH7 F976ZSCU1AZFW F976ZSCU1AZGI"
private const val GS_S22 =
    "S9010ZCSAGZB4 S9010ZCSBGZH3 S9010ZHSAGZB4 S9010ZHSBGZH3 S901BXXSNGZD7 S901BXXSOGZH3 S901EXXSDGZB6 S901EXXSEGZE3 S901EXXSEGZF1 S901EXXSEGZH4 S901NKSS8GZB2 S901NKSS9GZE5 S901NKSS9GZH3 S901U1UES9GZB4 S901U1UESAGZF3 S901U1UESAGZH3 S901USQS9GZB4 S901USQSAGZF3 S901USQSAGZH3 S901WVLS9GZB6 S901WVLSAGZE3 S901WVLSAGZH3"
private const val GS_S22P =
    "S9060ZCSAGZB4 S9060ZCSBGZH3 S9060ZHSAGZB4 S9060ZHSBGZH3 S906BXXSNGZD7 S906BXXSOGZH3 S906EXXSDGZB6 S906EXXSEGZF1 S906EXXSEGZH4 S906NKSS8GZB2 S906NKSS9GZE5 S906NKSS9GZH3 S906U1UES9GZB4 S906U1UESAGZF3 S906U1UESAGZH3 S906USQS9GZB4 S906USQSAGZF3 S906USQSAGZH3 S906WVLS9GZB6 S906WVLSAGZE3 S906WVLSAGZH3"
private const val GS_S22U =
    "S9080ZCSAGZB4 S9080ZCSBGZE3 S9080ZCSBGZH3 S9080ZHSAGZB4 S9080ZHSBGZH3 S908BXXSNGZD7 S908BXXSOGZH3 S908EXXSDGZB6 S908EXXSEGZE3 S908EXXSEGZF1 S908EXXSEGZH4 S908NKSS8GZB2 S908NKSS9GZE5 S908NKSS9GZH3 S908U1UES9GZB4 S908U1UESAGZF3 S908U1UESAGZH3 S908USQS9GZB4 S908USQSAGZF3 S908USQSAGZH3 S908WVLS9GZB6 S908WVLSAGZE3 S908WVLSAGZH3"

private val SUPPORT_43499 = EngineSupport(
    engine = RootEngine.E43499,
    mechanism = "rtmutex/futex PI 清理路径的 UAF 竞态，一次受控 8 字节内核写扩展为任意内核读写，伪造 work_struct 走 call_usermodehelper 以 init 凭据拉起助手，ksud 以 bind-mount 方式过 DEFEX。",
    constraints = "竞态型，重试与偶发 panic 是常态；GhostSam 的 GhostLock 链运行中会重启一次设备再完成晚加载；未知机型/构建组合 fail-closed；三星 SMR Oct-2026 已修复（三个引擎里补得最早）。本轮在 App 内仅做匹配与数据展示，执行链待接入。",
    models = listOf(
        m("Galaxy S24", "Galaxy S24 系", "SM-S9210", "SM-S921B SM-S921N",
            china = listOf(
                g("Root-My-S24（43499 引擎口径）", "（无版本行）/ OneUI7", "S9210ZCS6DZI1 OneUI7-BYH7", SupportLevel.TESTED),
            ),
            intl = listOf(
                g("RootMyGalaxy（Next 同载）", "内核 6.1.157", "SM-S921B", SupportLevel.ARCHIVE, "构建 S921BXXSFDZE1；仅机型口径"),
                g("RootMyGalaxy（Next 同载）", "内核 6.1.157", "SM-S921N", SupportLevel.ARCHIVE, "构建 S921NKSSFDZF3；仅机型口径"),
            )),
        m("Galaxy S24+", "Galaxy S24 系", "SM-S9260", "SM-S926B",
            china = listOf(
                g("Root-My-S24（43499 引擎口径）", "（无版本行）", "S9260ZHS6DZG1", SupportLevel.TESTED, "来源标注为台版固件，型号代码同为 SM-S9260"),
            ),
            intl = listOf(
                g("RootMyGalaxy（Next 同载）", "内核 6.1.157", "SM-S926B", SupportLevel.ARCHIVE, "仅机型口径"),
            )),
        m("Galaxy S24 Ultra", "Galaxy S24 系", "SM-S9280", "SM-S928B SM-S928U1 SM-S928W",
            china = listOf(
                g("RootMyGalaxy（Next 同载）", "内核 6.1.145", "SM-S9280", SupportLevel.ARCHIVE, "仅机型口径"),
                g("Root-My-S24（43499 引擎口径）", "（无版本行）", "S9280ZCS6DZF2 S9280ZCS6DZH3 S9280ZCS6DZG1 S9280ZCS4CZA1 S9280ZCS4CZB2 S9280ZHS6DZE2 S9280ZHS6DZH3 S9280ZHS4CZA1", SupportLevel.TESTED, "含港版/台版固件行"),
            ),
            intl = listOf(
                g("RootMyGalaxy（Next 同载）", "内核 6.1.145", "SM-S928B", SupportLevel.ARCHIVE, "International；仅机型口径"),
                g("RootMyGalaxy（Next 同载）", "内核 6.1.145", "SM-S928U1 SM-S928W", SupportLevel.ARCHIVE, "仅机型口径"),
                g("Root-My-S24（43499 引擎口径）", "OneUI8 / OneUI7 / OneUI6.1", "OneUI8-CZA1 OneUI7-BYD9 OneUI6.1-AXK5", SupportLevel.TESTED, "均 SM-S928B"),
            )),
        m("Galaxy S24 FE", "Galaxy S24 系", "", "SM-S721B",
            chinaNote = "暂无公开数据（型号代码未见于来源）",
            intl = listOf(
                g("RootMyGalaxy（Next 同载）", "内核 6.1.157", "SM-S721B", SupportLevel.ARCHIVE, "仅机型口径"),
            )),
        m("Galaxy S25", "Galaxy S25 系", "SM-S9310", "SM-S931B SM-S931N SM-S931Q SM-S931U SM-S931U1 SM-S931W SM-S931Z SC-51F SCG31",
            china = listOf(
                g("RootMyGalaxy（Next 同载）", "内核 6.6.98", "SM-S9310", SupportLevel.ARCHIVE, "S25 series 合并条目；仅机型口径"),
                g("RootMyGalaxy", "内核 6.6.98（社区）", "S9310ZHUBCZF1-CE*", SupportLevel.COMMUNITY, "成功报告同时称多次重启后失效"),
                g("Root-My-S24（43499 引擎口径）", "OneUI8.5", "OneUI8.5-CZG1", SupportLevel.TESTED),
            ),
            intl = listOf(
                g("RootMyGalaxy（Next 同载）", "内核 6.6.98", "SM-S931B SM-S931N SM-S931Q SM-S931U SM-S931U1 SM-S931W SM-S931Z SC-51F SCG31", SupportLevel.ARCHIVE, "仅机型口径"),
            )),
        m("Galaxy S25+", "Galaxy S25 系", "SM-S9360", "SM-S936B SM-S936N SM-S936U SM-S936U1 SM-S936W",
            china = listOf(
                g("RootMyGalaxy（Next 同载）", "内核 6.6.98", "SM-S9360", SupportLevel.ARCHIVE, "仅机型口径"),
                g("RootMyGalaxy", "内核 6.6.98（社区）", "S9360ZCSCCZG1-CE*", SupportLevel.COMMUNITY),
                g("Root-My-S24（43499 引擎口径）", "OneUI8.5", "OneUI8.5-CZG1", SupportLevel.TESTED),
            ),
            intl = listOf(
                g("RootMyGalaxy（Next 同载）", "内核 6.6.98", "SM-S936B SM-S936N SM-S936U SM-S936U1 SM-S936W", SupportLevel.ARCHIVE, "仅机型口径"),
            )),
        m("Galaxy S25 Ultra", "Galaxy S25 系", "SM-S9380", "SM-S938B SM-S938N SM-S938Q SM-S938U SM-S938U1 SM-S938W SM-S938Z SC-52F SCG32",
            china = listOf(
                g("RootMyGalaxy（Next 同载）", "内核 6.6.98", "SM-S9380", SupportLevel.ARCHIVE, "S25 series 合并条目；仅机型口径"),
                g("Root-My-S24（43499 引擎口径）", "OneUI8.5", "OneUI8.5-CZG1", SupportLevel.TESTED),
            ),
            intl = listOf(
                g("RootMyGalaxy（Next 同载）", "内核 6.6.98", "SM-S938B SM-S938N SM-S938Q SM-S938U SM-S938U1 SM-S938W SM-S938Z SC-52F SCG32", SupportLevel.ARCHIVE, "仅机型口径"),
                g("RootMyGalaxyNext（独有）", "内核 6.6.98", "SM-S938U1", SupportLevel.ARCHIVE, "6.6.98 的口味测试载荷"),
                g("RootMyGalaxyNext（独有）", "内核 6.6.127", "SM-S938U1", SupportLevel.ARCHIVE, "US；注：其 S938U1UEUDDZJB 条目按 feed 实为 98260 载荷，已在 98260 模块单列"),
            )),
        m("Galaxy S25 FE", "Galaxy S25 系", "", "SM-S731B SM-S731N SM-S731U1",
            chinaNote = "暂无公开数据（型号代码未见于来源）",
            intlNote = "暂无公开数据（本模块来源中无条目）"),
        m("Galaxy S25 Edge", "Galaxy S25 系", "SM-S9370", "SM-S937B SM-S937N SM-S937U SM-S937U1 SM-S937W",
            china = listOf(
                g("RootMyGalaxy（Next 同载）", "内核 6.6.98", "SM-S9370", SupportLevel.ARCHIVE, "仅机型口径"),
            ),
            intl = listOf(
                g("RootMyGalaxy（Next 同载）", "内核 6.6.98", "SM-S937B SM-S937N SM-S937U SM-S937U1 SM-S937W", SupportLevel.ARCHIVE, "仅机型口径"),
            )),
        m("Galaxy S26", "Galaxy S26 系", "SM-S9420", "SM-S942B SM-S942C SM-S942N SM-S942Q SM-S942U SM-S942U1 SM-S942W SM-S942Z",
            china = listOf(
                g("GhostSam", "KMI android16-6.12", GS_S26_CN, SupportLevel.TESTED, "GhostLock 链；builds 仅作展示、粗粒度匹配"),
            ),
            intl = listOf(
                g("GhostSam", "KMI android16-6.12", GS_S26_INTL, SupportLevel.TESTED, "GhostLock 链；builds 仅作展示、粗粒度匹配"),
            )),
        m("Galaxy S26+", "Galaxy S26 系", "SM-S9470", "SM-S947B SM-S947C SM-S947N SM-S947Q SM-S947U SM-S947U1 SM-S947W SM-S947Z",
            china = listOf(
                g("GhostSam", "KMI android16-6.12", GS_S26P_CN, SupportLevel.TESTED, "GhostLock 链；builds 仅作展示、粗粒度匹配"),
            ),
            intl = listOf(
                g("GhostSam", "KMI android16-6.12", GS_S26P_INTL, SupportLevel.TESTED, "GhostLock 链；builds 仅作展示、粗粒度匹配"),
            )),
        m("Galaxy S26 Ultra", "Galaxy S26 系", "SM-S9480", "SM-S948B SM-S948C SM-S948N SM-S948Q SM-S948U SM-S948U1 SM-S948W SM-S948Z SC-53G SCG37",
            china = listOf(
                g("GhostSam", "KMI android16-6.12", GS_S26U_CN, SupportLevel.TESTED, "GhostLock 链；builds 仅作展示、粗粒度匹配"),
                g("RootMyGalaxyUltra", "内核 6.12（android16 GKI）", "SM-S9480", SupportLevel.ARCHIVE, "在家族规则识别名单内——仅机型 / 档案级"),
            ),
            intl = listOf(
                g("GhostSam", "KMI android16-6.12", GS_S26U_INTL, SupportLevel.TESTED, "GhostLock 链；builds 仅作展示、粗粒度匹配"),
                g("RootMyGalaxyUltra", "OneUI9.5", "OneUI9.5-ZZKN OneUI9.5-ZZKU", SupportLevel.TESTED, "S948BXXU6ZZKN S948BXXU6ZZKU"),
                g("RootMyGalaxyUltra", "GhostLock 精确匹配", "S948BXXS4AZHL", SupportLevel.TESTED),
                g("RootMyGalaxyUltra", "（无版本行）", "S948BXXS4BZIG S948BXXU5BZJA", SupportLevel.TESTED),
                g("RootMyGalaxyUltra", "内核 6.12.69-android16-6", "S948NKSS6BZK1", SupportLevel.TESTED, "韩版 SM-S948N"),
                g("RootMyGalaxyUltra", "内核 6.12.69-android16-6（社区）", "S948NKSS4BZIG-CE*", SupportLevel.COMMUNITY, "韩版，二手转述证据"),
                g("RootMyGalaxyUltra", "内核 6.12（android16 GKI）", "SM-S948B SM-S948U SM-S948U1 SM-S948W SM-S948N SC-53G SCG37", SupportLevel.ARCHIVE, "家族规则识别——仅机型 / 档案级"),
            )),
        m("Galaxy S26 FE", "Galaxy S26 系",
            chinaNote = "暂无公开数据（型号代码未见于来源）",
            intlNote = "暂无公开数据（型号代码未见于来源）"),
        m("Galaxy Z Fold 7", "Galaxy Z Fold 系", "SM-F9660", "SM-F966B SM-F966U SM-F966U1",
            chinaNote = "暂无公开数据（App 数据中无条目）。研究报告注：RootMyS24 移植清单含 Fold 7 国行 43499，未标实测",
            intl = listOf(
                g("RootMyGalaxy（Next 同载）", "内核 6.6.98", "SM-F966U SM-F966U1", SupportLevel.ARCHIVE, "仅机型口径"),
                g("RootMyGalaxy（Next 同载）", "内核 6.6.98", "SM-F966U", SupportLevel.ARCHIVE, "构建 BZG3；仅机型口径"),
                g("RootMyGalaxy（Next 同载）", "内核 6.6.98", "SM-F966B", SupportLevel.ARCHIVE, "仅机型口径"),
                g("RootMyGalaxy", "内核 6.6.98（社区）", "F966BXXSBBZG3-CE*", SupportLevel.COMMUNITY),
            )),
        m("Galaxy Z Fold 8", "Galaxy Z Fold 系", "SM-F9710 SM-F9760", "SM-F971B SM-F971C SM-F971N SM-F971Q SM-F971U SM-F971U1 SM-F971W SM-F971Z SM-F976B SM-F976C SM-F976N SM-F976Q SM-F976U SM-F976U1 SM-F976W SM-F976Z",
            china = listOf(
                g("GhostSam", "KMI android16-6.12", GS_FOLD8_CN, SupportLevel.TESTED, "GhostLock 链；builds 仅作展示、粗粒度匹配"),
            ),
            intl = listOf(
                g("GhostSam", "KMI android16-6.12", GS_FOLD8_INTL, SupportLevel.TESTED, "GhostLock 链；builds 仅作展示、粗粒度匹配"),
            )),
        m("Galaxy Z Flip 7", "Galaxy Z Flip 系", "SM-F7660", "",
            chinaNote = "暂无公开数据。研究报告注：Flip 7 为 Exynos 2500 平台，RootMyGalaxy 明示不支持，无其他公开链",
            intlNote = "暂无公开数据（型号代码未见于来源；同为 Exynos 平台、无公开链，见国行注）"),
        m("Galaxy Z Flip 8", "Galaxy Z Flip 系",
            chinaNote = "暂无公开数据（型号代码未见于来源，公开渠道零数据）",
            intlNote = "暂无公开数据（型号代码未见于来源）"),
    ),
    appendix = listOf(
        m("Galaxy S23 Ultra", "名单外机型（附录）", "", "SM-S918B SM-S9180 SM-S918N SM-S918Q SM-S918U SM-S918W SM-S918U1",
            intl = listOf(
                g("RootMyGalaxy", "内核 5.15.189", "SM-S918B", SupportLevel.ARCHIVE, "仅机型口径"),
                g("RootMyGalaxy", "内核 5.15.189", "SM-S9180 SM-S918N SM-S918Q SM-S918U SM-S918W SM-S918U1", SupportLevel.ARCHIVE, "仅机型口径"),
            )),
        m("Galaxy S23 (base)", "名单外机型（附录）", "", "SM-S911U1",
            intl = listOf(
                g("RootMyGalaxy", "内核 5.15.153", "SM-S911U1", SupportLevel.ARCHIVE, "仅机型口径"),
            )),
        m("Galaxy S21 FE 5G", "名单外机型（附录）", "", "SM-G990B",
            intl = listOf(
                g("RootMyGalaxy", "内核 5.4.289（社区）", "G990BXXSLIZH2-CE*", SupportLevel.COMMUNITY),
            )),
        m("Galaxy A56 5G", "名单外机型（附录）", "SM-A5660", "SM-A566B SM-A566E SM-A566S SM-A566U1 SM-A566W",
            china = listOf(
                g("RootMyGalaxy", "内核 6.6.102", "SM-A5660", SupportLevel.ARCHIVE, "仅机型口径"),
            ),
            intl = listOf(
                g("RootMyGalaxy", "内核 6.6.102", "SM-A566B SM-A566E SM-A566S SM-A566U1 SM-A566W", SupportLevel.ARCHIVE, "仅机型口径"),
            )),
        m("Galaxy A36 5G", "名单外机型（附录）", "", "SM-A366W",
            intl = listOf(
                g("RootMyGalaxy", "内核 6.6.46", "SM-A366W", SupportLevel.ARCHIVE, "仅机型口径"),
            )),
        m("Galaxy A53 5G", "名单外机型（附录）", "", "SM-A536E",
            intl = listOf(
                g("RootMyGalaxy", "内核 5.10.237", "SM-A536E", SupportLevel.ARCHIVE, "仅机型口径"),
            )),
        m("Galaxy Tab S9", "名单外机型（附录）", "", "SM-X710",
            intl = listOf(
                g("RootMyGalaxy", "内核 5.15.189", "SM-X710", SupportLevel.ARCHIVE, "仅机型口径"),
                g("RootMyGalaxy", "内核 5.15.189（社区）", "X710XXS6EZF1-CE*", SupportLevel.COMMUNITY),
            )),
        m("Galaxy Tab S9 Ultra", "名单外机型（附录）", "", "SM-X916B",
            intl = listOf(
                g("RootMyGalaxy", "内核 5.15.189（社区）", "X916BXXS6EZG3-CE*", SupportLevel.COMMUNITY, "仅 shell 链路，KernelSU .ko 加载不了"),
            )),
        m("Galaxy Z Fold4", "名单外机型（附录）", "SM-F9360", "",
            china = listOf(
                g("RootMyGalaxy", "内核 5.10.236（社区）", "F9360ZCSAIZF1-CE*", SupportLevel.COMMUNITY, "仅命令行链路验证，App 内路径未确认"),
            )),
        m("Galaxy Z Fold5", "名单外机型（附录）", "", "SM-F946B",
            intl = listOf(
                g("RootMyGalaxy", "内核 5.15.189（社区）", "F946BXXS7GZE5-CE*", SupportLevel.COMMUNITY),
            )),
        m("Galaxy S22", "名单外机型（附录）", "SM-S9010", "SM-S901B SM-S901E SM-S901N SM-S901U SM-S901U1 SM-S901W",
            china = listOf(
                g("GhostSam", "KMI android12-5.10", GS_S22, SupportLevel.TESTED, "GhostLock 链；构建列表含国行与外版，按构建号区分"),
            ),
            intl = listOf(
                g("GhostSam", "KMI android12-5.10", GS_S22, SupportLevel.TESTED, "GhostLock 链；构建列表含国行与外版，按构建号区分"),
            )),
        m("Galaxy S22+", "名单外机型（附录）", "SM-S9060", "SM-S906B SM-S906E SM-S906N SM-S906U SM-S906U1 SM-S906W",
            china = listOf(
                g("GhostSam", "KMI android12-5.10", GS_S22P, SupportLevel.TESTED, "GhostLock 链；构建列表含国行与外版，按构建号区分"),
            ),
            intl = listOf(
                g("GhostSam", "KMI android12-5.10", GS_S22P, SupportLevel.TESTED, "GhostLock 链；构建列表含国行与外版，按构建号区分"),
            )),
        m("Galaxy S22 Ultra", "名单外机型（附录）", "SM-S9080", "SM-S908B SM-S908E SM-S908N SM-S908U SM-S908U1 SM-S908W",
            china = listOf(
                g("GhostSam", "KMI android12-5.10", GS_S22U, SupportLevel.TESTED, "GhostLock 链；构建列表含国行与外版，按构建号区分"),
            ),
            intl = listOf(
                g("GhostSam", "KMI android12-5.10", GS_S22U, SupportLevel.TESTED, "GhostLock 链；构建列表含国行与外版，按构建号区分"),
            )),
    ),
    footnote = "GhostSam 上游仓库：${RootSupport.GHOSTSAM_REPO}（本轮数据按 Main 线移植，正在对上游复核，后续可能有数据刷新）。RootMyGalaxyNext 与 RootMyGalaxy 重合的条目只注「Next 同载」；Next 的数据不带 RootMyGalaxy 的 -CE* 社区组。",
)

// ============================ 43284 数据 ============================
// 转录自清单模块三（来源：DirtyFrag 预置模块表（状态口径为 GhostSam dirtyfrag 链上游表）/
// GalaxyCrash / DirtyFrag 社区记录）。本引擎本轮仅匹配与数据，不执行：
// 它会把 dfroot.ko 加载进正在运行的内核（纯内存、重启即消失，磁盘内核镜像不动），
// 且 DFRoot 为 GPL-2.0-only，不并入 GPL-3.0 的 Pro 源码。

private val SUPPORT_43284 = EngineSupport(
    engine = RootEngine.E43284,
    mechanism = "内核把 AES-CBC ESP 包直接解密进 splice() 的页缓存，构造 IV 即可覆写映射共享库的对齐块，经 init 域钩子 insmod dfroot.ko，再晚加载 KernelSU。",
    constraints = "按 KMI 一份 .ko（共 8 个），不按构建号定标；确定性原语、无需 Shizuku；但会把 .ko 加载进正在运行的内核（纯内存、重启即消失，磁盘上的内核镜像一字不动）；6.1 档仅覆盖 ≤6.1.71 且有「意外缓解」前科，S24 系的 6.1.145/6.1.162 不可默认可用。本轮仅匹配与数据，执行未接入。",
    kmiTable = listOf(
        KmiRow("android12-5.10", "dfroot-android12-5.10.ko", "已实测", SupportLevel.TESTED),
        KmiRow("android13-5.10", "dfroot-android13-5.10.ko", "未实测", SupportLevel.ARCHIVE),
        KmiRow("android13-5.15", "dfroot-android13-5.15.ko", "已实测", SupportLevel.TESTED),
        KmiRow("android14-5.15", "dfroot-android14-5.15.ko", "未实测", SupportLevel.ARCHIVE),
        KmiRow("android14-6.1", "dfroot-android14-6.1.ko", "部分支持：仅内核 ≤ 6.1.71，6.1.72 及以上不支持", SupportLevel.COMMUNITY),
        KmiRow("android15-6.6", "dfroot-android15-6.6.ko", "已实测", SupportLevel.TESTED),
        KmiRow("android16-6.12", "dfroot-android16-6.12.ko", "已实测", SupportLevel.TESTED),
        KmiRow("android17-6.18", "dfroot-android17-6.18.ko", "未实测", SupportLevel.ARCHIVE),
    ),
    models = listOf(
        m("Galaxy S24", "Galaxy S24 系", "SM-S9210", "SM-S921B SM-S921N SM-S921E",
            chinaNote = "暂无逐机型记录。S24 系内核为 6.1.145 / 6.1.162，超出 6.1 档 .ko 的 ≤6.1.71 覆盖且有「意外缓解」前科，不可默认可用",
            intlNote = "暂无逐机型记录（同国行注）"),
        m("Galaxy S24+", "Galaxy S24 系", "SM-S9260", "SM-S926B",
            chinaNote = "暂无逐机型记录（同 S24 注）",
            intlNote = "暂无逐机型记录（同 S24 注）"),
        m("Galaxy S24 Ultra", "Galaxy S24 系", "SM-S9280", "SM-S928B",
            chinaNote = "暂无逐机型记录（同 S24 注）",
            intlNote = "暂无逐机型记录（同 S24 注）"),
        m("Galaxy S24 FE", "Galaxy S24 系", "", "SM-S721B SM-S721W",
            chinaNote = "暂无逐机型记录（同 S24 注）",
            intlNote = "暂无逐机型记录（同 S24 注）"),
        m("Galaxy S25", "Galaxy S25 系", "SM-S9310", "SM-S931B",
            chinaNote = "暂无逐机型记录（KMI 层 android15-6.6 已实测，见 KMI 表）",
            intl = listOf(
                g("DirtyFrag 社区记录", "（无版本行，社区）", "SM-S931B-CE*", SupportLevel.COMMUNITY, "维护者在 v1.17 发布说明中确认，无构建号——仅机型 / 档案级"),
            )),
        m("Galaxy S25+", "Galaxy S25 系", "SM-S9360", "SM-S936B",
            chinaNote = "暂无逐机型记录（KMI 层 android15-6.6 已实测，见 KMI 表）",
            intlNote = "暂无逐机型记录（同左）"),
        m("Galaxy S25 Ultra", "Galaxy S25 系", "SM-S9380", "SM-S938B",
            chinaNote = "暂无逐机型记录（KMI 层 android15-6.6 已实测，见 KMI 表）",
            intlNote = "暂无逐机型记录（同左）"),
        m("Galaxy S25 Edge", "Galaxy S25 系", "SM-S9370", "SM-S937B",
            chinaNote = "暂无逐机型记录（KMI 层 android15-6.6 已实测，见 KMI 表）",
            intlNote = "暂无逐机型记录（同左）"),
        m("Galaxy S25 FE", "Galaxy S25 系", "", "SM-S731B",
            chinaNote = "暂无逐机型记录（KMI 层 android15-6.6 已实测，见 KMI 表）",
            intlNote = "暂无逐机型记录（同左）"),
        m("Galaxy S26", "Galaxy S26 系", "SM-S9420", "SM-S942B",
            chinaNote = "暂无逐机型记录（KMI 层 android16-6.12 已实测，见 KMI 表）",
            intlNote = "暂无逐机型记录（同左）"),
        m("Galaxy S26+", "Galaxy S26 系", "SM-S9470", "SM-S947B",
            chinaNote = "暂无逐机型记录（KMI 层 android16-6.12 已实测，见 KMI 表）",
            intlNote = "暂无逐机型记录（同左）"),
        m("Galaxy S26 Ultra", "Galaxy S26 系", "SM-S9480", "SM-S948B",
            chinaNote = "暂无逐机型记录（KMI 层 android16-6.12 已实测，见 KMI 表）",
            intl = listOf(
                g("GalaxyCrash（DirtyFrag 稳定性分叉）", "内核 6.12.69-android16-6", "S948BXXU4BZI6", SupportLevel.TESTED, "作者实测；Android 17 / 2026-09-05 补丁"),
            )),
        m("Galaxy S26 FE", "Galaxy S26 系",
            chinaNote = "暂无逐机型记录（型号代码未见于来源；KMI 层 android16-6.12 已实测，见 KMI 表）",
            intlNote = "暂无逐机型记录（同左）"),
        m("Galaxy Z Fold 7", "Galaxy Z Fold 系", "SM-F9660", "SM-F966U",
            chinaNote = "暂无逐机型记录",
            intl = listOf(
                g("DirtyFrag 社区记录", "OneUI9（社区）", "SM-F966U-CE*", SupportLevel.COMMUNITY, "设备提交站报告，聚合站未复现"),
            )),
        m("Galaxy Z Fold 8", "Galaxy Z Fold 系", "SM-F9710 SM-F9760", "",
            chinaNote = "暂无逐机型记录（android17-6.18 KMI 模块存在但未实测，见 KMI 表）",
            intlNote = "暂无逐机型记录（同左）"),
        m("Galaxy Z Flip 7", "Galaxy Z Flip 系", "SM-F7660", "",
            chinaNote = "暂无公开数据（Exynos 平台，三引擎皆无公开链）",
            intlNote = "暂无公开数据（型号代码未见于来源）"),
        m("Galaxy Z Flip 8", "Galaxy Z Flip 系",
            chinaNote = "暂无公开数据（型号代码未见于来源，公开渠道零数据）",
            intlNote = "暂无公开数据（同左）"),
    ),
    footnote = "KMI 表的状态列来自 GhostSam dirtyfrag 链的上游表（DirtyFrag 工具自身只给模块文件名）。研究报告补充：光有 .ko 不够，内核还要在修复点之下且无厂商回移（6.1 线修复于 6.1.171、6.6 线 6.6.138、6.12 线 6.12.87）。GalaxyCrash 随包同名同组的 8 个 KMI 预置模块，与 KMI 表相同。",
)

// ============================ 自动匹配（本机） ============================

/** 自动匹配的结论等级。 */
enum class AutoStatus(val label: String) {
    /** 可执行：固件精确命中已实测行且载荷守卫放行（98260）。 */
    EXECUTABLE("可执行"),
    /** 档案级 · 待真机验证：有条目但未实测，或引擎本轮仅匹配（如 43499 / 43284）。 */
    ARCHIVE("档案级 · 待真机验证"),
    /** 不支持：无条目或载荷守卫拒绝（fail-closed）。 */
    UNSUPPORTED("不支持"),
}

/** 自动匹配结论：引擎 + 等级 + 一句结论 + 原因。 */
data class AutoMatch(
    val engine: RootEngine?,
    val status: AutoStatus,
    val headline: String,
    val reason: String,
)

/** 型号代码 → 营销名（共享机型库 [ModelDb] 当前快照优先，再查 RootSupport 数据反查；查不到返回 null）。 */
fun RootSupport.marketingName(modelCode: String): String? {
    val code = modelCode.trim().uppercase()
    ModelDb.ownerOf(code)?.let { return it.model.name }
    return ENGINES.asSequence()
        .flatMap { it.allModels.asSequence() }
        .firstOrNull { model -> model.allCodes.any { it.uppercase() == code } }
        ?.name
}

/**
 * 本机自动匹配：把固件表推荐（[FirmwareSupport.recommendTool] 的结果）与
 * 三引擎支持数据（[matchChoice]）叠加，给出引擎 + 等级 + 原因。
 *
 * 优先级（fail-closed，全程不抬高等级）：
 * 1. 固件表精确命中 98260 行：已实测 + 载荷守卫放行 → 可执行；
 *    待验证/移植 + 守卫放行 → 档案级（确认后可执行，沿用旧预检语义）；
 *    守卫拒绝 → 不支持（原因用守卫原文）。
 * 2. 三引擎数据里有命中：98260 命中（非固件表路径）至多档案级；
 *    43499 / 43284 命中一律档案级并注明「本轮仅匹配与数据，执行未接入」。
 * 3. 全部无条目：不支持，原因按内核线说明窗口情况。
 */
fun RootSupport.autoMatchDevice(check: DeviceCheck, recommendation: ToolRecommendation?): AutoMatch {
    val model = check.model
    val incremental = check.firmwareIncremental
    val kernelBuild = kernelBuildNumber(check.kernelVersion)

    val entry = recommendation?.rms24Entry
    if (recommendation?.recommendedTool == RootTool.ROOT_MY_S24 && entry != null &&
        entry.engine == "98260 UAF"
    ) {
        return when (val choice = PayloadLoader.libtimerChoiceFor(incremental, kernelBuild)) {
            is PayloadLoader.LibtimerChoice.Refuse -> AutoMatch(
                RootEngine.E98260, AutoStatus.UNSUPPORTED,
                "98260 有定标条目，但载荷守卫拒绝执行",
                choice.reason,
            )
            is PayloadLoader.LibtimerChoice.Ready -> when (entry.status) {
                FirmwareStatus.TESTED -> AutoMatch(
                    RootEngine.E98260, AutoStatus.EXECUTABLE,
                    "98260 可执行（已实测）",
                    "固件 $incremental 精确命中已实测行（${entry.modelLabel}），" +
                        "libtimer 走${if (choice.viaTarget) " per-target 定标载荷" else "公共载荷（内核构建 $kernelBuild）"}，" +
                        "KernelSU 驱动锁定 3.2.5。",
                )
                else -> AutoMatch(
                    RootEngine.E98260, AutoStatus.ARCHIVE,
                    "98260 档案级 · 待真机验证（确认风险后可执行）",
                    "固件 $incremental 命中${entry.status.label}行（${entry.modelLabel}）：${entry.note.ifBlank { "已定标、未实测" }}。" +
                        "执行前会在预检里再次确认。",
                )
            }
        }
    }
    if (recommendation?.recommendedTool == RootTool.ROOT_MY_S24 && entry != null &&
        entry.engine == "GhostLock"
    ) {
        return AutoMatch(
            RootEngine.E43499, AutoStatus.ARCHIVE,
            "43499 档案级 · 仅匹配（执行未接入）",
            "固件 $incremental 命中 Root-My-S24 的 GhostLock ${entry.status.label}行（${entry.modelLabel}），" +
                "但 43499 的逐构建载荷不在其公开仓库内（发布时按 flavor 注入），本轮 App 内只做匹配与数据，不执行。",
        )
    }

    // 三引擎数据叠加：取最佳命中（等级优先，同级按 98260 → 43499 → 43284）。
    val verdicts = RootEngine.entries.map { matchChoice(it, model, incremental) }
    val best = verdicts
        .filter { it.level != SupportLevel.NONE }
        .minByOrNull { it.level.ordinal }
    if (best != null) {
        val engineNote = when (best.engine) {
            RootEngine.E98260 -> "98260 数据命中至多档案级：固件表无精确行、或载荷守卫未放行，不直接执行。"
            RootEngine.E43499 -> "43499 本轮仅匹配与数据，执行链待接入。"
            RootEngine.E43284 -> "43284 本轮仅匹配与数据，执行未接入（且其 .ko 会加载进正在运行的内核，接入前需单独评估）。"
        }
        return AutoMatch(
            best.engine, AutoStatus.ARCHIVE,
            "${best.engine.displayName} · ${best.level.label}（档案级）",
            best.reason + engineNote,
        )
    }

    // 全部无条目：按内核线交代窗口，不给任何放行。
    val line = kernelLine(check.kernelVersion)
    val windowNote = when {
        check.kernelVersion.contains("6.1.162") ->
            "本机内核 6.1.162（构建 ${kernelBuild ?: "读不到"}）在 98260 的窗口内，但该机型/固件没有任何定标条目——fail-closed，不执行。"
        line == "6.1" ->
            "本机内核 $line 线是 43499 的主场（6.1.145 及更早），但该机型/固件无条目，且 43499 本轮仅匹配——不执行。"
        line == "6.6" ->
            "本机内核 6.6 线在 43499 基线与 43284 KMI（android15-6.6 已实测）覆盖内，但该机型/固件无逐机型条目——不执行。"
        line == "6.12" ->
            "本机内核 6.12 线在 43499（GhostSam）与 43284 KMI（android16-6.12 已实测）覆盖内，但该机型/固件无条目——不执行。"
        else -> "该机型/固件在三个引擎的数据中均无条目——不执行。"
    }
    return AutoMatch(null, AutoStatus.UNSUPPORTED, "不支持", windowNote)
}
