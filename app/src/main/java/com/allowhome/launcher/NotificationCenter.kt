package com.allowhome.launcher

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.compose.runtime.mutableStateListOf
import java.util.UUID

enum class NoticeType(val label: String) {
    ERRORS("Errors"),
    ALLOW_HOME("Allow Home"),
    USER_APPS("Your Apps"),
    SYSTEM("System & More")
}

data class LauncherNotice(
    val id: String,
    val appLabel: String,
    val packageName: String,
    val title: String,
    val message: String,
    val postedAt: Long,
    val type: NoticeType
)

object NotificationCenter {
    val items = mutableStateListOf<LauncherNotice>()
    private val lock = Any()

    fun add(notice: LauncherNotice) {
        synchronized(lock) {
            val existing = items.indexOfFirst { it.id == notice.id }
            if (existing >= 0) items.removeAt(existing)
            items.add(0, notice)
            while (items.size > 150) items.removeAt(items.lastIndex)
        }
    }

    fun reportError(title: String, message: String) {
        add(
            LauncherNotice(
                id = UUID.randomUUID().toString(),
                appLabel = "Allow Home",
                packageName = "com.allowhome.launcher",
                title = title,
                message = message,
                postedAt = System.currentTimeMillis(),
                type = NoticeType.ERRORS
            )
        )
    }

    fun clear() {
        synchronized(lock) { items.clear() }
    }
}

object AllowHomeNotificationChannels {
    fun ensure(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channels = listOf(
            NotificationChannel("allow_home", "Allow Home", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Updates and notifications from Allow Home"
            },
            NotificationChannel("allow_home_errors", "Allow Home errors", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Important launcher errors and warnings"
            }
        )
        manager.createNotificationChannels(channels)
    }
}
