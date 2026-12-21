// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.audio

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.os.Looper
import android.util.Log
import android.view.KeyEvent
import androidx.core.content.IntentCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.session.MediaSession
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

/**
 * The headset's button talks, through a media session (androidx Media3), which Android hands the
 * button of a wired or Bluetooth headset while it is the newest one playing. Off unless chosen, as
 * it takes the button from music apps.
 *
 * [HeadsetMode.HOLD]: press to start, let go to stop, for headsets that send both (wired ones do).
 * [HeadsetMode.TOGGLE]: each press starts or stops, for the many Bluetooth headsets that send the
 * whole click at once, or hold a long press back.
 */
@SuppressLint("UnsafeOptInUsageError") // onMediaButtonEvent is marked unstable; it is the way to see press and release.
class HeadsetButton(
    context: Context,
    private val mode: () -> HeadsetMode,
    private val press: (down: Boolean) -> Unit,
    private val cancel: () -> Unit,
) {
    private val player = ButtonPlayer()
    private val session = MediaSession.Builder(context, player)
        .setId("hermod-headset")
        .setCallback(object : MediaSession.Callback {
            override fun onMediaButtonEvent(session: MediaSession, controllerInfo: MediaSession.ControllerInfo, intent: Intent): Boolean {
                val key = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_KEY_EVENT, KeyEvent::class.java) ?: return false
                return handle(key)
            }
        })
        .build()

    /** Whether a toggle press is held down, so its release is not a second press. */
    private var held = false

    private fun handle(key: KeyEvent): Boolean {
        if (key.keyCode !in TALK_KEYS) return false
        if (key.repeatCount > 0) return true
        Log.i(TAG, "button ${key.keyCode} ${if (key.action == KeyEvent.ACTION_DOWN) "down" else "up"}")
        when (mode()) {
            HeadsetMode.OFF -> return false
            HeadsetMode.HOLD -> if (key.isCanceled) cancel() else press(key.action == KeyEvent.ACTION_DOWN)
            // A press counts once, on its way down; a release with no press before it (a headset
            // that sends only the click) counts too.
            HeadsetMode.TOGGLE -> when (key.action) {
                KeyEvent.ACTION_DOWN -> { held = true; press(true) }
                KeyEvent.ACTION_UP -> if (!held) press(true) else held = false
            }
        }
        return true
    }

    fun release() {
        session.release()
        player.release()
    }

    /**
     * A player that plays nothing, ready and "playing", so Android counts the session as the one
     * the headset's button goes to. Its play and pause do nothing: the button is read above.
     */
    private class ButtonPlayer : SimpleBasePlayer(Looper.getMainLooper()) {
        override fun getState(): State = State.Builder()
            .setAvailableCommands(Player.Commands.Builder().add(Player.COMMAND_PLAY_PAUSE).build())
            .setPlaylist(listOf(MediaItemData.Builder("hermod").setMediaItem(MediaItem.EMPTY).build()))
            .setPlaybackState(Player.STATE_READY)
            .setPlayWhenReady(true, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
            .build()

        override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> = Futures.immediateVoidFuture()
    }

    companion object {
        private const val TAG = "HermodHeadset"
        private val TALK_KEYS = setOf(
            KeyEvent.KEYCODE_HEADSETHOOK,
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
            KeyEvent.KEYCODE_MEDIA_PLAY,
            KeyEvent.KEYCODE_MEDIA_PAUSE,
        )
    }
}

/** Releasing our press cancels even before the engine says the microphone is live. */
internal class HeadsetHold(private val start: () -> Unit, private val stop: () -> Unit) {
    private var down = false

    fun press(busy: Boolean) {
        if (busy || down) return
        down = true
        start()
    }

    fun release() {
        if (!down) return
        down = false
        stop()
    }

    fun ended() { down = false }
}

/** What the headset's button does: nothing, hold to talk, or press to start and stop. */
enum class HeadsetMode { OFF, TOGGLE, HOLD }
