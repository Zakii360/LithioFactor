package com.lithiofactor.launcher

import android.animation.ValueAnimator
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
import android.view.animation.DecelerateInterpolator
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
    private var countView: TextView? = null
    private var mediaControls: LinearLayout? = null
    private var playPauseButton: TextView? = null
    private var resizeAnimator: ValueAnimator? = null
    private var expanded = false
    private var isMedia = false
    private var isPlaying = false
    private var notificationCount = 0
    private var latestTitle = "LithioFactor"
    private var latestDetail = "Your live activities appear here"

    private val updates = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != ACTION_UPDATE) return
            latestTitle = intent.getStringExtra("title")?.take(70)?.ifBlank { "LithioFactor" } ?: "LithioFactor"
            latestDetail = intent.getStringExtra("detail")?.take(110).orEmpty()
            isMedia = intent.getBooleanExtra("media", false)
            isPlaying = intent.getBooleanExtra("playing", false)
            notificationCount = intent.getIntExtra("count", 0)
            updatePill()
        }
    }

    override fun onCreate() {
        super.onCreate()
        createChannel()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(
                NOTIFICATION_ID,
                buildNotification(),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, buildNotification())
        }

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        latestTitle = IslandNotificationListener.latestTitle
        latestDetail = IslandNotificationListener.latestDetail
        isMedia = IslandNotificationListener.latestIsMedia
        isPlaying = IslandNotificationListener.latestIsPlaying
        notificationCount = IslandNotificationListener.latestNotificationCount

        ContextCompat.registerReceiver(
            this,
            updates,
            IntentFilter(ACTION_UPDATE),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        createPill()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!android.provider.Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_UPDATE) {
            latestTitle = intent.getStringExtra("title")?.take(70) ?: latestTitle
            latestDetail = intent.getStringExtra("detail")?.take(110).orEmpty()
            isMedia = intent.getBooleanExtra("media", false)
            isPlaying = intent.getBooleanExtra("playing", false)
            notificationCount = intent.getIntExtra("count", notificationCount)
            updatePill()
        }
        return START_STICKY
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                CHANNEL,
                "LithioFactor Live Activities",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps the user-enabled live activity indicator available."
                setShowBadge(false)
            }
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("LithioFactor is active")
            .setContentText("Live activity indicator is enabled")
            .setContentIntent(open)
            .setOngoing(true)
            .setCategory(Notification.CATEGORY_SERVICE)
            .setOnlyAlertOnce(true)
            .build()
    }

    private fun createPill() {
        val density = resources.displayMetrics.density
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(17), dp(9), dp(17), dp(9))
            background = capsuleBackground()
            elevation = 16 * density
            isClickable = true
            isFocusable = true
            contentDescription = "LithioFactor live activity indicator"
            setOnClickListener { setExpanded(!expanded, animate = true) }
            setOnLongClickListener {
                runCatching {
                    startActivity(
                        Intent(this@IslandOverlayService, MainActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    )
                }
                true
            }
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val liveDot = TextView(this).apply {
            text = "●"
            textSize = 8f
            setTextColor(0xFF78D9B4.toInt())
            gravity = Gravity.CENTER
        }
        val title = TextView(this).apply {
            setTextColor(android.graphics.Color.WHITE)
            textSize = 12f
            maxLines = 1
            gravity = Gravity.CENTER_VERTICAL
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
            text = latestTitle
        }
        val count = TextView(this).apply {
            setTextColor(0xFFBFC8D8.toInt())
            textSize = 9f
            gravity = Gravity.CENTER
        }
        header.addView(liveDot, LinearLayout.LayoutParams(dp(13), dp(18)))
        header.addView(title, LinearLayout.LayoutParams(0, dp(22), 1f))
        header.addView(count, LinearLayout.LayoutParams(dp(22), dp(18)))

        val detail = TextView(this).apply {
            setTextColor(0xFFC6CDDA.toInt())
            textSize = 10f
            maxLines = 2
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            setPadding(0, dp(7), 0, dp(5))
            setOnClickListener { openLatestNotification() }
        }

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            visibility = View.GONE
            setPadding(0, dp(4), 0, 0)
        }
        controls.addView(mediaButton("Previous", "‹"), LinearLayout.LayoutParams(0, dp(34), 1f))
        playPauseButton = mediaButton("Play or pause", "Ⅱ")
        controls.addView(playPauseButton, LinearLayout.LayoutParams(0, dp(34), 1f))
        controls.addView(mediaButton("Next", "›"), LinearLayout.LayoutParams(0, dp(34), 1f))

        container.addView(header, LinearLayout.LayoutParams(-1, -2))
        container.addView(detail, LinearLayout.LayoutParams(-1, -2))
        container.addView(controls, LinearLayout.LayoutParams(-1, -2))
        titleView = title
        detailView = detail
        countView = count
        mediaControls = controls
        pill = container

        val params = WindowManager.LayoutParams(
            pillWidth(expanded),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(5)
            horizontalMargin = 0.0f
            if (Build.VERSION.SDK_INT >= 28) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        runCatching { windowManager.addView(container, params) }
            .onFailure { stopSelf() }
        updatePill()
    }

    private fun capsuleBackground(): GradientDrawable {
        return GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(0xFF080A0F.toInt(), 0xFF101520.toInt())
        ).apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(40).toFloat()
            setStroke(dp(1), 0x665E6A7D)
        }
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

    private fun setExpanded(value: Boolean, animate: Boolean) {
        if (expanded == value) return
        expanded = value
        detailView?.visibility = if (expanded && latestDetail.isNotBlank()) View.VISIBLE else View.GONE
        mediaControls?.visibility = if (expanded && isMedia) View.VISIBLE else View.GONE
        val view = pill ?: return
        val params = view.layoutParams as? WindowManager.LayoutParams ?: return
        val targetWidth = pillWidth(expanded)
        resizeAnimator?.cancel()
        if (!animate) {
            params.width = targetWidth
            runCatching { windowManager.updateViewLayout(view, params) }
            return
        }
        resizeAnimator = ValueAnimator.ofInt(params.width, targetWidth).apply {
            duration = 240
            interpolator = DecelerateInterpolator()
            addUpdateListener { animator ->
                params.width = animator.animatedValue as Int
                runCatching { windowManager.updateViewLayout(view, params) }
            }
            start()
        }
    }

    private fun updatePill() {
        titleView?.text = latestTitle
        detailView?.text = latestDetail
        playPauseButton?.apply {
            text = if (isPlaying) "Ⅱ" else "▶"
            contentDescription = if (isPlaying) "Pause playback" else "Resume playback"
        }
        countView?.text = if (notificationCount > 0) {
            if (notificationCount > 9) "9+" else notificationCount.toString()
        } else if (isMedia) {
            if (isPlaying) "♪" else "Ⅱ"
        } else ""
        detailView?.visibility = if (expanded && latestDetail.isNotBlank()) View.VISIBLE else View.GONE
        mediaControls?.visibility = if (expanded && isMedia) View.VISIBLE else View.GONE
        val view = pill ?: return
        val params = view.layoutParams as? WindowManager.LayoutParams ?: return
        if (resizeAnimator?.isRunning != true) {
            params.width = pillWidth(expanded)
            runCatching { windowManager.updateViewLayout(view, params) }
        }
    }

    private fun openLatestNotification() {
        runCatching { IslandNotificationListener.latestNotificationIntent?.send() }
    }

    private fun pillWidth(expand: Boolean): Int {
        val desired = dp(if (expand) 310 else 146)
        val maximum = (resources.displayMetrics.widthPixels - dp(24)).coerceAtLeast(dp(120))
        return desired.coerceAtMost(maximum)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    override fun onDestroy() {
        resizeAnimator?.cancel()
        playPauseButton = null
        runCatching { unregisterReceiver(updates) }
        pill?.let { runCatching { windowManager.removeView(it) } }
        pill = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
