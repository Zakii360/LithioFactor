package com.lithiofactor.launcher
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
class IslandNotificationListener: NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        // Notification content is deliberately not persisted or transmitted.
    }
}
