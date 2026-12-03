package com.example.departure

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var depart: EditText
    private lateinit var every: Spinner
    private lateinit var toggle: Button
    private lateinit var status: TextView
    private val intervals = listOf(1, 2, 5, 10)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (20 * resources.displayMetrics.density).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad * 2, pad, pad)
        }
        fun label(t: String) = TextView(this).apply { text = t; textSize = 16f; setPadding(0, pad / 2, 0, 0) }

        root.addView(TextView(this).apply { text = "Departure announcer"; textSize = 26f })
        root.addView(label("Departure minute (0 to 59)"))
        depart = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            setText("45")
        }
        root.addView(depart)

        root.addView(label("Repeat every"))
        every = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@MainActivity, android.R.layout.simple_spinner_dropdown_item,
                intervals.map { "$it minute" + if (it > 1) "s" else "" }
            )
        }
        root.addView(every)

        toggle = Button(this).apply { gravity = Gravity.CENTER }
        root.addView(toggle, LinearLayout.LayoutParams(-1, -2).apply { topMargin = pad })

        status = TextView(this).apply { setPadding(0, pad / 2, 0, 0) }
        root.addView(status)

        setContentView(root)
        toggle.setOnClickListener { if (AnnounceService.running) stopAnnouncing() else startAnnouncing() }
        refresh()
    }

    override fun onResume() { super.onResume(); refresh() }

    private fun refresh() {
        val on = AnnounceService.running
        toggle.text = if (on) "Stop announcing" else "Start announcing"
        status.text = if (on) "Running. It keeps going with the screen off." else "Stopped."
    }

    private fun startAnnouncing() {
        val d = depart.text.toString().toIntOrNull()
        if (d == null || d !in 0..59) { status.text = "Enter a minute between 0 and 59."; return }

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
            status.text = "Allow notifications, then press Start again."
            return
        }

        // Stops Android from putting the app to sleep in the background
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        if (!pm.isIgnoringBatteryOptimizations(packageName)) {
            try {
                startActivity(
                    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                        .setData(Uri.parse("package:$packageName"))
                )
            } catch (_: Exception) {}
        }

        val i = Intent(this, AnnounceService::class.java)
            .putExtra(AnnounceService.EXTRA_DEPART, d)
            .putExtra(AnnounceService.EXTRA_EVERY, intervals[every.selectedItemPosition])
        startForegroundService(i)
        AnnounceService.running = true
        refresh()
    }

    private fun stopAnnouncing() {
        stopService(Intent(this, AnnounceService::class.java))
        AnnounceService.running = false
        refresh()
    }
}
