package com.allowhome.ultrapack

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

object UltraNotifications {
    const val PAIRING_CHANNEL = "ultra_wireless_pairing"
    const val PAIRING_NOTIFICATION_ID = 3101
    const val EXTRA_PAIRING_CODE = "allow_home_pairing_code"

    fun ensurePairingChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                PAIRING_CHANNEL,
                "Wireless debugging helper",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Shows a user-entered Wireless debugging pairing-code field."
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun postPairing(context: Context, message: String) {
        ensurePairingChannel(context)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val input = RemoteInput.Builder(EXTRA_PAIRING_CODE)
            .setLabel("Six-digit pairing code")
            .setAllowFreeFormInput(true)
            .build()

        val receiverIntent = Intent(context, PairingCodeReceiver::class.java)
            .setAction(PairingCodeReceiver.ACTION_SAVE_CODE)
            .setPackage(context.packageName)
        val receiverPendingIntent = PendingIntent.getBroadcast(
            context,
            3102,
            receiverIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )
        val action = Notification.Action.Builder(
            android.R.drawable.ic_menu_edit,
            "Enter code",
            receiverPendingIntent
        ).addRemoteInput(input).build()

        val openIntent = Intent(context, UltraActivity::class.java)
        val openPendingIntent = PendingIntent.getActivity(
            context,
            3103,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = Notification.Builder(context, PAIRING_CHANNEL)
            .setSmallIcon(android.R.drawable.ic_menu_info_details)
            .setContentTitle("Wireless debugging pairing")
            .setContentText(message)
            .setStyle(Notification.BigTextStyle().bigText(message))
            .setContentIntent(openPendingIntent)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
            .addAction(action)
            .build()

        manager.notify(PAIRING_NOTIFICATION_ID, notification)
    }
}

class PairingCodeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_SAVE_CODE) return
        val results = RemoteInput.getResultsFromIntent(intent)
        val entered = results?.getCharSequence(UltraNotifications.EXTRA_PAIRING_CODE)
            ?.toString()
            .orEmpty()
        val code = entered.filter { it.isDigit() }

        if (code.length == 6) {
            context.getSharedPreferences("ultra_private", Context.MODE_PRIVATE)
                .edit()
                .putString("pairing_code", code)
                .apply()
            UltraNotifications.postPairing(
                context,
                "Code saved locally. Open Allow Home Ultra to copy the ADB pairing command."
            )
        } else {
            UltraNotifications.postPairing(
                context,
                "That does not look like a six-digit code. Use Enter code and try again."
            )
        }
    }

    companion object {
        const val ACTION_SAVE_CODE = "com.allowhome.ultrapack.SAVE_PAIRING_CODE"
    }
}
