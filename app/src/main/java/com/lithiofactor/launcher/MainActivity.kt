package com.lithiofactor.launcher

import android.app.role.RoleManager
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.provider.Settings
import android.graphics.drawable.Drawable
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {
    private val homeRole = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        @Suppress("DEPRECATION")
        run { window.decorView.systemUiVisibility = 0x100 or 0x400 or 0x2000 }

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = Color(0xFF090A0F),
                    surface = Color(0xFF191B24),
                    primary = Color(0xFFBBD4FF)
                )
            ) {
                Launcher(::requestHome)
            }
        }
        requestHome()
    }

    private fun requestHome() {
        val role = getSystemService(RoleManager::class.java)
        if (role.isRoleAvailable(RoleManager.ROLE_HOME) && !role.isRoleHeld(RoleManager.ROLE_HOME)) {
            homeRole.launch(role.createRequestRoleIntent(RoleManager.ROLE_HOME))
        }
    }
}

private data class App(val name: String, val pkg: String, val icon: ImageBitmap)

private fun drawableBitmap(drawable: Drawable): ImageBitmap {
    val width = drawable.intrinsicWidth.coerceIn(1, 512)
    val height = drawable.intrinsicHeight.coerceIn(1, 512)
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    drawable.setBounds(0, 0, width, height)
    drawable.draw(Canvas(bitmap))
    return bitmap.asImageBitmap()
}

private fun installedApps(ctx: android.content.Context): List<App> {
    val pm = ctx.packageManager
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    @Suppress("DEPRECATION")
    val results = pm.queryIntentActivities(intent, 0)

    return results.mapNotNull { result ->
        val packageName = result.activityInfo?.packageName ?: return@mapNotNull null
        if (packageName == ctx.packageName) return@mapNotNull null
        val label = result.loadLabel(pm).toString()
        App(label, packageName, drawableBitmap(result.loadIcon(pm)))
    }.distinctBy { it.pkg }.sortedBy { it.name.lowercase() }
}

private fun openApp(ctx: android.content.Context, app: App) {
    ctx.packageManager.getLaunchIntentForPackage(app.pkg)?.let { intent ->
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(intent)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Launcher(requestHome: () -> Unit) {
    val ctx = LocalContext.current
    var apps by remember { mutableStateOf(installedApps(ctx)) }
    var search by remember { mutableStateOf("") }
    var setup by remember {
        mutableStateOf(!ctx.getSharedPreferences("setup", 0).getBoolean("done", false))
    }
    val homePageCount = maxOf(1, (apps.size + 23) / 24)
    val pager = rememberPagerState(pageCount = { homePageCount + 1 })
    val gestureNavigation = remember {
        Settings.Secure.getInt(ctx.contentResolver, "navigation_mode", 0) == 2
    }

    Box(Modifier.fillMaxSize().background(Color(0xFF090A0F))) {
        HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
            if (page < homePageCount) {
                val pageApps = apps.drop(page * 24).take(24)
                Column(
                    Modifier.fillMaxSize()
                        .padding(horizontal = 22.dp)
                        .padding(top = 58.dp, bottom = 120.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Good day", color = Color.LightGray)
                            Text(
                                "Your space",
                                fontSize = 31.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                        }
                        IconButton(onClick = { apps = installedApps(ctx) }) {
                            Icon(Icons.Default.Refresh, null, tint = Color.White)
                        }
                    }
                    Spacer(Modifier.height(26.dp))
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        verticalArrangement = Arrangement.spacedBy(22.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(pageApps, key = { it.pkg }) { app ->
                            AppTile(app) { openApp(ctx, app) }
                        }
                    }
                }

                Row(
                    Modifier.align(Alignment.BottomCenter)
                        .padding(bottom = 60.dp)
                        .fillMaxWidth(.88f)
                        .clip(RoundedCornerShape(30.dp))
                        .background(Color.White.copy(.15f))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    apps.take(4).forEach { app ->
                        AppTile(app, { openApp(ctx, app) }, compact = true)
                    }
                }
            } else {
                Column(
                    Modifier.fillMaxSize()
                        .padding(start = 22.dp, end = 22.dp, top = 62.dp, bottom = 112.dp)
                ) {
                    Text(
                        "App Library",
                        fontSize = 31.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                    Spacer(Modifier.height(16.dp))
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = { Text("Search apps") },
                        leadingIcon = { Icon(Icons.Default.Search, null) }
                    )
                    val filteredApps = apps.filter { it.name.contains(search, ignoreCase = true) }
                    val groups = filteredApps.groupBy { category(it.name) }.toSortedMap()
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        groups.forEach { (label, groupApps) ->
                            item(span = { GridItemSpan(2) }) {
                                Text(label, color = Color.LightGray, modifier = Modifier.padding(top = 10.dp))
                            }
                            items(groupApps, key = { it.pkg }) { app ->
                                Row(
                                    Modifier.clip(RoundedCornerShape(16.dp))
                                        .background(Color.White.copy(.08f))
                                        .clickable { openApp(ctx, app) }
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Image(
                                        bitmap = app.icon,
                                        contentDescription = app.name,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.size(42.dp).clip(RoundedCornerShape(12.dp))
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        app.name,
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Column(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 27.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                repeat(pager.pageCount) { index ->
                    Box(
                        Modifier.size(if (pager.currentPage == index) 7.dp else 5.dp)
                            .clip(CircleShape)
                            .background(
                                if (pager.currentPage == index) Color.White
                                else Color.White.copy(.35f)
                            )
                    )
                }
            }
            Spacer(Modifier.height(13.dp))
            Box(
                Modifier.width(112.dp).height(5.dp)
                    .clip(CircleShape).background(Color.White.copy(.9f))
            )
        }

        if (setup) {
            AlertDialog(
                onDismissRequest = { setup = false },
                title = { Text("Set up LithioFactor") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Choose LithioFactor as your Home app. For gesture navigation, open System → Gestures → Navigation mode.")
                        Text(
                            if (gestureNavigation) "Gesture navigation is enabled."
                            else "Gesture navigation is not enabled."
                        )
                        Text("Android 13+: after sideloading, open App info → ⋮ → Allow restricted settings before enabling Notification access or Accessibility.")
                        TextButton(onClick = { ctx.startActivity(Intent(Settings.ACTION_SETTINGS)) }) {
                            Text("Open Settings")
                        }
                        TextButton(
                            onClick = {
                                ctx.startActivity(
                                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                                        .setData(android.net.Uri.parse("package:${ctx.packageName}"))
                                )
                            }
                        ) { Text("App info") }
                        TextButton(
                            onClick = {
                                ctx.startActivity(Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"))
                            }
                        ) { Text("Notification access") }
                        TextButton(onClick = { ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }) {
                            Text("Accessibility")
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        ctx.getSharedPreferences("setup", 0).edit().putBoolean("done", true).apply()
                        setup = false
                    }) { Text("Finish") }
                },
                dismissButton = { TextButton(onClick = { setup = false }) { Text("Later") } }
            )
        }
    }
}

@Composable
private fun AppTile(app: App, onClick: () -> Unit, compact: Boolean = false) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(70.dp).clickable(onClick = onClick)
    ) {
        Image(
            bitmap = app.icon,
            contentDescription = app.name,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(if (compact) 48.dp else 58.dp)
                .clip(RoundedCornerShape(17.dp))
        )
        if (!compact) {
            Spacer(Modifier.height(5.dp))
            Text(
                app.name,
                color = Color.White,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun category(name: String): String = when {
    listOf("camera", "photo", "gallery", "video", "music", "spotify").any { name.contains(it, true) } -> "Creativity & Media"
    listOf("mail", "message", "phone", "contact", "chat").any { name.contains(it, true) } -> "Communication"
    listOf("map", "travel", "weather").any { name.contains(it, true) } -> "Travel & Weather"
    name.contains("game", true) -> "Games"
    else -> "Utilities & Other"
}
