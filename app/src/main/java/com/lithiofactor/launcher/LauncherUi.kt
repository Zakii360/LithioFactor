package com.lithiofactor.launcher

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

private val accentOptions = listOf(
    "#8FB7FF", "#B69CFF", "#FF9CB8", "#FFB47D", "#76D8C4", "#F5D47D"
)

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun LithioFactorLauncher(
    activity: MainActivity,
    widgetHost: AppWidgetHost,
    widgetIds: List<Int>,
    refreshVersion: Int,
    onAddWidget: () -> Unit,
    onPickIconPack: () -> Unit,
    onPickWallpaper: () -> Unit
) {
    val context = LocalContext.current
    val appearancePrefs = remember { context.getSharedPreferences("appearance", 0) }
    val setupPrefs = remember { context.getSharedPreferences("setup", 0) }
    val updatePrefs = remember { context.getSharedPreferences("updates", 0) }

    var apps by remember { mutableStateOf(emptyList<LauncherApp>()) }
    var order by remember { mutableStateOf(emptyList<String>()) }
    var homePackages by remember { mutableStateOf(emptySet<String>()) }
    var dockPackages by remember { mutableStateOf(emptyList<String>()) }
    var appSearch by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var sheet by remember {
        mutableStateOf(
            if (!setupPrefs.getBoolean("done", false) && !setupPrefs.getBoolean("dismissed", false)) "setup" else null
        )
    }
    var themeMode by remember { mutableStateOf(appearancePrefs.getString("theme", "dark") ?: "dark") }
    var accentHex by remember { mutableStateOf(appearancePrefs.getString("accent", accentOptions.first()) ?: accentOptions.first()) }
    var wallpaper by remember { mutableStateOf(appearancePrefs.getString("wallpaper", "aurora") ?: "aurora") }
    var wallpaperUri by remember { mutableStateOf(appearancePrefs.getString("wallpaper_uri", null)) }
    var wallpaperBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var gridColumns by remember { mutableIntStateOf(appearancePrefs.getInt("columns", 4).coerceIn(3, 5)) }
    var iconSize by remember { mutableFloatStateOf(appearancePrefs.getFloat("icon_size", 58f).coerceIn(42f, 76f)) }
    var showLabels by remember { mutableStateOf(appearancePrefs.getBoolean("labels", true)) }
    var islandEnabled by remember { mutableStateOf(context.getSharedPreferences("island", 0).getBoolean("enabled", false)) }
    var brightness by remember {
        mutableFloatStateOf(
            runCatching { Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f }
                .getOrDefault(0.55f).coerceIn(0f, 1f)
        )
    }
    var downloadId by remember { mutableLongStateOf(updatePrefs.getLong("download_id", -1L)) }
    var iconPackPackage by remember { mutableStateOf("") }
    val darkSystem = androidx.compose.foundation.isSystemInDarkTheme()
    val darkMode = themeMode == "dark" || (themeMode == "system" && darkSystem)
    val accent = remember(accentHex) {
        runCatching { Color(android.graphics.Color.parseColor(accentHex)) }.getOrDefault(Color(0xFF8FB7FF))
    }
    val scope = rememberCoroutineScope()

    LaunchedEffect(refreshVersion) {
        val loaded = withContext(Dispatchers.IO) { runCatching { loadInstalledApps(context) }.getOrDefault(emptyList()) }
        apps = loaded
        order = HomeLayoutStore.order(context, loaded)
        homePackages = HomeLayoutStore.home(context, loaded)
        dockPackages = HomeLayoutStore.dock(context, order)
        wallpaper = appearancePrefs.getString("wallpaper", "aurora") ?: "aurora"
        wallpaperUri = appearancePrefs.getString("wallpaper_uri", null)
        islandEnabled = context.getSharedPreferences("island", 0).getBoolean("enabled", false)
    }

    LaunchedEffect(wallpaperUri, wallpaper) {
        wallpaperBitmap = if (wallpaper == "photo" && !wallpaperUri.isNullOrBlank()) {
            withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(Uri.parse(wallpaperUri!!))?.use { stream ->
                        BitmapFactory.decodeStream(stream)?.asImageBitmap()
                    }
                }.getOrNull()
            }
        } else null
    }

    SideEffect {
        val controller = WindowInsetsControllerCompat(activity.window, activity.window.decorView)
        controller.isAppearanceLightStatusBars = !darkMode
        controller.isAppearanceLightNavigationBars = !darkMode
    }

    fun persistAppearance() {
        appearancePrefs.edit()
            .putString("theme", themeMode)
            .putString("accent", accentHex)
            .putString("wallpaper", wallpaper)
            .putInt("columns", gridColumns)
            .putFloat("icon_size", iconSize)
            .putBoolean("labels", showLabels)
            .apply()
    }

    fun toggleHome(app: LauncherApp) {
        homePackages = if (app.packageName in homePackages) homePackages - app.packageName else homePackages + app.packageName
        HomeLayoutStore.saveHome(context, homePackages)
        if (app.packageName !in homePackages) {
            dockPackages = dockPackages - app.packageName
            HomeLayoutStore.saveDock(context, dockPackages)
        }
    }

    fun toggleDock(app: LauncherApp) {
        if (app.packageName in dockPackages) {
            dockPackages = dockPackages - app.packageName
        } else if (dockPackages.size < 4) {
            dockPackages = dockPackages + app.packageName
            if (app.packageName !in homePackages) toggleHome(app)
        } else {
            android.widget.Toast.makeText(context, "The dock holds up to four apps.", android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        HomeLayoutStore.saveDock(context, dockPackages)
    }

    fun moveBy(app: LauncherApp, delta: Int) {
        if (delta == 0) return
        val homeOrder = order.filter { it in homePackages }.toMutableList()
        val index = homeOrder.indexOf(app.packageName)
        if (index < 0) return
        val target = (index + delta).coerceIn(0, homeOrder.lastIndex)
        if (target == index) return
        val moved = homeOrder.removeAt(index)
        homeOrder.add(target, moved)
        order = homeOrder + order.filterNot { it in homePackages }
        HomeLayoutStore.saveOrder(context, order)
    }

    val homeApps = remember(apps, order, homePackages) {
        order.mapNotNull { pkg -> apps.firstOrNull { it.packageName == pkg } }
            .filter { it.packageName in homePackages }
    }
    val slotsPerPage = gridColumns * 6
    val homePageCount = maxOf(1, (homeApps.size + slotsPerPage - 1) / slotsPerPage)
    val pager = rememberPagerState(pageCount = { homePageCount + 1 })
    val appCategories = remember(apps) { listOf("All") + apps.map { it.category }.distinct().sorted() }

    LithioTheme(dark = darkMode, accent = accent) {
        Box(
            Modifier.fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            WallpaperBackground(wallpaper = wallpaper, photo = wallpaperBitmap, darkMode = darkMode)

            HorizontalPager(
                state = pager,
                modifier = Modifier.fillMaxSize(),
                beyondViewportPageCount = 1
            ) { page ->
                if (page < homePageCount) {
                    HomePage(
                        page = page,
                        pageCount = homePageCount,
                        apps = homeApps.drop(page * slotsPerPage).take(slotsPerPage),
                        widgetHost = widgetHost,
                        widgetIds = if (page == 0) widgetIds else emptyList(),
                        activity = activity,
                        gridColumns = gridColumns,
                        iconSize = iconSize,
                        showLabels = showLabels,
                        onLaunch = activity::launchApp,
                        onAddWidget = onAddWidget,
                        onRemoveWidget = activity::removeWidget,
                        onSettings = { sheet = "settings" },
                        onControlCenter = { sheet = "control" },
                        onRefresh = { activity.requestRefresh() },
                        onToggleHome = ::toggleHome,
                        onToggleDock = ::toggleDock,
                        onMove = ::moveBy,
                        homePackages = homePackages,
                        dockPackages = dockPackages
                    )
                } else {
                    AppLibraryPage(
                        apps = apps,
                        query = appSearch,
                        onQueryChange = { appSearch = it },
                        categories = appCategories,
                        selectedCategory = selectedCategory,
                        onCategoryChange = { selectedCategory = it },
                        homePackages = homePackages,
                        dockPackages = dockPackages,
                        onLaunch = activity::launchApp,
                        onToggleHome = ::toggleHome,
                        onToggleDock = ::toggleDock,
                        onAppInfo = activity::openAppInfo,
                        onUninstall = activity::uninstallApp
                    )
                }
            }

            val dockApps = dockPackages.mapNotNull { packageName ->
                apps.firstOrNull { it.packageName == packageName }
            }
            Column(
                Modifier.align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp)
                    .padding(bottom = if (activity.gestureNavigationEnabled) 10.dp else 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(bottom = 13.dp)
                ) {
                    repeat(homePageCount + 1) { index ->
                        val selected = pager.currentPage == index
                        val width by androidx.compose.animation.core.animateDpAsState(if (selected) 19.dp else 6.dp, label = "pageIndicator")
                        Box(
                            Modifier.width(width).height(6.dp)
                                .clip(CircleShape)
                                .background(if (selected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onBackground.copy(.35f))
                        )
                    }
                }

                Row(
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(31.dp))
                        .background(if (darkMode) Color(0xA52A3040) else Color(0xDDFBFCFF))
                        .padding(horizontal = 9.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    dockApps.forEach { app ->
                        AppTile(
                            app = app,
                            compact = true,
                            iconSize = 48f,
                            showLabel = false,
                            inHome = app.packageName in homePackages,
                            inDock = true,
                            onClick = { activity.launchApp(app.packageName) },
                            onToggleHome = { toggleHome(app) },
                            onToggleDock = { toggleDock(app) },
                            onMove = { delta -> moveBy(app, delta) },
                            onAppInfo = { activity.openAppInfo(app.packageName) },
                            onUninstall = { activity.uninstallApp(app.packageName) }
                        )
                    }
                    if (dockApps.size < 4) {
                        Box(
                            Modifier.size(48.dp).clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.onSurface.copy(.08f))
                                .clickable {
                                    scope.launch { pager.animateScrollToPage(homePageCount) }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Add, "Add dock app", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (dockApps.isEmpty()) {
                        Text("Pin apps to your dock", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (activity.gestureNavigationEnabled) {
                    Box(
                        Modifier.padding(top = 12.dp)
                            .width(108.dp).height(5.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onBackground.copy(.82f))
                    )
                }
            }
        }
    }

    when (sheet) {
        "setup" -> SetupSheet(
            isHome = activity.isDefaultHome(),
            hasOverlay = Settings.canDrawOverlays(activity),
            hasNotificationAccess = activity.hasNotificationAccess(),
            gestureNavigation = activity.gestureNavigationEnabled,
            onHome = activity::requestHomeRole,
            onGestureSettings = { activity.startSystemSettings(Intent(Settings.ACTION_SETTINGS)) },
            onOverlay = { activity.startSystemSettings(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + context.packageName))) },
            onNotification = { activity.startSystemSettings(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) },
            onDone = {
                setupPrefs.edit().putBoolean("done", true).putBoolean("dismissed", true).apply()
                sheet = null
            },
            onLater = {
                setupPrefs.edit().putBoolean("dismissed", true).apply()
                sheet = null
            }
        )
        "control" -> ControlCenterSheet(
            brightness = brightness,
            onBrightnessChange = { value ->
                brightness = value
                if (Settings.System.canWrite(context)) {
                    runCatching {
                        Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, (value * 255).roundToInt())
                    }
                }
            },
            onBrightnessPermission = {
                activity.startSystemSettings(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + context.packageName)))
            },
            onFlashlight = activity::toggleTorch,
            onOpenSystem = activity::startSystemSettings,
            onDismiss = { sheet = null }
        )
        "settings" -> SettingsSheet(
            themeMode = themeMode,
            onThemeMode = { themeMode = it; persistAppearance() },
            accentHex = accentHex,
            onAccent = { accentHex = it; persistAppearance() },
            wallpaper = wallpaper,
            onWallpaper = {
                wallpaper = it
                if (it != "photo") appearancePrefs.edit().putString("wallpaper", it).apply()
                else onPickWallpaper()
            },
            onPickWallpaper = onPickWallpaper,
            gridColumns = gridColumns,
            onGridColumns = { gridColumns = it; persistAppearance() },
            iconSize = iconSize,
            onIconSize = { iconSize = it; persistAppearance() },
            showLabels = showLabels,
            onLabels = { showLabels = it; persistAppearance() },
            islandEnabled = islandEnabled,
            onIsland = {
                if (it) activity.enableIsland() else activity.disableIsland()
                islandEnabled = it
            },
            onWidgets = onAddWidget,
            onIconPack = onPickIconPack,
            onSetup = { sheet = "setup" },
            onUpdates = { sheet = "updates" },
            onNotificationSettings = { activity.startSystemSettings(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) },
            onHomeSettings = { activity.startSystemSettings(Intent(Settings.ACTION_HOME_SETTINGS)) },
            onBatterySettings = { activity.startSystemSettings(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) },
            onAppInfo = { activity.startSystemSettings(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + context.packageName))) },
            onDismiss = { sheet = null }
        )
        "updates" -> UpdaterSheet(
            downloadId = downloadId,
            onDownloadId = {
                downloadId = it
                updatePrefs.edit().putLong("download_id", it).apply()
            },
            onDismiss = { sheet = null }
        )
        else -> Unit
    }

    if (activity.selectedIconPackUri != null) {
        IconPackImportDialog(
            value = iconPackPackage,
            onValueChange = { iconPackPackage = it },
            onImport = {
                val success = activity.importSelectedIconPack(iconPackPackage)
                if (success) {
                    iconPackPackage = ""
                    android.widget.Toast.makeText(context, "Icon pack imported.", android.widget.Toast.LENGTH_SHORT).show()
                } else {
                    android.widget.Toast.makeText(context, "Could not read appfilter.xml or the icon pack resources.", android.widget.Toast.LENGTH_LONG).show()
                }
            },
            onDismiss = activity::clearSelectedIconPack
        )
    }
}

@Composable
private fun WallpaperBackground(wallpaper: String, photo: ImageBitmap?, darkMode: Boolean) {
    val gradient = when (wallpaper) {
        "midnight" -> listOf(Color(0xFF111C35), Color(0xFF25335A), Color(0xFF080B12))
        "sunset" -> listOf(Color(0xFF452650), Color(0xFFAF5B68), Color(0xFF1A1B35))
        "mint" -> listOf(Color(0xFF0A4140), Color(0xFF287F76), Color(0xFF101923))
        "paper" -> listOf(Color(0xFFE7E5E0), Color(0xFFD6E1E7), Color(0xFFF0E8E0))
        "photo" -> listOf(Color(0xFF172033), Color(0xFF0B101A), Color(0xFF080B12))
        else -> listOf(Color(0xFF19384A), Color(0xFF39406B), Color(0xFF1A1E3C))
    }
    Box(Modifier.fillMaxSize().background(Brush.linearGradient(gradient))) {
        if (photo != null) {
            Image(
                bitmap = photo,
                contentDescription = "Selected home-screen wallpaper",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Box(
                Modifier.align(Alignment.TopEnd).padding(top = 100.dp, end = 16.dp)
                    .size(220.dp).blur(75.dp)
                    .background(Color(0xFF88A8FF).copy(.35f), CircleShape)
            )
            Box(
                Modifier.align(Alignment.BottomStart).padding(bottom = 190.dp, start = 12.dp)
                    .size(260.dp).blur(85.dp)
                    .background(Color(0xFF8D6BCC).copy(.34f), CircleShape)
            )
        }
        Box(Modifier.fillMaxSize().background(if (darkMode) Color(0x66070B13) else Color(0x22FFFFFF)))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomePage(
    page: Int,
    pageCount: Int,
    apps: List<LauncherApp>,
    widgetHost: AppWidgetHost,
    widgetIds: List<Int>,
    activity: MainActivity,
    gridColumns: Int,
    iconSize: Float,
    showLabels: Boolean,
    onLaunch: (String) -> Unit,
    onAddWidget: () -> Unit,
    onRemoveWidget: (Int) -> Unit,
    onSettings: () -> Unit,
    onControlCenter: () -> Unit,
    onRefresh: () -> Unit,
    onToggleHome: (LauncherApp) -> Unit,
    onToggleDock: (LauncherApp) -> Unit,
    onMove: (LauncherApp, Int) -> Unit,
    homePackages: Set<String>,
    dockPackages: List<String>
) {
    val greeting = when (LocalTime.now().hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..21 -> "Good evening"
        else -> "Welcome back"
    }
    val date = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, MMMM d"))
    Column(
        Modifier.fillMaxSize()
            .padding(horizontal = 22.dp)
            .padding(top = 14.dp, bottom = 150.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Image(
                    painter = painterResource(R.drawable.lithiofactor_wordmark),
                    contentDescription = "LithioFactor",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.width(130.dp).height(24.dp)
                )
                Text(date, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                Text(greeting, color = MaterialTheme.colorScheme.onBackground, fontSize = 29.sp, fontWeight = FontWeight.SemiBold)
            }
            HeaderAction(Icons.Default.Refresh, "Refresh apps", onRefresh)
            Spacer(Modifier.width(2.dp))
            HeaderAction(Icons.Default.Tune, "Control Center", onControlCenter)
            Spacer(Modifier.width(2.dp))
            HeaderAction(Icons.Default.Settings, "Settings", onSettings)
        }

        Spacer(Modifier.height(19.dp))
        if (page == 0) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Widgets", color = MaterialTheme.colorScheme.onBackground, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onAddWidget, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                    Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add")
                }
            }
            if (widgetIds.isEmpty()) {
                Row(
                    Modifier.fillMaxWidth().height(74.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(MaterialTheme.colorScheme.surface.copy(.78f))
                        .clickable(onClick = onAddWidget)
                        .padding(horizontal = 17.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(42.dp).clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Widgets, null, tint = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(Modifier.width(13.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("Make this page yours", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium)
                        Text("Add a clock, calendar, weather or other widget.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                    Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyRow(
                    modifier = Modifier.fillMaxWidth().height(160.dp),
                    horizontalArrangement = Arrangement.spacedBy(11.dp)
                ) {
                    items(widgetIds, key = { it }) { widgetId ->
                        val info = remember(widgetId) { AppWidgetManager.getInstance(activity).getAppWidgetInfo(widgetId) }
                        if (info != null) {
                            Box(
                                Modifier.width(250.dp).fillMaxHeight()
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(MaterialTheme.colorScheme.surface.copy(.9f))
                            ) {
                                AndroidView(
                                    factory = { widgetHost.createView(activity, widgetId, info).apply { setAppWidget(widgetId, info) } },
                                    modifier = Modifier.fillMaxSize()
                                )
                                IconButton(
                                    onClick = { onRemoveWidget(widgetId) },
                                    modifier = Modifier.align(Alignment.TopEnd).padding(5.dp)
                                        .size(30.dp).clip(CircleShape)
                                        .background(Color.Black.copy(.45f))
                                ) {
                                    Icon(Icons.Default.Close, "Remove widget", tint = Color.White, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                    item {
                        Box(
                            Modifier.width(88.dp).fillMaxHeight()
                                .clip(RoundedCornerShape(22.dp))
                                .background(MaterialTheme.colorScheme.surface.copy(.6f))
                                .clickable(onClick = onAddWidget),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Add, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(25.dp))
                                Text("Add", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(15.dp))
        } else {
            Text("Your apps", color = MaterialTheme.colorScheme.onBackground, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Text("Page " + (page + 1) + " of " + pageCount, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
            Spacer(Modifier.height(12.dp))
        }

        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 8.dp)) {
            Text(if (page == 0) "All your essentials" else "More apps", color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            Text(apps.size.toString() + " apps", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
        }
        if (apps.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Apps, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(38.dp))
                    Text("Your Home page is empty", color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Medium)
                    Text("Open App Library and pin some apps here.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(gridColumns),
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(top = 8.dp, bottom = 10.dp)
            ) {
                gridItems(apps, key = { it.packageName }) { app ->
                    AppTile(
                        app = app,
                        compact = false,
                        iconSize = iconSize,
                        showLabel = showLabels,
                        inHome = app.packageName in homePackages,
                        inDock = app.packageName in dockPackages,
                        onClick = { onLaunch(app.packageName) },
                        onToggleHome = { onToggleHome(app) },
                        onToggleDock = { onToggleDock(app) },
                        onMove = { delta -> onMove(app, delta) },
                        onAppInfo = { activity.openAppInfo(app.packageName) },
                        onUninstall = { activity.uninstallApp(app.packageName) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppLibraryPage(
    apps: List<LauncherApp>,
    query: String,
    onQueryChange: (String) -> Unit,
    categories: List<String>,
    selectedCategory: String,
    onCategoryChange: (String) -> Unit,
    homePackages: Set<String>,
    dockPackages: List<String>,
    onLaunch: (String) -> Unit,
    onToggleHome: (LauncherApp) -> Unit,
    onToggleDock: (LauncherApp) -> Unit,
    onAppInfo: (String) -> Unit,
    onUninstall: (String) -> Unit
) {
    val filtered = remember(apps, query, selectedCategory) {
        apps.filter { app ->
            (selectedCategory == "All" || app.category == selectedCategory) &&
                (query.isBlank() || app.name.contains(query, true) || app.packageName.contains(query, true))
        }
    }
    val grouped = remember(filtered) { filtered.groupBy { it.category }.toSortedMap() }
    Column(
        Modifier.fillMaxSize()
            .padding(horizontal = 22.dp)
            .padding(top = 21.dp, bottom = 150.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("App Library", color = MaterialTheme.colorScheme.onBackground, fontSize = 30.sp, fontWeight = FontWeight.SemiBold)
                Text(apps.size.toString() + " installed apps, organised for you", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
            Box(
                Modifier.size(42.dp).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface.copy(.85f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Apps, null, tint = MaterialTheme.colorScheme.primary)
            }
        }
        Spacer(Modifier.height(18.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surface.copy(.92f))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(10.dp))
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.weight(1f),
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                decorationBox = { inner ->
                    Box {
                        if (query.isBlank()) {
                            Text("Search apps or packages", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                        }
                        inner()
                    }
                }
            )
            if (query.isNotBlank()) {
                Icon(Icons.Default.Close, "Clear search", tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp).clickable { onQueryChange("") })
            }
        }
        Spacer(Modifier.height(12.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            items(categories, key = { it }) { category ->
                FilterChip(
                    selected = selectedCategory == category,
                    onClick = { onCategoryChange(category) },
                    label = { Text(category) }
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        if (filtered.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(38.dp))
                    Text("No apps found", color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.SemiBold)
                    Text("Try another name or category.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.weight(1f).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp),
                contentPadding = PaddingValues(bottom = 20.dp)
            ) {
                grouped.forEach { (category, categoryApps) ->
                    item(span = { GridItemSpan(2) }, key = "section-$category") {
                        Text(category, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(start = 2.dp, top = 7.dp, bottom = 1.dp))
                    }
                    gridItems(categoryApps, key = { it.packageName }) { app ->
                        LibraryAppCard(
                            app = app,
                            inHome = app.packageName in homePackages,
                            inDock = app.packageName in dockPackages,
                            onLaunch = { onLaunch(app.packageName) },
                            onToggleHome = { onToggleHome(app) },
                            onToggleDock = { onToggleDock(app) },
                            onAppInfo = { onAppInfo(app.packageName) },
                            onUninstall = { onUninstall(app.packageName) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LibraryAppCard(
    app: LauncherApp,
    inHome: Boolean,
    inDock: Boolean,
    onLaunch: () -> Unit,
    onToggleHome: () -> Unit,
    onToggleDock: () -> Unit,
    onAppInfo: () -> Unit,
    onUninstall: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surface.copy(.82f))
                .combinedClickable(onClick = onLaunch, onLongClick = { menuOpen = true })
                .padding(horizontal = 11.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(app.icon, app.name, Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(app.name, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(if (inHome) "On Home" else app.category, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
            Icon(Icons.Default.MoreHoriz, "App options", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(text = { Text(if (inHome) "Remove from Home" else "Add to Home") }, onClick = { onToggleHome(); menuOpen = false })
            DropdownMenuItem(text = { Text(if (inDock) "Remove from Dock" else "Add to Dock") }, onClick = { onToggleDock(); menuOpen = false })
            DropdownMenuItem(text = { Text("App info") }, onClick = { onAppInfo(); menuOpen = false })
            DropdownMenuItem(text = { Text("Uninstall") }, onClick = { onUninstall(); menuOpen = false })
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppTile(
    app: LauncherApp,
    compact: Boolean,
    iconSize: Float,
    showLabel: Boolean,
    inHome: Boolean,
    inDock: Boolean,
    onClick: () -> Unit,
    onToggleHome: () -> Unit,
    onToggleDock: () -> Unit,
    onMove: (Int) -> Unit,
    onAppInfo: () -> Unit,
    onUninstall: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    val size = (if (compact) iconSize * .83f else iconSize).coerceIn(38f, 76f)
    Box {
        Column(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .combinedClickable(onClick = onClick, onLongClick = { menuOpen = true })
                .padding(vertical = if (compact) 0.dp else 3.dp, horizontal = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                bitmap = app.icon,
                contentDescription = app.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(size.dp).clip(RoundedCornerShape((size * .27f).dp))
            )
            if (showLabel) {
                Spacer(Modifier.height(6.dp))
                Text(
                    app.name,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = if (compact) 10.sp else 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
        DropdownMenuItem(text = { Text(if (inHome) "Remove from Home" else "Add to Home") }, onClick = { onToggleHome(); menuOpen = false })
        DropdownMenuItem(text = { Text(if (inDock) "Remove from Dock" else "Add to Dock") }, onClick = { onToggleDock(); menuOpen = false })
        if (inHome) {
            DropdownMenuItem(text = { Text("Move earlier") }, onClick = { onMove(-1); menuOpen = false })
            DropdownMenuItem(text = { Text("Move later") }, onClick = { onMove(1); menuOpen = false })
        }
        DropdownMenuItem(text = { Text("App info") }, onClick = { onAppInfo(); menuOpen = false })
        DropdownMenuItem(text = { Text("Uninstall") }, onClick = { onUninstall(); menuOpen = false })
        }
    }
}

@Composable
private fun HeaderAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit
) {
    Box(
        Modifier.size(38.dp).clip(CircleShape)
            .background(MaterialTheme.colorScheme.surface.copy(.77f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, description, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(19.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsSheet(
    themeMode: String,
    onThemeMode: (String) -> Unit,
    accentHex: String,
    onAccent: (String) -> Unit,
    wallpaper: String,
    onWallpaper: (String) -> Unit,
    onPickWallpaper: () -> Unit,
    gridColumns: Int,
    onGridColumns: (Int) -> Unit,
    iconSize: Float,
    onIconSize: (Float) -> Unit,
    showLabels: Boolean,
    onLabels: (Boolean) -> Unit,
    islandEnabled: Boolean,
    onIsland: (Boolean) -> Unit,
    onWidgets: () -> Unit,
    onIconPack: () -> Unit,
    onSetup: () -> Unit,
    onUpdates: () -> Unit,
    onNotificationSettings: () -> Unit,
    onHomeSettings: () -> Unit,
    onBatterySettings: () -> Unit,
    onAppInfo: () -> Unit,
    onDismiss: () -> Unit
) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 23.dp).padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(17.dp)
        ) {
            SheetHeader("Personalize", "Make LithioFactor feel like yours", onDismiss)
            SettingsSection("Appearance")
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                listOf("system" to "System", "light" to "Light", "dark" to "Dark").forEach { (value, label) ->
                    FilterChip(selected = themeMode == value, onClick = { onThemeMode(value) }, label = { Text(label) })
                }
            }
            Text("Accent colour", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(13.dp), verticalAlignment = Alignment.CenterVertically) {
                accentOptions.forEach { hex ->
                    val color = Color(android.graphics.Color.parseColor(hex))
                    Box(
                        Modifier.size(33.dp).clip(CircleShape)
                            .background(color)
                            .clickable { onAccent(hex) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (accentHex == hex) Icon(Icons.Default.Check, null, tint = Color(0xFF18202D), modifier = Modifier.size(19.dp))
                    }
                }
            }
            Text("Wallpaper", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("aurora" to "Aurora", "midnight" to "Midnight", "sunset" to "Sunset", "mint" to "Mint", "paper" to "Paper", "photo" to "Photo").forEach { (id, label) ->
                    FilterChip(selected = wallpaper == id, onClick = { onWallpaper(id) }, label = { Text(label) })
                }
            }
            if (wallpaper == "photo") {
                OutlinedButton(onClick = onPickWallpaper, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Palette, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Choose another photo")
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(.3f))
            SettingsSection("Home screen")
            Text("App grid", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(3, 4, 5).forEach { columns ->
                    FilterChip(selected = gridColumns == columns, onClick = { onGridColumns(columns) }, label = { Text("$columns columns") })
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Icon size", color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.weight(1f))
                    Text(iconSize.roundToInt().toString() + " dp", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                }
                Slider(value = iconSize, onValueChange = onIconSize, valueRange = 42f..76f)
            }
            PreferenceSwitch("App labels", "Show app names beneath icons", showLabels, onLabels)
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(.3f))
            SettingsSection("Features")
            PreferenceSwitch("Dynamic Island", "Floating media and notification indicator", islandEnabled, onIsland)
            SettingsAction("Widgets", "Add Android home-screen widgets", Icons.Default.Widgets, onWidgets)
            SettingsAction("Icon pack", "Import appfilter.xml from an installed icon pack", Icons.Default.Palette, onIconPack)
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(.3f))
            SettingsSection("Device & app")
            SettingsAction("Setup checklist", "Review default Home and optional permissions", Icons.Default.CheckCircle, onSetup)
            SettingsAction("Notification access", "Manage notification listener access", Icons.Default.Notifications, onNotificationSettings)
            SettingsAction("Default launcher", "Open Android Home app settings", Icons.Default.Home, onHomeSettings)
            SettingsAction("Battery optimization", "Review background restrictions that can stop the live island", Icons.Default.BatteryChargingFull, onBatterySettings)
            SettingsAction("Check for updates", "Find the latest signed APK", Icons.Default.SystemUpdate, onUpdates)
            SettingsAction("App info", "Android permissions, storage and system details", Icons.Default.Info, onAppInfo)
            Text("LithioFactor runs locally. Notification and media metadata stay on this device.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ControlCenterSheet(
    brightness: Float,
    onBrightnessChange: (Float) -> Unit,
    onBrightnessPermission: () -> Unit,
    onFlashlight: () -> Unit,
    onOpenSystem: (Intent) -> Unit,
    onDismiss: () -> Unit
) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val hasWrite = Settings.System.canWrite(context)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 23.dp).padding(bottom = 34.dp),
            verticalArrangement = Arrangement.spacedBy(17.dp)
        ) {
            SheetHeader("Control Center", "Quick access to your device settings", onDismiss)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ControlTile("Internet", Icons.Default.Wifi, Modifier.weight(1f)) {
                    onOpenSystem(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY))
                }
                ControlTile("Bluetooth", Icons.Default.Bluetooth, Modifier.weight(1f)) {
                    onOpenSystem(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                }
                ControlTile("Airplane", Icons.Default.Flight, Modifier.weight(1f)) {
                    onOpenSystem(Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ControlTile("Flashlight", Icons.Default.FlashlightOn, Modifier.weight(1f), onFlashlight)
                ControlTile("Location", Icons.Default.LocationOn, Modifier.weight(1f)) {
                    onOpenSystem(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                }
                ControlTile("Sound", Icons.Default.VolumeUp, Modifier.weight(1f)) {
                    onOpenSystem(Intent(Settings.ACTION_SOUND_SETTINGS))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ControlTile("Display", Icons.Default.Brightness6, Modifier.weight(1f)) {
                    onOpenSystem(Intent(Settings.ACTION_DISPLAY_SETTINGS))
                }
                ControlTile("Do Not Disturb", Icons.Default.Notifications, Modifier.weight(1f)) {
                    onOpenSystem(Intent(Settings.ACTION_ZEN_MODE_PRIORITY_SETTINGS))
                }
                ControlTile("Battery", Icons.Default.BatteryChargingFull, Modifier.weight(1f)) {
                    onOpenSystem(Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS))
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(.74f))
                    .padding(17.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Brightness6, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(9.dp))
                    Text("Brightness", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.weight(1f))
                    Text((brightness * 100).roundToInt().toString() + "%", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                }
                Slider(value = brightness, onValueChange = onBrightnessChange, enabled = hasWrite)
                if (!hasWrite) {
                    TextButton(onClick = onBrightnessPermission) { Text("Allow LithioFactor to change brightness") }
                }
            }
            Text("Android protects several system toggles. Connectivity, location and sound controls open the relevant Android panel rather than bypassing system permissions.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UpdaterSheet(
    downloadId: Long,
    onDownloadId: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    var checking by remember { mutableStateOf(true) }
    var release by remember { mutableStateOf<Release?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf("Checking GitHub Releases…") }
    val currentVersion = BuildConfig.VERSION_NAME

    LaunchedEffect(Unit) {
        val result = withContext(Dispatchers.IO) { runCatching { GithubUpdater.latest() } }
        checking = false
        release = result.getOrNull()
        error = result.exceptionOrNull()?.message
        message = when {
            error != null -> "Could not check for updates. " + error
            release == null -> "No published APK was found. Check the Releases page."
            compareVersions(release!!.tag, currentVersion) > 0 -> "A newer version is ready."
            else -> "You are up to date."
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 23.dp).padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SheetHeader("Software update", "Installed version $currentVersion", onDismiss)
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(21.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(.7f))
                    .padding(17.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(47.dp).clip(RoundedCornerShape(15.dp)).background(MaterialTheme.colorScheme.primary.copy(.16f)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Cloud, null, tint = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.width(13.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(if (checking) "Checking releases" else release?.tag ?: "No release", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                    Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
            }
            if (downloadId >= 0) {
                Text("A download was started. When it finishes, use Install to hand the APK to Android.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                OutlinedButton(
                    onClick = {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/Zakii360/LithioFactor/releases")))
                    },
                    modifier = Modifier.weight(1f)
                ) { Text("Releases") }
                Button(
                    onClick = {
                        val found = release ?: return@Button
                        runCatching {
                            onDownloadId(GithubUpdater.download(context, found.apk))
                            message = "Download started. Android will show its download notification."
                        }.onFailure { message = "Download failed: " + it.message }
                    },
                    enabled = !checking && release != null && compareVersions(release?.tag.orEmpty(), currentVersion) > 0,
                    modifier = Modifier.weight(1f)
                ) { Text("Download") }
            }
            OutlinedButton(
                onClick = { message = GithubUpdater.installDownloaded(context, downloadId) },
                enabled = downloadId >= 0,
                modifier = Modifier.fillMaxWidth()
            ) { Text("Install downloaded update") }
            Text("LithioFactor never installs an update silently. Android always shows its package installer, and the same release signing key must be used for future versions.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
        }
    }
}

private fun compareVersions(left: String, right: String): Int {
    fun parts(value: String) = value.removePrefix("v").substringBefore("-").split(".").map { it.toIntOrNull() ?: 0 }
    val a = parts(left)
    val b = parts(right)
    for (index in 0 until maxOf(a.size, b.size)) {
        val comparison = (a.getOrElse(index) { 0 }).compareTo(b.getOrElse(index) { 0 })
        if (comparison != 0) return comparison
    }
    return 0
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SetupSheet(
    isHome: Boolean,
    hasOverlay: Boolean,
    hasNotificationAccess: Boolean,
    gestureNavigation: Boolean,
    onHome: () -> Unit,
    onOverlay: () -> Unit,
    onNotification: () -> Unit,
    onGestureSettings: () -> Unit,
    onDone: () -> Unit,
    onLater: () -> Unit
) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val progress = listOf(isHome, hasOverlay, hasNotificationAccess).count { it }
    ModalBottomSheet(onDismissRequest = onLater, sheetState = state) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 23.dp).padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            Text("Welcome to LithioFactor", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            Text("Set up the launcher and turn on optional features whenever you need them.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                LinearProgressIndicator(progress = { progress / 3f }, modifier = Modifier.weight(1f).height(6.dp).clip(CircleShape))
                Spacer(Modifier.width(12.dp))
                Text("$progress of 3", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
            }
            SetupAction("Default Home app", "Use LithioFactor when you press Home", isHome, onHome)
            SetupAction("Display over other apps", "Required only for the floating Dynamic Island", hasOverlay, onOverlay)
            SetupAction("Notification access", "Reads notification metadata for the live indicator", hasNotificationAccess, onNotification)
            SetupAction("Gesture navigation", if (gestureNavigation) "Gesture navigation is enabled." else "Enable gesture navigation in Android system settings to show the matching Home indicator.", gestureNavigation, onGestureSettings)
            Text("Android 13 and newer may block notification access for sideloaded apps. Open LithioFactor's App info, open the three-dot menu, choose Allow restricted settings, then enable Notification access.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onLater, modifier = Modifier.weight(1f)) { Text("Later") }
                Button(onClick = onDone, modifier = Modifier.weight(1f)) { Text("Finish setup") }
            }
        }
    }
}

@Composable
private fun SetupAction(
    title: String,
    detail: String,
    complete: Boolean,
    onClick: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(.66f))
            .clickable(onClick = onClick).padding(13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(if (complete) Icons.Default.CheckCircle else Icons.Default.ChevronRight, null,
            tint = if (complete) Color(0xFF59BD91) else MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium)
            Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun SheetHeader(title: String, subtitle: String, onDismiss: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
        IconButton(onClick = onDismiss) {
            Icon(Icons.Default.Close, "Close", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SettingsSection(title: String) {
    Text(title, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun PreferenceSwitch(title: String, detail: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium)
            Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SettingsAction(
    title: String,
    detail: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(.55f))
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium)
            Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
        Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(19.dp))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ControlTile(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier.clip(RoundedCornerShape(19.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(.72f))
            .combinedClickable(onClick = onClick)
            .padding(vertical = 15.dp, horizontal = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(23.dp))
        Text(title, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun IconPackImportDialog(
    value: String,
    onValueChange: (String) -> Unit,
    onImport: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Import icon pack") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Choose the installed icon pack's package ID. LithioFactor reads the pack's appfilter.xml mappings and applies matching drawables.")
                OutlinedTextField(value = value, onValueChange = onValueChange, singleLine = true, label = { Text("Icon pack package ID") })
            }
        },
        confirmButton = { TextButton(onClick = onImport, enabled = value.isNotBlank()) { Text("Import") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
