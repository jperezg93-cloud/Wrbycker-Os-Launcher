package com.wrbycker.os.engine

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Process
import android.provider.Settings
import com.wrbycker.os.domain.model.AppCategory
import com.wrbycker.os.domain.model.IconPackInfo
import com.wrbycker.os.domain.model.InstalledAppInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AppCatalogEngine(private val context: Context) {

    suspend fun loadInstalledApps(): List<InstalledAppInfo> = withContext(Dispatchers.IO) {
        val ownPkg = context.packageName
        val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
        val list = mutableListOf<InstalledAppInfo>()

        if (launcherApps != null) {
            val activities = runCatching {
                launcherApps.getActivityList(null, Process.myUserHandle())
            }.getOrDefault(emptyList())
            activities.forEach { info ->
                val pkg = info.componentName.packageName
                if (pkg != ownPkg) {
                    val cat = inferCategoryName(info.applicationInfo)
                    list += InstalledAppInfo(
                        packageName = pkg,
                        activityName = info.componentName.className,
                        label = info.label?.toString()?.takeIf { it.isNotBlank() } ?: pkg,
                        categoryHint = cat
                    )
                }
            }
        }

        if (list.isEmpty()) {
            val pm = context.packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val resolved = pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
            resolved.forEach { ri ->
                val pkg = ri.activityInfo.packageName
                if (pkg != ownPkg) {
                    val appInfo = ri.activityInfo.applicationInfo
                    list += InstalledAppInfo(
                        packageName = pkg,
                        activityName = ri.activityInfo.name,
                        label = ri.loadLabel(pm).toString().ifBlank { pkg },
                        categoryHint = inferCategoryName(appInfo)
                    )
                }
            }
        }

        list.distinctBy { "${it.packageName}/${it.activityName}" }
            .sortedBy { it.label.lowercase() }
    }

    suspend fun loadInstalledIconPacks(): List<IconPackInfo> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val ownPkg = context.packageName
        val actions = listOf(
            "org.adw.launcher.THEMES",
            "com.novalauncher.THEME",
            "com.teslacoilsw.launcher.THEME"
        )
        val packs = linkedMapOf<String, IconPackInfo>()
        actions.forEach { action ->
            val resolved = runCatching {
                pm.queryIntentActivities(Intent(action), PackageManager.MATCH_ALL)
            }.getOrDefault(emptyList())
            resolved.forEach { ri ->
                val pkg = ri.activityInfo.packageName
                if (pkg != ownPkg && !packs.containsKey(pkg)) {
                    packs[pkg] = IconPackInfo(
                        packageName = pkg,
                        label = ri.loadLabel(pm).toString().ifBlank { pkg }
                    )
                }
            }
        }
        packs.values.sortedBy { it.label.lowercase() }
    }

    fun buildDefaultCategories(apps: List<InstalledAppInfo>): List<AppCategory> {
        val grouped = apps.groupBy { it.categoryHint }
        val order = listOf("Comunicación", "Productividad", "Media y Arte", "Utilidades", "Sistema")
        return order.mapNotNull { catName ->
            val pkgs = grouped[catName]?.map { it.packageName }?.distinct().orEmpty()
            if (pkgs.isEmpty()) null
            else AppCategory(
                id = "cat_${catName.lowercase().replace(" ", "_")}",
                name = catName,
                packageNames = pkgs
            )
        }
    }

    fun launchApp(packageName: String, activityName: String? = null): Boolean {
        return runCatching {
            val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
            if (launcherApps != null && !activityName.isNullOrBlank()) {
                launcherApps.startMainActivity(
                    ComponentName(packageName, activityName),
                    Process.myUserHandle(),
                    null,
                    null
                )
                return true
            }
            val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
                ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                ?: return false
            context.startActivity(launchIntent)
            true
        }.getOrDefault(false)
    }

    fun openAppInfo(packageName: String) {
        runCatching {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun openOwnAppSettings() {
        openAppInfo(context.packageName)
    }

    fun isDefaultHomeLauncher(): Boolean {
        return runCatching {
            val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val resolved = context.packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
            resolved?.activityInfo?.packageName == context.packageName
        }.getOrDefault(false)
    }

    fun openDefaultLauncherSettings() {
        val openedHome = runCatching {
            val intent = Intent(Settings.ACTION_HOME_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
        if (!openedHome) {
            runCatching {
                val fallback = Intent(Settings.ACTION_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallback)
            }
        }
    }

    fun requestUninstall(packageName: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_DELETE).apply {
                data = Uri.fromParts("package", packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun openWebUrl(url: String) {
        runCatching {
            val normalized = if (url.startsWith("http://") || url.startsWith("https://")) url else "https://$url"
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(normalized)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun openWebSearch(query: String) {
        val encoded = Uri.encode(query)
        openWebUrl("https://www.google.com/search?q=$encoded")
    }

    fun openGoogleDiscover() {
        val googleApp = context.packageManager.getLaunchIntentForPackage("com.google.android.googlequicksearchbox")
        if (googleApp != null) {
            googleApp.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(googleApp) }
        } else {
            openWebUrl("https://news.google.com/?hl=es-419&gl=MX&ceid=MX:es-419")
        }
    }

    private fun inferCategoryName(appInfo: ApplicationInfo?): String {
        if (appInfo == null) return "Utilidades"
        val pkg = appInfo.packageName.lowercase()
        return when {
            appInfo.category == ApplicationInfo.CATEGORY_SOCIAL ||
                pkg.contains("whatsapp") || pkg.contains("telegram") ||
                pkg.contains("messaging") || pkg.contains("dialer") ||
                pkg.contains("mail") || pkg.contains("phone") -> "Comunicación"

            appInfo.category == ApplicationInfo.CATEGORY_PRODUCTIVITY ||
                pkg.contains("calendar") || pkg.contains("docs") ||
                pkg.contains("drive") || pkg.contains("notes") ||
                pkg.contains("office") || pkg.contains("keep") -> "Productividad"

            appInfo.category == ApplicationInfo.CATEGORY_AUDIO ||
                appInfo.category == ApplicationInfo.CATEGORY_VIDEO ||
                appInfo.category == ApplicationInfo.CATEGORY_IMAGE ||
                appInfo.category == ApplicationInfo.CATEGORY_GAME ||
                pkg.contains("camera") || pkg.contains("gallery") ||
                pkg.contains("photos") || pkg.contains("music") ||
                pkg.contains("spotify") || pkg.contains("youtube") -> "Media y Arte"

            (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                (pkg.contains("settings") || pkg.contains("clock") || pkg.contains("calculator")) -> "Sistema"

            else -> "Utilidades"
        }
    }
}
