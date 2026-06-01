package com.voidpp.lyricdeck.media

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/**
 * Required so MediaSessionManager.getActiveSessions() can read other apps' sessions.
 * The user must grant Notification Access in system settings for this service to activate.
 */
class WorkoutNotificationListener : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification?) = Unit
    override fun onNotificationRemoved(sbn: StatusBarNotification?) = Unit
}
