
package com.medreminder.app

import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.app.PendingIntent
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class Medication(
    val id: Int,
    val name: String,
    val hour: Int,
    val minute: Int
)

data class DoseRecord(
    val id: Long,
    val medication: String,
    val timestamp: Long
)

class MainActivity : Activity() {

    private val prefsName = "medreminder"
    private val medicationKey = "items"
    private val doseKey = "dose_history"

    private lateinit var root: LinearLayout
    private lateinit var content: LinearLayout
    private lateinit var countText: TextView
    private lateinit var historyLayout: LinearLayout

    private val background = Color.rgb(248, 246, 255)
    private val purple = Color.rgb(133, 105, 210)
    private val dark = Color.rgb(48, 43, 65)
    private val muted = Color.rgb(130, 123, 145)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        createNotificationChannel()
        requestNotificationPermission()
        buildScreen()
        refreshScreen()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun buildScreen() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(background)
        }

        val scroll = ScrollView(this)

        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(30))
        }

        scroll.addView(content)
        root.addView(
            scroll,
            LinearLayout.LayoutParams(-1, 0, 1f)
        )

        setContentView(root)
    }

    private fun addText(
        parent: LinearLayout,
        text: String,
        size: Float,
        color: Int,
        bold: Boolean = false
    ): TextView {
        val view = TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(null, Typeface.BOLD)
        }

        parent.addView(
            view,
            LinearLayout.LayoutParams(-1, -2).apply {
                bottomMargin = dp(8)
            }
        )

        return view
    }

    private fun addButton(
        parent: LinearLayout,
        text: String,
        color: Int = purple,
        action: () -> Unit
    ) {
        val button = Button(this).apply {
            this.text = text
            setTextColor(Color.WHITE)
            setBackgroundColor(color)
            isAllCaps = false
            textSize = 14f
            setOnClickListener { action() }
        }

        parent.addView(
            button,
            LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(5)
                bottomMargin = dp(5)
            }
        )
    }

    private fun card(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            setBackgroundColor(Color.WHITE)
            elevation = dp(2).toFloat()
        }
    }

    private fun buildScreenContent() {
        content.removeAllViews()

        addText(content, "MedReminder", 30f, dark, true)
        addText(content, "Your medication, your schedule.", 15f, muted)

        val countCard = card()
        countCard.setBackgroundColor(Color.rgb(238, 231, 255))

        countText = addText(
            countCard,
            "0 doses logged today",
            23f,
            purple,
            true
        )

        addText(
            countCard,
            "Every dose counts. Log as often as needed.",
            13f,
            dark
        )

        content.addView(
            countCard,
            LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(15)
                bottomMargin = dp(20)
            }
        )

        addText(content, "My Medications", 21f, dark, true)

        val medications = loadMedications()

        if (medications.isEmpty()) {
            addText(
                content,
                "No medications added yet.",
                14f,
                muted
            )
        }

        medications.forEach { med ->
            val medCard = card()

            addText(medCard, med.name, 19f, dark, true)

            val time = String.format(
                Locale.getDefault(),
                "%02d:%02d",
                med.hour,
                med.minute
            )

            addText(
                medCard,
                "Reminder: $time",
                14f,
                muted
            )

            addButton(medCard, "＋ Log Dose") {
                logDose(med)
            }

            addButton(
                medCard,
                "Remove Medication",
                Color.rgb(205, 105, 120)
            ) {
                removeMedication(med)
            }

            content.addView(
                medCard,
                LinearLayout.LayoutParams(-1, -2).apply {
                    topMargin = dp(8)
                    bottomMargin = dp(8)
                }
            )
        }

        addText(content, "Add Medication", 21f, dark, true)

        val nameInput = EditText(this).apply {
            hint = "Medication name"
            textSize = 16f
            setSingleLine(true)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            setBackgroundColor(Color.WHITE)
        }

        content.addView(
            nameInput,
            LinearLayout.LayoutParams(-1, -2).apply {
                bottomMargin = dp(8)
            }
        )

        addButton(content, "＋ Add Medication & Set Reminder") {
            val name = nameInput.text.toString().trim()

            if (name.isEmpty()) {
                Toast.makeText(
                    this,
                    "Enter a medication name.",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                TimePickerDialog(
                    this,
                    { _, hour, minute ->
                        val meds = loadMedications()
                        val nextId = (meds.maxOfOrNull { it.id } ?: 0) + 1

                        val med = Medication(
                            nextId,
                            name,
                            hour,
                            minute
                        )

                        val updated = meds.toMutableList()
                        updated.add(med)
                        saveMedications(updated)
                        scheduleReminder(med)
                        refreshScreen()

                        Toast.makeText(
                            this,
                            "Medication added!",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    9,
                    0,
                    false
                ).show()
            }
        }

        addText(
            content,
            "Dose History",
            21f,
            dark,
            true
        )

        historyLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        content.addView(historyLayout)

        addButton(
            content,
            "Undo Last Dose",
            Color.rgb(190, 135, 150)
        ) {
            undoLastDose()
        }
    }

    private fun refreshScreen() {
        buildScreenContent()
        updateDoseHistory()
    }

    private fun loadMedications(): List<Medication> {
        val json = prefs().getString(medicationKey, "[]") ?: "[]"
        val array = JSONArray(json)
        val result = mutableListOf<Medication>()

        for (i in 0 until array.length()) {
            val item = array.getJSONObject(i)

            result.add(
                Medication(
                    item.getInt("id"),
                    item.getString("name"),
                    item.getInt("hour"),
                    item.getInt("minute")
                )
            )
        }

        return result
    }

    private fun saveMedications(meds: List<Medication>) {
        val array = JSONArray()

        meds.forEach { med ->
            array.put(
                JSONObject().apply {
                    put("id", med.id)
                    put("name", med.name)
                    put("hour", med.hour)
                    put("minute", med.minute)
                }
            )
        }

        prefs().edit()
            .putString(medicationKey, array.toString())
            .apply()
    }

    private fun loadDoses(): MutableList<DoseRecord> {
        val json = prefs().getString(doseKey, "[]") ?: "[]"
        val array = JSONArray(json)
        val result = mutableListOf<DoseRecord>()

        for (i in 0 until array.length()) {
            val item = array.getJSONObject(i)

            result.add(
                DoseRecord(
                    item.getLong("id"),
                    item.getString("medication"),
                    item.getLong("timestamp")
                )
            )
        }

        return result
    }

    private fun saveDoses(records: List<DoseRecord>) {
        val array = JSONArray()

        records.forEach { record ->
            array.put(
                JSONObject().apply {
                    put("id", record.id)
                    put("medication", record.medication)
                    put("timestamp", record.timestamp)
                }
            )
        }

        prefs().edit()
            .putString(doseKey, array.toString())
            .apply()
    }

    private fun logDose(med: Medication) {
        val records = loadDoses()

        records.add(
            DoseRecord(
                System.currentTimeMillis(),
                med.name,
                System.currentTimeMillis()
            )
        )

        saveDoses(records)
        refreshScreen()

        Toast.makeText(
            this,
            "${med.name} dose logged!",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun undoLastDose() {
        val records = loadDoses()

        if (records.isEmpty()) {
            Toast.makeText(
                this,
                "No doses to undo.",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        records.removeAt(records.lastIndex)
        saveDoses(records)
        refreshScreen()

        Toast.makeText(
            this,
            "Last dose removed.",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun updateDoseHistory() {
        val records = loadDoses()
        val today = SimpleDateFormat(
            "yyyyMMdd",
            Locale.getDefault()
        ).format(Date())

        val todayCount = records.count {
            SimpleDateFormat(
                "yyyyMMdd",
                Locale.getDefault()
            ).format(Date(it.timestamp)) == today
        }

        countText.text = "$todayCount doses logged today"

        historyLayout.removeAllViews()

        if (records.isEmpty()) {
            addText(
                historyLayout,
                "No doses logged yet.",
                14f,
                muted
            )
            return
        }

        val formatter = SimpleDateFormat(
            "MMM d, yyyy • h:mm a",
            Locale.getDefault()
        )

        records.sortedByDescending { it.timestamp }
            .take(50)
            .forEach { record ->

                val entry = TextView(this).apply {
                    text = "✓  ${record.medication}\n    ${formatter.format(Date(record.timestamp))}"
                    textSize = 14f
                    setTextColor(dark)
                    setPadding(dp(12), dp(12), dp(12), dp(12))
                    setBackgroundColor(Color.WHITE)
                }

                historyLayout.addView(
                    entry,
                    LinearLayout.LayoutParams(-1, -2).apply {
                        bottomMargin = dp(6)
                    }
                )
            }
    }

    private fun removeMedication(med: Medication) {
        val intent = Intent(this, ReminderReceiver::class.java)
            .putExtra("name", med.name)

        val pendingIntent = PendingIntent.getBroadcast(
            this,
            med.id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE
        )

        val alarmManager =
            getSystemService(Context.ALARM_SERVICE) as AlarmManager

        alarmManager.cancel(pendingIntent)

        saveMedications(
            loadMedications().filter { it.id != med.id }
        )

        refreshScreen()
    }

    private fun scheduleReminder(med: Medication) {
        val alarmManager =
            getSystemService(Context.ALARM_SERVICE) as AlarmManager

        val intent = Intent(this, ReminderReceiver::class.java)
            .putExtra("name", med.name)

        val pendingIntent = PendingIntent.getBroadcast(
            this,
            med.id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE
        )

        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, med.hour)
            set(Calendar.MINUTE, med.minute)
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

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = android.app.NotificationChannel(
                "medications",
                "Medication reminders",
                android.app.NotificationManager.IMPORTANCE_HIGH
            )

            val manager =
                getSystemService(Context.NOTIFICATION_SERVICE)
                    as android.app.NotificationManager

            manager.createNotificationChannel(channel)
        }
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                100
            )
        }
    }

    private fun prefs() =
        getSharedPreferences(prefsName, Context.MODE_PRIVATE)
}
