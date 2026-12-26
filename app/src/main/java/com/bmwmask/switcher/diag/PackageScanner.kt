package com.bmwmask.switcher.diag

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build

data class DiscoveredActivity(
    val appLabel: String,
    val packageName: String,
    val activityName: String,
    val exported: Boolean
)

/**
 * Сканирует установленные системные пакеты Teyes / FYT (Original car mode, com.syu.ms, com.syu.canbus и др.)
 * и находит их Activity для тестового запуска.
 */
object PackageScanner {

    private val KEYWORDS = listOf(
        "syu",
        "fyt",
        "teyes",
        "original",
        "canbus",
        "car",
        "bmw",
        "aux",
        "avin"
    )

    fun scanTeyesPackages(context: Context): List<DiscoveredActivity> {
        val pm = context.packageManager
        val flags = PackageManager.GET_ACTIVITIES

        val packages = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(flags.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.getInstalledPackages(flags)
        }

        val result = mutableListOf<DiscoveredActivity>()

        for (pkg in packages) {
            val pkgName = pkg.packageName
            val appLabel = pkg.applicationInfo?.loadLabel(pm)?.toString() ?: pkgName

            val matches = KEYWORDS.any { kw ->
                pkgName.contains(kw, ignoreCase = true) ||
                    appLabel.contains(kw, ignoreCase = true)
            }
            if (!matches) continue

            val activities = pkg.activities
            if (activities.isNullOrEmpty()) {
                val launchIntent = pm.getLaunchIntentForPackage(pkgName)
                if (launchIntent?.component != null) {
                    result.add(
                        DiscoveredActivity(
                            appLabel = appLabel,
                            packageName = pkgName,
                            activityName = launchIntent.component!!.className,
                            exported = true
                        )
                    )
                }
                continue
            }

            for (act in activities) {
                if (act.exported) {
                    result.add(
                        DiscoveredActivity(
                            appLabel = appLabel,
                            packageName = pkgName,
                            activityName = act.name,
                            exported = true
                        )
                    )
                }
            }
        }

        return result.sortedWith(
            compareBy<DiscoveredActivity> {
                // Сначала выводим Original car mode и com.syu.*
                when {
                    it.appLabel.contains("original", ignoreCase = true) -> 0
                    it.packageName.contains("original", ignoreCase = true) -> 0
                    it.packageName.startsWith("com.syu.") -> 1
                    else -> 2
                }
            }.thenBy { it.packageName }.thenBy { it.activityName }
        )
    }

    fun launchActivity(context: Context, packageName: String, activityName: String): Result<Unit> {
        return runCatching {
            val intent = Intent().apply {
                setClassName(packageName, activityName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }
}
