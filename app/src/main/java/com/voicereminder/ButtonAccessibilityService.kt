package com.voicereminder

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

/**
 * Intercepts volume-up double-press to launch the voice reminder.
 * Must be enabled manually by the user in Settings → Accessibility.
 */
class ButtonAccessibilityService : AccessibilityService() {

    private var lastVolumeUpTime = 0L
    private val doublePressThreshold = 400L // ms

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_VOLUME_UP && event.action == KeyEvent.ACTION_DOWN) {
            val now = System.currentTimeMillis()
            if (now - lastVolumeUpTime < doublePressThreshold) {
                lastVolumeUpTime = 0L
                launchVoiceReminder()
                return true // consume the event
            }
            lastVolumeUpTime = now
        }
        return super.onKeyEvent(event)
    }

    private fun launchVoiceReminder() {
        val intent = Intent(this, MainActivity::class.java).apply {
            action = "com.voicereminder.START_LISTENING"
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        startActivity(intent)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}
}
