package com.voicereminder

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.AlarmClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import android.view.WindowManager
import android.widget.ImageButton
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.util.Calendar
import java.util.Locale
import java.util.regex.Pattern

class MainActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    companion object {
        private const val TAG = "VoiceReminder"
        private const val PERMISSION_REQUEST_CODE = 100
        // How long after TTS finishes before we auto-close (ms)
        private const val AUTO_CLOSE_DELAY = 1500L
    }

    private lateinit var tts: TextToSpeech
    private lateinit var speechRecognizer: SpeechRecognizer
    private lateinit var micButton: ImageButton
    private lateinit var statusText: TextView
    private lateinit var detailText: TextView

    private var ttsReady = false
    private var isListening = false
    private var autoStartListening = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Allow showing on lock screen
        window.addFlags(
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
            WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        )

        setContentView(R.layout.activity_main)

        micButton = findViewById(R.id.micButton)
        statusText = findViewById(R.id.statusText)
        detailText = findViewById(R.id.detailText)

        tts = TextToSpeech(this, this)
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)
        speechRecognizer.setRecognitionListener(recognitionListener)

        micButton.setOnClickListener { toggleListening() }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                arrayOf(Manifest.permission.RECORD_AUDIO), PERMISSION_REQUEST_CODE)
        }

        // If launched with START_LISTENING intent, begin immediately
        if (intent?.action == "com.voicereminder.START_LISTENING") {
            autoStartListening = true
        }
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        if (intent?.action == "com.voicereminder.START_LISTENING") {
            startListening()
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts.language = Locale.US
            ttsReady = true
            if (autoStartListening) {
                autoStartListening = false
                startListening()
            }
        }
    }

    private fun toggleListening() {
        if (isListening) {
            speechRecognizer.stopListening()
            isListening = false
            updateUI(State.IDLE)
        } else {
            startListening()
        }
    }

    private fun startListening() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED) {
            speak("Microphone permission is required.")
            return
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            // Wait a bit for the user to pause between thoughts
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L)
        }

        isListening = true
        updateUI(State.LISTENING)
        vibrate(50)
        speechRecognizer.startListening(intent)
    }

    private val recognitionListener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            updateUI(State.LISTENING)
        }

        override fun onBeginningOfSpeech() {}

        override fun onRmsChanged(rmsdB: Float) {}

        override fun onBufferReceived(buffer: ByteArray?) {}

        override fun onEndOfSpeech() {
            isListening = false
            updateUI(State.PROCESSING)
        }

        override fun onError(error: Int) {
            isListening = false
            val message = when (error) {
                SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that. Tap to try again."
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected. Tap to try again."
                SpeechRecognizer.ERROR_AUDIO -> "Audio error. Check microphone."
                else -> "Error ($error). Tap to try again."
            }
            updateUI(State.ERROR, message)
            vibrate(100)
        }

        override fun onResults(results: Bundle?) {
            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            if (matches.isNullOrEmpty()) {
                updateUI(State.ERROR, "Didn't catch that. Tap to try again.")
                return
            }
            processVoiceInput(matches[0])
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            if (!partial.isNullOrEmpty()) {
                detailText.text = partial[0]
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) {}
    }

    private fun processVoiceInput(text: String) {
        Log.d(TAG, "Recognized: $text")
        detailText.text = "\"$text\""

        val parsed = ReminderParser.parse(text)
        if (parsed == null) {
            updateUI(State.ERROR, "Couldn't understand the reminder.")
            speak("Sorry, I couldn't understand that. Try something like: remind me in 30 minutes to wash the cat.")
            return
        }

        setAlarm(parsed)
    }

    private fun setAlarm(reminder: ParsedReminder) {
        val cal = reminder.triggerTime

        val intent = if (reminder.useTimer) {
            // For short durations, use a countdown timer
            Intent(AlarmClock.ACTION_SET_TIMER).apply {
                putExtra(AlarmClock.EXTRA_LENGTH, reminder.timerSeconds)
                putExtra(AlarmClock.EXTRA_MESSAGE, reminder.label)
                putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            }
        } else {
            // For specific times, set an alarm
            Intent(AlarmClock.ACTION_SET_ALARM).apply {
                putExtra(AlarmClock.EXTRA_HOUR, cal.get(Calendar.HOUR_OF_DAY))
                putExtra(AlarmClock.EXTRA_MINUTES, cal.get(Calendar.MINUTE))
                putExtra(AlarmClock.EXTRA_MESSAGE, reminder.label)
                putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            }
        }

        try {
            startActivity(intent)
            val timeStr = formatTime(cal)
            val confirmMsg = if (reminder.useTimer) {
                "Reminder set: ${reminder.label}. Timer for ${reminder.timerDescription}."
            } else {
                "Reminder set for $timeStr. ${reminder.label}."
            }
            updateUI(State.SUCCESS, confirmMsg)
            vibrate(50)
            speak(confirmMsg) {
                // Auto-close after TTS finishes
                Handler(Looper.getMainLooper()).postDelayed({ finishAndRemoveTask() }, AUTO_CLOSE_DELAY)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to set alarm", e)
            updateUI(State.ERROR, "Couldn't set the alarm. Is there a clock app installed?")
            speak("Sorry, I couldn't set the alarm.")
        }
    }

    private fun speak(text: String, onDone: (() -> Unit)? = null) {
        if (!ttsReady) {
            onDone?.invoke()
            return
        }

        if (onDone != null) {
            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) {
                    runOnUiThread { onDone() }
                }
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    runOnUiThread { onDone() }
                }
            })
        }

        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "reminder_confirm")
    }

    private fun vibrate(durationMs: Long) {
        val vibrator = getSystemService(VIBRATOR_SERVICE) as? Vibrator
        vibrator?.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
    }

    private fun formatTime(cal: Calendar): String {
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)
        val ampm = if (hour < 12) "AM" else "PM"
        val displayHour = if (hour == 0) 12 else if (hour > 12) hour - 12 else hour
        return String.format("%d:%02d %s", displayHour, minute, ampm)
    }

    private enum class State { IDLE, LISTENING, PROCESSING, SUCCESS, ERROR }

    private fun updateUI(state: State, message: String? = null) {
        when (state) {
            State.IDLE -> {
                statusText.text = "Tap to speak"
                micButton.setImageResource(R.drawable.ic_mic)
                micButton.setBackgroundResource(R.drawable.mic_button_bg)
            }
            State.LISTENING -> {
                statusText.text = "Listening…"
                micButton.setImageResource(R.drawable.ic_mic_active)
                micButton.setBackgroundResource(R.drawable.mic_button_active_bg)
            }
            State.PROCESSING -> {
                statusText.text = "Processing…"
            }
            State.SUCCESS -> {
                statusText.text = "✓ Set!"
                detailText.text = message ?: ""
                micButton.setImageResource(R.drawable.ic_mic)
                micButton.setBackgroundResource(R.drawable.mic_button_bg)
            }
            State.ERROR -> {
                statusText.text = message ?: "Something went wrong."
                micButton.setImageResource(R.drawable.ic_mic)
                micButton.setBackgroundResource(R.drawable.mic_button_bg)
            }
        }
    }

    override fun onDestroy() {
        speechRecognizer.destroy()
        tts.stop()
        tts.shutdown()
        super.onDestroy()
    }
}
