package io.github.fuzzylogic112.clearpop.service

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.ContextCompat
import io.github.fuzzylogic112.clearpop.core.guide.AccessibilityServiceListCodec
import io.github.fuzzylogic112.clearpop.core.guide.RomActivationGuide
import io.github.fuzzylogic112.clearpop.core.guide.RomGuideProvider

/**
 * Orchestrates the smoothest possible Accessibility activation on Android:
 * 1. If WRITE_SECURE_SETTINGS was granted (via ADB / Shizuku), toggles the service directly
 *    in 1 tap without leaving the app.
 * 2. Otherwise, launches a smart deep-link intent targeting ClearPop's service entry (with safe
 *    fallback to ACTION_ACCESSIBILITY_SETTINGS), shows a ROM-tailored floating guide banner (or
 *    Toast), and arms automatic return to ClearPop the instant the user flips the switch.
 */
object AccessibilityActivator {
    private const val EXTRA_FRAGMENT_ARG_KEY = ":settings:fragment_args_key"
    private const val EXTRA_SHOW_FRAGMENT_ARGS = ":settings:show_fragment_args"
    private const val AUTO_RETURN_WINDOW_MS = 120_000L

    @Volatile
    private var pendingAutoReturnUntilMs: Long = 0L

    fun currentRomGuide(): RomActivationGuide =
        RomGuideProvider.forDevice(Build.MANUFACTURER, Build.BRAND, Build.VERSION.SDK_INT)

    fun serviceComponent(context: Context): ComponentName =
        ComponentName(context.packageName, ClearPopAccessibilityService::class.java.name)

    fun hasWriteSecureSettings(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_SECURE_SETTINGS,
        ) == PackageManager.PERMISSION_GRANTED

    fun isServiceEnabledInSystemSettings(context: Context): Boolean {
        val raw = runCatching {
            Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            )
        }.getOrNull()
        return AccessibilityServiceListCodec.containsService(
            raw = raw,
            packageName = context.packageName,
            serviceClassName = ClearPopAccessibilityService::class.java.name,
        )
    }

    /**
     * True 1-tap activation without leaving ClearPop (available when WRITE_SECURE_SETTINGS is granted).
     */
    fun tryEnableDirectly(context: Context): Boolean {
        if (!hasWriteSecureSettings(context)) return false
        return runCatching {
            val cr = context.contentResolver
            val current = Settings.Secure.getString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            val updated = AccessibilityServiceListCodec.addService(
                raw = current,
                packageName = context.packageName,
                serviceClassName = ClearPopAccessibilityService::class.java.name,
            )
            val wroteList = Settings.Secure.putString(
                cr,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                updated,
            )
            val wroteMaster = Settings.Secure.putInt(
                cr,
                Settings.Secure.ACCESSIBILITY_ENABLED,
                1,
            )
            wroteList && wroteMaster
        }.getOrDefault(false)
    }

    fun tryDisableDirectly(context: Context): Boolean {
        if (!hasWriteSecureSettings(context)) return false
        return runCatching {
            val cr = context.contentResolver
            val current = Settings.Secure.getString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            val updated = AccessibilityServiceListCodec.removeService(
                raw = current,
                packageName = context.packageName,
                serviceClassName = ClearPopAccessibilityService::class.java.name,
            )
            Settings.Secure.putString(
                cr,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                updated,
            )
        }.getOrDefault(false)
    }

    /**
     * Smart guided launch into System Accessibility Settings, highlighting ClearPop where supported,
     * showing a ROM-specific instruction pill/toast, and arming auto-return on service connect.
     */
    fun openAccessibilitySettingsSmart(context: Context): Boolean {
        val guide = currentRomGuide()
        val flattened = serviceComponent(context).flattenToString()
        armPendingAutoReturn()

        val deepLinkIntent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(EXTRA_FRAGMENT_ARG_KEY, flattened)
            putExtra(
                EXTRA_SHOW_FRAGMENT_ARGS,
                Bundle().apply { putString(EXTRA_FRAGMENT_ARG_KEY, flattened) },
            )
        }

        val launched = runCatching {
            context.startActivity(deepLinkIntent)
            true
        }.getOrElse {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
                true
            }.getOrDefault(false)
        }

        if (launched) {
            val shownBanner = ActivationGuideOverlay.showIfPermitted(
                context = context,
                title = "静屏 · 开启向导（${guide.romLabel}）",
                subtitle = guide.shortBannerHint,
            )
            if (!shownBanner) {
                Toast.makeText(
                    context.applicationContext,
                    "静屏提示：${guide.shortBannerHint}",
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
        return launched
    }

    /**
     * Opens ClearPop's own App Info screen so users on Android 13+ / HyperOS can tap
     * "Allow restricted settings" in one click when the Accessibility switch is greyed out.
     */
    fun openAppDetailsForRestrictedSettings(context: Context): Boolean {
        val guide = currentRomGuide()
        val launched = runCatching {
            context.startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:${context.packageName}"),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            true
        }.getOrDefault(false)

        if (launched) {
            val hint = "滑到底部或点右上角「⋮」→ 开启「允许受限制的设置」后返回"
            val shownBanner = ActivationGuideOverlay.showIfPermitted(
                context = context,
                title = "解除受限制设置（${guide.romLabel}）",
                subtitle = hint,
                durationMs = 12_000L,
            )
            if (!shownBanner) {
                Toast.makeText(context.applicationContext, hint, Toast.LENGTH_LONG).show()
            }
        }
        return launched
    }

    fun adbGrantOneTapCommand(packageName: String): String =
        "adb shell pm grant $packageName android.permission.WRITE_SECURE_SETTINGS"

    fun armPendingAutoReturn(nowMs: Long = System.currentTimeMillis()) {
        pendingAutoReturnUntilMs = nowMs + AUTO_RETURN_WINDOW_MS
    }

    fun consumePendingAutoReturn(nowMs: Long = System.currentTimeMillis()): Boolean {
        val armedUntil = pendingAutoReturnUntilMs
        pendingAutoReturnUntilMs = 0L
        return armedUntil > nowMs
    }
}
