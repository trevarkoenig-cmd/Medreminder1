
package com.medreminder.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import org.json.JSONArray
import java.util.Calendar

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        val prefs = context.getSharedPreferences("medreminder", Context.MODE_PRIVATE)
        val items = JSONArray(prefs.getString("items", "[]"))
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        for (i in 0 until items.length()) {
            val item = items.getJSONObject(i)
            val id = item.getInt("id")

            val reminderIntent = Intent(context, ReminderReceiver::class.java)
                .putExtra("name", item.getString("name"))

            val pending = PendingIntent.getBroadcast(
                context,
                id,
                reminderIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val calendar = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, item.getInt("hour"))
                set(Calendar.MINUTE, item.getInt("minute"))
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)

                if (timeInMillis <= System.currentTimeMillis()) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }

            alarm.setRepeating(
                AlarmManager.RTC_WAKEUP,
                calendar.timeInMillis,
                AlarmManager.INTERVAL_DAY,
                pending
            )
        }
    }
}
