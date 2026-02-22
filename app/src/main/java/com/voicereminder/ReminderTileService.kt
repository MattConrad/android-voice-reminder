package com.voicereminder

import android.content.Intent
import android.service.quicksettings.TileService

class ReminderTileService : TileService() {

    override fun onClick() {
        super.onClick()

        val intent = Intent(this, MainActivity::class.java).apply {
            action = "com.voicereminder.START_LISTENING"
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }

        startActivityAndCollapse(intent)
    }
}
