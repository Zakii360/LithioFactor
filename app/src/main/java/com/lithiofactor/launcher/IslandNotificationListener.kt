package com.lithiofactor.launcher

import android.app.Notification
import android.content.Intent
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class IslandNotificationListener : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName || !Settings.canDrawOverlays(this)) return

        val extras = sbn.notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
            ?.takeIf { it.isNotBlank() }
            ?: sbn.packageName.substringAfterLast('.')
        val detail = (
            extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
                ?: extras.getCharSequence(Notification.EXTRA_TEXT)
                ?: extras.getCharSequence(Notification.EXTRA_SUB_TEXT)
            )?.toString().orEmpty()

        sendBroadcast(
            Intent(IslandOverlayService.ACTION_UPDATE)
                .setPackage(packageName)
                .putExtra("title", title)
                .putExtra("detail", detail)
        )
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName) return
        sendBroadcast(
            Intent(IslandOverlayService.ACTION_UPDATE)
                .setPackage(packageName)
                .putExtra("title", "LithioFactor")
                .putExtra("detail", "Live activities ready")
        )
    }
}
