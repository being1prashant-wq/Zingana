package com.example.domain

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val icon: Drawable?,
    val launcherClassName: String?,
)

data class ExportedActivityInfo(
    val packageName: String,
    val className: String,
    val label: String,
    val shortName: String,
)

object InstalledAppsHelper {
    suspend fun loadInstalledApps(context: Context): List<InstalledAppInfo> =
        withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(mainIntent, 0)
            }

            val seenPackages = HashSet<String>()
            resolved.mapNotNull { info ->
                val activityInfo = info.activityInfo ?: return@mapNotNull null
                val pkg = activityInfo.packageName ?: return@mapNotNull null
                if (!seenPackages.add(pkg)) return@mapNotNull null
                val label = runCatching { info.loadLabel(pm).toString() }.getOrDefault(pkg)
                val icon = runCatching { info.loadIcon(pm) }.getOrNull()
                InstalledAppInfo(
                    packageName = pkg,
                    label = label.ifBlank { pkg },
                    icon = icon,
                    launcherClassName = activityInfo.name,
                )
            }.sortedBy { it.label.lowercase() }
        }

    suspend fun loadExportedActivities(
        context: Context,
        packageName: String,
    ): List<ExportedActivityInfo> = withContext(Dispatchers.IO) {
        if (packageName.isBlank()) return@withContext emptyList()
        val pm = context.packageManager
        runCatching {
            val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_ACTIVITIES.toLong()),
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, PackageManager.GET_ACTIVITIES)
            }
            val activities = pkgInfo.activities ?: return@runCatching emptyList()
            activities
                .filter { it.exported && it.enabled }
                .map { info ->
                    val rawLabel = runCatching { info.loadLabel(pm).toString() }.getOrDefault("")
                    val shortName = info.name.substringAfterLast('.')
                    ExportedActivityInfo(
                        packageName = packageName,
                        className = info.name,
                        label = rawLabel.ifBlank { shortName },
                        shortName = shortName,
                    )
                }
                .distinctBy { it.className }
                .sortedBy { it.label.lowercase() }
        }.getOrDefault(emptyList())
    }

    fun normalizeWebsiteUrl(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        val withScheme = if (trimmed.contains("://")) trimmed else "https://$trimmed"
        val parsed = runCatching { Uri.parse(withScheme) }.getOrNull() ?: return null
        val scheme = parsed.scheme?.lowercase() ?: return null
        if (scheme != "http" && scheme != "https") return null
        if (parsed.host.isNullOrBlank()) return null
        return withScheme
    }
}
