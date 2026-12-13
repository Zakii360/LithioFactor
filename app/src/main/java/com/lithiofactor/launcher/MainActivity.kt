package com.lithiofactor.launcher

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.app.role.RoleManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.IntentFilter
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class MainActivity : ComponentActivity() {
    lateinit var widgetHost: AppWidgetHost
        private set
    val widgetIds = mutableStateListOf<Int>()
    var gestureNavigationEnabled by mutableStateOf(false)
        private set
    var refreshVersion by mutableIntStateOf(0)
        private set

    fun requestRefresh() {
        refreshVersion++
    }

    private var pendingWidgetId = -1

    private val packageChanges = object : BroadcastReceiver() {
        override fun onReceive(context: android.content.Context?, intent: Intent?) {
            refreshVersion++
        }
    }
    private var torchEnabled = false

    private val homeRoleRequest = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { refreshVersion++ }

    private val notificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        continueIslandSetup()
    }

    private val cameraPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) setTorch()
        else Toast.makeText(this, "Camera permission is needed to use the flashlight.", Toast.LENGTH_SHORT).show()
    }

    private val iconPackPicker = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            selectedIconPackUri = uri
            refreshVersion++
        }
    }

    private val wallpaperPicker = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            getSharedPreferences("appearance", MODE_PRIVATE).edit()
                .putString("wallpaper_uri", uri.toString())
                .putString("wallpaper", "photo")
                .apply()
            refreshVersion++
        }
    }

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
        val allocatedId = pendingWidgetId
        val returnedId = result.data?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1) ?: -1
        val id = if (returnedId != -1) returnedId else allocatedId
        if (returnedId != -1 && allocatedId != -1 && returnedId != allocatedId) {
            widgetHost.deleteAppWidgetId(allocatedId)
        }
        var configuring = false
        if (result.resultCode == Activity.RESULT_OK && id != -1) {
            val info = AppWidgetManager.getInstance(this).getAppWidgetInfo(id)
            when {
                info == null -> {
                    widgetHost.deleteAppWidgetId(id)
                    Toast.makeText(this, "Android did not return a valid widget provider.", Toast.LENGTH_SHORT).show()
                }
                info.configure != null -> {
                    val configure = Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
                        component = info.configure
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                    }
                    pendingWidgetId = id
                    widgetConfiguration.launch(configure)
                    configuring = true
                }
                else -> saveWidgetId(id)
            }
        } else if (id != -1) {
            widgetHost.deleteAppWidgetId(id)
        }
        if (!configuring) pendingWidgetId = -1
    }

    var selectedIconPackUri: Uri? by mutableStateOf(null)
        private set

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        widgetHost = AppWidgetHost(this, 0x4c49)
        loadWidgetIds()

        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= 29) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
        applyDesktopImmersiveMode()

        setContent {
            LithioFactorLauncher(
                activity = this,
                widgetHost = widgetHost,
                widgetIds = widgetIds,
                refreshVersion = refreshVersion,
                onAddWidget = ::addWidget,
                onPickIconPack = { iconPackPicker.launch(arrayOf("text/xml", "application/xml", "text/plain")) },
                onPickWallpaper = { wallpaperPicker.launch(arrayOf("image/*")) }
            )
        }
    }

    private fun applyDesktopImmersiveMode() {
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyDesktopImmersiveMode()
    }

    override fun onStart() {
        super.onStart()
        runCatching { widgetHost.startListening() }
        val packageFilter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(
            this,
            packageChanges,
            packageFilter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    override fun onStop() {
        runCatching { unregisterReceiver(packageChanges) }
        runCatching { widgetHost.stopListening() }
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        gestureNavigationEnabled =
            Settings.Secure.getInt(contentResolver, "navigation_mode", 0) == 2
        refreshVersion++
        val islandPrefs = getSharedPreferences("island", MODE_PRIVATE)
        val islandEnabled = islandPrefs.getBoolean("enabled", false)
        if (islandEnabled && Settings.canDrawOverlays(this)) {
            runCatching {
                ContextCompat.startForegroundService(this, Intent(this, IslandOverlayService::class.java))
            }.onFailure {
                Toast.makeText(this, "The live island could not be started: " + it.message, Toast.LENGTH_LONG).show()
            }

            if (islandPrefs.getBoolean("ask_listener_after_overlay", false)) {
                islandPrefs.edit().putBoolean("ask_listener_after_overlay", false).apply()
                if (!hasNotificationAccess()) {
                    Toast.makeText(this, "Enable notification access so the island can show live notifications and media.", Toast.LENGTH_LONG).show()
                    startSystemSettings(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                }
            }
        }
    }

    private fun loadWidgetIds() {
        val stored = getSharedPreferences("widgets", MODE_PRIVATE).getString("ids", "").orEmpty()
        widgetIds.clear()
        stored.split(",").mapNotNull(String::toIntOrNull).distinct().forEach(widgetIds::add)
    }

    private fun saveWidgetIds() {
        getSharedPreferences("widgets", MODE_PRIVATE).edit()
            .putString("ids", widgetIds.joinToString(","))
            .apply()
    }

    private fun saveWidgetId(id: Int) {
        if (id !in widgetIds) widgetIds.add(id)
        saveWidgetIds()
    }

    fun removeWidget(id: Int) {
        runCatching { widgetHost.deleteAppWidgetId(id) }
        widgetIds.remove(id)
        saveWidgetIds()
    }

    private fun addWidget() {
        pendingWidgetId = widgetHost.allocateAppWidgetId()
        val pick = Intent(AppWidgetManager.ACTION_APPWIDGET_PICK).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pendingWidgetId)
        }
        runCatching { widgetPicker.launch(pick) }.onFailure {
            widgetHost.deleteAppWidgetId(pendingWidgetId)
            pendingWidgetId = -1
            Toast.makeText(this, "The widget picker is unavailable.", Toast.LENGTH_SHORT).show()
        }
    }

    fun importSelectedIconPack(packageName: String): Boolean {
        val uri = selectedIconPackUri ?: return false
        val imported = IconPackManager.importFromXml(this, uri, packageName.trim())
        if (imported) {
            selectedIconPackUri = null
            refreshVersion++
        }
        return imported
    }

    fun clearSelectedIconPack() {
        selectedIconPackUri = null
    }

    fun enableIsland() {
        getSharedPreferences("island", MODE_PRIVATE).edit().putBoolean("enabled", true).apply()
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        continueIslandSetup()
    }

    private fun continueIslandSetup() {
        val preferences = getSharedPreferences("island", MODE_PRIVATE)
        if (!Settings.canDrawOverlays(this)) {
            preferences.edit()
                .putBoolean("ask_listener_after_overlay", !hasNotificationAccess())
                .apply()
            startSystemSettings(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            )
            return
        }

        runCatching {
            ContextCompat.startForegroundService(this, Intent(this, IslandOverlayService::class.java))
        }.onFailure {
            Toast.makeText(this, "Unable to start the live island: " + it.message, Toast.LENGTH_LONG).show()
        }

        if (!hasNotificationAccess()) {
            Toast.makeText(this, "Enable notification access to show notifications and media controls in the island.", Toast.LENGTH_LONG).show()
            startSystemSettings(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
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

    fun launchApp(packageName: String) {
        val launch = packageManager.getLaunchIntentForPackage(packageName)
        if (launch == null) {
            Toast.makeText(this, "This app does not provide a launch activity.", Toast.LENGTH_SHORT).show()
            return
        }
        runCatching { startActivity(launch) }.onFailure {
            Toast.makeText(this, "Unable to open this app.", Toast.LENGTH_SHORT).show()
        }
    }

    fun openAppInfo(packageName: String) {
        runCatching {
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
            )
        }
    }

    fun uninstallApp(packageName: String) {
        runCatching {
            startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:$packageName")))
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

    fun isDefaultHome(): Boolean {
        val roles = getSystemService(RoleManager::class.java)
        return roles.isRoleAvailable(RoleManager.ROLE_HOME) && roles.isRoleHeld(RoleManager.ROLE_HOME)
    }

    fun hasNotificationAccess(): Boolean {
        val enabled = Settings.Secure.getString(contentResolver, "enabled_notification_listeners").orEmpty()
        return enabled.split(":").mapNotNull { ComponentName.unflattenFromString(it) }.any { it.packageName == packageName }
    }

    fun startSystemSettings(intent: Intent) {
        runCatching { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure { Toast.makeText(this, "This setting is not available on this device.", Toast.LENGTH_SHORT).show() }
    }
}
