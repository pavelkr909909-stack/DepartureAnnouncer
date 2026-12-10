package com.example.departure

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.OpenableColumns
import android.provider.Settings
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.text.format.DateFormat
import android.view.Gravity
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import java.io.File
import java.util.Calendar

class MainActivity : Activity() {

    private lateinit var depart: EditText
    private lateinit var addMin: EditText
    private lateinit var useAdd: CheckBox
    private lateinit var every: Spinner
    private lateinit var autoSwitchCheck: CheckBox
    private lateinit var toggle: Button

    // Mid-size display views with different fonts
    private lateinit var timeText: TextView
    private lateinit var minsLeftText: TextView
    private lateinit var currentMinText: TextView
    private lateinit var status: TextView

    // File picker UI components
    private lateinit var checkFile1: CheckBox
    private lateinit var btnFile1: Button
    private lateinit var textFile1: TextView
    private var uriFile1: Uri? = null

    private lateinit var checkFile2: CheckBox
    private lateinit var btnFile2: Button
    private lateinit var textFile2: TextView
    private var uriFile2: Uri? = null

    private val intervals = listOf(1, 2, 5, 10)
    private val uiHandler = Handler(Looper.getMainLooper())

    private val clockUpdater = object : Runnable {
        override fun run() {
            updateInfoDisplay()
            uiHandler.postDelayed(this, 5_000L)
        }
    }

    companion object {
        private const val REQ_FILE_1 = 101
        private const val REQ_FILE_2 = 102
        private const val PREFS_NAME = "departure_prefs"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (20 * resources.displayMetrics.density).toInt()
        val smallPad = (8 * resources.displayMetrics.density).toInt()

        val scroll = ScrollView(this).apply { isFillViewport = true }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad * 2, pad, pad)
        }
        scroll.addView(root)

        fun label(t: String) = TextView(this).apply {
            text = t
            textSize = 16f
            setPadding(0, pad / 2, 0, 0)
        }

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

        addMin.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                useAdd.isChecked = !s.isNullOrBlank()
                updateInfoDisplay()
            }
        })

        depart.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) { updateInfoDisplay() }
        })

        root.addView(label("Repeat every"))
        every = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@MainActivity, android.R.layout.simple_spinner_dropdown_item,
                intervals.map { "$it minute" + if (it > 1) "s" else "" }
            )
        }
        root.addView(every)

        // Auto-switch checkbox (checked by default, warns "Are you sure" when unchecking)
        autoSwitchCheck = CheckBox(this).apply {
            text = "Auto-switch to 1 min interval when < 10 min left"
            isChecked = true
            setOnClickListener {
                if (!isChecked) {
                    isChecked = true
                    AlertDialog.Builder(this@MainActivity)
                        .setTitle("Warning")
                        .setMessage("Are you sure?")
                        .setPositiveButton("Yes") { _, _ ->
                            isChecked = false
                            AnnounceService.autoSwitchEnabled = false
                        }
                        .setNegativeButton("No", null)
                        .show()
                } else {
                    AnnounceService.autoSwitchEnabled = true
                }
            }
        }
        root.addView(autoSwitchCheck, LinearLayout.LayoutParams(-1, -2).apply { topMargin = smallPad })

        // Toggle Button (Orange when running, Gray when stopped)
        toggle = Button(this).apply {
            gravity = Gravity.CENTER
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            setPadding(pad, smallPad * 2, pad, smallPad * 2)
        }
        root.addView(toggle, LinearLayout.LayoutParams(-1, -2).apply { topMargin = pad })

        // Mid-size display for Time, Minutes Till Departure, and Current Minute in different fonts
        val infoRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, pad / 2, 0, smallPad)
        }

        timeText = TextView(this).apply {
            textSize = 17f
            typeface = Typeface.MONOSPACE
            gravity = Gravity.CENTER
        }
        minsLeftText = TextView(this).apply {
            textSize = 17f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            gravity = Gravity.CENTER
        }
        currentMinText = TextView(this).apply {
            textSize = 17f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.ITALIC)
            gravity = Gravity.CENTER
        }

        infoRow.addView(timeText, LinearLayout.LayoutParams(0, -2, 1f))
        infoRow.addView(minsLeftText, LinearLayout.LayoutParams(0, -2, 1f))
        infoRow.addView(currentMinText, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(infoRow)

        status = TextView(this).apply {
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, pad)
        }
        root.addView(status)

        // Spacer to push File Pickers toward the bottom part of the screen
        val spacer = TextView(this)
        root.addView(spacer, LinearLayout.LayoutParams(-1, 0, 1f))

        fun createFilePickerBox(
            labelText: String,
            onCheckChanged: (Boolean) -> Unit,
            onPickClick: () -> Unit
        ): Triple<CheckBox, Button, TextView> {
            val box = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(smallPad, smallPad, smallPad, smallPad)
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#F5F5F5"))
                    setStroke((1 * resources.displayMetrics.density).toInt(), Color.parseColor("#CCCCCC"))
                    cornerRadius = 8 * resources.displayMetrics.density
                }
            }

            val cb = CheckBox(this).apply {
                text = labelText
                setOnCheckedChangeListener { _, isChecked -> onCheckChanged(isChecked) }
            }

            val nameView = TextView(this).apply {
                text = "No file selected"
                textSize = 13f
                setTextColor(Color.DKGRAY)
                setPadding(smallPad, 0, smallPad, 0)
                maxLines = 1
            }

            val pickBtn = Button(this).apply {
                text = "Pick"
                setOnClickListener { onPickClick() }
            }

            box.addView(cb)
            box.addView(nameView, LinearLayout.LayoutParams(0, -2, 1f))
            box.addView(pickBtn)

            root.addView(box, LinearLayout.LayoutParams(-1, -2).apply { topMargin = smallPad })
            return Triple(cb, pickBtn, nameView)
        }

        val (cb1, btn1, txt1) = createFilePickerBox(
            labelText = "File 1",
            onCheckChanged = { saveFilePrefs() },
            onPickClick = { openFilePicker(REQ_FILE_1) }
        )
        checkFile1 = cb1; btnFile1 = btn1; textFile1 = txt1

        val (cb2, btn2, txt2) = createFilePickerBox(
            labelText = "File 2",
            onCheckChanged = { saveFilePrefs() },
            onPickClick = { openFilePicker(REQ_FILE_2) }
        )
        checkFile2 = cb2; btnFile2 = btn2; textFile2 = txt2

        loadFilePrefs()

        setContentView(scroll)

        toggle.setOnClickListener { if (AnnounceService.running) stopAnnouncing() else startAnnouncing() }
        refresh()
    }
    override fun onResume() {
        super.onResume()
        refresh()
        uiHandler.removeCallbacks(clockUpdater)
        uiHandler.post(clockUpdater)
    }
    override fun onPause() {
        super.onPause()
        uiHandler.removeCallbacks(clockUpdater)
    }
    private fun styleToggleButton(isRunning: Boolean) {
        val bg = GradientDrawable().apply {
            cornerRadius = 10 * resources.displayMetrics.density
            setColor(if (isRunning) Color.parseColor("#FF9800") else Color.parseColor("#9E9E9E"))
        }
        toggle.background = bg
        toggle.setTextColor(Color.WHITE)
    }
    private fun refresh() {
        val on = AnnounceService.running
        toggle.text = if (on) "Stop announcing" else "Start announcing"
        styleToggleButton(on)
        if (status.text.isNullOrEmpty() || status.text == "Stopped." || status.text == "Running. It keeps going with the screen off.") {
            status.text = if (on) "Running. It keeps going with the screen off." else "Stopped."
        }
        updateInfoDisplay()
    }
    private fun updateInfoDisplay() {
        val now = Calendar.getInstance()
        val nowMin = now.get(Calendar.MINUTE)
        val formattedTime = DateFormat.getTimeFormat(this).format(now.time)
        timeText.text = "Time:\n$formattedTime"
        currentMinText.text = "Cur Min:\n:$nowMin"
        val targetDepart: Int? = if (AnnounceService.running) {
            AnnounceService.currentDepart
        } else if (useAdd.isChecked) {
            addMin.text.toString().toIntOrNull()?.takeIf { it in 0..59 }?.let { (nowMin + it) % 60 }
        } else {
            depart.text.toString().toIntOrNull()?.takeIf { it in 0..59 }
        }
        if (targetDepart == null) {
            minsLeftText.text = "Left:\n-- min"
            return
        }
        var left = targetDepart - nowMin
        if (left < 0) left += 60
        minsLeftText.text = "Left:\n$left min"
    }
    private fun openFilePicker(requestCode: Int) {
        val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
        }
        try {
            startActivityForResult(Intent.createChooser(intent, "Select audio file"), requestCode)
        } catch (e: Exception) {
            status.text = "Cannot open picker: ${e.message}"
        }
    }
    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        val fileName = getFileName(uri)
        val destFileName = if (requestCode == REQ_FILE_1) "picked_file_1" else "picked_file_2"
        val copiedUri = copyUriToInternalStorage(uri, destFileName)
        if (copiedUri == null) {
            status.text = "Failed to load selected file."
            return
        }
        when (requestCode) {
            REQ_FILE_1 -> {
                uriFile1 = copiedUri
                textFile1.text = fileName
                checkFile1.isChecked = true
            }
            REQ_FILE_2 -> {
                uriFile2 = copiedUri
                textFile2.text = fileName
                checkFile2.isChecked = true
            }
        }
        saveFilePrefs()
        status.text = "Loaded: $fileName"
    }
    private fun copyUriToInternalStorage(sourceUri: Uri, internalName: String): Uri? {
        return try {
            val destFile = File(filesDir, internalName)
            contentResolver.openInputStream(sourceUri)?.use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            if (destFile.exists() && destFile.length() > 0) Uri.fromFile(destFile) else null
        } catch (_: Exception) {
            null
        }
    }
    private fun getFileName(uri: Uri): String {
        var result: String? = null
        if (uri.scheme == "content") {
            try {
                contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0 && cursor.moveToFirst()) {
                        result = cursor.getString(idx)
                    }
                }
            } catch (_: Exception) {}
        }
        return result ?: uri.lastPathSegment?.substringAfterLast('/') ?: "Selected audio"
    }
    private fun saveFilePrefs() {
        getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString("uri1", uriFile1?.toString())
            .putString("name1", textFile1.text.toString())
            .putBoolean("checked1", checkFile1.isChecked)
            .putString("uri2", uriFile2?.toString())
            .putString("name2", textFile2.text.toString())
            .putBoolean("checked2", checkFile2.isChecked)
            .apply()
    }
    private fun loadFilePrefs() {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.getString("uri1", null)?.let {
            val parsed = Uri.parse(it)
            if (parsed.scheme == "file" && File(parsed.path ?: "").exists()) {
                uriFile1 = parsed
            }
        }
        textFile1.text = if (uriFile1 != null) prefs.getString("name1", "Audio 1") else "No file selected"
        checkFile1.isChecked = uriFile1 != null && prefs.getBoolean("checked1", false)
        prefs.getString("uri2", null)?.let {
            val parsed = Uri.parse(it)
            if (parsed.scheme == "file" && File(parsed.path ?: "").exists()) {
                uriFile2 = parsed
            }
        }
        textFile2.text = if (uriFile2 != null) prefs.getString("name2", "Audio 2") else "No file selected"
        checkFile2.isChecked = uriFile2 != null && prefs.getBoolean("checked2", false)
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
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        if (!pm.isIgnoringBatteryOptimizations(packageName)) {
            try {
                startActivity(
                    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                        .setData(Uri.parse("package:$packageName"))
                )
            } catch (_: Exception) {}
        }
        depart.setText(d.toString())
        val i = Intent(this, AnnounceService::class.java)
            .putExtra(AnnounceService.EXTRA_DEPART, d)
            .putExtra(AnnounceService.EXTRA_EVERY, intervals[every.selectedItemPosition])
            .putExtra(AnnounceService.EXTRA_AUTO_SWITCH, autoSwitchCheck.isChecked)
            .putExtra(AnnounceService.EXTRA_FILE1_URI, if (checkFile1.isChecked) uriFile1?.toString() else null)
            .putExtra(AnnounceService.EXTRA_FILE2_URI, if (checkFile2.isChecked) uriFile2?.toString() else null)
        startForegroundService(i)
        AnnounceService.running = true
        AnnounceService.currentDepart = d
        AnnounceService.autoSwitchEnabled = autoSwitchCheck.isChecked
        status.text = "Running. It keeps going with the screen off."
        refresh()
        if (note != null) status.text = "Running. $note"
    }
    private fun stopAnnouncing() {
        stopService(Intent(this, AnnounceService::class.java))
        AnnounceService.running = false
        status.text = "Stopped."
        refresh()
    }
}