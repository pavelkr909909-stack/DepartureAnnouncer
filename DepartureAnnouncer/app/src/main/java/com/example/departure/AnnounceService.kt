package com.example.departure

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Calendar
import java.util.Locale

class AnnounceService : Service(), TextToSpeech.OnInitListener {

    companion object {
        const val EXTRA_DEPART = "depart"
        const val EXTRA_EVERY = "every"
        const val EXTRA_AUTO_SWITCH = "auto_switch"
        const val EXTRA_FILE1_URI = "file1_uri"
        const val EXTRA_FILE2_URI = "file2_uri"
        const val ACTION_STOP = "com.example.departure.STOP"
        private const val CHANNEL_ID = "announcer"
        private const val NOTIF_ID = 1

        @Volatile var running = false
        @Volatile var currentDepart = 45
        @Volatile var autoSwitchEnabled = true
    }

    private val handler = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var wakeLock: PowerManager.WakeLock? = null
    private var depart = 45
    private var everyMin = 1
    private var file1Uri: Uri? = null
    private var file2Uri: Uri? = null
    private var file2Played = false
    private var mediaPlayer: MediaPlayer? = null
    private var focusRequest: AudioFocusRequest? = null

    private val speechAttrs = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    private val tick = object : Runnable {
        override fun run() {
            val left = announce()
            val nextInterval = if (autoSwitchEnabled && left < 10) 1 else everyMin
            handler.postDelayed(this, nextInterval * 60_000L)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        depart = intent?.getIntExtra(EXTRA_DEPART, depart) ?: depart
        currentDepart = depart
        everyMin = intent?.getIntExtra(EXTRA_EVERY, everyMin) ?: everyMin
        autoSwitchEnabled = intent?.getBooleanExtra(EXTRA_AUTO_SWITCH, autoSwitchEnabled) ?: autoSwitchEnabled
        file1Uri = intent?.getStringExtra(EXTRA_FILE1_URI)?.let { Uri.parse(it) }
        file2Uri = intent?.getStringExtra(EXTRA_FILE2_URI)?.let { Uri.parse(it) }
        file2Played = false

        startInForeground()
        running = true

        if (wakeLock == null) {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "departure:announce")
                .apply { setReferenceCounted(false); acquire() }
        }

        handler.removeCallbacks(tick)
        if (tts == null) {
            tts = TextToSpeech(this, this)          // starts the loop in onInit
        } else if (ttsReady) {
            handler.post(tick)
        }
        return START_NOT_STICKY
    }

    override fun onInit(status: Int) {
        val t = tts ?: return
        if (status != TextToSpeech.SUCCESS) { stopSelf(); return }
        t.setAudioAttributes(speechAttrs)
        t.language = Locale.US
        t.setSpeechRate(0.95f)
        t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onDone(id: String?) { releaseFocus() }
            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) { releaseFocus() }
        })
        ttsReady = true
        handler.removeCallbacks(tick)
        handler.post(tick)
    }

    private fun announce(): Int {
        val min = Calendar.getInstance().get(Calendar.MINUTE)
        var left = depart - min
        var overHour = 0                       // 1 = the departure is after the next full hour
        if (left < 0) { left += 60; overHour = 1 }

        val text = if (overHour == 1)
            "ola! Current is $min and there are $left minutes left and we go over the full hour"
        else
            "ola! Current is $min and it is $left left"

        requestFocus()

        // Check if we crossed into <= 10 minutes before departure and haven't played File 2 yet
        val shouldPlayFile2 = !file2Played && left <= 10 && file2Uri != null
        if (shouldPlayFile2) {
            file2Played = true
            playAudioUri(file2Uri) {
                playAudioUri(file1Uri) {
                    speakText(text)
                }
            }
        } else {
            playAudioUri(file1Uri) {
                speakText(text)
            }
        }

        return left
    }

    private fun playAudioUri(uri: Uri?, onFinished: () -> Unit) {
        if (uri == null) {
            onFinished()
            return
        }
        releaseMediaPlayer()
        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(speechAttrs)
                setDataSource(this@AnnounceService, uri)
                setOnCompletionListener {
                    releaseMediaPlayer()
                    onFinished()
                }
                setOnErrorListener { _, _, _ ->
                    releaseMediaPlayer()
                    onFinished()
                    true
                }
                prepare()
                start()
            }
            mediaPlayer = mp
        } catch (_: Exception) {
            releaseMediaPlayer()
            onFinished()
        }
    }

    private fun speakText(text: String) {
        val t = tts
        if (t != null && ttsReady) {
            t.speak(text, TextToSpeech.QUEUE_FLUSH, null, "announce")
        } else {
            releaseFocus()
        }
    }

    private fun requestFocus() {
        val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        if (focusRequest == null) {
            focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(speechAttrs)
                .build()
        }
        am.requestAudioFocus(focusRequest!!)
    }

    private fun releaseFocus() {
        val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        focusRequest?.let { am.abandonAudioFocusRequest(it) }
        focusRequest = null
    }

    private fun releaseMediaPlayer() {
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {}
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {}
        mediaPlayer = null
    }

    private fun startInForeground() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Announcer", NotificationManager.IMPORTANCE_LOW)
        )
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val stop = PendingIntent.getService(
            this, 1,
            Intent(this, AnnounceService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        val n = Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("Departure announcer running")
            .setContentText("Departure at minute $depart, every $everyMin min")
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentIntent(open)
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, "Stop", stop).build())
            .build()
        startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
    }

    override fun onDestroy() {
        running = false
        handler.removeCallbacksAndMessages(null)
        releaseMediaPlayer()
        tts?.stop(); tts?.shutdown(); tts = null
        releaseFocus()
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
        super.onDestroy()
    }
}
