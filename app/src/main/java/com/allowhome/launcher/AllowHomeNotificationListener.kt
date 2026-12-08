package com.allowhome.launcher

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class AllowHomeNotificationListener : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return

        val notification = sbn.notification ?: return
        val extras = notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val message = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
            ?.takeIf { it.isNotBlank() }
            ?: extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()

        val label = runCatching {
            val appInfo = packageManager.getApplicationInfo(sbn.packageName, 0)
            packageManager.getApplicationLabel(appInfo).toString()
        }.getOrDefault(sbn.packageName)

        val type = when {
            notification.category == Notification.CATEGORY_ERROR -> NoticeType.ERRORS
            sbn.packageName == packageName -> NoticeType.ALLOW_HOME
            sbn.packageName == "android" || sbn.packageName.startsWith("com.android.") -> NoticeType.SYSTEM
            else -> NoticeType.USER_APPS
        }

        NotificationCenter.add(
            LauncherNotice(
                id = sbn.key,
                appLabel = label,
                packageName = sbn.packageName,
                title = title.ifBlank { label },
                message = message,
                postedAt = sbn.postTime,
                type = type
            )
        )
    }
}
