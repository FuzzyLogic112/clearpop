package io.github.fuzzylogic112.clearpop.core.guide

/**
 * Brand-aware activation & background keep-alive guidance across major Android OEM skins:
 * Xiaomi/Redmi/POCO HyperOS/MIUI, Huawei HarmonyOS 2-4, Honor MagicOS,
 * OPPO/OnePlus/Realme ColorOS, vivo/iQOO OriginOS, Samsung One UI, Meizu Flyme, and AOSP.
 */
data class RomActivationGuide(
    val romLabel: String,
    val shortBannerHint: String,
    val steps: List<String>,
    val restrictedSettingsHint: String,
    val supportsRestrictedSettingsUnlock: Boolean,
    val keepAliveSteps: List<String>,
    val compatibilityNote: String,
)

object RomGuideProvider {

    fun forDevice(manufacturer: String?, brand: String?, sdkInt: Int): RomActivationGuide {
        val token = "${manufacturer.orEmpty()} ${brand.orEmpty()}".lowercase()
        val needsRestrictedHint = sdkInt >= 33

        return when {
            token.contains("xiaomi") || token.contains("redmi") || token.contains("poco") -> RomActivationGuide(
                romLabel = "小米澎湃OS / MIUI",
                shortBannerHint = "当前页下滑找「已下载的应用」→ 点「静屏弹窗拦截服务」打开",
                steps = listOf(
                    "在「辅助功能 → 通用」页面往下滑，点「已下载的应用」",
                    "点「静屏弹窗拦截服务」，打开顶部开关并确认允许",
                    "开启后会自动返回静屏；如开关灰色不可点，先点下方「解除受限设置」",
                ),
                restrictedSettingsHint = "小米澎湃OS 对安装包默认开启受限保护：进应用详情 → 滑到底部或点右上角「⋮」→ 开启「允许受限制的设置」即可",
                supportsRestrictedSettingsUnlock = needsRestrictedHint,
                keepAliveSteps = listOf(
                    "应用详情 → 省电策略 → 选「无限制」",
                    "应用详情 → 开启「自启动」",
                    "最近任务界面长按「静屏」卡片 → 点锁头图标加锁防清理",
                ),
                compatibilityNote = "已深度适配小米/红米/POCO 澎湃OS 与 MIUI（Android 8–15）",
            )

            token.contains("huawei") -> RomActivationGuide(
                romLabel = "华为 HarmonyOS / EMUI",
                shortBannerHint = "进入「已安装的服务」→ 点「静屏弹窗拦截服务」开启",
                steps = listOf(
                    "在无障碍页点「已安装的服务」（或直接下滑列表）",
                    "选择「静屏弹窗拦截服务」并开启开关",
                    "开启后会自动返回静屏生效",
                ),
                restrictedSettingsHint = "如提示受限，请先进入应用详情 → 右上角「⋮」→「允许受限制的设置」",
                supportsRestrictedSettingsUnlock = needsRestrictedHint,
                keepAliveSteps = listOf(
                    "设置 → 应用和服务 → 应用启动管理 → 找到「静屏」关闭自动管理，手动开启自启动、关联启动与后台活动",
                    "设置 → 电池 → 更多电池设置 / 电池优化 → 将「静屏」设为「不允许优化」",
                    "多任务界面下拉「静屏」卡片加锁，防止锁屏后停用无障碍",
                ),
                compatibilityNote = "完全适配华为 HarmonyOS 2/3/4 及 EMUI（注：纯血鸿蒙 HarmonyOS NEXT 5.0+ 不支持安装安卓 APK）",
            )

            token.contains("honor") -> RomActivationGuide(
                romLabel = "荣耀 MagicOS",
                shortBannerHint = "进入「已安装的服务」→ 点「静屏弹窗拦截服务」开启",
                steps = listOf(
                    "在辅助功能/无障碍页找到「已安装的服务」",
                    "点「静屏弹窗拦截服务」并打开开关",
                    "开启后会自动返回静屏生效",
                ),
                restrictedSettingsHint = "如开关灰色受限，点下方按钮进应用详情 → 右上角「⋮」→「允许受限制的设置」",
                supportsRestrictedSettingsUnlock = needsRestrictedHint,
                keepAliveSteps = listOf(
                    "设置 → 应用 → 应用启动管理 → 关闭「静屏」自动管理，全选允许自启动/关联启动/后台活动",
                    "多任务界面下拉「静屏」卡片加锁，并在电池优化中设为不允许",
                ),
                compatibilityNote = "已深度适配荣耀 MagicOS 全系（已内置多窗口容错，防止无障碍节点返回空值）",
            )

            token.contains("oppo") || token.contains("oneplus") || token.contains("realme") -> RomActivationGuide(
                romLabel = "OPPO / 一加 / 真我 ColorOS",
                shortBannerHint = "切到「已下载的应用」→ 点「静屏弹窗拦截服务」打开",
                steps = listOf(
                    "在无障碍页找到「已下载的应用」（或切换顶部「已下载」标签）",
                    "点「静屏弹窗拦截服务」并开启开关",
                    "开启后会自动返回静屏生效",
                ),
                restrictedSettingsHint = "如开关被系统置灰，点下方按钮进入应用详情 → 右上角「⋮」→「允许受限制的设置」",
                supportsRestrictedSettingsUnlock = needsRestrictedHint,
                keepAliveSteps = listOf(
                    "应用详情 → 耗电管理 → 开启「允许完全后台行为」与「允许自启动」",
                    "多任务界面点「静屏」卡片右上角菜单 → 点「锁定」防系统回收",
                ),
                compatibilityNote = "已深度适配 OPPO / 一加 / 真我 ColorOS（Android 8–15）",
            )

            token.contains("vivo") || token.contains("iqoo") -> RomActivationGuide(
                romLabel = "vivo / iQOO OriginOS",
                shortBannerHint = "下滑点「已下载的服务」→ 点「静屏弹窗拦截服务」开启",
                steps = listOf(
                    "在无障碍页面下滑找到「已下载的服务」",
                    "点「静屏弹窗拦截服务」并开启开关",
                    "如弹出安全限制，按提示验证锁屏密码解除即可",
                ),
                restrictedSettingsHint = "OriginOS 如提示风险受限，点下方按钮进应用详情 → 开启「允许受限制的设置」",
                supportsRestrictedSettingsUnlock = needsRestrictedHint,
                keepAliveSteps = listOf(
                    "设置 → 电池 → 后台耗电管理 → 将「静屏」设为「允许后台高耗电」",
                    "i管家 → 应用管理 → 权限管理 → 自启动 → 开启「静屏」并在多任务界面下拉加锁",
                ),
                compatibilityNote = "已深度适配 vivo / iQOO OriginOS 与 FuntouchOS",
            )

            token.contains("samsung") -> RomActivationGuide(
                romLabel = "三星 One UI",
                shortBannerHint = "点「已安装的应用程序」→ 开启「静屏弹窗拦截服务」",
                steps = listOf(
                    "在辅助功能页点「已安装的应用程序」",
                    "点「静屏弹窗拦截服务」并打开开关",
                    "开启后会自动返回静屏生效",
                ),
                restrictedSettingsHint = "如提示受限制设置，点下方按钮进入应用信息 → 右上角「⋮」→「允许受限制的设置」",
                supportsRestrictedSettingsUnlock = needsRestrictedHint,
                keepAliveSteps = listOf(
                    "应用信息 → 电池 → 选「不受限制」",
                    "设备维护 → 电池 → 后台使用限制 → 将「静屏」加入「从不自动休眠的应用」",
                ),
                compatibilityNote = "已适配三星 Galaxy One UI 全系（Android 8–15）",
            )

            token.contains("meizu") -> RomActivationGuide(
                romLabel = "魅族 Flyme",
                shortBannerHint = "进入「已下载的服务」→ 开启「静屏弹窗拦截服务」",
                steps = listOf(
                    "在无障碍页找到「已下载的服务」或直接下滑列表",
                    "点「静屏弹窗拦截服务」打开开关",
                    "开启后会自动返回静屏生效",
                ),
                restrictedSettingsHint = "如提示受限，请进入应用详情 → 右上角菜单开启「允许受限制的设置」",
                supportsRestrictedSettingsUnlock = needsRestrictedHint,
                keepAliveSteps = listOf(
                    "手机管家 → 权限管理 → 后台管理 → 将「静屏」设为「允许后台运行」",
                    "多任务界面下拉「静屏」卡片加锁",
                ),
                compatibilityNote = "已适配魅族 Flyme（Android 8–15）",
            )

            else -> RomActivationGuide(
                romLabel = "Android 通用系统",
                shortBannerHint = "在列表找到「静屏弹窗拦截服务」（或在已下载应用中）并开启",
                steps = listOf(
                    "在系统无障碍页找到「已下载的应用」或直接下滑列表",
                    "点「静屏弹窗拦截服务」打开开关并允许",
                    "开启后会自动返回静屏生效",
                ),
                restrictedSettingsHint = "Android 13+ 如提示受限制设置，请点下方按钮进应用详情 → 右上角「⋮」→「允许受限制的设置」",
                supportsRestrictedSettingsUnlock = needsRestrictedHint,
                keepAliveSteps = listOf(
                    "应用信息 → 电池 → 选择「不受限制」",
                    "在系统后台管理器中允许自启动并在最近任务加锁",
                ),
                compatibilityNote = "兼容所有 Android 8.0 及以上标准系统（含 Pixel / 摩托罗拉 / 努比亚 / 联想等，内置全 4 架构原生库）",
            )
        }
    }
}
