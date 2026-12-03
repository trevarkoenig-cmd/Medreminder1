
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

        val prefs = context.getSharedPreferences(
            "medreminder",
            Context.MODE_PRIVATE
        )

        val raw = prefs.getString("items", "[]") ?: "[]"
        val medications = JSONArray(raw)

        val alarmManager =
            context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        for (i in 0 until medications.length()) {

            val medication = medications.getJSONObject(i)

            val medId = medication.getInt("id")
            val medName = medication.getString("name")

            val times = mutableListOf<Int>()

            if (medication.has("times")) {
                val savedTimes = medication.getJSONArray("times")

                for (j in 0 until savedTimes.length()) {
                    times.add(savedTimes.getInt(j))
                }
            } else if (
                medication.has("hour") &&
                medication.has("minute")
            ) {
                times.add(
                    medication.getInt("hour") * 60 +
                    medication.getInt("minute")
                )
            }

            for (minuteOfDay in times) {

                val hour = minuteOfDay / 60
                val minute = minuteOfDay % 60

                val reminderIntent = Intent(
                    context,
                    ReminderReceiver::class.java
                ).apply {
                    putExtra("name", medName)
                }

                val requestCode =
                    medId * 1440 + minuteOfDay + 10000

                val pendingIntent = PendingIntent.getBroadcast(
                    context,
                    requestCode,
                    reminderIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or
                    PendingIntent.FLAG_IMMUTABLE
                )

                val calendar = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, hour)
                    set(Calendar.MINUTE, minute)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)

                    if (timeInMillis <= System.currentTimeMillis()) {
                        add(Calendar.DAY_OF_YEAR, 1)
                    }
                }

                alarmManager.setRepeating(
                    AlarmManager.RTC_WAKEUP,
                    calendar.timeInMillis,
                    AlarmManager.INTERVAL_DAY,
                    pendingIntent
                )
            }
        }
    }
}
