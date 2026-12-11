package com.module.notelycompose.bluetooth

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.view.KeyEvent
import com.module.notelycompose.extensions.startLiveDictationService
import com.module.notelycompose.extensions.stopLiveDictationService
import io.github.aakira.napier.Napier
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class MediaButtonBroadcastReceiver : BroadcastReceiver(), KoinComponent {
    private val dictationBridge by inject<BluetoothDictationBridge>()

    companion object {
        private var lastToggleTime = 0L

        fun isEarbudOrMediaTriggerKey(keyCode: Int): Boolean {
            return when (keyCode) {
                KeyEvent.KEYCODE_HEADSETHOOK,
                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                KeyEvent.KEYCODE_MEDIA_PLAY,
                KeyEvent.KEYCODE_MEDIA_PAUSE,
                KeyEvent.KEYCODE_MEDIA_STOP,
                KeyEvent.KEYCODE_MEDIA_NEXT,
                KeyEvent.KEYCODE_MEDIA_PREVIOUS,
                KeyEvent.KEYCODE_MEDIA_RECORD,
                KeyEvent.KEYCODE_CAMERA -> true
                else -> false
            }
        }
    }

    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null || intent?.action != Intent.ACTION_MEDIA_BUTTON) return
        val keyEvent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT)
        } ?: return

        Napier.d("MediaButtonBroadcastReceiver: onReceive keyEvent=$keyEvent")

        if (keyEvent.action == KeyEvent.ACTION_DOWN && isEarbudOrMediaTriggerKey(keyEvent.keyCode)) {
            val now = SystemClock.elapsedRealtime()
            if (now - lastToggleTime < 400) return
            lastToggleTime = now

            if (dictationBridge.isLiveDictationActive.value) {
                Napier.d("MediaButtonBroadcastReceiver: Stopping dictation from earbud/media button")
                context.stopLiveDictationService()
            } else {
                Napier.d("MediaButtonBroadcastReceiver: Starting dictation from earbud/media button")
                context.startLiveDictationService(dictationBridge.activeNoteId)
            }
        }
    }
}
