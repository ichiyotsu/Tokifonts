package com.ichiyotsu.tokifonts

import android.content.Context
import android.content.Intent

/**
 * Root 页要打开的外部应用包名（原 InstallWizard.kt 的 WizardApps，
 * 向导 UI 删除后这里保留，供 Root 页「打开 Shizuku / KernelSU 管理器」用）。
 */
object WizardApps {
    /**
     * Shizuku 应用包名。来源：本仓库 InstallSolutions.kt 里 Shizuku 教程
     * 第 1 步原文（“包名 moe.shizuku.privileged.api”）；
     * root-my-s24 README 里没有出现这个包名，别以它为据。
     */
    const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"

    /**
     * KernelSU Manager 包名。来源：KernelSU 上游 manager 源码包路径
     * `manager/app/src/main/java/me/weishu/kernelsu/`（tiann/KernelSU）。
     */
    const val KERNELSU_MANAGER_PACKAGE = "me.weishu.kernelsu"

    /**
     * root-my-s24 应用包名：按上游仓库源码包路径
     * `app/src/main/kotlin/cn/nanoturtle/rootmys9280/` 推断，
     * 未经真机核对 applicationId 是否与源码包一致；
     * 启动失败时界面一律回落到“去下载”，绝不假装已装。
     */
    const val ROOT_MY_S24_PACKAGE = "cn.nanoturtle.rootmys9280"

    /**
     * Root-My-Galaxy 的应用包名：已从上游 `app/build.gradle.kts` 核实
     * （v0.2.65：`namespace = "dev.busung.s25uroot"` 且
     * `applicationId = "dev.busung.s25uroot"`）；剩下没核实的只有真机启动——
     * 已安装的 release APK 是否响应这个包名的启动 intent，发版前真机点一次验证。
     * 启动失败时界面一律回落到“去下载”，绝不假装已装（两个工具都适用）。
     */
    const val ROOT_MY_GALAXY_PACKAGE = "dev.busung.s25uroot"

    fun launchPackageFor(tool: RootTool): String? = when (tool) {
        RootTool.ROOT_MY_S24 -> ROOT_MY_S24_PACKAGE
        RootTool.ROOT_MY_GALAXY -> ROOT_MY_GALAXY_PACKAGE
    }
}

/** 打开外部应用；没装或打不开返回 false（界面回落到下载链接）。 */
fun launchApp(context: Context, packageName: String): Boolean {
    val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return runCatching { context.startActivity(intent) }.isSuccess
}
