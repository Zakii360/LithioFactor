package com.lithiofactor.launcher

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat

class IslandOverlayService : Service() {
    companion object {
        const val ACTION_UPDATE = "com.lithiofactor.launcher.ISLAND_UPDATE"
        private const val CHANNEL = "lithiofactor_island"
        private const val NOTIFICATION_ID = 4681
    }

    private lateinit var windowManager: WindowManager
    private var pill: LinearLayout? = null
    private var titleView: TextView? = null
    private var detailView: TextView? = null
    private var mediaControls: LinearLayout? = null
    private var expanded = false
    private var isMedia = false
    private var isPlaying = false
    private var latestTitle = "LithioFactor"
    private var latestDetail = "Live activities ready"

    private val updates = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != ACTION_UPDATE) return
            latestTitle = intent.getStringExtra("title")?.take(70)?.ifBlank { "LithioFactor" } ?: "LithioFactor"
            latestDetail = intent.getStringExtra("detail")?.take(110).orEmpty()
            isMedia = intent.getBooleanExtra("media", false)
            isPlaying = intent.getBooleanExtra("playing", false)
            updatePill()
        }
    }

    override fun onCreate() {
        super.onCreate()
        createChannel()
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        latestTitle = IslandNotificationListener.latestTitle
        latestDetail = IslandNotificationListener.latestDetail
        isMedia = IslandNotificationListener.latestIsMedia
        isPlaying = IslandNotificationListener.latestIsPlaying
        ContextCompat.registerReceiver(this, updates, IntentFilter(ACTION_UPDATE), ContextCompat.RECEIVER_NOT_EXPORTED)
        createPill()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_UPDATE) {
            latestTitle = intent.getStringExtra("title")?.take(70) ?: latestTitle
            latestDetail = intent.getStringExtra("detail")?.take(110).orEmpty()
            isMedia = intent.getBooleanExtra("media", false)
            isPlaying = intent.getBooleanExtra("playing", false)
            updatePill()
        }
        if (!android.provider.Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(CHANNEL, "LithioFactor Live Island", NotificationManager.IMPORTANCE_LOW)
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(this, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("LithioFactor is active")
                .setContentText("Floating live activity indicator")
                .setContentIntent(open)
                .setOngoing(true)
                .build()
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("LithioFactor is active")
                .setContentText("Floating live activity indicator")
                .setContentIntent(open)
                .setOngoing(true)
                .build()
        }
    }

    private fun createPill() {
        val density = resources.displayMetrics.density
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(18), dp(9), dp(18), dp(9))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 48 * density
                setColor(android.graphics.Color.BLACK)
                setStroke(dp(1), 0x55FFFFFF)
            }
            elevation = 12 * density
            isClickable = true
            setOnClickListener {
                expanded = !expanded
                updatePill()
            }
        }

        val title = TextView(this).apply {
            setTextColor(android.graphics.Color.WHITE)
            textSize = 12f
            maxLines = 1
            gravity = Gravity.CENTER
            text = latestTitle
        }
        val detail = TextView(this).apply {
            setTextColor(0xFFB9C0CF.toInt())
            textSize = 10f
            maxLines = 2
            gravity = Gravity.CENTER
            visibility = View.GONE
        }
        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            visibility = View.GONE
        }
        controls.addView(mediaButton("Previous", "‹"), LinearLayout.LayoutParams(0, dp(34), 1f))
        controls.addView(mediaButton("Play or pause", "Ⅱ"), LinearLayout.LayoutParams(0, dp(34), 1f))
        controls.addView(mediaButton("Next", "›"), LinearLayout.LayoutParams(0, dp(34), 1f))

        container.addView(title, LinearLayout.LayoutParams(-2, -2))
        container.addView(detail, LinearLayout.LayoutParams(-2, -2))
        container.addView(controls, LinearLayout.LayoutParams(-1, -2))
        titleView = title
        detailView = detail
        mediaControls = controls
        pill = container

        val statusBarId = resources.getIdentifier("status_bar_height", "dimen", "android")
        val statusBarHeight = if (statusBarId > 0) resources.getDimensionPixelSize(statusBarId) else dp(24)
        val params = WindowManager.LayoutParams(
            dp(142),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = statusBarHeight + dp(7)
        }
        runCatching { windowManager.addView(container, params) }
    }

    private fun mediaButton(description: String, glyph: String): TextView {
        return TextView(this).apply {
            text = glyph
            contentDescription = description
            textSize = 21f
            gravity = Gravity.CENTER
            setTextColor(android.graphics.Color.WHITE)
            isClickable = true
            isFocusable = true
            setOnClickListener {
                val command = when (description) {
                    "Previous" -> "previous"
                    "Next" -> "next"
                    else -> if (isPlaying) "pause" else "play"
                }
                sendBroadcast(
                    Intent(IslandNotificationListener.ACTION_MEDIA_CONTROL)
                        .setPackage(packageName)
                        .putExtra("command", command)
                )
            }
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun updatePill() {
        titleView?.text = latestTitle
        detailView?.text = latestDetail
        detailView?.visibility = if (expanded && latestDetail.isNotBlank()) View.VISIBLE else View.GONE
        mediaControls?.visibility = if (expanded && isMedia) View.VISIBLE else View.GONE
        val view = pill ?: return
        val params = view.layoutParams as? WindowManager.LayoutParams ?: return
        params.width = dp(if (expanded) 280 else 142)
        runCatching { windowManager.updateViewLayout(view, params) }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(updates) }
        pill?.let { runCatching { windowManager.removeView(it) } }
        pill = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
