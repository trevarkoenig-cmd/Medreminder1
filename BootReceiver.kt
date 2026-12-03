package com.medreminder.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import org.json.JSONArray

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val raw = context.getSharedPreferences("meds", Context.MODE_PRIVATE)
            .getString("items", "[]")
        val array = JSONArray(raw)
        for (i in 0 until array.length()) {
            val o = array.getJSONObject(i)
            val med = Medication(o.getInt("id"), o.getString("name"),
                o.getInt("hour"), o.getInt("minute"))
            val alarm = context.getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager
            val reminderIntent = Intent(context, ReminderReceiver::class.java).apply {
                putExtra("name", med.name)
                putExtra("id", med.id)
            }
            val pending = android.app.PendingIntent.getBroadcast(
                context, med.id, reminderIntent,
                android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
            )
            val cal = java.util.Calendar.getInstance().apply {
                set(java.util.Calendar.HOUR_OF_DAY, med.hour)
                set(java.util.Calendar.MINUTE, med.minute)
                set(java.util.Calendar.SECOND, 0)
                set(java.util.Calendar.MILLISECOND, 0)
                if (timeInMillis <= System.currentTimeMillis()) add(java.util.Calendar.DAY_OF_YEAR, 1)
            }
            alarm.setInexactRepeating(
                android.app.AlarmManager.RTC_WAKEUP, cal.timeInMillis,
                android.app.AlarmManager.INTERVAL_DAY, pending
            )
        }
    }
}
