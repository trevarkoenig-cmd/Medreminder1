
package com.medreminder.app

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

data class Medication(val id: Int, val name: String, val hour: Int, val minute: Int)

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("medreminder", MODE_PRIVATE) }
    private val meds = mutableListOf<Medication>()
    private lateinit var list: LinearLayout
    private var nextId = 1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        createChannel()
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 10)
        }
        loadMeds()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 28, 24, 24)
            setBackgroundColor(0xFFF8FAFC.toInt())
        }

        root.addView(TextView(this).apply {
            text = "MedReminder"
            textSize = 28f
            gravity = Gravity.CENTER
            setTextColor(0xFF0F172A.toInt())
        })

        root.addView(TextView(this).apply {
            text = "Never Miss a Dose"
            textSize = 15f
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 20)
        })

        val input = EditText(this).apply { hint = "Medication name" }
        root.addView(input)

        root.addView(Button(this).apply {
            text = "Add medication"
            setOnClickListener {
                val name = input.text.toString().trim()
                if (name.isEmpty()) {
                    input.error = "Enter a medication name"
                    return@setOnClickListener
                }
                TimePickerDialog(this@MainActivity, { _, h, m ->
                    val med = Medication(nextId++, name, h, m)
                    meds.add(med)
                    saveMeds()
                    schedule(med)
                    input.text.clear()
                    render()
                }, 9, 0, false).show()
            }
        })

        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val scroll = ScrollView(this)
        scroll.addView(list)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        render()
    }

    private fun loadMeds() {
        val arr = JSONArray(prefs.getString("items", "[]"))
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val med = Medication(o.getInt("id"), o.getString("name"),
                o.getInt("hour"), o.getInt("minute"))
            meds.add(med)
            nextId = maxOf(nextId, med.id + 1)
            schedule(med)
        }
    }

    private fun saveMeds() {
        val arr = JSONArray()
        meds.forEach {
            arr.put(JSONObject().put("id", it.id).put("name", it.name)
                .put("hour", it.hour).put("minute", it.minute))
        }
        prefs.edit().putString("items", arr.toString()).apply()
    }

    private fun render() {
        list.removeAllViews()
        if (meds.isEmpty()) {
            list.addView(TextView(this).apply {
                text = "No medications added yet."
                textSize = 16f
                setPadding(8, 24, 8, 8)
            })
        }
        meds.forEach { med ->
            val row = LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL
                setPadding(12, 12, 4, 12)
                setBackgroundColor(0xFFFFFFFF.toInt())
            }
            row.addView(TextView(this).apply {
                text = "${med.name}\nDaily reminder: %02d:%02d".format(med.hour, med.minute)
                textSize = 16f
            }, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(Button(this).apply {
                text = "Delete"
                setOnClickListener {
                    cancel(med.id)
                    meds.remove(med)
                    saveMeds()
                    render()
                }
            })
            list.addView(row)
        }
    }

    private fun schedule(med: Medication) {
        val intent = Intent(this, ReminderReceiver::class.java)
            .putExtra("name", med.name)
        val pi = PendingIntent.getBroadcast(this, med.id, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, med.hour)
            set(Calendar.MINUTE, med.minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
        }
        (getSystemService(ALARM_SERVICE) as AlarmManager).setRepeating(
            AlarmManager.RTC_WAKEUP, cal.timeInMillis, AlarmManager.INTERVAL_DAY, pi)
    }

    private fun cancel(id: Int) {
        val pi = PendingIntent.getBroadcast(this, id,
            Intent(this, ReminderReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        (getSystemService(ALARM_SERVICE) as AlarmManager).cancel(pi)
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel("medications",
                "Medication reminders", NotificationManager.IMPORTANCE_HIGH)
            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }
    }
}
