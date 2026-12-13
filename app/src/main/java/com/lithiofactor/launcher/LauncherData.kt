package com.lithiofactor.launcher

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.util.Locale

data class LauncherApp(
    val name: String,
    val packageName: String,
    val icon: ImageBitmap,
    val category: String
)

fun loadInstalledApps(context: Context): List<LauncherApp> {
    val pm = context.packageManager
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    @Suppress("DEPRECATION")
    val activities = pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)

    return activities.mapNotNull { info ->
        val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
        if (pkg == context.packageName) return@mapNotNull null
        val label = info.loadLabel(pm)?.toString()?.trim().orEmpty().ifBlank { pkg.substringAfterLast('.') }
        val icon = IconPackManager.loadIcon(context, pkg) ?: info.loadIcon(pm)
        LauncherApp(label, pkg, icon.toImageBitmap(), categoryFor(label, pkg))
    }.distinctBy { it.packageName }
        .sortedBy { it.name.lowercase(Locale.getDefault()) }
}

private fun Drawable.toImageBitmap(): ImageBitmap {
    val width = intrinsicWidth.coerceIn(1, 512)
    val height = intrinsicHeight.coerceIn(1, 512)
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val previous = bounds
    setBounds(0, 0, width, height)
    draw(canvas)
    bounds = previous
    return bitmap.asImageBitmap()
}

private fun categoryFor(name: String, packageName: String): String {
    val value = "$name $packageName".lowercase(Locale.getDefault())
    return when {
        listOf("game", "arcade", "puzzle", "racing").any(value::contains) -> "Games"
        listOf("camera", "photo", "gallery", "video", "music", "spotify", "media", "edit").any(value::contains) -> "Creativity"
        listOf("mail", "message", "phone", "contact", "chat", "social", "meet", "call").any(value::contains) -> "Communication"
        listOf("map", "travel", "weather", "navigation", "flight", "transit").any(value::contains) -> "Travel"
        listOf("bank", "wallet", "pay", "finance", "cash", "money").any(value::contains) -> "Finance"
        listOf("calendar", "clock", "notes", "tasks", "todo", "document", "drive", "office").any(value::contains) -> "Productivity"
        listOf("book", "read", "news", "browser", "podcast").any(value::contains) -> "Reading"
        else -> "Utilities"
    }
}

object HomeLayoutStore {
    private fun prefs(context: Context) =
        context.getSharedPreferences("home_layout", Context.MODE_PRIVATE)

    fun order(context: Context, apps: List<LauncherApp>): List<String> {
        val saved = prefs(context).getString("order", "").orEmpty()
            .split("|").filter(String::isNotBlank)
        val installed = apps.map(LauncherApp::packageName)
        return (saved.filter(installed::contains) + installed.filterNot(saved::contains)).distinct()
    }

    fun home(context: Context, apps: List<LauncherApp>): Set<String> {
        val stored = prefs(context).getString("home", null)
        if (stored == null) {
            val initial = apps.map(LauncherApp::packageName).toSet()
            prefs(context).edit().putString("home", initial.joinToString("|")).apply()
            return initial
        }
        val installed = apps.map(LauncherApp::packageName).toSet()
        return stored.split("|").filter(String::isNotBlank).toSet().intersect(installed)
    }

    fun dock(context: Context, order: List<String>): List<String> {
        val saved = prefs(context).getString("dock", null)
        if (saved == null) {
            val initial = order.take(4)
            saveDock(context, initial)
            return initial
        }
        return saved.split("|").filter(String::isNotBlank).filter(order::contains).distinct().take(4)
    }

    fun saveOrder(context: Context, value: List<String>) {
        prefs(context).edit().putString("order", value.distinct().joinToString("|")).apply()
    }

    fun saveHome(context: Context, value: Set<String>) {
        prefs(context).edit().putString("home", value.joinToString("|")).apply()
    }

    fun saveDock(context: Context, value: List<String>) {
        prefs(context).edit().putString("dock", value.distinct().take(4).joinToString("|")).apply()
    }
}
