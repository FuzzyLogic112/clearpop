package io.github.fuzzylogic112.clearpop.core.guide

/**
 * Brand-aware step instructions for enabling ClearPop's Accessibility Service
 * across major Android OEM skins (HyperOS/MIUI, HarmonyOS, MagicOS, ColorOS, OriginOS, OneUI, AOSP).
 */
data class RomActivationGuide(
    val romLabel: String,
    val shortBannerHint: String,
    val steps: List<String>,
    val restrictedSettingsHint: String,
    val supportsRestrictedSettingsUnlock: Boolean,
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
                restrictedSettingsHint = "小米澎湃OS 对安装包默认开启受限保护：点下方按钮进应用详情 → 滑到底部或点右上角「⋮」→ 开启「允许受限制的设置」即可",
                supportsRestrictedSettingsUnlock = needsRestrictedHint,
            )

            token.contains("huawei") -> RomActivationGuide(
                romLabel = "华为 HarmonyOS / EMUI",
                shortBannerHint = "进入「已安装的服务」→ 点「静屏弹窗拦截服务」开启",
                steps = listOf(
                    "在无障碍页点「已安装的服务」（或直接下滑列表）",
                    "选择「静屏弹窗拦截服务」并开启开关",
                    "开启后会自动返回静屏生效",
                ),
                restrictedSettingsHint = "如提示受限，请先点下方按钮进入应用详情 → 右上角「⋮」→「允许受限制的设置」",
                supportsRestrictedSettingsUnlock = needsRestrictedHint,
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
            )

            else -> RomActivationGuide(
                romLabel = "Android 无障碍",
                shortBannerHint = "在列表找到「静屏弹窗拦截服务」（或在已下载应用中）并开启",
                steps = listOf(
                    "在系统无障碍页找到「已下载的应用」或直接下滑列表",
                    "点「静屏弹窗拦截服务」打开开关并允许",
                    "开启后会自动返回静屏生效",
                ),
                restrictedSettingsHint = "Android 13+ 如提示受限制设置，请点下方按钮进应用详情 → 右上角「⋮」→「允许受限制的设置」",
                supportsRestrictedSettingsUnlock = needsRestrictedHint,
            )
        }
    }
}
