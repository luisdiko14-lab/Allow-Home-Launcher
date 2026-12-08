package com.allowhome.launcher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class AllowHomeBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return

        val preferences = context.getSharedPreferences("allow_home_settings", Context.MODE_PRIVATE)
        if (preferences.getBoolean("launch_on_boot", false)) {
            // Android starts the selected HOME app itself after boot. This receiver
            // only performs lightweight startup initialization; it does not try
            // to launch an Activity from the background.
            AllowHomeNotificationChannels.ensure(context)
            preferences.edit().putLong("last_boot_seen", System.currentTimeMillis()).apply()
        }
    }
}
