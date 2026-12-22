
package com.example.wakeword

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

class WakeWordService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var active = false
    private var launching = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.RECORD_AUDIO
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            stopSelf()
            return START_NOT_STICKY
        }

        startForeground(NOTIFICATION_ID, buildNotification())

        active = true
        isRunning = true
        scheduleListening(500L)

        return START_STICKY
    }

    private fun scheduleListening(delayMs: Long) {
        handler.removeCallbacksAndMessages(null)

        if (!active || launching) return

        handler.postDelayed({
            if (active && !launching) {
                startDetectionCycle()
            }
        }, delayMs)
    }

    private fun startDetectionCycle() {
        if (!active) return

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            scheduleListening(5000L)
            return
        }

        try {
            recognizer?.destroy()

            val sr = SpeechRecognizer.createSpeechRecognizer(this)
            recognizer = sr

            sr.setRecognitionListener(object : RecognitionListener {

                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}

                override fun onError(error: Int) {
                    scheduleListening(2000L)
                }

                override fun onResults(results: Bundle?) {
                    val matches = results
                        ?.getStringArrayList(
                            SpeechRecognizer.RESULTS_RECOGNITION
                        ).orEmpty()

                    if (matches.any {
                            it.contains("hey jarvis", true) ||
                            it.contains("jarvis", true)
                        }) {
                        notifyWakeWordDetected()
                    } else {
                        scheduleListening(1000L)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {}

                override fun onEvent(
                    eventType: Int,
                    params: Bundle?
                ) {}
            })

            val speechIntent = Intent(
                RecognizerIntent.ACTION_RECOGNIZE_SPEECH
            ).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 2)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            }

            sr.startListening(speechIntent)

        } catch (e: Exception) {
            android.util.Log.e(
                "WakeWordService",
                "Recognition failed",
                e
            )
            scheduleListening(3000L)
        }
    }

    private fun notifyWakeWordDetected() {
        if (launching || !active) return

        launching = true

        val launchIntent = Intent(
            this,
            MainActivity::class.java
        ).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_WAKE_TRIGGERED, true)
        }

        try {
            startActivity(launchIntent)
            onWakeWordCallback?.invoke()
        } catch (e: Exception) {
            android.util.Log.e(
                "WakeWordService",
                "Could not open MainActivity",
                e
            )
        }

        handler.postDelayed({
            launching = false
            scheduleListening(1500L)
        }, 3000L)
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or
                    PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, WakeWordService::class.java).apply {
                action = ACTION_STOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or
                    PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("JARVIS AI Wake Word Active")
            .setContentText("Listening for Hey Jarvis")
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openIntent)
            .addAction(0, "Stop", stopIntent)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Wake Word Listening",
                NotificationManager.IMPORTANCE_LOW
            )

            getSystemService(
                NotificationManager::class.java
            )?.createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        active = false
        isRunning = false

        handler.removeCallbacksAndMessages(null)

        try {
            recognizer?.cancel()
            recognizer?.destroy()
        } catch (e: Exception) {
            android.util.Log.e(
                "WakeWordService",
                "Recognizer cleanup failed",
                e
            )
        }

        recognizer = null
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "jarvis_wake_word_channel"
        const val NOTIFICATION_ID = 4102
        const val ACTION_STOP =
            "com.example.wakeword.STOP"
        const val EXTRA_WAKE_TRIGGERED =
            "extra_wake_triggered"

        @Volatile
        var isRunning = false

        var onWakeWordCallback: (() -> Unit)? = null
    }
}
