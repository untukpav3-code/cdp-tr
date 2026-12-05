package com.example.util

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import com.example.data.preferences.AppTargetItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object InstalledAppHelper {

    suspend fun getInstalledApps(context: Context): List<AppTargetItem> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val myPackageName = context.packageName

        // Query all launchable apps or installed apps
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = pm.queryIntentActivities(mainIntent, 0)

        val appMap = mutableMapOf<String, AppTargetItem>()

        for (resolveInfo in resolveInfos) {
            val pkg = resolveInfo.activityInfo.packageName
            if (pkg == myPackageName) continue

            val appName = resolveInfo.loadLabel(pm).toString()
            val category = guessCategoryForApp(pkg, appName)
            val isDefault = isPopularMessengerOrBrowser(pkg)

            appMap[pkg] = AppTargetItem(
                packageName = pkg,
                appName = appName,
                category = category,
                isDefaultSelected = isDefault
            )
        }

        // If for any reason launcher query is empty or limited, also query installed applications
        if (appMap.isEmpty()) {
            val installed = pm.getInstalledApplications(PackageManager.GET_META_DATA)
            for (appInfo in installed) {
                if (appInfo.packageName == myPackageName) continue
                // Exclude pure non-launchable system framework apps unless useful
                val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                val isUpdatedSystem = (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
                if (isSystem && !isUpdatedSystem && !isKnownInterestingSystemApp(appInfo.packageName)) {
                    continue
                }

                val appName = pm.getApplicationLabel(appInfo).toString()
                val category = guessCategoryForApp(appInfo.packageName, appName)
                appMap[appInfo.packageName] = AppTargetItem(
                    packageName = appInfo.packageName,
                    appName = appName,
                    category = category,
                    isDefaultSelected = isPopularMessengerOrBrowser(appInfo.packageName)
                )
            }
        }

        // Sort alphabetically by app name
        appMap.values.sortedBy { it.appName.lowercase() }
    }

    private fun isKnownInterestingSystemApp(pkg: String): Boolean {
        val lower = pkg.lowercase()
        return lower.contains("chrome") ||
            lower.contains("browser") ||
            lower.contains("youtube") ||
            lower.contains("gmail") ||
            lower.contains("maps")
    }

    private fun isPopularMessengerOrBrowser(pkg: String): Boolean {
        val lower = pkg.lowercase()
        return lower.contains("chrome") ||
            lower.contains("browser") ||
            lower.contains("firefox") ||
            lower.contains("whatsapp") ||
            lower.contains("telegram") ||
            lower.contains("instagram") ||
            lower.contains("twitter") ||
            lower.contains("youtube") ||
            lower.contains("tiktok")
    }

    private fun guessCategoryForApp(packageName: String, appName: String): String {
        val text = "$packageName $appName".lowercase()
        return when {
            text.contains("chrome") || text.contains("browser") || text.contains("firefox") ||
                text.contains("edge") || text.contains("opera") || text.contains("safari") -> "Peramban Web"
            text.contains("whatsapp") || text.contains("telegram") || text.contains("signal") ||
                text.contains("message") || text.contains("chat") || text.contains("line") ||
                text.contains("discord") || text.contains("slack") -> "Pesan & Obrolan"
            text.contains("instagram") || text.contains("twitter") || text.contains("facebook") ||
                text.contains("tiktok") || text.contains("threads") || text.contains("reddit") ||
                text.contains("social") -> "Media Sosial"
            text.contains("youtube") || text.contains("netflix") || text.contains("spotify") ||
                text.contains("video") || text.contains("music") || text.contains("stream") -> "Media & Hiburan"
            text.contains("mail") || text.contains("gmail") || text.contains("outlook") ||
                text.contains("office") || text.contains("docs") || text.contains("sheet") ||
                text.contains("drive") || text.contains("notion") -> "Produktivitas & Dokumen"
            text.contains("shopee") || text.contains("tokopedia") || text.contains("lazada") ||
                text.contains("bukalapak") || text.contains("amazon") || text.contains("belanja") -> "Belanja & Belanja Online"
            text.contains("bank") || text.contains("pay") || text.contains("dana") ||
                text.contains("ovo") || text.contains("gopay") || text.contains("wallet") -> "Keuangan & Perbankan"
            text.contains("game") || text.contains("play") -> "Permainan"
            else -> "Aplikasi Perangkat"
        }
    }
}
