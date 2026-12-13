package com.lithiofactor.launcher

import android.app.Activity
import android.app.DownloadManager
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    private lateinit var widgetHost: AppWidgetHost
    var gestureNavigationEnabled by mutableStateOf(false)
        private set
    private val homeRoleRequest = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {}
    private val widgetIds = mutableStateListOf<Int>()
    var selectedIconPackUri by mutableStateOf<Uri?>(null)
        private set
    private var pendingWidgetId = -1
    private var torchEnabled = false

    private val widgetConfiguration = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val id = pendingWidgetId
        if (result.resultCode == Activity.RESULT_OK && id != -1) {
            saveWidgetId(id)
        } else if (id != -1) {
            widgetHost.deleteAppWidgetId(id)
        }
        pendingWidgetId = -1
    }

    private val widgetPicker = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val returnedId = result.data?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1) ?: -1
        val id = if (returnedId != -1) returnedId else pendingWidgetId
        var configuring = false
        if (result.resultCode == Activity.RESULT_OK && id != -1) {
            val info = AppWidgetManager.getInstance(this).getAppWidgetInfo(id)
            if (info?.configure != null) {
                val configure = Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
                    component = info.configure
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                }
                pendingWidgetId = id
                widgetConfiguration.launch(configure)
                configuring = true
            } else {
                saveWidgetId(id)
            }
        } else if (id != -1) {
            widgetHost.deleteAppWidgetId(id)
        }
        if (!configuring) pendingWidgetId = -1
    }

    private val iconPackPicker = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) selectedIconPackUri = uri
    }

    private val cameraPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) setTorch()
        else Toast.makeText(this, "Camera permission is needed for the flashlight tile.", Toast.LENGTH_SHORT).show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        widgetHost = AppWidgetHost(this, 0x4c49)
        loadWidgetIds()
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility =
            android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
            android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
            android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = Color(0xFF08090D),
                    surface = Color(0xFF191B23),
                    surfaceVariant = Color(0xFF242732),
                    primary = Color(0xFFBBD4FF),
                    onSurface = Color(0xFFF4F4F7)
                )
            ) {
                LithioFactorLauncher(
                    activity = this,
                    widgetHost = widgetHost,
                    widgetIds = widgetIds,
                    onAddWidget = ::addWidget,
                    onPickIconPack = {
                        iconPackPicker.launch(arrayOf("text/xml", "application/xml", "text/plain", "*/*"))
                    }
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        runCatching { widgetHost.startListening() }
    }

    override fun onStop() {
        runCatching { widgetHost.stopListening() }
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        gestureNavigationEnabled =
            Settings.Secure.getInt(contentResolver, "navigation_mode", 0) == 2
        if (getSharedPreferences("island", MODE_PRIVATE).getBoolean("enabled", false) &&
            Settings.canDrawOverlays(this)
        ) {
            ContextCompat.startForegroundService(this, Intent(this, IslandOverlayService::class.java))
        }
    }

    private fun loadWidgetIds() {
        val saved = getSharedPreferences("widgets", MODE_PRIVATE).getString("ids", "").orEmpty()
        widgetIds.clear()
        saved.split(",").mapNotNull { it.toIntOrNull() }.forEach { widgetIds.add(it) }
    }

    private fun saveWidgetIds() {
        getSharedPreferences("widgets", MODE_PRIVATE).edit()
            .putString("ids", widgetIds.joinToString(","))
            .apply()
    }

    private fun saveWidgetId(id: Int) {
        if (!widgetIds.contains(id)) widgetIds.add(id)
        saveWidgetIds()
    }

    fun removeWidget(id: Int) {
        widgetHost.deleteAppWidgetId(id)
        widgetIds.remove(id)
        saveWidgetIds()
    }

    private fun addWidget() {
        pendingWidgetId = widgetHost.allocateAppWidgetId()
        val pick = Intent(AppWidgetManager.ACTION_APPWIDGET_PICK).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pendingWidgetId)
        }
        widgetPicker.launch(pick)
    }

    fun importSelectedIconPack(packageName: String): Boolean {
        val uri = selectedIconPackUri ?: return false
        val imported = IconPackManager.importFromXml(this, uri, packageName.trim())
        if (imported) selectedIconPackUri = null
        return imported
    }

    fun clearSelectedIconPack() {
        selectedIconPackUri = null
    }

    fun enableIsland() {
        getSharedPreferences("island", MODE_PRIVATE).edit().putBoolean("enabled", true).apply()
        if (!Settings.canDrawOverlays(this)) {
            startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            )
            return
        }
        ContextCompat.startForegroundService(this, Intent(this, IslandOverlayService::class.java))
    }

    fun disableIsland() {
        getSharedPreferences("island", MODE_PRIVATE).edit().putBoolean("enabled", false).apply()
        stopService(Intent(this, IslandOverlayService::class.java))
    }

    fun toggleTorch() {
        if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            cameraPermission.launch(android.Manifest.permission.CAMERA)
        } else {
            setTorch()
        }
    }

    private fun setTorch() {
        runCatching {
            val manager = getSystemService(CAMERA_SERVICE) as CameraManager
            val cameraId = manager.cameraIdList.firstOrNull { id ->
                manager.getCameraCharacteristics(id)
                    .get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: throw IllegalStateException("No flashlight is available")
            torchEnabled = !torchEnabled
            manager.setTorchMode(cameraId, torchEnabled)
        }.onFailure {
            Toast.makeText(this, it.message ?: "Unable to toggle flashlight.", Toast.LENGTH_SHORT).show()
        }
    }

    fun requestHomeRole() {
        val roles = getSystemService(RoleManager::class.java)
        if (roles.isRoleAvailable(RoleManager.ROLE_HOME) && !roles.isRoleHeld(RoleManager.ROLE_HOME)) {
            homeRoleRequest.launch(roles.createRequestRoleIntent(RoleManager.ROLE_HOME))
        } else {
            startSystemSettings(Intent(Settings.ACTION_HOME_SETTINGS))
        }
    }

    fun startSystemSettings(intent: Intent) {
        runCatching { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure { Toast.makeText(this, "This setting is unavailable on this device.", Toast.LENGTH_SHORT).show() }
    }
}

private data class LauncherApp(
    val name: String,
    val packageName: String,
    val icon: ImageBitmap
)

private fun toBitmap(drawable: Drawable): ImageBitmap {
    val width = drawable.intrinsicWidth.coerceIn(1, 512)
    val height = drawable.intrinsicHeight.coerceIn(1, 512)
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    drawable.setBounds(0, 0, width, height)
    drawable.draw(Canvas(bitmap))
    return bitmap.asImageBitmap()
}

private fun loadInstalledApps(context: android.content.Context): List<LauncherApp> {
    val pm = context.packageManager
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    @Suppress("DEPRECATION")
    val activities = pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)

    return activities.mapNotNull { info ->
        val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
        if (pkg == context.packageName) return@mapNotNull null
        val label = info.loadLabel(pm).toString()
        val icon = IconPackManager.loadIcon(context, pkg) ?: info.loadIcon(pm)
        LauncherApp(label, pkg, toBitmap(icon))
    }.distinctBy { it.packageName }.sortedBy { it.name.lowercase(Locale.getDefault()) }
}

private object HomeLayoutStore {
    private fun prefs(context: android.content.Context) =
        context.getSharedPreferences("home_layout", android.content.Context.MODE_PRIVATE)

    fun order(context: android.content.Context, apps: List<LauncherApp>): List<String> {
        val saved = prefs(context).getString("order", "").orEmpty().split("|").filter { it.isNotBlank() }
        return (saved.filter { key -> apps.any { it.packageName == key } } +
            apps.map { it.packageName }.filterNot { it in saved }).distinct()
    }

    fun home(context: android.content.Context, apps: List<LauncherApp>): Set<String> {
        val stored = prefs(context).getString("home", null)
        if (stored == null) {
            val initial = apps.map { it.packageName }.toSet()
            prefs(context).edit().putString("home", initial.joinToString("|")).apply()
            return initial
        }
        return stored.split("|").filter { it.isNotBlank() }.toSet()
            .intersect(apps.map { it.packageName }.toSet())
    }

    fun dock(context: android.content.Context, order: List<String>): List<String> {
        val stored = prefs(context).getString("dock", null)
        if (stored == null) {
            val initial = order.take(4)
            saveDock(context, initial)
            return initial
        }
        return stored.split("|").filter { it.isNotBlank() }.take(4)
    }

    fun saveOrder(context: android.content.Context, value: List<String>) {
        prefs(context).edit().putString("order", value.joinToString("|")).apply()
    }

    fun saveHome(context: android.content.Context, value: Set<String>) {
        prefs(context).edit().putString("home", value.joinToString("|")).apply()
    }

    fun saveDock(context: android.content.Context, value: List<String>) {
        prefs(context).edit().putString("dock", value.take(4).joinToString("|")).apply()
    }
}

private fun categoryFor(app: LauncherApp): String {
    val value = (app.name + " " + app.packageName).lowercase(Locale.getDefault())
    return when {
        listOf("camera", "photo", "gallery", "video", "music", "spotify", "media").any(value::contains) -> "Creativity & Media"
        listOf("mail", "message", "phone", "contact", "chat", "social").any(value::contains) -> "Communication"
        listOf("map", "travel", "weather", "navigation").any(value::contains) -> "Travel & Weather"
        listOf("game", "arcade").any(value::contains) -> "Games"
        listOf("bank", "wallet", "pay", "finance").any(value::contains) -> "Finance"
        else -> "Utilities & Other"
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun LithioFactorLauncher(
    activity: MainActivity,
    widgetHost: AppWidgetHost,
    widgetIds: List<Int>,
    onAddWidget: () -> Unit,
    onPickIconPack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var apps by remember { mutableStateOf(loadInstalledApps(context)) }
    var order by remember { mutableStateOf(HomeLayoutStore.order(context, apps)) }
    var homePackages by remember { mutableStateOf(HomeLayoutStore.home(context, apps)) }
    var dockPackages by remember { mutableStateOf(HomeLayoutStore.dock(context, order)) }
    var search by remember { mutableStateOf("") }
    var showControlCenter by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showUpdater by remember { mutableStateOf(false) }
    var iconPackPackage by remember { mutableStateOf("") }
    var release by remember { mutableStateOf<Release?>(null) }
    var updateMessage by remember { mutableStateOf("Check GitHub for the latest LithioFactor release.") }
    var checkingUpdate by remember { mutableStateOf(false) }
    var downloadId by remember {
        mutableLongStateOf(context.getSharedPreferences("updates", 0).getLong("download_id", -1L))
    }
    var brightness by remember {
        mutableFloatStateOf(
            runCatching { Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f }
                .getOrDefault(0.5f).coerceIn(0f, 1f)
        )
    }
    var setup by remember {
        val setupPrefs = context.getSharedPreferences("setup", 0)
        mutableStateOf(
            !setupPrefs.getBoolean("done", false) &&
                !setupPrefs.getBoolean("dismissed", false)
        )
    }

    fun refreshApps() {
        apps = loadInstalledApps(context)
        order = HomeLayoutStore.order(context, apps)
        homePackages = HomeLayoutStore.home(context, apps)
        dockPackages = HomeLayoutStore.dock(context, order)
    }

    fun toggleHome(app: LauncherApp) {
        homePackages = if (app.packageName in homePackages) homePackages - app.packageName
        else homePackages + app.packageName
        HomeLayoutStore.saveHome(context, homePackages)
        if (app.packageName !in homePackages) {
            dockPackages = dockPackages - app.packageName
            HomeLayoutStore.saveDock(context, dockPackages)
        }
    }

    fun toggleDock(app: LauncherApp) {
        dockPackages = if (app.packageName in dockPackages) dockPackages - app.packageName
        else (dockPackages + app.packageName).takeLast(4)
        HomeLayoutStore.saveDock(context, dockPackages)
    }

    fun moveBy(app: LauncherApp, delta: Int) {
        if (delta == 0) return
        val homeOrder = order.filter { it in homePackages }.toMutableList()
        val index = homeOrder.indexOf(app.packageName)
        if (index < 0) return
        val destination = (index + delta).coerceIn(0, homeOrder.lastIndex)
        if (destination == index) return
        val item = homeOrder.removeAt(index)
        homeOrder.add(destination, item)
        order = homeOrder + order.filterNot { it in homePackages }
        HomeLayoutStore.saveOrder(context, order)
    }

    fun moveEarlier(app: LauncherApp) = moveBy(app, -1)

    val homeApps = order.mapNotNull { pkg -> apps.firstOrNull { it.packageName == pkg } }
        .filter { it.packageName in homePackages }
    val pages = maxOf(1, (homeApps.size + 23) / 24)
    val pager = rememberPagerState(pageCount = { pages + 1 })
    val gestureNavigation = activity.gestureNavigationEnabled

    Box(Modifier.fillMaxSize().background(Color(0xFF08090D))) {
        HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
            if (page < pages) {
                val pageApps = homeApps.drop(page * 24).take(24)
                Column(
                    Modifier.fillMaxSize().padding(horizontal = 20.dp).padding(top = 52.dp, bottom = 116.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Image(
                                painter = painterResource(R.drawable.lithiofactor_wordmark),
                                contentDescription = "LithioFactor",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.width(148.dp).height(22.dp)
                            )
                            Text("Your space", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Row {
                            IconButton(onClick = ::refreshApps) {
                                Icon(Icons.Default.Refresh, "Refresh apps", tint = Color.White)
                            }
                            IconButton(onClick = { showControlCenter = true }) {
                                Icon(Icons.Default.Tune, "Control Center", tint = Color.White)
                            }
                            IconButton(onClick = { showSettings = true }) {
                                Icon(Icons.Default.Settings, "Launcher settings", tint = Color.White)
                            }
                        }
                    }

                    Row(
                        Modifier.fillMaxWidth().height(26.dp)
                            .pointerInput(Unit) {
                                var distance = 0f
                                detectVerticalDragGestures(
                                    onDragEnd = { if (distance > 35f) showControlCenter = true; distance = 0f },
                                    onVerticalDrag = { change, amount ->
                                        distance += amount
                                        if (amount > 0) change.consume()
                                    }
                                )
                            },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Swipe down here for Control Center", color = Color.White.copy(.35f), fontSize = 10.sp)
                    }

                    if (page == 0 && widgetIds.isNotEmpty()) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth().height(190.dp)
                        ) {
                            items(widgetIds, key = { it }) { widgetId ->
                                val info = remember(widgetId) {
                                    AppWidgetManager.getInstance(context).getAppWidgetInfo(widgetId)
                                }
                                if (info != null) {
                                    Box(
                                        Modifier.width(270.dp).fillMaxHeight()
                                            .clip(RoundedCornerShape(18.dp))
                                    ) {
                                        AndroidView(
                                            factory = {
                                                widgetHost.createView(context, widgetId, info).apply {
                                                    setAppWidget(widgetId, info)
                                                }
                                            },
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        IconButton(
                                            onClick = { activity.removeWidget(widgetId) },
                                            modifier = Modifier.align(Alignment.TopEnd)
                                                .padding(5.dp)
                                                .size(30.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(.55f))
                                        ) {
                                            Icon(
                                                Icons.Default.Close,
                                                contentDescription = "Remove widget",
                                                tint = Color.White,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else if (page == 0) {
                        TextButton(onClick = onAddWidget) {
                            Icon(Icons.Default.Widgets, null)
                            Spacer(Modifier.width(7.dp))
                            Text("Add a widget")
                        }
                    }

                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        contentPadding = PaddingValues(top = 15.dp, bottom = 12.dp)
                    ) {
                        items(pageApps, key = { it.packageName }) { app ->
                            AppTile(
                                app = app,
                                onClick = {
                                    context.packageManager.getLaunchIntentForPackage(app.packageName)?.let { context.startActivity(it) }
                                },
                                compact = false,
                                inHome = true,
                                inDock = app.packageName in dockPackages,
                                onToggleHome = { toggleHome(app) },
                                onToggleDock = { toggleDock(app) },
                                onMoveEarlier = { moveEarlier(app) },
                                onMoveByDelta = { delta -> moveBy(app, delta) }
                            )
                        }
                    }
                }
            } else {
                Column(Modifier.fillMaxSize().padding(start = 20.dp, end = 20.dp, top = 58.dp, bottom = 112.dp)) {
                    Text("App Library", fontSize = 30.sp, color = Color.White, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(15.dp))
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = { Text("Search all apps") },
                        leadingIcon = { Icon(Icons.Default.Search, null) }
                    )
                    val filtered = apps.filter { it.name.contains(search, true) || it.packageName.contains(search, true) }
                    val grouped = filtered.groupBy(::categoryFor).toSortedMap()
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(top = 12.dp)
                    ) {
                        grouped.forEach { (title, groupApps) ->
                            item(span = { GridItemSpan(2) }) {
                                Text(title, color = Color(0xFFB9BDCA), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                            items(groupApps, key = { it.packageName }) { app ->
                                AppTile(
                                    app = app,
                                    onClick = {
                                        context.packageManager.getLaunchIntentForPackage(app.packageName)?.let { context.startActivity(it) }
                                    },
                                    compact = true,
                                    inHome = app.packageName in homePackages,
                                    inDock = app.packageName in dockPackages,
                                    onToggleHome = { toggleHome(app) },
                                    onToggleDock = { toggleDock(app) },
                                    onMoveEarlier = { moveEarlier(app) },
                                    onMoveByDelta = { delta -> moveBy(app, delta) }
                                )
                            }
                        }
                    }
                }
            }
        }

        Row(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 65.dp)
                .fillMaxWidth(.88f).clip(RoundedCornerShape(30.dp))
                .background(Color.White.copy(.13f)).padding(horizontal = 9.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            dockPackages.mapNotNull { pkg -> apps.firstOrNull { it.packageName == pkg } }.forEach { app ->
                AppTile(
                    app = app,
                    onClick = {
                        context.packageManager.getLaunchIntentForPackage(app.packageName)?.let { context.startActivity(it) }
                    },
                    compact = true,
                    inHome = true,
                    inDock = true,
                    onToggleHome = { toggleHome(app) },
                    onToggleDock = { toggleDock(app) },
                    onMoveEarlier = { moveEarlier(app) },
                    onMoveByDelta = {}
                )
            }
            if (dockPackages.isEmpty()) {
                Text("Hold an app to add it to your dock", color = Color.White.copy(.6f), fontSize = 11.sp)
            }
        }

        Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 27.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                repeat(pager.pageCount) { index ->
                    Box(
                        Modifier.size(if (pager.currentPage == index) 7.dp else 5.dp)
                            .clip(CircleShape)
                            .background(if (pager.currentPage == index) Color.White else Color.White.copy(.35f))
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            if (gestureNavigation) {
                Box(Modifier.width(108.dp).height(5.dp).clip(CircleShape).background(Color.White.copy(.9f)))
            }
        }

        if (setup) {
            AlertDialog(
                onDismissRequest = {
                    context.getSharedPreferences("setup", 0).edit().putBoolean("dismissed", true).apply()
                    setup = false
                },
                title = { Text("Set up LithioFactor") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Text("1. Set LithioFactor as your default Home app.")
                        Text("2. For the floating island, allow Display over other apps.")
                        Text("3. For live notification cards, enable Notification access.")
                        Text("4. For the gesture indicator, enable gesture navigation in System → Gestures → Navigation mode.")
                        Text("Android 13+: sideloaded apps may require App info → ⋮ → Allow restricted settings before enabling notification access.")
                        Text(if (gestureNavigation) "Gesture navigation detected." else "Three-button or non-gesture navigation detected.")
                        TextButton(onClick = activity::requestHomeRole) {
                            Text("Set as default Home app")
                        }
                        TextButton(onClick = { activity.startSystemSettings(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }) {
                            Text("Notification access")
                        }
                        TextButton(onClick = {
                            activity.startSystemSettings(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")))
                        }) { Text("Overlay permission") }
                        TextButton(onClick = { activity.startSystemSettings(Intent(Settings.ACTION_SETTINGS)) }) {
                            Text("System settings")
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        context.getSharedPreferences("setup", 0).edit()
                            .putBoolean("done", true)
                            .putBoolean("dismissed", true)
                            .apply()
                        setup = false
                    }) { Text("Finish") }
                },
                dismissButton = {
                    TextButton(onClick = {
                        context.getSharedPreferences("setup", 0).edit().putBoolean("dismissed", true).apply()
                        setup = false
                    }) { Text("Later") }
                }
            )
        }

        if (showControlCenter) {
            ControlCenterDialog(
                brightness = brightness,
                onBrightnessChange = { value ->
                    brightness = value
                    if (Settings.System.canWrite(context)) {
                        runCatching {
                            Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, (value * 255).toInt())
                        }
                    }
                },
                onRequestBrightness = {
                    activity.startSystemSettings(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}")))
                },
                onClose = { showControlCenter = false },
                onFlashlight = activity::toggleTorch,
                onOpenSettings = { activity.startSystemSettings(it) }
            )
        }

        if (showSettings) {
            AlertDialog(
                onDismissRequest = { showSettings = false },
                title = { Text("LithioFactor settings") },
                text = {
                    Column(
                        Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SettingRow("Setup checklist", "Reopen first-run setup and permission guidance", Icons.Default.Checklist) {
                            showSettings = false
                            setup = true
                        }
                        SettingRow("Add home-screen widget", "Choose from widgets installed on this device", Icons.Default.Widgets) { onAddWidget() }
                        SettingRow("Import icon pack", "Select an icon pack appfilter.xml file", Icons.Default.Palette) {
                            showSettings = false
                            onPickIconPack()
                        }
                        SettingRow("Control Center", "Brightness, connectivity, sound and system panels", Icons.Default.Tune) {
                            showSettings = false
                            showControlCenter = true
                        }
                        var islandEnabled by remember {
                            mutableStateOf(context.getSharedPreferences("island", 0).getBoolean("enabled", false))
                        }
                        SettingRow(
                            if (islandEnabled) "Disable Dynamic Island" else "Enable Dynamic Island",
                            "Floating live activity and notification pill",
                            Icons.Default.Circle
                        ) {
                            if (islandEnabled) {
                                activity.disableIsland()
                                islandEnabled = false
                            } else {
                                activity.enableIsland()
                                islandEnabled = true
                            }
                        }
                        SettingRow("Notification access", "Allow notification metadata for live cards", Icons.Default.Notifications) {
                            activity.startSystemSettings(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                        }
                        SettingRow("Check for updates", "Look for a newer signed APK on GitHub", Icons.Default.SystemUpdate) {
                            showSettings = false
                            showUpdater = true
                        }
                        SettingRow("Android Home settings", "Choose the default launcher", Icons.Default.Home) {
                            activity.startSystemSettings(Intent(Settings.ACTION_HOME_SETTINGS))
                        }
                        SettingRow("App info", "Permissions and LithioFactor system settings", Icons.Default.Info) {
                            activity.startSystemSettings(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { showSettings = false }) { Text("Done") } }
            )
        }

        if (showUpdater) {
            AlertDialog(
                onDismissRequest = { showUpdater = false },
                title = { Text("LithioFactor updates") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(updateMessage)
                        if (release != null) Text("Latest release: ${release!!.tag}", fontWeight = FontWeight.SemiBold)
                        if (downloadId != -1L) Text("A release download was requested. Once it finishes, use Install downloaded APK.")
                    }
                },
                confirmButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(
                            enabled = !checkingUpdate,
                            onClick = {
                                scope.launch {
                                    checkingUpdate = true
                                    updateMessage = "Checking GitHub releases…"
                                    val result = withContext(Dispatchers.IO) { runCatching { GithubUpdater.latest() } }
                                    checkingUpdate = false
                                    release = result.getOrNull()
                                    updateMessage = when {
                                        result.isFailure -> "Update check failed: ${result.exceptionOrNull()?.message ?: "network error"}"
                                        release == null -> "No APK release was found. Check the GitHub Releases page."
                                        else -> "A release is available. Download it below."
                                    }
                                }
                            }
                        ) { Text(if (checkingUpdate) "Checking…" else "Check") }
                        TextButton(
                            enabled = release != null,
                            onClick = {
                                val found = release ?: return@TextButton
                                downloadId = GithubUpdater.download(context, found.apk)
                                context.getSharedPreferences("updates", 0).edit().putLong("download_id", downloadId).apply()
                                updateMessage = "Download started. When it completes, return here and install the downloaded APK."
                            }
                        ) { Text("Download") }
                        TextButton(enabled = downloadId != -1L, onClick = {
                            updateMessage = GithubUpdater.installDownloaded(context, downloadId)
                        }) { Text("Install") }
                    }
                },
                dismissButton = {
                    TextButton(onClick = {
                        activity.startSystemSettings(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/Zakii360/LithioFactor/releases")))
                    }) { Text("Releases") }
                }
            )
        }

        if (activity.selectedIconPackUri != null) {
            AlertDialog(
                onDismissRequest = activity::clearSelectedIconPack,
                title = { Text("Import icon pack") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Enter the installed icon pack app's package ID. LithioFactor reads its appfilter.xml drawable mappings and applies matching icons.")
                        OutlinedTextField(
                            value = iconPackPackage,
                            onValueChange = { iconPackPackage = it },
                            singleLine = true,
                            label = { Text("Icon pack package ID") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri)
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        val success = activity.importSelectedIconPack(iconPackPackage)
                        if (success) {
                            refreshApps()
                            iconPackPackage = ""
                            Toast.makeText(context, "Icon pack imported.", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "Could not read appfilter.xml or icon-pack resources.", Toast.LENGTH_LONG).show()
                        }
                    }) { Text("Import") }
                },
                dismissButton = { TextButton(onClick = activity::clearSelectedIconPack) { Text("Cancel") } }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppTile(
    app: LauncherApp,
    onClick: () -> Unit,
    compact: Boolean,
    inHome: Boolean,
    inDock: Boolean,
    onToggleHome: () -> Unit,
    onToggleDock: () -> Unit,
    onMoveEarlier: () -> Unit,
    onMoveByDelta: (Int) -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val moveCallback by rememberUpdatedState(onMoveByDelta)
    val dragModifier = if (!compact && inHome) {
        Modifier.pointerInput(app.packageName) {
            var dragged = Offset.Zero
            detectDragGesturesAfterLongPress(
                onDragStart = { dragged = Offset.Zero },
                onDragCancel = { dragged = Offset.Zero },
                onDragEnd = {
                    val cellWidth = with(density) { 82.dp.toPx() }
                    val cellHeight = with(density) { 98.dp.toPx() }
                    var delta = (dragged.y / cellHeight).roundToInt() * 4 +
                        (dragged.x / cellWidth).roundToInt()
                    if (delta == 0 && (abs(dragged.x) + abs(dragged.y)) > with(density) { 28.dp.toPx() }) {
                        delta = if (abs(dragged.x) > abs(dragged.y)) {
                            if (dragged.x > 0) 1 else -1
                        } else {
                            if (dragged.y > 0) 4 else -4
                        }
                    }
                    if (delta != 0) moveCallback(delta.coerceIn(-23, 23))
                    dragged = Offset.Zero
                },
                onDrag = { change, amount ->
                    dragged += amount
                    change.consume()
                }
            )
        }
    } else Modifier

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(if (compact) 78.dp else 70.dp)
            .clickable(onClick = onClick)
            .then(dragModifier)
    ) {
        Image(
            bitmap = app.icon,
            contentDescription = app.name,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(if (compact) 46.dp else 58.dp)
                .clip(RoundedCornerShape(if (compact) 14.dp else 17.dp))
        )
        if (!compact || !inDock) {
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    app.name,
                    modifier = Modifier.weight(1f),
                    color = Color.White,
                    fontSize = if (compact) 10.sp else 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                IconButton(
                    onClick = { menuOpen = true },
                    modifier = Modifier.size(20.dp)
                ) {
                    Icon(
                        Icons.Default.MoreVert,
                        contentDescription = "App options",
                        tint = Color.White.copy(.7f),
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = { Text(if (inHome) "Remove from Home" else "Add to Home") },
                leadingIcon = { Icon(if (inHome) Icons.Default.RemoveCircleOutline else Icons.Default.AddCircleOutline, null) },
                onClick = { onToggleHome(); menuOpen = false }
            )
            DropdownMenuItem(
                text = { Text(if (inDock) "Remove from Dock" else "Add to Dock") },
                leadingIcon = { Icon(Icons.Default.PushPin, null) },
                onClick = { onToggleDock(); menuOpen = false }
            )
            if (inHome) {
                DropdownMenuItem(
                    text = { Text("Move earlier on Home") },
                    leadingIcon = { Icon(Icons.Default.ArrowUpward, null) },
                    onClick = { onMoveEarlier(); menuOpen = false }
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SettingRow(
    title: String,
    detail: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(.06f))
            .combinedClickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = Color(0xFFBBD4FF), modifier = Modifier.size(23.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(detail, color = Color.White.copy(.55f), fontSize = 11.sp)
        }
        Icon(Icons.Default.ChevronRight, null, tint = Color.White.copy(.45f))
    }
}

@Composable
private fun ControlCenterDialog(
    brightness: Float,
    onBrightnessChange: (Float) -> Unit,
    onRequestBrightness: () -> Unit,
    onClose: () -> Unit,
    onFlashlight: () -> Unit,
    onOpenSettings: (Intent) -> Unit
) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Control Center") },
        text = {
            Column(
                Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                Text("Connectivity", color = Color(0xFFBBD4FF), fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ControlTile("Internet", Icons.Default.Wifi, Modifier.weight(1f)) {
                        onOpenSettings(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY))
                    }
                    ControlTile("Bluetooth", Icons.Default.Bluetooth, Modifier.weight(1f)) {
                        onOpenSettings(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ControlTile("Airplane", Icons.Default.Flight, Modifier.weight(1f)) {
                        onOpenSettings(Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS))
                    }
                    ControlTile("Location", Icons.Default.LocationOn, Modifier.weight(1f)) {
                        onOpenSettings(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                    }
                }
                Text("Display & sound", color = Color(0xFFBBD4FF), fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ControlTile("Flashlight", Icons.Default.FlashlightOn, Modifier.weight(1f), onFlashlight)
                    ControlTile("Display", Icons.Default.Brightness6, Modifier.weight(1f)) {
                        onOpenSettings(Intent(Settings.ACTION_DISPLAY_SETTINGS))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ControlTile("Sound", Icons.Default.VolumeUp, Modifier.weight(1f)) {
                        onOpenSettings(Intent(Settings.ACTION_SOUND_SETTINGS))
                    }
                    ControlTile("Do Not Disturb", Icons.Default.DoNotDisturbOn, Modifier.weight(1f)) {
                        onOpenSettings(Intent(Settings.ACTION_ZEN_MODE_PRIORITY_SETTINGS))
                    }
                }
                Text("Brightness", color = Color(0xFFBBD4FF), fontWeight = FontWeight.SemiBold)
                Slider(value = brightness, onValueChange = onBrightnessChange)
                TextButton(onClick = onRequestBrightness) { Text("Allow brightness control") }
                ControlTile("Battery saver", Icons.Default.BatteryChargingFull, Modifier.fillMaxWidth()) {
                    onOpenSettings(Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS))
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Done") } }
    )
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
        modifier.clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF252A36))
            .combinedClickable(onClick = onClick)
            .padding(13.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, null, tint = Color(0xFFBBD4FF), modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(5.dp))
        Text(title, color = Color.White, fontSize = 11.sp, maxLines = 1)
    }
}
