package com.allowhome.launcher
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
class AllowHomeNotificationListener : NotificationListenerService() {
 override fun onNotificationPosted(sbn: StatusBarNotification?) { /* User-enabled notification access only; do not persist private content. */ }
}
