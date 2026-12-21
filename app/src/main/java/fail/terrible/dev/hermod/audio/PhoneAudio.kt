// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.audio

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.os.Handler
import android.os.Looper
import fail.terrible.dev.hermod.R
import fail.terrible.dev.hermod.engine.Connection
import fail.terrible.dev.hermod.settings.Phone
import fail.terrible.dev.hermod.ui.kit.tellScreenReader
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.util.Log
import uniffi.hermod_mobile.AudioRouting
import uniffi.hermod_mobile.InputPreset
import uniffi.hermod_mobile.InputRoute
import uniffi.hermod_mobile.VoiceUsage
import uniffi.hermod_mobile.OutputRoute

/**
 * The app's side of the engine's sound. The engine plays and records through AAudio itself; this
 * takes audio focus while it does, and routes to the chosen [VoiceOutput].
 *
 * Focus is transient and ducking, as for a short spoken message: music lowers while someone talks
 * and comes back after. The screen reader is not lowered: it plays as accessibility, which focus
 * does not touch, and voice plays as media speech beside it (or as a call, on the earpiece).
 *
 * Talking with a Bluetooth or wired headset connected uses its microphone: communication mode,
 * with the headset as the communication device, while the turn is on. A microphone and an output
 * can be chosen instead (see [Devices]), and music-quality mode keeps a Bluetooth headset off the
 * call link altogether. Voice activity only listening
 * takes none of that: only a turn that sends does. Headsets coming and going
 * are followed, and said while something plays or records.
 *
 * Called on the engine's sound threads.
 */
class PhoneAudio(context: Context) : AudioRouting {
    private val context = context.applicationContext
    private val audio = context.getSystemService(AudioManager::class.java)
    private val lock = Any()
    private var playing = false
    /** Your voice is going out: a turn, by the talk key or voice activity. Focus and routing follow this. */
    private var recording = false
    /** Input AAudio opened, which may differ from the output route. */
    private var inputId = 0
    private var callInput: Int? = null
    private var lostInput = false
    /** The output in use while playing, so it is undone as it was done. */
    private var output: VoiceOutput? = null
    private var focus: AudioFocusRequest? = null
    /** The communication device set, if any, so it is cleared once nothing needs it. */
    private var routedTo: AudioDeviceInfo? = null
    private val effects = MicEffects()

    init {
        audio.registerAudioDeviceCallback(object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>) = changed(added, true)
            override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>) = changed(removed, false)
        }, Handler(Looper.getMainLooper()))
    }

    private fun changed(devices: Array<out AudioDeviceInfo>, added: Boolean) {
        val headsets = devices.filter { it.type in HEADSETS }
        val state = Connection.state.value
        val waiting = state.requestedTalk != null
        val removed = !added && synchronized(lock) {
            devices.any {
                lostMicrophone(
                    recording || state.talking || waiting,
                    inputId,
                    callInput,
                    it.id,
                    it.isSource && it.type in HEADSET_MICS,
                )
            }
        }
        if (removed) inputLost()
        synchronized(lock) {
            if (!removed && (headsets.isEmpty() || (!playing && !recording))) return
            if (!removed) route()
        }
        val name = (headsets.firstOrNull() ?: devices.first()).productName?.toString()?.takeIf { it.isNotBlank() } ?: context.getString(R.string.headset)
        context.tellScreenReader(context.getString(if (added) R.string.headset_connected else R.string.headset_gone, name))
    }

    // Each call comes from one of the engine's sound threads: an exception thrown back into it
    // would end that thread for the rest of the session, so each is caught and logged here.

    override fun outputActive(active: Boolean) = guarded("output") {
        synchronized(lock) {
            playing = active
            output = if (active) VoiceOutput.forNow(context) else null
            route()
            updateFocus()
        }
    }

    /**
     * The microphone opened or closed, voice-activity listening included. Nothing to take for that:
     * listening alone leaves music, focus and the call mode alone. The service holds the
     * microphone type while voice activity is on.
     */
    override fun inputActive(active: Boolean) = guarded("input") {
        synchronized(lock) {
            inputId = 0
            if (active) lostInput = false else effects.release()
        }
    }

    override fun inputDevice(deviceId: Int) {
        synchronized(lock) { inputId = deviceId }
    }

    override fun inputLost() = guarded("microphone disconnected") {
        val stop = synchronized(lock) {
            val newLoss = !lostInput
            lostInput = true
            newLoss
        }
        // KeepAliveService clears HeadsetHold when the request or turn ends.
        // The key-up itself may never arrive. Call the engine outside the lock.
        if (stop) Connection.talkStop()
    }

    /** A turn of yours starts or ends: focus, and a headset's microphone, while it is on. */
    override fun inputSending(sending: Boolean) = guarded("sending") {
        synchronized(lock) {
            recording = sending
            route()
            updateFocus()
        }
    }

    override fun outputRoute(): OutputRoute = runCatching {
        synchronized(lock) {
            val usage = (output ?: VoiceOutput.forNow(context)).usage
            // A chosen output is for media; a call goes where its route sends it.
            val device = if (usage == VoiceUsage.MEDIA) Devices.findOutput(audio, Phone.settings.value.outputDevice) else null
            OutputRoute(usage = usage, deviceId = device?.id ?: 0)
        }
    }.getOrElse {
        Log.w(TAG, "the output route failed: ${it.javaClass.simpleName}")
        OutputRoute(usage = VoiceOutput.SPEAKER.usage, deviceId = 0)
    }

    /**
     * The microphone as it opens: the one chosen, or in music-quality mode a wired one or the
     * phone's own. A Bluetooth microphone, and Android's own pick, open as for a call, so the
     * phone's echo canceller and noise suppressor can work; the others as for speech recognition,
     * which keeps a Bluetooth headset off the call link.
     */
    override fun inputRoute(): InputRoute = runCatching {
        val s = Phone.settings.value
        val mic = Devices.findInput(audio, s.inputDevice)
            ?: if (s.bluetoothMedia) Devices.firstInput(audio, MEDIA_MICS) else null
        val call = mic?.type in Devices.BLUETOOTH_MICS || !s.bluetoothMedia
        InputRoute(deviceId = mic?.id ?: 0, preset = if (call) InputPreset.COMMUNICATION else InputPreset.RECOGNITION)
    }.getOrElse {
        Log.w(TAG, "the input route failed: ${it.javaClass.simpleName}")
        InputRoute(deviceId = 0, preset = InputPreset.COMMUNICATION)
    }

    /** A sound played, or would have: its vibration, as chosen. */
    override fun tonePlayed(name: String) = guarded("vibration") { Haptics.sound(context, name) }

    override fun inputSession(sessionId: Int) = guarded("effects") {
        synchronized(lock) { effects.apply(sessionId, Phone.settings.value) }
    }

    private inline fun guarded(what: String, block: () -> Unit) {
        try {
            block()
        } catch (e: Exception) {
            Log.w(TAG, "$what failed: ${e.javaClass.simpleName}")
        }
    }

    /**
     * Another app took the sound for itself, as a phone call does: a turn of yours ends, rather
     * than sending while the call has the microphone.
     */
    private val focusChange = AudioManager.OnAudioFocusChangeListener { change ->
        if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
            if (recording && fail.terrible.dev.hermod.engine.Connection.state.value.talking) {
                Log.i(TAG, "focus lost ($change): ending the turn")
                fail.terrible.dev.hermod.engine.Connection.talkStop()
            }
        }
    }

    /**
     * Sets communication mode and device for what needs it now: a headset's microphone while
     * recording, else a call's device while playing one; with neither, back to normal.
     */
    private fun route() {
        val headset = if (recording && !lostInput) callMic() else null
        callInput = headset?.id
        val want = headset ?: if (playing) output?.device(audio) else null
        val needsMode = want != null || (playing && output?.call == true)
        if (needsMode) {
            if (audio.mode != AudioManager.MODE_IN_COMMUNICATION) audio.mode = AudioManager.MODE_IN_COMMUNICATION
            if (want != null && want.id != routedTo?.id) {
                val ok = audio.setCommunicationDevice(want)
                routedTo = want.takeIf { ok }
                Log.i(TAG, "route: ${want.type} ${want.productName}, set $ok, recording $recording, output $output")
            }
        } else if (routedTo != null || audio.mode == AudioManager.MODE_IN_COMMUNICATION) {
            runCatching { audio.clearCommunicationDevice() }.onFailure { Log.w(TAG, "clearing the route: $it") }
            audio.mode = AudioManager.MODE_NORMAL
            routedTo = null
            Log.i(TAG, "route: normal")
        }
    }

    /**
     * The device a turn needs the call link for: a chosen Bluetooth microphone, or with nothing
     * chosen, a connected headset's. A chosen wired or built-in microphone, and music-quality
     * mode, need none: the engine opens those by their number.
     */
    private fun callMic(): AudioDeviceInfo? {
        val s = Phone.settings.value
        val chosen = Devices.findInput(audio, s.inputDevice)
        val candidates = audio.availableCommunicationDevices
        return when {
            chosen != null -> if (chosen.type in Devices.BLUETOOTH_MICS) {
                candidates.firstOrNull { it.type == chosen.type && it.productName == chosen.productName }
                    ?: candidates.firstOrNull { it.type == chosen.type }
            } else {
                null
            }
            s.bluetoothMedia -> null
            else -> candidates.firstOrNull { it.type in HEADSET_MICS }
        }
    }

    /** Holds focus while either plays or records, once. */
    private fun updateFocus() {
        val want = playing || recording
        val held = focus
        if (want && held == null) {
            val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes((output ?: VoiceOutput.forNow(context)).attributes())
                .setOnAudioFocusChangeListener(focusChange)
                .build()
            val result = audio.requestAudioFocus(request)
            Log.i(TAG, "focus: ${if (result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) "granted" else "refused ($result)"}")
            focus = request
        } else if (!want && held != null) {
            audio.abandonAudioFocusRequest(held)
            focus = null
        }
    }

    private companion object {
        const val TAG = "HermodAudio"

        /** Headsets whose microphone a turn uses, most wanted first. */
        val HEADSET_MICS = setOf(
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_BLE_HEADSET,
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
        )

        /** Microphones music-quality mode uses when none is chosen, most wanted first. */
        val MEDIA_MICS = listOf(
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_USB_DEVICE,
            AudioDeviceInfo.TYPE_BUILTIN_MIC,
        )

        /** Devices worth saying when they come or go. */
        val HEADSETS = HEADSET_MICS + setOf(
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
        )
    }
}

/** An output-only change must leave a different microphone alone. */
internal fun lostMicrophone(
    active: Boolean,
    input: Int,
    callDevice: Int?,
    removed: Int,
    headsetSource: Boolean,
): Boolean = active && (removed == input && input != 0 || callDevice == removed || (input == 0 && headsetSource))
