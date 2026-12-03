package com.medreminder.app

import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.app.PendingIntent
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

data class Medication(val id: Int, val name: String, val hour: Int, val minute: Int)

class MainActivity : Activity() {
    private lateinit var list: LinearLayout
    private lateinit var nameInput: EditText
    private var selectedHour = 9
    private var selectedMinute = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        createNotificationChannel()
        askNotificationPermission()
        buildScreen()
        renderMedications()
    }

    private fun buildScreen() {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 36, 32, 24)
            setBackgroundColor(0xFFF5F7FB.toInt())
        }
        val title = TextView(this).apply {
            text = "MedReminder"
            textSize = 28f
            setTextColor(0xFF172554.toInt())
            gravity = Gravity.CENTER_VERTICAL
        }
        val subtitle = TextView(this).apply {
            text = "Simple, private medication reminders"
            textSize = 14f
            setTextColor(0xFF64748B.toInt())
        }
        nameInput = EditText(this).apply {
            hint = "Medication name"
            textSize = 16f
            singleLine = true
            setPadding(18, 12, 18, 12)
            setBackgroundColor(0xFFFFFFFF.toInt())
        }
        val timeButton = Button(this).apply {
            text = "Reminder time: 9:00 AM"
            setOnClickListener {
                TimePickerDialog(this@MainActivity, { _, h, m ->
                    selectedHour = h
                    selectedMinute = m
                    text = "Reminder time: " + String.format("%02d:%02d", h, m)
                }, selectedHour, selectedMinute, false).show()
            }
        }
        val addButton = Button(this).apply {
            text = "Add medication"
            setOnClickListener { addMedication() }
        }
        val section = TextView(this).apply {
            text = "Your medications"
            textSize = 20f
            setTextColor(0xFF172554.toInt())
            setPadding(0, 24, 0, 8)
        }
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        page.addView(title)
        page.addView(subtitle)
        page.addView(nameInput, matchWrap())
        page.addView(timeButton, matchWrap())
        page.addView(addButton, matchWrap())
        page.addView(section)
        page.addView(list, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))
        val scroll = android.widget.ScrollView(this).apply { addView(page) }
        setContentView(scroll)
    }

    private fun matchWrap() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    ).apply { topMargin = 12 }

    private fun addMedication() {
        val name = nameInput.text.toString().trim()
        if (name.isEmpty()) {
            nameInput.error = "Enter a medication name"
            return
        }
        val items = loadMedications().toMutableList()
        val id = (System.currentTimeMillis() % Int.MAX_VALUE).toInt()
        val medication = Medication(id, name, selectedHour, selectedMinute)
        items.add(medication)
        saveMedications(items)
        scheduleReminder(medication)
        nameInput.text.clear()
        renderMedications()
        Toast.makeText(this, "Reminder saved", Toast.LENGTH_SHORT).show()
    }

    private fun renderMedications() {
        list.removeAllViews()
        val items = loadMedications()
        if (items.isEmpty()) {
            list.addView(TextView(this).apply {
                text = "No medications added yet."
                textSize = 15f
                setTextColor(0xFF64748B.toInt())
                setPadding(0, 12, 0, 12)
            })
            return
        }
        items.forEach { med ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(16, 12, 8, 12)
                setBackgroundColor(0xFFFFFFFF.toInt())
            }
            val info = TextView(this).apply {
                text = "${med.name}\nDaily at ${String.format("%02d:%02d", med.hour, med.minute)}"
                textSize = 16f
                setTextColor(0xFF1E293B.toInt())
            }
            row.addView(info, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            val delete = Button(this).apply {
                text = "Remove"
                setOnClickListener {
                    cancelReminder(med)
                    saveMedications(loadMedications().filterNot { it.id == med.id })
                    renderMedications()
                }
            }
            row.addView(delete)
            val params = matchWrap().apply { bottomMargin = 8 }
            list.addView(row, params)
        }
    }

    private fun loadMedications(): List<Medication> {
        val raw = getSharedPreferences("meds", Context.MODE_PRIVATE).getString("items", "[]")
        val array = JSONArray(raw)
        return (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            Medication(o.getInt("id"), o.getString("name"), o.getInt("hour"), o.getInt("minute"))
        }
    }

    private fun saveMedications(items: List<Medication>) {
        val array = JSONArray()
        items.forEach { m ->
            array.put(JSONObject().put("id", m.id).put("name", m.name)
                .put("hour", m.hour).put("minute", m.minute))
        }
        getSharedPreferences("meds", Context.MODE_PRIVATE).edit()
            .putString("items", array.toString()).apply()
    }

    private fun scheduleReminder(med: Medication) {
        val alarm = getSystemService(ALARM_SERVICE) as AlarmManager
        val intent = Intent(this, ReminderReceiver::class.java).apply {
            putExtra("name", med.name)
            putExtra("id", med.id)
        }
        val pending = PendingIntent.getBroadcast(
            this, med.id, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, med.hour)
            set(Calendar.MINUTE, med.minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
        }
        alarm.setInexactRepeating(
            AlarmManager.RTC_WAKEUP, cal.timeInMillis,
            AlarmManager.INTERVAL_DAY, pending
        )
    }

    private fun cancelReminder(med: Medication) {
        val intent = Intent(this, ReminderReceiver::class.java)
        val pending = PendingIntent.getBroadcast(
            this, med.id, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        (getSystemService(ALARM_SERVICE) as AlarmManager).cancel(pending)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = android.app.NotificationChannel(
                "med_reminders", "Medication reminders",
                android.app.NotificationManager.IMPORTANCE_HIGH
            )
            getSystemService(android.app.NotificationManager::class.java)
                .createNotificationChannel(channel)
        }
    }

    private fun askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 100)
        }
    }
}
