
package com.medreminder.app

import android.app.Notification
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val name = intent.getStringExtra("name") ?: "Your medication"

        val notification = if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(context, "medications")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("Medication reminder")
                .setContentText("Time to take $name")
                .setAutoCancel(true)
                .build()
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(context)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("Medication reminder")
                .setContentText("Time to take $name")
                .setAutoCancel(true)
                .build()
        }

        val manager = context.getSystemService(
            Context.NOTIFICATION_SERVICE
        ) as NotificationManager

        manager.notify(name.hashCode(), notification)
    }
}
