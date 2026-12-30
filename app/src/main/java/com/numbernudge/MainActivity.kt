package com.numbernudge

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.Spinner
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {

    private lateinit var prefs: Prefs

    private val hourLabels = (0..23).map { "%02d:00".format(it) }
    private val intervals = listOf(15, 30, 45, 60, 90, 120, 180, 240)
    private val intervalLabels = intervals.map {
        when {
            it < 60 -> "every $it min"
            it % 60 == 0 -> if (it == 60) "every hour" else "every ${it / 60} hours"
            else -> "every ${it / 60}½ hours"
        }
    }
    private val termOptions = listOf(2, 3, 4)
    private val termLabels = listOf("2 numbers", "2–3 numbers", "2–4 numbers")
    private val toleranceOptions = listOf(0, 1, 2, 3, 4, 5, 10, 15, 20)
    private val toleranceLabels = toleranceOptions.map { if (it == 0) "exact answer only" else "within $it%" }

    private lateinit var swEnabled: Switch
    private lateinit var spStart: Spinner
    private lateinit var spEnd: Spinner
    private lateinit var spInterval: Spinner
    private lateinit var spTerms: Spinner
    private lateinit var spTolerance: Spinner
    private lateinit var cb2: CheckBox
    private lateinit var cb3: CheckBox
    private lateinit var cb4: CheckBox
    private lateinit var cbAdd: CheckBox
    private lateinit var cbSub: CheckBox
    private lateinit var tvStatus: TextView
    private lateinit var tvStats: TextView
    private lateinit var tvHistory: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        prefs = Prefs(this)
        Notifier.ensureChannel(this)

        swEnabled = findViewById(R.id.swEnabled)
        spStart = findViewById(R.id.spStart)
        spEnd = findViewById(R.id.spEnd)
        spInterval = findViewById(R.id.spInterval)
        spTerms = findViewById(R.id.spTerms)
        spTolerance = findViewById(R.id.spTolerance)
        cb2 = findViewById(R.id.cb2)
        cb3 = findViewById(R.id.cb3)
        cb4 = findViewById(R.id.cb4)
        cbAdd = findViewById(R.id.cbAdd)
        cbSub = findViewById(R.id.cbSub)
        tvStatus = findViewById(R.id.tvStatus)
        tvStats = findViewById(R.id.tvStats)
        tvHistory = findViewById(R.id.tvHistory)

        spStart.adapter = adapter(hourLabels)
        spEnd.adapter = adapter(hourLabels)
        spInterval.adapter = adapter(intervalLabels)
        spTerms.adapter = adapter(termLabels)
        spTolerance.adapter = adapter(toleranceLabels)

        loadSettings()

        findViewById<Button>(R.id.btnSave).setOnClickListener { save() }
        findViewById<Button>(R.id.btnNow).setOnClickListener {
            if (!ensureNotificationPermission()) return@setOnClickListener
            readSettingsIntoPrefs()
            Notifier.postQuestion(this, QuestionGenerator.generate(prefs.questionConfig()))
            Toast.makeText(this, "Sent. Pull down your notifications and tap “Answer”.", Toast.LENGTH_SHORT).show()
        }
        findViewById<Button>(R.id.btnBattery).setOnClickListener {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
        findViewById<Button>(R.id.btnReset).setOnClickListener {
            prefs.resetStats()
            refresh()
        }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun adapter(items: List<String>) =
        ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, items)

    private fun loadSettings() {
        swEnabled.isChecked = prefs.enabled
        spStart.setSelection(prefs.startHour)
        spEnd.setSelection(prefs.endHour)
        spInterval.setSelection(intervals.indexOf(prefs.intervalMin).coerceAtLeast(0))
        spTerms.setSelection(termOptions.indexOf(prefs.maxTerms).coerceAtLeast(0))
        spTolerance.setSelection(toleranceOptions.indexOf(prefs.tolerancePct).coerceAtLeast(0))
        cb2.isChecked = prefs.digits2
        cb3.isChecked = prefs.digits3
        cb4.isChecked = prefs.digits4
        cbAdd.isChecked = prefs.allowAdd
        cbSub.isChecked = prefs.allowSub
    }

    private fun readSettingsIntoPrefs(): Boolean {
        if (!cb2.isChecked && !cb3.isChecked && !cb4.isChecked) {
            Toast.makeText(this, "Pick at least one number size.", Toast.LENGTH_SHORT).show()
            return false
        }
        if (!cbAdd.isChecked && !cbSub.isChecked) {
            Toast.makeText(this, "Pick addition, subtraction, or both.", Toast.LENGTH_SHORT).show()
            return false
        }
        prefs.startHour = spStart.selectedItemPosition
        prefs.endHour = spEnd.selectedItemPosition
        prefs.intervalMin = intervals[spInterval.selectedItemPosition]
        prefs.maxTerms = termOptions[spTerms.selectedItemPosition]
        prefs.tolerancePct = toleranceOptions[spTolerance.selectedItemPosition]
        prefs.digits2 = cb2.isChecked
        prefs.digits3 = cb3.isChecked
        prefs.digits4 = cb4.isChecked
        prefs.allowAdd = cbAdd.isChecked
        prefs.allowSub = cbSub.isChecked
        return true
    }

    private fun save() {
        if (!readSettingsIntoPrefs()) return
        prefs.enabled = swEnabled.isChecked
        if (prefs.enabled) ensureNotificationPermission()
        Scheduler.scheduleNext(this)
        refresh()
        Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show()
    }

    private fun ensureNotificationPermission(): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
            return false
        }
        return true
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        refresh()
    }

    private fun refresh() {
        val nm = getSystemService(NotificationManager::class.java)
        tvStatus.text = when {
            !nm.areNotificationsEnabled() -> "⚠️ Notifications are blocked for this app. Allow them in system settings."
            !prefs.enabled -> "Paused. Turn on the switch and tap Save."
            prefs.nextAt > 0 -> "Next question around " +
                SimpleDateFormat("EEE HH:mm", Locale.getDefault()).format(Date(prefs.nextAt))
            else -> "On"
        }

        val acc = if (prefs.answered > 0) " (${prefs.correct * 100 / prefs.answered}%)" else ""
        tvStats.text = "Answered ${prefs.answered}  ·  Correct ${prefs.correct}$acc  ·  Exact ${prefs.exact}\n" +
            "Streak ${prefs.streak}  ·  Best ${prefs.bestStreak}  ·  Revealed ${prefs.skipped}"
        tvHistory.text = prefs.history.ifBlank { "No answers yet." }
    }
}
