package com.lithiofactor.launcher

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.LaptopMac
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val MacWhite = Color(0xFFF5F5F7)
private val MacGlassDark = Color(0xD91C1C20)
private val MacGlassLight = Color(0xDDF7F7F9)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MacDesktopSurface(
    apps: List<LauncherApp>,
    homePackages: Set<String>,
    dockPackages: List<String>,
    darkMode: Boolean,
    widgetHost: AppWidgetHost,
    widgetIds: List<Int>,
    activity: MainActivity,
    onSettings: () -> Unit,
    onControlCenter: () -> Unit,
    onAddWidget: () -> Unit,
    onRemoveWidget: (Int) -> Unit,
    onToggleHome: (LauncherApp) -> Unit,
    onToggleDock: (LauncherApp) -> Unit
) {
    var showFinder by remember { mutableStateOf(false) }
    var showLaunchpad by remember { mutableStateOf(false) }
    var finderQuery by remember { mutableStateOf("") }
    var launchpadQuery by remember { mutableStateOf("") }
    var now by remember { mutableStateOf(LocalDateTime.now()) }

    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(15_000)
        }
    }

    val dockApps = remember(apps, dockPackages) {
        dockPackages.mapNotNull { pkg -> apps.firstOrNull { it.packageName == pkg } }
    }
    val desktopApps = remember(apps, homePackages) {
        apps.filter { it.packageName in homePackages }.take(12)
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val compact = maxWidth < 430.dp
        val glass = if (darkMode) MacGlassDark else MacGlassLight
        val ink = if (darkMode) MacWhite else Color(0xFF242428)
        val muted = if (darkMode) Color(0xFFBFC3CD) else Color(0xFF5D6068)

        MacMenuBar(
            now = now,
            darkMode = darkMode,
            compact = compact,
            onFinder = { showFinder = true; showLaunchpad = false },
            onLaunchpad = { showLaunchpad = true; showFinder = false },
            onControlCenter = onControlCenter
        )

        Column(
            Modifier.fillMaxSize()
                .padding(top = 38.dp, bottom = 92.dp)
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(13.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                MacClockWidget(now = now, darkMode = darkMode)
                if (widgetIds.isNotEmpty()) {
                    val widgetId = widgetIds.first()
                    val widgetInfo = remember(widgetId) {
                        runCatching { AppWidgetManager.getInstance(activity).getAppWidgetInfo(widgetId) }.getOrNull()
                    }
                    if (widgetInfo != null) {
                        Box(
                            Modifier.weight(1f).height(104.dp)
                                .clip(RoundedCornerShape(17.dp))
                                .background(glass)
                                .border(1.dp, Color.White.copy(if (darkMode) .13f else .48f), RoundedCornerShape(17.dp))
                                .padding(5.dp)
                        ) {
                            AndroidView(
                                factory = {
                                    widgetHost.createView(activity, widgetId, widgetInfo).apply {
                                        setAppWidget(widgetId, widgetInfo)
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                            Icon(
                                Icons.Default.Close,
                                "Remove widget",
                                tint = Color.White,
                                modifier = Modifier.align(Alignment.TopEnd).padding(5.dp)
                                    .size(21.dp).clip(CircleShape)
                                    .background(Color.Black.copy(.56f))
                                    .clickable { onRemoveWidget(widgetId) }
                                    .padding(3.dp)
                            )
                        }
                    }
                } else {
                    MacDesktopInfoCard(
                        modifier = Modifier.weight(1f),
                        darkMode = darkMode,
                        ink = ink,
                        muted = muted,
                        onAddWidget = onAddWidget
                    )
                }
            }

            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Desktop",
                    color = Color.White.copy(.88f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.weight(1f))
                Text(
                    "${apps.size} applications",
                    color = Color.White.copy(.68f),
                    fontSize = 11.sp
                )
            }

            LazyVerticalGrid(
                columns = GridCells.Adaptive(if (compact) 70.dp else 82.dp),
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(13.dp),
                contentPadding = PaddingValues(bottom = 8.dp)
            ) {
                item(key = "macintosh-hd") {
                    MacDesktopSystemShortcut(
                        label = "Macintosh HD",
                        icon = Icons.Default.Folder,
                        onClick = { showFinder = true; showLaunchpad = false }
                    )
                }
                items(desktopApps, key = { it.packageName }) { app ->
                    MacDesktopAppShortcut(
                        app = app,
                        darkMode = darkMode,
                        inDock = app.packageName in dockPackages,
                        onLaunch = { activity.launchApp(app.packageName) },
                        onToggleHome = { onToggleHome(app) },
                        onToggleDock = { onToggleDock(app) },
                        onAppInfo = { activity.openAppInfo(app.packageName) },
                        onUninstall = { activity.uninstallApp(app.packageName) }
                    )
                }
                item(key = "add-widget-shortcut") {
                    MacDesktopSystemShortcut(
                        label = "Add Widget",
                        icon = Icons.Default.CalendarMonth,
                        onClick = onAddWidget
                    )
                }
            }
        }

        MacDock(
            modifier = Modifier.align(Alignment.BottomCenter),
            apps = dockApps,
            darkMode = darkMode,
            onFinder = { showFinder = true; showLaunchpad = false },
            onLaunchpad = { showLaunchpad = true; showFinder = false },
            onSettings = onSettings,
            onLaunch = activity::launchApp
        )

        AnimatedVisibility(
            visible = showFinder,
            modifier = Modifier.align(Alignment.Center)
                .fillMaxWidth()
                .fillMaxHeight(.80f)
                .padding(horizontal = if (compact) 10.dp else 34.dp)
                .padding(bottom = 42.dp),
            enter = fadeIn() + scaleIn(initialScale = .94f),
            exit = fadeOut() + scaleOut(targetScale = .96f)
        ) {
            MacFinderWindow(
                apps = apps,
                query = finderQuery,
                onQueryChange = { finderQuery = it },
                darkMode = darkMode,
                onClose = { showFinder = false },
                onLaunch = { activity.launchApp(it); showFinder = false },
                onAppInfo = activity::openAppInfo
            )
        }

        AnimatedVisibility(
            visible = showLaunchpad,
            modifier = Modifier.fillMaxSize(),
            enter = fadeIn() + scaleIn(initialScale = .97f),
            exit = fadeOut() + scaleOut(targetScale = .98f)
        ) {
            MacLaunchpad(
                apps = apps,
                query = launchpadQuery,
                onQueryChange = { launchpadQuery = it },
                darkMode = darkMode,
                onClose = { showLaunchpad = false },
                onLaunch = { activity.launchApp(it); showLaunchpad = false }
            )
        }
    }
}

@Composable
private fun MacMenuBar(
    now: LocalDateTime,
    darkMode: Boolean,
    compact: Boolean,
    onFinder: () -> Unit,
    onLaunchpad: () -> Unit,
    onControlCenter: () -> Unit
) {
    val background = if (darkMode) Color(0xD915161A) else Color(0xEAF7F7F9)
    val ink = if (darkMode) MacWhite else Color(0xFF25252A)
    Row(
        Modifier.fillMaxWidth().height(32.dp)
            .background(background)
            .border(.35.dp, if (darkMode) Color.White.copy(.12f) else Color.Black.copy(.08f))
            .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            Modifier.clickable(onClick = onFinder),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(Icons.Default.LaptopMac, null, tint = ink, modifier = Modifier.size(17.dp))
            Text("Finder", color = ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(12.dp))
        Text("File", color = ink, fontSize = 11.sp, modifier = Modifier.clickable(onClick = onFinder))
        Spacer(Modifier.width(10.dp))
        Text("View", color = ink, fontSize = 11.sp, modifier = Modifier.clickable(onClick = onLaunchpad))
        if (!compact) {
            Spacer(Modifier.width(10.dp))
            Text("Window", color = ink, fontSize = 11.sp, modifier = Modifier.clickable(onClick = onFinder))
        }
        Spacer(Modifier.weight(1f))
        Icon(Icons.Default.Wifi, null, tint = ink, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(8.dp))
        if (!compact) {
            Icon(Icons.Default.Bluetooth, null, tint = ink, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(8.dp))
        }
        Icon(Icons.Default.BatteryFull, null, tint = ink, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier.clip(RoundedCornerShape(7.dp))
                .clickable(onClick = onControlCenter)
                .padding(horizontal = 3.dp, vertical = 2.dp)
        ) {
            Icon(Icons.Default.Tune, null, tint = ink, modifier = Modifier.size(15.dp))
        }
        Spacer(Modifier.width(8.dp))
        Text(
            now.format(DateTimeFormatter.ofPattern(if (compact) "h:mm a" else "EEE MMM d  h:mm a", Locale.getDefault())),
            color = ink,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
private fun MacClockWidget(now: LocalDateTime, darkMode: Boolean) {
    val ink = if (darkMode) MacWhite else Color(0xFF242428)
    val muted = if (darkMode) Color(0xFFCDD2DC) else Color(0xFF62656E)
    Column(
        Modifier.width(150.dp).height(104.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (darkMode) Color(0xC92A2B35) else Color(0xDDF8F8FA))
            .border(1.dp, Color.White.copy(if (darkMode) .17f else .56f), RoundedCornerShape(18.dp))
            .padding(horizontal = 13.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            now.format(DateTimeFormatter.ofPattern("EEEE", Locale.getDefault())),
            color = muted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        )
        Text(
            now.dayOfMonth.toString(),
            color = ink,
            fontSize = 35.sp,
            fontWeight = FontWeight.Light,
            lineHeight = 36.sp
        )
        Text(
            now.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())),
            color = muted,
            fontSize = 10.sp
        )
    }
}

@Composable
private fun MacDesktopInfoCard(
    modifier: Modifier,
    darkMode: Boolean,
    ink: Color,
    muted: Color,
    onAddWidget: () -> Unit
) {
    Column(
        modifier.height(104.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (darkMode) Color(0xB9222530) else Color(0xDDF7F8FA))
            .border(1.dp, Color.White.copy(if (darkMode) .14f else .53f), RoundedCornerShape(18.dp))
            .clickable(onClick = onAddWidget)
            .padding(12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.CalendarMonth, null, tint = if (darkMode) Color(0xFFBFD5FF) else Color(0xFF3975C8), modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Widgets", color = ink, fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
        }
        Text("Make this desktop yours.", color = ink, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        Text("Tap to add an Android widget", color = muted, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun MacDesktopSystemShortcut(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 5.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            Modifier.size(47.dp).clip(RoundedCornerShape(13.dp))
                .background(Color(0xFF6E9BDA).copy(.96f))
                .border(1.dp, Color.White.copy(.28f), RoundedCornerShape(13.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(28.dp))
        }
        Text(
            label,
            color = Color.White,
            fontSize = 10.sp,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            lineHeight = 12.sp
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MacDesktopAppShortcut(
    app: LauncherApp,
    darkMode: Boolean,
    inDock: Boolean,
    onLaunch: () -> Unit,
    onToggleHome: () -> Unit,
    onToggleDock: () -> Unit,
    onAppInfo: () -> Unit,
    onUninstall: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(onClick = onLaunch, onLongClick = { menuOpen = true })
            .padding(vertical = 5.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Image(
            bitmap = app.icon,
            contentDescription = app.name,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(47.dp).clip(RoundedCornerShape(12.dp))
        )
        Text(
            app.name,
            color = Color.White,
            fontSize = 10.sp,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            lineHeight = 12.sp
        )
    }
    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
        DropdownMenuItem(text = { Text("Open") }, onClick = { menuOpen = false; onLaunch() })
        DropdownMenuItem(text = { Text(if (inDock) "Remove from Dock" else "Add to Dock") }, onClick = { menuOpen = false; onToggleDock() })
        DropdownMenuItem(text = { Text("Remove from Desktop") }, onClick = { menuOpen = false; onToggleHome() })
        DropdownMenuItem(text = { Text("App info") }, onClick = { menuOpen = false; onAppInfo() })
        DropdownMenuItem(text = { Text("Uninstall") }, onClick = { menuOpen = false; onUninstall() })
    }
}

@Composable
private fun MacDock(
    modifier: Modifier,
    apps: List<LauncherApp>,
    darkMode: Boolean,
    onFinder: () -> Unit,
    onLaunchpad: () -> Unit,
    onSettings: () -> Unit,
    onLaunch: (String) -> Unit
) {
    val dockBackground = if (darkMode) Color(0xD92B2D36) else Color(0xEAF9F9FB)
    val borderColor = if (darkMode) Color.White.copy(.23f) else Color.White.copy(.78f)
    Box(
        modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            Modifier.fillMaxWidth(.98f).widthIn(max = 610.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(dockBackground)
                .border(1.dp, borderColor, RoundedCornerShape(22.dp))
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MacDockAction(Icons.Default.Folder, "Finder", darkMode, onFinder)
            MacDockAction(Icons.Default.GridView, "Launchpad", darkMode, onLaunchpad)
            Box(Modifier.padding(horizontal = 2.dp).width(1.dp).height(40.dp).background(if (darkMode) Color.White.copy(.23f) else Color.Black.copy(.13f)))
            apps.forEach { app ->
                MacDockApp(app = app, darkMode = darkMode, onClick = { onLaunch(app.packageName) })
            }
            Box(Modifier.padding(horizontal = 2.dp).width(1.dp).height(40.dp).background(if (darkMode) Color.White.copy(.23f) else Color.Black.copy(.13f)))
            MacDockAction(Icons.Default.Settings, "System Settings", darkMode, onSettings)
        }
    }
}

@Composable
private fun MacDockAction(
    icon: ImageVector,
    label: String,
    darkMode: Boolean,
    onClick: () -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    Column(
        Modifier.width(48.dp).height(55.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(top = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            Modifier.size(39.dp).clip(RoundedCornerShape(11.dp))
                .background(if (label == "Finder") Color(0xFF6B9FE0) else if (label == "Launchpad") Color(0xFF9B82DA) else if (darkMode) Color(0xFF454751) else Color(0xFFE1E3E8)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, label, tint = if (label == "System Settings" && !darkMode) Color(0xFF32343A) else Color.White, modifier = Modifier.size(25.dp))
        }
        Spacer(Modifier.height(3.dp))
        Box(Modifier.size(3.dp).clip(CircleShape).background(if (darkMode) Color.White.copy(.75f) else Color(0xFF555861)))
    }
}

@Composable
private fun MacDockApp(app: LauncherApp, darkMode: Boolean, onClick: () -> Unit) {
    Column(
        Modifier.width(48.dp).height(55.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(top = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            bitmap = app.icon,
            contentDescription = app.name,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(39.dp).clip(RoundedCornerShape(11.dp))
        )
        Spacer(Modifier.height(3.dp))
        Box(Modifier.size(3.dp).clip(CircleShape).background(if (darkMode) Color.White.copy(.75f) else Color(0xFF555861)))
    }
}

@Composable
private fun MacFinderWindow(
    apps: List<LauncherApp>,
    query: String,
    onQueryChange: (String) -> Unit,
    darkMode: Boolean,
    onClose: () -> Unit,
    onLaunch: (String) -> Unit,
    onAppInfo: (String) -> Unit
) {
    val panel = if (darkMode) Color(0xF1262730) else Color(0xF7FFFFFF)
    val ink = if (darkMode) MacWhite else Color(0xFF25252A)
    val muted = if (darkMode) Color(0xFFB5B8C2) else Color(0xFF6B6D75)
    val filtered = remember(apps, query) {
        apps.filter { it.name.contains(query, ignoreCase = true) || it.category.contains(query, ignoreCase = true) }
    }
    Column(
        Modifier.fillMaxSize().clip(RoundedCornerShape(17.dp))
            .background(panel)
            .border(1.dp, Color.White.copy(if (darkMode) .18f else .72f), RoundedCornerShape(17.dp))
    ) {
        Row(
            Modifier.fillMaxWidth().height(43.dp)
                .background(if (darkMode) Color(0xFF30313A) else Color(0xFFF0F0F2))
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf(Color(0xFFFF6058), Color(0xFFFFBD2E), Color(0xFF28C840)).forEachIndexed { index, color ->
                    Box(
                        Modifier.size(11.dp).clip(CircleShape).background(color)
                            .clickable(enabled = index == 0, onClick = onClose)
                    )
                }
            }
            Text("Applications", color = ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            Icon(Icons.Default.Close, "Close Finder", tint = muted, modifier = Modifier.size(16.dp).clickable(onClick = onClose))
        }
        Row(Modifier.fillMaxSize()) {
            Column(
                Modifier.width(100.dp).fillMaxHeight()
                    .background(if (darkMode) Color(0xFF202128) else Color(0xFFF5F5F7))
                    .padding(9.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("FAVORITES", color = muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                FinderSidebarItem(Icons.Default.Apps, "Apps", ink)
                FinderSidebarItem(Icons.Default.Folder, "Desktop", ink)
                FinderSidebarItem(Icons.Default.CalendarMonth, "Widgets", ink)
                Spacer(Modifier.weight(1f))
                Text("ON DEVICE", color = muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                FinderSidebarItem(Icons.Default.LaptopMac, "This device", ink)
            }
            Column(Modifier.weight(1f).fillMaxHeight().padding(11.dp)) {
                MacSearchField(query, onQueryChange, darkMode, "Search applications")
                Spacer(Modifier.height(9.dp))
                Text("${filtered.size} items", color = muted, fontSize = 10.sp)
                Spacer(Modifier.height(5.dp))
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(67.dp),
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 10.dp)
                ) {
                    items(filtered, key = { it.packageName }) { app ->
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp))
                                .clickable { onLaunch(app.packageName) }
                                .padding(vertical = 6.dp, horizontal = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Image(app.icon, app.name, modifier = Modifier.size(39.dp).clip(RoundedCornerShape(10.dp)))
                            Spacer(Modifier.height(4.dp))
                            Text(app.name, color = ink, fontSize = 9.sp, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FinderSidebarItem(icon: ImageVector, label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(icon, null, tint = color.copy(.85f), modifier = Modifier.size(13.dp))
        Text(label, color = color, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun MacLaunchpad(
    apps: List<LauncherApp>,
    query: String,
    onQueryChange: (String) -> Unit,
    darkMode: Boolean,
    onClose: () -> Unit,
    onLaunch: (String) -> Unit
) {
    val filtered = remember(apps, query) {
        apps.filter { it.name.contains(query, ignoreCase = true) || it.category.contains(query, ignoreCase = true) }
    }
    Box(
        Modifier.fillMaxSize().background(Color(0xD90C101A)).clickable(onClick = onClose),
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 44.dp)
                .clickable(enabled = false) {}
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Launchpad", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                Icon(Icons.Default.Close, "Close Launchpad", tint = Color.White, modifier = Modifier.size(20.dp).clickable(onClick = onClose))
            }
            Spacer(Modifier.height(15.dp))
            MacSearchField(query, onQueryChange, darkMode = true, placeholder = "Search")
            Spacer(Modifier.height(15.dp))
            LazyVerticalGrid(
                columns = GridCells.Adaptive(76.dp),
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(bottom = 25.dp)
            ) {
                items(filtered, key = { it.packageName }) { app ->
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .clickable { onLaunch(app.packageName) }
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Image(app.icon, app.name, modifier = Modifier.size(51.dp).clip(RoundedCornerShape(13.dp)))
                        Spacer(Modifier.height(6.dp))
                        Text(app.name, color = Color.White, fontSize = 10.sp, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun MacSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    darkMode: Boolean,
    placeholder: String
) {
    val textColor = if (darkMode) Color.White else Color(0xFF25252A)
    val fieldColor = if (darkMode) Color.White.copy(.12f) else Color(0xFFECEEF1)
    Row(
        Modifier.fillMaxWidth().height(35.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(fieldColor)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.Search, null, tint = if (darkMode) Color.White.copy(.65f) else Color(0xFF666A73), modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(7.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) Text(placeholder, color = textColor.copy(.48f), fontSize = 11.sp)
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = androidx.compose.ui.text.TextStyle(color = textColor, fontSize = 11.sp),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
