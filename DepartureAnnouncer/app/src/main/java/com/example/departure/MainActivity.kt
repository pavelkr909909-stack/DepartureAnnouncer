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
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import java.util.Calendar

class MainActivity : Activity() {

    private lateinit var depart: EditText
    private lateinit var addMin: EditText
    private lateinit var useAdd: CheckBox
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

        root.addView(label("Add minutes to the current minute (optional)"))
        addMin = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            hint = "empty = not used"
        }
        root.addView(addMin)

        useAdd = CheckBox(this).apply {
            text = "Departure minute = current minute + this value"
            isChecked = false
        }
        root.addView(useAdd)

        // typing a value ticks the checkbox, clearing the box unticks it
        addMin.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) { useAdd.isChecked = !s.isNullOrBlank() }
        })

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
        val d: Int
        var note: String? = null
        if (useAdd.isChecked) {
            val add = addMin.text.toString().toIntOrNull()
            if (add == null) { status.text = "Enter minutes to add, or untick the box."; return }
            if (add !in 0..59) { status.text = "Enter minutes to add between 0 and 59."; return }
            val nowMin = Calendar.getInstance().get(Calendar.MINUTE)
            val sum = nowMin + add
            d = sum % 60
            note = "Now $nowMin + $add = $sum, departure minute $d" +
                if (sum > 59) " (over the full hour)" else ""
        } else {
            val old = depart.text.toString().toIntOrNull()
            if (old == null || old !in 0..59) { status.text = "Enter a minute between 0 and 59."; return }
            d = old
        }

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

        depart.setText(d.toString())   // show the calculated minute in the old box

        val i = Intent(this, AnnounceService::class.java)
            .putExtra(AnnounceService.EXTRA_DEPART, d)
            .putExtra(AnnounceService.EXTRA_EVERY, intervals[every.selectedItemPosition])
        startForegroundService(i)
        AnnounceService.running = true
        refresh()
        if (note != null) status.text = "Running. $note"
    }

    private fun stopAnnouncing() {
        stopService(Intent(this, AnnounceService::class.java))
        AnnounceService.running = false
        refresh()
    }
}
