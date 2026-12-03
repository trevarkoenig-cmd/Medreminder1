package com.medreminder.app

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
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
    val times: MutableList<Int>
)

data class DoseLog(
    val id: Long,
    val medId: Int,
    val medName: String,
    val timestamp: Long
)

class MainActivity : Activity() {

    private val prefs by lazy {
        getSharedPreferences("medreminder", MODE_PRIVATE)
    }

    private val meds = mutableListOf<Medication>()
    private val logs = mutableListOf<DoseLog>()

    private lateinit var content: LinearLayout
    private var nextId = 1
    private var nextLogId = 1L

    private val pink = Color.rgb(255, 232, 241)
    private val lavender = Color.rgb(239, 233, 255)
    private val mint = Color.rgb(226, 248, 238)
    private val dark = Color.rgb(65, 53, 78)
    private val purple = Color.rgb(137, 103, 190)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        createChannel()
        loadMeds()
        loadLogs()

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(
                arrayOf(Manifest.permission.POST_NOTIFICATIONS), 10
            )
        }

        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.rgb(250, 247, 253))
        }

        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 28, 20, 32)
        }

        scroll.addView(content)
        setContentView(scroll)

        render()
    }

    private fun rounded(color: Int, radius: Float = 24f): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = radius
        }
    }

    private fun text(
        value: String,
        size: Float,
        color: Int = dark,
        bold: Boolean = false
    ): TextView {
        return TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(null, Typeface.BOLD)
        }
    }

    private fun addSpace(parent: LinearLayout, height: Int) {
        parent.addView(android.view.View(this), LinearLayout.LayoutParams(1, height))
    }

    private fun button(
        label: String,
        color: Int,
        action: () -> Unit
    ): Button {
        return Button(this).apply {
            text = label
            textSize = 13f
            setTextColor(dark)
            background = rounded(color, 22f)
            setPadding(10, 5, 10, 5)
            setOnClickListener { action() }
        }
    }

    private fun card(color: Int = Color.WHITE): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18, 16, 18, 16)
            background = rounded(color)
        }
    }

    private fun render() {
        content.removeAllViews()

        content.addView(text("🌸 MedReminder", 29f, dark, true))
        addSpace(content, 5)
        content.addView(
            text("Your little daily wellness companion", 15f, purple)
        )
        addSpace(content, 22)

        val todayLogs = logs.filter {
            dateKey(it.timestamp) == todayKey()
        }

        val summary = card(lavender)
        summary.addView(text("💗 TODAY'S DOSES", 13f, purple, true))
        addSpace(summary, 5)
        summary.addView(text("${todayLogs.size}", 38f, dark, true))
        summary.addView(text("dose entries recorded today", 14f))
        summary.addView(
            text(
                "Your prescribed instructions still determine when and how much to take.",
                12f
            )
        )

        content.addView(summary)
        addSpace(content, 22)

        content.addView(text("My medications", 21f, dark, true))
        addSpace(content, 10)

        content.addView(button("＋  Add medication", pink) {
            addMedication()
        })

        addSpace(content, 15)

        if (meds.isEmpty()) {
            val empty = card(mint)
            empty.addView(text("🌱 No medications yet", 17f, dark, true))
            empty.addView(
                text("Add a medication to start your reminder list.", 14f)
            )
            content.addView(empty)
        }

        meds.forEach { med ->
            val medCard = card(Color.WHITE)

            medCard.addView(text("💊  ${med.name}", 19f, dark, true))
            addSpace(medCard, 7)

            val timeText = med.times.sorted().joinToString("  •  ") {
                formatTime(it)
            }

            medCard.addView(
                text("Daily reminders: $timeText", 13f, purple)
            )

            val medLogs = todayLogs.filter { it.medId == med.id }

            addSpace(medCard, 10)
            medCard.addView(
                text("Today's logged doses: ${medLogs.size}", 14f, dark, true)
            )

            addSpace(medCard, 10)

            medCard.addView(button("✓  I Took This Dose", mint) {
                logDose(med)
            })

            addSpace(medCard, 5)

            medCard.addView(button("＋  Manage reminder times", lavender) {
                manageTimes(med)
            })

            if (medLogs.isNotEmpty()) {
                addSpace(medCard, 5)
                medCard.addView(button("↶  Undo last dose", pink) {
                    undoDose(med)
                })
            }

            addSpace(medCard, 5)

            medCard.addView(button("Delete medication", Color.rgb(245, 238, 243)) {
                AlertDialog.Builder(this)
                    .setTitle("Delete ${med.name}?")
                    .setMessage(
                        "This removes the medication and its reminders. " +
                        "Existing dose history will remain."
                    )
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Delete") { _, _ ->
                        cancelReminders(med)
                        meds.remove(med)
                        saveMeds()
                        render()
                    }
                    .show()
            })

            content.addView(medCard)
            addSpace(content, 13)
        }

        content.addView(text("📖 Dose history", 21f, dark, true))
        addSpace(content, 10)

        if (logs.isEmpty()) {
            val empty = card(lavender)
            empty.addView(text("No doses logged yet.", 14f))
            content.addView(empty)
        } else {
            logs.sortedByDescending { it.timestamp }.forEach { entry ->
                val historyCard = card(Color.WHITE)

                historyCard.addView(
                    text("💗 ${entry.medName}", 15f, dark, true)
                )

                historyCard.addView(
                    text(
                        SimpleDateFormat(
                            "MMM d, yyyy • h:mm a",
                            Locale.getDefault()
                        ).format(Date(entry.timestamp)),
                        13f,
                        purple
                    )
                )

                content.addView(historyCard)
                addSpace(content, 7)
            }
        }

        addSpace(content, 18)

        content.addView(
            text(
                "MedReminder records what you log. It does not determine " +
                "whether another dose is safe or due. Follow your prescription.",
                12f
            )
        )
    }

    private fun addMedication() {
        val input = EditText(this).apply {
            hint = "Medication name"
            setSingleLine(true)
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 10, 24, 0)
            addView(input)
        }

        AlertDialog.Builder(this)
            .setTitle("Add medication 💊")
            .setView(layout)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Choose reminder time") { _, _ ->
                val name = input.text.toString().trim()

                if (name.isEmpty()) {
                    Toast.makeText(
                        this,
                        "Enter a medication name",
                        Toast.LENGTH_SHORT
                    ).show()
                    return@setPositiveButton
                }

                val times = mutableListOf<Int>()
                chooseAnotherTime(name, times)
            }
            .show()
    }

    private fun chooseAnotherTime(
        name: String,
        times: MutableList<Int>
    ) {
        val now = Calendar.getInstance()

        TimePickerDialog(
            this,
            { _, hour, minute ->
                val value = hour * 60 + minute

                if (value !in times) {
                    times.add(value)
                }

                AlertDialog.Builder(this)
                    .setTitle("Add another reminder?")
                    .setMessage(
                        "Selected times: " +
                        times.sorted().joinToString(", ") { formatTime(it) }
                    )
                    .setNegativeButton("Finish") { _, _ ->
                        finishAddingMedication(name, times)
                    }
                    .setPositiveButton("Add another") { _, _ ->
                        chooseAnotherTime(name, times)
                    }
                    .show()
            },
            now.get(Calendar.HOUR_OF_DAY),
            now.get(Calendar.MINUTE),
            false
        ).show()
    }

    private fun finishAddingMedication(
        name: String,
        times: MutableList<Int>
    ) {
        if (times.isEmpty()) return

        val med = Medication(nextId++, name, times.toMutableList())

        meds.add(med)
        saveMeds()
        scheduleReminders(med)
        render()
    }

    private fun manageTimes(med: Medication) {
        val options = arrayOf(
            "Add another reminder time",
            "Remove a reminder time"
        )

        AlertDialog.Builder(this)
            .setTitle("${med.name} reminders")
            .setItems(options) { _, which ->
                if (which == 0) {
                    addReminderTime(med)
                } else {
                    removeReminderTime(med)
                }
            }
            .show()
    }

    private fun addReminderTime(med: Medication) {
        val now = Calendar.getInstance()

        TimePickerDialog(
            this,
            { _, hour, minute ->
                val value = hour * 60 + minute

                if (value in med.times) {
                    Toast.makeText(
                        this,
                        "That reminder time already exists",
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    med.times.add(value)
                    saveMeds()
                    scheduleReminders(med)
                    render()
                }
            },
            now.get(Calendar.HOUR_OF_DAY),
            now.get(Calendar.MINUTE),
            false
        ).show()
    }

    private fun removeReminderTime(med: Medication) {
        if (med.times.isEmpty()) return

        val sorted = med.times.sorted()
        val options = sorted.map { formatTime(it) }.toTypedArray()

        AlertDialog.Builder(this)
            .setTitle("Remove which reminder?")
            .setItems(options) { _, which ->
                med.times.remove(sorted[which])
                saveMeds()
                scheduleReminders(med)
                render()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun logDose(med: Medication) {
        logs.add(
            DoseLog(
                nextLogId++,
                med.id,
                med.name,
                System.currentTimeMillis()
            )
        )

        saveLogs()
        render()

        Toast.makeText(
            this,
            "${med.name} dose logged 💗",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun undoDose(med: Medication) {
        val latest = logs
            .filter {
                it.medId == med.id &&
                dateKey(it.timestamp) == todayKey()
            }
            .maxByOrNull { it.timestamp }

        if (latest != null) {
            logs.remove(latest)
            saveLogs()
            render()

            Toast.makeText(
                this,
                "Last dose entry removed",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun todayKey(): String =
        dateKey(System.currentTimeMillis())

    private fun dateKey(timestamp: Long): String {
        return SimpleDateFormat(
            "yyyy-MM-dd",
            Locale.US
        ).format(Date(timestamp))
    }

    private fun formatTime(minutes: Int): String {
        val hour = minutes / 60
        val minute = minutes % 60

        return SimpleDateFormat(
            "h:mm a",
            Locale.getDefault()
        ).format(
            Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
            }.time
        )
    }

    private fun loadMeds() {
        val arr = JSONArray(prefs.getString("items", "[]"))

        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)

            val times = mutableListOf<Int>()

            if (o.has("times")) {
                val savedTimes = o.getJSONArray("times")
                for (j in 0 until savedTimes.length()) {
                    times.add(savedTimes.getInt(j))
                }
            } else if (o.has("hour") && o.has("minute")) {
                // Migrate existing single-time reminders.
                times.add(
                    o.getInt("hour") * 60 + o.getInt("minute")
                )
            }

            val med = Medication(
                o.getInt("id"),
                o.getString("name"),
                times
            )

            meds.add(med)
            nextId = maxOf(nextId, med.id + 1)
            scheduleReminders(med)
        }
    }

    private fun saveMeds() {
        val arr = JSONArray()

        meds.forEach { med ->
            val times = JSONArray()
            med.times.sorted().forEach { times.put(it) }

            arr.put(
                JSONObject()
                    .put("id", med.id)
                    .put("name", med.name)
                    .put("times", times)
            )
        }

        prefs.edit().putString("items", arr.toString()).apply()
    }

    private fun loadLogs() {
        val arr = JSONArray(prefs.getString("dose_logs", "[]"))

        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)

            val entry = DoseLog(
                o.getLong("id"),
                o.getInt("medId"),
                o.getString("medName"),
                o.getLong("timestamp")
            )

            logs.add(entry)
            nextLogId = maxOf(nextLogId, entry.id + 1)
        }
    }

    private fun saveLogs() {
        val arr = JSONArray()

        logs.forEach {
            arr.put(
                JSONObject()
                    .put("id", it.id)
                    .put("medId", it.medId)
                    .put("medName", it.medName)
                    .put("timestamp", it.timestamp)
            )
        }

        prefs.edit().putString("dose_logs", arr.toString()).apply()
    }

    private fun reminderRequestCode(med: Medication, minute: Int): Int {
        return med.id * 1440 + minute + 10000
    }

    private fun scheduleReminders(med: Medication) {
        cancelReminders(med)

        med.times.forEach { minute ->
            val hour = minute / 60
            val min = minute % 60

            val intent = Intent(this, ReminderReceiver::class.java)
                .putExtra("name", med.name)

            val pi = PendingIntent.getBroadcast(
                this,
                reminderRequestCode(med, minute),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or
                    PendingIntent.FLAG_IMMUTABLE
            )

            val cal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, min)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)

                if (timeInMillis <= System.currentTimeMillis()) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }

            (getSystemService(ALARM_SERVICE) as AlarmManager)
                .setRepeating(
                    AlarmManager.RTC_WAKEUP,
                    cal.timeInMillis,
                    AlarmManager.INTERVAL_DAY,
                    pi
                )
        }
    }

    private fun cancelReminders(med: Medication) {
        // Cancel the previous version's single-time reminder.
        cancelPendingIntent(med.id)

        med.times.forEach { minute ->
            cancelPendingIntent(reminderRequestCode(med, minute))
        }
    }

    private fun cancelPendingIntent(requestCode: Int) {
        val pi = PendingIntent.getBroadcast(
            this,
            requestCode,
            Intent(this, ReminderReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE
        )

        (getSystemService(ALARM_SERVICE) as AlarmManager).cancel(pi)
        pi.cancel()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                "medications",
                "Medication reminders",
                NotificationManager.IMPORTANCE_HIGH
            )

            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }
    }
}
